package com.example.data

import android.content.Context
import android.util.Log
import com.example.R
import com.example.engine.FirebaseMctsService
import com.example.firestore.OperationType
import com.example.firestore.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import org.json.JSONObject

data class MctsSyncStatus(
    val isSyncing: Boolean = false,
    val isOnline: Boolean = false,
    val unsyncedCount: Int = 0,
    val totalSyncedCount: Long = 0L,
    val globalPositionsLearned: Long = 0L,
    val lastSyncTimestamp: Long = 0L,
    val statusMessage: String = "Global AI Brain Initializing..."
)

class MctsDataSyncManager(
    private val context: Context,
    private val mctsDao: MctsDao
) {
    private val TAG = "MctsDataSyncManager"
    private var firestore: FirebaseFirestore? = null
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var periodicJob: Job? = null

    private val _syncStatus = MutableStateFlow(MctsSyncStatus())
    val syncStatus: StateFlow<MctsSyncStatus> = _syncStatus.asStateFlow()

    init {
        try {
            val dbId = context.getString(R.string.firestore_database_id)
            firestore = FirebaseFirestore.getInstance(dbId)
            _syncStatus.value = _syncStatus.value.copy(
                isOnline = true,
                statusMessage = "Connected to Firestore Collective Brain"
            )
            startPeriodicSync(periodMs = 20000L)
            triggerImmediateSync()
        } catch (e: Exception) {
            Log.w(TAG, "Firestore initialization error: ${e.message}")
            _syncStatus.value = _syncStatus.value.copy(
                isOnline = false,
                statusMessage = "Offline Local Cache Active"
            )
        }
    }

    fun onSignedIn() {
        _syncStatus.value = _syncStatus.value.copy(isOnline = true, statusMessage = "Online - Global Sync Active")
        startPeriodicSync(periodMs = 20000L)
        triggerImmediateSync()
    }

    fun startPeriodicSync(periodMs: Long = 20000L) {
        periodicJob?.cancel()
        periodicJob = scope.launch {
            while (isActive) {
                try {
                    syncBothWays()
                } catch (e: Exception) {
                    Log.w(TAG, "Periodic sync error: ${e.message}")
                }
                delay(periodMs)
            }
        }
    }

    fun stopPeriodicSync() {
        periodicJob?.cancel()
        periodicJob = null
    }

    fun triggerImmediateSync() {
        scope.launch {
            syncBothWays()
        }
    }

    /**
     * Executes bidirectional synchronization:
     * 1. Pushes local game results & newly discovered MCTS heuristics to global Firestore.
     * 2. Pulls aggregated global training weights from Firestore down into local Room cache.
     */
    suspend fun syncBothWays() = withContext(Dispatchers.IO) {
        val user = Firebase.auth.currentUser
        val db = firestore
        if (db == null || user == null) {
            _syncStatus.value = _syncStatus.value.copy(
                isOnline = false,
                statusMessage = if (user == null) "Local Brain Active (Sign in to sync globally)" else "Connecting..."
            )
            return@withContext
        }

        _syncStatus.value = _syncStatus.value.copy(isSyncing = true, isOnline = true)

        var pushedCount = 0
        var pulledCount = 0

        // 1. Push local unsynced nodes
        try {
            pushedCount = pushLocalUnsyncedBatch(db)
        } catch (e: Exception) {
            Log.w(TAG, "Push error: ${e.message}")
        }

        // 2. Pull top global training weights from Firestore into local Room database
        try {
            pulledCount = pullGlobalTrainingWeights(db)
        } catch (e: Exception) {
            Log.w(TAG, "Pull error: ${e.message}")
        }

        val now = System.currentTimeMillis()
        val summary = when {
            pushedCount > 0 && pulledCount > 0 -> "Synced: Uploaded $pushedCount local & downloaded $pulledCount global heuristics"
            pushedCount > 0 -> "Uploaded $pushedCount position heuristics to Global Brain"
            pulledCount > 0 -> "Updated local AI with $pulledCount global heuristics"
            else -> "Global AI Brain Synchronized"
        }

        _syncStatus.value = _syncStatus.value.copy(
            isSyncing = false,
            isOnline = true,
            unsyncedCount = 0,
            lastSyncTimestamp = now,
            statusMessage = summary
        )
    }

    private suspend fun pushLocalUnsyncedBatch(db: FirebaseFirestore): Int {
        val unsyncedNodes = try {
            mctsDao.getUnsyncedNodesBatch(200)
        } catch (e: Exception) {
            Log.w(TAG, "Failed reading unsynced nodes: ${e.message}")
            return 0
        }

        if (unsyncedNodes.isEmpty()) return 0

        val batch = db.batch()
        val syncedHashes = mutableListOf<String>()
        var totalVisitsUploaded = 0L

        for (node in unsyncedNodes) {
            val docRef = db.collection("sovereign_mcts_brain").document(node.positionHash)

            val moveVisitsMap = try {
                val json = JSONObject(node.moveVisitsJson)
                json.keys().asSequence().associateWith { json.getLong(it) }
            } catch (_: Exception) {
                emptyMap<String, Long>()
            }

            val moveScoresMap = try {
                val json = JSONObject(node.moveScoresJson)
                json.keys().asSequence().associateWith { json.getDouble(it) }
            } catch (_: Exception) {
                emptyMap<String, Double>()
            }

            val cloudPayload = hashMapOf<String, Any>(
                "visits" to FieldValue.increment(node.visits),
                "whiteWins" to FieldValue.increment(node.whiteWins),
                "blackWins" to FieldValue.increment(node.blackWins),
                "draws" to FieldValue.increment(node.draws),
                "lastUpdated" to System.currentTimeMillis()
            )

            if (!node.bestMoveNotation.isNullOrBlank()) {
                cloudPayload["bestMove"] = node.bestMoveNotation
            }

            if (moveVisitsMap.isNotEmpty()) {
                cloudPayload["moveVisits"] = moveVisitsMap.entries.associate { (move, visits) ->
                    FirebaseMctsService.sanitizeFieldKey(move) to FieldValue.increment(visits)
                }
            }
            if (moveScoresMap.isNotEmpty()) {
                cloudPayload["moveScores"] = moveScoresMap.entries.associate { (move, score) ->
                    FirebaseMctsService.sanitizeFieldKey(move) to FieldValue.increment(score)
                }
            }

            batch.set(docRef, cloudPayload, SetOptions.merge())
            syncedHashes.add(node.positionHash)
            totalVisitsUploaded += node.visits
        }

        val metaDoc = db.collection("sovereign_mcts_meta").document("global_stats")
        batch.set(
            metaDoc,
            hashMapOf(
                "totalUniquePositions" to FieldValue.increment(syncedHashes.size.toLong()),
                "totalSimulations" to FieldValue.increment(totalVisitsUploaded),
                "lastActive" to System.currentTimeMillis()
            ),
            SetOptions.merge()
        )

        batch.commit().await()
        mctsDao.markAsSynced(syncedHashes)
        Log.d(TAG, "Pushed ${syncedHashes.size} position heuristics to Firestore collective brain")
        return syncedHashes.size
    }

    private suspend fun pullGlobalTrainingWeights(db: FirebaseFirestore): Int {
        val querySnapshot = db.collection("sovereign_mcts_brain")
            .orderBy("visits", Query.Direction.DESCENDING)
            .limit(100)
            .get()
            .await()

        if (querySnapshot.isEmpty) return 0

        val nodesToUpdate = mutableListOf<MctsNodeEntity>()

        for (doc in querySnapshot.documents) {
            val hash = doc.id
            if (hash.isBlank()) continue

            val visits = (doc.get("visits") as? Number)?.toLong() ?: 0L
            val whiteWins = (doc.get("whiteWins") as? Number)?.toDouble() ?: 0.0
            val blackWins = (doc.get("blackWins") as? Number)?.toDouble() ?: 0.0
            val draws = (doc.get("draws") as? Number)?.toDouble() ?: 0.0
            val bestMove = doc.getString("bestMove")

            val moveVisitsRaw = doc.get("moveVisits") as? Map<*, *> ?: emptyMap<String, Any>()
            val moveScoresRaw = doc.get("moveScores") as? Map<*, *> ?: emptyMap<String, Any>()

            val moveVisits = moveVisitsRaw.mapNotNull { (k, v) ->
                (k as? String)?.let { key -> (v as? Number)?.toLong()?.let { key to it } }
            }.toMap()

            val moveScores = moveScoresRaw.mapNotNull { (k, v) ->
                (k as? String)?.let { key -> (v as? Number)?.toDouble()?.let { key to it } }
            }.toMap()

            // Merge with local if exists
            val local = mctsDao.getNodeByHash(hash)
            val mergedVisits = maxOf(visits, local?.visits ?: 0L)
            val mergedWhiteWins = maxOf(whiteWins, local?.whiteWins ?: 0.0)
            val mergedBlackWins = maxOf(blackWins, local?.blackWins ?: 0.0)

            nodesToUpdate.add(
                MctsNodeEntity(
                    positionHash = hash,
                    visits = mergedVisits,
                    whiteWins = mergedWhiteWins,
                    blackWins = mergedBlackWins,
                    draws = draws,
                    bestMoveNotation = bestMove ?: local?.bestMoveNotation,
                    moveVisitsJson = JSONObject(moveVisits).toString(),
                    moveScoresJson = JSONObject(moveScores).toString(),
                    lastUpdated = System.currentTimeMillis(),
                    isSyncedWithFirebase = true
                )
            )
        }

        if (nodesToUpdate.isNotEmpty()) {
            mctsDao.insertOrUpdateAll(nodesToUpdate)
            Log.d(TAG, "Pulled and merged ${nodesToUpdate.size} global heuristics into local AI brain")
        }

        return nodesToUpdate.size
    }
}
