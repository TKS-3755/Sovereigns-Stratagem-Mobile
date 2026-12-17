package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "match_records")
data class MatchRecord(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val timestamp: Long = System.currentTimeMillis(),
    val status: String,
    val winnerFaction: String?,
    val moveCount: Int,
    val ssnHistory: String,
    val currentFen: String,
    val activeMercenaries: String,
    val isSavedGame: Boolean = false
)
