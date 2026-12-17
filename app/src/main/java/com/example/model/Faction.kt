package com.example.model

enum class Faction {
    WHITE,
    BLACK;

    val opponent: Faction get() = if (this == WHITE) BLACK else WHITE
    val forwardDirection: Int get() = if (this == WHITE) 1 else -1
    val baseRank: Int get() = if (this == WHITE) 0 else 10

    // Version 5.2: Sovereign at F1 (5, 0) for White and F11 (5, 10) for Black
    val sovereignStartCoord: Coordinate get() = if (this == WHITE) Coordinate(5, 0) else Coordinate(5, 10)

    // Version 5.2: Sentinels at E1, G1 (4, 0 & 6, 0) for White; E11, G11 (4, 10 & 6, 10) for Black
    val sentinelStartCoords: List<Coordinate>
        get() = if (this == WHITE) {
            listOf(Coordinate(4, 0), Coordinate(6, 0))
        } else {
            listOf(Coordinate(4, 10), Coordinate(6, 10))
        }

    // Version 5.2: 6 Pikemen on alternating squares of 3rd/9th rows (A3, C3, E3, G3, I3, K3 / A9, C9, E9, G9, I9, K9)
    val pikemanStartCoords: List<Coordinate>
        get() = if (this == WHITE) {
            listOf(
                Coordinate(0, 2),  // A3
                Coordinate(2, 2),  // C3
                Coordinate(4, 2),  // E3
                Coordinate(6, 2),  // G3
                Coordinate(8, 2),  // I3
                Coordinate(10, 2)  // K3
            )
        } else {
            listOf(
                Coordinate(0, 8),  // A9
                Coordinate(2, 8),  // C9
                Coordinate(4, 8),  // E9
                Coordinate(6, 8),  // G9
                Coordinate(8, 8),  // I9
                Coordinate(10, 8)  // K9
            )
        }

    val displayName: String get() = if (this == WHITE) "White" else "Black"
    val title: String get() = if (this == WHITE) "Solar Crown" else "Shadow Monarch"
}
