package com.example.model

enum class GameStatus {
    IN_PROGRESS,
    CHECK,
    CHECKMATE,
    IMMOBILIZATION_VICTORY,
    STALEMATE,
    DRAW_REPETITION,
    DRAW_FIFTY_MOVES,
    DRAW_EIGHTY_MOVES,
    DRAW_INSUFFICIENT_MATERIAL,
    RESIGNATION
}

data class GameState(
    val board: Map<Coordinate, Piece>,
    val activeFaction: Faction = Faction.WHITE,
    val whiteSeals: Int = 5,
    val blackSeals: Int = 5,
    val barracksPool: Map<PieceType, Int>,
    val capturedWhitePieces: List<Piece> = emptyList(),
    val capturedBlackPieces: List<Piece> = emptyList(),
    val condemnedPieceIds: Set<String> = emptySet(),
    val condemnedTimers: Map<String, Int> = emptyMap(),
    val inquisitorCooldownTimers: Map<String, Int> = emptyMap(),
    val condemnedInquisitorCoords: Set<Coordinate> = emptySet(),
    val pendingBonusMoveCoord: Coordinate? = null,
    val illusionistSmokeCoord: Coordinate? = null,
    val illusionistSmokeTurnsRemaining: Int = 0,
    val isTournamentMimicMode: Boolean = true,
    val moveHistory: List<Move> = emptyList(),
    val halfMoveClock: Int = 0,
    val lowMomentumHalfMoveClock: Int = 0,
    val fullMoveCount: Int = 1,
    val positionHistory: Map<String, Int> = emptyMap(),
    val status: GameStatus = GameStatus.IN_PROGRESS,
    val winner: Faction? = null,
    val statusMessage: String = "Match started. White to move.",
    val insufficientMaterialBountiesGiven: Int = 0,
    val gameLogs: List<GameLogEntry> = emptyList()
) {
    val isGameOver: Boolean get() = winner != null || status == GameStatus.STALEMATE || status == GameStatus.DRAW_REPETITION || status == GameStatus.DRAW_FIFTY_MOVES || status == GameStatus.DRAW_EIGHTY_MOVES || status == GameStatus.DRAW_INSUFFICIENT_MATERIAL || status == GameStatus.RESIGNATION
    val isDraw: Boolean get() = status == GameStatus.STALEMATE || status == GameStatus.DRAW_REPETITION || status == GameStatus.DRAW_FIFTY_MOVES || status == GameStatus.DRAW_EIGHTY_MOVES || status == GameStatus.DRAW_INSUFFICIENT_MATERIAL
    val isLowMomentum: Boolean get() = lowMomentumHalfMoveClock >= 60
    val canClaimFiftyMoveDraw: Boolean get() = halfMoveClock >= 100 && !isGameOver
    val activeMercenaries: List<PieceType> get() = barracksPool.keys.toList()

    fun getPiece(coord: Coordinate): Piece? = board[coord]

    fun getSovereignCoord(faction: Faction): Coordinate? =
        board.entries.find { it.value.type == PieceType.SOVEREIGN && it.value.faction == faction }?.key

    fun getPikemenCountOnBoard(faction: Faction): Int =
        board.values.count { (it.type == PieceType.PIKEMAN || it.type == PieceType.VETERAN) && it.faction == faction }

    fun getSeals(faction: Faction): Int = if (faction == Faction.WHITE) whiteSeals else blackSeals

    fun toPositionKey(): String {
        val boardKey = board.entries
            .sortedBy { it.key.rank * 11 + it.key.file }
            .joinToString(",") {
                val isHeld = condemnedPieceIds.contains(it.value.id)
                "${it.key.notation}:${it.value.faction.name[0]}${it.value.activeType.code}${if (it.value.isTransformed) "T" else ""}${if (isHeld) "H" else ""}"
            }
        return "$boardKey|${activeFaction.name[0]}|${pendingBonusMoveCoord?.notation ?: "-"}"
    }

    /**
     * Generates standard SS-FEN string for 11x11 position representation (Version 5.2).
     * Example: 4glg4/11/p1p1p1p1p1p/11/11/11/11/11/P1P1P1P1P1P/11/4GLG4 [4I4A4K] 5 5 b - 0 1
     */
    fun toSsFen(): String {
        val rows = mutableListOf<String>()
        for (r in 10 downTo 0) {
            val sb = StringBuilder()
            var emptyCount = 0
            for (f in 0..10) {
                val piece = board[Coordinate(f, r)]
                if (piece == null) {
                    emptyCount++
                } else {
                    if (emptyCount > 0) {
                        sb.append(emptyCount)
                        emptyCount = 0
                    }
                    sb.append(piece.notationChar)
                }
            }
            if (emptyCount > 0) {
                sb.append(emptyCount)
            }
            rows.add(sb.toString())
        }
        val piecePlacement = rows.joinToString("/")
        val barracksString = barracksPool.entries.joinToString("") { "${it.value}${it.key.code}" }
        val turnChar = if (activeFaction == Faction.WHITE) "w" else "b"
        return "$piecePlacement [$barracksString] $whiteSeals $blackSeals $turnChar - $halfMoveClock $fullMoveCount"
    }

    companion object {
        /**
         * Creates initial game state with base layout (18 Base Pieces on 11x11 Grid) and chosen 3 mercenaries.
         */
        fun createInitial(
            mercenaries: List<PieceType> = listOf(PieceType.CAVALRY, PieceType.ARTILLERY, PieceType.RANGER),
            startingFaction: Faction = Faction.WHITE,
            isTournamentMimicMode: Boolean = true
        ): GameState {
            val initialBoard = mutableMapOf<Coordinate, Piece>()

            // Place White Base Pieces (1 Sovereign at F1, 2 Sentinels at E1 & G1, 6 Pikemen on A3..K3)
            val whiteSovereign = Piece.create(PieceType.SOVEREIGN, Faction.WHITE)
            initialBoard[Faction.WHITE.sovereignStartCoord] = whiteSovereign

            for (sentinelCoord in Faction.WHITE.sentinelStartCoords) {
                initialBoard[sentinelCoord] = Piece.create(PieceType.SENTINEL, Faction.WHITE)
            }

            for (pikemanCoord in Faction.WHITE.pikemanStartCoords) {
                initialBoard[pikemanCoord] = Piece.create(PieceType.PIKEMAN, Faction.WHITE)
            }

            // Place Black Base Pieces (1 Sovereign at F11, 2 Sentinels at E11 & G11, 6 Pikemen on A9..K9)
            val blackSovereign = Piece.create(PieceType.SOVEREIGN, Faction.BLACK)
            initialBoard[Faction.BLACK.sovereignStartCoord] = blackSovereign

            for (sentinelCoord in Faction.BLACK.sentinelStartCoords) {
                initialBoard[sentinelCoord] = Piece.create(PieceType.SENTINEL, Faction.BLACK)
            }

            for (pikemanCoord in Faction.BLACK.pikemanStartCoords) {
                initialBoard[pikemanCoord] = Piece.create(PieceType.PIKEMAN, Faction.BLACK)
            }

            val barracks = mercenaries.take(3).associateWith { 4 }

            val initial = GameState(
                board = initialBoard,
                activeFaction = startingFaction,
                whiteSeals = 5,
                blackSeals = 5,
                barracksPool = barracks,
                isTournamentMimicMode = isTournamentMimicMode,
                statusMessage = "${startingFaction.displayName}'s turn to move or draft."
            )
            return initial.copy(positionHistory = mapOf(initial.toPositionKey() to 1))
        }

        /**
         * Parses an SS-FEN string and constructs a GameState for 11x11 grid.
         */
        fun fromSsFen(fen: String): GameState {
            try {
                val parts = fen.trim().split(" ")
                val boardPart = parts.getOrNull(0) ?: ""
                val ranks = boardPart.split("/")

                val newBoard = mutableMapOf<Coordinate, Piece>()
                for (rIdx in ranks.indices) {
                    val rank = (ranks.size - 1) - rIdx
                    if (rank !in 0..10) continue

                    val rankStr = ranks[rIdx]
                    var file = 0
                    var numBuffer = ""

                    fun flushNum() {
                        if (numBuffer.isNotEmpty()) {
                            file += numBuffer.toInt()
                            numBuffer = ""
                        }
                    }

                    for (char in rankStr) {
                        if (char.isDigit()) {
                            numBuffer += char
                        } else {
                            flushNum()
                            val faction = if (char.isUpperCase()) Faction.WHITE else Faction.BLACK
                            val codeChar = char.uppercaseChar()
                            val pieceType = PieceType.entries.find { it.code == codeChar } ?: PieceType.PIKEMAN
                            val piece = Piece.create(pieceType, faction)
                            if (file in 0..10 && rank in 0..10) {
                                newBoard[Coordinate(file, rank)] = piece
                            }
                            file++
                        }
                    }
                    flushNum()
                }

                // Parse Barracks Pool e.g. [4I4A4K]
                val poolPart = parts.getOrNull(1)?.removePrefix("[")?.removeSuffix("]") ?: "4C4A4R"
                val barracks = mutableMapOf<PieceType, Int>()
                var i = 0
                while (i < poolPart.length) {
                    if (poolPart[i].isDigit() && i + 1 < poolPart.length) {
                        val count = poolPart[i].toString().toInt()
                        val codeChar = poolPart[i + 1].uppercaseChar()
                        val type = PieceType.entries.find { it.code == codeChar }
                        if (type != null) {
                            barracks[type] = count
                        }
                        i += 2
                    } else {
                        i++
                    }
                }
                if (barracks.isEmpty()) {
                    barracks[PieceType.CAVALRY] = 4
                    barracks[PieceType.ARTILLERY] = 4
                    barracks[PieceType.RANGER] = 4
                }

                val whiteSeals = parts.getOrNull(2)?.toIntOrNull() ?: 5
                val blackSeals = parts.getOrNull(3)?.toIntOrNull() ?: 5
                val activeFaction = if (parts.getOrNull(4)?.lowercase() == "b") Faction.BLACK else Faction.WHITE

                return GameState(
                    board = newBoard,
                    activeFaction = activeFaction,
                    whiteSeals = whiteSeals,
                    blackSeals = blackSeals,
                    barracksPool = barracks,
                    statusMessage = "${activeFaction.displayName}'s turn to move or draft."
                )
            } catch (_: Exception) {
                return createInitial()
            }
        }
    }
}
