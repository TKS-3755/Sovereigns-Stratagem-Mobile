package com.example

import com.example.engine.RulesEngine
import com.example.engine.SovereignAI
import com.example.firestore.CalibratedBayesianEloV2
import com.example.firestore.UserProfile
import com.example.model.*
import com.example.ui.components.MERCENARY_LORE_REGISTRY
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class SovereignGameTest {

    private fun bareState(
        pieces: Map<Coordinate, Piece>,
        activeFaction: Faction = Faction.WHITE,
        whiteSeals: Int = Coordinate.MAX_SEALS,
        blackSeals: Int = Coordinate.MAX_SEALS,
        barracksPool: Map<PieceType, Int> = mapOf(
            PieceType.CAVALRY to 4,
            PieceType.ARTILLERY to 4,
            PieceType.RANGER to 4,
            PieceType.COMMANDER to 4
        ),
        capturedWhitePieces: List<Piece> = emptyList(),
        capturedBlackPieces: List<Piece> = emptyList(),
        isTournamentMimicMode: Boolean = true,
        halfMoveClock: Int = 0,
        lowMomentumHalfMoveClock: Int = 0,
        insufficientMaterialBountiesGiven: Int = 0,
        activeMines: List<FrontierMine> = emptyList(),
        frontierTidesEnabled: Boolean = true,
        goldenTideClaimedCycles: Set<String> = emptySet(),
        plyCount: Int = 0
    ): GameState {
        val dummyMover = pieces.values.firstOrNull() ?: Piece.create(PieceType.PIKEMAN, Faction.WHITE)
        val syntheticHistory = if (plyCount > 0) {
            List(plyCount) { Move.PassBonusMove(Coordinate(0, 0), dummyMover.faction) }
        } else {
            emptyList()
        }
        val base = GameState(
            board = pieces,
            activeFaction = activeFaction,
            whiteSeals = whiteSeals,
            blackSeals = blackSeals,
            barracksPool = barracksPool,
            moveHistory = syntheticHistory,
            capturedWhitePieces = capturedWhitePieces,
            capturedBlackPieces = capturedBlackPieces,
            isTournamentMimicMode = isTournamentMimicMode,
            halfMoveClock = halfMoveClock,
            lowMomentumHalfMoveClock = lowMomentumHalfMoveClock,
            insufficientMaterialBountiesGiven = insufficientMaterialBountiesGiven,
            activeMines = activeMines,
            frontierTidesEnabled = frontierTidesEnabled,
            goldenTideClaimedCycles = goldenTideClaimedCycles
        )
        return base.copy(positionHistory = mapOf(base.toPositionKey() to 1))
    }

    @Test
    fun testInitial21x21SetupCitadelsAlternatingPikemenAndKShield() {
        val state = GameState.createInitial()
        assertEquals(Faction.WHITE, state.activeFaction)
        assertEquals(8, state.whiteSeals)
        assertEquals(8, state.blackSeals)
        assertEquals(4, state.barracksPool.size)
        assertEquals(16, state.barracksPool.values.sum())
        assertTrue(state.frontierTidesEnabled)

        // Sovereigns in exact back-center File K
        val whiteSovereign = state.getSovereignCoord(Faction.WHITE)
        val blackSovereign = state.getSovereignCoord(Faction.BLACK)
        assertEquals(Coordinate.fromNotation("k1"), whiteSovereign)
        assertEquals(Coordinate.fromNotation("k21"), blackSovereign)
        assertTrue(whiteSovereign!!.isCitadel(Faction.WHITE))
        assertTrue(blackSovereign!!.isCitadel(Faction.BLACK))

        // 5x5 Citadel bounds: I1–M5 for White, I17–M21 for Black
        assertTrue(Coordinate.fromNotation("i1")!!.isCitadel(Faction.WHITE))
        assertTrue(Coordinate.fromNotation("m5")!!.isCitadel(Faction.WHITE))
        assertFalse(Coordinate.fromNotation("h1")!!.isCitadel(Faction.WHITE))
        assertFalse(Coordinate.fromNotation("i6")!!.isCitadel(Faction.WHITE))

        assertTrue(Coordinate.fromNotation("i17")!!.isCitadel(Faction.BLACK))
        assertTrue(Coordinate.fromNotation("m21")!!.isCitadel(Faction.BLACK))
        assertFalse(Coordinate.fromNotation("n21")!!.isCitadel(Faction.BLACK))
        assertFalse(Coordinate.fromNotation("k16")!!.isCitadel(Faction.BLACK))

        // 3-Row Frontier River: Rows 10, 11, 12
        assertFalse(Coordinate.fromNotation("k9")!!.isFrontier)
        assertTrue(Coordinate.fromNotation("k10")!!.isFrontier)
        assertTrue(Coordinate.fromNotation("a11")!!.isFrontier)
        assertTrue(Coordinate.fromNotation("u12")!!.isFrontier)
        assertFalse(Coordinate.fromNotation("k13")!!.isFrontier)

        // 48 total base pieces: 24 per side (1 Sovereign + 2 Sentinels + 21 alternating Pikemen)
        assertEquals(48, state.board.size)
        assertEquals(21, state.board.values.count { it.type == PieceType.PIKEMAN && it.faction == Faction.WHITE })
        assertEquals(21, state.board.values.count { it.type == PieceType.PIKEMAN && it.faction == Faction.BLACK })

        // Verify File K shielding Pikemen on K3 and K19 + alternating even/odd dual rows
        assertEquals(PieceType.PIKEMAN, state.board[Coordinate.fromNotation("k3")]?.type)
        assertEquals(PieceType.PIKEMAN, state.board[Coordinate.fromNotation("k19")]?.type)
        assertEquals(PieceType.PIKEMAN, state.board[Coordinate.fromNotation("b2")]?.type)
        assertNull(state.board[Coordinate.fromNotation("b3")])
        assertEquals(PieceType.PIKEMAN, state.board[Coordinate.fromNotation("a3")]?.type)
        assertNull(state.board[Coordinate.fromNotation("a2")])
    }

    @Test
    fun testPikemanMovementAndPromotionOnRow10Frontier() {
        val state = GameState.createInitial()
        val c3 = Coordinate.fromNotation("c3")!!
        val piece = state.board[c3]
        assertNotNull(piece)
        assertEquals(PieceType.PIKEMAN, piece!!.type)

        val moves = RulesEngine.generateLegalMoves(state).filter {
            it is Move.StandardMove && it.from == c3
        }
        val c4Move = moves.find { it is Move.StandardMove && it.to == Coordinate.fromNotation("c4") }
        assertNotNull(c4Move)

        val nextState = RulesEngine.applyMove(state, c4Move!!)
        assertEquals(Faction.BLACK, nextState.activeFaction)
        assertEquals(PieceType.PIKEMAN, nextState.board[Coordinate.fromNotation("c4")]?.type)

        // Direct promotion stepping onto Row 10 (Frontier)
        val promoState = bareState(
            pieces = mapOf(
                Coordinate.fromNotation("k1")!! to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                Coordinate.fromNotation("k21")!! to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
                Coordinate.fromNotation("c9")!! to Piece.create(PieceType.PIKEMAN, Faction.WHITE)
            )
        )
        val promoMove = RulesEngine.getLegalMovesForPiece(promoState, Coordinate.fromNotation("c9")!!)
            .filterIsInstance<Move.StandardMove>()
            .first { it.to == Coordinate.fromNotation("c10") }
        assertTrue(promoMove.isPromotion)
        val afterPromo = RulesEngine.applyMove(promoState, promoMove)
        val promotedPiece = afterPromo.board[Coordinate.fromNotation("c10")]
        assertNotNull(promotedPiece)
        assertTrue(promotedPiece!!.isPromoted)
        assertEquals(PieceType.VETERAN, promotedPiece.activeType)
    }

    @Test
    fun testDraftingAndSealsDeduction() {
        val initialMercs = listOf(PieceType.ASSASSIN, PieceType.ARTILLERY, PieceType.CAVALRY, PieceType.COMMANDER)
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

        assertEquals(7, nextState.whiteSeals)
        assertEquals(3, nextState.barracksPool[PieceType.ARTILLERY])
        assertEquals(PieceType.ARTILLERY, nextState.board[dropTarget]?.type)
        assertEquals(Faction.BLACK, nextState.activeFaction)
    }

    @Test
    fun testSsFenSerializationAndDeserialization() {
        val state = GameState.createInitial()
        val fen = state.toSsFen()
        assertTrue(fen.isNotEmpty())

        val restored = GameState.fromSsFen(fen)
        assertEquals(state.activeFaction, restored.activeFaction)
        assertEquals(state.whiteSeals, restored.whiteSeals)
        assertEquals(state.blackSeals, restored.blackSeals)
        assertEquals(state.board.size, restored.board.size)
        assertEquals(state.barracksPool, restored.barracksPool)
        assertEquals(state.frontierTidesEnabled, restored.frontierTidesEnabled)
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
    fun testAssassinMovementAndThreeRowFrontierDrops() {
        val assassinCoord = Coordinate.fromNotation("k5")!!
        val blockerCoord = Coordinate.fromNotation("l6")!!
        val clearDiagEnemyCoord = Coordinate.fromNotation("i7")!!
        val state = bareState(
            pieces = mapOf(
                Coordinate.fromNotation("k1")!! to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                Coordinate.fromNotation("k21")!! to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
                assassinCoord to Piece.create(PieceType.ASSASSIN, Faction.WHITE),
                blockerCoord to Piece.create(PieceType.PIKEMAN, Faction.WHITE),
                clearDiagEnemyCoord to Piece.create(PieceType.PIKEMAN, Faction.BLACK)
            )
        )

        val moves = RulesEngine.getLegalMovesForPiece(state, assassinCoord)
        assertTrue(moves.any { it is Move.StandardMove && it.to == Coordinate.fromNotation("k6") })
        assertTrue(moves.any { it is Move.StandardMove && it.to == Coordinate.fromNotation("j5") })
        assertTrue(moves.any { it is Move.CaptureMove && it.to == clearDiagEnemyCoord })
        assertTrue(moves.any { it is Move.StandardMove && it.to == Coordinate.fromNotation("m3") })
        // Blocked 2 squares diagonal through l6 -> m7
        assertFalse(moves.any { (it is Move.StandardMove && it.to == Coordinate.fromNotation("m7")) || (it is Move.CaptureMove && it.to == Coordinate.fromNotation("m7")) })

        // Assassin drops across Rows 10–12 (3-row Frontier) + Row 1 & Row 21 back ranks
        val assassinDrops = RulesEngine.getValidDropCoordinates(state, Faction.WHITE, PieceType.ASSASSIN)
        assertTrue(assassinDrops.contains(Coordinate.fromNotation("a10")))
        assertTrue(assassinDrops.contains(Coordinate.fromNotation("k11")))
        assertTrue(assassinDrops.contains(Coordinate.fromNotation("u12")))
        assertTrue(assassinDrops.contains(Coordinate.fromNotation("a1")))
        assertTrue(assassinDrops.contains(Coordinate.fromNotation("u21")))
    }

    @Test
    fun testRangerFiveSquareVolleyAndClearLos() {
        val rangerCoord = Coordinate.fromNotation("k3")!!
        val target5 = Coordinate.fromNotation("k8")!!
        val enemy2 = Coordinate.fromNotation("m3")!!
        val blockedTarget5 = Coordinate.fromNotation("f3")!!
        val screenCoord = Coordinate.fromNotation("h3")!!

        val state = bareState(
            pieces = mapOf(
                Coordinate.fromNotation("k1")!! to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                Coordinate.fromNotation("k21")!! to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
                rangerCoord to Piece.create(PieceType.RANGER, Faction.WHITE),
                target5 to Piece.create(PieceType.CHARIOT, Faction.BLACK),
                enemy2 to Piece.create(PieceType.PIKEMAN, Faction.BLACK),
                screenCoord to Piece.create(PieceType.PIKEMAN, Faction.WHITE),
                blockedTarget5 to Piece.create(PieceType.PIKEMAN, Faction.BLACK)
            )
        )

        val moves = RulesEngine.getLegalMovesForPiece(state, rangerCoord)
        val volleyK8 = moves.filterIsInstance<Move.RangerVolley>().find { it.targetCoord == target5 }
        assertNotNull("Ranger should volley 5 squares orthogonally with clear LOS", volleyK8)
        assertEquals("S!xk8", volleyK8!!.toSsnString())

        assertFalse(moves.any { it is Move.RangerVolley && it.targetCoord == blockedTarget5 })
        assertFalse(moves.any { it is Move.RangerVolley && it.targetCoord == enemy2 })

        val afterVolley = RulesEngine.applyMove(state, volleyK8)
        assertEquals(PieceType.RANGER, afterVolley.board[rangerCoord]?.type)
        assertNull(afterVolley.board[target5])
    }

    @Test
    fun testFalconerCannotCaptureButThreatensSovereign() {
        val falconerCoord = Coordinate.fromNotation("k18")!!
        val blackSovereignCoord = Coordinate.fromNotation("k21")!!
        val blockedEnemy = Coordinate.fromNotation("h18")!!

        val state = bareState(
            pieces = mapOf(
                Coordinate.fromNotation("k1")!! to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                blackSovereignCoord to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
                falconerCoord to Piece.create(PieceType.FALCONER, Faction.WHITE),
                blockedEnemy to Piece.create(PieceType.PIKEMAN, Faction.BLACK)
            ),
            activeFaction = Faction.BLACK
        )

        assertTrue(RulesEngine.isSquareAttacked(state, blackSovereignCoord, Faction.WHITE))

        val whiteState = state.copy(activeFaction = Faction.WHITE)
        val falconerMoves = RulesEngine.getLegalMovesForPiece(whiteState, falconerCoord)
        assertFalse(falconerMoves.any { it is Move.CaptureMove })
        assertTrue(falconerMoves.any { it is Move.StandardMove && it.to == Coordinate.fromNotation("n18") })
        assertTrue(falconerMoves.any { it is Move.StandardMove && it.to == Coordinate.fromNotation("h15") })

        // Instant Threat Drop Rule prevents dropping Falconer where it checks enemy Sovereign
        val falconerCheckDropState = bareState(
            pieces = mapOf(
                Coordinate.fromNotation("k1")!! to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                Coordinate.fromNotation("k5")!! to Piece.create(PieceType.SOVEREIGN, Faction.BLACK)
            ),
            barracksPool = mapOf(PieceType.FALCONER to 4)
        )
        val drops = RulesEngine.getValidDropCoordinates(falconerCheckDropState, Faction.WHITE, PieceType.FALCONER)
        assertFalse("Cannot drop Falconer at k2 threatening k5", drops.contains(Coordinate.fromNotation("k2")))
    }

    @Test
    fun testIllusionistTranspositionRestrictionsAndMysticBonus() {
        val illusionistInCitadel = Coordinate.fromNotation("j2")!!
        val whiteSovereign = Coordinate.fromNotation("k1")!!
        val mysticCoord = Coordinate.fromNotation("i3")!!
        val sentinelCoord = Coordinate.fromNotation("l1")!!
        val chariotCoord = Coordinate.fromNotation("j3")!!
        val mimicCoord = Coordinate.fromNotation("k2")!!

        val stateInCitadel = bareState(
            pieces = mapOf(
                whiteSovereign to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                Coordinate.fromNotation("k21")!! to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
                illusionistInCitadel to Piece.create(PieceType.ILLUSIONIST, Faction.WHITE),
                mysticCoord to Piece.create(PieceType.MYSTIC, Faction.WHITE),
                sentinelCoord to Piece.create(PieceType.SENTINEL, Faction.WHITE),
                chariotCoord to Piece.create(PieceType.CHARIOT, Faction.WHITE),
                mimicCoord to Piece.create(PieceType.ALMIGHTY, Faction.WHITE)
            )
        )

        val swaps = RulesEngine.getLegalMovesForPiece(stateInCitadel, illusionistInCitadel)
            .filterIsInstance<Move.IllusionistSwap>()

        assertTrue(swaps.any { it.targetCoord == whiteSovereign })
        assertTrue(swaps.any { it.targetCoord == mysticCoord })
        assertTrue(swaps.any { it.targetCoord == chariotCoord })
        assertTrue(swaps.any { it.targetCoord == sentinelCoord })
        assertFalse(swaps.any { it.targetCoord == mimicCoord })

        // Sentinel transposition banned if Illusionist is on or beyond the Frontier (Row 10)
        val frontierIllusionist = Coordinate.fromNotation("k10")!!
        val stateFrontier = bareState(
            pieces = mapOf(
                whiteSovereign to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                Coordinate.fromNotation("k21")!! to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
                frontierIllusionist to Piece.create(PieceType.ILLUSIONIST, Faction.WHITE),
                sentinelCoord to Piece.create(PieceType.SENTINEL, Faction.WHITE)
            )
        )
        val frontierSwaps = RulesEngine.getLegalMovesForPiece(stateFrontier, frontierIllusionist)
            .filterIsInstance<Move.IllusionistSwap>()
        assertFalse(frontierSwaps.any { it.targetCoord == sentinelCoord })

        // Outside 5x5 Citadel (h2): cannot swap with Sovereign
        val outsideIllusionist = Coordinate.fromNotation("h2")!!
        val stateOutside = bareState(
            pieces = mapOf(
                whiteSovereign to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                Coordinate.fromNotation("k21")!! to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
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
        assertEquals("B(j2)~", passMove.toSsnString())
        val afterPass = RulesEngine.applyMove(afterSwap, passMove)
        assertNull(afterPass.pendingBonusMoveCoord)
        assertEquals(Faction.BLACK, afterPass.activeFaction)
    }

    @Test
    fun testInquisitorCondemnationCooldownAndSuppression() {
        val whiteInqCoord = Coordinate.fromNotation("j9")!!
        val whiteInqTarget = Coordinate.fromNotation("j10")!!
        val blackPikemanAdj = Coordinate.fromNotation("k11")!!
        val whiteAllyAdj = Coordinate.fromNotation("i10")!!
        val blackOtherPiece = Coordinate.fromNotation("a18")!!
        val whiteOtherPiece = Coordinate.fromNotation("a4")!!

        val whiteInq = Piece.create(PieceType.INQUISITOR, Faction.WHITE)
        val state = bareState(
            pieces = mapOf(
                Coordinate.fromNotation("k1")!! to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                Coordinate.fromNotation("k21")!! to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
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

        assertTrue(s1.board[blackPikemanAdj]!!.isCondemned)
        assertTrue(s1.board[whiteAllyAdj]!!.isCondemned)
        assertTrue(RulesEngine.getLegalMovesForPiece(s1, blackPikemanAdj).isEmpty())

        val blackDrops = RulesEngine.getValidDropCoordinates(s1, Faction.BLACK, PieceType.ASSASSIN)
        assertFalse(blackDrops.contains(Coordinate.fromNotation("k10")))
        assertTrue(blackDrops.contains(Coordinate.fromNotation("a11")))

        val blackMove = RulesEngine.getLegalMovesForPiece(s1, blackOtherPiece).first()
        val s2 = RulesEngine.applyMove(s1, blackMove)

        assertTrue(RulesEngine.getLegalMovesForPiece(s2, whiteInqTarget).isEmpty())
        assertTrue(RulesEngine.getLegalMovesForPiece(s2, whiteAllyAdj).isEmpty())
        assertFalse(s2.board[blackPikemanAdj]!!.isCondemned)

        val whiteMove = RulesEngine.getLegalMovesForPiece(s2, whiteOtherPiece).first()
        val s3 = RulesEngine.applyMove(s2, whiteMove)
        val blackMove2 = RulesEngine.getLegalMovesForPiece(s3, Coordinate.fromNotation("a17")!!).first()
        val s4 = RulesEngine.applyMove(s3, blackMove2)

        assertTrue(RulesEngine.getLegalMovesForPiece(s4, whiteInqTarget).isNotEmpty())
        assertTrue(RulesEngine.getLegalMovesForPiece(s4, whiteAllyAdj).isNotEmpty())
    }

    @Test
    fun testInquisitorSuppressesHopliteShieldWallAndDervishCleave() {
        val blackHoplite = Coordinate.fromNotation("k10")!!
        val whiteAttackerInFront = Coordinate.fromNotation("k8")!!
        val inqAtJ10 = Coordinate.fromNotation("j10")!!
        val dervishFrom = Coordinate.fromNotation("i8")!!
        val dervishTo = Coordinate.fromNotation("i10")!!
        val enemyPikemanAdjToI10 = Coordinate.fromNotation("h10")!!

        val state = bareState(
            pieces = mapOf(
                Coordinate.fromNotation("k1")!! to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                Coordinate.fromNotation("m21")!! to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
                inqAtJ10 to Piece.create(PieceType.INQUISITOR, Faction.WHITE),
                blackHoplite to Piece.create(PieceType.HOPLITE, Faction.BLACK),
                whiteAttackerInFront to Piece.create(PieceType.CHARIOT, Faction.WHITE),
                dervishFrom to Piece.create(PieceType.DERVISH, Faction.WHITE),
                enemyPikemanAdjToI10 to Piece.create(PieceType.PIKEMAN, Faction.BLACK)
            )
        )

        val chariotMoves = RulesEngine.getLegalMovesForPiece(state, whiteAttackerInFront)
        assertTrue(chariotMoves.any { it is Move.CaptureMove && it.to == blackHoplite })

        val dervishMove = RulesEngine.getLegalMovesForPiece(state, dervishFrom)
            .filterIsInstance<Move.DervishCleave>()
            .first { it.to == dervishTo }
        assertTrue(dervishMove.cleavedPieces.isEmpty())
    }

    @Test
    fun testGolemPushRestrictionsAgainstSovereignAndSentinel() {
        val golemCoord = Coordinate.fromNotation("k17")!!
        val blackSovereignAtK18 = Coordinate.fromNotation("k18")!!
        val blackPikemanAtJ17 = Coordinate.fromNotation("j17")!!
        val blackSentinelAtJ13 = Coordinate.fromNotation("j13")!!

        // Case 1: Golem cannot push or crush a Sovereign
        val stateSovereign = bareState(
            pieces = mapOf(
                Coordinate.fromNotation("k1")!! to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                blackSovereignAtK18 to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
                golemCoord to Piece.create(PieceType.GOLEM, Faction.WHITE),
                blackPikemanAtJ17 to Piece.create(PieceType.PIKEMAN, Faction.BLACK)
            )
        )
        val golemMoves = RulesEngine.getLegalMovesForPiece(stateSovereign, golemCoord)
            .filterIsInstance<Move.GolemPush>()

        assertTrue(golemMoves.none { it.enemyCoord == blackSovereignAtK18 })

        val pikemanPush = golemMoves.find { it.enemyCoord == blackPikemanAtJ17 }
        assertNotNull(pikemanPush)
        assertFalse(pikemanPush!!.isCrushCapture)
        assertEquals(Coordinate.fromNotation("i17"), pikemanPush.pushedCoord)

        // Case 2: Golem cannot push a Sentinel onto or past the Frontier (Rows 10–12)
        val golemAtJ14 = Coordinate.fromNotation("j14")!!
        val stateSentinel = bareState(
            pieces = mapOf(
                Coordinate.fromNotation("k1")!! to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                Coordinate.fromNotation("k21")!! to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
                golemAtJ14 to Piece.create(PieceType.GOLEM, Faction.WHITE),
                blackSentinelAtJ13 to Piece.create(PieceType.SENTINEL, Faction.BLACK)
            )
        )
        val sentinelPushes = RulesEngine.getLegalMovesForPiece(stateSentinel, golemAtJ14)
            .filterIsInstance<Move.GolemPush>()
        assertTrue(sentinelPushes.none { it.enemyCoord == blackSentinelAtJ13 })

        // Case 3: Golem crushes enemy against board edge (Row 21)
        val golemAtA20 = Coordinate.fromNotation("a20")!!
        val blackPikemanAtA21 = Coordinate.fromNotation("a21")!!
        val stateEdgeCrush = bareState(
            pieces = mapOf(
                Coordinate.fromNotation("k1")!! to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                Coordinate.fromNotation("k21")!! to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
                golemAtA20 to Piece.create(PieceType.GOLEM, Faction.WHITE),
                blackPikemanAtA21 to Piece.create(PieceType.PIKEMAN, Faction.BLACK)
            )
        )
        val crushMove = RulesEngine.getLegalMovesForPiece(stateEdgeCrush, golemAtA20)
            .filterIsInstance<Move.GolemPush>()
            .first { it.enemyCoord == blackPikemanAtA21 }
        assertTrue(crushMove.isCrushCapture)
        assertEquals("GxFa21", crushMove.toSsnString())
    }

    @Test
    fun testNecromancerThreeSquareDiagonalAndRaiseVanguardCap21() {
        val necroCoord = Coordinate.fromNotation("b2")!!
        val clearDest = Coordinate.fromNotation("e5")!!
        val blockedMid = Coordinate.fromNotation("c3")!!

        val capturedPikeman = Piece.create(PieceType.PIKEMAN, Faction.WHITE)
        val stateClear = bareState(
            pieces = mapOf(
                Coordinate.fromNotation("k1")!! to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                Coordinate.fromNotation("k21")!! to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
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

        // Verify cap is 21 (20 allows raise; 21 blocks raise)
        val fullInitial = GameState.createInitial().let { init ->
            val extraBoard = init.board.toMutableMap()
            val necroSpot = Coordinate.fromNotation("d5")!!
            extraBoard[necroSpot] = Piece.create(PieceType.NECROMANCER, Faction.WHITE)
            init.copy(board = extraBoard, capturedWhitePieces = listOf(capturedPikeman))
        }
        assertFalse(
            "Necromancer cannot raise beyond 21 Pikemen/Veterans",
            RulesEngine.getLegalMovesForPiece(fullInitial, Coordinate.fromNotation("d5")!!)
                .any { it is Move.NecromancerRaise }
        )
    }

    @Test
    fun testDragoonThreeSquareChargeAndImpale() {
        val dragoonCoord = Coordinate.fromNotation("k10")!!
        val e1 = Coordinate.fromNotation("k11")!!
        val e2 = Coordinate.fromNotation("k12")!!
        val landing = Coordinate.fromNotation("k13")!!

        val stateImpaleTwo = bareState(
            pieces = mapOf(
                Coordinate.fromNotation("k1")!! to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                Coordinate.fromNotation("k21")!! to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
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
        assertEquals("Dxk11,xk12k13", doubleImpale.toSsnString())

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
    fun testSapperPlantDefuseDetonateAndGolemMineInteraction() {
        val sapperCoord = Coordinate.fromNotation("k9")!!
        val enemySapperCoord = Coordinate.fromNotation("m10")!!
        val mineTarget = Coordinate.fromNotation("k10")!!
        val adjPikeman1 = Coordinate.fromNotation("j11")!!
        val adjPikeman2 = Coordinate.fromNotation("l11")!!
        val bracedEnemyPikeman = Coordinate.fromNotation("j9")!!
        val enemyCommander = Coordinate.fromNotation("i8")!!

        val initialState = bareState(
            pieces = mapOf(
                Coordinate.fromNotation("k1")!! to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                Coordinate.fromNotation("k21")!! to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
                sapperCoord to Piece.create(PieceType.SAPPER, Faction.WHITE),
                enemySapperCoord to Piece.create(PieceType.SAPPER, Faction.BLACK),
                adjPikeman1 to Piece.create(PieceType.PIKEMAN, Faction.BLACK),
                adjPikeman2 to Piece.create(PieceType.VETERAN, Faction.BLACK),
                bracedEnemyPikeman to Piece.create(PieceType.PIKEMAN, Faction.BLACK),
                enemyCommander to Piece.create(PieceType.COMMANDER, Faction.BLACK)
            )
        )

        val sapperMoves = RulesEngine.getLegalMovesForPiece(initialState, sapperCoord)
        val plantMove = sapperMoves.filterIsInstance<Move.PlantMine>().first { it.mineCoord == mineTarget }
        assertEquals("X+m@k10", plantMove.toSsnString())

        // Cannot plant inside Citadel (even if Sapper stands inside I1-M5)
        val citadelSapperState = bareState(
            pieces = mapOf(
                Coordinate.fromNotation("k1")!! to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                Coordinate.fromNotation("k21")!! to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
                Coordinate.fromNotation("j2")!! to Piece.create(PieceType.SAPPER, Faction.WHITE)
            )
        )
        assertTrue(
            RulesEngine.getLegalMovesForPiece(citadelSapperState, Coordinate.fromNotation("j2")!!)
                .filterIsInstance<Move.PlantMine>()
                .none { it.mineCoord.isAnyCitadel }
        )

        // Apply mine planting
        val afterPlant = RulesEngine.applyMove(initialState, plantMove)
        assertEquals(1, afterPlant.activeMines.size)
        assertEquals(mineTarget, afterPlant.activeMines.first().coord)

        // Detonate kills j11 and l11, while sparing j9 braced by enemy Commander at i8!
        val whiteAgain = afterPlant.copy(activeFaction = Faction.WHITE)
        val detonateMove = RulesEngine.getLegalMovesForPiece(whiteAgain, sapperCoord)
            .filterIsInstance<Move.DetonateMine>()
            .first { it.mineCoord == mineTarget }
        assertEquals(2, detonateMove.detonatedPieces.size)
        assertFalse(detonateMove.detonatedPieces.any { it.first == bracedEnemyPikeman })

        val afterDetonate = RulesEngine.applyMove(whiteAgain, detonateMove)
        assertTrue(afterDetonate.activeMines.isEmpty())
        assertNull(afterDetonate.board[adjPikeman1])
        assertNull(afterDetonate.board[adjPikeman2])
        assertNotNull(afterDetonate.board[bracedEnemyPikeman])

        // Non-Sapper stepping onto enemy mine is captured, while uncondemned enemy Sapper safely defuses it
        val mineTrapState = bareState(
            pieces = mapOf(
                Coordinate.fromNotation("k1")!! to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                Coordinate.fromNotation("k21")!! to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
                Coordinate.fromNotation("d10")!! to Piece.create(PieceType.CHARIOT, Faction.BLACK),
                Coordinate.fromNotation("e11")!! to Piece.create(PieceType.SAPPER, Faction.BLACK)
            ),
            activeFaction = Faction.BLACK,
            activeMines = listOf(FrontierMine(Coordinate.fromNotation("d11")!!, Faction.WHITE))
        )
        val chariotStepOnMine = RulesEngine.getLegalMovesForPiece(mineTrapState, Coordinate.fromNotation("d10")!!)
            .filterIsInstance<Move.StandardMove>()
            .first { it.to == Coordinate.fromNotation("d11") }
        val afterTrap = RulesEngine.applyMove(mineTrapState, chariotStepOnMine)
        assertNull("Enemy Chariot stepping on mine is captured", afterTrap.board[Coordinate.fromNotation("d11")])
        assertTrue(afterTrap.activeMines.isEmpty())

        val sapperDefuseMove = RulesEngine.getLegalMovesForPiece(mineTrapState, Coordinate.fromNotation("e11")!!)
            .filterIsInstance<Move.StandardMove>()
            .first { it.to == Coordinate.fromNotation("d11") }
        val afterDefuse = RulesEngine.applyMove(mineTrapState, sapperDefuseMove)
        assertEquals(PieceType.SAPPER, afterDefuse.board[Coordinate.fromNotation("d11")]?.type)
        assertTrue(afterDefuse.activeMines.isEmpty())

        // Golem pushes enemy onto mine -> pushed enemy is captured by the mine
        val golemMineState = bareState(
            pieces = mapOf(
                Coordinate.fromNotation("k1")!! to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                Coordinate.fromNotation("k21")!! to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
                Coordinate.fromNotation("f9")!! to Piece.create(PieceType.GOLEM, Faction.WHITE),
                Coordinate.fromNotation("f10")!! to Piece.create(PieceType.PIKEMAN, Faction.BLACK)
            ),
            activeMines = listOf(FrontierMine(Coordinate.fromNotation("f11")!!, Faction.WHITE))
        )
        val golemPushToMine = RulesEngine.getLegalMovesForPiece(golemMineState, Coordinate.fromNotation("f9")!!)
            .filterIsInstance<Move.GolemPush>()
            .first { it.enemyCoord == Coordinate.fromNotation("f10") }
        val afterGolemMine = RulesEngine.applyMove(golemMineState, golemPushToMine)
        assertEquals(PieceType.GOLEM, afterGolemMine.board[Coordinate.fromNotation("f10")]?.type)
        assertNull("Pushed enemy should trigger the mine at f11 and be captured", afterGolemMine.board[Coordinate.fromNotation("f11")])
        assertTrue(afterGolemMine.activeMines.isEmpty())
    }

    @Test
    fun testCommanderBraceAuraAndCommandStep() {
        val cmdCoord = Coordinate.fromNotation("f10")!!
        val bracedChariotCoord = Coordinate.fromNotation("g10")!!
        val enemyGolemCoord = Coordinate.fromNotation("g11")!!
        val whiteSentinelCoord = Coordinate.fromNotation("e9")!!

        // During Quicksand Mire (ply 50) & with adjacent enemy Golem, Commander shields g10!
        val bracedState = bareState(
            pieces = mapOf(
                Coordinate.fromNotation("k1")!! to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                Coordinate.fromNotation("k21")!! to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
                cmdCoord to Piece.create(PieceType.COMMANDER, Faction.WHITE),
                bracedChariotCoord to Piece.create(PieceType.CHARIOT, Faction.WHITE),
                whiteSentinelCoord to Piece.create(PieceType.SENTINEL, Faction.WHITE),
                enemyGolemCoord to Piece.create(PieceType.GOLEM, Faction.BLACK)
            ),
            plyCount = 50
        )

        assertTrue(RulesEngine.isProtectedByCommanderBrace(bracedState, bracedChariotCoord, Faction.WHITE))
        assertFalse(RulesEngine.isMiredOnFrontier(bracedState, bracedChariotCoord, bracedState.board[bracedChariotCoord]!!))

        // Braced White Chariot at g10 keeps full range despite Quicksand Mire
        val chariotMoves = RulesEngine.getLegalMovesForPiece(bracedState, bracedChariotCoord)
            .filterIsInstance<Move.StandardMove>()
        assertTrue(chariotMoves.any { it.to == Coordinate.fromNotation("g5") })

        // Enemy Golem at g11 cannot push/crush braced White Chariot at g10
        val blackTurnState = bracedState.copy(activeFaction = Faction.BLACK)
        assertTrue(
            RulesEngine.getLegalMovesForPiece(blackTurnState, enemyGolemCoord)
                .filterIsInstance<Move.GolemPush>()
                .none { it.enemyCoord == bracedChariotCoord }
        )

        // Commander Command Step: can shift Sentinel e9 within home territory (e8), but NOT onto Frontier (e10)
        val cmdSteps = RulesEngine.getLegalMovesForPiece(bracedState, cmdCoord)
            .filterIsInstance<Move.CommandReposition>()
        assertTrue(cmdSteps.any { it.targetCoord == whiteSentinelCoord && it.destinationCoord == Coordinate.fromNotation("e8") })
        assertFalse(cmdSteps.any { it.targetCoord == whiteSentinelCoord && it.destinationCoord == Coordinate.fromNotation("e10") })

        // Adjacent Inquisitor disables Commander Brace Aura
        val suppressedState = bracedState.copy(
            board = bracedState.board + (Coordinate.fromNotation("e11")!! to Piece.create(PieceType.INQUISITOR, Faction.BLACK))
        )
        assertFalse(RulesEngine.isProtectedByCommanderBrace(suppressedState, bracedChariotCoord, Faction.WHITE))
        assertTrue(RulesEngine.isMiredOnFrontier(suppressedState, bracedChariotCoord, suppressedState.board[bracedChariotCoord]!!))
    }

    @Test
    fun testDeterministicCyclicFrontierTides() {
        // Schedule checks
        assertEquals(FrontierTidePhase.CALM_OPENING, FrontierTideEngine.evaluate(0, true).phase)
        assertEquals(FrontierTidePhase.CALM_OPENING, FrontierTideEngine.evaluate(29, true).phase)
        assertEquals(FrontierTidePhase.BUFF_A_TAILWIND, FrontierTideEngine.evaluate(30, true).phase)
        assertEquals(FrontierTidePhase.NERF_A_MIRE, FrontierTideEngine.evaluate(50, true).phase)
        assertEquals(FrontierTidePhase.BUFF_B_GOLDEN_TIDE, FrontierTideEngine.evaluate(70, true).phase)
        assertEquals(FrontierTidePhase.NERF_B_FROSTLOCK, FrontierTideEngine.evaluate(90, true).phase)
        assertEquals(FrontierTidePhase.CALM_BREAK, FrontierTideEngine.evaluate(110, true).phase)
        assertEquals(FrontierTidePhase.BUFF_A_TAILWIND, FrontierTideEngine.evaluate(130, true).phase)
        assertEquals(1, FrontierTideEngine.evaluate(130, true).cycleIndex)
        val coercedLegacy = GameState.fromSsFen("[4C4A4S4O] 8 8 W T[0];P[75] 0 1/21/21/21/21/21/21/21/21/21/21/21/21/21/21/21/21/21/21/21/21/10K9k")
        assertEquals(FrontierTidePhase.BUFF_B_GOLDEN_TIDE, coercedLegacy.currentTideStatus.phase)

        // Buff A (Tailwind Relay, ply 30): River unit grants adjacent River drop & Veteran gains backward diag step
        val tailwindState = bareState(
            pieces = mapOf(
                Coordinate.fromNotation("k1")!! to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                Coordinate.fromNotation("k21")!! to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
                Coordinate.fromNotation("d11")!! to Piece.create(PieceType.VETERAN, Faction.WHITE)
            ),
            plyCount = 30
        )
        val vetMoves = RulesEngine.getLegalMovesForPiece(tailwindState, Coordinate.fromNotation("d11")!!)
            .filterIsInstance<Move.StandardMove>()
        assertTrue(vetMoves.any { it.to == Coordinate.fromNotation("c10") })
        assertTrue(vetMoves.any { it.to == Coordinate.fromNotation("e10") })
        val tailwindDrops = RulesEngine.getValidDropCoordinates(tailwindState, Faction.WHITE, PieceType.CAVALRY)
        assertTrue(tailwindDrops.contains(Coordinate.fromNotation("e11")))

        // Nerf A (Quicksand Mire, ply 50): Unbraced Chariot on River capped to 1 step
        val mireState = bareState(
            pieces = mapOf(
                Coordinate.fromNotation("k1")!! to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                Coordinate.fromNotation("k21")!! to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
                Coordinate.fromNotation("d11")!! to Piece.create(PieceType.CHARIOT, Faction.WHITE)
            ),
            plyCount = 50
        )
        val miredChariotMoves = RulesEngine.getLegalMovesForPiece(mireState, Coordinate.fromNotation("d11")!!)
            .filterIsInstance<Move.StandardMove>()
        assertTrue(miredChariotMoves.all { it.to.manhattanDistanceTo(Coordinate.fromNotation("d11")!!) == 1 })

        // Buff B (Golden Tide, ply 70): Unpromoted Pikeman on River moves horizontally & first River capture grants +1 Seal (max 8)
        val goldenState = bareState(
            pieces = mapOf(
                Coordinate.fromNotation("k1")!! to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                Coordinate.fromNotation("k21")!! to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
                Coordinate.fromNotation("d11")!! to Piece.create(PieceType.PIKEMAN, Faction.WHITE),
                Coordinate.fromNotation("e11")!! to Piece.create(PieceType.PIKEMAN, Faction.BLACK)
            ),
            whiteSeals = 4,
            plyCount = 70
        )
        val goldenMoves = RulesEngine.getLegalMovesForPiece(goldenState, Coordinate.fromNotation("d11")!!)
        val goldenHorizontalCapture = goldenMoves.filterIsInstance<Move.CaptureMove>()
            .firstOrNull { it.to == Coordinate.fromNotation("e11") }
        assertNotNull(goldenHorizontalCapture)
        val afterGolden = RulesEngine.applyMove(goldenState, goldenHorizontalCapture!!)
        assertEquals(5, afterGolden.whiteSeals)
        assertEquals(1, afterGolden.goldenTideClaimedCycles.size)

        // Nerf B (Frostlock Current, ply 90): Unbraced Zealot loses Bloodlust & Assassin cannot drop on River
        val frostlockState = bareState(
            pieces = mapOf(
                Coordinate.fromNotation("k1")!! to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                Coordinate.fromNotation("k21")!! to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
                Coordinate.fromNotation("d11")!! to Piece.create(PieceType.ZEALOT, Faction.WHITE),
                Coordinate.fromNotation("e12")!! to Piece.create(PieceType.PIKEMAN, Faction.BLACK)
            ),
            barracksPool = mapOf(PieceType.ASSASSIN to 4),
            plyCount = 90
        )
        assertTrue(
            RulesEngine.getLegalMovesForPiece(frostlockState, Coordinate.fromNotation("d11")!!)
                .filterIsInstance<Move.ZealotBloodlust>()
                .isEmpty()
        )
        val frostDrops = RulesEngine.getValidDropCoordinates(frostlockState, Faction.WHITE, PieceType.ASSASSIN)
        assertFalse(frostDrops.any { it.isFrontier })
        assertTrue(frostDrops.contains(Coordinate.fromNotation("a21")))
    }

    @Test
    fun testCanonizedHiddenStateTagsPositionKeyAndRoundTrip() {
        val base = bareState(
            pieces = mapOf(
                Coordinate.fromNotation("k1")!! to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                Coordinate.fromNotation("k21")!! to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
                Coordinate.fromNotation("j10")!! to Piece.create(PieceType.SAPPER, Faction.WHITE),
                Coordinate.fromNotation("e5")!! to Piece.create(PieceType.ALMIGHTY, Faction.WHITE).transformTo(PieceType.COMMANDER, 2)
            ),
            activeMines = listOf(
                FrontierMine(Coordinate.fromNotation("m12")!!, Faction.BLACK),
                FrontierMine(Coordinate.fromNotation("j11")!!, Faction.WHITE)
            ),
            goldenTideClaimedCycles = setOf("W:0"),
            plyCount = 72,
            frontierTidesEnabled = true
        )

        // Mine order invariance in toPositionKey & SS-FEN
        val reorderedMines = base.copy(activeMines = base.activeMines.reversed())
        assertEquals(base.toPositionKey(), reorderedMines.toPositionKey())
        assertEquals(base.toSsFen(), reorderedMines.toSsFen())

        // Changing hidden state must change positionKey
        val differentMine = base.copy(
            activeMines = listOf(FrontierMine(Coordinate.fromNotation("j11")!!, Faction.WHITE))
        )
        assertNotEquals(base.toPositionKey(), differentMine.toPositionKey())

        // Full SS-FEN round trip preserves all canonized hidden state tags
        val fullTaggedState = base.copy(
            condemnedTimers = mapOf("b_1" to 1),
            inquisitorCooldownTimers = mapOf("w_q" to 1),
            pendingBonusMoveCoord = Coordinate.fromNotation("d4"),
            illusionistSmokeCoord = Coordinate.fromNotation("f6"),
            illusionistSmokeTurnsRemaining = 2,
            isTournamentMimicMode = false
        )
        val fen = fullTaggedState.toSsFen()
        assertTrue(fen.contains("C[b_1:1]"))
        assertTrue(fen.contains("I[w_q:1]"))
        assertTrue(fen.contains("B[d4]"))
        assertTrue(fen.contains("S[f6:2]"))
        assertTrue(fen.contains("M[j11W,m12B]"))
        assertTrue(fen.contains("P[72]"))
        assertTrue(fen.contains("G[W:0]"))
        assertTrue(fen.contains("H[0]"))

        val parsed = GameState.fromSsFen(fen)
        assertEquals(fullTaggedState.activeMines.toSet(), parsed.activeMines.toSet())
        assertEquals(fullTaggedState.goldenTideClaimedCycles, parsed.goldenTideClaimedCycles)
        assertEquals(fullTaggedState.frontierTidesEnabled, parsed.frontierTidesEnabled)
        assertEquals(fullTaggedState.isTournamentMimicMode, parsed.isTournamentMimicMode)
        assertEquals(fullTaggedState.pendingBonusMoveCoord, parsed.pendingBonusMoveCoord)
        assertEquals(fullTaggedState.illusionistSmokeCoord, parsed.illusionistSmokeCoord)
        assertEquals(fullTaggedState.illusionistSmokeTurnsRemaining, parsed.illusionistSmokeTurnsRemaining)
        assertEquals(fullTaggedState.condemnedTimers, parsed.condemnedTimers)
        assertEquals(fullTaggedState.inquisitorCooldownTimers, parsed.inquisitorCooldownTimers)
        assertEquals(fullTaggedState.moveHistory.size, parsed.moveHistory.size)
        assertEquals(PieceType.COMMANDER, parsed.board[Coordinate.fromNotation("e5")]?.transformedType)
        assertEquals(2, parsed.board[Coordinate.fromNotation("e5")]?.stationaryTurnsRemaining)
        assertEquals(fullTaggedState.toSsFen(), parsed.toSsFen())
    }

    @Test
    fun testMimicTournamentAndAllMightyHousehold() {
        val mimicCoord = Coordinate.fromNotation("e5")!!
        val whiteSov = Coordinate.fromNotation("k1")!!
        val blackSov = Coordinate.fromNotation("k21")!!
        val barracks = mapOf(
            PieceType.ALMIGHTY to 4,
            PieceType.CHARIOT to 4,
            PieceType.ASSASSIN to 4,
            PieceType.COMMANDER to 4
        )

        val mimicState = bareState(
            pieces = mapOf(
                whiteSov to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                blackSov to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
                mimicCoord to Piece.create(PieceType.ALMIGHTY, Faction.WHITE),
                Coordinate.fromNotation("a3")!! to Piece.create(PieceType.PIKEMAN, Faction.WHITE),
                Coordinate.fromNotation("a19")!! to Piece.create(PieceType.PIKEMAN, Faction.BLACK)
            ),
            barracksPool = barracks,
            isTournamentMimicMode = true
        )

        val mimicMoves = RulesEngine.getLegalMovesForPiece(mimicState, mimicCoord)
        val transforms = mimicMoves.filterIsInstance<Move.AlmightyTransform>()
        assertTrue(transforms.any { it.targetType == PieceType.CHARIOT })
        assertTrue(transforms.any { it.targetType == PieceType.COMMANDER })
        assertFalse("Assassin is banned from Mimic transformation", transforms.any { it.targetType == PieceType.ASSASSIN })
        assertFalse("Veteran is not in Barracks pool in Tournament Mimic mode", transforms.any { it.targetType == PieceType.VETERAN })

        val toChariot = transforms.first { it.targetType == PieceType.CHARIOT }
        assertEquals("Me5»R°", toChariot.toSsnString())

        val adjMimicState = bareState(
            pieces = mapOf(
                whiteSov to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                blackSov to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
                Coordinate.fromNotation("k20")!! to Piece.create(PieceType.ALMIGHTY, Faction.WHITE)
            )
        )
        assertFalse(RulesEngine.isSquareAttacked(adjMimicState, blackSov, Faction.WHITE))

        val t1 = RulesEngine.applyMove(mimicState, toChariot)
        assertEquals(2, t1.board[mimicCoord]!!.stationaryTurnsRemaining)

        val t2 = RulesEngine.applyMove(t1, RulesEngine.getLegalMovesForPiece(t1, Coordinate.fromNotation("a19")!!).first())
        assertTrue(RulesEngine.getLegalMovesForPiece(t2, mimicCoord).isEmpty())
        val t3 = RulesEngine.applyMove(t2, RulesEngine.getLegalMovesForPiece(t2, Coordinate.fromNotation("a3")!!).first())
        val t4 = RulesEngine.applyMove(t3, RulesEngine.getLegalMovesForPiece(t3, Coordinate.fromNotation("a18")!!).first())
        assertTrue(RulesEngine.getLegalMovesForPiece(t4, mimicCoord).isEmpty())
        val t5 = RulesEngine.applyMove(t4, RulesEngine.getLegalMovesForPiece(t4, Coordinate.fromNotation("a4")!!).first())
        val t6 = RulesEngine.applyMove(t5, RulesEngine.getLegalMovesForPiece(t5, Coordinate.fromNotation("a17")!!).first())

        val freeMoves = RulesEngine.getLegalMovesForPiece(t6, mimicCoord)
        assertTrue(freeMoves.any { it is Move.StandardMove })
        val revertMove = freeMoves.filterIsInstance<Move.AlmightyTransform>().first { it.targetType == null }
        assertEquals("M«R°e5", revertMove.toSsnString())

        val reverted = RulesEngine.applyMove(t6, revertMove)
        assertEquals(0, reverted.board[mimicCoord]!!.stationaryTurnsRemaining)

        val householdBehindFrontier = mimicState.copy(isTournamentMimicMode = false)
        val hhTransformsBehind = RulesEngine.getLegalMovesForPiece(householdBehindFrontier, mimicCoord)
            .filterIsInstance<Move.AlmightyTransform>()
        assertTrue(hhTransformsBehind.any { it.targetType == PieceType.SENTINEL })
        assertFalse("Veteran only allowed at or beyond Frontier", hhTransformsBehind.any { it.targetType == PieceType.VETERAN })
        assertFalse(hhTransformsBehind.any { it.targetType == PieceType.SOVEREIGN })
        assertFalse(hhTransformsBehind.any { it.targetType == PieceType.ASSASSIN })
    }

    @Test
    fun testThreefoldRepetitionEightyMoveDrawAndUnwinnableReset() {
        val lowMomState = bareState(
            pieces = mapOf(
                Coordinate.fromNotation("k1")!! to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                Coordinate.fromNotation("k21")!! to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
                Coordinate.fromNotation("a1")!! to Piece.create(PieceType.CHARIOT, Faction.WHITE),
                Coordinate.fromNotation("u21")!! to Piece.create(PieceType.CHARIOT, Faction.BLACK)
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

        var repState = bareState(
            pieces = mapOf(
                Coordinate.fromNotation("k1")!! to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                Coordinate.fromNotation("k21")!! to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
                Coordinate.fromNotation("a1")!! to Piece.create(PieceType.CHARIOT, Faction.WHITE),
                Coordinate.fromNotation("u21")!! to Piece.create(PieceType.CHARIOT, Faction.BLACK)
            )
        )
        val wA1B1 = { s: GameState -> RulesEngine.getLegalMovesForPiece(s, Coordinate.fromNotation("a1")!!).filterIsInstance<Move.StandardMove>().first { it.to == Coordinate.fromNotation("b1") } }
        val wB1A1 = { s: GameState -> RulesEngine.getLegalMovesForPiece(s, Coordinate.fromNotation("b1")!!).filterIsInstance<Move.StandardMove>().first { it.to == Coordinate.fromNotation("a1") } }
        val bU21T21 = { s: GameState -> RulesEngine.getLegalMovesForPiece(s, Coordinate.fromNotation("u21")!!).filterIsInstance<Move.StandardMove>().first { it.to == Coordinate.fromNotation("t21") } }
        val bT21U21 = { s: GameState -> RulesEngine.getLegalMovesForPiece(s, Coordinate.fromNotation("t21")!!).filterIsInstance<Move.StandardMove>().first { it.to == Coordinate.fromNotation("u21") } }

        repState = RulesEngine.applyMove(repState, wA1B1(repState))
        repState = RulesEngine.applyMove(repState, bU21T21(repState))
        repState = RulesEngine.applyMove(repState, wB1A1(repState))
        repState = RulesEngine.applyMove(repState, bT21U21(repState))
        assertEquals(GameStatus.IN_PROGRESS, repState.status)

        repState = RulesEngine.applyMove(repState, wA1B1(repState))
        repState = RulesEngine.applyMove(repState, bU21T21(repState))
        repState = RulesEngine.applyMove(repState, wB1A1(repState))
        repState = RulesEngine.applyMove(repState, bT21U21(repState))
        assertEquals(GameStatus.DRAW_REPETITION, repState.status)

        // Unwinnable Reset refills seals to 8 & 4-class barracks to 4
        val unwinnableFirst = bareState(
            pieces = mapOf(
                Coordinate.fromNotation("k1")!! to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                Coordinate.fromNotation("k21")!! to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
                Coordinate.fromNotation("j1")!! to Piece.create(PieceType.SENTINEL, Faction.WHITE)
            ),
            whiteSeals = 0,
            blackSeals = 0,
            barracksPool = mapOf(
                PieceType.CAVALRY to 0,
                PieceType.ARTILLERY to 1,
                PieceType.RANGER to 0,
                PieceType.COMMANDER to 0
            ),
            insufficientMaterialBountiesGiven = 0
        )
        val afterReset = RulesEngine.checkAndApplyInsufficientMaterialBounty(unwinnableFirst)
        assertEquals(8, afterReset.whiteSeals)
        assertEquals(8, afterReset.blackSeals)
        assertEquals(4, afterReset.barracksPool[PieceType.CAVALRY])
        assertEquals(1, afterReset.insufficientMaterialBountiesGiven)
        assertFalse(afterReset.isGameOver)

        val unwinnableSecond = unwinnableFirst.copy(insufficientMaterialBountiesGiven = 1)
        val afterSecond = RulesEngine.checkAndApplyInsufficientMaterialBounty(unwinnableSecond)
        assertEquals(GameStatus.DRAW_INSUFFICIENT_MATERIAL, afterSecond.status)
    }

    @Test
    fun testMercenaryRosterRegistryContains17Plus1UniqueUnitsWithStatsAndAbilities() {
        val registry = com.example.ui.screens.MERCENARY_STATS_REGISTRY
        assertEquals(18, registry.size)

        val uniqueTypes = registry.map { it.type }.toSet()
        assertEquals(18, uniqueTypes.size)

        val tournament17 = registry.filter { it.type != PieceType.ALMIGHTY }
        assertEquals(17, tournament17.size)

        val expected17Codes = setOf('C', 'A', 'R', 'K', 'Z', 'S', 'H', 'B', 'I', 'T', 'Q', 'G', 'W', 'N', 'D', 'X', 'O')
        assertEquals(expected17Codes, tournament17.map { it.type.code }.toSet())

        for (entry in tournament17) {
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
    fun testMercenaryLoreRegistryContainsAll18UnitsWithDeepDiveLoreAndCooldowns() {
        val registry = MERCENARY_LORE_REGISTRY
        assertEquals(18, registry.size)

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

        val inqLore = registry[PieceType.INQUISITOR]!!
        assertTrue("Inquisitor cooldown must specify 1-turn cooldown", inqLore.cooldownLabel.contains("1-TURN COOLDOWN", ignoreCase = true))
        assertTrue("Inquisitor cooldown must specify condemnation/silence", inqLore.cooldownDetails.contains("condemned", ignoreCase = true))

        val mimicLore = registry[PieceType.ALMIGHTY]!!
        assertTrue("Mimic cooldown must specify 2-Turn stationary in tournament mode", mimicLore.cooldownLabel.contains("2-Turn", ignoreCase = true))
    }

    @Test
    fun testMinimaxAiSelectsLethalSovereignCheckmate() = runBlocking {
        val pieces = mutableMapOf<Coordinate, Piece>()
        pieces[Coordinate.fromNotation("k1")!!] = Piece.create(PieceType.SOVEREIGN, Faction.WHITE)
        pieces[Coordinate.fromNotation("k21")!!] = Piece.create(PieceType.SOVEREIGN, Faction.BLACK)
        pieces[Coordinate.fromNotation("k13")!!] = Piece.create(PieceType.CHARIOT, Faction.WHITE)
        pieces[Coordinate.fromNotation("j21")!!] = Piece.create(PieceType.PIKEMAN, Faction.BLACK)
        pieces[Coordinate.fromNotation("l21")!!] = Piece.create(PieceType.PIKEMAN, Faction.BLACK)
        pieces[Coordinate.fromNotation("j20")!!] = Piece.create(PieceType.PIKEMAN, Faction.BLACK)
        pieces[Coordinate.fromNotation("l20")!!] = Piece.create(PieceType.PIKEMAN, Faction.BLACK)

        val state = bareState(pieces = pieces, activeFaction = Faction.WHITE)

        val aiResult = SovereignAI.chooseMove(state, maxDepth = 3, timeBudgetMs = 800L)
        assertNotNull("AI must produce a move", aiResult)
        assertTrue("Move must be a CaptureMove", aiResult!!.move is Move.CaptureMove)
        assertEquals("AI must select winning Sovereign capture move", Coordinate.fromNotation("k21")!!, (aiResult.move as Move.CaptureMove).to)
        assertTrue("Win probability must be extremely high for immediate mate", aiResult.winProbability >= 0.70f)
        assertTrue("Commentary must reference Minimax", aiResult.commentary.contains("Minimax", ignoreCase = true))
    }

    @Test
    fun testMinimaxAiCapturesHangingHighValueTargetAtDepth() = runBlocking {
        val pieces = mutableMapOf<Coordinate, Piece>()
        pieces[Coordinate.fromNotation("k1")!!] = Piece.create(PieceType.SOVEREIGN, Faction.WHITE)
        pieces[Coordinate.fromNotation("k21")!!] = Piece.create(PieceType.SOVEREIGN, Faction.BLACK)
        pieces[Coordinate.fromNotation("h7")!!] = Piece.create(PieceType.CAVALRY, Faction.WHITE)
        pieces[Coordinate.fromNotation("i9")!!] = Piece.create(PieceType.ARTILLERY, Faction.BLACK)

        val state = bareState(pieces = pieces, activeFaction = Faction.WHITE)

        val aiResult = SovereignAI.chooseMove(state, maxDepth = 3, timeBudgetMs = 2500L)
        assertNotNull("Minimax must return a move", aiResult)
        assertTrue(
            "Expected CaptureMove to i9, got ${aiResult!!.move.toSsnString()} " +
                "(depth=${aiResult.depthReached}, eval=${aiResult.evaluationScore}, nodes=${aiResult.nodesSearched}, " +
                "top=${aiResult.topCandidates.map { "${it.notation}:${it.evaluationCentipawns}" }})",
            aiResult.move is Move.CaptureMove
        )
        assertEquals(Coordinate.fromNotation("i9")!!, (aiResult.move as Move.CaptureMove).to)
        assertTrue("Depth reached must be at least 1", aiResult.depthReached >= 1)
        assertTrue("Evaluation score should reflect White material advantage", aiResult.evaluationScore > 100)
    }

    @Test
    fun testZealotChainKillAbility() {
        val zealotCoord = Coordinate.fromNotation("i9")!!
        val enemyPikeman1 = Coordinate.fromNotation("j10")!!
        val enemyPikeman2 = Coordinate.fromNotation("k11")!!

        val state = bareState(
            pieces = mapOf(
                Coordinate.fromNotation("k1")!! to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                Coordinate.fromNotation("k21")!! to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
                zealotCoord to Piece.create(PieceType.ZEALOT, Faction.WHITE),
                enemyPikeman1 to Piece.create(PieceType.PIKEMAN, Faction.BLACK),
                enemyPikeman2 to Piece.create(PieceType.PIKEMAN, Faction.BLACK)
            )
        )

        val moves = RulesEngine.getLegalMovesForPiece(state, zealotCoord)
            .filterIsInstance<Move.ZealotBloodlust>()

        val chainKill = moves.find { it.bonusCoord == enemyPikeman2 && it.bonusVictim != null }
        assertNotNull("Zealot must have chain kill move option", chainKill)
        assertTrue(chainKill!!.toSsnString().contains(">>x"))

        val nextState = RulesEngine.applyMove(state, chainKill)
        assertEquals(PieceType.ZEALOT, nextState.board[enemyPikeman2]?.type)
        assertNull(nextState.board[enemyPikeman1])
        assertNull(nextState.board[zealotCoord])
        assertEquals(Faction.BLACK, nextState.activeFaction)
        assertEquals(2, nextState.capturedBlackPieces.size)
    }

    @Test
    fun testInquisitorRegicideCondition() {
        val blackSovereignCoord = Coordinate.fromNotation("k21")!!
        val inqCoord = Coordinate.fromNotation("j19")!!
        val inqTarget = Coordinate.fromNotation("k20")!!
        val defenderChariot = Coordinate.fromNotation("k1")!!

        val state = bareState(
            pieces = mapOf(
                Coordinate.fromNotation("i1")!! to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                blackSovereignCoord to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
                inqCoord to Piece.create(PieceType.INQUISITOR, Faction.WHITE),
                defenderChariot to Piece.create(PieceType.CHARIOT, Faction.WHITE)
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
        val falconerCoord = Coordinate.fromNotation("k18")!!
        val blackSovereignCoord = Coordinate.fromNotation("k21")!!

        val state = bareState(
            pieces = mapOf(
                Coordinate.fromNotation("k1")!! to Piece.create(PieceType.SOVEREIGN, Faction.WHITE),
                blackSovereignCoord to Piece.create(PieceType.SOVEREIGN, Faction.BLACK),
                falconerCoord to Piece.create(PieceType.FALCONER, Faction.WHITE),
                Coordinate.fromNotation("j21")!! to Piece.create(PieceType.PIKEMAN, Faction.BLACK),
                Coordinate.fromNotation("l21")!! to Piece.create(PieceType.PIKEMAN, Faction.BLACK),
                Coordinate.fromNotation("j20")!! to Piece.create(PieceType.PIKEMAN, Faction.BLACK),
                Coordinate.fromNotation("l20")!! to Piece.create(PieceType.PIKEMAN, Faction.BLACK)
            ),
            activeFaction = Faction.BLACK
        )

        val legalMoves = RulesEngine.generateLegalMoves(state)
        assertTrue(legalMoves.isNotEmpty())
        assertNotEquals(GameStatus.CHECKMATE, state.status)
    }

    @Test
    fun testCalibratedBayesianEloV2Calculations() {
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

        val profile = UserProfile(elo = 1500, uncertainty = 250.0, gamesPlayed = 3)
        assertTrue("Games played < 5 must be provisional", profile.isProvisional)
        assertEquals("Conservative rating is max(100, elo - 2*sigma)", 1000, profile.conservativeRating)

        val veteranProfile = UserProfile(elo = 1600, uncertainty = 100.0, gamesPlayed = 20)
        assertFalse("Veteran player is not provisional", veteranProfile.isProvisional)
        assertEquals(1400, veteranProfile.conservativeRating)
    }
}
