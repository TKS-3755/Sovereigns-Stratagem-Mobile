package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface MatchDao {

    @Query("SELECT * FROM match_records WHERE isSavedGame = 1 ORDER BY timestamp DESC")
    fun getSavedGames(): Flow<List<MatchRecord>>

    @Query("SELECT * FROM match_records WHERE isSavedGame = 0 ORDER BY timestamp DESC")
    fun getCompletedMatches(): Flow<List<MatchRecord>>

    @Query("SELECT * FROM match_records WHERE id = :id")
    suspend fun getMatchById(id: Long): MatchRecord?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMatch(record: MatchRecord): Long

    @Update
    suspend fun updateMatch(record: MatchRecord)

    @Query("DELETE FROM match_records WHERE id = :id")
    suspend fun deleteMatchById(id: Long)

    @Query("DELETE FROM match_records WHERE isSavedGame = 0")
    suspend fun clearHistory()
}
