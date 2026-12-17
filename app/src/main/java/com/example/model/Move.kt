package com.example.model

/**
 * Represents a legal move or tactical skill action in Sovereign's Stratagem.
 */
sealed class Move {
    abstract val faction: Faction
    abstract val isCheck: Boolean
    abstract val isCheckmate: Boolean
    abstract fun toSsnString(): String
    abstract fun withCheck(isCheck: Boolean, isCheckmate: Boolean): Move

    val notation: String
        get() = toSsnString()

    data class StandardMove(
        val from: Coordinate,
        val to: Coordinate,
        val piece: Piece,
        val isPromotion: Boolean = false,
        override val isCheck: Boolean = false,
        override val isCheckmate: Boolean = false
    ) : Move() {
        override val faction: Faction get() = piece.faction
        override fun withCheck(isCheck: Boolean, isCheckmate: Boolean): Move =
            copy(isCheck = isCheck, isCheckmate = isCheckmate)
        override fun toSsnString(): String {
            val prefix = if (piece.activeType == PieceType.PIKEMAN) "F" else piece.activeType.code.toString()
            val promo = if (isPromotion) "=V" else ""
            val checkSuffix = if (isCheckmate) "#" else if (isCheck) "+" else ""
            return "$prefix${to.notation}$promo$checkSuffix"
        }
    }

    data class CaptureMove(
        val from: Coordinate,
        val to: Coordinate,
        val piece: Piece,
        val capturedPiece: Piece,
        val isPromotion: Boolean = false,
        override val isCheck: Boolean = false,
        override val isCheckmate: Boolean = false
    ) : Move() {
        override val faction: Faction get() = piece.faction
        override fun withCheck(isCheck: Boolean, isCheckmate: Boolean): Move =
            copy(isCheck = isCheck, isCheckmate = isCheckmate)
        override fun toSsnString(): String {
            val prefix = if (piece.activeType == PieceType.PIKEMAN) "F" else piece.activeType.code.toString()
            val promo = if (isPromotion) "=V" else ""
            val checkSuffix = if (isCheckmate) "#" else if (isCheck) "+" else ""
            return "${prefix}x${to.notation}$promo$checkSuffix"
        }
    }

    data class DropMove(
        val to: Coordinate,
        val pieceType: PieceType,
        override val faction: Faction,
        override val isCheck: Boolean = false,
        override val isCheckmate: Boolean = false
    ) : Move() {
        override fun withCheck(isCheck: Boolean, isCheckmate: Boolean): Move =
            copy(isCheck = isCheck, isCheckmate = isCheckmate)
        override fun toSsnString(): String {
            val checkSuffix = if (isCheckmate) "#" else if (isCheck) "+" else ""
            return "*${pieceType.code}@${to.notation}$checkSuffix"
        }
    }

    data class RangerVolley(
        val rangerCoord: Coordinate,
        val targetCoord: Coordinate,
        val rangerPiece: Piece,
        val capturedPiece: Piece,
        override val isCheck: Boolean = false,
        override val isCheckmate: Boolean = false
    ) : Move() {
        override val faction: Faction get() = rangerPiece.faction
        override fun withCheck(isCheck: Boolean, isCheckmate: Boolean): Move =
            copy(isCheck = isCheck, isCheckmate = isCheckmate)
        override fun toSsnString(): String {
            val checkSuffix = if (isCheckmate) "#" else if (isCheck) "+" else ""
            return "S!x${targetCoord.notation}$checkSuffix"
        }
    }

    data class ZealotBloodlust(
        val from: Coordinate,
        val captureCoord: Coordinate,
        val bonusCoord: Coordinate,
        val zealotPiece: Piece,
        val capturedPiece: Piece,
        val bonusVictim: Piece? = null,
        override val isCheck: Boolean = false,
        override val isCheckmate: Boolean = false
    ) : Move() {
        override val faction: Faction get() = zealotPiece.faction
        override fun withCheck(isCheck: Boolean, isCheckmate: Boolean): Move =
            copy(isCheck = isCheck, isCheckmate = isCheckmate)
        override fun toSsnString(): String {
            val second = if (bonusVictim != null) "x${bonusCoord.notation}" else bonusCoord.notation
            val checkSuffix = if (isCheckmate) "#" else if (isCheck) "+" else ""
            return "Zx${captureCoord.notation}>>$second$checkSuffix"
        }
    }

