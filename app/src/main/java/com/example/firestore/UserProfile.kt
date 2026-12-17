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
    val elo: Int = 1200,
    val wins: Int = 0,
    val losses: Int = 0,
    val draws: Int = 0,
    val surrenders: Int = 0,
    val gamesPlayed: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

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
    val eloBefore: Int = 1200,
    val eloAfter: Int = 1176,
    val eloDelta: Int = -24,
    @ServerTimestamp val createdAt: Timestamp? = null
)
