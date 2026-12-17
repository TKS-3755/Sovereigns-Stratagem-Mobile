package com.example.model

import kotlin.math.abs

/**
 * Represents a position on the 21x21 battlefield (Official Expansion).
 * Files: 0..20 (a..u)
 * Ranks: 0..20 (1..21)
 */
data class Coordinate(val file: Int, val rank: Int) {
    init {
        require(file in 0..MAX_INDEX) { "File must be in 0..$MAX_INDEX, got $file" }
        require(rank in 0..MAX_INDEX) { "Rank must be in 0..$MAX_INDEX, got $rank" }
    }

    val fileChar: Char get() = ('a' + file)
    val rankNumber: Int get() = rank + 1
    val notation: String get() = "$fileChar$rankNumber"

    /**
     * Checks if this coordinate falls inside the given faction's 5x5 Citadel:
     * White Citadel: files I-M (8..12), ranks 1-5 (0..4)
     * Black Citadel: files I-M (8..12), ranks 17-21 (16..20)
     */
    fun isCitadel(faction: Faction): Boolean {
        val inCenterFiles = file in CITADEL_FILES
        return when (faction) {
            Faction.WHITE -> inCenterFiles && rank in WHITE_CITADEL_RANKS
            Faction.BLACK -> inCenterFiles && rank in BLACK_CITADEL_RANKS
        }
    }

    val isAnyCitadel: Boolean
        get() = file in CITADEL_FILES && (rank in WHITE_CITADEL_RANKS || rank in BLACK_CITADEL_RANKS)

    /**
     * Checks if this coordinate is on the 3-row center Frontier (Rows 10, 11, 12 -> ranks 9..11).
     */
    val isFrontier: Boolean get() = rank in FRONTIER_RANKS

    /**
     * Checks if this coordinate is in the Home Territory of the given faction (strictly behind the Frontier).
     */
    fun isHomeTerritory(faction: Faction): Boolean = when (faction) {
        Faction.WHITE -> rank < FRONTIER_RANKS.first
        Faction.BLACK -> rank > FRONTIER_RANKS.last
    }

    fun isBackRank(faction: Faction): Boolean = when (faction) {
        Faction.WHITE -> rank == 0
        Faction.BLACK -> rank == MAX_INDEX
    }

    fun isPromotionRank(faction: Faction): Boolean = when (faction) {
        Faction.WHITE -> rank == MAX_INDEX
        Faction.BLACK -> rank == 0
    }

    fun chebyshevDistanceTo(other: Coordinate): Int {
        return maxOf(abs(file - other.file), abs(rank - other.rank))
    }

    fun distanceTo(other: Coordinate): Int = chebyshevDistanceTo(other)

    fun manhattanDistanceTo(other: Coordinate): Int {
        return abs(file - other.file) + abs(rank - other.rank)
    }

    fun isOrthogonalAdjacent(other: Coordinate): Boolean {
        return (abs(file - other.file) == 1 && rank == other.rank) ||
               (abs(rank - other.rank) == 1 && file == other.file)
    }

    fun offset(df: Int, dr: Int): Coordinate? {
        val nf = file + df
        val nr = rank + dr
        return if (nf in 0..MAX_INDEX && nr in 0..MAX_INDEX) CACHE[nf][nr] else null
    }

    override fun toString(): String = notation

    companion object {
        const val BOARD_SIZE = 21
        const val MAX_INDEX = 20
        const val CENTER_FILE = 10 // Column K
        const val FRONTIER_CENTER_RANK = 10 // Row 11
        val CITADEL_FILES = 8..12 // Columns I, J, K, L, M
        val WHITE_CITADEL_RANKS = 0..4 // Rows 1..5
        val BLACK_CITADEL_RANKS = 16..20 // Rows 17..21
        val FRONTIER_RANKS = 9..11 // Rows 10, 11, 12
        const val MAX_SEALS = 8
        const val BARRACKS_CLASS_COUNT = 4
        const val MAX_MINES_PER_FACTION = 2

        private val CACHE: Array<Array<Coordinate>> = Array(BOARD_SIZE) { f ->
            Array(BOARD_SIZE) { r -> Coordinate(f, r) }
        }

        operator fun invoke(file: Int, rank: Int): Coordinate {
            return if (file in 0..MAX_INDEX && rank in 0..MAX_INDEX) CACHE[file][rank]
            else throw IllegalArgumentException("Coordinate out of bounds (0..$MAX_INDEX): ($file, $rank)")
        }

        fun of(file: Int, rank: Int): Coordinate = invoke(file, rank)

        fun ofOrNull(file: Int, rank: Int): Coordinate? =
            if (file in 0..MAX_INDEX && rank in 0..MAX_INDEX) CACHE[file][rank] else null

        fun fromNotation(notation: String): Coordinate? {
            if (notation.length < 2) return null
            val fileChar = notation[0].lowercaseChar()
            val file = fileChar - 'a'
            val rankStr = notation.substring(1)
            val rankNum = rankStr.toIntOrNull() ?: return null
            val rank = rankNum - 1
            return if (file in 0..MAX_INDEX && rank in 0..MAX_INDEX) CACHE[file][rank] else null
        }

        fun allCoordinates(): List<Coordinate> = buildList(BOARD_SIZE * BOARD_SIZE) {
            for (r in 0..MAX_INDEX) {
                for (f in 0..MAX_INDEX) {
                    add(CACHE[f][r])
                }
            }
        }
    }
}