    data class DervishCleave(
        val from: Coordinate,
        val to: Coordinate,
        val dervishPiece: Piece,
        val cleavedPieces: List<Pair<Coordinate, Piece>>,
        override val isCheck: Boolean = false,
        override val isCheckmate: Boolean = false
    ) : Move() {
        override val faction: Faction get() = dervishPiece.faction
        override fun withCheck(isCheck: Boolean, isCheckmate: Boolean): Move =
            copy(isCheck = isCheck, isCheckmate = isCheckmate)
        override fun toSsnString(): String {
            val checkSuffix = if (isCheckmate) "#" else if (isCheck) "+" else ""
            return if (cleavedPieces.isEmpty()) {
                "W${to.notation}$checkSuffix"
            } else {
                val kills = cleavedPieces.joinToString(",") { "x${it.first.notation}" }
                "W${to.notation}($kills)$checkSuffix"
            }
        }
    }

    data class TrebuchetBombard(
        val trebuchetCoord: Coordinate,
        val targetZoneCoords: List<Coordinate>,
        val trebuchetPiece: Piece,
        val capturedPieces: List<Piece>,
        override val isCheck: Boolean = false,
        override val isCheckmate: Boolean = false
    ) : Move() {
        override val faction: Faction get() = trebuchetPiece.faction
        override fun withCheck(isCheck: Boolean, isCheckmate: Boolean): Move =
            copy(isCheck = isCheck, isCheckmate = isCheckmate)
        override fun toSsnString(): String {
            val zoneStr = targetZoneCoords.joinToString(",") { it.notation }
            val checkSuffix = if (isCheckmate) "#" else if (isCheck) "+" else ""
            return "T!x[$zoneStr]$checkSuffix"
        }
    }

    data class IllusionistSwap(
        val from: Coordinate,
        val targetCoord: Coordinate,
        val illusionistPiece: Piece,
        val targetPiece: Piece,
        override val isCheck: Boolean = false,
        override val isCheckmate: Boolean = false
    ) : Move() {
        override val faction: Faction get() = illusionistPiece.faction
        override fun withCheck(isCheck: Boolean, isCheckmate: Boolean): Move =
            copy(isCheck = isCheck, isCheckmate = isCheckmate)
        override fun toSsnString(): String {
            val checkSuffix = if (isCheckmate) "#" else if (isCheck) "+" else ""
            return "I(${from.notation})<->${targetCoord.notation}$checkSuffix"
        }
    }

    data class GolemPush(
        val from: Coordinate,
        val enemyCoord: Coordinate,
        val pushedCoord: Coordinate?,
        val golemPiece: Piece,
        val pushedPiece: Piece,
        val isCrushCapture: Boolean,
        override val isCheck: Boolean = false,
        override val isCheckmate: Boolean = false
    ) : Move() {
        override val faction: Faction get() = golemPiece.faction
        override fun withCheck(isCheck: Boolean, isCheckmate: Boolean): Move =
            copy(isCheck = isCheck, isCheckmate = isCheckmate)
        override fun toSsnString(): String {
            val checkSuffix = if (isCheckmate) "#" else if (isCheck) "+" else ""
            return if (isCrushCapture) {
                "GxF${enemyCoord.notation}$checkSuffix"
            } else {
                "G>${enemyCoord.notation}-${pushedCoord?.notation}$checkSuffix"
            }
        }
    }

    data class NecromancerRaise(
        val necromancerCoord: Coordinate,
        val spawnCoord: Coordinate,
        val necromancerPiece: Piece,
        val spawnedPiece: Piece,
        override val isCheck: Boolean = false,
        override val isCheckmate: Boolean = false
    ) : Move() {
        override val faction: Faction get() = necromancerPiece.faction
        override fun withCheck(isCheck: Boolean, isCheckmate: Boolean): Move =
            copy(isCheck = isCheck, isCheckmate = isCheckmate)
        override fun toSsnString(): String {
            val checkSuffix = if (isCheckmate) "#" else if (isCheck) "+" else ""
            return "N+F@${spawnCoord.notation}$checkSuffix"
        }
    }

