package com.example.firestore

import androidx.annotation.Keep
import com.example.model.Faction
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class OnlineMatch(
    @DocumentId val id: String = "",
    val roomCode: String = "",
    val publicMatch: Boolean = true,
    val hostUid: String = "",
    val hostName: String = "Commander",
    val hostElo: Int = 1500,
    val hostUncertainty: Double = 250.0,
    val guestUid: String = "",
    val guestName: String = "",
    val guestElo: Int = 0,
    val guestUncertainty: Double = 0.0,
    val whiteUid: String = "",
    val blackUid: String = "",
    val participantUids: List<String> = emptyList(),
    val status: String = "WAITING",
    val winnerUid: String = "",
    val winnerFaction: String = "",
    val statusMessage: String = "Waiting for opponent...",
    val currentFen: String = "",
    val stateSnapshotJson: String = "",
    val mercenaries: List<String> = emptyList(),
    val tournamentMimic: Boolean = true,
    val frontierTidesEnabled: Boolean = true,
    val matchTimerSeconds: Int = 600,
    val turnTimerSeconds: Int = 30,
    val whiteTimeRemaining: Int = 600,
    val blackTimeRemaining: Int = 600,
    val activeFaction: String = "WHITE",
    val moveCount: Int = 0,
    val lastMoveSsn: String = "",
    val lastMoveByUid: String = "",
    val drawOfferedByUid: String = "",
    val rematchOfferedByUid: String = "",
    val rematchMatchId: String = "",
    val eloRecordedUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    @ServerTimestamp val lastMoveAt: Timestamp? = null
) {
    val isWaiting: Boolean get() = status == "WAITING"
    val isActive: Boolean get() = status == "ACTIVE"
    val isTerminal: Boolean get() = status in TERMINAL_STATUSES

    fun getPlayerFaction(uid: String?): Faction? = when {
        uid.isNullOrBlank() -> null
        uid == whiteUid -> Faction.WHITE
        uid == blackUid -> Faction.BLACK
        else -> null
    }

    fun getOpponentUid(uid: String?): String = when {
        uid == hostUid -> guestUid
        uid == guestUid -> hostUid
        else -> ""
    }

    fun getOpponentName(uid: String?): String = when {
        uid == hostUid -> guestName.ifBlank { "Waiting for opponent..." }
        uid == guestUid -> hostName
        else -> hostName
    }

    fun getOpponentElo(uid: String?): Int = when {
        uid == hostUid -> if (guestElo > 0) guestElo else 1500
        uid == guestUid -> hostElo
        else -> hostElo
    }

    fun getOpponentUncertainty(uid: String?): Double = when {
        uid == hostUid -> if (guestUncertainty > 0.0) guestUncertainty else 250.0
        uid == guestUid -> hostUncertainty
        else -> hostUncertainty
    }

    companion object {
        val TERMINAL_STATUSES = setOf(
            "CHECKMATE",
            "IMMOBILIZATION_VICTORY",
            "STALEMATE",
            "RESIGNATION",
            "DRAW_REPETITION",
            "DRAW_FIFTY_MOVES",
            "DRAW_EIGHTY_MOVES",
            "DRAW_INSUFFICIENT_MATERIAL",
            "TIMEOUT"
        )
    }
}
