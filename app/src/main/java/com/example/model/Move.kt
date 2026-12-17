package com.example.model

sealed class Move {
    abstract val isCheck: Boolean
    abstract val isCheckmate: Boolean
    abstract fun withCheck(check: Boolean, checkmate: Boolean): Move
    abstract fun toSsnString(): String
    val notation: String get() = toSsnString()

    data class StandardMove(
        val from: Coordinate,
        val to: Coordinate,
        val piece: Piece,
        val isPromotion: Boolean = false,
        override val isCheck: Boolean = false,
        override val isCheckmate: Boolean = false
    ) : Move() {
        override fun withCheck(check: Boolean, checkmate: Boolean): Move =
            copy(isCheck = check, isCheckmate = checkmate)

        override fun toSsnString(): String {
            val prefix = piece.notationPrefix
            val promo = if (isPromotion) "=V" else ""
            val suffix = if (isCheckmate) "#" else if (isCheck) "+" else ""
            return "$prefix${to.notation}$promo$suffix"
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
        override fun withCheck(check: Boolean, checkmate: Boolean): Move =
            copy(isCheck = check, isCheckmate = checkmate)

        override fun toSsnString(): String {
            val prefix = piece.notationPrefix
            val promo = if (isPromotion) "=V" else ""
            val suffix = if (isCheckmate) "#" else if (isCheck) "+" else ""
            return "${prefix}x${to.notation}$promo$suffix"
        }
    }

    data class DropMove(
        val to: Coordinate,
        val pieceType: PieceType,
        val faction: Faction,
        override val isCheck: Boolean = false,
        override val isCheckmate: Boolean = false
    ) : Move() {
        override fun withCheck(check: Boolean, checkmate: Boolean): Move =
            copy(isCheck = check, isCheckmate = checkmate)

        override fun toSsnString(): String {
            val suffix = if (isCheckmate) "#" else if (isCheck) "+" else ""
            return "${pieceType.code}@${to.notation}$suffix"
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
        override fun withCheck(check: Boolean, checkmate: Boolean): Move =
            copy(isCheck = check, isCheckmate = checkmate)

        override fun toSsnString(): String {
            val suffix = if (isCheckmate) "#" else if (isCheck) "+" else ""
            return "I<>${targetCoord.notation}$suffix"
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
        override fun withCheck(check: Boolean, checkmate: Boolean): Move =
            copy(isCheck = check, isCheckmate = checkmate)

        override fun toSsnString(): String {
            val suffix = if (isCheckmate) "#" else if (isCheck) "+" else ""
            return "S!x${targetCoord.notation}$suffix"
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
        override fun withCheck(check: Boolean, checkmate: Boolean): Move =
            copy(isCheck = check, isCheckmate = checkmate)

        override fun toSsnString(): String {
            val suffix = if (isCheckmate) "#" else if (isCheck) "+" else ""
            val bonusAction = if (bonusVictim != null) ">>x${bonusCoord.notation}" else ">>${bonusCoord.notation}"
            return "Zx${captureCoord.notation}$bonusAction$suffix"
        }
    }

    data class GolemPush(
        val from: Coordinate,
        val enemyCoord: Coordinate,
        val pushedCoord: Coordinate?, // null if crushed against edge
        val golemPiece: Piece,
        val pushedPiece: Piece,
        val isCrushCapture: Boolean,
        override val isCheck: Boolean = false,
        override val isCheckmate: Boolean = false
    ) : Move() {
        override fun withCheck(check: Boolean, checkmate: Boolean): Move =
            copy(isCheck = check, isCheckmate = checkmate)

        override fun toSsnString(): String {
            val suffix = if (isCheckmate) "#" else if (isCheck) "+" else ""
            return if (isCrushCapture) {
                "Gx${pushedPiece.activeType.code}${enemyCoord.notation}$suffix"
            } else {
                "G${enemyCoord.notation}/${pushedPiece.activeType.code}${enemyCoord.notation}-${pushedCoord?.notation}$suffix"
            }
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
        override fun withCheck(check: Boolean, checkmate: Boolean): Move =
            copy(isCheck = check, isCheckmate = checkmate)

        override fun toSsnString(): String {
            val suffix = if (isCheckmate) "#" else if (isCheck) "+" else ""
            val cleaveList = if (cleavedPieces.isNotEmpty()) {
                "*" + cleavedPieces.joinToString(",") { "x${it.first.notation}" }
            } else ""
            return "W${to.notation}$cleaveList$suffix"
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
        override fun withCheck(check: Boolean, checkmate: Boolean): Move =
            copy(isCheck = check, isCheckmate = checkmate)

        override fun toSsnString(): String {
            val suffix = if (isCheckmate) "#" else if (isCheck) "+" else ""
            return "N+F${spawnCoord.notation}$suffix"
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
        override fun withCheck(check: Boolean, checkmate: Boolean): Move =
            copy(isCheck = check, isCheckmate = checkmate)

        override fun toSsnString(): String {
            val suffix = if (isCheckmate) "#" else if (isCheck) "+" else ""
            val victims = impaledPieces.joinToString(",") { "x${it.first.notation}" }
            return "D${victims}${landingCoord.notation}$suffix"
        }
    }

    data class AlmightyTransform(
        val coord: Coordinate,
        val almightyPiece: Piece,
        val targetType: PieceType?, // null if transforming back to Almighty (M)
        override val isCheck: Boolean = false,
        override val isCheckmate: Boolean = false
    ) : Move() {
        override fun withCheck(check: Boolean, checkmate: Boolean): Move =
            copy(isCheck = check, isCheckmate = checkmate)

        override fun toSsnString(): String {
            val suffix = if (isCheckmate) "#" else if (isCheck) "+" else ""
            return if (targetType != null) {
                "M${coord.notation}»${targetType.code}°$suffix"
            } else {
                val currentTransformedCode = almightyPiece.transformedType?.code ?: 'M'
                "M«${currentTransformedCode}°${coord.notation}$suffix"
            }
        }
    }

    data class PassBonusMove(
        val coord: Coordinate,
        val faction: Faction,
        override val isCheck: Boolean = false,
        override val isCheckmate: Boolean = false
    ) : Move() {
        override fun withCheck(check: Boolean, checkmate: Boolean): Move =
            copy(isCheck = check, isCheckmate = checkmate)

        override fun toSsnString(): String {
            val suffix = if (isCheckmate) "#" else if (isCheck) "+" else ""
            return "B(${coord.notation})~$suffix"
        }
    }
}
