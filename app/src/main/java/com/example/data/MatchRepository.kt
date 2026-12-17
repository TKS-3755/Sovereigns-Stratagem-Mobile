package com.example.data

import com.example.model.GameState
import com.example.model.PieceType
import kotlinx.coroutines.flow.Flow

class MatchRepository(private val matchDao: MatchDao) {

    val savedGames: Flow<List<MatchRecord>> = matchDao.getSavedGames()
    val completedMatches: Flow<List<MatchRecord>> = matchDao.getCompletedMatches()

    suspend fun saveOngoingGame(state: GameState, title: String, id: Long = 0): Long {
        val record = MatchRecord(
            id = id,
            title = title,
            timestamp = System.currentTimeMillis(),
            status = state.status.name,
            winnerFaction = state.winner?.name,
            moveCount = state.fullMoveCount,
            ssnHistory = state.moveHistory.mapIndexed { idx, move ->
                val turn = (idx / 2) + 1
                if (idx % 2 == 0) "$turn. ${move.toSsnString()}" else move.toSsnString()
            }.joinToString(" "),
            currentFen = state.toSsFen(),
            activeMercenaries = state.barracksPool.keys.joinToString(",") { it.name },
            isSavedGame = true
        )
        return matchDao.insertMatch(record)
    }

    suspend fun archiveCompletedMatch(state: GameState, title: String): Long {
        val record = MatchRecord(
            title = title,
            timestamp = System.currentTimeMillis(),
            status = state.statusMessage,
            winnerFaction = state.winner?.name,
            moveCount = state.fullMoveCount,
            ssnHistory = state.moveHistory.mapIndexed { idx, move ->
                val turn = (idx / 2) + 1
                if (idx % 2 == 0) "$turn. ${move.toSsnString()}" else move.toSsnString()
            }.joinToString(" "),
            currentFen = state.toSsFen(),
            activeMercenaries = state.barracksPool.keys.joinToString(",") { it.name },
            isSavedGame = false
        )
        return matchDao.insertMatch(record)
    }

    suspend fun getMatch(id: Long): MatchRecord? {
        return matchDao.getMatchById(id)
    }

    suspend fun deleteMatch(id: Long) {
        matchDao.deleteMatchById(id)
    }

    suspend fun clearHistory() {
        matchDao.clearHistory()
    }
}
