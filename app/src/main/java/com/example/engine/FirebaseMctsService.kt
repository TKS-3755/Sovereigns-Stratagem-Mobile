package com.example.engine

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.MctsDao
import com.example.data.MctsDataSyncManager
import com.example.data.MctsNodeEntity
import com.example.model.Faction
import com.example.model.GameState
import com.example.model.Move
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import org.json.JSONObject
import java.security.MessageDigest

data class CloudBrainStats(
    val totalGlobalGames: Long = 0,
    val totalPositionsLearned: Long = 0,
    val isOnline: Boolean = false,
    val isSyncing: Boolean = false,
    val unsyncedCount: Int = 0,
    val lastSyncTime: Long = 0L,
    val syncStatus: String = "Global AI Brain Initializing..."
)

class FirebaseMctsService(
    private val context: Context,
    private val mctsDao: MctsDao
) {
    private val TAG = "FirebaseMctsService"
    private var firestore: FirebaseFirestore? = null
    private var statsListener: ListenerRegistration? = null
    private val authStateListener = FirebaseAuth.AuthStateListener { auth ->
        if (auth.currentUser != null) {
            startCloudSyncIfAuthenticated()
        } else {
            stopCloudSync()
        }
    }

    val syncManager = MctsDataSyncManager(context, mctsDao)

    private val _brainStats = MutableStateFlow(CloudBrainStats())
    val brainStats: StateFlow<CloudBrainStats> = _brainStats.asStateFlow()

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    init {
        try {
            val dbId = context.getString(R.string.firestore_database_id)
            firestore = FirebaseFirestore.getInstance(dbId)
            Firebase.auth.addAuthStateListener(authStateListener)
            if (Firebase.auth.currentUser != null) {
                startCloudSyncIfAuthenticated()
            } else {
                _brainStats.value = _brainStats.value.copy(
                    isOnline = false,
                    syncStatus = "Local Brain Active (Sign in to sync globally)"
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "Firestore initialization error: ${e.message}")
            _brainStats.value = _brainStats.value.copy(
                isOnline = false,
                syncStatus = "Local Brain Active (Offline Cache)"
            )
        }

        scope.launch {
            syncManager.syncStatus.collect { syncState ->
                _brainStats.value = _brainStats.value.copy(
                    isOnline = syncState.isOnline,
                    isSyncing = syncState.isSyncing,
                    unsyncedCount = syncState.unsyncedCount,
                    lastSyncTime = syncState.lastSyncTimestamp,
                    syncStatus = syncState.statusMessage
                )
            }
        }
    }

    private fun startCloudSyncIfAuthenticated() {
        if (Firebase.auth.currentUser == null) return
        listenToGlobalStats()
        syncManager.onSignedIn()
    }

    private fun stopCloudSync() {
        statsListener?.remove()
        statsListener = null
        syncManager.stopPeriodicSync()
        _brainStats.value = _brainStats.value.copy(
            isOnline = false,
            syncStatus = "Local Brain Active (Sign in for Global Sync)"
        )
    }

    private fun listenToGlobalStats() {
        val db = firestore ?: return
        if (Firebase.auth.currentUser == null) return
        statsListener?.remove()
        statsListener = db.collection("sovereign_mcts_meta")
            .document("global_stats")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(TAG, "Stats listener error: ${error.message}")
                    return@addSnapshotListener
                }
                if (snapshot != null && snapshot.exists()) {
                    val games = snapshot.getLong("totalGamesPlayed") ?: 0L
                    val positions = snapshot.getLong("totalUniquePositions") ?: 0L
                    _brainStats.value = _brainStats.value.copy(
                        totalGlobalGames = games,
                        totalPositionsLearned = positions,
                        isOnline = true,
                        syncStatus = "Global Brain Synced: $games games, $positions heuristics"
                    )
                }
            }
    }

    fun computeStateHash(state: GameState): String {
        val raw = StringBuilder()
        raw.append(state.activeFaction.name).append(";")
        raw.append(state.whiteSeals).append(",").append(state.blackSeals).append(";")
        state.board.entries.sortedWith(compareBy({ it.key.file }, { it.key.rank })).forEach { (coord, piece) ->
            raw.append(coord.notation).append(":").append(piece.faction.name.first()).append(piece.activeType.code).append(";")
        }
        val bytes = MessageDigest.getInstance("SHA-256").digest(raw.toString().toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }.take(24)
    }

    suspend fun getPriorsForState(state: GameState): MctsPriorKnowledge = getLearnedPriors(state)

    suspend fun getLearnedPriors(state: GameState): MctsPriorKnowledge {
        val hash = computeStateHash(state)

        val localNode = try {
            mctsDao.getNodeByHash(hash)
        } catch (_: Exception) {
            null
        }

        val db = firestore
        if (db != null && Firebase.auth.currentUser != null) {
            try {
                val doc = withTimeoutOrNull(200) {
                    db.collection("sovereign_mcts_brain").document(hash).get().await()
                }
                if (doc != null && doc.exists()) {
                    val visits = (doc.get("visits") as? Number)?.toLong() ?: 0L
                    val whiteWins = (doc.get("whiteWins") as? Number)?.toDouble() ?: 0.0
                    val blackWins = (doc.get("blackWins") as? Number)?.toDouble() ?: 0.0
                    val moveVisitsRaw = doc.get("moveVisits") as? Map<*, *> ?: emptyMap<String, Any>()
                    val moveScoresRaw = doc.get("moveScores") as? Map<*, *> ?: emptyMap<String, Any>()

                    val moveVisits = moveVisitsRaw.mapNotNull { (k, v) ->
                        (k as? String)?.let { key -> (v as? Number)?.toLong()?.let { key to it } }
                    }.toMap()

                    val moveScores = moveScoresRaw.mapNotNull { (k, v) ->
                        (k as? String)?.let { key -> (v as? Number)?.toDouble()?.let { key to it } }
                    }.toMap()

                    scope.launch {
                        try {
                            val entity = MctsNodeEntity(
                                positionHash = hash,
                                visits = visits,
                                whiteWins = whiteWins,
                                blackWins = blackWins,
                                bestMoveNotation = doc.getString("bestMove"),
                                moveVisitsJson = JSONObject(moveVisits).toString(),
                                moveScoresJson = JSONObject(moveScores).toString(),
                                lastUpdated = System.currentTimeMillis(),
                                isSyncedWithFirebase = true
                            )
                            mctsDao.insertOrUpdate(entity)
                        } catch (e: Exception) {
                            Log.w(TAG, "Local cache update error: ${e.message}")
                        }
                    }

                    return MctsPriorKnowledge(
                        positionHash = hash,
                        totalVisits = visits,
                        whiteWins = whiteWins,
                        blackWins = blackWins,
                        moveVisits = moveVisits,
                        moveScores = moveScores,
                        fromCloud = true
                    )
                }
            } catch (e: Exception) {
                Log.w(TAG, "Firestore prior lookup error: ${e.message}")
            }
        }

        if (localNode != null) {
            val moveVisits = try {
                val json = JSONObject(localNode.moveVisitsJson)
                json.keys().asSequence().associateWith { json.getLong(it) }
            } catch (_: Exception) {
                emptyMap<String, Long>()
            }

            val moveScores = try {
                val json = JSONObject(localNode.moveScoresJson)
                json.keys().asSequence().associateWith { json.getDouble(it) }
            } catch (_: Exception) {
                emptyMap<String, Double>()
            }

            return MctsPriorKnowledge(
                positionHash = hash,
                totalVisits = localNode.visits,
                whiteWins = localNode.whiteWins,
                blackWins = localNode.blackWins,
                moveVisits = moveVisits,
                moveScores = moveScores,
                fromCloud = false
            )
        }

        return MctsPriorKnowledge(positionHash = hash, fromCloud = false)
    }

    /**
     * Record a completed match trajectory into local Room cache and trigger immediate global sync.
     */
    fun recordMatchTrajectory(
        trajectory: List<Pair<GameState, Move>>,
        winner: Faction?,
        isDraw: Boolean
    ) {
        if (trajectory.isEmpty()) return
        scope.launch {
            try {
                val rewardForWhite = when {
                    isDraw -> 0.5
                    winner == Faction.WHITE -> 1.0
                    else -> 0.0
                }

                val newUniqueNodes = mutableListOf<MctsNodeEntity>()

                for ((state, move) in trajectory) {
                    val hash = computeStateHash(state)
                    val moveNotation = move.notation
                    val safeMoveKey = sanitizeFieldKey(moveNotation)

                    val existing = mctsDao.getNodeByHash(hash)
                    val currentVisits = (existing?.visits ?: 0L) + 1L
                    val currentWhiteWins = (existing?.whiteWins ?: 0.0) + rewardForWhite
                    val currentBlackWins = (existing?.blackWins ?: 0.0) + (1.0 - rewardForWhite)

                    val moveVisitsMap = mutableMapOf<String, Long>()
                    val moveScoresMap = mutableMapOf<String, Double>()
                    if (existing != null) {
                        try {
                            val vJson = JSONObject(existing.moveVisitsJson)
                            vJson.keys().forEach { k -> moveVisitsMap[k] = vJson.getLong(k) }
                            val sJson = JSONObject(existing.moveScoresJson)
                            sJson.keys().forEach { k -> moveScoresMap[k] = sJson.getDouble(k) }
                        } catch (_: Exception) {}
                    }
                    moveVisitsMap[safeMoveKey] = (moveVisitsMap[safeMoveKey] ?: 0L) + 1L
                    val moveReward = if (state.activeFaction == Faction.WHITE) rewardForWhite else (1.0 - rewardForWhite)
                    moveScoresMap[safeMoveKey] = (moveScoresMap[safeMoveKey] ?: 0.0) + moveReward

                    val entity = MctsNodeEntity(
                        positionHash = hash,
                        visits = currentVisits,
                        whiteWins = currentWhiteWins,
                        blackWins = currentBlackWins,
                        bestMoveNotation = moveNotation,
                        moveVisitsJson = JSONObject(moveVisitsMap as Map<*, *>).toString(),
                        moveScoresJson = JSONObject(moveScoresMap as Map<*, *>).toString(),
                        lastUpdated = System.currentTimeMillis(),
                        isSyncedWithFirebase = false
                    )
                    newUniqueNodes.add(entity)
                }

                mctsDao.insertOrUpdateAll(newUniqueNodes)
                Log.d(TAG, "Recorded ${newUniqueNodes.size} moves to local MCTS tree. Triggering global sync...")

                // Immediately trigger bidirectional Firestore sync
                syncManager.triggerImmediateSync()
            } catch (e: Exception) {
                Log.w(TAG, "Failed recording trajectory: ${e.message}")
            }
        }
    }

    companion object {
        fun sanitizeFieldKey(notation: String): String {
            return notation.replace(Regex("[./~*\\[\\]]"), "_")
        }
    }
}

data class MctsPriorKnowledge(
    val positionHash: String,
    val totalVisits: Long = 0L,
    val whiteWins: Double = 0.0,
    val blackWins: Double = 0.0,
    val moveVisits: Map<String, Long> = emptyMap(),
    val moveScores: Map<String, Double> = emptyMap(),
    val fromCloud: Boolean = false
) {
    val movePriors: Map<String, Double> get() = moveVisits.mapValues { (move, visits) ->
        if (visits > 0) (moveScores[move] ?: 0.0) / visits.toDouble() else 0.5
    }

    fun getPriorForMove(moveNotation: String): Double {
        val safeKey = FirebaseMctsService.sanitizeFieldKey(moveNotation)
        val visits = moveVisits[moveNotation] ?: moveVisits[safeKey] ?: 0L
        if (totalVisits == 0L || visits == 0L) return 0.5
        val score = moveScores[moveNotation] ?: moveScores[safeKey] ?: 0.0
        return score / visits.toDouble()
    }
}
