package com.example.model

enum class GameLogEventType {
    MOVE,
    CAPTURE,
    PROMOTION,
    CALL_TO_ACTION,
    SPECIAL_ABILITY,
    CHECK,
    INSUFFICIENT_MATERIAL_BOUNTY,
    FIFTY_MOVE_WARNING,
    GAME_OVER
}

data class GameLogEntry(
    val id: String = java.util.UUID.randomUUID().toString(),
    val moveNumber: Int,
    val faction: Faction,
    val eventType: GameLogEventType,
    val notation: String,
    val description: String,
    val timestamp: Long = System.currentTimeMillis()
)
