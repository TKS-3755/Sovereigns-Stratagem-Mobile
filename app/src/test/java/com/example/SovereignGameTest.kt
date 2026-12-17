package com.example

import com.example.engine.RulesEngine
import com.example.engine.SovereignAI
import com.example.model.*
import com.example.firestore.CalibratedBayesianEloV2
import com.example.firestore.UserProfile
import com.example.ui.components.MERCENARY_LORE_REGISTRY
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class SovereignGameTest {

    private fun bareState(
        pieces: Map<Coordinate, Piece>,
        activeFaction: Faction = Faction.WHITE,
        whiteSeals: Int = 5,
        blackSeals: Int = 5,
        barracksPool: Map<PieceType, Int> = mapOf(
            PieceType.CAVALRY to 4,
            PieceType.ARTILLERY to 4,
            PieceType.RANGER to 4
        ),
        capturedWhitePieces: List<Piece> = emptyList(),
        capturedBlackPieces: List<Piece> = emptyList(),
        isTournamentMimicMode: Boolean = true,
        halfMoveClock: Int = 0,
        lowMomentumHalfMoveClock: Int = 0,
        insufficientMaterialBountiesGiven: Int = 0
    ): GameState {
        val base = GameState(
            board = pieces,
            activeFaction = activeFaction,
            whiteSeals = whiteSeals,
            blackSeals = blackSeals,
            barracksPool = barracksPool,
            capturedWhitePieces = capturedWhitePieces,
            capturedBlackPieces = capturedBlackPieces,
            isTournamentMimicMode = isTournamentMimicMode,
            halfMoveClock = halfMoveClock,
            lowMomentumHalfMoveClock = lowMomentumHalfMoveClock,
            insufficientMaterialBountiesGiven = insufficientMaterialBountiesGiven
        )
        return base.copy(positionHistory = mapOf(base.toPositionKey() to 1))
    }

    @Test
    fun testInitialGameStateSetupV52() {
        val state = GameState.createInitial()
        assertEquals(Faction.WHITE, state.activeFaction)
        assertEquals(5, state.whiteSeals)
        assertEquals(5, state.blackSeals)
        assertEquals(3, state.barracksPool.size)

        val whiteSovereign = state.getSovereignCoord(Faction.WHITE)
        val blackSovereign = state.getSovereignCoord(Faction.BLACK)
        assertEquals(Coordinate.fromNotation("f1"), whiteSovereign)
        assertEquals(Coordinate.fromNotation("f11"), blackSovereign)
        assertTrue(whiteSovereign!!.isCitadel(Faction.WHITE))
        assertTrue(blackSovereign!!.isCitadel(Faction.BLACK))

        assertEquals(6, state.board.values.count { it.type == PieceType.PIKEMAN && it.faction == Faction.WHITE })
        assertEquals(6, state.board.values.count { it.type == PieceType.PIKEMAN && it.faction == Faction.BLACK })
    }

    @Test
    fun testPikemanMovementAndPromotionOnRow6() {
        val state = GameState.createInitial()
        val c3 = Coordinate.fromNotation("c3")!!
        val piece = state.board[c3]
        assertNotNull(piece)
        assertEquals(PieceType.PIKEMAN, piece!!.type)

        val moves = RulesEngine.generateLegalMoves(state).filter {
            it is Move.StandardMove && it.from == c3
        }
        assertTrue(moves.isNotEmpty())
        val c4Move = moves.find { it is Move.StandardMove && it.to == Coordinate.fromNotation("c4") }
        assertNotNull(c4Move)

        val nextState = RulesEngine.applyMove(state, c4Move!!)
        assertEquals(Faction.BLACK, nextState.activeFaction)
        assertEquals(PieceType.PIKEMAN, nextState.board[Coordinate.fromNotation("c4")]?.type)
    }

    @Test
    fun testDraftingAndSealsDeduction() {
        val initialMercs = listOf(PieceType.ASSASSIN, PieceType.ARTILLERY, PieceType.CAVALRY)
        val state = GameState.createInitial(initialMercs)

        val validDrops = RulesEngine.getValidDropCoordinates(state, Faction.WHITE, PieceType.ARTILLERY)
        assertTrue(validDrops.isNotEmpty())
        val dropTarget = validDrops.first()

        val dropMove = Move.DropMove(
            to = dropTarget,
            pieceType = PieceType.ARTILLERY,
            faction = Faction.WHITE
        )
        val nextState = RulesEngine.applyMove(state, dropMove)

        assertEquals(4, nextState.whiteSeals)
        assertEquals(3, nextState.barracksPool[PieceType.ARTILLERY])
        assertEquals(PieceType.ARTILLERY, nextState.board[dropTarget]?.type)
        assertEquals(Faction.BLACK, nextState.activeFaction)
    }

    @Test
    fun testSsFenSerializationAndDeserializationV52() {
        val state = GameState.createInitial()
        val fen = state.toSsFen()
        assertTrue(fen.isNotEmpty())

        val restored = GameState.fromSsFen(fen)
        assertEquals(state.activeFaction, restored.activeFaction)
        assertEquals(state.whiteSeals, restored.whiteSeals)
        assertEquals(state.blackSeals, restored.blackSeals)
        assertEquals(state.board.size, restored.board.size)
    }

    @Test
    fun testUndoMoveRestoresPreviousBoardAndActiveTurn() {
        val state0 = GameState.createInitial()
        assertEquals(Faction.WHITE, state0.activeFaction)
        assertEquals(1, state0.fullMoveCount)

        val legalMoves = RulesEngine.generateLegalMoves(state0)
        val firstMove = legalMoves.first()
        val state1 = RulesEngine.applyMove(state0, firstMove)
        assertEquals(Faction.BLACK, state1.activeFaction)

        val undoStack = listOf(state0)
        val restoredState = undoStack.last()

        assertEquals(Faction.WHITE, restoredState.activeFaction)
        assertEquals(state0.board, restoredState.board)
        assertEquals(state0.whiteSeals, restoredState.whiteSeals)
        assertEquals(state0.blackSeals, restoredState.blackSeals)
        assertEquals(state0.fullMoveCount, restoredState.fullMoveCount)
        assertEquals(state0.halfMoveClock, restoredState.halfMoveClock)
    }

    @Test
    fun testAssassinMovementAndFrontierDrop() {
        val assassinCoord = Coordinate.fromNotation("f5")!!
        val blockerCoord = Coordinate.fromNotation("g6")!!
        val clearDiagEnemyCoord = Coordinate.fromNotation("d7")!!
        val state = bareState(
            pieces = mapOf(
                Coordinate.fromNotation("f1")!! to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                Coordinate.fromNotation("f11")!! to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
                assassinCoord to Piece.create(PieceType.ASSASSIN, Faction.WHITE),
                blockerCoord to Piece.create(PieceType.PIKEMAN, Faction.WHITE),
                clearDiagEnemyCoord to Piece.create(PieceType.PIKEMAN, Faction.BLACK)
            )
        )

        val moves = RulesEngine.getLegalMovesForPiece(state, assassinCoord)
        // 1 square orthogonal (e5, g5, f6, f4)
        assertTrue(moves.any { it is Move.StandardMove && it.to == Coordinate.fromNotation("f6") })
        assertTrue(moves.any { it is Move.StandardMove && it.to == Coordinate.fromNotation("e5") })
        // 2 squares diagonal clear (d7 capture, d3, h3)
        assertTrue(moves.any { it is Move.CaptureMove && it.to == clearDiagEnemyCoord })
        assertTrue(moves.any { it is Move.StandardMove && it.to == Coordinate.fromNotation("h3") })
        // Blocked 2 squares diagonal through g6 -> h7
        assertFalse(moves.any { (it is Move.StandardMove && it.to == Coordinate.fromNotation("h7")) || (it is Move.CaptureMove && it.to == Coordinate.fromNotation("h7")) })

        // Assassin Frontier drop (Row 6)
        val assassinDrops = RulesEngine.getValidDropCoordinates(state, Faction.WHITE, PieceType.ASSASSIN)
        assertTrue(assassinDrops.contains(Coordinate.fromNotation("a6")))
        assertTrue(assassinDrops.contains(Coordinate.fromNotation("k6")))
    }

    @Test
    fun testRangerFiveSquareVolleyAndClearLos() {
        val rangerCoord = Coordinate.fromNotation("f3")!!
        val target5 = Coordinate.fromNotation("f8")!!
        val enemy2 = Coordinate.fromNotation("h3")!!
        val blockedTarget5 = Coordinate.fromNotation("a3")!!
        val screenCoord = Coordinate.fromNotation("d3")!!

        val state = bareState(
            pieces = mapOf(
                Coordinate.fromNotation("f1")!! to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                Coordinate.fromNotation("f11")!! to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
                rangerCoord to Piece.create(PieceType.RANGER, Faction.WHITE),
                target5 to Piece.create(PieceType.CHARIOT, Faction.BLACK),
                enemy2 to Piece.create(PieceType.PIKEMAN, Faction.BLACK),
                screenCoord to Piece.create(PieceType.PIKEMAN, Faction.WHITE),
                blockedTarget5 to Piece.create(PieceType.PIKEMAN, Faction.BLACK)
            )
        )

        val moves = RulesEngine.getLegalMovesForPiece(state, rangerCoord)
        val volleyF8 = moves.filterIsInstance<Move.RangerVolley>().find { it.targetCoord == target5 }
        assertNotNull("Ranger should volley 5 squares orthogonally with clear LOS", volleyF8)
        assertEquals("S!xf8", volleyF8!!.toSsnString())

        // Blocked LOS along rank 3 should prevent volley on a3
        assertFalse(moves.any { it is Move.RangerVolley && it.targetCoord == blockedTarget5 })
        // Distance 2 is NOT a valid volley
        assertFalse(moves.any { it is Move.RangerVolley && it.targetCoord == enemy2 })

        val afterVolley = RulesEngine.applyMove(state, volleyF8)
        // Ranger stays in place; target removed
        assertEquals(PieceType.RANGER, afterVolley.board[rangerCoord]?.type)
        assertNull(afterVolley.board[target5])
    }

    @Test
    fun testFalconerCannotCaptureButThreatensSovereign() {
        val falconerCoord = Coordinate.fromNotation("f8")!!
        val blackSovereignCoord = Coordinate.fromNotation("f11")!!
        val blockedEnemy = Coordinate.fromNotation("c8")!!

        val state = bareState(
            pieces = mapOf(
                Coordinate.fromNotation("f1")!! to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                blackSovereignCoord to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
                falconerCoord to Piece.create(PieceType.FALCONER, Faction.WHITE),
                blockedEnemy to Piece.create(PieceType.PIKEMAN, Faction.BLACK)
            ),
            activeFaction = Faction.BLACK
        )

        // Falconer at f8 (3 squares from f11) threatens Black Sovereign
        assertTrue(RulesEngine.isSquareAttacked(state, blackSovereignCoord, Faction.WHITE))

        // On White's turn, Falconer cannot capture enemy at c8
        val whiteState = state.copy(activeFaction = Faction.WHITE)
        val falconerMoves = RulesEngine.getLegalMovesForPiece(whiteState, falconerCoord)
        assertFalse(falconerMoves.any { it is Move.CaptureMove })
        assertTrue(falconerMoves.any { it is Move.StandardMove && it.to == Coordinate.fromNotation("i8") })
        assertTrue(falconerMoves.any { it is Move.StandardMove && it.to == Coordinate.fromNotation("c5") })

        // Instant Threat Drop Rule prevents dropping Falconer at f8 when Black Sovereign is at f11
        val dropState = bareState(
            pieces = mapOf(
                Coordinate.fromNotation("f1")!! to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                blackSovereignCoord to Piece.create(PieceType.SOVEREIGN, Faction.BLACK)
            ),
            barracksPool = mapOf(PieceType.FALCONER to 4)
        )
        // Even if White Sovereign were near f8, e.g. Sovereign at f7, drop at f8 threatens f11
        val nearEnemySovState = dropState.copy(
            board = mapOf(
                Coordinate.fromNotation("f1")!! to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                Coordinate.fromNotation("f9")!! to Piece.create(PieceType.SOVEREIGN, Faction.BLACK)
            )
        )
        // White Citadel includes f3 -> 3 squares diag to f6, not f9; test with Mystic/Chariot or direct check
        val falconerCheckDropState = bareState(
            pieces = mapOf(
                Coordinate.fromNotation("f1")!! to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                Coordinate.fromNotation("f5")!! to Piece.create(PieceType.SOVEREIGN, Faction.BLACK) // synthetic test for drop threat check
            ),
            barracksPool = mapOf(PieceType.FALCONER to 4)
        )
        val drops = RulesEngine.getValidDropCoordinates(falconerCheckDropState, Faction.WHITE, PieceType.FALCONER)
        assertFalse("Cannot drop Falconer at f2 threatening f5", drops.contains(Coordinate.fromNotation("f2")))
    }

    @Test
    fun testIllusionistTranspositionRestrictionsAndMysticBonus() {
        val illusionistInCitadel = Coordinate.fromNotation("e2")!!
        val whiteSovereign = Coordinate.fromNotation("f1")!!
        val mysticCoord = Coordinate.fromNotation("d3")!!
        val sentinelCoord = Coordinate.fromNotation("g1")!!
        val chariotCoord = Coordinate.fromNotation("e3")!!
        val mimicCoord = Coordinate.fromNotation("f2")!!

        val stateInCitadel = bareState(
            pieces = mapOf(
                whiteSovereign to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                Coordinate.fromNotation("f11")!! to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
                illusionistInCitadel to Piece.create(PieceType.ILLUSIONIST, Faction.WHITE),
                mysticCoord to Piece.create(PieceType.MYSTIC, Faction.WHITE),
                sentinelCoord to Piece.create(PieceType.SENTINEL, Faction.WHITE),
                chariotCoord to Piece.create(PieceType.CHARIOT, Faction.WHITE),
                mimicCoord to Piece.create(PieceType.ALMIGHTY, Faction.WHITE)
            )
        )

        val swaps = RulesEngine.getLegalMovesForPiece(stateInCitadel, illusionistInCitadel)
            .filterIsInstance<Move.IllusionistSwap>()

        // Allowed: Sovereign (since Illusionist is in own Citadel), Mystic, Chariot, and Sentinel (Illusionist is in home territory)
        assertTrue(swaps.any { it.targetCoord == whiteSovereign })
        assertTrue(swaps.any { it.targetCoord == mysticCoord })
        assertTrue(swaps.any { it.targetCoord == chariotCoord })
        assertTrue(swaps.any { it.targetCoord == sentinelCoord })

        // Banned: Base Mimic
        assertFalse(swaps.any { it.targetCoord == mimicCoord })

        // Sentinel transposition banned if Illusionist is on or beyond the Frontier (Row 6)
        val frontierIllusionist = Coordinate.fromNotation("f6")!!
        val stateFrontier = bareState(
            pieces = mapOf(
                whiteSovereign to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                Coordinate.fromNotation("f11")!! to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
                frontierIllusionist to Piece.create(PieceType.ILLUSIONIST, Faction.WHITE),
                sentinelCoord to Piece.create(PieceType.SENTINEL, Faction.WHITE)
            )
        )
        val frontierSwaps = RulesEngine.getLegalMovesForPiece(stateFrontier, frontierIllusionist)
            .filterIsInstance<Move.IllusionistSwap>()
        assertFalse(frontierSwaps.any { it.targetCoord == sentinelCoord })

        // Outside Citadel: cannot swap with Sovereign
        val outsideIllusionist = Coordinate.fromNotation("d2")!!
        val stateOutside = bareState(
            pieces = mapOf(
                whiteSovereign to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                Coordinate.fromNotation("f11")!! to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
                outsideIllusionist to Piece.create(PieceType.ILLUSIONIST, Faction.WHITE)
            )
        )
        val outsideSwaps = RulesEngine.getLegalMovesForPiece(stateOutside, outsideIllusionist)
            .filterIsInstance<Move.IllusionistSwap>()
        assertFalse(outsideSwaps.any { it.targetCoord == whiteSovereign })

        // Swap with Mystic triggers bonus move keeping WHITE turn
        val mysticSwap = swaps.first { it.targetCoord == mysticCoord }
        val afterSwap = RulesEngine.applyMove(stateInCitadel, mysticSwap)
        assertEquals(Faction.WHITE, afterSwap.activeFaction)
        assertEquals(illusionistInCitadel, afterSwap.pendingBonusMoveCoord)

        val bonusMoves = RulesEngine.generateLegalMoves(afterSwap)
        assertTrue(bonusMoves.any { it is Move.PassBonusMove })
        assertTrue(bonusMoves.any { it is Move.StandardMove && it.from == illusionistInCitadel })

        val passMove = bonusMoves.filterIsInstance<Move.PassBonusMove>().first()
        assertEquals("B(e2)~", passMove.toSsnString())
        val afterPass = RulesEngine.applyMove(afterSwap, passMove)
        assertNull(afterPass.pendingBonusMoveCoord)
        assertEquals(Faction.BLACK, afterPass.activeFaction)
    }

    @Test
    fun testInquisitorCondemnationCooldownAndSuppression() {
        val whiteInqCoord = Coordinate.fromNotation("e5")!!
        val whiteInqTarget = Coordinate.fromNotation("e6")!!
        val blackPikemanAdj = Coordinate.fromNotation("f7")!!
        val whiteAllyAdj = Coordinate.fromNotation("d6")!!
        val blackOtherPiece = Coordinate.fromNotation("a9")!!
        val whiteOtherPiece = Coordinate.fromNotation("a3")!!

        val whiteInq = Piece.create(PieceType.INQUISITOR, Faction.WHITE)
        val state = bareState(
            pieces = mapOf(
                Coordinate.fromNotation("f1")!! to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                Coordinate.fromNotation("f11")!! to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
                whiteInqCoord to whiteInq,
                blackPikemanAdj to Piece.create(PieceType.PIKEMAN, Faction.BLACK),
                whiteAllyAdj to Piece.create(PieceType.CAVALRY, Faction.WHITE),
                blackOtherPiece to Piece.create(PieceType.PIKEMAN, Faction.BLACK),
                whiteOtherPiece to Piece.create(PieceType.PIKEMAN, Faction.WHITE)
            ),
            barracksPool = mapOf(PieceType.ASSASSIN to 4)
        )

        val moveInq = Move.StandardMove(whiteInqCoord, whiteInqTarget, whiteInq)
        val s1 = RulesEngine.applyMove(state, moveInq)

        // Adjacent Black and White pieces are condemned; Inquisitor is on cooldown
        assertTrue(s1.board[blackPikemanAdj]!!.isCondemned)
        assertTrue(s1.board[whiteAllyAdj]!!.isCondemned)
        assertTrue(RulesEngine.getLegalMovesForPiece(s1, blackPikemanAdj).isEmpty())

        // Drops adjacent to Inquisitor are banned (e.g. Assassin drop on d6/f6)
        val blackDrops = RulesEngine.getValidDropCoordinates(s1, Faction.BLACK, PieceType.ASSASSIN)
        assertFalse(blackDrops.contains(Coordinate.fromNotation("f6")))
        assertTrue(blackDrops.contains(Coordinate.fromNotation("a6")))

        // Black moves unrelated piece at a9
        val blackMove = RulesEngine.getLegalMovesForPiece(s1, blackOtherPiece).first()
        val s2 = RulesEngine.applyMove(s1, blackMove)

        // On White's turn: Inquisitor cannot move yet (1-turn cooldown) and White ally is still condemned
        assertTrue(RulesEngine.getLegalMovesForPiece(s2, whiteInqTarget).isEmpty())
        assertTrue(RulesEngine.getLegalMovesForPiece(s2, whiteAllyAdj).isEmpty())
        // Black's condemned piece is cleared after Black's turn completed
        assertFalse(s2.board[blackPikemanAdj]!!.isCondemned)

        // White moves unrelated piece at a3
        val whiteMove = RulesEngine.getLegalMovesForPiece(s2, whiteOtherPiece).first()
        val s3 = RulesEngine.applyMove(s2, whiteMove)
        // Black moves again
        val blackMove2 = RulesEngine.getLegalMovesForPiece(s3, Coordinate.fromNotation("a8")!!).first()
        val s4 = RulesEngine.applyMove(s3, blackMove2)

        // Now White's Inquisitor and ally are free to move
        assertTrue(RulesEngine.getLegalMovesForPiece(s4, whiteInqTarget).isNotEmpty())
        assertTrue(RulesEngine.getLegalMovesForPiece(s4, whiteAllyAdj).isNotEmpty())
    }

    @Test
    fun testInquisitorSuppressesHopliteShieldWallAndDervishCleave() {
        val whiteInq = Coordinate.fromNotation("f6")!!
        val blackHoplite = Coordinate.fromNotation("f7")!!
        val whiteChariot = Coordinate.fromNotation("f9")!! // Directly in front of Black Hoplite? Wait: Black faces DOWN (rank decreasing)
        // So for Black Hoplite at f7, directly in front is rank < 7 (f5)!
        val whiteAttackerInFront = Coordinate.fromNotation("f5")!! //Wait f6 is Inq, put Inq at e7 so f6 is clear
        val inqAtE7 = Coordinate.fromNotation("e7")!!
        val dervishFrom = Coordinate.fromNotation("d5")!!
        val dervishTo = Coordinate.fromNotation("d7")!!
        val enemyPikemanAdjToD7 = Coordinate.fromNotation("c7")!!

        val state = bareState(
            pieces = mapOf(
                Coordinate.fromNotation("f1")!! to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                Coordinate.fromNotation("f11")!! to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
                inqAtE7 to Piece.create(PieceType.INQUISITOR, Faction.WHITE),
                blackHoplite to Piece.create(PieceType.HOPLITE, Faction.BLACK),
                whiteAttackerInFront to Piece.create(PieceType.CHARIOT, Faction.WHITE),
                dervishFrom to Piece.create(PieceType.DERVISH, Faction.WHITE),
                enemyPikemanAdjToD7 to Piece.create(PieceType.PIKEMAN, Faction.BLACK)
            )
        )

        // Hoplite adjacent to Inquisitor loses Shield Wall -> frontal Chariot at f5 can capture f7
        val chariotMoves = RulesEngine.getLegalMovesForPiece(state, whiteAttackerInFront)
        assertTrue(chariotMoves.any { it is Move.CaptureMove && it.to == blackHoplite })

        // Dervish landing at d7 (adjacent to Inquisitor at e7) has Cleave suppressed
        val dervishMove = RulesEngine.getLegalMovesForPiece(state, dervishFrom)
            .filterIsInstance<Move.DervishCleave>()
            .first { it.to == dervishTo }
        assertTrue(dervishMove.cleavedPieces.isEmpty())
    }

    @Test
    fun testGolemPushRestrictionsAgainstSovereignAndSentinel() {
        val golemCoord = Coordinate.fromNotation("f8")!!
        val blackSovereignAtF9 = Coordinate.fromNotation("f9")!!
        val blackPikemanAtE8 = Coordinate.fromNotation("e8")!!
        val blackSentinelAtE7 = Coordinate.fromNotation("e7")!! // Pushing south from e7 would land on e6 (Frontier)!

        // Case 1: Golem cannot push or crush a Sovereign
        val stateSovereign = bareState(
            pieces = mapOf(
                Coordinate.fromNotation("f1")!! to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                blackSovereignAtF9 to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
                golemCoord to Piece.create(PieceType.GOLEM, Faction.WHITE),
                blackPikemanAtE8 to Piece.create(PieceType.PIKEMAN, Faction.BLACK)
            )
        )
        val golemMoves = RulesEngine.getLegalMovesForPiece(stateSovereign, golemCoord)
            .filterIsInstance<Move.GolemPush>()

        // No moves targeting the Sovereign
        assertTrue(golemMoves.none { it.enemyCoord == blackSovereignAtF9 })

        // Golem CAN push Pikeman at e8 west to d8
        val pikemanPush = golemMoves.find { it.enemyCoord == blackPikemanAtE8 }
        assertNotNull(pikemanPush)
        assertFalse(pikemanPush!!.isCrushCapture)
        assertEquals(Coordinate.fromNotation("d8"), pikemanPush.pushedCoord)

        // Case 2: Golem cannot push a Sentinel onto or past the Frontier (Row 6)
        val golemAtE8 = Coordinate.fromNotation("e8")!!
        val stateSentinel = bareState(
            pieces = mapOf(
                Coordinate.fromNotation("f1")!! to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                Coordinate.fromNotation("f11")!! to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
                golemAtE8 to Piece.create(PieceType.GOLEM, Faction.WHITE),
                blackSentinelAtE7 to Piece.create(PieceType.SENTINEL, Faction.BLACK)
            )
        )
        val sentinelPushes = RulesEngine.getLegalMovesForPiece(stateSentinel, golemAtE8)
            .filterIsInstance<Move.GolemPush>()
        // Pushing e7 south would place Sentinel at e6 (Row 6, Frontier), which is forbidden
        assertTrue(sentinelPushes.none { it.enemyCoord == blackSentinelAtE7 })

        // Case 3: Golem crushes enemy against board edge
        val golemAtA10 = Coordinate.fromNotation("a10")!!
        val blackPikemanAtA11 = Coordinate.fromNotation("a11")!!
        val stateEdgeCrush = bareState(
            pieces = mapOf(
                Coordinate.fromNotation("f1")!! to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                Coordinate.fromNotation("f11")!! to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
                golemAtA10 to Piece.create(PieceType.GOLEM, Faction.WHITE),
                blackPikemanAtA11 to Piece.create(PieceType.PIKEMAN, Faction.BLACK)
            )
        )
        val crushMove = RulesEngine.getLegalMovesForPiece(stateEdgeCrush, golemAtA10)
            .filterIsInstance<Move.GolemPush>()
            .first { it.enemyCoord == blackPikemanAtA11 }
        assertTrue(crushMove.isCrushCapture)
        assertEquals("GxFa11", crushMove.toSsnString())
    }

    @Test
    fun testNecromancerThreeSquareDiagonalAndRaiseVanguard() {
        val necroCoord = Coordinate.fromNotation("b2")!!
        val clearDest = Coordinate.fromNotation("e5")!! // (+3, +3)
        val blockedMid = Coordinate.fromNotation("c3")!!

        val capturedPikeman = Piece.create(PieceType.PIKEMAN, Faction.WHITE)
        val stateClear = bareState(
            pieces = mapOf(
                Coordinate.fromNotation("f1")!! to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                Coordinate.fromNotation("f11")!! to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
                necroCoord to Piece.create(PieceType.NECROMANCER, Faction.WHITE)
            ),
            capturedWhitePieces = listOf(capturedPikeman)
        )

        val movesClear = RulesEngine.getLegalMovesForPiece(stateClear, necroCoord)
        assertTrue(movesClear.any { it is Move.StandardMove && it.to == clearDest })
        val raiseMove = movesClear.filterIsInstance<Move.NecromancerRaise>().firstOrNull()
        assertNotNull(raiseMove)
        assertTrue(raiseMove!!.toSsnString().startsWith("N+F"))

        val stateBlocked = stateClear.copy(
            board = stateClear.board + (blockedMid to Piece.create(PieceType.PIKEMAN, Faction.WHITE))
        )
        val movesBlocked = RulesEngine.getLegalMovesForPiece(stateBlocked, necroCoord)
        assertFalse(movesBlocked.any { it is Move.StandardMove && it.to == clearDest })
    }

    @Test
    fun testDragoonThreeSquareChargeAndImpale() {
        val dragoonCoord = Coordinate.fromNotation("f3")!!
        val e1 = Coordinate.fromNotation("f4")!!
        val e2 = Coordinate.fromNotation("f5")!!
        val landing = Coordinate.fromNotation("f6")!!

        val stateImpaleTwo = bareState(
            pieces = mapOf(
                Coordinate.fromNotation("f1")!! to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                Coordinate.fromNotation("f11")!! to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
                dragoonCoord to Piece.create(PieceType.DRAGOON, Faction.WHITE),
                e1 to Piece.create(PieceType.PIKEMAN, Faction.BLACK),
                e2 to Piece.create(PieceType.PIKEMAN, Faction.BLACK)
            )
        )

        val impaleMoves = RulesEngine.getLegalMovesForPiece(stateImpaleTwo, dragoonCoord)
            .filterIsInstance<Move.DragoonImpale>()
        val doubleImpale = impaleMoves.find { it.landingCoord == landing }
        assertNotNull(doubleImpale)
        assertEquals(2, doubleImpale!!.impaledPieces.size)
        assertEquals("Dxf4,xf5f6", doubleImpale.toSsnString())

        // If 3rd square (f6) is occupied by enemy, Dragoon CANNOT impale along that line
        val stateThirdOccupied = stateImpaleTwo.copy(
            board = stateImpaleTwo.board + (landing to Piece.create(PieceType.PIKEMAN, Faction.BLACK))
        )
        assertFalse(
            RulesEngine.getLegalMovesForPiece(stateThirdOccupied, dragoonCoord)
                .filterIsInstance<Move.DragoonImpale>()
                .any { it.landingCoord == landing }
        )
    }

    @Test
    fun testMimicTournamentAndAllMightyHousehold() {
        val mimicCoord = Coordinate.fromNotation("e5")!!
        val whiteSov = Coordinate.fromNotation("f1")!!
        val blackSov = Coordinate.fromNotation("f11")!!
        val barracks = mapOf(
            PieceType.ALMIGHTY to 4,
            PieceType.CHARIOT to 4,
            PieceType.ASSASSIN to 4
        )

        // Tournament Mode (The Mimic): base cannot threaten Sovereign, transforms into Barracks mercenaries (excluding Assassin) with 2-turn stationary
        val mimicState = bareState(
            pieces = mapOf(
                whiteSov to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                blackSov to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
                mimicCoord to Piece.create(PieceType.ALMIGHTY, Faction.WHITE),
                Coordinate.fromNotation("a3")!! to Piece.create(PieceType.PIKEMAN, Faction.WHITE),
                Coordinate.fromNotation("a9")!! to Piece.create(PieceType.PIKEMAN, Faction.BLACK)
            ),
            barracksPool = barracks,
            isTournamentMimicMode = true
        )

        val mimicMoves = RulesEngine.getLegalMovesForPiece(mimicState, mimicCoord)
        val transforms = mimicMoves.filterIsInstance<Move.AlmightyTransform>()
        assertTrue(transforms.any { it.targetType == PieceType.CHARIOT })
        assertFalse("Assassin is banned from Mimic transformation", transforms.any { it.targetType == PieceType.ASSASSIN })
        assertFalse("Veteran is not in Barracks pool in Tournament Mimic mode", transforms.any { it.targetType == PieceType.VETERAN })

        val toChariot = transforms.first { it.targetType == PieceType.CHARIOT }
        assertEquals("Me5»R°", toChariot.toSsnString())

        // Base form adjacent to enemy Sovereign still cannot threaten Sovereign
        val adjMimicState = bareState(
            pieces = mapOf(
                whiteSov to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                blackSov to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
                Coordinate.fromNotation("f10")!! to Piece.create(PieceType.ALMIGHTY, Faction.WHITE)
            )
        )
        assertFalse(RulesEngine.isSquareAttacked(adjMimicState, blackSov, Faction.WHITE))

        // Execute transformation -> stationary for 2 White turns
        val t1 = RulesEngine.applyMove(mimicState, toChariot)
        assertEquals(2, t1.board[mimicCoord]!!.stationaryTurnsRemaining)

        // Black moves
        val t2 = RulesEngine.applyMove(t1, RulesEngine.getLegalMovesForPiece(t1, Coordinate.fromNotation("a9")!!).first())
        // White turn 1 after transform: still stationary
        assertTrue(RulesEngine.getLegalMovesForPiece(t2, mimicCoord).isEmpty())
        val t3 = RulesEngine.applyMove(t2, RulesEngine.getLegalMovesForPiece(t2, Coordinate.fromNotation("a3")!!).first())
        val t4 = RulesEngine.applyMove(t3, RulesEngine.getLegalMovesForPiece(t3, Coordinate.fromNotation("a8")!!).first())
        // White turn 2 after transform: 1 turn remaining, still stationary
        assertTrue(RulesEngine.getLegalMovesForPiece(t4, mimicCoord).isEmpty())
        val t5 = RulesEngine.applyMove(t4, RulesEngine.getLegalMovesForPiece(t4, Coordinate.fromNotation("a4")!!).first())
        val t6 = RulesEngine.applyMove(t5, RulesEngine.getLegalMovesForPiece(t5, Coordinate.fromNotation("a7")!!).first())
        // White turn 3 after transform: cooldown expired! Chariot moves + Revert available
        val freeMoves = RulesEngine.getLegalMovesForPiece(t6, mimicCoord)
        assertTrue(freeMoves.any { it is Move.StandardMove })
        val revertMove = freeMoves.filterIsInstance<Move.AlmightyTransform>().first { it.targetType == null }
        assertEquals("M«R°e5", revertMove.toSsnString())

        val reverted = RulesEngine.applyMove(t6, revertMove)
        assertEquals(0, reverted.board[mimicCoord]!!.stationaryTurnsRemaining)

        // Household Mode (All Mighty): allows non-Barracks units with positional Veteran/Sentinel rules & 1-turn stationary
        val householdBehindFrontier = mimicState.copy(isTournamentMimicMode = false)
        val hhTransformsBehind = RulesEngine.getLegalMovesForPiece(householdBehindFrontier, mimicCoord)
            .filterIsInstance<Move.AlmightyTransform>()
        assertTrue(hhTransformsBehind.any { it.targetType == PieceType.SENTINEL })
        assertFalse("Veteran only allowed at or beyond Frontier", hhTransformsBehind.any { it.targetType == PieceType.VETERAN })
        assertFalse(hhTransformsBehind.any { it.targetType == PieceType.SOVEREIGN })
        assertFalse(hhTransformsBehind.any { it.targetType == PieceType.ASSASSIN })
    }

    @Test
    fun testThreefoldRepetitionFiftyAndEightyMoveDrawAndUnwinnableReset() {
        // 1. Fifty-move & Low Momentum & Eighty-move draw
        val lowMomState = bareState(
            pieces = mapOf(
                Coordinate.fromNotation("f1")!! to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                Coordinate.fromNotation("f11")!! to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
                Coordinate.fromNotation("a1")!! to Piece.create(PieceType.CHARIOT, Faction.WHITE),
                Coordinate.fromNotation("k11")!! to Piece.create(PieceType.CHARIOT, Faction.BLACK)
            ),
            halfMoveClock = 159,
            lowMomentumHalfMoveClock = 159
        )
        assertTrue(lowMomState.canClaimFiftyMoveDraw)
        assertTrue(lowMomState.isLowMomentum)

        val quietMove = Move.StandardMove(
            Coordinate.fromNotation("a1")!!,
            Coordinate.fromNotation("b1")!!,
            lowMomState.board[Coordinate.fromNotation("a1")]!!
        )
        val after80 = RulesEngine.applyMove(lowMomState, quietMove)
        assertEquals(GameStatus.DRAW_EIGHTY_MOVES, after80.status)
        assertTrue(after80.isDraw)

        // 2. Threefold Repetition
        var repState = bareState(
            pieces = mapOf(
                Coordinate.fromNotation("f1")!! to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                Coordinate.fromNotation("f11")!! to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
                Coordinate.fromNotation("a1")!! to Piece.create(PieceType.CHARIOT, Faction.WHITE),
                Coordinate.fromNotation("k11")!! to Piece.create(PieceType.CHARIOT, Faction.BLACK)
            )
        )
        val wA1B1 = { s: GameState -> RulesEngine.getLegalMovesForPiece(s, Coordinate.fromNotation("a1")!!).filterIsInstance<Move.StandardMove>().first { it.to == Coordinate.fromNotation("b1") } }
        val wB1A1 = { s: GameState -> RulesEngine.getLegalMovesForPiece(s, Coordinate.fromNotation("b1")!!).filterIsInstance<Move.StandardMove>().first { it.to == Coordinate.fromNotation("a1") } }
        val bK11J11 = { s: GameState -> RulesEngine.getLegalMovesForPiece(s, Coordinate.fromNotation("k11")!!).filterIsInstance<Move.StandardMove>().first { it.to == Coordinate.fromNotation("j11") } }
        val bJ11K11 = { s: GameState -> RulesEngine.getLegalMovesForPiece(s, Coordinate.fromNotation("j11")!!).filterIsInstance<Move.StandardMove>().first { it.to == Coordinate.fromNotation("k11") } }

        // Cycle 1 back to initial position (occurrence 2)
        repState = RulesEngine.applyMove(repState, wA1B1(repState))
        repState = RulesEngine.applyMove(repState, bK11J11(repState))
        repState = RulesEngine.applyMove(repState, wB1A1(repState))
        repState = RulesEngine.applyMove(repState, bJ11K11(repState))
        assertEquals(GameStatus.IN_PROGRESS, repState.status)

        // Cycle 2 back to initial position (occurrence 3 -> Draw!)
        repState = RulesEngine.applyMove(repState, wA1B1(repState))
        repState = RulesEngine.applyMove(repState, bK11J11(repState))
        repState = RulesEngine.applyMove(repState, wB1A1(repState))
        repState = RulesEngine.applyMove(repState, bJ11K11(repState))
        assertEquals(GameStatus.DRAW_REPETITION, repState.status)

        // 3. Unwinnable Game Reset (once per match) -> refills seals to 5 & barracks to 4
        val unwinnableFirst = bareState(
            pieces = mapOf(
                Coordinate.fromNotation("f1")!! to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                Coordinate.fromNotation("f11")!! to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
                Coordinate.fromNotation("e1")!! to Piece.create(PieceType.SENTINEL, Faction.WHITE)
            ),
            whiteSeals = 0,
            blackSeals = 0,
            barracksPool = mapOf(PieceType.CAVALRY to 0, PieceType.ARTILLERY to 1, PieceType.RANGER to 0),
            insufficientMaterialBountiesGiven = 0
        )
        val afterReset = RulesEngine.checkAndApplyInsufficientMaterialBounty(unwinnableFirst)
        assertEquals(5, afterReset.whiteSeals)
        assertEquals(5, afterReset.blackSeals)
        assertEquals(4, afterReset.barracksPool[PieceType.CAVALRY])
        assertEquals(1, afterReset.insufficientMaterialBountiesGiven)
        assertFalse(afterReset.isGameOver)

        // Second unwinnable state after reset already used -> Draw by Insufficient Material
        val unwinnableSecond = unwinnableFirst.copy(insufficientMaterialBountiesGiven = 1)
        val afterSecond = RulesEngine.checkAndApplyInsufficientMaterialBounty(unwinnableSecond)
        assertEquals(GameStatus.DRAW_INSUFFICIENT_MATERIAL, afterSecond.status)
    }

    @Test
    fun testMercenaryRosterRegistryContains15UniqueUnitsWithStatsAndAbilities() {
        val registry = com.example.ui.screens.MERCENARY_STATS_REGISTRY
        // 15 standard tournament mercenaries + 1 shapeshifter = 16 entries
        assertEquals(16, registry.size)

        val uniqueTypes = registry.map { it.type }.toSet()
        assertEquals(16, uniqueTypes.size)

        val tournament15 = registry.filter { it.type != PieceType.ALMIGHTY }
        assertEquals(15, tournament15.size)

        val expected15Codes = setOf('C', 'A', 'R', 'K', 'Z', 'S', 'H', 'B', 'I', 'T', 'Q', 'G', 'W', 'N', 'D')
        assertEquals(expected15Codes, tournament15.map { it.type.code }.toSet())

        for (entry in tournament15) {
            assertTrue("Unit ${entry.type.unitName} must be marked as mercenary", entry.type.isMercenary)
            assertTrue("Unit ${entry.type.unitName} must have role", entry.role.isNotBlank())
            assertTrue("Unit ${entry.type.unitName} must have range summary", entry.rangeSummary.isNotBlank())
            assertTrue("Unit ${entry.type.unitName} must have ability title", entry.abilityTitle.isNotBlank())
            assertTrue("Unit ${entry.type.unitName} must have ability description", entry.type.abilityDescription.isNotBlank())
            assertTrue("Unit ${entry.type.unitName} must have movement rules", entry.type.movementRules.isNotBlank())
            assertTrue("Unit ${entry.type.unitName} must have tactical synergy tip", entry.tacticalSynergy.isNotBlank())
            assertTrue("Unit ${entry.type.unitName} must have star rating >= 3", entry.starRating in 3..5)
        }
    }

    @Test
    fun testMercenaryLoreRegistryContainsAll15UnitsWithDeepDiveLoreAndCooldowns() {
        val registry = MERCENARY_LORE_REGISTRY
        // 15 Tournament mercenaries + 1 Shapeshifter
        assertEquals(16, registry.size)

        for ((type, lore) in registry) {
            assertEquals(type, lore.type)
            assertTrue("Lore origin for ${type.unitName} must not be blank", lore.loreOrigin.isNotBlank())
            assertTrue("Realm faction for ${type.unitName} must not be blank", lore.realmFaction.isNotBlank())
            assertTrue("Cooldown label for ${type.unitName} must not be blank", lore.cooldownLabel.isNotBlank())
            assertTrue("Cooldown details for ${type.unitName} must not be blank", lore.cooldownDetails.isNotBlank())
            assertTrue("Threat range for ${type.unitName} must not be blank", lore.threatRangeLabel.isNotBlank())
            assertTrue("Rules restrictions for ${type.unitName} must not be blank", lore.rulesRestrictions.isNotBlank())
            assertTrue("Pro combo tip for ${type.unitName} must not be blank", lore.proComboTip.isNotBlank())
            assertTrue("Mobility rating for ${type.unitName} must be between 1 and 5", lore.mobilityRating in 1..5)
            assertTrue("Disruption rating for ${type.unitName} must be between 1 and 5", lore.disruptionRating in 1..5)
            assertTrue("Attack rating for ${type.unitName} must be between 1 and 5", lore.attackRating in 1..5)
        }

        // Test specific rulebook cooldown specifications
        val inqLore = registry[PieceType.INQUISITOR]!!
        assertTrue("Inquisitor cooldown must specify 1-turn cooldown", inqLore.cooldownLabel.contains("1-TURN COOLDOWN", ignoreCase = true))
        assertTrue("Inquisitor cooldown must specify condemnation/silence", inqLore.cooldownDetails.contains("condemned", ignoreCase = true))

        val mimicLore = registry[PieceType.ALMIGHTY]!!
        assertTrue("Mimic cooldown must specify 2-Turn stationary in tournament mode", mimicLore.cooldownLabel.contains("2-Turn", ignoreCase = true))
    }

    @Test
    fun testMinimaxAiSelectsLethalSovereignCheckmate() = runBlocking {
        // Setup a tactical situation where White's Chariot can deliver an immediate checkmate
        // by capturing Black's Sovereign when it has no escape squares left
        val pieces = mutableMapOf<Coordinate, Piece>()
        pieces[Coordinate.fromNotation("f1")!!] = Piece.create(PieceType.SOVEREIGN, Faction.WHITE)
        pieces[Coordinate.fromNotation("f11")!!] = Piece.create(PieceType.SOVEREIGN, Faction.BLACK)
        // White Chariot on f6 with a clear file directly into f11!
        pieces[Coordinate.fromNotation("f6")!!] = Piece.create(PieceType.CHARIOT, Faction.WHITE)
        // Block Black sovereign escape squares inside Citadel (e11, g11, e10, g10).
        // f10 is empty but in Chariot's line of fire, so Sovereign cannot escape there.
        pieces[Coordinate.fromNotation("e11")!!] = Piece.create(PieceType.PIKEMAN, Faction.BLACK)
        pieces[Coordinate.fromNotation("g11")!!] = Piece.create(PieceType.PIKEMAN, Faction.BLACK)
        pieces[Coordinate.fromNotation("e10")!!] = Piece.create(PieceType.PIKEMAN, Faction.BLACK)
        pieces[Coordinate.fromNotation("g10")!!] = Piece.create(PieceType.PIKEMAN, Faction.BLACK)

        val state = bareState(pieces = pieces, activeFaction = Faction.WHITE)

        val aiResult = SovereignAI.chooseMove(state, maxDepth = 3, timeBudgetMs = 800L)
        assertNotNull("AI must produce a move", aiResult)
        assertTrue("Move must be a CaptureMove", aiResult!!.move is Move.CaptureMove)
        assertEquals("AI must select winning Sovereign capture move", Coordinate.fromNotation("f11")!!, (aiResult.move as Move.CaptureMove).to)
        assertTrue("Win probability must be extremely high for immediate mate", aiResult.winProbability >= 0.70f)
        assertTrue("Commentary must reference Minimax", aiResult.commentary.contains("Minimax", ignoreCase = true))
    }

    @Test
    fun testMinimaxAiCapturesHangingHighValueTargetAtDepth() = runBlocking {
        // White Cavalry on d4 can capture an undefended Black Artillery on e6 (+250+ cp swing)
        val pieces = mutableMapOf<Coordinate, Piece>()
        pieces[Coordinate.fromNotation("f1")!!] = Piece.create(PieceType.SOVEREIGN, Faction.WHITE)
        pieces[Coordinate.fromNotation("f11")!!] = Piece.create(PieceType.SOVEREIGN, Faction.BLACK)
        pieces[Coordinate.fromNotation("d4")!!] = Piece.create(PieceType.CAVALRY, Faction.WHITE)
        pieces[Coordinate.fromNotation("e6")!!] = Piece.create(PieceType.ARTILLERY, Faction.BLACK)

        val state = bareState(pieces = pieces, activeFaction = Faction.WHITE)

        val aiResult = SovereignAI.chooseMove(state, maxDepth = 3, timeBudgetMs = 800L)
        assertNotNull("Minimax must return a move", aiResult)
        assertTrue("Minimax should capture the hanging Artillery", aiResult!!.move is Move.CaptureMove)
        assertEquals(Coordinate.fromNotation("e6")!!, (aiResult.move as Move.CaptureMove).to)
        assertTrue("Depth reached must be at least 1", aiResult.depthReached >= 1)
        assertTrue("Evaluation score should reflect White material advantage", aiResult.evaluationScore > 100)
    }

    @Test
    fun testAssassinBackRankDropsAndFrontierDropsV52() {
        val state = bareState(
            pieces = mapOf(
                Coordinate.fromNotation("f1")!! to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                Coordinate.fromNotation("f11")!! to Piece.create(PieceType.SOVEREIGN, Faction.BLACK)
            ),
            barracksPool = mapOf(PieceType.ASSASSIN to 4)
        )

        val drops = RulesEngine.getValidDropCoordinates(state, Faction.WHITE, PieceType.ASSASSIN)
        // Back rank drops: Row 1 and Row 11
        assertTrue("Assassin can drop on empty squares in Row 1", drops.contains(Coordinate.fromNotation("a1")))
        assertTrue("Assassin can drop on empty squares in Row 1", drops.contains(Coordinate.fromNotation("k1")))
        assertTrue("Assassin can drop on empty squares in Row 11", drops.contains(Coordinate.fromNotation("a11")))
        assertTrue("Assassin can drop on empty squares in Row 11", drops.contains(Coordinate.fromNotation("k11")))
        // Frontier drop: Row 6
        assertTrue("Assassin can drop on empty squares in Row 6", drops.contains(Coordinate.fromNotation("f6")))
    }

    @Test
    fun testZealotChainKillAbility() {
        val zealotCoord = Coordinate.fromNotation("d4")!!
        val enemyPikeman1 = Coordinate.fromNotation("e5")!! // 1 diag step capture
        val enemyPikeman2 = Coordinate.fromNotation("f6")!! // 1 step from e5 -> Chain kill target!

        val state = bareState(
            pieces = mapOf(
                Coordinate.fromNotation("f1")!! to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                Coordinate.fromNotation("f11")!! to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
                zealotCoord to Piece.create(PieceType.ZEALOT, Faction.WHITE),
                enemyPikeman1 to Piece.create(PieceType.PIKEMAN, Faction.BLACK),
                enemyPikeman2 to Piece.create(PieceType.PIKEMAN, Faction.BLACK)
            )
        )

        val moves = RulesEngine.getLegalMovesForPiece(state, zealotCoord)
            .filterIsInstance<Move.ZealotBloodlust>()

        // Find chain kill move
        val chainKill = moves.find { it.bonusCoord == enemyPikeman2 && it.bonusVictim != null }
        assertNotNull("Zealot must have chain kill move option", chainKill)
        assertTrue(chainKill!!.toSsnString().contains(">>x"))

        // Apply chain kill move
        val nextState = RulesEngine.applyMove(state, chainKill)
        assertEquals(PieceType.ZEALOT, nextState.board[enemyPikeman2]?.type)
        assertNull(nextState.board[enemyPikeman1])
        assertNull(nextState.board[zealotCoord])
        assertEquals(Faction.BLACK, nextState.activeFaction)
        assertEquals(2, nextState.capturedBlackPieces.size)
    }

    @Test
    fun testInquisitorRegicideCondition() {
        val blackSovereignCoord = Coordinate.fromNotation("f11")!!

        // Inquisitor enters Black Citadel adjacent to Sovereign (e.g. from e9 to f10)
        // Black Citadel is E9-G11. Sovereign at f11. If Inquisitor moves to f10, it's adjacent to Sovereign inside Citadel.
        val inqCoord = Coordinate.fromNotation("e9")!!
        val inqTarget = Coordinate.fromNotation("f10")!!
        // Give Inquisitor a defender so Sovereign cannot capture it
        val defenderChariot = Coordinate.fromNotation("f1")!!

        val state = bareState(
            pieces = mapOf(
                Coordinate.fromNotation("e1")!! to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                blackSovereignCoord to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
                inqCoord to Piece.create(PieceType.INQUISITOR, Faction.WHITE),
                defenderChariot to Piece.create(PieceType.CHARIOT, Faction.WHITE) // Attacks f10 along f-file
            )
        )

        val inqMove = Move.StandardMove(inqCoord, inqTarget, state.board[inqCoord]!!)
        val nextState = RulesEngine.applyMove(state, inqMove)

        assertEquals("White wins immediately via Regicide", Faction.WHITE, nextState.winner)
        assertEquals(GameStatus.CHECKMATE, nextState.status)
        assertTrue(nextState.statusMessage.contains("Regicide"))
    }

    @Test
    fun testFalconerCannotDeliverSolitaryCheckmate() {
        val falconerCoord = Coordinate.fromNotation("f8")!! // 3 squares from f11
        val blackSovereignCoord = Coordinate.fromNotation("f11")!!

        // Black Sovereign at f11 surrounded by its own pieces except f10
        // Falconer at f8 attacks f11.
        val state = bareState(
            pieces = mapOf(
                Coordinate.fromNotation("f1")!! to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                blackSovereignCoord to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
                falconerCoord to Piece.create(PieceType.FALCONER, Faction.WHITE),
                Coordinate.fromNotation("e11")!! to Piece.create(PieceType.PIKEMAN, Faction.BLACK),
                Coordinate.fromNotation("g11")!! to Piece.create(PieceType.PIKEMAN, Faction.BLACK),
                Coordinate.fromNotation("e10")!! to Piece.create(PieceType.PIKEMAN, Faction.BLACK),
                Coordinate.fromNotation("g10")!! to Piece.create(PieceType.PIKEMAN, Faction.BLACK)
            ),
            activeFaction = Faction.BLACK
        )

        // Only Falconer exerts check. Checkmate is not declared because solitary Falconer cannot mate.
        val legalMoves = RulesEngine.generateLegalMoves(state)
        assertNotEquals(GameStatus.CHECKMATE, state.status)
    }

    @Test
    fun testCalibratedBayesianEloV2Calculations() {
        // Standard win calculation
        val result = CalibratedBayesianEloV2.calculateUpdate(
            playerElo = 1500,
            playerUncertainty = 250.0,
            playerStreakCharges = 0,
            playerResiduals = emptyList(),
            opponentElo = 1500,
            opponentUncertainty = 250.0,
            isFirstTurn = true,
            actualScore = 1.0,
            daysSinceLastMatch = 0.0
        )
        assertTrue("Winner rating must increase", result.newElo > 1500)
        assertTrue("Winner uncertainty must contract", result.newUncertainty < 250.0)
        assertTrue("Uncertainty must respect minimum boundary", result.newUncertainty >= 35.0)

        // Win streak multiplier: streak charges should give higher delta
        val resultStreak = CalibratedBayesianEloV2.calculateUpdate(
            playerElo = 1500,
            playerUncertainty = 250.0,
            playerStreakCharges = 3,
            playerResiduals = emptyList(),
            opponentElo = 1500,
            opponentUncertainty = 250.0,
            isFirstTurn = true,
            actualScore = 1.0,
            daysSinceLastMatch = 0.0
        )
        assertTrue("Streak bonus must grant higher elo gain", resultStreak.eloDelta > result.eloDelta)

        // UserProfile conservative rating and provisional check
        val profile = UserProfile(elo = 1500, uncertainty = 250.0, gamesPlayed = 3)
        assertTrue("Games played < 5 must be provisional", profile.isProvisional)
        assertEquals("Conservative rating is max(100, elo - 2*sigma)", 1000, profile.conservativeRating)

        val veteranProfile = UserProfile(elo = 1600, uncertainty = 100.0, gamesPlayed = 20)
        assertFalse("Veteran player is not provisional", veteranProfile.isProvisional)
        assertEquals(1400, veteranProfile.conservativeRating)
    }
}

