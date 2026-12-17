package com.example.model

enum class Faction(val displayName: String, val forwardDirection: Int) {
    WHITE("White", 1),
    BLACK("Black", -1);

    val opponent: Faction
        get() = if (this == WHITE) BLACK else WHITE

    fun opponent(): Faction = opponent

    val baseRank: Int
        get() = if (this == WHITE) 0 else Coordinate.MAX_INDEX

    val sovereignStartCoord: Coordinate
        get() = if (this == WHITE) Coordinate(10, 0) else Coordinate(10, 20) // k1 / k21

    val sentinelStartCoords: List<Coordinate>
        get() = if (this == WHITE) {
            listOf(Coordinate(9, 0), Coordinate(11, 0)) // j1, l1
        } else {
            listOf(Coordinate(9, 20), Coordinate(11, 20)) // j21, l21
        }

    /**
     * 21 starting Pikemen arranged in 2 staggered alternating rows:
     * - Row 2 (White rank 1) / Row 20 (Black rank 19): 1-based even columns B,D,F,H,J,L,N,P,R,T (10 units)
     * - Row 3 (White rank 2) / Row 19 (Black rank 18): 1-based odd columns A,C,E,G,I,K,M,O,Q,S,U (11 units)
     * Column K (file 10) has Pikemen at K3 and K19 shielding both Sovereigns against opening check.
     */
    val pikemanStartCoords: List<Coordinate>
        get() {
            val evenColRank = if (this == WHITE) 1 else 19
            val oddColRank = if (this == WHITE) 2 else 18
            val coords = ArrayList<Coordinate>(21)
            for (f in 1..19 step 2) {
                coords.add(Coordinate(f, evenColRank))
            }
            for (f in 0..20 step 2) {
                coords.add(Coordinate(f, oddColRank))
            }
            return coords
        }
}