    data class DragoonImpale(
        val from: Coordinate,
        val landingCoord: Coordinate,
        val dragoonPiece: Piece,
        val impaledPieces: List<Pair<Coordinate, Piece>>,
        override val isCheck: Boolean = false,
        override val isCheckmate: Boolean = false
    ) : Move() {
        override val faction: Faction get() = dragoonPiece.faction
        override fun withCheck(isCheck: Boolean, isCheckmate: Boolean): Move =
            copy(isCheck = isCheck, isCheckmate = isCheckmate)
        override fun toSsnString(): String {
            val kills = impaledPieces.joinToString(",") { "x${it.first.notation}" }
            val checkSuffix = if (isCheckmate) "#" else if (isCheck) "+" else ""
            return "D$kills${landingCoord.notation}$checkSuffix"
        }
    }

    data class AlmightyTransform(
        val coord: Coordinate,
        val almightyPiece: Piece,
        val targetType: PieceType?, // null = Revert to Base Form
        override val isCheck: Boolean = false,
        override val isCheckmate: Boolean = false
    ) : Move() {
        override val faction: Faction get() = almightyPiece.faction
        override fun withCheck(isCheck: Boolean, isCheckmate: Boolean): Move =
            copy(isCheck = isCheck, isCheckmate = isCheckmate)
        override fun toSsnString(): String {
            val checkSuffix = if (isCheckmate) "#" else if (isCheck) "+" else ""
            return if (targetType != null) {
                "M${coord.notation}»${targetType.code}°$checkSuffix"
            } else {
                "M«${almightyPiece.transformedType?.code ?: 'U'}°${coord.notation}$checkSuffix"
            }
        }
    }

    data class PassBonusMove(
        val coord: Coordinate,
        override val faction: Faction,
        override val isCheck: Boolean = false,
        override val isCheckmate: Boolean = false
    ) : Move() {
        override fun withCheck(isCheck: Boolean, isCheckmate: Boolean): Move =
            copy(isCheck = isCheck, isCheckmate = isCheckmate)
        override fun toSsnString(): String = "B(${coord.notation})~"
    }

    /**
     * Sapper stationary action: plants a visible mine on an adjacent empty non-Citadel square.
     */
    data class PlantMine(
        val sapperCoord: Coordinate,
        val mineCoord: Coordinate,
        val sapperPiece: Piece,
        override val isCheck: Boolean = false,
        override val isCheckmate: Boolean = false
    ) : Move() {
        override val faction: Faction get() = sapperPiece.faction
        override fun withCheck(isCheck: Boolean, isCheckmate: Boolean): Move =
            copy(isCheck = isCheck, isCheckmate = isCheckmate)
        override fun toSsnString(): String = "X+m@${mineCoord.notation}"
    }

    /**
     * Sapper stationary action: detonates one friendly mine to clear adjacent enemy Pikemen & Veterans.
     */
    data class DetonateMine(
        val sapperCoord: Coordinate,
        val mineCoord: Coordinate,
        val sapperPiece: Piece,
        val detonatedPieces: List<Pair<Coordinate, Piece>>,
        override val isCheck: Boolean = false,
        override val isCheckmate: Boolean = false
    ) : Move() {
        override val faction: Faction get() = sapperPiece.faction
        override fun withCheck(isCheck: Boolean, isCheckmate: Boolean): Move =
            copy(isCheck = isCheck, isCheckmate = isCheckmate)
        override fun toSsnString(): String {
            val checkSuffix = if (isCheckmate) "#" else if (isCheck) "+" else ""
            return "X*${mineCoord.notation}(x${detonatedPieces.size})$checkSuffix"
        }
    }

    /**
     * Commander stationary Command Step: shifts a non-condemned ally within 2 squares by 1 empty step.
     */
    data class CommandReposition(
        val commanderCoord: Coordinate,
        val targetCoord: Coordinate,
        val destinationCoord: Coordinate,
        val commanderPiece: Piece,
        val targetPiece: Piece,
        override val isCheck: Boolean = false,
        override val isCheckmate: Boolean = false
    ) : Move() {
        override val faction: Faction get() = commanderPiece.faction
        override fun withCheck(isCheck: Boolean, isCheckmate: Boolean): Move =
            copy(isCheck = isCheck, isCheckmate = isCheckmate)
        override fun toSsnString(): String {
            val checkSuffix = if (isCheckmate) "#" else if (isCheck) "+" else ""
            return "O>${targetCoord.notation}-${destinationCoord.notation}$checkSuffix"
        }
    }
}
