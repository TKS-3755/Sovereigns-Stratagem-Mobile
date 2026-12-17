package com.example.model

data class Piece(
    val id: String,
    val type: PieceType,
    val faction: Faction,
    val isPromoted: Boolean = false,
    val isCondemned: Boolean = false,
    val transformedType: PieceType? = null,
    val stationaryTurnsRemaining: Int = 0
) {
    val isStationary: Boolean get() = stationaryTurnsRemaining > 0

    val activeType: PieceType get() = when {
        type == PieceType.PIKEMAN && isPromoted -> PieceType.VETERAN
        type == PieceType.ALMIGHTY && transformedType != null -> transformedType
        else -> type
    }

    val isTransformedMimic: Boolean get() = type == PieceType.ALMIGHTY && transformedType != null
    val isTransformed: Boolean get() = isTransformedMimic

    val notationPrefix: String get() = if (isTransformedMimic) "${activeType.code}°" else activeType.code.toString()

    val notationChar: Char get() = if (faction == Faction.WHITE) activeType.code.uppercaseChar() else activeType.code.lowercaseChar()

    fun promote(): Piece = if (type == PieceType.PIKEMAN) copy(isPromoted = true) else this
    fun setCondemned(condemned: Boolean): Piece = copy(isCondemned = condemned)
    fun transformTo(newType: PieceType?, stationaryTurns: Int = if (newType != null) 2 else 0): Piece =
        copy(transformedType = newType, stationaryTurnsRemaining = if (newType != null) stationaryTurns else 0)
    fun tickStationary(): Piece = if (stationaryTurnsRemaining > 0) copy(stationaryTurnsRemaining = stationaryTurnsRemaining - 1) else this
    fun clearStationary(): Piece = if (stationaryTurnsRemaining > 0) copy(stationaryTurnsRemaining = 0) else this

    companion object {
        private var idCounter = 0

        fun create(
            type: PieceType,
            faction: Faction,
            isPromoted: Boolean = false,
            transformedType: PieceType? = null
        ): Piece {
            idCounter++
            val prefix = if (faction == Faction.WHITE) "W" else "B"
            return Piece(
                id = "${prefix}_${type.code}_$idCounter",
                type = type,
                faction = faction,
                isPromoted = isPromoted,
                transformedType = transformedType
            )
        }
    }
}
