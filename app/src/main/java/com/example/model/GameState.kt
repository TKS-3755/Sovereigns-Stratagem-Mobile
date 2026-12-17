package com.example.model

enum class GameStatus {
    IN_PROGRESS,
    CHECK,
    CHECKMATE,
    IMMOBILIZATION_VICTORY,
    RESIGNATION,
    STALEMATE,
    DRAW_REPETITION,
    DRAW_FIFTY_MOVES,
    DRAW_EIGHTY_MOVES,
    DRAW_INSUFFICIENT_MATERIAL
}

/**
 * Immutable snapshot of the complete Sovereign's Stratagem 21x21 game state.
 */
data class GameState(
    val board: Map<Coordinate, Piece>,
    val activeFaction: Faction = Faction.WHITE,
    val whiteSeals: Int = Coordinate.MAX_SEALS,
    val blackSeals: Int = Coordinate.MAX_SEALS,
    val barracksPool: Map<PieceType, Int>,
    val moveHistory: List<Move> = emptyList(),
    val gameLogs: List<GameLogEntry> = emptyList(),
    val capturedWhitePieces: List<Piece> = emptyList(),
    val capturedBlackPieces: List<Piece> = emptyList(),
    val condemnedPieceIds: Set<String> = emptySet(),
    val condemnedTimers: Map<String, Int> = emptyMap(),
    val inquisitorCooldownTimers: Map<String, Int> = emptyMap(),
    val condemnedInquisitorCoords: Set<Coordinate> = emptySet(),
    val pendingBonusMoveCoord: Coordinate? = null,
    val illusionistSmokeCoord: Coordinate? = null,
    val illusionistSmokeTurnsRemaining: Int = 0,
    val status: GameStatus = GameStatus.IN_PROGRESS,
    val winner: Faction? = null,
    val statusMessage: String = "White's Turn",
    val isTournamentMimicMode: Boolean = true,
    val halfMoveClock: Int = 0,
    val lowMomentumHalfMoveClock: Int = 0,
    val fullMoveCount: Int = 1,
    val positionHistory: Map<String, Int> = emptyMap(),
    val insufficientMaterialBountiesGiven: Int = 0,
    val lastMove: Move? = null,
    val activeMines: List<FrontierMine> = emptyList(),
    val frontierTidesEnabled: Boolean = true,
    val goldenTideClaimedCycles: Set<String> = emptySet()
) {
    val isGameOver: Boolean
        get() = status != GameStatus.IN_PROGRESS && status != GameStatus.CHECK

    val isDraw: Boolean
        get() = status == GameStatus.STALEMATE ||
            status == GameStatus.DRAW_REPETITION ||
            status == GameStatus.DRAW_FIFTY_MOVES ||
            status == GameStatus.DRAW_EIGHTY_MOVES ||
            status == GameStatus.DRAW_INSUFFICIENT_MATERIAL

    val canClaimFiftyMoveDraw: Boolean
        get() = halfMoveClock >= 100

    val isLowMomentum: Boolean
        get() = lowMomentumHalfMoveClock >= 100

    val currentTideStatus: FrontierTideStatus
        get() = FrontierTideEngine.evaluate(moveHistory.size, enabled = true)

    val activeMercenaries: List<PieceType>
        get() = barracksPool.keys.toList()

    fun getSeals(faction: Faction): Int = when (faction) {
        Faction.WHITE -> whiteSeals
        Faction.BLACK -> blackSeals
    }

    fun getCapturedPieces(faction: Faction): List<Piece> = when (faction) {
        Faction.WHITE -> capturedWhitePieces
        Faction.BLACK -> capturedBlackPieces
    }

    fun getPikemenCountOnBoard(faction: Faction): Int =
        board.values.count { it.faction == faction && (it.type == PieceType.PIKEMAN || it.type == PieceType.VETERAN) }

    fun getSovereignCoord(faction: Faction): Coordinate? {
        return board.entries.find { (_, piece) ->
            piece.faction == faction && piece.activeType == PieceType.SOVEREIGN
        }?.key
    }

    fun getMineAt(coord: Coordinate): FrontierMine? =
        activeMines.firstOrNull { it.coord == coord }

    fun hasMineAt(coord: Coordinate): Boolean =
        activeMines.any { it.coord == coord }

    fun friendlyMines(faction: Faction): List<FrontierMine> =
        activeMines.filter { it.faction == faction }

    /**
     * Generates a canonized position key used for Threefold Repetition detection and MCTS hashing.
     * Every hidden/transient state tag (timers, mines, seals, pool, Tide cycle/claims) is
     * deterministically sorted and encoded.
     */
    fun toPositionKey(): String {
        val sb = StringBuilder(512)
        board.entries
            .sortedBy { it.key.rank * Coordinate.BOARD_SIZE + it.key.file }
            .forEach { (coord, p) ->
                val promoBit = if (p.isPromoted) 1 else 0
                val condBit = if (p.isCondemned || condemnedPieceIds.contains(p.id)) 1 else 0
                sb.append(coord.notation).append(':')
                    .append(p.faction.name[0])
                    .append(p.type.code)
                    .append(p.activeType.code)
                    .append(promoBit)
                    .append(condBit)
                    .append(p.stationaryTurnsRemaining)
                    .append(';')
            }
        sb.append('|').append(activeFaction.name[0])
        sb.append('|').append(whiteSeals).append(',').append(blackSeals)
        sb.append('|')
        barracksPool.entries
            .sortedBy { it.key.ordinal }
            .forEach { (type, count) -> sb.append(type.name).append(':').append(count).append(',') }
        sb.append('|')
        condemnedTimers.entries
            .sortedBy { it.key }
            .forEach { (k, v) -> sb.append(k).append('=').append(v).append(',') }
        sb.append('|')
        inquisitorCooldownTimers.entries
            .sortedBy { it.key }
            .forEach { (k, v) -> sb.append(k).append('=').append(v).append(',') }
        sb.append('|').append(pendingBonusMoveCoord?.notation ?: "-")
        sb.append('|').append(illusionistSmokeCoord?.notation ?: "-").append(':').append(illusionistSmokeTurnsRemaining)
        sb.append('|')
        activeMines
            .sortedBy { it.coord.rank * Coordinate.BOARD_SIZE + it.coord.file }
            .forEach { m -> sb.append(m.coord.notation).append(m.faction.name[0]).append(',') }
        sb.append('|').append('1')
        if (moveHistory.size >= FrontierTideEngine.OPENING_END_PLY) {
            val tide = currentTideStatus
            sb.append(':').append(tide.phase.ordinal).append('.').append(tide.cycleIndex)
        }
        sb.append('|')
        goldenTideClaimedCycles.sorted().forEach { sb.append(it).append(',') }
        sb.append('|').append(if (isTournamentMimicMode) 'T' else 'H')
        return sb.toString()
    }

    /**
     * Generates canonical SS-FEN string for 21x21 position representation, including hidden state tags
     * in the 6th field when present.
     */
    fun toSsFen(): String {
        val poolStr = barracksPool.entries
            .sortedBy { it.key.ordinal }
            .joinToString("") { "${it.value}${it.key.code}" }

        val flags = buildList {
            if (condemnedTimers.isNotEmpty()) {
                val c = condemnedTimers.entries.sortedBy { it.key }.joinToString(",") { "${it.key}:${it.value}" }
                add("C[$c]")
            }
            if (inquisitorCooldownTimers.isNotEmpty()) {
                val i = inquisitorCooldownTimers.entries.sortedBy { it.key }.joinToString(",") { "${it.key}:${it.value}" }
                add("I[$i]")
            }
            if (pendingBonusMoveCoord != null) {
                add("B[${pendingBonusMoveCoord.notation}]")
            }
            if (illusionistSmokeCoord != null && illusionistSmokeTurnsRemaining > 0) {
                add("S[${illusionistSmokeCoord.notation}:${illusionistSmokeTurnsRemaining}]")
            }
            if (activeMines.isNotEmpty()) {
                val m = activeMines.sortedBy { it.coord.rank * Coordinate.BOARD_SIZE + it.coord.file }
                    .joinToString(",") { "${it.coord.notation}${it.faction.name[0]}" }
                add("M[$m]")
            }
            if (moveHistory.isNotEmpty()) {
                add("P[${moveHistory.size}]")
            }
            if (goldenTideClaimedCycles.isNotEmpty()) {
                val g = goldenTideClaimedCycles.sorted().joinToString(",")
                add("G[$g]")
            }
            if (!isTournamentMimicMode) {
                add("H[0]")
            }
            val trans = board.entries
                .filter { (_, p) -> p.transformedType != null || p.stationaryTurnsRemaining > 0 || p.isPromoted }
                .sortedBy { it.key.rank * Coordinate.BOARD_SIZE + it.key.file }
                .joinToString(",") { (c, p) ->
                    "${c.notation}:${p.transformedType?.name ?: "-"}:${p.stationaryTurnsRemaining}:${if (p.isPromoted) 1 else 0}"
                }
            if (trans.isNotEmpty()) {
                add("X[$trans]")
            }
        }
        val flagsField = if (flags.isEmpty()) "-" else flags.joinToString(";")

        val rows = (Coordinate.MAX_INDEX downTo 0).joinToString("/") { r ->
            var emptyCount = 0
            val sb = StringBuilder()
            for (f in 0..Coordinate.MAX_INDEX) {
                val piece = board[Coordinate(f, r)]
                if (piece == null) {
                    emptyCount++
                } else {
                    if (emptyCount > 0) {
                        sb.append(emptyCount)
                        emptyCount = 0
                    }
                    val ch = if (piece.faction == Faction.WHITE) {
                        piece.type.code.uppercaseChar()
                    } else {
                        piece.type.code.lowercaseChar()
                    }
                    sb.append(ch)
                }
            }
            if (emptyCount > 0) sb.append(emptyCount)
            sb.toString()
        }

        val turn = if (activeFaction == Faction.WHITE) "W" else "B"
        return "[$poolStr] $whiteSeals $blackSeals $turn $flagsField $halfMoveClock $fullMoveCount/$rows"
    }

    companion object {
        val DEFAULT_MERCENARIES: List<PieceType> = listOf(
            PieceType.CAVALRY,
            PieceType.ARTILLERY,
            PieceType.RANGER,
            PieceType.COMMANDER
        )

        /**
         * Creates initial 21x21 game state (48 base pieces: 21 Pikemen + 2 Sentinels + 1 Sovereign per side)
         * and chosen 4 mercenaries in the shared Barracks pool (4 copies each = 16 total mercenaries).
         */
        fun createInitial(
            mercenaries: List<PieceType> = DEFAULT_MERCENARIES,
            isTournamentMimicMode: Boolean = true,
            frontierTidesEnabled: Boolean = true
        ): GameState {
            val board = mutableMapOf<Coordinate, Piece>()

            // White Starting Army (24 pieces)
            board[Faction.WHITE.sovereignStartCoord] = Piece("wk", PieceType.SOVEREIGN, Faction.WHITE)
            Faction.WHITE.sentinelStartCoords.forEachIndexed { i, coord ->
                board[coord] = Piece("we$i", PieceType.SENTINEL, Faction.WHITE)
            }
            Faction.WHITE.pikemanStartCoords.forEachIndexed { i, coord ->
                board[coord] = Piece("wp$i", PieceType.PIKEMAN, Faction.WHITE)
            }

            // Black Starting Army (24 pieces)
            board[Faction.BLACK.sovereignStartCoord] = Piece("bk", PieceType.SOVEREIGN, Faction.BLACK)
            Faction.BLACK.sentinelStartCoords.forEachIndexed { i, coord ->
                board[coord] = Piece("be$i", PieceType.SENTINEL, Faction.BLACK)
            }
            Faction.BLACK.pikemanStartCoords.forEachIndexed { i, coord ->
                board[coord] = Piece("bp$i", PieceType.PIKEMAN, Faction.BLACK)
            }

            val chosen = mercenaries.distinct().take(Coordinate.BARRACKS_CLASS_COUNT)
            val barracks = chosen.associateWith { 4 }

            val initial = GameState(
                board = board,
                activeFaction = Faction.WHITE,
                whiteSeals = Coordinate.MAX_SEALS,
                blackSeals = Coordinate.MAX_SEALS,
                barracksPool = barracks,
                statusMessage = "White's Turn",
                isTournamentMimicMode = isTournamentMimicMode,
                frontierTidesEnabled = frontierTidesEnabled
            )
            return initial.copy(positionHistory = mapOf(initial.toPositionKey() to 1))
        }

        /**
         * Parses an SS-FEN string and constructs a 21x21 GameState including canonized hidden tags.
         */
        fun fromSsFen(fen: String): GameState {
            val parts = fen.trim().split(" ")
            require(parts.size >= 7) { "Invalid SS-FEN format: $fen" }

            val poolRaw = parts[0].removePrefix("[").removeSuffix("]")
            val barracksPool = mutableMapOf<PieceType, Int>()
            val regex = Regex("(\\d+)([A-Za-z])")
            regex.findAll(poolRaw).forEach { match ->
                val count = match.groupValues[1].toInt()
                val char = match.groupValues[2][0]
                val type = PieceType.fromCode(char.uppercaseChar(), isMerc = true)
                if (type != null) {
                    barracksPool[type] = count
                }
            }

            val whiteSeals = parts[1].toInt()
            val blackSeals = parts[2].toInt()
            val activeFaction = if (parts[3] == "W") Faction.WHITE else Faction.BLACK
            val flagsField = parts[4]
            val halfMoveClock = parts[5].toIntOrNull() ?: 0

            val turnAndRows = parts[6].split("/", limit = 2)
            val fullMoveCount = turnAndRows[0].toIntOrNull() ?: 1
            val boardRows = if (turnAndRows.size > 1) turnAndRows[1].split("/") else emptyList()

            val board = mutableMapOf<Coordinate, Piece>()
            var idCounter = 0
            val totalRows = boardRows.size
            boardRows.forEachIndexed { idx, rowStr ->
                val rank = (totalRows - 1) - idx
                if (rank !in 0..Coordinate.MAX_INDEX) return@forEachIndexed
                var file = 0
                var i = 0
                while (i < rowStr.length) {
                    val ch = rowStr[i]
                    if (ch.isDigit()) {
                        var numStr = ch.toString()
                        while (i + 1 < rowStr.length && rowStr[i + 1].isDigit()) {
                            i++
                            numStr += rowStr[i]
                        }
                        file += numStr.toInt()
                    } else {
                        val isWhite = ch.isUpperCase()
                        val faction = if (isWhite) Faction.WHITE else Faction.BLACK
                        val upper = ch.uppercaseChar()
                        val coord = Coordinate(file, rank)
                        val type = if (upper == 'M') {
                            if (coord.isCitadel(faction)) PieceType.SOVEREIGN else PieceType.ALMIGHTY
                        } else {
                            PieceType.fromCode(upper) ?: PieceType.PIKEMAN
                        }
                        board[coord] = Piece(
                            id = "${faction.name.first()}_${type.code}_${idCounter++}",
                            type = type,
                            faction = faction
                        )
                        file++
                    }
                    i++
                }
            }

            val condemnedTimers = mutableMapOf<String, Int>()
            val inquisitorCooldownTimers = mutableMapOf<String, Int>()
            var pendingBonusMoveCoord: Coordinate? = null
            var illusionistSmokeCoord: Coordinate? = null
            var illusionistSmokeTurns = 0
            val activeMines = mutableListOf<FrontierMine>()
            var frontierTidesEnabled = true
            val goldenTideClaims = mutableSetOf<String>()
            var isTournamentMimic = true
            var plyCount = 0

            if (flagsField != "-" && flagsField.isNotBlank()) {
                flagsField.split(";").forEach { token ->
                    if (token.length < 3 || !token.endsWith("]")) return@forEach
                    val tag = token[0]
                    val inner = token.substring(2, token.length - 1)
                    when (tag) {
                        'C' -> inner.split(",").filter { it.contains(":") }.forEach { entry ->
                            val (k, v) = entry.split(":", limit = 2)
                            v.toIntOrNull()?.let { condemnedTimers[k] = it }
                        }
                        'I' -> inner.split(",").filter { it.contains(":") }.forEach { entry ->
                            val (k, v) = entry.split(":", limit = 2)
                            v.toIntOrNull()?.let { inquisitorCooldownTimers[k] = it }
                        }
                        'B' -> pendingBonusMoveCoord = Coordinate.fromNotation(inner)
                        'S' -> {
                            val sp = inner.split(":", limit = 2)
                            if (sp.size == 2) {
                                illusionistSmokeCoord = Coordinate.fromNotation(sp[0])
                                illusionistSmokeTurns = sp[1].toIntOrNull() ?: 0
                            }
                        }
                        'M' -> inner.split(",").filter { it.length >= 3 }.forEach { mStr ->
                            val fChar = mStr.last()
                            val coord = Coordinate.fromNotation(mStr.dropLast(1))
                            val faction = if (fChar == 'W') Faction.WHITE else Faction.BLACK
                            if (coord != null) activeMines.add(FrontierMine(coord, faction))
                        }
                        'T' -> frontierTidesEnabled = true
                        'P' -> plyCount = inner.toIntOrNull() ?: 0
                        'G' -> inner.split(",").filter { it.isNotBlank() }.forEach { goldenTideClaims.add(it) }
                        'H' -> isTournamentMimic = inner != "0"
                        'X' -> inner.split(",").forEach { entry ->
                            val xp = entry.split(":", limit = 4)
                            if (xp.size >= 3) {
                                val coord = Coordinate.fromNotation(xp[0])
                                val existing = coord?.let { board[it] }
                                if (coord != null && existing != null) {
                                    val tType = if (xp[1] == "-") null else runCatching { PieceType.valueOf(xp[1]) }.getOrNull()
                                    val stat = xp[2].toIntOrNull() ?: 0
                                    val promo = xp.getOrNull(3) == "1"
                                    board[coord] = existing.copy(
                                        transformedType = tType,
                                        stationaryTurnsRemaining = stat,
                                        isPromoted = promo
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (condemnedTimers.isNotEmpty()) {
                board.entries.toList().forEach { (coord, p) ->
                    if (condemnedTimers.containsKey(p.id) || condemnedTimers.containsKey(coord.notation)) {
                        board[coord] = p.copy(isCondemned = true)
                    }
                }
            }

            val syntheticHistory = if (plyCount > 0 && board.isNotEmpty()) {
                val dummy = board.values.first()
                List(plyCount) { Move.PassBonusMove(Coordinate(0, 0), dummy.faction) }
            } else {
                emptyList()
            }

            val condemnedInq = board.filter { it.value.activeType == PieceType.INQUISITOR }.keys.toSet()

            val parsed = GameState(
                board = board,
                activeFaction = activeFaction,
                whiteSeals = whiteSeals,
                blackSeals = blackSeals,
                barracksPool = barracksPool,
                moveHistory = syntheticHistory,
                condemnedPieceIds = condemnedTimers.keys.toSet(),
                condemnedTimers = condemnedTimers,
                inquisitorCooldownTimers = inquisitorCooldownTimers,
                condemnedInquisitorCoords = condemnedInq,
                pendingBonusMoveCoord = pendingBonusMoveCoord,
                illusionistSmokeCoord = illusionistSmokeCoord,
                illusionistSmokeTurnsRemaining = illusionistSmokeTurns,
                halfMoveClock = halfMoveClock,
                fullMoveCount = fullMoveCount,
                isTournamentMimicMode = isTournamentMimic,
                activeMines = activeMines,
                frontierTidesEnabled = frontierTidesEnabled,
                goldenTideClaimedCycles = goldenTideClaims,
                statusMessage = "${activeFaction.displayName}'s Turn"
            )
            return parsed.copy(positionHistory = mapOf(parsed.toPositionKey() to 1))
        }
    }
}
