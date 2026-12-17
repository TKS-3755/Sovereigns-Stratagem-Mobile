package com.example.engine

import com.example.model.*
import kotlin.math.abs

object RulesEngine {

    /**
     * Generates all legal moves for the active faction in the given game state (with check tags).
     */
    fun generateLegalMoves(state: GameState): List<Move> {
        if (state.isGameOver) return emptyList()

        val searchMoves = generateSearchMoves(state)
        val enemyFaction = state.activeFaction.opponent

        return searchMoves.map { move ->
            val nextState = applyMoveInternalFast(state, move)
            val enemySovereign = nextState.getSovereignCoord(enemyFaction)
            val isCheck = enemySovereign != null && isSquareAttacked(nextState, enemySovereign, state.activeFaction)
            move.withCheck(isCheck, false)
        }
    }

    /**
     * Ultra-fast legal move generation for internal Minimax search.
     * Eliminates recursive checkmate lookahead and formatting overhead.
     */
    fun generateSearchMoves(state: GameState): List<Move> {
        if (state.isGameOver) return emptyList()

        val pseudoMoves = generatePseudoLegalMoves(state, state.activeFaction)
        state.getSovereignCoord(state.activeFaction) ?: return pseudoMoves

        return pseudoMoves.filter { move ->
            val nextState = applyMoveInternalFast(state, move)
            val ownSovereign = nextState.getSovereignCoord(state.activeFaction)
            if (ownSovereign == null) {
                false
            } else {
                !isSquareAttacked(nextState, ownSovereign, state.activeFaction.opponent)
            }
        }
    }

    /**
     * Gets legal moves specifically originating from or executed by the piece at the given coordinate.
     */
    fun getLegalMovesForPiece(state: GameState, coord: Coordinate): List<Move> {
        return generateLegalMoves(state).filter { move ->
            when (move) {
                is Move.StandardMove -> move.from == coord
                is Move.CaptureMove -> move.from == coord
                is Move.IllusionistSwap -> move.from == coord
                is Move.RangerVolley -> move.rangerCoord == coord
                is Move.ZealotBloodlust -> move.from == coord
                is Move.GolemPush -> move.from == coord
                is Move.DervishCleave -> move.from == coord
                is Move.NecromancerRaise -> move.necromancerCoord == coord
                is Move.DragoonImpale -> move.from == coord
                is Move.AlmightyTransform -> move.coord == coord
                is Move.PassBonusMove -> move.coord == coord
                is Move.PlantMine -> move.sapperCoord == coord
                is Move.DetonateMine -> move.sapperCoord == coord
                is Move.CommandReposition -> move.commanderCoord == coord
                is Move.TrebuchetBombard -> move.trebuchetCoord == coord
                is Move.DropMove -> false
            }
        }
    }

    private fun isAdjacentToAnyInquisitor(
        state: GameState,
        coord: Coordinate,
        excludingCoord: Coordinate? = null
    ): Boolean {
        return state.board.any { (c, p) ->
            c != excludingCoord &&
                p.activeType == PieceType.INQUISITOR &&
                coord.chebyshevDistanceTo(c) <= 1
        }
    }

    /**
     * Commander's 3x3 Brace Aura shields friendly units (and Commander itself) from:
     * - Frontier Nerf Tides (Quicksand Mire & Frostlock Current)
     * - Enemy Golem Push / Crush
     * - Enemy Sapper Mine Shrapnel Detonation
     * Disabled if the Commander is condemned or adjacent to any Inquisitor.
     */
    fun isProtectedByCommanderBrace(
        state: GameState,
        coord: Coordinate,
        faction: Faction
    ): Boolean {
        return state.board.any { (c, p) ->
            p.faction == faction &&
                p.activeType == PieceType.COMMANDER &&
                !state.condemnedPieceIds.contains(p.id) &&
                !isAdjacentToAnyInquisitor(state, c) &&
                coord.chebyshevDistanceTo(c) <= 1
        }
    }

    /**
     * Quicksand Mire (Nerf A): Unbraced pieces starting on Frontier Rows 10–12 are slowed to max 1-step.
     */
    fun isMiredOnFrontier(state: GameState, from: Coordinate, piece: Piece): Boolean {
        if (!from.isFrontier) return false
        val tide = state.currentTideStatus
        if (!tide.enabled || tide.phase != FrontierTidePhase.NERF_A_MIRE) return false
        return !isProtectedByCommanderBrace(state, from, piece.faction)
    }

    /**
     * Frostlock Current (Nerf B): Unbraced pieces starting on Frontier Rows 10–12 have active skills suppressed.
     */
    fun isFrostlockedOnFrontier(state: GameState, from: Coordinate, piece: Piece): Boolean {
        if (!from.isFrontier) return false
        val tide = state.currentTideStatus
        if (!tide.enabled || tide.phase != FrontierTidePhase.NERF_B_FROSTLOCK) return false
        return !isProtectedByCommanderBrace(state, from, piece.faction)
    }

    fun isTailwindRelayActive(state: GameState): Boolean {
        val tide = state.currentTideStatus
        return tide.enabled && tide.phase == FrontierTidePhase.BUFF_A_TAILWIND
    }

    fun isGoldenTideActive(state: GameState): Boolean {
        val tide = state.currentTideStatus
        return tide.enabled && tide.phase == FrontierTidePhase.BUFF_B_GOLDEN_TIDE
    }

    fun isFrostlockDropFreezeActive(state: GameState): Boolean {
        val tide = state.currentTideStatus
        return tide.enabled && tide.phase == FrontierTidePhase.NERF_B_FROSTLOCK
    }

    /**
     * Generates all candidate pseudo-legal maneuvers and draft drops.
     */
    fun generatePseudoLegalMoves(state: GameState, faction: Faction): List<Move> {
        val moves = mutableListOf<Move>()

        // Pending Mystic bonus move after Illusionist swap
        val bonusCoord = state.pendingBonusMoveCoord
        if (bonusCoord != null && faction == state.activeFaction) {
            val bonusPiece = state.board[bonusCoord]
            if (bonusPiece != null && bonusPiece.faction == faction &&
                bonusPiece.activeType == PieceType.MYSTIC &&
                !state.condemnedPieceIds.contains(bonusPiece.id)
            ) {
                generateMysticMoves(state, bonusCoord, bonusPiece, moves)
            }
            moves.add(Move.PassBonusMove(bonusCoord, faction))
            return moves
        }

        // 1. Piece Maneuvers
        for ((coord, piece) in state.board) {
            if (piece.faction != faction) continue
            if (state.condemnedPieceIds.contains(piece.id)) continue
            if ((state.inquisitorCooldownTimers[piece.id] ?: 0) > 0) continue

            generatePieceMoves(state, coord, piece, moves)
        }

        // 2. Call to Arms (Draft & Drop)
        val seals = state.getSeals(faction)
        if (seals > 0) {
            for ((mercenaryType, count) in state.barracksPool) {
                if (count <= 0) continue
                val validDropCoords = getValidDropCoordinates(state, faction, mercenaryType)
                for (dropCoord in validDropCoords) {
                    moves.add(Move.DropMove(to = dropCoord, pieceType = mercenaryType, faction = faction))
                }
            }
        }

        return moves
    }

    /**
     * Gets valid drop coordinates for a draft action on 21x21 board, enforcing:
     * - 5x5 Citadel (I1–M5 / I17–M21) or Sovereign-adjacent empty squares
     * - Assassin Infiltration: any empty back-rank square (Row 1 / Row 21) or Frontier square (Rows 10–12)
     * - Buff A (Tailwind Relay): empty Frontier squares orthogonally adjacent to a non-condemned friendly unit on Frontier
     * - Nerf B (Frostlock Current): blocks all Frontier drops
     * - Inquisitor condemnation aura (cannot drop adjacent to an Inquisitor)
     * - Instant Threat Rule (cannot drop into a square that puts enemy Sovereign in check)
     */
    fun getValidDropCoordinates(state: GameState, faction: Faction, mercenaryType: PieceType): List<Coordinate> {
        val candidateCoords = mutableSetOf<Coordinate>()
        val sovereignCoord = state.getSovereignCoord(faction)
        val frostlockActive = isFrostlockDropFreezeActive(state)

        // 1. Empty squares inside 5x5 Citadel
        val rankRange = if (faction == Faction.WHITE) Coordinate.WHITE_CITADEL_RANKS else Coordinate.BLACK_CITADEL_RANKS
        for (f in Coordinate.CITADEL_FILES) {
            for (r in rankRange) {
                val coord = Coordinate(f, r)
                if (!state.board.containsKey(coord)) {
                    candidateCoords.add(coord)
                }
            }
        }

        // 2. Empty squares adjacent (Chebyshev dist 1) to Sovereign
        if (sovereignCoord != null) {
            for (df in -1..1) {
                for (dr in -1..1) {
                    if (df == 0 && dr == 0) continue
                    val coord = sovereignCoord.offset(df, dr) ?: continue
                    if (!state.board.containsKey(coord)) {
                        candidateCoords.add(coord)
                    }
                }
            }
        }

        // 3. Assassin Infiltration: Frontier Rows 10–12 (unless Frostlock) OR Back Ranks Row 1 / Row 21
        if (mercenaryType == PieceType.ASSASSIN) {
            for (f in 0..Coordinate.MAX_INDEX) {
                if (!frostlockActive) {
                    for (r in Coordinate.FRONTIER_RANKS) {
                        val frontierCoord = Coordinate(f, r)
                        if (!state.board.containsKey(frontierCoord)) {
                            candidateCoords.add(frontierCoord)
                        }
                    }
                }
                val r1Coord = Coordinate(f, 0)
                if (!state.board.containsKey(r1Coord)) {
                    candidateCoords.add(r1Coord)
                }
                val rMaxCoord = Coordinate(f, Coordinate.MAX_INDEX)
                if (!state.board.containsKey(rMaxCoord)) {
                    candidateCoords.add(rMaxCoord)
                }
            }
        }

        // 4. Buff A (Tailwind Relay): friendly non-condemned piece on Frontier allows dropping adjacent on Frontier
        if (isTailwindRelayActive(state) && !frostlockActive) {
            for ((coord, piece) in state.board) {
                if (piece.faction == faction && coord.isFrontier && !state.condemnedPieceIds.contains(piece.id)) {
                    val orthoDirs = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
                    for ((df, dr) in orthoDirs) {
                        val relayCoord = coord.offset(df, dr) ?: continue
                        if (relayCoord.isFrontier && !state.board.containsKey(relayCoord)) {
                            candidateCoords.add(relayCoord)
                        }
                    }
                }
            }
        }

        val enemySovereignCoord = state.getSovereignCoord(faction.opponent)

        return candidateCoords.filter { dropCoord ->
            // Frostlock Current freezes all drops onto Frontier Rows 10–12
            if (frostlockActive && dropCoord.isFrontier) {
                return@filter false
            }

            // Cannot drop onto an enemy mine (or any mine) directly to keep drops clean?
            // Actually dropping onto a visible mine wouldn't make tactical sense; prevent dropping on any active mine
            if (state.hasMineAt(dropCoord)) {
                return@filter false
            }

            // Inquisitor Aura check
            if (isAdjacentToAnyInquisitor(state, dropCoord)) {
                return@filter false
            }

            // Instant Threat Rule
            if (enemySovereignCoord != null) {
                val testPiece = Piece.create(mercenaryType, faction)
                val testBoard = state.board + (dropCoord to testPiece)
                val tempState = state.copy(board = testBoard)
                if (isSquareAttacked(tempState, enemySovereignCoord, faction)) {
                    return@filter false
                }
            }

            true
        }
    }

    private fun generatePieceMoves(
        state: GameState,
        from: Coordinate,
        piece: Piece,
        moves: MutableList<Move>
    ) {
        if (piece.type == PieceType.ALMIGHTY) {
            generateAlmightyMoves(state, from, piece, moves)
            return
        }
        when (piece.activeType) {
            PieceType.SOVEREIGN -> generateSovereignMoves(state, from, piece, moves)
            PieceType.SENTINEL -> generateSentinelMoves(state, from, piece, moves)
            PieceType.PIKEMAN -> generatePikemanMoves(state, from, piece, moves)
            PieceType.VETERAN -> generateVeteranMoves(state, from, piece, moves)
            PieceType.CAVALRY -> generateCavalryMoves(state, from, piece, moves)
            PieceType.ARTILLERY -> generateArtilleryMoves(state, from, piece, moves)
            PieceType.CHARIOT -> generateChariotMoves(state, from, piece, moves)
            PieceType.ASSASSIN -> generateAssassinMoves(state, from, piece, moves)
            PieceType.ZEALOT -> generateZealotMoves(state, from, piece, moves)
            PieceType.RANGER -> generateRangerMoves(state, from, piece, moves)
            PieceType.HOPLITE -> generateHopliteMoves(state, from, piece, moves)
            PieceType.MYSTIC -> generateMysticMoves(state, from, piece, moves)
            PieceType.ILLUSIONIST -> generateIllusionistMoves(state, from, piece, moves)
            PieceType.FALCONER -> generateFalconerMoves(state, from, piece, moves)
            PieceType.INQUISITOR -> generateInquisitorMoves(state, from, piece, moves)
            PieceType.GOLEM -> generateGolemMoves(state, from, piece, moves)
            PieceType.DERVISH -> generateDervishMoves(state, from, piece, moves)
            PieceType.NECROMANCER -> generateNecromancerMoves(state, from, piece, moves)
            PieceType.DRAGOON -> generateDragoonMoves(state, from, piece, moves)
            PieceType.SAPPER -> generateSapperMoves(state, from, piece, moves)
            PieceType.COMMANDER -> generateCommanderMoves(state, from, piece, moves)
            PieceType.ALMIGHTY -> generateAlmightyMoves(state, from, piece, moves)
        }
    }

