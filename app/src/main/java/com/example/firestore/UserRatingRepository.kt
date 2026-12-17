package com.example.firestore

import android.content.Context
import android.util.Log
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.math.pow
import kotlin.math.roundToInt

object CalibratedBayesianEloV2 {
    const val S_SCALE = 340.0
    const val K_BASE = 64.0
    const val K_STREAK = 1.5
    const val BETA = 150.0
    const val TAU = 20.0
    const val C_CONTRACTION = 0.25
    const val SIGMA_INIT = 250.0
    const val SIGMA_MIN = 35.0
    const val SIGMA_MAX = 300.0
    const val DELTA_FIRST = 25.0

    data class EloResult(
        val newElo: Int,
        val eloDelta: Int,
        val newUncertainty: Double,
        val newStreakCharges: Int,
        val newResiduals: List<Double>
    )

    fun calculateUpdate(
        playerElo: Int,
        playerUncertainty: Double,
        playerStreakCharges: Int,
        playerResiduals: List<Double>,
        opponentElo: Int,
        opponentUncertainty: Double,
        isFirstTurn: Boolean,
        actualScore: Double,
        daysSinceLastMatch: Double = 0.0
    ): EloResult {
        val sigmaPrePlayer = kotlin.math.min(
            SIGMA_MAX,
            kotlin.math.sqrt(playerUncertainty * playerUncertainty + TAU * TAU * (daysSinceLastMatch / 30.0))
        )
        val sigmaPreOpponent = kotlin.math.min(
            SIGMA_MAX,
            opponentUncertainty
        )

        val deltaF = if (isFirstTurn) {
            (playerElo + DELTA_FIRST) - opponentElo
        } else {
            (opponentElo + DELTA_FIRST) - playerElo
        }

        val s = kotlin.math.sqrt(S_SCALE * S_SCALE + sigmaPrePlayer * sigmaPrePlayer + sigmaPreOpponent * sigmaPreOpponent + 2 * BETA * BETA)
        val expectedScoreFirst = 1.0 / (1.0 + 10.0.pow(-deltaF / s))
        val expectedScorePlayer = if (isFirstTurn) expectedScoreFirst else (1.0 - expectedScoreFirst)

        val wPlayer = (sigmaPrePlayer * sigmaPrePlayer) / (sigmaPrePlayer * sigmaPrePlayer + sigmaPreOpponent * sigmaPreOpponent + 1e-6)
        val kMult = if (playerStreakCharges > 0) K_STREAK else 1.0
        val remainingCharges = if (playerStreakCharges > 0) playerStreakCharges - 1 else 0

        val surprise = actualScore - expectedScorePlayer
        val deltaMu = (K_BASE * kMult) * (sigmaPrePlayer / SIGMA_INIT) * wPlayer * surprise
        val eloDelta = deltaMu.roundToInt()
        val newElo = maxOf(100, (playerElo + eloDelta))

        val sigmaContracted = kotlin.math.max(
            SIGMA_MIN,
            sigmaPrePlayer * kotlin.math.sqrt(1.0 - C_CONTRACTION * wPlayer)
        )

        val updatedResiduals = (playerResiduals + surprise).takeLast(4)
        val sumResiduals = updatedResiduals.sum()

        val (sigmaPost, finalCharges, finalResiduals) = if (sumResiduals >= 2.0) {
            Triple(
                kotlin.math.min(SIGMA_MAX, sigmaContracted + 40.0),
                3,
                emptyList<Double>()
            )
        } else {
            Triple(sigmaContracted, remainingCharges, updatedResiduals)
        }

        return EloResult(
            newElo = newElo,
            eloDelta = eloDelta,
            newUncertainty = sigmaPost,
            newStreakCharges = finalCharges,
            newResiduals = finalResiduals
        )
    }
}

class UserRatingRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val TAG = "UserRatingRepo"

    fun observeProfile(userId: String): Flow<UserProfile?> {
        return db.collection("users").document(userId)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else {
                    null
                }
            }
            .catch { error ->
                Log.w(TAG, "Error observing profile: ${error.message}")
                emit(null)
            }
            .flowOn(Dispatchers.IO)
    }

    fun observeUserMatches(userId: String): Flow<List<FirestoreMatchEntry>> = callbackFlow {
        val currentUid = Firebase.auth.currentUser?.uid
        if (userId.isBlank() || currentUid == null || currentUid != userId) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }

        val path = "users/$userId/matches"
        val registration = db.collection("users").document(userId)
            .collection("matches")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(50)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, path)
                    return@addSnapshotListener
                }
                val entries = snapshot?.documents
                    ?.mapNotNull { doc ->
                        doc.toObject(FirestoreMatchEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
                    ?: emptyList()
                trySend(entries)
            }
        awaitClose { registration.remove() }
    }.flowOn(Dispatchers.IO)

    suspend fun ensureProfile(userId: String, displayName: String?): Result<UserProfile> = withContext(Dispatchers.IO) {
        val path = "users/$userId"
        try {
            val docRef = db.collection("users").document(userId)
            val snap = docRef.get().await()
            if (snap.exists()) {
                val profile = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: UserProfile(id = userId, userId = userId, displayName = displayName ?: "Commander", elo = 1500)
                Result.success(profile)
            } else {
                val safeName = (displayName?.take(30)?.ifBlank { null }) ?: "Commander"
                val initialData = hashMapOf(
                    "userId" to userId,
                    "displayName" to safeName,
                    "elo" to 1500,
                    "uncertainty" to 250.0,
                    "streakCharges" to 0,
                    "residuals" to emptyList<Double>(),
                    "wins" to 0,
                    "losses" to 0,
                    "draws" to 0,
                    "surrenders" to 0,
                    "gamesPlayed" to 0,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(initialData).await()
                val created = UserProfile(
                    id = userId,
                    userId = userId,
                    displayName = safeName,
                    elo = 1500,
                    uncertainty = 250.0
                )
                Result.success(created)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun recordSurrender(
        userId: String,
        displayName: String?,
        userFaction: String,
        movesCount: Int,
        modeName: String = "VS_AI",
        opponentElo: Int = 1500,
        opponentUncertainty: Double = 150.0,
        onlineMatchId: String? = null,
        roomCode: String? = null,
        opponentUid: String? = null,
        opponentName: String? = null,
        title: String? = null,
        status: String? = null,
        currentFen: String? = null,
        ssnHistory: String? = null,
        activeMercenaries: String? = null,
        stateSnapshotJson: String? = null
    ): Result<Pair<Int, Int>> = withContext(Dispatchers.IO) {
        val path = "users/$userId"
        try {
            val profileRes = ensureProfile(userId, displayName)
            val currentProfile = profileRes.getOrNull() ?: UserProfile(id = userId, userId = userId, elo = 1500)
            val docRef = db.collection("users").document(userId)
            val cleanOnlineId = onlineMatchId?.trim()?.take(128)?.ifBlank { null }
            val matchId = cleanOnlineId ?: UUID.randomUUID().toString().take(12)
            val matchDocRef = docRef.collection("matches").document(matchId)

            if (cleanOnlineId != null) {
                val existingMatchSnap = matchDocRef.get().await()
                if (existingMatchSnap.exists()) {
                    val recordedDelta = existingMatchSnap.getLong("eloDelta")?.toInt() ?: 0
                    val recordedAfter = existingMatchSnap.getLong("eloAfter")?.toInt() ?: currentProfile.elo
                    return@withContext Result.success(Pair(recordedDelta, recordedAfter))
                }
            }

            val oldElo = currentProfile.elo
            val isFirst = userFaction.equals("WHITE", ignoreCase = true)

            // CBE-v2 Elo calculation for surrender
            val cbe = CalibratedBayesianEloV2.calculateUpdate(
                playerElo = oldElo,
                playerUncertainty = currentProfile.uncertainty,
                playerStreakCharges = currentProfile.streakCharges,
                playerResiduals = currentProfile.residuals,
                opponentElo = opponentElo,
                opponentUncertainty = opponentUncertainty,
                isFirstTurn = isFirst,
                actualScore = 0.0
            )
            val eloDelta = cbe.eloDelta.coerceAtMost(-12)
            val newElo = maxOf(100, oldElo + eloDelta)

            val userUpdates = hashMapOf(
                "elo" to newElo,
                "uncertainty" to cbe.newUncertainty,
                "streakCharges" to cbe.newStreakCharges,
                "residuals" to cbe.newResiduals,
                "losses" to FieldValue.increment(1),
                "surrenders" to FieldValue.increment(1),
                "gamesPlayed" to FieldValue.increment(1),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(userUpdates, SetOptions.merge()).await()

            val opponentFaction = if (userFaction.equals("WHITE", ignoreCase = true)) "BLACK" else "WHITE"
            val matchData = hashMapOf<String, Any>(
                "matchId" to matchId,
                "userId" to userId,
                "outcome" to "SURRENDER",
                "mode" to modeName.take(50),
                "winnerFaction" to opponentFaction,
                "userFaction" to userFaction,
                "movesCount" to movesCount,
                "eloBefore" to oldElo,
                "eloAfter" to newElo,
                "eloDelta" to eloDelta,
                "uncertaintyBefore" to currentProfile.uncertainty,
                "uncertaintyAfter" to cbe.newUncertainty,
                "createdAt" to FieldValue.serverTimestamp()
            )
            putOptionalArchiveFields(
                target = matchData,
                onlineMatchId = cleanOnlineId,
                roomCode = roomCode,
                opponentUid = opponentUid,
                opponentName = opponentName,
                opponentElo = if (cleanOnlineId != null || !opponentName.isNullOrBlank()) opponentElo else null,
                title = title,
                status = status,
                currentFen = currentFen,
                ssnHistory = ssnHistory,
                activeMercenaries = activeMercenaries,
                stateSnapshotJson = stateSnapshotJson
            )
            matchDocRef.set(matchData).await()

            Log.i(TAG, "Surrender recorded in Firestore! Old Elo: $oldElo, New Elo: $newElo ($eloDelta)")
            Result.success(Pair(eloDelta, newElo))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordMatchOutcome(
        userId: String,
        displayName: String?,
        isWin: Boolean,
        isDraw: Boolean,
        userFaction: String,
        movesCount: Int,
        modeName: String = "VS_AI",
        opponentElo: Int = 1500,
        opponentUncertainty: Double = 150.0,
        onlineMatchId: String? = null,
        roomCode: String? = null,
        opponentUid: String? = null,
        opponentName: String? = null,
        title: String? = null,
        status: String? = null,
        currentFen: String? = null,
        ssnHistory: String? = null,
        activeMercenaries: String? = null,
        stateSnapshotJson: String? = null
    ): Result<Pair<Int, Int>> = withContext(Dispatchers.IO) {
        val path = "users/$userId"
        try {
            val profileRes = ensureProfile(userId, displayName)
            val currentProfile = profileRes.getOrNull() ?: UserProfile(id = userId, userId = userId, elo = 1500)
            val docRef = db.collection("users").document(userId)
            val cleanOnlineId = onlineMatchId?.trim()?.take(128)?.ifBlank { null }
            val matchId = cleanOnlineId ?: UUID.randomUUID().toString().take(12)
            val matchDocRef = docRef.collection("matches").document(matchId)

            if (cleanOnlineId != null) {
                val existingMatchSnap = matchDocRef.get().await()
                if (existingMatchSnap.exists()) {
                    val recordedDelta = existingMatchSnap.getLong("eloDelta")?.toInt() ?: 0
                    val recordedAfter = existingMatchSnap.getLong("eloAfter")?.toInt() ?: currentProfile.elo
                    return@withContext Result.success(Pair(recordedDelta, recordedAfter))
                }
            }

            val oldElo = currentProfile.elo
            val isFirst = userFaction.equals("WHITE", ignoreCase = true)

            val actualScore = when {
                isWin -> 1.0
                isDraw -> 0.5
                else -> 0.0
            }

            // Calibrated Bayesian Elo v2 (CBE-v2) update
            val cbe = CalibratedBayesianEloV2.calculateUpdate(
                playerElo = oldElo,
                playerUncertainty = currentProfile.uncertainty,
                playerStreakCharges = currentProfile.streakCharges,
                playerResiduals = currentProfile.residuals,
                opponentElo = opponentElo,
                opponentUncertainty = opponentUncertainty,
                isFirstTurn = isFirst,
                actualScore = actualScore
            )
            val newElo = cbe.newElo
            val eloDelta = cbe.eloDelta

            val userUpdates = hashMapOf<String, Any>(
                "elo" to newElo,
                "uncertainty" to cbe.newUncertainty,
                "streakCharges" to cbe.newStreakCharges,
                "residuals" to cbe.newResiduals,
                "gamesPlayed" to FieldValue.increment(1),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            when {
                isWin -> userUpdates["wins"] = FieldValue.increment(1)
                isDraw -> userUpdates["draws"] = FieldValue.increment(1)
                else -> userUpdates["losses"] = FieldValue.increment(1)
            }
            docRef.set(userUpdates, SetOptions.merge()).await()

            val outcomeStr = when {
                isWin -> "WIN"
                isDraw -> "DRAW"
                else -> "LOSS"
            }
            val winnerFaction = when {
                isDraw -> "DRAW"
                isWin -> userFaction
                else -> if (userFaction.equals("WHITE", ignoreCase = true)) "BLACK" else "WHITE"
            }
            val matchData = hashMapOf<String, Any>(
                "matchId" to matchId,
                "userId" to userId,
                "outcome" to outcomeStr,
                "mode" to modeName.take(50),
                "winnerFaction" to winnerFaction,
                "userFaction" to userFaction,
                "movesCount" to movesCount,
                "eloBefore" to oldElo,
                "eloAfter" to newElo,
                "eloDelta" to eloDelta,
                "uncertaintyBefore" to currentProfile.uncertainty,
                "uncertaintyAfter" to cbe.newUncertainty,
                "createdAt" to FieldValue.serverTimestamp()
            )
            putOptionalArchiveFields(
                target = matchData,
                onlineMatchId = cleanOnlineId,
                roomCode = roomCode,
                opponentUid = opponentUid,
                opponentName = opponentName,
                opponentElo = if (cleanOnlineId != null || !opponentName.isNullOrBlank()) opponentElo else null,
                title = title,
                status = status,
                currentFen = currentFen,
                ssnHistory = ssnHistory,
                activeMercenaries = activeMercenaries,
                stateSnapshotJson = stateSnapshotJson
            )
            matchDocRef.set(matchData).await()

            Result.success(Pair(eloDelta, newElo))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun putOptionalArchiveFields(
        target: MutableMap<String, Any>,
        onlineMatchId: String?,
        roomCode: String?,
        opponentUid: String?,
        opponentName: String?,
        opponentElo: Int?,
        title: String?,
        status: String?,
        currentFen: String?,
        ssnHistory: String?,
        activeMercenaries: String?,
        stateSnapshotJson: String?
    ) {
        onlineMatchId?.take(128)?.ifBlank { null }?.let { target["onlineMatchId"] = it }
        roomCode?.take(16)?.ifBlank { null }?.let { target["roomCode"] = it }
        opponentUid?.take(128)?.ifBlank { null }?.let { target["opponentUid"] = it }
        opponentName?.take(50)?.ifBlank { null }?.let { target["opponentName"] = it }
        if (opponentElo != null && opponentElo > 0) {
            target["opponentElo"] = opponentElo
        }
        title?.take(120)?.ifBlank { null }?.let { target["title"] = it }
        status?.take(300)?.ifBlank { null }?.let { target["status"] = it }
        currentFen?.take(500)?.ifBlank { null }?.let { target["currentFen"] = it }
        ssnHistory?.take(50000)?.ifBlank { null }?.let { target["ssnHistory"] = it }
        activeMercenaries?.take(120)?.ifBlank { null }?.let { target["activeMercenaries"] = it }
        stateSnapshotJson?.take(250000)?.ifBlank { null }?.let { target["stateSnapshotJson"] = it }
    }
}
