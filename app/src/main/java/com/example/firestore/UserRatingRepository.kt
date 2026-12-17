package com.example.firestore

import android.content.Context
import android.util.Log
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.math.pow
import kotlin.math.roundToInt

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

    suspend fun ensureProfile(userId: String, displayName: String?): Result<UserProfile> = withContext(Dispatchers.IO) {
        val path = "users/$userId"
        try {
            val docRef = db.collection("users").document(userId)
            val snap = docRef.get().await()
            if (snap.exists()) {
                val profile = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: UserProfile(id = userId, userId = userId, displayName = displayName ?: "Commander", elo = 1200)
                Result.success(profile)
            } else {
                val safeName = (displayName?.take(30)?.ifBlank { null }) ?: "Commander"
                val initialData = hashMapOf(
                    "userId" to userId,
                    "displayName" to safeName,
                    "elo" to 1200,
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
                    elo = 1200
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
        modeName: String = "VS_AI"
    ): Result<Pair<Int, Int>> = withContext(Dispatchers.IO) {
        val path = "users/$userId"
        try {
            val profileRes = ensureProfile(userId, displayName)
            val currentProfile = profileRes.getOrNull() ?: UserProfile(id = userId, userId = userId, elo = 1200)
            val oldElo = currentProfile.elo

            // Elo calculation for surrender against AI / opponent
            val opponentElo = 1250.0
            val expectedScore = 1.0 / (1.0 + 10.0.pow((opponentElo - oldElo.toDouble()) / 400.0))
            val kFactor = 32.0
            val calculatedDelta = (kFactor * (0.0 - expectedScore)).roundToInt()
            val eloDelta = calculatedDelta.coerceIn(-32, -12) // Meaningful surrender deduction
            val newElo = maxOf(100, oldElo + eloDelta)

            val docRef = db.collection("users").document(userId)
            val userUpdates = hashMapOf(
                "elo" to newElo,
                "losses" to FieldValue.increment(1),
                "surrenders" to FieldValue.increment(1),
                "gamesPlayed" to FieldValue.increment(1),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(userUpdates, SetOptions.merge()).await()

            // Record match history entry
            val matchId = UUID.randomUUID().toString().take(12)
            val opponentFaction = if (userFaction.equals("WHITE", ignoreCase = true)) "BLACK" else "WHITE"
            val matchData = hashMapOf(
                "matchId" to matchId,
                "userId" to userId,
                "outcome" to "SURRENDER",
                "mode" to modeName,
                "winnerFaction" to opponentFaction,
                "userFaction" to userFaction,
                "movesCount" to movesCount,
                "eloBefore" to oldElo,
                "eloAfter" to newElo,
                "eloDelta" to eloDelta,
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.collection("matches").document(matchId).set(matchData).await()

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
        modeName: String = "VS_AI"
    ): Result<Pair<Int, Int>> = withContext(Dispatchers.IO) {
        val path = "users/$userId"
        try {
            val profileRes = ensureProfile(userId, displayName)
            val currentProfile = profileRes.getOrNull() ?: UserProfile(id = userId, userId = userId, elo = 1200)
            val oldElo = currentProfile.elo

            val opponentElo = 1250.0
            val expectedScore = 1.0 / (1.0 + 10.0.pow((opponentElo - oldElo.toDouble()) / 400.0))
            val actualScore = when {
                isWin -> 1.0
                isDraw -> 0.5
                else -> 0.0
            }
            val kFactor = 32.0
            val eloDelta = (kFactor * (actualScore - expectedScore)).roundToInt()
            val newElo = maxOf(100, oldElo + eloDelta)

            val docRef = db.collection("users").document(userId)
            val userUpdates = hashMapOf<String, Any>(
                "elo" to newElo,
                "gamesPlayed" to FieldValue.increment(1),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            when {
                isWin -> userUpdates["wins"] = FieldValue.increment(1)
                isDraw -> userUpdates["draws"] = FieldValue.increment(1)
                else -> userUpdates["losses"] = FieldValue.increment(1)
            }
            docRef.set(userUpdates, SetOptions.merge()).await()

            val matchId = UUID.randomUUID().toString().take(12)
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
            val matchData = hashMapOf(
                "matchId" to matchId,
                "userId" to userId,
                "outcome" to outcomeStr,
                "mode" to modeName,
                "winnerFaction" to winnerFaction,
                "userFaction" to userFaction,
                "movesCount" to movesCount,
                "eloBefore" to oldElo,
                "eloAfter" to newElo,
                "eloDelta" to eloDelta,
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.collection("matches").document(matchId).set(matchData).await()

            Result.success(Pair(eloDelta, newElo))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