    private fun generateSovereignMoves(state: GameState, from: Coordinate, piece: Piece, moves: MutableList<Move>) {
        for (df in -1..1) {
            for (dr in -1..1) {
                if (df == 0 && dr == 0) continue
                val to = from.offset(df, dr) ?: continue
                // Sovereign CANNOT leave its 5x5 Citadel
                if (to.isCitadel(piece.faction)) {
                    val destPiece = state.board[to]
                    if (destPiece == null) {
                        moves.add(Move.StandardMove(from, to, piece))
                    } else if (destPiece.faction != piece.faction && canCaptureTarget(state, from, piece, to, destPiece)) {
                        moves.add(Move.CaptureMove(from, to, piece, destPiece))
                    }
                }
            }
        }
    }

    private fun generateSentinelMoves(state: GameState, from: Coordinate, piece: Piece, moves: MutableList<Move>) {
        val mired = isMiredOnFrontier(state, from, piece)
        val maxDist = if (mired) 1 else 2
        val dirs = listOf(
            1 to 0, -1 to 0, 0 to 1, 0 to -1,
            1 to 1, 1 to -1, -1 to 1, -1 to -1
        )
        for ((df, dr) in dirs) {
            for (dist in 1..maxDist) {
                val to = from.offset(df * dist, dr * dist) ?: break
                // Sentinel cannot step onto Frontier (Rows 10–12) or enemy territory
                if (!to.isHomeTerritory(piece.faction)) break
                val destPiece = state.board[to]
                if (destPiece == null) {
                    moves.add(Move.StandardMove(from, to, piece))
                } else {
                    if (destPiece.faction != piece.faction && canCaptureTarget(state, from, piece, to, destPiece)) {
                        moves.add(Move.CaptureMove(from, to, piece, destPiece))
                    }
                    break
                }
            }
        }
    }

    private fun generatePikemanMoves(state: GameState, from: Coordinate, piece: Piece, moves: MutableList<Move>) {
        val forwardDir = piece.faction.forwardDirection
        val targetRank = from.rank + forwardDir

        if (targetRank in 0..Coordinate.MAX_INDEX) {
            val forwardCoord = Coordinate(from.file, targetRank)
            if (!state.board.containsKey(forwardCoord)) {
                val promotes = piece.type == PieceType.PIKEMAN &&
                    (if (piece.faction == Faction.WHITE) targetRank >= Coordinate.FRONTIER_RANKS.first else targetRank <= Coordinate.FRONTIER_RANKS.last)
                moves.add(Move.StandardMove(from, forwardCoord, piece, isPromotion = promotes))
            }

            for (df in listOf(-1, 1)) {
                val targetFile = from.file + df
                if (targetFile in 0..Coordinate.MAX_INDEX) {
                    val diagCoord = Coordinate(targetFile, targetRank)
                    val destPiece = state.board[diagCoord]
                    if (destPiece != null && destPiece.faction != piece.faction && canCaptureTarget(state, from, piece, diagCoord, destPiece)) {
                        val promotes = piece.type == PieceType.PIKEMAN &&
                            (if (piece.faction == Faction.WHITE) targetRank >= Coordinate.FRONTIER_RANKS.first else targetRank <= Coordinate.FRONTIER_RANKS.last)
                        moves.add(Move.CaptureMove(from, diagCoord, piece, destPiece, isPromotion = promotes))
                    }
                }
            }
        }

        // Buff B (Golden Tide): unpromoted Pikemen standing on Frontier temporarily fight with Veteran horizontal steps
        if (from.isFrontier && isGoldenTideActive(state)) {
            for (df in listOf(-1, 1)) {
                val horizCoord = from.offset(df, 0) ?: continue
                val destPiece = state.board[horizCoord]
                if (destPiece == null) {
                    moves.add(Move.StandardMove(from, horizCoord, piece))
                } else if (destPiece.faction != piece.faction && canCaptureTarget(state, from, piece, horizCoord, destPiece)) {
                    moves.add(Move.CaptureMove(from, horizCoord, piece, destPiece))
                }
            }
        }
    }

    private fun generateVeteranMoves(state: GameState, from: Coordinate, piece: Piece, moves: MutableList<Move>) {
        val forwardDir = piece.faction.forwardDirection
        val endRank = if (piece.faction == Faction.WHITE) Coordinate.MAX_INDEX else 0

        if (from.rank != endRank) {
            val forwardRank = from.rank + forwardDir
            if (forwardRank in 0..Coordinate.MAX_INDEX) {
                val forwardCoord = Coordinate(from.file, forwardRank)
                val destPiece = state.board[forwardCoord]
                if (destPiece == null) {
                    moves.add(Move.StandardMove(from, forwardCoord, piece))
                } else if (destPiece.faction != piece.faction && canCaptureTarget(state, from, piece, forwardCoord, destPiece)) {
                    moves.add(Move.CaptureMove(from, forwardCoord, piece, destPiece))
                }

                for (df in listOf(-1, 1)) {
                    val diagCoord = Coordinate.ofOrNull(from.file + df, forwardRank) ?: continue
                    val dPiece = state.board[diagCoord]
                    if (dPiece == null) {
                        moves.add(Move.StandardMove(from, diagCoord, piece))
                    } else if (dPiece.faction != piece.faction && canCaptureTarget(state, from, piece, diagCoord, dPiece)) {
                        moves.add(Move.CaptureMove(from, diagCoord, piece, dPiece))
                    }
                }
            }
        }

        // Horizontal left and right steps
        for (df in listOf(-1, 1)) {
            val horizCoord = from.offset(df, 0) ?: continue
            val destPiece = state.board[horizCoord]
            if (destPiece == null) {
                moves.add(Move.StandardMove(from, horizCoord, piece))
            } else if (destPiece.faction != piece.faction && canCaptureTarget(state, from, piece, horizCoord, destPiece)) {
                moves.add(Move.CaptureMove(from, horizCoord, piece, destPiece))
            }
        }

        // Buff A (Tailwind Relay): Veterans on Frontier gain 1-step backward diagonal agility
        if (from.isFrontier && isTailwindRelayActive(state)) {
            val backRank = from.rank - forwardDir
            if (backRank in 0..Coordinate.MAX_INDEX) {
                for (df in listOf(-1, 1)) {
                    val backDiag = Coordinate.ofOrNull(from.file + df, backRank) ?: continue
                    val dPiece = state.board[backDiag]
                    if (dPiece == null) {
                        moves.add(Move.StandardMove(from, backDiag, piece))
                    } else if (dPiece.faction != piece.faction && canCaptureTarget(state, from, piece, backDiag, dPiece)) {
                        moves.add(Move.CaptureMove(from, backDiag, piece, dPiece))
                    }
                }
            }
        }
    }

    private fun generateCavalryMoves(state: GameState, from: Coordinate, piece: Piece, moves: MutableList<Move>) {
        // Quicksand Mire caps unbraced Frontier movement to Chebyshev dist 1 -> Knight L-leap cannot execute
        if (isMiredOnFrontier(state, from, piece)) {
            for (df in -1..1) {
                for (dr in -1..1) {
                    if (df == 0 && dr == 0) continue
                    val to = from.offset(df, dr) ?: continue
                    val destPiece = state.board[to]
                    if (destPiece == null) {
                        moves.add(Move.StandardMove(from, to, piece))
                    } else if (destPiece.faction != piece.faction && canCaptureTarget(state, from, piece, to, destPiece)) {
                        moves.add(Move.CaptureMove(from, to, piece, destPiece))
                    }
                }
            }
            return
        }

        val offsets = listOf(
            1 to 2, 2 to 1, -1 to 2, -2 to 1,
            1 to -2, 2 to -1, -1 to -2, -2 to -1
        )
        for ((df, dr) in offsets) {
            val to = from.offset(df, dr) ?: continue
            val destPiece = state.board[to]
            if (destPiece == null) {
                moves.add(Move.StandardMove(from, to, piece))
            } else if (destPiece.faction != piece.faction && canCaptureTarget(state, from, piece, to, destPiece)) {
                moves.add(Move.CaptureMove(from, to, piece, destPiece))
            }
        }
    }

    private fun generateArtilleryMoves(state: GameState, from: Coordinate, piece: Piece, moves: MutableList<Move>) {
        val mired = isMiredOnFrontier(state, from, piece)
        val frostlocked = isFrostlockedOnFrontier(state, from, piece)
        val dirs = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)

        if (mired) {
            // Mired on Frontier: max 1 step peaceful move only (cannot fire screen shots)
            for ((df, dr) in dirs) {
                val to = from.offset(df, dr) ?: continue
                if (state.board[to] == null) {
                    moves.add(Move.StandardMove(from, to, piece))
                }
            }
            return
        }

