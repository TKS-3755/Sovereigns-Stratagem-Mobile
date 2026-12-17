package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface MctsDao {

    @Query("SELECT * FROM mcts_nodes WHERE positionHash = :hash")
    suspend fun getNodeByHash(hash: String): MctsNodeEntity?

    @Query("SELECT * FROM mcts_nodes WHERE positionHash IN (:hashes)")
    suspend fun getNodesByHashes(hashes: List<String>): List<MctsNodeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(node: MctsNodeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateAll(nodes: List<MctsNodeEntity>)

    @Query("SELECT COUNT(*) FROM mcts_nodes")
    fun getTotalLearnedPositionsCount(): Flow<Int>

    @Query("SELECT SUM(visits) FROM mcts_nodes")
    fun getTotalSimulationsCount(): Flow<Long?>

    @Query("SELECT * FROM mcts_nodes WHERE isSyncedWithFirebase = 0 LIMIT 100")
    suspend fun getUnsyncedNodes(): List<MctsNodeEntity>

    @Query("SELECT * FROM mcts_nodes WHERE isSyncedWithFirebase = 0 LIMIT :limit")
    suspend fun getUnsyncedNodesBatch(limit: Int): List<MctsNodeEntity>

    @Query("SELECT COUNT(*) FROM mcts_nodes WHERE isSyncedWithFirebase = 0")
    fun getUnsyncedCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM mcts_nodes WHERE isSyncedWithFirebase = 1")
    fun getSyncedCount(): Flow<Int>

    @Query("UPDATE mcts_nodes SET isSyncedWithFirebase = 1 WHERE positionHash IN (:hashes)")
    suspend fun markAsSynced(hashes: List<String>)
}
