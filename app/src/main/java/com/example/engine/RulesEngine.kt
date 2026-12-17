package com.example.engine

import com.example.model.*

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
     * Ultra-fast legal move generation for internal MCTS search and rollouts.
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
                is Move.DropMove -> false
            }
        }
    }

    private fun generateLegalMovesForFaction(state: GameState, faction: Faction): List<Move> {
        val factionState = if (state.activeFaction == faction) state else state.copy(activeFaction = faction, pendingBonusMoveCoord = null)
        val pseudoMoves = generatePseudoLegalMoves(factionState, faction)
        return pseudoMoves.filter { move ->
            val nextState = applyMoveInternalFast(factionState, move)
            val ownSovereign = nextState.getSovereignCoord(faction)
            if (ownSovereign == null) {
                false
            } else {
                !isSquareAttacked(nextState, ownSovereign, faction.opponent)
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
            if (state.condemnedPieceIds.contains(piece.id)) continue // Condemned pieces cannot move
            if ((state.inquisitorCooldownTimers[piece.id] ?: 0) > 0) continue // Inquisitor cannot move next turn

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
     * Gets valid drop coordinates for a draft action on 11x11 board, enforcing:
     * - Citadel (E1-G3 / E9-G11) or Sovereign-adjacent empty squares (or Frontier Row 6 for Assassin)
     * - Inquisitor condemnation aura (neither player can drop adjacent to an Inquisitor)
     * - Instant Threat Rule (cannot drop into a square that directly threatens enemy Sovereign)
     */
    fun getValidDropCoordinates(state: GameState, faction: Faction, mercenaryType: PieceType): List<Coordinate> {
        val candidateCoords = mutableSetOf<Coordinate>()
        val sovereignCoord = state.getSovereignCoord(faction)

        // 1. Empty squares inside Citadel (files 4..6, ranks 0..2 for White; ranks 8..10 for Black)
        for (f in 4..6) {
            val rankRange = if (faction == Faction.WHITE) 0..2 else 8..10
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
                    val nf = sovereignCoord.file + df
                    val nr = sovereignCoord.rank + dr
                    if (nf in 0..10 && nr in 0..10) {
                        val coord = Coordinate(nf, nr)
                        if (!state.board.containsKey(coord)) {
                            candidateCoords.add(coord)
                        }
                    }
                }
            }
        }

        // 3. Assassin Infiltration: Frontier (Row 6) OR Back Ranks of either army (Row 1 or Row 11)
        if (mercenaryType == PieceType.ASSASSIN) {
            for (f in 0..10) {
                // Row 6 (Frontier)
                val frontierCoord = Coordinate(f, 5)
                if (!state.board.containsKey(frontierCoord)) {
                    candidateCoords.add(frontierCoord)
                }
                // Row 1 (White back rank)
                val r1Coord = Coordinate(f, 0)
                if (!state.board.containsKey(r1Coord)) {
                    candidateCoords.add(r1Coord)
                }
                // Row 11 (Black back rank)
                val r11Coord = Coordinate(f, 10)
                if (!state.board.containsKey(r11Coord)) {
                    candidateCoords.add(r11Coord)
                }
            }
        }

        val enemySovereignCoord = state.getSovereignCoord(faction.opponent)

        return candidateCoords.filter { dropCoord ->
            // Inquisitor Aura check: neither player may draft-and-drop adjacent to an Inquisitor
            if (isAdjacentToAnyInquisitor(state, dropCoord)) {
                return@filter false
            }

            // Instant Threat Rule: A drop is illegal if the enemy Sovereign would be in check after placement for any reason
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
            PieceType.ALMIGHTY -> generateAlmightyMoves(state, from, piece, moves)
        }
    }

    private fun generateSovereignMoves(state: GameState, from: Coordinate, piece: Piece, moves: MutableList<Move>) {
        for (df in -1..1) {
            for (dr in -1..1) {
                if (df == 0 && dr == 0) continue
                val nf = from.file + df
                val nr = from.rank + dr
                if (nf in 0..10 && nr in 0..10) {
                    val to = Coordinate(nf, nr)
                    // Sovereign CANNOT leave its 3x3 Citadel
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
    }

    private fun generateSentinelMoves(state: GameState, from: Coordinate, piece: Piece, moves: MutableList<Move>) {
        val dirs = listOf(
            Pair(1, 0), Pair(-1, 0), Pair(0, 1), Pair(0, -1),
            Pair(1, 1), Pair(1, -1), Pair(-1, 1), Pair(-1, -1)
        )
        for ((df, dr) in dirs) {
            for (dist in 1..2) {
                val nf = from.file + df * dist
                val nr = from.rank + dr * dist
                if (nf in 0..10 && nr in 0..10) {
                    val to = Coordinate(nf, nr)
                    // Sentinel cannot step onto Frontier (Row 6) or enemy territory
                    if (to.isHomeTerritory(piece.faction)) {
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
    }

    private fun generatePikemanMoves(state: GameState, from: Coordinate, piece: Piece, moves: MutableList<Move>) {
        val forwardDir = piece.faction.forwardDirection
        val targetRank = from.rank + forwardDir

        if (targetRank in 0..10) {
            // Straight forward move (empty only)
            val forwardCoord = Coordinate(from.file, targetRank)
            if (!state.board.containsKey(forwardCoord)) {
                val promotes = piece.type == PieceType.PIKEMAN &&
                    (if (piece.faction == Faction.WHITE) targetRank >= 5 else targetRank <= 5)
                moves.add(Move.StandardMove(from, forwardCoord, piece, isPromotion = promotes))
            }

            // Diagonal forward capture (enemy only)
            for (df in listOf(-1, 1)) {
                val targetFile = from.file + df
                if (targetFile in 0..10) {
                    val diagCoord = Coordinate(targetFile, targetRank)
                    val destPiece = state.board[diagCoord]
                    if (destPiece != null && destPiece.faction != piece.faction && canCaptureTarget(state, from, piece, diagCoord, destPiece)) {
                        val promotes = piece.type == PieceType.PIKEMAN &&
                            (if (piece.faction == Faction.WHITE) targetRank >= 5 else targetRank <= 5)
                        moves.add(Move.CaptureMove(from, diagCoord, piece, destPiece, isPromotion = promotes))
                    }
                }
            }
        }
    }

    private fun generateVeteranMoves(state: GameState, from: Coordinate, piece: Piece, moves: MutableList<Move>) {
        val forwardDir = piece.faction.forwardDirection
        val isAtEndRank = from.rank == (if (piece.faction == Faction.WHITE) 10 else 0)

        if (!isAtEndRank) {
            // Forward step (empty or enemy)
            val forwardRank = from.rank + forwardDir
            if (forwardRank in 0..10) {
                val forwardCoord = Coordinate(from.file, forwardRank)
                val destPiece = state.board[forwardCoord]
                if (destPiece == null) {
                    moves.add(Move.StandardMove(from, forwardCoord, piece))
                } else if (destPiece.faction != piece.faction && canCaptureTarget(state, from, piece, forwardCoord, destPiece)) {
                    moves.add(Move.CaptureMove(from, forwardCoord, piece, destPiece))
                }

                // Diagonal forward steps
                for (df in listOf(-1, 1)) {
                    val nf = from.file + df
                    if (nf in 0..10) {
                        val diagCoord = Coordinate(nf, forwardRank)
                        val dPiece = state.board[diagCoord]
                        if (dPiece == null) {
                            moves.add(Move.StandardMove(from, diagCoord, piece))
                        } else if (dPiece.faction != piece.faction && canCaptureTarget(state, from, piece, diagCoord, dPiece)) {
                            moves.add(Move.CaptureMove(from, diagCoord, piece, dPiece))
                        }
                    }
                }
            }
        }

        // Horizontal left and right steps
        for (df in listOf(-1, 1)) {
            val nf = from.file + df
            if (nf in 0..10) {
                val horizCoord = Coordinate(nf, from.rank)
                val destPiece = state.board[horizCoord]
                if (destPiece == null) {
                    moves.add(Move.StandardMove(from, horizCoord, piece))
                } else if (destPiece.faction != piece.faction && canCaptureTarget(state, from, piece, horizCoord, destPiece)) {
                    moves.add(Move.CaptureMove(from, horizCoord, piece, destPiece))
                }
            }
        }
    }

    private fun generateCavalryMoves(state: GameState, from: Coordinate, piece: Piece, moves: MutableList<Move>) {
        val offsets = listOf(
            Pair(1, 2), Pair(2, 1), Pair(-1, 2), Pair(-2, 1),
            Pair(1, -2), Pair(2, -1), Pair(-1, -2), Pair(-2, -1)
        )
        for ((df, dr) in offsets) {
            val nf = from.file + df
            val nr = from.rank + dr
            if (nf in 0..10 && nr in 0..10) {
                val to = Coordinate(nf, nr)
                val destPiece = state.board[to]
                if (destPiece == null) {
                    moves.add(Move.StandardMove(from, to, piece))
                } else if (destPiece.faction != piece.faction && canCaptureTarget(state, from, piece, to, destPiece)) {
                    moves.add(Move.CaptureMove(from, to, piece, destPiece))
                }
            }
        }
    }

    private fun generateArtilleryMoves(state: GameState, from: Coordinate, piece: Piece, moves: MutableList<Move>) {
        val dirs = listOf(Pair(1, 0), Pair(-1, 0), Pair(0, 1), Pair(0, -1))
        for ((df, dr) in dirs) {
            var step = 1
            var encounteredScreen = false

            while (true) {
                val nf = from.file + df * step
                val nr = from.rank + dr * step
                if (nf !in 0..10 || nr !in 0..10) break
                val to = Coordinate(nf, nr)
                val destPiece = state.board[to]

                if (!encounteredScreen) {
                    if (destPiece == null) {
                        moves.add(Move.StandardMove(from, to, piece))
                    } else {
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
        val dirs = listOf(Pair(1, 0), Pair(-1, 0), Pair(0, 1), Pair(0, -1))
        for ((df, dr) in dirs) {
            var step = 1
            while (true) {
                val nf = from.file + df * step
                val nr = from.rank + dr * step
                if (nf !in 0..10 || nr !in 0..10) break
                val to = Coordinate(nf, nr)
                val destPiece = state.board[to]
                if (destPiece == null) {
                    moves.add(Move.StandardMove(from, to, piece))
                } else {
                    if (destPiece.faction != piece.faction && canCaptureTarget(state, from, piece, to, destPiece)) {
                        moves.add(Move.CaptureMove(from, to, piece, destPiece))
                    }
                    break
                }
                step++
            }
        }
    }

    private fun generateAssassinMoves(state: GameState, from: Coordinate, piece: Piece, moves: MutableList<Move>) {
        // 1 square orthogonally
        val orthoDirs = listOf(Pair(1, 0), Pair(-1, 0), Pair(0, 1), Pair(0, -1))
        for ((df, dr) in orthoDirs) {
            val nf = from.file + df
            val nr = from.rank + dr
            if (nf in 0..10 && nr in 0..10) {
                val to = Coordinate(nf, nr)
                val destPiece = state.board[to]
                if (destPiece == null) {
                    moves.add(Move.StandardMove(from, to, piece))
                } else if (destPiece.faction != piece.faction && canCaptureTarget(state, from, piece, to, destPiece)) {
                    moves.add(Move.CaptureMove(from, to, piece, destPiece))
                }
            }
        }

        // 2 squares diagonally (clear diagonal path required)
        val diagDirs = listOf(Pair(1, 1), Pair(1, -1), Pair(-1, 1), Pair(-1, -1))
        for ((df, dr) in diagDirs) {
            val midF = from.file + df
            val midR = from.rank + dr
            val nf = from.file + df * 2
            val nr = from.rank + dr * 2
            if (nf in 0..10 && nr in 0..10) {
                val midCoord = Coordinate(midF, midR)
                if (!state.board.containsKey(midCoord)) {
                    val to = Coordinate(nf, nr)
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
        val diagDirs = listOf(Pair(1, 1), Pair(1, -1), Pair(-1, 1), Pair(-1, -1))
        for ((df, dr) in diagDirs) {
            val nf = from.file + df
            val nr = from.rank + dr
            if (nf in 0..10 && nr in 0..10) {
                val to = Coordinate(nf, nr)
                val destPiece = state.board[to]
                if (destPiece == null) {
                    moves.add(Move.StandardMove(from, to, piece))
                } else if (destPiece.faction != piece.faction && canCaptureTarget(state, from, piece, to, destPiece)) {
                    // Option 1: Stay at capture square
                    moves.add(Move.CaptureMove(from, to, piece, destPiece))

                    // Option 2: Bloodlust bonus step (to empty neighbor or chain-kill enemy neighbor, suppressed if landing adjacent to a surviving Inquisitor)
                    if (!isAdjacentToAnyInquisitor(state, to, excludingCoord = to)) {
                        for (bdf in -1..1) {
                            for (bdr in -1..1) {
                                if (bdf == 0 && bdr == 0) continue
                                val bnf = to.file + bdf
                                val bnr = to.rank + bdr
                                if (bnf in 0..10 && bnr in 0..10) {
                                    val bonusCoord = Coordinate(bnf, bnr)
                                    val bonusPiece = state.board[bonusCoord]
                                    if (bonusCoord == from || bonusPiece == null) {
                                        moves.add(Move.ZealotBloodlust(from, to, bonusCoord, piece, destPiece, bonusVictim = null))
                                    } else if (bonusPiece.faction != piece.faction && canCaptureTarget(state, to, piece, bonusCoord, bonusPiece)) {
                                        // Chain kill!
                                        moves.add(Move.ZealotBloodlust(from, to, bonusCoord, piece, destPiece, bonusVictim = bonusPiece))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun generateRangerMoves(state: GameState, from: Coordinate, piece: Piece, moves: MutableList<Move>) {
        // Standard 1 square move/capture
        for (df in -1..1) {
            for (dr in -1..1) {
                if (df == 0 && dr == 0) continue
                val nf = from.file + df
                val nr = from.rank + dr
                if (nf in 0..10 && nr in 0..10) {
                    val to = Coordinate(nf, nr)
                    val destPiece = state.board[to]
                    if (destPiece == null) {
                        moves.add(Move.StandardMove(from, to, piece))
                    } else if (destPiece.faction != piece.faction && canCaptureTarget(state, from, piece, to, destPiece)) {
                        moves.add(Move.CaptureMove(from, to, piece, destPiece))
                    }
                }
            }
        }

        // Volley ability: exactly 5 squares away orthogonally without moving (LOS must be clear)
        val orthoDirs = listOf(Pair(1, 0), Pair(-1, 0), Pair(0, 1), Pair(0, -1))
        for ((df, dr) in orthoDirs) {
            val targetF = from.file + df * 5
            val targetR = from.rank + dr * 5

            if (targetF in 0..10 && targetR in 0..10) {
                var losClear = true
                for (step in 1..4) {
                    val midCoord = Coordinate(from.file + df * step, from.rank + dr * step)
                    if (state.board.containsKey(midCoord)) {
                        losClear = false
                        break
                    }
                }
                if (losClear) {
                    val targetCoord = Coordinate(targetF, targetR)
                    val targetPiece = state.board[targetCoord]
                    if (targetPiece != null && targetPiece.faction != piece.faction &&
                        canCaptureTarget(state, from, piece, targetCoord, targetPiece)
                    ) {
                        moves.add(Move.RangerVolley(from, targetCoord, piece, targetPiece))
                    }
                }
            }
        }
    }

    private fun generateHopliteMoves(state: GameState, from: Coordinate, piece: Piece, moves: MutableList<Move>) {
        val forwardDir = piece.faction.forwardDirection
        val targetRank = from.rank + forwardDir

        // Forward 1 step
        if (targetRank in 0..10) {
            val forwardCoord = Coordinate(from.file, targetRank)
            val destPiece = state.board[forwardCoord]
            if (destPiece == null) {
                moves.add(Move.StandardMove(from, forwardCoord, piece))
            } else if (destPiece.faction != piece.faction && canCaptureTarget(state, from, piece, forwardCoord, destPiece)) {
                moves.add(Move.CaptureMove(from, forwardCoord, piece, destPiece))
            }
        }

        // Horizontal 1 step left / right
        for (df in listOf(-1, 1)) {
            val nf = from.file + df
            if (nf in 0..10) {
                val horizCoord = Coordinate(nf, from.rank)
                val destPiece = state.board[horizCoord]
                if (destPiece == null) {
                    moves.add(Move.StandardMove(from, horizCoord, piece))
                } else if (destPiece.faction != piece.faction && canCaptureTarget(state, from, piece, horizCoord, destPiece)) {
                    moves.add(Move.CaptureMove(from, horizCoord, piece, destPiece))
                }
            }
        }
    }

    private fun generateMysticMoves(state: GameState, from: Coordinate, piece: Piece, moves: MutableList<Move>) {
        val diagDirs = listOf(Pair(1, 1), Pair(1, -1), Pair(-1, 1), Pair(-1, -1))
        for ((df, dr) in diagDirs) {
            var step = 1
            while (true) {
                val nf = from.file + df * step
                val nr = from.rank + dr * step
                if (nf !in 0..10 || nr !in 0..10) break
                val to = Coordinate(nf, nr)
                val destPiece = state.board[to]
                if (destPiece == null) {
                    moves.add(Move.StandardMove(from, to, piece))
                } else {
                    if (destPiece.faction != piece.faction && canCaptureTarget(state, from, piece, to, destPiece)) {
                        moves.add(Move.CaptureMove(from, to, piece, destPiece))
                    }
                    break
                }
                step++
            }
        }
    }

    private fun generateIllusionistMoves(state: GameState, from: Coordinate, piece: Piece, moves: MutableList<Move>) {
        // Illusionist cannot swap if inside enemy Citadel or standing adjacent to any Inquisitor
        if (from.isCitadel(piece.faction.opponent)) return
        if (isAdjacentToAnyInquisitor(state, from)) return

        val illusionistInOwnCitadel = from.isCitadel(piece.faction)
        val illusionistOnOrBeyondFrontier = if (piece.faction == Faction.WHITE) from.rank >= 5 else from.rank <= 5

        for ((targetCoord, targetPiece) in state.board) {
            if (targetCoord == from) continue
            if (targetPiece.faction != piece.faction) continue

            val targetActiveType = targetPiece.activeType
            // Cannot swap with Inquisitor or base-form Mimic/Almighty
            if (targetActiveType == PieceType.INQUISITOR || targetActiveType == PieceType.ALMIGHTY) continue

            // Sentinels cannot transpose if the Illusionist is beyond or on the frontier
            if (targetActiveType == PieceType.SENTINEL && illusionistOnOrBeyondFrontier) continue

            // Sovereign can swap with Illusionist ONLY if the Illusionist is inside its own Citadel
            if (targetActiveType == PieceType.SOVEREIGN && !illusionistInOwnCitadel) continue

            // Cannot swap with piece inside enemy Citadel or adjacent to any Inquisitor
            if (targetCoord.isCitadel(piece.faction.opponent)) continue
            if (isAdjacentToAnyInquisitor(state, targetCoord)) continue

            moves.add(Move.IllusionistSwap(from, targetCoord, piece, targetPiece))
        }
    }

    private fun generateFalconerMoves(state: GameState, from: Coordinate, piece: Piece, moves: MutableList<Move>) {
        val dirs = listOf(
            Pair(3, 0), Pair(-3, 0), Pair(0, 3), Pair(0, -3),
            Pair(3, 3), Pair(3, -3), Pair(-3, 3), Pair(-3, -3)
        )
        for ((df, dr) in dirs) {
            val nf = from.file + df
            val nr = from.rank + dr
            if (nf in 0..10 && nr in 0..10) {
                val to = Coordinate(nf, nr)
                // Falconer cannot capture, only moves to empty squares
                if (state.board[to] == null) {
                    moves.add(Move.StandardMove(from, to, piece))
                }
            }
        }
    }

    private fun generateInquisitorMoves(state: GameState, from: Coordinate, piece: Piece, moves: MutableList<Move>) {
        for (df in -1..1) {
            for (dr in -1..1) {
                if (df == 0 && dr == 0) continue
                val nf = from.file + df
                val nr = from.rank + dr
                if (nf in 0..10 && nr in 0..10) {
                    val to = Coordinate(nf, nr)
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

    private fun generateGolemMoves(state: GameState, from: Coordinate, piece: Piece, moves: MutableList<Move>) {
        val orthoDirs = listOf(Pair(1, 0), Pair(-1, 0), Pair(0, 1), Pair(0, -1))
        for ((df, dr) in orthoDirs) {
            val nf = from.file + df
            val nr = from.rank + dr
            if (nf in 0..10 && nr in 0..10) {
                val to = Coordinate(nf, nr)
                val destPiece = state.board[to]
                if (destPiece == null) {
                    moves.add(Move.StandardMove(from, to, piece))
                } else if (destPiece.faction != piece.faction) {
                    // Golem cannot push or crush the enemy Sovereign
                    if (destPiece.activeType == PieceType.SOVEREIGN) continue

                    val pushF = to.file + df
                    val pushR = to.rank + dr

                    // Golem cannot push a Sentinel onto or past the Frontier (Row 6 -> rank index 5)
                    if (destPiece.activeType == PieceType.SENTINEL) {
                        val pushesPastFrontier = if (destPiece.faction == Faction.WHITE) pushR >= 5 else pushR <= 5
                        if (pushesPastFrontier) continue
                    }

                    val isOffBoard = pushF !in 0..10 || pushR !in 0..10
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
    }

    private fun generateDervishMoves(state: GameState, from: Coordinate, piece: Piece, moves: MutableList<Move>) {
        val dirs = listOf(Pair(2, 0), Pair(-2, 0), Pair(0, 2), Pair(0, -2))
        for ((df, dr) in dirs) {
            val nf = from.file + df
            val nr = from.rank + dr
            if (nf in 0..10 && nr in 0..10) {
                val to = Coordinate(nf, nr)
                if (!state.board.containsKey(to)) {
                    val suppressedByInquisitor = isAdjacentToAnyInquisitor(state, to)
                    val cleaved = mutableListOf<Pair<Coordinate, Piece>>()
                    if (!suppressedByInquisitor) {
                        for (cdf in -1..1) {
                            for (cdr in -1..1) {
                                if (cdf == 0 && cdr == 0) continue
                                val cnf = to.file + cdf
                                val cnr = to.rank + cdr
                                if (cnf in 0..10 && cnr in 0..10) {
                                    val cCoord = Coordinate(cnf, cnr)
                                    val cPiece = state.board[cCoord]
                                    if (cPiece != null && cPiece.faction != piece.faction &&
                                        (cPiece.type == PieceType.PIKEMAN || cPiece.type == PieceType.VETERAN)
                                    ) {
                                        cleaved.add(cCoord to cPiece)
                                    }
                                }
                            }
                        }
                    }
                    moves.add(Move.DervishCleave(from, to, piece, cleaved))
                }
            }
        }
    }

    private fun generateNecromancerMoves(state: GameState, from: Coordinate, piece: Piece, moves: MutableList<Move>) {
        // Moves and captures up to 3 squares diagonally (clear path required)
        val diagDirs = listOf(Pair(1, 1), Pair(1, -1), Pair(-1, 1), Pair(-1, -1))
        for ((df, dr) in diagDirs) {
            for (dist in 1..3) {
                val nf = from.file + df * dist
                val nr = from.rank + dr * dist
                if (nf !in 0..10 || nr !in 0..10) break
                val to = Coordinate(nf, nr)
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

        // Raise Vanguard Ability: Return 1 permanently captured Pikeman back to any adjacent empty square (max 6 on board)
        val pikemenOnBoard = state.getPikemenCountOnBoard(piece.faction)
        val capturedPikemenCount = if (piece.faction == Faction.WHITE) {
            state.capturedWhitePieces.count { it.type == PieceType.PIKEMAN || it.type == PieceType.VETERAN }
        } else {
            state.capturedBlackPieces.count { it.type == PieceType.PIKEMAN || it.type == PieceType.VETERAN }
        }

        if (pikemenOnBoard < 6 && capturedPikemenCount > 0) {
            for (df in -1..1) {
                for (dr in -1..1) {
                    if (df == 0 && dr == 0) continue
                    val nf = from.file + df
                    val nr = from.rank + dr
                    if (nf in 0..10 && nr in 0..10) {
                        val spawnCoord = Coordinate(nf, nr)
                        if (!state.board.containsKey(spawnCoord)) {
                            val spawnedPiece = Piece.create(PieceType.PIKEMAN, piece.faction)
                            moves.add(Move.NecromancerRaise(from, spawnCoord, piece, spawnedPiece))
                        }
                    }
                }
            }
        }
    }

    private fun generateDragoonMoves(state: GameState, from: Coordinate, piece: Piece, moves: MutableList<Move>) {
        // Dragoon charges exact 3 squares orthogonally; cannot jump friendly units; impale lands on empty 3rd square
        val orthoDirs = listOf(Pair(1, 0), Pair(-1, 0), Pair(0, 1), Pair(0, -1))
        for ((df, dr) in orthoDirs) {
            val step3F = from.file + df * 3
            val step3R = from.rank + dr * 3
            if (step3F !in 0..10 || step3R !in 0..10) continue

            val coord3 = Coordinate(step3F, step3R)
            if (state.board.containsKey(coord3)) continue // 3rd square must be empty

            val coord1 = Coordinate(from.file + df, from.rank + dr)
            val coord2 = Coordinate(from.file + df * 2, from.rank + dr * 2)
            val p1 = state.board[coord1]
            val p2 = state.board[coord2]

            if (p1 == null && p2 == null) {
                moves.add(Move.StandardMove(from, coord3, piece))
            } else {
                // Cannot jump over friendly pieces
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

    private fun generateAlmightyMoves(state: GameState, from: Coordinate, piece: Piece, moves: MutableList<Move>) {
        if (piece.isStationary) return // Stationary after transformation

        // 1. Movement Maneuvers: If transformed, execute transformed unit's movement; else base 1-step orthogonal (cannot capture Sovereign)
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
                else -> {}
            }
            // Revert back to base form (0 penalty)
            moves.add(Move.AlmightyTransform(from, piece, targetType = null))
        } else {
            // Base Mimic / All Mighty movement: 1 square orthogonally only, cannot capture or threaten Sovereign
            val orthoDirs = listOf(Pair(1, 0), Pair(-1, 0), Pair(0, 1), Pair(0, -1))
            for ((df, dr) in orthoDirs) {
                val nf = from.file + df
                val nr = from.rank + dr
                if (nf in 0..10 && nr in 0..10) {
                    val to = Coordinate(nf, nr)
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
        }

        // 2. Transformation Maneuvers
        if (state.isTournamentMimicMode) {
            // Tournament Mode (The Mimic): Only mercenaries in this match's Barracks pool (excluding Base units, Almighty, Assassin)
            for (targetType in state.barracksPool.keys) {
                if (!targetType.isMercenary) continue
                if (targetType == PieceType.ALMIGHTY || targetType == PieceType.ASSASSIN) continue
                if (targetType == piece.transformedType) continue
                moves.add(Move.AlmightyTransform(from, piece, targetType = targetType))
            }
        } else {
            // Household Mode (All Mighty): Any unit except Sovereign, Almighty, Assassin,
            // Veteran (only if at or beyond Frontier), Sentinel (only if behind Frontier).
            val isAtOrBeyondFrontier = if (piece.faction == Faction.WHITE) from.rank >= 5 else from.rank <= 5
            val isBehindFrontier = if (piece.faction == Faction.WHITE) from.rank < 5 else from.rank > 5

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
     * Enforces Hoplite Shield Wall (unless condemned by an Inquisitor): cannot be captured directly from the front.
     */
    fun canCaptureTarget(
        state: GameState,
        attackerCoord: Coordinate,
        attackerPiece: Piece,
        targetCoord: Coordinate,
        targetPiece: Piece
    ): Boolean {
        // Illusionist smoke bomb: cannot be captured until after opponent's next turn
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
                return false // Shield Wall protects from frontal attack
            }
        }
        return true
    }

    /**
     * Checks if a specific square is under attack by any piece of the attacking faction.
     */
    fun isSquareAttacked(state: GameState, targetCoord: Coordinate, attackingFaction: Faction): Boolean {
        for ((coord, piece) in state.board) {
            if (piece.faction != attackingFaction) continue
            if (canPieceDirectlyAttack(state, coord, piece, targetCoord)) {
                return true
            }
        }
        return false
    }

    /**
     * Checks if a piece at `from` can directly attack/threaten the `targetCoord`.
     */
    fun canPieceDirectlyAttack(
        state: GameState,
        from: Coordinate,
        piece: Piece,
        targetCoord: Coordinate
    ): Boolean {
        val df = targetCoord.file - from.file
        val dr = targetCoord.rank - from.rank
        val absDf = kotlin.math.abs(df)
        val absDr = kotlin.math.abs(dr)

        when (piece.activeType) {
            PieceType.SOVEREIGN -> {
                return absDf <= 1 && absDr <= 1 && (absDf + absDr > 0) && targetCoord.isCitadel(piece.faction)
            }
            PieceType.SENTINEL -> {
                val isDiagOrOrtho = (absDf == 0 || absDr == 0 || absDf == absDr)
                val dist = maxOf(absDf, absDr)
                return isDiagOrOrtho && (dist in 1..2) && targetCoord.isHomeTerritory(piece.faction)
            }
            PieceType.PIKEMAN -> {
                val forwardDir = piece.faction.forwardDirection
                return dr == forwardDir && absDf == 1
            }
            PieceType.VETERAN -> {
                val forwardDir = piece.faction.forwardDirection
                val isAtEndRank = from.rank == (if (piece.faction == Faction.WHITE) 10 else 0)
                if (isAtEndRank) {
                    return dr == 0 && absDf == 1
                }
                return (dr == forwardDir && absDf <= 1) || (dr == 0 && absDf == 1)
            }
            PieceType.CAVALRY -> {
                return (absDf == 1 && absDr == 2) || (absDf == 2 && absDr == 1)
            }
            PieceType.ARTILLERY -> {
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
                    if (currF !in 0..10 || currR !in 0..10) return false
                    if (state.board.containsKey(Coordinate(currF, currR))) {
                        screens++
                        if (screens > 1) return false
                    }
                    step++
                }
            }
            PieceType.CHARIOT -> {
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
                    if (currF !in 0..10 || currR !in 0..10) return false
                    if (state.board.containsKey(Coordinate(currF, currR))) {
                        return false
                    }
                    step++
                }
            }
            PieceType.ASSASSIN -> {
                if ((absDf == 1 && absDr == 0) || (absDf == 0 && absDr == 1)) return true
                if (absDf == 2 && absDr == 2) {
                    val mid = Coordinate(from.file + df / 2, from.rank + dr / 2)
                    return !state.board.containsKey(mid)
                }
                return false
            }
            PieceType.ZEALOT -> {
                return absDf == 1 && absDr == 1
            }
            PieceType.RANGER -> {
                if (absDf <= 1 && absDr <= 1 && (absDf + absDr > 0)) return true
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
                return false
            }
            PieceType.HOPLITE -> {
                val forwardDir = piece.faction.forwardDirection
                return (dr == forwardDir && absDf == 0) || (dr == 0 && absDf == 1)
            }
            PieceType.MYSTIC -> {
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
                    if (currF !in 0..10 || currR !in 0..10) return false
                    if (state.board.containsKey(Coordinate(currF, currR))) {
                        return false
                    }
                    step++
                }
            }
            PieceType.ILLUSIONIST -> return false
            PieceType.FALCONER -> {
                // Falconer cannot capture, but CAN threaten (Deliver Check / cover escape squares for) the enemy Sovereign
                return (absDf == 3 && absDr == 0) || (absDf == 0 && absDr == 3) || (absDf == 3 && absDr == 3)
            }
            PieceType.INQUISITOR -> {
                return absDf <= 1 && absDr <= 1 && (absDf + absDr > 0)
            }
            PieceType.GOLEM -> {
                return (absDf == 1 && absDr == 0) || (absDf == 0 && absDr == 1)
            }
            PieceType.DERVISH -> return false
            PieceType.NECROMANCER -> {
                if (absDf != absDr || absDf !in 1..3) return false
                val stepF = df / absDf
                val stepR = dr / absDr
                for (s in 1 until absDf) {
                    if (state.board.containsKey(Coordinate(from.file + stepF * s, from.rank + stepR * s))) {
                        return false
                    }
                }
                return true
            }
            PieceType.DRAGOON -> {
                if (absDf != 0 && absDr != 0) return false
                val dist = maxOf(absDf, absDr)
                if (dist !in 1..2) return false
                val stepF = if (df == 0) 0 else df / absDf
                val stepR = if (dr == 0) 0 else dr / absDr
                val landingF = from.file + stepF * 3
                val landingR = from.rank + stepR * 3
                if (landingF !in 0..10 || landingR !in 0..10) return false
                if (state.board.containsKey(Coordinate(landingF, landingR))) return false
                val otherStep = if (dist == 1) 2 else 1
                val otherCoord = Coordinate(from.file + stepF * otherStep, from.rank + stepR * otherStep)
                val otherPiece = state.board[otherCoord]
                return otherPiece == null || otherPiece.faction != piece.faction
            }
            PieceType.ALMIGHTY -> {
                // Base form Mimic/All Mighty cannot threaten the enemy Sovereign
                return false
            }
        }
    }

    /**
     * Applies a move to the game state and returns the resulting new state.
     */
    fun applyMove(state: GameState, move: Move): GameState {
        val nextState = applyMoveInternal(state, move, skipCheckEval = false)
        val evaluatedState = evaluateEndConditions(nextState)
        val finalState = checkAndApplyInsufficientMaterialBounty(evaluatedState)
        
        // Generate GameLogEntry for this action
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
                "Drafted ${move.pieceType.displayName} into Citadel at ${move.to.notation} (-1 Seal)"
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
        }

        if (nextState.status == GameStatus.CHECK) {
            eventType = GameLogEventType.CHECK
            desc += " • Check!"
        } else if (nextState.isGameOver) {
            eventType = GameLogEventType.GAME_OVER
            desc += " • ${nextState.statusMessage}"
        } else if (nextState.insufficientMaterialBountiesGiven > prevState.insufficientMaterialBountiesGiven) {
            eventType = GameLogEventType.INSUFFICIENT_MATERIAL_BOUNTY
            desc += " • Emergency Bounty Triggered (+5 Seals each)"
        } else if (nextState.canClaimFiftyMoveDraw) {
            eventType = GameLogEventType.FIFTY_MOVE_WARNING
            desc += " • 50-Move Draw Available (${nextState.halfMoveClock / 2} moves)"
        } else if (nextState.isLowMomentum && !prevState.isLowMomentum) {
            eventType = GameLogEventType.FIFTY_MOVE_WARNING
            desc += " • Low Momentum Entered (30+ moves)"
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

    /**
     * Clause 1: Checks whether a faction has sufficient theoretical material to win.
     * A faction has sufficient material if:
     * - They possess draft seals and barracks units remain
     * - OR they have at least 1 Pikeman/Veteran on board
     * - OR they have at least 1 Mercenary on board
     * - OR they have 2+ Sentinels on board (a lone Sentinel cannot force mate against Sovereign)
     */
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

    /**
     * If both players don't have sufficient pieces for theoretical win (Draw by insufficient material),
     * both players' draft seals reset back to 5 and the barracks are refilled.
     * This reset can only happen once per match.
     */
    fun checkAndApplyInsufficientMaterialBounty(state: GameState): GameState {
        if (state.isGameOver || state.pendingBonusMoveCoord != null) return state
        val whiteSufficient = hasSufficientTheoreticalMaterial(state, Faction.WHITE)
        val blackSufficient = hasSufficientTheoreticalMaterial(state, Faction.BLACK)

        if (!whiteSufficient && !blackSufficient) {
            if (state.insufficientMaterialBountiesGiven < 1) {
                val replenishedBarracks = state.barracksPool.mapValues { 4 }
                return state.copy(
                    whiteSeals = 5,
                    blackSeals = 5,
                    barracksPool = replenishedBarracks,
                    insufficientMaterialBountiesGiven = state.insufficientMaterialBountiesGiven + 1,
                    statusMessage = "⚔️ Unwinnable Game Reset! Draft Seal counters reset to 5 and Barracks refilled (Limit: once per match)!"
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

    /**
     * Fast move application for MCTS tree search and rollouts.
     * Skips heavy string generation, history allocations, and deep checkmate recursion.
     */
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
        var newWhiteSeals = state.whiteSeals
        var newBlackSeals = state.blackSeals
        val newCondemnedTimers = state.condemnedTimers.toMutableMap()
        val newCooldownTimers = state.inquisitorCooldownTimers.toMutableMap()
        var nextPendingBonusCoord: Coordinate? = null

        val stationaryDuration = if (state.isTournamentMimicMode) 2 else 1

        // Pre-compute whether this move ends the active faction's turn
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

        val movedCoordForInqCheck: Coordinate?
        val movedPieceForInqCheck: Piece?

        when (move) {
            is Move.StandardMove -> {
                newBoard.remove(move.from)
                val movedPiece = if (move.isPromotion) move.piece.promote() else move.piece
                newBoard[move.to] = movedPiece
                movedCoordForInqCheck = move.to
                movedPieceForInqCheck = movedPiece
            }
            is Move.CaptureMove -> {
                newBoard.remove(move.from)
                removeCapturedTimers(move.capturedPiece)
                val movedPiece = if (move.isPromotion) move.piece.promote() else move.piece
                newBoard[move.to] = movedPiece
                movedCoordForInqCheck = move.to
                movedPieceForInqCheck = movedPiece
            }
            is Move.DropMove -> {
                if (move.faction == Faction.WHITE) newWhiteSeals-- else newBlackSeals--
                val dropped = Piece.create(move.pieceType, move.faction)
                newBoard[move.to] = dropped
                movedCoordForInqCheck = null
                movedPieceForInqCheck = null
            }
            is Move.IllusionistSwap -> {
                newBoard[move.from] = move.targetPiece
                newBoard[move.targetCoord] = move.illusionistPiece
                if (move.targetPiece.activeType == PieceType.MYSTIC) {
                    nextPendingBonusCoord = move.from
                }
                movedCoordForInqCheck = null
                movedPieceForInqCheck = null
            }
            is Move.RangerVolley -> {
                removeCapturedTimers(move.capturedPiece)
                newBoard.remove(move.targetCoord)
                movedCoordForInqCheck = null
                movedPieceForInqCheck = null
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
                movedCoordForInqCheck = move.bonusCoord
                movedPieceForInqCheck = move.zealotPiece
            }
            is Move.GolemPush -> {
                newBoard.remove(move.from)
                newBoard[move.enemyCoord] = move.golemPiece
                if (move.isCrushCapture) {
                    removeCapturedTimers(move.pushedPiece)
                } else if (move.pushedCoord != null) {
                    newBoard[move.pushedCoord] = move.pushedPiece
                    if (newBoard.any { (c, p) -> c != move.pushedCoord && p.activeType == PieceType.INQUISITOR && move.pushedCoord.chebyshevDistanceTo(c) <= 1 }) {
                        newCondemnedTimers[move.pushedPiece.id] = 1
                    }
                }
                movedCoordForInqCheck = move.enemyCoord
                movedPieceForInqCheck = move.golemPiece
            }
            is Move.DervishCleave -> {
                newBoard.remove(move.from)
                newBoard[move.to] = move.dervishPiece
                for ((c, p) in move.cleavedPieces) {
                    removeCapturedTimers(p)
                    newBoard.remove(c)
                }
                movedCoordForInqCheck = move.to
                movedPieceForInqCheck = move.dervishPiece
            }
            is Move.NecromancerRaise -> {
                newBoard[move.spawnCoord] = move.spawnedPiece
                movedCoordForInqCheck = move.spawnCoord
                movedPieceForInqCheck = move.spawnedPiece
            }
            is Move.DragoonImpale -> {
                newBoard.remove(move.from)
                for ((c, p) in move.impaledPieces) {
                    removeCapturedTimers(p)
                    newBoard.remove(c)
                }
                newBoard[move.landingCoord] = move.dragoonPiece
                movedCoordForInqCheck = move.landingCoord
                movedPieceForInqCheck = move.dragoonPiece
            }
            is Move.AlmightyTransform -> {
                val existing = newBoard[move.coord] ?: move.almightyPiece
                val turns = if (move.targetType != null) stationaryDuration else 0
                newBoard[move.coord] = existing.transformTo(move.targetType, turns)
                movedCoordForInqCheck = null
                movedPieceForInqCheck = null
            }
            is Move.PassBonusMove -> {
                movedCoordForInqCheck = null
                movedPieceForInqCheck = null
            }
        }

        if (movedCoordForInqCheck != null && movedPieceForInqCheck != null) {
            if (movedPieceForInqCheck.activeType == PieceType.INQUISITOR) {
                newCooldownTimers[movedPieceForInqCheck.id] = 1
                for (df in -1..1) {
                    for (dr in -1..1) {
                        if (df == 0 && dr == 0) continue
                        val nf = movedCoordForInqCheck.file + df
                        val nr = movedCoordForInqCheck.rank + dr
                        if (nf in 0..10 && nr in 0..10) {
                            val adj = newBoard[Coordinate(nf, nr)]
                            if (adj != null) {
                                newCondemnedTimers[adj.id] = 1
                            }
                        }
                    }
                }
            }
            if (newBoard.any { (c, p) -> c != movedCoordForInqCheck && p.activeType == PieceType.INQUISITOR && movedCoordForInqCheck.chebyshevDistanceTo(c) <= 1 }) {
                newCondemnedTimers[movedPieceForInqCheck.id] = 1
            }
        }

        val nextSmokeCoord: Coordinate?
        val nextSmokeTurns: Int
        if (move is Move.IllusionistSwap) {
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
            fullMoveCount = if (turnCompleted && state.activeFaction == Faction.BLACK) state.fullMoveCount + 1 else state.fullMoveCount
        )
    }

    private fun applyMoveInternal(state: GameState, move: Move, skipCheckEval: Boolean): GameState {
        val newBoard = state.board.toMutableMap()
        val capturedWhite = state.capturedWhitePieces.toMutableList()
        val capturedBlack = state.capturedBlackPieces.toMutableList()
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

        // Decrement active faction's existing timers & Mimic stationary counters when finishing a turn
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
                Faction.WHITE -> from.rank < 5 && to.rank >= 5
                Faction.BLACK -> from.rank > 5 && to.rank <= 5
            }
            if (crossed) resetLowMomentum = true
        }

        val landChecks = mutableListOf<Pair<Coordinate, Piece>>()

        when (move) {
            is Move.StandardMove -> {
                if (move.isPromotion) {
                    resetHalfMove = true
                    resetLowMomentum = true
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
                if (move.faction == Faction.WHITE) {
                    newWhiteSeals--
                } else {
                    newBlackSeals--
                }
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
                if (move.targetPiece.activeType == PieceType.MYSTIC) {
                    nextPendingBonusCoord = move.from
                }
            }

            is Move.RangerVolley -> {
                resetHalfMove = true
                resetLowMomentum = true
                recordCapture(move.capturedPiece)
                newBoard.remove(move.targetCoord)
            }

            is Move.ZealotBloodlust -> {
                resetHalfMove = true
                resetLowMomentum = true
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
                }
                newBoard[move.landingCoord] = move.dragoonPiece
                landChecks.add(move.landingCoord to move.dragoonPiece)
            }

            is Move.AlmightyTransform -> {
                val existing = newBoard[move.coord] ?: move.almightyPiece
                val turns = if (move.targetType != null) stationaryDuration else 0
                newBoard[move.coord] = existing.transformTo(move.targetType, turns)
            }

            is Move.PassBonusMove -> {
                // Player declines Mystic's optional bonus move; turn completes
            }
        }

        // Apply Step of Condemnation & Inquisitor cooldowns
        for ((coord, piece) in landChecks) {
            if (piece.activeType == PieceType.INQUISITOR) {
                newCooldownTimers[piece.id] = 1
                for (df in -1..1) {
                    for (dr in -1..1) {
                        if (df == 0 && dr == 0) continue
                        val nf = coord.file + df
                        val nr = coord.rank + dr
                        if (nf in 0..10 && nr in 0..10) {
                            val adj = newBoard[Coordinate(nf, nr)]
                            if (adj != null) {
                                newCondemnedTimers[adj.id] = 1
                            }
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

        val newCondemnedIds = newCondemnedTimers.keys.toSet()
        val newCondemnedInqCoords = newBoard.filter { it.value.activeType == PieceType.INQUISITOR }.keys.toSet()

        // Sync isCondemned flag on Piece tokens so UI accurately displays condemnation state
        for ((c, p) in newBoard.toList()) {
            val shouldBeCondemned = newCondemnedIds.contains(p.id)
            if (p.isCondemned != shouldBeCondemned) {
                newBoard[c] = p.setCondemned(shouldBeCondemned)
            }
        }

        val nextSmokeCoord: Coordinate?
        val nextSmokeTurns: Int
        if (move is Move.IllusionistSwap) {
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

        // Check if this move delivered check (resets low-momentum clock)
        val enemySovAfter = newBoard.entries.find { it.value.type == PieceType.SOVEREIGN && it.value.faction == state.activeFaction.opponent }?.key
        val deliveredCheck = !skipCheckEval && enemySovAfter != null &&
            isSquareAttacked(state.copy(board = newBoard), enemySovAfter, state.activeFaction)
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
            fullMoveCount = nextFullMove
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

        // If Mystic bonus move is pending, turn is still in progress
        if (state.pendingBonusMoveCoord != null) {
            val isInCheck = isSquareAttacked(state, activeSovereign, state.activeFaction.opponent)
            return state.copy(
                status = if (isInCheck) GameStatus.CHECK else GameStatus.IN_PROGRESS,
                statusMessage = "${state.activeFaction.displayName}'s Mystic bonus move! Tap a diagonal square or Skip."
            )
        }

        // Threefold Repetition (Perpetual Threat)
        val currentKey = state.toPositionKey()
        if ((state.positionHistory[currentKey] ?: 0) >= 3) {
            return state.copy(
                status = GameStatus.DRAW_REPETITION,
                winner = null,
                statusMessage = "Draw by Threefold Repetition: Exact board position occurred 3 times."
            )
        }

        // 80-Move Automatic Draw (Low Momentum persisted across 80 full moves / 160 plies)
        if (state.halfMoveClock >= 160 && state.lowMomentumHalfMoveClock >= 160) {
            return state.copy(
                status = GameStatus.DRAW_EIGHTY_MOVES,
                winner = null,
                statusMessage = "Draw by 80-Move Rule: 80 full moves elapsed in Low Momentum without capture, promotion, or draft."
            )
        }

        // Regicide Rule: If an Inquisitor moves adjacent to the enemy Sovereign inside the Citadel,
        // the enemy Sovereign immediately loses unless it can capture the Inquisitor (unprotected and inside Citadel)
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
                // Falconer checkmate restriction: A Falconer cannot deliver the final mating check on its own
                val checkingPieces = state.board.filter { (c, p) ->
                    p.faction == state.activeFaction.opponent && canPieceDirectlyAttack(state, c, p, activeSovereign)
                }
                val onlyFalconersChecking = checkingPieces.isNotEmpty() && checkingPieces.values.all { it.activeType == PieceType.FALCONER }
                if (onlyFalconersChecking) {
                    val escapeSquares = mutableListOf<Coordinate>()
                    for (df in -1..1) {
                        for (dr in -1..1) {
                            if (df == 0 && dr == 0) continue
                            val nf = activeSovereign.file + df
                            val nr = activeSovereign.rank + dr
                            if (nf in 0..10 && nr in 0..10) {
                                val to = Coordinate(nf, nr)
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
                // Stalemate (Draw condition): Not in check and has no legal moves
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
