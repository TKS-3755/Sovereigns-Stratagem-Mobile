package com.example.firestore

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Commander",
    val elo: Int = 1500,
    val uncertainty: Double = 250.0,
    val streakCharges: Int = 0,
    val residuals: List<Double> = emptyList(),
    val wins: Int = 0,
    val losses: Int = 0,
    val draws: Int = 0,
    val surrenders: Int = 0,
    val gamesPlayed: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val conservativeRating: Int get() = maxOf(100, kotlin.math.round(elo - 2 * uncertainty).toInt())
    val isProvisional: Boolean get() = gamesPlayed < 5
}

@Keep
@IgnoreExtraProperties
data class FirestoreMatchEntry(
    @DocumentId val id: String = "",
    val matchId: String = "",
    val userId: String = "",
    val outcome: String = "LOSS",
    val mode: String = "VS_AI",
    val winnerFaction: String = "BLACK",
    val userFaction: String = "WHITE",
    val movesCount: Int = 0,
    val eloBefore: Int = 1500,
    val eloAfter: Int = 1464,
    val eloDelta: Int = -36,
    val uncertaintyBefore: Double = 250.0,
    val uncertaintyAfter: Double = 235.0,
    val onlineMatchId: String = "",
    val roomCode: String = "",
    val opponentUid: String = "",
    val opponentName: String = "",
    val opponentElo: Int = 0,
    val title: String = "",
    val status: String = "",
    val currentFen: String = "",
    val ssnHistory: String = "",
    val activeMercenaries: String = "",
    val stateSnapshotJson: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)
