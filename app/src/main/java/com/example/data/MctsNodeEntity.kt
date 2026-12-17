package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "mcts_nodes")
data class MctsNodeEntity(
    @PrimaryKey
    val positionHash: String,
    val visits: Long = 0,
    val whiteWins: Double = 0.0,
    val blackWins: Double = 0.0,
    val draws: Double = 0.0,
    val bestMoveNotation: String? = null,
    val moveVisitsJson: String = "{}",
    val moveScoresJson: String = "{}",
    val lastUpdated: Long = System.currentTimeMillis(),
    val isSyncedWithFirebase: Boolean = false
)