        for ((df, dr) in dirs) {
            var step = 1
            var encounteredScreen = false

            while (true) {
                val to = from.offset(df * step, dr * step) ?: break
                val destPiece = state.board[to]

                if (!encounteredScreen) {
                    if (destPiece == null) {
                        moves.add(Move.StandardMove(from, to, piece))
                    } else {
                        if (frostlocked) break // Frostlock suppresses Artillery Screen Capture
                        encounteredScreen = true
                    }
                } else {
                    if (destPiece != null) {
                        if (destPiece.faction != piece.faction && canCaptureTarget(state, from, piece, to, destPiece)) {
                            moves.add(Move.CaptureMove(from, to, piece, destPiece))
                        }
                        break
                    }
                }
                step++
            }
        }
    }

    private fun generateChariotMoves(state: GameState, from: Coordinate, piece: Piece, moves: MutableList<Move>) {
        val maxStep = if (isMiredOnFrontier(state, from, piece)) 1 else Coordinate.BOARD_SIZE
        val dirs = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
        for ((df, dr) in dirs) {
            for (step in 1..maxStep) {
                val to = from.offset(df * step, dr * step) ?: break
                val destPiece = state.board[to]
                if (destPiece == null) {
                    moves.add(Move.StandardMove(from, to, piece))
                } else {
                    if (destPiece.faction != piece.faction && canCaptureTarget(state, from, piece, to, destPiece)) {
                        moves.add(Move.CaptureMove(from, to, piece, destPiece))
                    }
                    break
                }
            }
        }
    }

    private fun generateAssassinMoves(state: GameState, from: Coordinate, piece: Piece, moves: MutableList<Move>) {
        val mired = isMiredOnFrontier(state, from, piece)
        val orthoDirs = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
        for ((df, dr) in orthoDirs) {
            val to = from.offset(df, dr) ?: continue
            val destPiece = state.board[to]
            if (destPiece == null) {
                moves.add(Move.StandardMove(from, to, piece))
            } else if (destPiece.faction != piece.faction && canCaptureTarget(state, from, piece, to, destPiece)) {
                moves.add(Move.CaptureMove(from, to, piece, destPiece))
            }
        }

        // 2 squares diagonally (1 step if Mired on Frontier)
        val diagDirs = listOf(1 to 1, 1 to -1, -1 to 1, -1 to -1)
        for ((df, dr) in diagDirs) {
            if (mired) {
                val to = from.offset(df, dr) ?: continue
                val destPiece = state.board[to]
                if (destPiece == null) {
                    moves.add(Move.StandardMove(from, to, piece))
                } else if (destPiece.faction != piece.faction && canCaptureTarget(state, from, piece, to, destPiece)) {
                    moves.add(Move.CaptureMove(from, to, piece, destPiece))
                }
            } else {
                val midCoord = from.offset(df, dr) ?: continue
                if (!state.board.containsKey(midCoord)) {
                    val to = from.offset(df * 2, dr * 2) ?: continue
                    val destPiece = state.board[to]
                    if (destPiece == null) {
                        moves.add(Move.StandardMove(from, to, piece))
                    } else if (destPiece.faction != piece.faction && canCaptureTarget(state, from, piece, to, destPiece)) {
                        moves.add(Move.CaptureMove(from, to, piece, destPiece))
                    }
                }
            }
        }
    }

    private fun generateZealotMoves(state: GameState, from: Coordinate, piece: Piece, moves: MutableList<Move>) {
        val frostlocked = isFrostlockedOnFrontier(state, from, piece)
        val diagDirs = listOf(1 to 1, 1 to -1, -1 to 1, -1 to -1)
        for ((df, dr) in diagDirs) {
            val to = from.offset(df, dr) ?: continue
            val destPiece = state.board[to]
            if (destPiece == null) {
                moves.add(Move.StandardMove(from, to, piece))
            } else if (destPiece.faction != piece.faction && canCaptureTarget(state, from, piece, to, destPiece)) {
                moves.add(Move.CaptureMove(from, to, piece, destPiece))

                if (!frostlocked && !isAdjacentToAnyInquisitor(state, to, excludingCoord = to)) {
                    for (bdf in -1..1) {
                        for (bdr in -1..1) {
                            if (bdf == 0 && bdr == 0) continue
                            val bonusCoord = to.offset(bdf, bdr) ?: continue
                            val bonusPiece = state.board[bonusCoord]
                            if (bonusCoord == from || bonusPiece == null) {
                                moves.add(Move.ZealotBloodlust(from, to, bonusCoord, piece, destPiece, bonusVictim = null))
                            } else if (bonusPiece.faction != piece.faction && canCaptureTarget(state, to, piece, bonusCoord, bonusPiece)) {
                                moves.add(Move.ZealotBloodlust(from, to, bonusCoord, piece, destPiece, bonusVictim = bonusPiece))
                            }
                        }
                    }
                }
            }
        }
    }

    private fun generateRangerMoves(state: GameState, from: Coordinate, piece: Piece, moves: MutableList<Move>) {
        for (df in -1..1) {
            for (dr in -1..1) {
                if (df == 0 && dr == 0) continue
                val to = from.offset(df, dr) ?: continue
                val destPiece = state.board[to]
                if (destPiece == null) {
                    moves.add(Move.StandardMove(from, to, piece))
                } else if (destPiece.faction != piece.faction && canCaptureTarget(state, from, piece, to, destPiece)) {
                    moves.add(Move.CaptureMove(from, to, piece, destPiece))
                }
            }
        }

        // Volley suppressed if Mired or Frostlocked on Frontier
        if (isMiredOnFrontier(state, from, piece) || isFrostlockedOnFrontier(state, from, piece)) {
            return
        }

        val orthoDirs = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
        for ((df, dr) in orthoDirs) {
            val targetCoord = from.offset(df * 5, dr * 5) ?: continue
            var losClear = true
            for (step in 1..4) {
                val midCoord = Coordinate(from.file + df * step, from.rank + dr * step)
                if (state.board.containsKey(midCoord)) {
                    losClear = false
                    break
                }
            }
            if (losClear) {
                val targetPiece = state.board[targetCoord]
                if (targetPiece != null && targetPiece.faction != piece.faction &&
                    canCaptureTarget(state, from, piece, targetCoord, targetPiece)
                ) {
                    moves.add(Move.RangerVolley(from, targetCoord, piece, targetPiece))
                }
            }
        }
    }

    private fun generateHopliteMoves(state: GameState, from: Coordinate, piece: Piece, moves: MutableList<Move>) {
        val forwardDir = piece.faction.forwardDirection
        val forwardCoord = from.offset(0, forwardDir)
        if (forwardCoord != null) {
            val destPiece = state.board[forwardCoord]
            if (destPiece == null) {
                moves.add(Move.StandardMove(from, forwardCoord, piece))
            } else if (destPiece.faction != piece.faction && canCaptureTarget(state, from, piece, forwardCoord, destPiece)) {
                moves.add(Move.CaptureMove(from, forwardCoord, piece, destPiece))
            }
        }

        for (df in listOf(-1, 1)) {
            val horizCoord = from.offset(df, 0) ?: continue
            val destPiece = state.board[horizCoord]
            if (destPiece == null) {
                moves.add(Move.StandardMove(from, horizCoord, piece))
            } else if (destPiece.faction != piece.faction && canCaptureTarget(state, from, piece, horizCoord, destPiece)) {
                moves.add(Move.CaptureMove(from, horizCoord, piece, destPiece))
            }
        }
    }

    private fun generateMysticMoves(state: GameState, from: Coordinate, piece: Piece, moves: MutableList<Move>) {
        val maxStep = if (isMiredOnFrontier(state, from, piece)) 1 else Coordinate.BOARD_SIZE
        val diagDirs = listOf(1 to 1, 1 to -1, -1 to 1, -1 to -1)
        for ((df, dr) in diagDirs) {
            for (step in 1..maxStep) {
                val to = from.offset(df * step, dr * step) ?: break
                val destPiece = state.board[to]
                if (destPiece == null) {
                    moves.add(Move.StandardMove(from, to, piece))
                } else {
                    if (destPiece.faction != piece.faction && canCaptureTarget(state, from, piece, to, destPiece)) {
                        moves.add(Move.CaptureMove(from, to, piece, destPiece))
                    }
                    break
                }
            }
        }
    }

    private fun generateIllusionistMoves(state: GameState, from: Coordinate, piece: Piece, moves: MutableList<Move>) {
        if (from.isCitadel(piece.faction.opponent)) return
        if (isAdjacentToAnyInquisitor(state, from)) return
        if (isFrostlockedOnFrontier(state, from, piece)) return

        val mired = isMiredOnFrontier(state, from, piece)
        val illusionistInOwnCitadel = from.isCitadel(piece.faction)
        val illusionistOnOrBeyondFrontier = if (piece.faction == Faction.WHITE) {
            from.rank >= Coordinate.FRONTIER_RANKS.first
        } else {
            from.rank <= Coordinate.FRONTIER_RANKS.last
        }

        for ((targetCoord, targetPiece) in state.board) {
            if (targetCoord == from) continue
            if (targetPiece.faction != piece.faction) continue
            if (mired && from.chebyshevDistanceTo(targetCoord) > 1) continue

            val targetActiveType = targetPiece.activeType
            if (targetActiveType == PieceType.INQUISITOR || targetActiveType == PieceType.ALMIGHTY) continue
            if (targetActiveType == PieceType.SENTINEL && illusionistOnOrBeyondFrontier) continue
            if (targetActiveType == PieceType.SOVEREIGN && !illusionistInOwnCitadel) continue
            if (targetCoord.isCitadel(piece.faction.opponent)) continue
            if (isAdjacentToAnyInquisitor(state, targetCoord)) continue

            moves.add(Move.IllusionistSwap(from, targetCoord, piece, targetPiece))
        }
    }

    private fun generateFalconerMoves(state: GameState, from: Coordinate, piece: Piece, moves: MutableList<Move>) {
        if (isMiredOnFrontier(state, from, piece)) {
            // Mired Falconer can only shift 1 square peacefully
            for (df in -1..1) {
                for (dr in -1..1) {
                    if (df == 0 && dr == 0) continue
                    val to = from.offset(df, dr) ?: continue
                    if (state.board[to] == null) {
                        moves.add(Move.StandardMove(from, to, piece))
                    }
                }
            }
            return
        }

        val dirs = listOf(
            3 to 0, -3 to 0, 0 to 3, 0 to -3,
            3 to 3, 3 to -3, -3 to 3, -3 to -3
        )
        for ((df, dr) in dirs) {
            val to = from.offset(df, dr) ?: continue
            if (state.board[to] == null) {
                moves.add(Move.StandardMove(from, to, piece))
            }
        }
    }

    private fun generateInquisitorMoves(state: GameState, from: Coordinate, piece: Piece, moves: MutableList<Move>) {
        for (df in -1..1) {
            for (dr in -1..1) {
                if (df == 0 && dr == 0) continue
                val to = from.offset(df, dr) ?: continue
                val destPiece = state.board[to]
                if (destPiece == null) {
                    moves.add(Move.StandardMove(from, to, piece))
                } else if (destPiece.faction != piece.faction && canCaptureTarget(state, from, piece, to, destPiece)) {
                    moves.add(Move.CaptureMove(from, to, piece, destPiece))
                }
            }
        }
    }

    private fun generateGolemMoves(state: GameState, from: Coordinate, piece: Piece, moves: MutableList<Move>) {
        val frostlocked = isFrostlockedOnFrontier(state, from, piece)
        val orthoDirs = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
        for ((df, dr) in orthoDirs) {
            val to = from.offset(df, dr) ?: continue
            val destPiece = state.board[to]
            if (destPiece == null) {
                moves.add(Move.StandardMove(from, to, piece))
            } else if (!frostlocked && destPiece.faction != piece.faction) {
                if (destPiece.activeType == PieceType.SOVEREIGN) continue
                // Commander 3x3 Brace Aura prevents enemy Golem Push or Crush
                if (isProtectedByCommanderBrace(state, to, destPiece.faction)) continue

                val pushF = to.file + df
                val pushR = to.rank + dr

                // Golem cannot push a Sentinel onto or past the Frontier (Rows 10–12)
                if (destPiece.activeType == PieceType.SENTINEL) {
                    val pushesPastFrontier = if (destPiece.faction == Faction.WHITE) {
                        pushR >= Coordinate.FRONTIER_RANKS.first
                    } else {
                        pushR <= Coordinate.FRONTIER_RANKS.last
                    }
                    if (pushesPastFrontier) continue
                }

                val isOffBoard = pushF !in 0..Coordinate.MAX_INDEX || pushR !in 0..Coordinate.MAX_INDEX
                val pushCoord = if (!isOffBoard) Coordinate(pushF, pushR) else null
                val isBlocked = isOffBoard || state.board.containsKey(pushCoord)

                if (isBlocked) {
                    if (canCaptureTarget(state, from, piece, to, destPiece)) {
                        moves.add(Move.GolemPush(from, to, pushCoord, piece, destPiece, isCrushCapture = true))
                    }
                } else {
                    moves.add(Move.GolemPush(from, to, pushCoord, piece, destPiece, isCrushCapture = false))
                }
            }
        }
    }

    private fun generateDervishMoves(state: GameState, from: Coordinate, piece: Piece, moves: MutableList<Move>) {
        val mired = isMiredOnFrontier(state, from, piece)
        val frostlocked = isFrostlockedOnFrontier(state, from, piece)
        val stepDist = if (mired) 1 else 2
        val dirs = listOf(stepDist to 0, -stepDist to 0, 0 to stepDist, 0 to -stepDist)

        for ((df, dr) in dirs) {
            val to = from.offset(df, dr) ?: continue
            if (!state.board.containsKey(to)) {
                val suppressed = frostlocked || isAdjacentToAnyInquisitor(state, to)
                val cleaved = mutableListOf<Pair<Coordinate, Piece>>()
                if (!suppressed) {
                    for (cdf in -1..1) {
                        for (cdr in -1..1) {
                            if (cdf == 0 && cdr == 0) continue
                            val cCoord = to.offset(cdf, cdr) ?: continue
                            val cPiece = state.board[cCoord]
                            if (cPiece != null && cPiece.faction != piece.faction &&
                                (cPiece.type == PieceType.PIKEMAN || cPiece.type == PieceType.VETERAN)
                            ) {
                                cleaved.add(cCoord to cPiece)
                            }
                        }
                    }
                }
                moves.add(Move.DervishCleave(from, to, piece, cleaved))
            }
        }
    }

    private fun generateNecromancerMoves(state: GameState, from: Coordinate, piece: Piece, moves: MutableList<Move>) {
        val maxDist = if (isMiredOnFrontier(state, from, piece)) 1 else 3
        val diagDirs = listOf(1 to 1, 1 to -1, -1 to 1, -1 to -1)
        for ((df, dr) in diagDirs) {
            for (dist in 1..maxDist) {
                val to = from.offset(df * dist, dr * dist) ?: break
                val destPiece = state.board[to]
                if (destPiece == null) {
                    moves.add(Move.StandardMove(from, to, piece))
                } else {
                    if (destPiece.faction != piece.faction && canCaptureTarget(state, from, piece, to, destPiece)) {
                        moves.add(Move.CaptureMove(from, to, piece, destPiece))
                    }
                    break
                }
            }
        }

        if (isFrostlockedOnFrontier(state, from, piece)) return

        // Raise Vanguard: up to 21 Pikemen on board
        val pikemenOnBoard = state.getPikemenCountOnBoard(piece.faction)
        val capturedPikemenCount = if (piece.faction == Faction.WHITE) {
            state.capturedWhitePieces.count { it.type == PieceType.PIKEMAN || it.type == PieceType.VETERAN }
        } else {
            state.capturedBlackPieces.count { it.type == PieceType.PIKEMAN || it.type == PieceType.VETERAN }
        }

        if (pikemenOnBoard < 21 && capturedPikemenCount > 0) {
            for (df in -1..1) {
                for (dr in -1..1) {
                    if (df == 0 && dr == 0) continue
                    val spawnCoord = from.offset(df, dr) ?: continue
                    if (!state.board.containsKey(spawnCoord)) {
                        val spawnedPiece = Piece.create(PieceType.PIKEMAN, piece.faction)
                        moves.add(Move.NecromancerRaise(from, spawnCoord, piece, spawnedPiece))
                    }
                }
            }
        }
    }

    private fun generateDragoonMoves(state: GameState, from: Coordinate, piece: Piece, moves: MutableList<Move>) {
        val mired = isMiredOnFrontier(state, from, piece)
        val orthoDirs = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)

        if (mired) {
            // Mired Dragoon capped at 1 step orthogonal
            for ((df, dr) in orthoDirs) {
                val to = from.offset(df, dr) ?: continue
                val destPiece = state.board[to]
                if (destPiece == null) {
                    moves.add(Move.StandardMove(from, to, piece))
                } else if (destPiece.faction != piece.faction && canCaptureTarget(state, from, piece, to, destPiece)) {
                    moves.add(Move.CaptureMove(from, to, piece, destPiece))
                }
            }
            return
        }

        for ((df, dr) in orthoDirs) {
            val coord3 = from.offset(df * 3, dr * 3) ?: continue
            if (state.board.containsKey(coord3)) continue

            val coord1 = Coordinate(from.file + df, from.rank + dr)
            val coord2 = Coordinate(from.file + df * 2, from.rank + dr * 2)
            val p1 = state.board[coord1]
            val p2 = state.board[coord2]

            if (p1 == null && p2 == null) {
                moves.add(Move.StandardMove(from, coord3, piece))
            } else {
                if (p1 != null && p1.faction == piece.faction) continue
                if (p2 != null && p2.faction == piece.faction) continue

                val victims = mutableListOf<Pair<Coordinate, Piece>>()
                var blockedByShield = false
                if (p1 != null) {
                    if (canCaptureTarget(state, from, piece, coord1, p1)) {
                        victims.add(coord1 to p1)
                    } else {
                        blockedByShield = true
                    }
                }
                if (p2 != null) {
                    if (canCaptureTarget(state, from, piece, coord2, p2)) {
                        victims.add(coord2 to p2)
                    } else {
                        blockedByShield = true
                    }
                }
                if (!blockedByShield && victims.isNotEmpty()) {
                    moves.add(Move.DragoonImpale(from, coord3, piece, victims))
                }
            }
        }
    }

    private fun generateSapperMoves(state: GameState, from: Coordinate, piece: Piece, moves: MutableList<Move>) {
        // 1. Standard 1-square movement/capture in any direction
        for (df in -1..1) {
            for (dr in -1..1) {
                if (df == 0 && dr == 0) continue
                val to = from.offset(df, dr) ?: continue
                val destPiece = state.board[to]
                if (destPiece == null) {
                    moves.add(Move.StandardMove(from, to, piece))
                } else if (destPiece.faction != piece.faction && canCaptureTarget(state, from, piece, to, destPiece)) {
                    moves.add(Move.CaptureMove(from, to, piece, destPiece))
                }
            }
        }

        // Skills suppressed if Frostlocked (unbraced) or adjacent to any Inquisitor
        if (isFrostlockedOnFrontier(state, from, piece) || isAdjacentToAnyInquisitor(state, from)) {
            return
        }

        val friendlyMines = state.friendlyMines(piece.faction)

        // 2. Plant Mine (stationary): adjacent empty square outside both 5x5 Citadels and Inquisitor auras (max 2 per faction)
        if (friendlyMines.size < Coordinate.MAX_MINES_PER_FACTION) {
            for (df in -1..1) {
                for (dr in -1..1) {
                    if (df == 0 && dr == 0) continue
                    val mineCoord = from.offset(df, dr) ?: continue
                    if (mineCoord.isAnyCitadel) continue
                    if (state.board.containsKey(mineCoord)) continue
                    if (state.hasMineAt(mineCoord)) continue
                    if (isAdjacentToAnyInquisitor(state, mineCoord)) continue
                    moves.add(Move.PlantMine(sapperCoord = from, mineCoord = mineCoord, sapperPiece = piece))
                }
            }
        }

        // 3. Detonate Mine (stationary): detonate one friendly mine to clear adjacent enemy Pikemen & Veterans
        for (mine in friendlyMines) {
            if (isAdjacentToAnyInquisitor(state, mine.coord)) continue
            val detonated = mutableListOf<Pair<Coordinate, Piece>>()
            for (df in -1..1) {
                for (dr in -1..1) {
                    if (df == 0 && dr == 0) continue
                    val cCoord = mine.coord.offset(df, dr) ?: continue
                    val cPiece = state.board[cCoord] ?: continue
                    if (cPiece.faction != piece.faction &&
                        (cPiece.type == PieceType.PIKEMAN || cPiece.type == PieceType.VETERAN) &&
                        !isProtectedByCommanderBrace(state, cCoord, cPiece.faction)
                    ) {
                        detonated.add(cCoord to cPiece)
                    }
                }
            }
            moves.add(Move.DetonateMine(sapperCoord = from, mineCoord = mine.coord, sapperPiece = piece, detonatedPieces = detonated))
        }
    }

    private fun generateCommanderMoves(state: GameState, from: Coordinate, piece: Piece, moves: MutableList<Move>) {
        // 1. Move/capture 1 square orthogonally
        val orthoDirs = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
        for ((df, dr) in orthoDirs) {
            val to = from.offset(df, dr) ?: continue
            val destPiece = state.board[to]
            if (destPiece == null) {
                moves.add(Move.StandardMove(from, to, piece))
            } else if (destPiece.faction != piece.faction && canCaptureTarget(state, from, piece, to, destPiece)) {
                moves.add(Move.CaptureMove(from, to, piece, destPiece))
            }
        }

        // 2. Move/capture 1..2 squares diagonally (unblocked; capped to 1 if somehow Mired)
        val maxDiag = if (isMiredOnFrontier(state, from, piece)) 1 else 2
        val diagDirs = listOf(1 to 1, 1 to -1, -1 to 1, -1 to -1)
        for ((df, dr) in diagDirs) {
            for (dist in 1..maxDiag) {
                val to = from.offset(df * dist, dr * dist) ?: break
                val destPiece = state.board[to]
                if (destPiece == null) {
                    moves.add(Move.StandardMove(from, to, piece))
                } else {
                    if (destPiece.faction != piece.faction && canCaptureTarget(state, from, piece, to, destPiece)) {
                        moves.add(Move.CaptureMove(from, to, piece, destPiece))
                    }
                    break
                }
            }
        }

        // 3. Command Step (stationary): shift a non-condemned ally within dist <= 2 by 1 empty step
        if (isFrostlockedOnFrontier(state, from, piece) || isAdjacentToAnyInquisitor(state, from)) {
            return
        }

        for ((targetCoord, targetPiece) in state.board) {
            if (targetCoord == from) continue
            if (targetPiece.faction != piece.faction) continue
            if (from.chebyshevDistanceTo(targetCoord) > 2) continue
            if (state.condemnedPieceIds.contains(targetPiece.id)) continue
            if (targetPiece.isStationary) continue
            if ((state.inquisitorCooldownTimers[targetPiece.id] ?: 0) > 0) continue

            for (df in -1..1) {
                for (dr in -1..1) {
                    if (df == 0 && dr == 0) continue
                    val destCoord = targetCoord.offset(df, dr) ?: continue
                    if (state.board.containsKey(destCoord)) continue
                    // Respect territory locks
                    if (targetPiece.activeType == PieceType.SOVEREIGN && !destCoord.isCitadel(targetPiece.faction)) continue
                    if (targetPiece.activeType == PieceType.SENTINEL && !destCoord.isHomeTerritory(targetPiece.faction)) continue

                    moves.add(
                        Move.CommandReposition(
                            commanderCoord = from,
                            targetCoord = targetCoord,
                            destinationCoord = destCoord,
                            commanderPiece = piece,
                            targetPiece = targetPiece
                        )
                    )
                }
            }
        }
    }

    private fun generateAlmightyMoves(state: GameState, from: Coordinate, piece: Piece, moves: MutableList<Move>) {
        if (piece.isStationary) return

        if (piece.transformedType != null) {
            when (piece.transformedType) {
                PieceType.SOVEREIGN -> generateSovereignMoves(state, from, piece, moves)
                PieceType.SENTINEL -> generateSentinelMoves(state, from, piece, moves)
                PieceType.PIKEMAN -> generatePikemanMoves(state, from, piece, moves)
                PieceType.VETERAN -> generateVeteranMoves(state, from, piece, moves)
                PieceType.CAVALRY -> generateCavalryMoves(state, from, piece, moves)
                PieceType.ARTILLERY -> generateArtilleryMoves(state, from, piece, moves)
                PieceType.CHARIOT -> generateChariotMoves(state, from, piece, moves)
                PieceType.ASSASSIN -> generateAssassinMoves(state, from, piece, moves)
                PieceType.ZEALOT -> generateZealotMoves(state, from, piece, moves)
                PieceType.RANGER -> generateRangerMoves(state, from, piece, moves)
                PieceType.HOPLITE -> generateHopliteMoves(state, from, piece, moves)
                PieceType.MYSTIC -> generateMysticMoves(state, from, piece, moves)
                PieceType.ILLUSIONIST -> generateIllusionistMoves(state, from, piece, moves)
                PieceType.FALCONER -> generateFalconerMoves(state, from, piece, moves)
                PieceType.INQUISITOR -> generateInquisitorMoves(state, from, piece, moves)
                PieceType.GOLEM -> generateGolemMoves(state, from, piece, moves)
                PieceType.DERVISH -> generateDervishMoves(state, from, piece, moves)
                PieceType.NECROMANCER -> generateNecromancerMoves(state, from, piece, moves)
                PieceType.DRAGOON -> generateDragoonMoves(state, from, piece, moves)
                PieceType.SAPPER -> generateSapperMoves(state, from, piece, moves)
                PieceType.COMMANDER -> generateCommanderMoves(state, from, piece, moves)
                else -> {}
            }
            if (!isFrostlockedOnFrontier(state, from, piece)) {
                moves.add(Move.AlmightyTransform(from, piece, targetType = null))
            }
        } else {
            val orthoDirs = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
            for ((df, dr) in orthoDirs) {
                val to = from.offset(df, dr) ?: continue
                val destPiece = state.board[to]
                if (destPiece == null) {
                    moves.add(Move.StandardMove(from, to, piece))
                } else if (destPiece.faction != piece.faction &&
                    destPiece.type != PieceType.SOVEREIGN &&
                    canCaptureTarget(state, from, piece, to, destPiece)
                ) {
                    moves.add(Move.CaptureMove(from, to, piece, destPiece))
                }
            }
        }

        if (isFrostlockedOnFrontier(state, from, piece)) return

        if (state.isTournamentMimicMode) {
            for (targetType in state.barracksPool.keys) {
                if (!targetType.isMercenary) continue
                if (targetType == PieceType.ALMIGHTY || targetType == PieceType.ASSASSIN) continue
                if (targetType == piece.transformedType) continue
                moves.add(Move.AlmightyTransform(from, piece, targetType = targetType))
            }
        } else {
            val isAtOrBeyondFrontier = if (piece.faction == Faction.WHITE) {
                from.rank >= Coordinate.FRONTIER_RANKS.first
            } else {
                from.rank <= Coordinate.FRONTIER_RANKS.last
            }
            val isBehindFrontier = from.isHomeTerritory(piece.faction)

            for (targetType in PieceType.entries) {
                if (targetType == PieceType.ALMIGHTY) continue
                if (targetType == piece.transformedType) continue
                if (targetType == PieceType.SOVEREIGN) continue
                if (targetType == PieceType.ASSASSIN) continue
                if (targetType == PieceType.VETERAN && !isAtOrBeyondFrontier) continue
                if (targetType == PieceType.SENTINEL && !isBehindFrontier) continue

                moves.add(Move.AlmightyTransform(from, piece, targetType = targetType))
            }
        }
    }

    /**
     * Checks if a target piece can be captured by an attacking piece.
     * Enforces Illusionist smoke bomb and Hoplite Shield Wall (unless condemned by an Inquisitor).
     */
    fun canCaptureTarget(
        state: GameState,
        attackerCoord: Coordinate,
        attackerPiece: Piece,
        targetCoord: Coordinate,
        targetPiece: Piece
    ): Boolean {
        if (targetPiece.activeType == PieceType.ILLUSIONIST &&
            targetCoord == state.illusionistSmokeCoord &&
            state.illusionistSmokeTurnsRemaining > 0
        ) {
            return false
        }

        if (targetPiece.activeType == PieceType.HOPLITE &&
            !state.condemnedPieceIds.contains(targetPiece.id) &&
            !isAdjacentToAnyInquisitor(state, targetCoord)
        ) {
            val isDirectlyInFront = if (targetPiece.faction == Faction.WHITE) {
                attackerCoord.file == targetCoord.file && attackerCoord.rank > targetCoord.rank
            } else {
                attackerCoord.file == targetCoord.file && attackerCoord.rank < targetCoord.rank
            }
            if (isDirectlyInFront) {
                return false
            }
        }
        return true
    }

    fun isSquareAttacked(state: GameState, targetCoord: Coordinate, attackingFaction: Faction): Boolean {
        for ((coord, piece) in state.board) {
            if (piece.faction != attackingFaction) continue
            if (canPieceDirectlyAttack(state, coord, piece, targetCoord)) {
                return true
            }
        }
        return false
    }

    fun canPieceDirectlyAttack(
        state: GameState,
        from: Coordinate,
        piece: Piece,
        targetCoord: Coordinate
    ): Boolean {
        val df = targetCoord.file - from.file
        val dr = targetCoord.rank - from.rank
        val absDf = abs(df)
        val absDr = abs(dr)
        val mired = isMiredOnFrontier(state, from, piece)
        val frostlocked = isFrostlockedOnFrontier(state, from, piece)

        return when (piece.activeType) {
            PieceType.SOVEREIGN -> {
                absDf <= 1 && absDr <= 1 && (absDf + absDr > 0) && targetCoord.isCitadel(piece.faction)
            }
            PieceType.SENTINEL -> {
                val isDiagOrOrtho = (absDf == 0 || absDr == 0 || absDf == absDr)
                val dist = maxOf(absDf, absDr)
                val maxD = if (mired) 1 else 2
                if (!isDiagOrOrtho || dist !in 1..maxD || !targetCoord.isHomeTerritory(piece.faction)) return false
                if (dist == 2) {
                    val stepF = if (df == 0) 0 else df / absDf
                    val stepR = if (dr == 0) 0 else dr / absDr
                    !state.board.containsKey(Coordinate(from.file + stepF, from.rank + stepR))
                } else true
            }
            PieceType.PIKEMAN -> {
                val forwardDir = piece.faction.forwardDirection
                val forwardHit = dr == forwardDir && absDf == 1
                val goldenHit = from.isFrontier && isGoldenTideActive(state) && dr == 0 && absDf == 1
                forwardHit || goldenHit
            }
            PieceType.VETERAN -> {
                val forwardDir = piece.faction.forwardDirection
                val isAtEndRank = from.rank == (if (piece.faction == Faction.WHITE) Coordinate.MAX_INDEX else 0)
                val tailwindHit = from.isFrontier && isTailwindRelayActive(state) && dr == -forwardDir && absDf == 1
                if (isAtEndRank) {
                    (dr == 0 && absDf == 1) || tailwindHit
                } else {
                    (dr == forwardDir && absDf <= 1) || (dr == 0 && absDf == 1) || tailwindHit
                }
            }
            PieceType.CAVALRY -> {
                if (mired) absDf <= 1 && absDr <= 1 && (absDf + absDr > 0)
                else (absDf == 1 && absDr == 2) || (absDf == 2 && absDr == 1)
            }
            PieceType.ARTILLERY -> {
                if (mired || frostlocked) return false
                if (absDf != 0 && absDr != 0) return false
                val stepF = if (df == 0) 0 else df / absDf
                val stepR = if (dr == 0) 0 else dr / absDr
                var step = 1
                var screens = 0
                while (true) {
                    val currF = from.file + stepF * step
                    val currR = from.rank + stepR * step
                    if (currF == targetCoord.file && currR == targetCoord.rank) {
                        return screens == 1
                    }
                    if (currF !in 0..Coordinate.MAX_INDEX || currR !in 0..Coordinate.MAX_INDEX) return false
                    if (state.board.containsKey(Coordinate(currF, currR))) {
                        screens++
                        if (screens > 1) return false
                    }
                    step++
                }
                false
            }
            PieceType.CHARIOT -> {
                if (mired) return (absDf == 1 && absDr == 0) || (absDf == 0 && absDr == 1)
                if (absDf != 0 && absDr != 0) return false
                val stepF = if (df == 0) 0 else df / absDf
                val stepR = if (dr == 0) 0 else dr / absDr
                var step = 1
                while (true) {
                    val currF = from.file + stepF * step
                    val currR = from.rank + stepR * step
                    if (currF == targetCoord.file && currR == targetCoord.rank) {
                        return true
                    }
                    if (currF !in 0..Coordinate.MAX_INDEX || currR !in 0..Coordinate.MAX_INDEX) return false
                    if (state.board.containsKey(Coordinate(currF, currR))) {
                        return false
                    }
                    step++
                }
                false
            }
            PieceType.ASSASSIN -> {
                if ((absDf == 1 && absDr == 0) || (absDf == 0 && absDr == 1)) return true
                if (mired) return absDf == 1 && absDr == 1
                if (absDf == 2 && absDr == 2) {
                    val mid = Coordinate(from.file + df / 2, from.rank + dr / 2)
                    return !state.board.containsKey(mid)
                }
                false
            }
            PieceType.ZEALOT -> {
                absDf == 1 && absDr == 1
            }
            PieceType.RANGER -> {
                if (absDf <= 1 && absDr <= 1 && (absDf + absDr > 0)) return true
                if (mired || frostlocked) return false
                if ((absDf == 5 && absDr == 0) || (absDf == 0 && absDr == 5)) {
                    val stepF = if (df == 0) 0 else df / absDf
                    val stepR = if (dr == 0) 0 else dr / absDr
                    for (step in 1..4) {
                        if (state.board.containsKey(Coordinate(from.file + stepF * step, from.rank + stepR * step))) {
                            return false
                        }
                    }
                    return true
                }
                false
            }
            PieceType.HOPLITE -> {
                val forwardDir = piece.faction.forwardDirection
                (dr == forwardDir && absDf == 0) || (dr == 0 && absDf == 1)
            }
            PieceType.MYSTIC -> {
                if (mired) return absDf == 1 && absDr == 1
                if (absDf != absDr || absDf == 0) return false
                val stepF = df / absDf
                val stepR = dr / absDr
                var step = 1
                while (true) {
                    val currF = from.file + stepF * step
                    val currR = from.rank + stepR * step
                    if (currF == targetCoord.file && currR == targetCoord.rank) {
                        return true
                    }
                    if (currF !in 0..Coordinate.MAX_INDEX || currR !in 0..Coordinate.MAX_INDEX) return false
                    if (state.board.containsKey(Coordinate(currF, currR))) {
                        return false
                    }
                    step++
                }
                false
            }
            PieceType.ILLUSIONIST -> false
            PieceType.FALCONER -> {
                if (mired) return false
                (absDf == 3 && absDr == 0) || (absDf == 0 && absDr == 3) || (absDf == 3 && absDr == 3)
            }
            PieceType.INQUISITOR -> {
                absDf <= 1 && absDr <= 1 && (absDf + absDr > 0)
            }
            PieceType.GOLEM -> {
                if (frostlocked) return false
                (absDf == 1 && absDr == 0) || (absDf == 0 && absDr == 1)
            }
            PieceType.DERVISH -> false
            PieceType.SAPPER -> {
                absDf <= 1 && absDr <= 1 && (absDf + absDr > 0)
            }
            PieceType.COMMANDER -> {
                if ((absDf == 1 && absDr == 0) || (absDf == 0 && absDr == 1)) return true
                if (absDf == 1 && absDr == 1) return true
                if (!mired && absDf == 2 && absDr == 2) {
                    val mid = Coordinate(from.file + df / 2, from.rank + dr / 2)
                    return !state.board.containsKey(mid)
                }
                false
            }
            PieceType.NECROMANCER -> {
                val maxD = if (mired) 1 else 3
                if (absDf != absDr || absDf !in 1..maxD) return false
                val stepF = df / absDf
                val stepR = dr / absDr
                for (s in 1 until absDf) {
                    if (state.board.containsKey(Coordinate(from.file + stepF * s, from.rank + stepR * s))) {
                        return false
                    }
                }
                true
            }
            PieceType.DRAGOON -> {
                if (mired) return (absDf == 1 && absDr == 0) || (absDf == 0 && absDr == 1)
                if (absDf != 0 && absDr != 0) return false
                val dist = maxOf(absDf, absDr)
                if (dist !in 1..2) return false
                val stepF = if (df == 0) 0 else df / absDf
                val stepR = if (dr == 0) 0 else dr / absDr
                val landingF = from.file + stepF * 3
                val landingR = from.rank + stepR * 3
                if (landingF !in 0..Coordinate.MAX_INDEX || landingR !in 0..Coordinate.MAX_INDEX) return false
                if (state.board.containsKey(Coordinate(landingF, landingR))) return false
                val otherStep = if (dist == 1) 2 else 1
                val otherCoord = Coordinate(from.file + stepF * otherStep, from.rank + stepR * otherStep)
                val otherPiece = state.board[otherCoord]
                otherPiece == null || otherPiece.faction != piece.faction
            }
            PieceType.ALMIGHTY -> false
        }
    }

    /**
     * Applies a move to the game state and returns the resulting new state.
     */
    fun applyMove(state: GameState, move: Move): GameState {
        val nextState = applyMoveInternal(state, move, skipCheckEval = false)
        val evaluatedState = evaluateEndConditions(nextState)
        val finalState = checkAndApplyInsufficientMaterialBounty(evaluatedState)

        val logEntry = createGameLogEntry(state, finalState, move)
        val updatedLogs = finalState.gameLogs + listOfNotNull(logEntry)

        return finalState.copy(gameLogs = updatedLogs)
    }

    private fun createGameLogEntry(prevState: GameState, nextState: GameState, move: Move): GameLogEntry {
        val faction = prevState.activeFaction
        val moveNum = prevState.fullMoveCount

        var eventType = GameLogEventType.MOVE
        var desc = when (move) {
            is Move.StandardMove -> {
                if (move.isPromotion) {
                    eventType = GameLogEventType.PROMOTION
                    "Pikeman advanced to ${move.to.notation} and PROMOTED to Veteran!"
                } else {
                    "${move.piece.type.displayName} moved from ${move.from.notation} to ${move.to.notation}"
                }
            }
            is Move.CaptureMove -> {
                eventType = GameLogEventType.CAPTURE
                val promoStr = if (move.isPromotion) " (Promoted to Veteran!)" else ""
                "${move.piece.type.displayName} captured ${move.capturedPiece.type.displayName} at ${move.to.notation}$promoStr"
            }
            is Move.DropMove -> {
                eventType = GameLogEventType.CALL_TO_ACTION
                "Drafted ${move.pieceType.displayName} to ${move.to.notation} (-1 Seal)"
            }
            is Move.RangerVolley -> {
                eventType = GameLogEventType.SPECIAL_ABILITY
                "Ranger fired Volley from ${move.rangerCoord.notation} destroying ${move.capturedPiece.type.displayName} at ${move.targetCoord.notation}"
            }
            is Move.DragoonImpale -> {
                eventType = GameLogEventType.SPECIAL_ABILITY
                val count = move.impaledPieces.size
                "Dragoon Impale charge to ${move.landingCoord.notation} crushing $count piece(s)!"
            }
            is Move.DervishCleave -> {
                eventType = GameLogEventType.SPECIAL_ABILITY
                val count = move.cleavedPieces.size
                "Dervish Whirlwind Cleave at ${move.to.notation} cutting down $count adjacent enemy piece(s)!"
            }
            is Move.GolemPush -> {
                eventType = GameLogEventType.SPECIAL_ABILITY
                val crushStr = if (move.isCrushCapture) " (CRUSH DESTROYED!)" else ""
                "Golem pushed enemy at ${move.enemyCoord.notation}$crushStr"
            }
            is Move.ZealotBloodlust -> {
                eventType = GameLogEventType.SPECIAL_ABILITY
                if (move.bonusVictim != null) {
                    "Zealot Bloodlust Chain Kill slaying ${move.capturedPiece.type.displayName} at ${move.captureCoord.notation} and ${move.bonusVictim.type.displayName} at ${move.bonusCoord.notation}!"
                } else {
                    "Zealot Bloodlust frenzy slaying ${move.capturedPiece.type.displayName} at ${move.captureCoord.notation} (stepped to ${move.bonusCoord.notation})"
                }
            }
            is Move.IllusionistSwap -> {
                eventType = GameLogEventType.SPECIAL_ABILITY
                "Illusionist Phase Shift swapped positions with piece at ${move.targetCoord.notation}"
            }
            is Move.NecromancerRaise -> {
                eventType = GameLogEventType.SPECIAL_ABILITY
                "Necromancer invoked Dark Ritual raising fallen Vanguard at ${move.spawnCoord.notation}!"
            }
            is Move.AlmightyTransform -> {
                eventType = GameLogEventType.SPECIAL_ABILITY
                val formName = if (prevState.isTournamentMimicMode) "Mimic" else "Almighty"
                if (move.targetType != null) {
                    val turns = if (prevState.isTournamentMimicMode) 2 else 1
                    "$formName Shapeshift at ${move.coord.notation} transformed into ${move.targetType.displayName}° (Stationary for $turns turn${if (turns > 1) "s" else ""})"
                } else {
                    "$formName Shapeshift at ${move.coord.notation} reverted to base form"
                }
            }
            is Move.PassBonusMove -> {
                eventType = GameLogEventType.MOVE
                "Mystic at ${move.coord.notation} passed its bonus Illusionist-swap move"
            }
            is Move.PlantMine -> {
                eventType = GameLogEventType.SPECIAL_ABILITY
                "Sapper planted a visible mine at ${move.mineCoord.notation}"
            }
            is Move.DetonateMine -> {
                eventType = GameLogEventType.SPECIAL_ABILITY
                val count = move.detonatedPieces.size
                "Sapper detonated mine at ${move.mineCoord.notation}, eliminating $count light infantry unit(s)!"
            }
            is Move.CommandReposition -> {
                eventType = GameLogEventType.SPECIAL_ABILITY
                "Commander shifted ${move.targetPiece.type.displayName} from ${move.targetCoord.notation} to ${move.destinationCoord.notation}"
            }
            is Move.TrebuchetBombard -> {
                eventType = GameLogEventType.SPECIAL_ABILITY
                "Trebuchet bombarded ${move.targetZoneCoords.joinToString(",") { it.notation }}"
            }
        }

        // Check if an enemy mine triggered during this move
        if (prevState.activeMines.size > nextState.activeMines.size && move !is Move.DetonateMine) {
            val removedMine = prevState.activeMines.firstOrNull { m -> nextState.activeMines.none { it.coord == m.coord } }
            if (removedMine != null) {
                val survivingAtMine = nextState.board[removedMine.coord]
                if (survivingAtMine?.activeType == PieceType.SAPPER && survivingAtMine.faction != removedMine.faction) {
                    desc += " • Sapper safely defused enemy mine at ${removedMine.coord.notation}!"
                } else {
                    desc += " • Enemy mine detonated at ${removedMine.coord.notation}, capturing the intruder!"
                }
            }
        }

        // Golden Tide Seal Grant alert
        if (nextState.goldenTideClaimedCycles.size > prevState.goldenTideClaimedCycles.size) {
            desc += " • Golden Tide Bonus: +1 Draft Seal!"
        }

        if (nextState.status == GameStatus.CHECK) {
            eventType = GameLogEventType.CHECK
            desc += " • Check!"
        } else if (nextState.isGameOver) {
            eventType = GameLogEventType.GAME_OVER
            desc += " • ${nextState.statusMessage}"
        } else if (nextState.insufficientMaterialBountiesGiven > prevState.insufficientMaterialBountiesGiven) {
            eventType = GameLogEventType.INSUFFICIENT_MATERIAL_BOUNTY
            desc += " • Emergency Bounty Triggered (+${Coordinate.MAX_SEALS} Seals each)"
        } else if (nextState.canClaimFiftyMoveDraw) {
            eventType = GameLogEventType.FIFTY_MOVE_WARNING
            desc += " • 50-Move Draw Available (${nextState.halfMoveClock / 2} moves)"
        } else if (nextState.isLowMomentum && !prevState.isLowMomentum) {
            eventType = GameLogEventType.FIFTY_MOVE_WARNING
            desc += " • Low Momentum Entered (50+ moves)"
        } else if (nextState.halfMoveClock in 80..99 && nextState.halfMoveClock % 10 == 0) {
            eventType = GameLogEventType.FIFTY_MOVE_WARNING
            desc += " • 50-Move Clock (${nextState.halfMoveClock}/100)"
        }

        return GameLogEntry(
            moveNumber = moveNum,
            faction = faction,
            eventType = eventType,
            notation = move.toSsnString(),
            description = desc
        )
    }

    fun hasSufficientTheoreticalMaterial(state: GameState, faction: Faction): Boolean {
        if (state.getSeals(faction) > 0 && state.barracksPool.values.any { it > 0 }) {
            return true
        }
        val factionPieces = state.board.values.filter { it.faction == faction }
        if (factionPieces.any { it.type == PieceType.PIKEMAN || it.type == PieceType.VETERAN }) {
            return true
        }
        if (factionPieces.any { it.type.isMercenary }) {
            return true
        }
        val sentinelCount = factionPieces.count { it.type == PieceType.SENTINEL }
        if (sentinelCount >= 2) {
            return true
        }
        return false
    }

    fun checkAndApplyInsufficientMaterialBounty(state: GameState): GameState {
        if (state.isGameOver || state.pendingBonusMoveCoord != null) return state
        val whiteSufficient = hasSufficientTheoreticalMaterial(state, Faction.WHITE)
        val blackSufficient = hasSufficientTheoreticalMaterial(state, Faction.BLACK)

        if (!whiteSufficient && !blackSufficient) {
            if (state.insufficientMaterialBountiesGiven < 1) {
                val replenishedBarracks = state.barracksPool.mapValues { 4 }
                return state.copy(
                    whiteSeals = Coordinate.MAX_SEALS,
                    blackSeals = Coordinate.MAX_SEALS,
                    barracksPool = replenishedBarracks,
                    insufficientMaterialBountiesGiven = state.insufficientMaterialBountiesGiven + 1,
                    statusMessage = "⚔️ Unwinnable Game Reset! Draft Seal counters reset to ${Coordinate.MAX_SEALS} and Barracks refilled (Limit: once per match)!"
                )
            } else {
                return state.copy(
                    status = GameStatus.DRAW_INSUFFICIENT_MATERIAL,
                    winner = null,
                    statusMessage = "Draw by Insufficient Material: Theoretical stalemate reached and unwinnable reset already used."
                )
            }
        }
        return state
    }

    fun applyMoveFast(state: GameState, move: Move): GameState {
        val next = applyMoveInternalFast(state, move)
        val activeSov = next.getSovereignCoord(next.activeFaction)
        val oppSov = next.getSovereignCoord(next.activeFaction.opponent)
        if (activeSov == null) {
            return next.copy(status = GameStatus.CHECKMATE, winner = next.activeFaction.opponent)
        }
        if (oppSov == null) {
            return next.copy(status = GameStatus.CHECKMATE, winner = next.activeFaction)
        }
        return next
    }

    private fun applyMoveInternalFast(state: GameState, move: Move): GameState {
        val newBoard = state.board.toMutableMap()
        val newMines = state.activeMines.toMutableList()
        val newGoldenClaims = state.goldenTideClaimedCycles.toMutableSet()
        var newWhiteSeals = state.whiteSeals
        var newBlackSeals = state.blackSeals
        val newCondemnedTimers = state.condemnedTimers.toMutableMap()
        val newCooldownTimers = state.inquisitorCooldownTimers.toMutableMap()
        var nextPendingBonusCoord: Coordinate? = null

        val stationaryDuration = if (state.isTournamentMimicMode) 2 else 1
        val triggersMysticBonus = move is Move.IllusionistSwap && move.targetPiece.activeType == PieceType.MYSTIC

        if (!triggersMysticBonus) {
            for ((c, p) in newBoard.toList()) {
                if (p.faction == state.activeFaction) {
                    if (p.isStationary && (move !is Move.AlmightyTransform || c != move.coord)) {
                        newBoard[c] = p.tickStationary()
                    }
                    newCondemnedTimers[p.id]?.let { rem ->
                        if (rem <= 1) newCondemnedTimers.remove(p.id) else newCondemnedTimers[p.id] = rem - 1
                    }
                    newCooldownTimers[p.id]?.let { rem ->
                        if (rem <= 1) newCooldownTimers.remove(p.id) else newCooldownTimers[p.id] = rem - 1
                    }
                }
            }
        }

        fun removeCapturedTimers(captured: Piece) {
            newCondemnedTimers.remove(captured.id)
            newCooldownTimers.remove(captured.id)
        }

        var frontierRewardEarned = false
        val currentTide = state.currentTideStatus
        val checkGoldenTide = currentTide.enabled && currentTide.phase == FrontierTidePhase.BUFF_B_GOLDEN_TIDE

        val landChecks = mutableListOf<Pair<Coordinate, Piece>>()

        when (move) {
            is Move.StandardMove -> {
                newBoard.remove(move.from)
                val movedPiece = if (move.isPromotion) move.piece.promote() else move.piece
                newBoard[move.to] = movedPiece
                landChecks.add(move.to to movedPiece)
                if (move.isPromotion && move.to.isFrontier) frontierRewardEarned = true
            }
            is Move.CaptureMove -> {
                newBoard.remove(move.from)
                removeCapturedTimers(move.capturedPiece)
                val movedPiece = if (move.isPromotion) move.piece.promote() else move.piece
                newBoard[move.to] = movedPiece
                landChecks.add(move.to to movedPiece)
                if (move.to.isFrontier || move.from.isFrontier) frontierRewardEarned = true
            }
            is Move.DropMove -> {
                if (move.faction == Faction.WHITE) newWhiteSeals-- else newBlackSeals--
                val dropped = Piece.create(move.pieceType, move.faction)
                newBoard[move.to] = dropped
            }
            is Move.IllusionistSwap -> {
                newBoard[move.from] = move.targetPiece
                newBoard[move.targetCoord] = move.illusionistPiece
                landChecks.add(move.from to move.targetPiece)
                landChecks.add(move.targetCoord to move.illusionistPiece)
                if (move.targetPiece.activeType == PieceType.MYSTIC) {
                    nextPendingBonusCoord = move.from
                }
            }
            is Move.RangerVolley -> {
                removeCapturedTimers(move.capturedPiece)
                newBoard.remove(move.targetCoord)
                if (move.targetCoord.isFrontier) frontierRewardEarned = true
            }
            is Move.ZealotBloodlust -> {
                newBoard.remove(move.from)
                removeCapturedTimers(move.capturedPiece)
                newBoard.remove(move.captureCoord)
                if (move.bonusVictim != null) {
                    removeCapturedTimers(move.bonusVictim)
                    newBoard.remove(move.bonusCoord)
                }
                newBoard[move.bonusCoord] = move.zealotPiece
                landChecks.add(move.bonusCoord to move.zealotPiece)
                if (move.captureCoord.isFrontier || move.bonusCoord.isFrontier) frontierRewardEarned = true
            }
            is Move.GolemPush -> {
                newBoard.remove(move.from)
                newBoard[move.enemyCoord] = move.golemPiece
                landChecks.add(move.enemyCoord to move.golemPiece)
                if (move.isCrushCapture) {
                    removeCapturedTimers(move.pushedPiece)
                    if (move.enemyCoord.isFrontier) frontierRewardEarned = true
                } else if (move.pushedCoord != null) {
                    newBoard[move.pushedCoord] = move.pushedPiece
                    landChecks.add(move.pushedCoord to move.pushedPiece)
                }
            }
            is Move.DervishCleave -> {
                newBoard.remove(move.from)
                newBoard[move.to] = move.dervishPiece
                landChecks.add(move.to to move.dervishPiece)
                for ((c, p) in move.cleavedPieces) {
                    removeCapturedTimers(p)
                    newBoard.remove(c)
                    if (c.isFrontier) frontierRewardEarned = true
                }
            }
            is Move.NecromancerRaise -> {
                newBoard[move.spawnCoord] = move.spawnedPiece
                landChecks.add(move.spawnCoord to move.spawnedPiece)
            }
            is Move.DragoonImpale -> {
                newBoard.remove(move.from)
                for ((c, p) in move.impaledPieces) {
                    removeCapturedTimers(p)
                    newBoard.remove(c)
                    if (c.isFrontier) frontierRewardEarned = true
                }
                newBoard[move.landingCoord] = move.dragoonPiece
                landChecks.add(move.landingCoord to move.dragoonPiece)
            }
            is Move.AlmightyTransform -> {
                val existing = newBoard[move.coord] ?: move.almightyPiece
                val turns = if (move.targetType != null) stationaryDuration else 0
                newBoard[move.coord] = existing.transformTo(move.targetType, turns)
            }
            is Move.PassBonusMove -> {}
            is Move.PlantMine -> {
                newMines.add(FrontierMine(move.mineCoord, move.faction))
            }
            is Move.DetonateMine -> {
                newMines.removeAll { it.coord == move.mineCoord }
                for ((c, p) in move.detonatedPieces) {
                    removeCapturedTimers(p)
                    newBoard.remove(c)
                    if (c.isFrontier) frontierRewardEarned = true
                }
            }
            is Move.CommandReposition -> {
                newBoard.remove(move.targetCoord)
                newBoard[move.destinationCoord] = move.targetPiece
                landChecks.add(move.destinationCoord to move.targetPiece)
            }
            is Move.TrebuchetBombard -> {
                for (c in move.targetZoneCoords) {
                    newBoard.remove(c)?.let { removeCapturedTimers(it) }
                }
            }
        }

        // Resolve Enemy Mine Triggers & Sapper Defusals on landed coordinates
        val survivingLandChecks = mutableListOf<Pair<Coordinate, Piece>>()
        for ((coord, piece) in landChecks) {
            val mineIdx = newMines.indexOfFirst { it.coord == coord && it.faction != piece.faction }
            if (mineIdx >= 0) {
                val isAdjInq = newBoard.any { (c, p) ->
                    c != coord && p.activeType == PieceType.INQUISITOR && coord.chebyshevDistanceTo(c) <= 1
                }
                val canDefuse = piece.activeType == PieceType.SAPPER &&
                    !newCondemnedTimers.containsKey(piece.id) &&
                    !isAdjInq
                newMines.removeAt(mineIdx)
                if (canDefuse) {
                    survivingLandChecks.add(coord to piece)
                } else {
                    newBoard.remove(coord)
                    removeCapturedTimers(piece)
                    if (coord.isFrontier) frontierRewardEarned = true
                }
            } else {
                survivingLandChecks.add(coord to piece)
            }
        }

        // Inquisitor Condemnation & Cooldowns (only on surviving movers, skip IllusionistSwap non-inq? Keep consistent)
        if (move !is Move.IllusionistSwap) {
            for ((coord, piece) in survivingLandChecks) {
                if (piece.activeType == PieceType.INQUISITOR) {
                    newCooldownTimers[piece.id] = 1
                    for (df in -1..1) {
                        for (dr in -1..1) {
                            if (df == 0 && dr == 0) continue
                            val adjCoord = coord.offset(df, dr) ?: continue
                            val adj = newBoard[adjCoord]
                            if (adj != null) {
                                newCondemnedTimers[adj.id] = 1
                            }
                        }
                    }
                }
                if (newBoard.any { (c, p) -> c != coord && p.activeType == PieceType.INQUISITOR && coord.chebyshevDistanceTo(c) <= 1 }) {
                    newCondemnedTimers[piece.id] = 1
                }
            }
        }

        if (checkGoldenTide && frontierRewardEarned) {
            val claimKey = "${state.activeFaction.name[0]}:${currentTide.cycleIndex}"
            if (newGoldenClaims.add(claimKey)) {
                if (state.activeFaction == Faction.WHITE) {
                    newWhiteSeals = (newWhiteSeals + 1).coerceAtMost(Coordinate.MAX_SEALS)
                } else {
                    newBlackSeals = (newBlackSeals + 1).coerceAtMost(Coordinate.MAX_SEALS)
                }
            }
        }

        val nextSmokeCoord: Coordinate?
        val nextSmokeTurns: Int
        if (move is Move.IllusionistSwap && newBoard[move.targetCoord]?.activeType == PieceType.ILLUSIONIST) {
            nextSmokeCoord = move.targetCoord
            nextSmokeTurns = 2
        } else if (state.illusionistSmokeTurnsRemaining > 1) {
            nextSmokeCoord = state.illusionistSmokeCoord
            nextSmokeTurns = state.illusionistSmokeTurnsRemaining - 1
        } else {
            nextSmokeCoord = null
            nextSmokeTurns = 0
        }

        val turnCompleted = nextPendingBonusCoord == null
        val nextFaction = if (turnCompleted) state.activeFaction.opponent else state.activeFaction
        return state.copy(
            board = newBoard,
            activeFaction = nextFaction,
            whiteSeals = newWhiteSeals,
            blackSeals = newBlackSeals,
            condemnedPieceIds = newCondemnedTimers.keys.toSet(),
            condemnedTimers = newCondemnedTimers,
            inquisitorCooldownTimers = newCooldownTimers,
            pendingBonusMoveCoord = nextPendingBonusCoord,
            illusionistSmokeCoord = nextSmokeCoord,
            illusionistSmokeTurnsRemaining = nextSmokeTurns,
            moveHistory = state.moveHistory + move,
            fullMoveCount = if (turnCompleted && state.activeFaction == Faction.BLACK) state.fullMoveCount + 1 else state.fullMoveCount,
            activeMines = newMines,
            goldenTideClaimedCycles = newGoldenClaims
        )
    }

    private fun applyMoveInternal(state: GameState, move: Move, skipCheckEval: Boolean): GameState {
        val newBoard = state.board.toMutableMap()
        val capturedWhite = state.capturedWhitePieces.toMutableList()
        val capturedBlack = state.capturedBlackPieces.toMutableList()
        val newMines = state.activeMines.toMutableList()
        val newGoldenClaims = state.goldenTideClaimedCycles.toMutableSet()
        var newWhiteSeals = state.whiteSeals
        var newBlackSeals = state.blackSeals
        val newBarracks = state.barracksPool.toMutableMap()
        var resetHalfMove = false
        var resetLowMomentum = false

        val newCondemnedTimers = state.condemnedTimers.toMutableMap()
        val newCooldownTimers = state.inquisitorCooldownTimers.toMutableMap()
        var nextPendingBonusCoord: Coordinate? = null

        val stationaryDuration = if (state.isTournamentMimicMode) 2 else 1
        val triggersMysticBonus = move is Move.IllusionistSwap && move.targetPiece.activeType == PieceType.MYSTIC

        if (!triggersMysticBonus) {
            for ((c, p) in newBoard.toList()) {
                if (p.faction == state.activeFaction) {
                    if (p.isStationary && (move !is Move.AlmightyTransform || c != move.coord)) {
                        newBoard[c] = p.tickStationary()
                    }
                    newCondemnedTimers[p.id]?.let { rem ->
                        if (rem <= 1) newCondemnedTimers.remove(p.id) else newCondemnedTimers[p.id] = rem - 1
                    }
                    newCooldownTimers[p.id]?.let { rem ->
                        if (rem <= 1) newCooldownTimers.remove(p.id) else newCooldownTimers[p.id] = rem - 1
                    }
                }
            }
        }

        fun recordCapture(captured: Piece) {
            resetHalfMove = true
            resetLowMomentum = true
            newCondemnedTimers.remove(captured.id)
            newCooldownTimers.remove(captured.id)
            if (captured.faction == Faction.WHITE) {
                capturedWhite.add(captured)
            } else {
                capturedBlack.add(captured)
            }
        }

        fun checkCrossedFrontier(from: Coordinate, to: Coordinate, faction: Faction) {
            val crossed = when (faction) {
                Faction.WHITE -> from.rank < Coordinate.FRONTIER_RANKS.first && to.rank >= Coordinate.FRONTIER_RANKS.first
                Faction.BLACK -> from.rank > Coordinate.FRONTIER_RANKS.last && to.rank <= Coordinate.FRONTIER_RANKS.last
            }
            if (crossed) resetLowMomentum = true
        }

        var frontierRewardEarned = false
        val currentTide = state.currentTideStatus
        val checkGoldenTide = currentTide.enabled && currentTide.phase == FrontierTidePhase.BUFF_B_GOLDEN_TIDE

        val landChecks = mutableListOf<Pair<Coordinate, Piece>>()

        when (move) {
            is Move.StandardMove -> {
                if (move.isPromotion) {
                    resetHalfMove = true
                    resetLowMomentum = true
                    if (move.to.isFrontier) frontierRewardEarned = true
                }
                checkCrossedFrontier(move.from, move.to, move.piece.faction)
                newBoard.remove(move.from)
                val movedPiece = if (move.isPromotion) move.piece.promote() else move.piece
                newBoard[move.to] = movedPiece
                landChecks.add(move.to to movedPiece)
            }

            is Move.CaptureMove -> {
                resetHalfMove = true
                resetLowMomentum = true
                if (move.to.isFrontier || move.from.isFrontier) frontierRewardEarned = true
                checkCrossedFrontier(move.from, move.to, move.piece.faction)
                newBoard.remove(move.from)
                recordCapture(move.capturedPiece)
                val movedPiece = if (move.isPromotion) move.piece.promote() else move.piece
                newBoard[move.to] = movedPiece
                landChecks.add(move.to to movedPiece)
            }

            is Move.DropMove -> {
                resetHalfMove = true
                resetLowMomentum = true
                if (move.faction == Faction.WHITE) newWhiteSeals-- else newBlackSeals--
                val count = newBarracks[move.pieceType] ?: 0
                if (count > 0) {
                    newBarracks[move.pieceType] = count - 1
                }
                val droppedPiece = Piece.create(move.pieceType, move.faction)
                newBoard[move.to] = droppedPiece
            }

            is Move.IllusionistSwap -> {
                newBoard[move.from] = move.targetPiece
                newBoard[move.targetCoord] = move.illusionistPiece
                landChecks.add(move.from to move.targetPiece)
                landChecks.add(move.targetCoord to move.illusionistPiece)
                if (move.targetPiece.activeType == PieceType.MYSTIC) {
                    nextPendingBonusCoord = move.from
                }
            }

            is Move.RangerVolley -> {
                resetHalfMove = true
                resetLowMomentum = true
                if (move.targetCoord.isFrontier) frontierRewardEarned = true
                recordCapture(move.capturedPiece)
                newBoard.remove(move.targetCoord)
            }

            is Move.ZealotBloodlust -> {
                resetHalfMove = true
                resetLowMomentum = true
                if (move.captureCoord.isFrontier || move.bonusCoord.isFrontier) frontierRewardEarned = true
                checkCrossedFrontier(move.from, move.bonusCoord, move.zealotPiece.faction)
                newBoard.remove(move.from)
                recordCapture(move.capturedPiece)
                newBoard.remove(move.captureCoord)
                if (move.bonusVictim != null) {
                    recordCapture(move.bonusVictim)
                    newBoard.remove(move.bonusCoord)
                }
                newBoard[move.bonusCoord] = move.zealotPiece
                landChecks.add(move.bonusCoord to move.zealotPiece)
            }

            is Move.GolemPush -> {
                checkCrossedFrontier(move.from, move.enemyCoord, move.golemPiece.faction)
                newBoard.remove(move.from)
                newBoard[move.enemyCoord] = move.golemPiece
                landChecks.add(move.enemyCoord to move.golemPiece)
                if (move.isCrushCapture) {
                    recordCapture(move.pushedPiece)
                    if (move.enemyCoord.isFrontier) frontierRewardEarned = true
                } else if (move.pushedCoord != null) {
                    newBoard[move.pushedCoord] = move.pushedPiece
                    landChecks.add(move.pushedCoord to move.pushedPiece)
                }
            }

            is Move.DervishCleave -> {
                checkCrossedFrontier(move.from, move.to, move.dervishPiece.faction)
                newBoard.remove(move.from)
                newBoard[move.to] = move.dervishPiece
                landChecks.add(move.to to move.dervishPiece)
                for ((cleaveCoord, cleavePiece) in move.cleavedPieces) {
                    recordCapture(cleavePiece)
                    newBoard.remove(cleaveCoord)
                    if (cleaveCoord.isFrontier) frontierRewardEarned = true
                }
            }

            is Move.NecromancerRaise -> {
                newBoard[move.spawnCoord] = move.spawnedPiece
                landChecks.add(move.spawnCoord to move.spawnedPiece)
                if (move.spawnedPiece.faction == Faction.WHITE) {
                    val idx = capturedWhite.indexOfFirst { it.type == PieceType.PIKEMAN || it.type == PieceType.VETERAN }
                    if (idx >= 0) capturedWhite.removeAt(idx)
                } else {
                    val idx = capturedBlack.indexOfFirst { it.type == PieceType.PIKEMAN || it.type == PieceType.VETERAN }
                    if (idx >= 0) capturedBlack.removeAt(idx)
                }
            }

            is Move.DragoonImpale -> {
                resetHalfMove = true
                resetLowMomentum = true
                checkCrossedFrontier(move.from, move.landingCoord, move.dragoonPiece.faction)
                newBoard.remove(move.from)
                for ((impaleCoord, impalePiece) in move.impaledPieces) {
                    recordCapture(impalePiece)
                    newBoard.remove(impaleCoord)
                    if (impaleCoord.isFrontier) frontierRewardEarned = true
                }
                newBoard[move.landingCoord] = move.dragoonPiece
                landChecks.add(move.landingCoord to move.dragoonPiece)
            }

            is Move.AlmightyTransform -> {
                val existing = newBoard[move.coord] ?: move.almightyPiece
                val turns = if (move.targetType != null) stationaryDuration else 0
                newBoard[move.coord] = existing.transformTo(move.targetType, turns)
            }

            is Move.PassBonusMove -> {}

            is Move.PlantMine -> {
                newMines.add(FrontierMine(move.mineCoord, move.faction))
            }

            is Move.DetonateMine -> {
                newMines.removeAll { it.coord == move.mineCoord }
                for ((detCoord, detPiece) in move.detonatedPieces) {
                    recordCapture(detPiece)
                    newBoard.remove(detCoord)
                    if (detCoord.isFrontier) frontierRewardEarned = true
                }
            }

            is Move.CommandReposition -> {
                checkCrossedFrontier(move.targetCoord, move.destinationCoord, move.targetPiece.faction)
                newBoard.remove(move.targetCoord)
                newBoard[move.destinationCoord] = move.targetPiece
                landChecks.add(move.destinationCoord to move.targetPiece)
            }

            is Move.TrebuchetBombard -> {
                for (c in move.targetZoneCoords) {
                    newBoard.remove(c)?.let { recordCapture(it) }
                }
            }
        }

        // Resolve Enemy Mine Triggers & Sapper Defusal
        val survivingLandChecks = mutableListOf<Pair<Coordinate, Piece>>()
        for ((coord, piece) in landChecks) {
            val mineIdx = newMines.indexOfFirst { it.coord == coord && it.faction != piece.faction }
            if (mineIdx >= 0) {
                val isAdjInq = newBoard.any { (c, p) ->
                    c != coord && p.activeType == PieceType.INQUISITOR && coord.chebyshevDistanceTo(c) <= 1
                }
                val canDefuse = piece.activeType == PieceType.SAPPER &&
                    !newCondemnedTimers.containsKey(piece.id) &&
                    !isAdjInq
                newMines.removeAt(mineIdx)
                if (canDefuse) {
                    survivingLandChecks.add(coord to piece)
                } else {
                    newBoard.remove(coord)
                    recordCapture(piece)
                    if (coord.isFrontier) frontierRewardEarned = true
                }
            } else {
                survivingLandChecks.add(coord to piece)
            }
        }

        // Apply Step of Condemnation & Inquisitor cooldowns
        if (move !is Move.IllusionistSwap) {
            for ((coord, piece) in survivingLandChecks) {
                if (piece.activeType == PieceType.INQUISITOR) {
                    newCooldownTimers[piece.id] = 1
                    for (df in -1..1) {
                        for (dr in -1..1) {
                            if (df == 0 && dr == 0) continue
                            val adjCoord = coord.offset(df, dr) ?: continue
                            val adj = newBoard[adjCoord]
                            if (adj != null) {
                                newCondemnedTimers[adj.id] = 1
                            }
                        }
                    }
                }
                val adjacentToOtherInquisitor = newBoard.any { (c, p) ->
                    c != coord && p.activeType == PieceType.INQUISITOR && coord.chebyshevDistanceTo(c) <= 1
                }
                if (adjacentToOtherInquisitor) {
                    newCondemnedTimers[piece.id] = 1
                }
            }
        }

        // Golden Tide first Frontier capture/promotion Seal bonus
        if (checkGoldenTide && frontierRewardEarned) {
            val claimKey = "${state.activeFaction.name[0]}:${currentTide.cycleIndex}"
            if (newGoldenClaims.add(claimKey)) {
                if (state.activeFaction == Faction.WHITE) {
                    newWhiteSeals = (newWhiteSeals + 1).coerceAtMost(Coordinate.MAX_SEALS)
                } else {
                    newBlackSeals = (newBlackSeals + 1).coerceAtMost(Coordinate.MAX_SEALS)
                }
            }
        }

        val newCondemnedIds = newCondemnedTimers.keys.toSet()
        val newCondemnedInqCoords = newBoard.filter { it.value.activeType == PieceType.INQUISITOR }.keys.toSet()

        for ((c, p) in newBoard.toList()) {
            val shouldBeCondemned = newCondemnedIds.contains(p.id)
            if (p.isCondemned != shouldBeCondemned) {
                newBoard[c] = p.setCondemned(shouldBeCondemned)
            }
        }

        val nextSmokeCoord: Coordinate?
        val nextSmokeTurns: Int
        if (move is Move.IllusionistSwap && newBoard[move.targetCoord]?.activeType == PieceType.ILLUSIONIST) {
            nextSmokeCoord = move.targetCoord
            nextSmokeTurns = 2
        } else if (state.illusionistSmokeTurnsRemaining > 1) {
            nextSmokeCoord = state.illusionistSmokeCoord
            nextSmokeTurns = state.illusionistSmokeTurnsRemaining - 1
        } else {
            nextSmokeCoord = null
            nextSmokeTurns = 0
        }

        val turnCompleted = nextPendingBonusCoord == null
        val nextFaction = if (turnCompleted) state.activeFaction.opponent else state.activeFaction
        val nextFullMove = if (turnCompleted && state.activeFaction == Faction.BLACK) state.fullMoveCount + 1 else state.fullMoveCount

        val enemySovAfter = newBoard.entries.find { it.value.type == PieceType.SOVEREIGN && it.value.faction == state.activeFaction.opponent }?.key
        val deliveredCheck = !skipCheckEval && enemySovAfter != null &&
            isSquareAttacked(state.copy(board = newBoard, activeMines = newMines), enemySovAfter, state.activeFaction)
        if (deliveredCheck) {
            resetLowMomentum = true
        }

        val isBonusFollowUp = state.pendingBonusMoveCoord != null
        val nextHalfMove = when {
            resetHalfMove -> 0
            isBonusFollowUp -> state.halfMoveClock
            else -> state.halfMoveClock + 1
        }
        val nextLowMomentum = when {
            resetLowMomentum -> 0
            isBonusFollowUp -> state.lowMomentumHalfMoveClock
            else -> state.lowMomentumHalfMoveClock + 1
        }

        val intermediate = state.copy(
            board = newBoard,
            activeFaction = nextFaction,
            whiteSeals = newWhiteSeals,
            blackSeals = newBlackSeals,
            barracksPool = newBarracks,
            capturedWhitePieces = capturedWhite,
            capturedBlackPieces = capturedBlack,
            condemnedPieceIds = newCondemnedIds,
            condemnedTimers = newCondemnedTimers,
            inquisitorCooldownTimers = newCooldownTimers,
            condemnedInquisitorCoords = newCondemnedInqCoords,
            pendingBonusMoveCoord = nextPendingBonusCoord,
            illusionistSmokeCoord = nextSmokeCoord,
            illusionistSmokeTurnsRemaining = nextSmokeTurns,
            moveHistory = state.moveHistory + move,
            halfMoveClock = nextHalfMove,
            lowMomentumHalfMoveClock = nextLowMomentum,
            fullMoveCount = nextFullMove,
            activeMines = newMines,
            goldenTideClaimedCycles = newGoldenClaims
        )

        val updatedPositionHistory = if (turnCompleted && !skipCheckEval) {
            val key = intermediate.toPositionKey()
            val prevCount = state.positionHistory[key] ?: 0
            state.positionHistory + (key to (prevCount + 1))
        } else {
            state.positionHistory
        }

        return intermediate.copy(positionHistory = updatedPositionHistory)
    }

    private fun evaluateEndConditions(state: GameState): GameState {
        val activeSovereign = state.getSovereignCoord(state.activeFaction)
        val opponentSovereign = state.getSovereignCoord(state.activeFaction.opponent)

        if (activeSovereign == null) {
            return state.copy(
                status = GameStatus.CHECKMATE,
                winner = state.activeFaction.opponent,
                statusMessage = "${state.activeFaction.opponent.displayName} captured the Sovereign and reigns victorious!"
            )
        }
        if (opponentSovereign == null) {
            return state.copy(
                status = GameStatus.CHECKMATE,
                winner = state.activeFaction,
                statusMessage = "${state.activeFaction.displayName} captured the Sovereign and reigns victorious!"
            )
        }

        if (state.pendingBonusMoveCoord != null) {
            val isInCheck = isSquareAttacked(state, activeSovereign, state.activeFaction.opponent)
            return state.copy(
                status = if (isInCheck) GameStatus.CHECK else GameStatus.IN_PROGRESS,
                statusMessage = "${state.activeFaction.displayName}'s Mystic bonus move! Tap a diagonal square or Skip."
            )
        }

        val currentKey = state.toPositionKey()
        if ((state.positionHistory[currentKey] ?: 0) >= 3) {
            return state.copy(
                status = GameStatus.DRAW_REPETITION,
                winner = null,
                statusMessage = "Draw by Threefold Repetition: Exact board position occurred 3 times."
            )
        }

        if (state.halfMoveClock >= 160 && state.lowMomentumHalfMoveClock >= 160) {
            return state.copy(
                status = GameStatus.DRAW_EIGHTY_MOVES,
                winner = null,
                statusMessage = "Draw by 80-Move Rule: 80 full moves elapsed in Low Momentum without capture, promotion, or draft."
            )
        }

        val threateningInquisitor = state.board.entries.find { (c, p) ->
            p.faction == state.activeFaction.opponent &&
                p.activeType == PieceType.INQUISITOR &&
                c.chebyshevDistanceTo(activeSovereign) <= 1 &&
                activeSovereign.isCitadel(state.activeFaction)
        }
        if (threateningInquisitor != null) {
            val inqCoord = threateningInquisitor.key
            val inqInsideCitadel = inqCoord.isCitadel(state.activeFaction)
            val inqProtected = isSquareAttacked(state, inqCoord, state.activeFaction.opponent)
            if (!inqInsideCitadel || inqProtected) {
                return state.copy(
                    status = GameStatus.CHECKMATE,
                    winner = state.activeFaction.opponent,
                    statusMessage = "Regicide! Inquisitor condemned ${state.activeFaction.displayName}'s Sovereign inside the Citadel!"
                )
            }
        }

        val isInCheck = isSquareAttacked(state, activeSovereign, state.activeFaction.opponent)
        val legalMoves = generateLegalMoves(state)

        if (legalMoves.isEmpty()) {
            return if (isInCheck) {
                val checkingPieces = state.board.filter { (c, p) ->
                    p.faction == state.activeFaction.opponent && canPieceDirectlyAttack(state, c, p, activeSovereign)
                }
                val onlyFalconersChecking = checkingPieces.isNotEmpty() && checkingPieces.values.all { it.activeType == PieceType.FALCONER }
                if (onlyFalconersChecking) {
                    val escapeSquares = mutableListOf<Coordinate>()
                    for (df in -1..1) {
                        for (dr in -1..1) {
                            if (df == 0 && dr == 0) continue
                            val to = activeSovereign.offset(df, dr) ?: continue
                            if (to.isCitadel(state.activeFaction) && !state.board.containsKey(to)) {
                                val nonFalconerAttacking = state.board.any { (ac, ap) ->
                                    ap.faction == state.activeFaction.opponent &&
                                        ap.activeType != PieceType.FALCONER &&
                                        canPieceDirectlyAttack(state, ac, ap, to)
                                }
                                if (!nonFalconerAttacking) escapeSquares.add(to)
                            }
                        }
                    }
                    if (escapeSquares.isNotEmpty()) {
                        return state.copy(
                            status = GameStatus.CHECK,
                            statusMessage = "Falconer check! (Falconer cannot deliver final checkmate on its own)."
                        )
                    }
                }
                state.copy(
                    status = GameStatus.CHECKMATE,
                    winner = state.activeFaction.opponent,
                    statusMessage = "Checkmate! ${state.activeFaction.opponent.displayName} defeats ${state.activeFaction.displayName}."
                )
            } else {
                state.copy(
                    status = GameStatus.STALEMATE,
                    winner = null,
                    statusMessage = "Draw by Stalemate: ${state.activeFaction.displayName} has no legal moves and is not in check."
                )
            }
        }

        val status = if (isInCheck) GameStatus.CHECK else GameStatus.IN_PROGRESS
        val ssn = state.moveHistory.lastOrNull()?.toSsnString() ?: ""
        val checkAlert = if (isInCheck) " Sovereign in check!" else ""
        val momentumTag = if (state.isLowMomentum) " [Low Momentum]" else ""
        val message = "${state.activeFaction.displayName}'s turn ($ssn).$checkAlert$momentumTag"

        return state.copy(
            status = status,
            statusMessage = message
        )
    }
}
