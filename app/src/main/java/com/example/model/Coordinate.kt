package com.example.model

/**
 * Represents a position on the 11x11 board (Version 5.2).
 * file: 0..10 corresponds to 'A'..'K'
 * rank: 0..10 corresponds to 1..11 (0 is Row 1 = White home, 10 is Row 11 = Black home)
 */
data class Coordinate(val file: Int, val rank: Int) {
    init {
        require(file in 0..10) { "File out of bounds: $file" }
        require(rank in 0..10) { "Rank out of bounds: $rank" }
    }

    val fileChar: Char get() = ('A'.code + file).toChar()
    val rankNum: Int get() = rank + 1
    val notation: String get() = "${fileChar.lowercaseChar()}$rankNum"

    /**
     * Checks if this coordinate is inside the player's Citadel (3x3 zone).
     * White Citadel: E1-G3 (files 4..6, ranks 0..2)
     * Black Citadel: E9-G11 (files 4..6, ranks 8..10)
     */
    fun isCitadel(faction: Faction): Boolean = when (faction) {
        Faction.WHITE -> file in 4..6 && rank in 0..2
        Faction.BLACK -> file in 4..6 && rank in 8..10
    }

    /**
     * Is this coordinate inside ANY Citadel
     */
    val isAnyCitadel: Boolean get() = (file in 4..6 && rank in 0..2) || (file in 4..6 && rank in 8..10)

    /**
     * The Frontier (The River): Row 6 (rank index 5)
     */
    val isFrontier: Boolean get() = rank == 5

    /**
     * Home territory:
     * White: Rows 1..5 (ranks 0..4)
     * Black: Rows 7..11 (ranks 6..10)
     */
    fun isHomeTerritory(faction: Faction): Boolean = when (faction) {
        Faction.WHITE -> rank in 0..4
        Faction.BLACK -> rank in 6..10
    }

    /**
     * Chebyshev distance (maximum of horizontal and vertical distance)
     */
    fun distanceTo(other: Coordinate): Int = chebyshevDistanceTo(other)

    fun chebyshevDistanceTo(other: Coordinate): Int =
        maxOf(kotlin.math.abs(file - other.file), kotlin.math.abs(rank - other.rank))

    /**
     * Manhattan distance
     */
    fun manhattanDistanceTo(other: Coordinate): Int =
        kotlin.math.abs(file - other.file) + kotlin.math.abs(rank - other.rank)

    companion object {
        private val CACHE = Array(11) { f ->
            Array(11) { r ->
                Coordinate(f, r)
            }
        }

        fun of(file: Int, rank: Int): Coordinate {
            return if (file in 0..10 && rank in 0..10) {
                CACHE[file][rank]
            } else {
                Coordinate(file, rank)
            }
        }

        fun fromNotation(notation: String): Coordinate? {
            if (notation.length < 2) return null
            val f = notation[0].uppercaseChar().code - 'A'.code
            val r = (notation.substring(1).toIntOrNull() ?: return null) - 1
            return if (f in 0..10 && r in 0..10) CACHE[f][r] else null
        }
    }
}
