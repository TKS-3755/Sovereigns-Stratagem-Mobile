package com.example.firestore

import android.content.Context
import com.example.R
import com.example.model.Coordinate
import com.example.model.Faction
import com.example.model.GameState
import com.example.model.GameStateSerializer
import com.example.model.GameStatus
import com.example.model.PieceType
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.random.Random

class OnlineMatchRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth get() = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Google Sign-In required for Online Play.")

    private fun generateRoomCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString {
            repeat(6) {
                append(chars[Random.nextInt(chars.length)])
            }
        }
    }

    fun observeOpenPublicMatches(): Flow<List<OnlineMatch>> = callbackFlow {
        if (auth.currentUser == null) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }

        val registration = db.collection("online_matches")
            .whereEqualTo("status", "WAITING")
            .whereEqualTo("publicMatch", true)
            .limit(25)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, "online_matches")
                    return@addSnapshotListener
                }
                val list = snapshot?.documents
                    ?.mapNotNull { doc ->
                        doc.toObject(OnlineMatch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
                    ?.sortedByDescending { it.createdAt?.seconds ?: 0L }
                    ?: emptyList()
                trySend(list)
            }
        awaitClose { registration.remove() }
    }.flowOn(Dispatchers.IO)

    fun observeMyMatches(uid: String): Flow<List<OnlineMatch>> = callbackFlow {
        if (auth.currentUser == null) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }

        val registration = db.collection("online_matches")
            .whereArrayContains("participantUids", uid)
            .limit(50)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, "online_matches")
                    return@addSnapshotListener
                }
                val list = snapshot?.documents
                    ?.mapNotNull { doc ->
                        doc.toObject(OnlineMatch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
                    ?.filter { it.status != "CANCELLED" }
                    ?.sortedByDescending { it.updatedAt?.seconds ?: 0L }
                    ?: emptyList()
                trySend(list)
            }
        awaitClose { registration.remove() }
    }.flowOn(Dispatchers.IO)

    fun observeMatch(matchId: String): Flow<OnlineMatch?> = callbackFlow {
        val path = "online_matches/$matchId"
        if (auth.currentUser == null) {
            trySend(null)
            awaitClose { }
            return@callbackFlow
        }

        val registration = db.collection("online_matches").document(matchId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.GET, path)
                    return@addSnapshotListener
                }
                val match = snapshot?.toObject(OnlineMatch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                trySend(match)
            }
        awaitClose { registration.remove() }
    }.flowOn(Dispatchers.IO)

    suspend fun createMatchRoom(
        profile: UserProfile?,
        mercenaries: List<PieceType>,
        tournamentMimic: Boolean,
        matchTimerSeconds: Int,
        turnTimerSeconds: Int,
        publicMatch: Boolean
    ): Result<OnlineMatch> = withContext(Dispatchers.IO) {
        val matchId = "om_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "online_matches/$matchId"
        try {
            val uid = requireUserId()
            val safeName = (profile?.displayName ?: auth.currentUser?.displayName ?: "Commander")
                .take(30).ifBlank { "Commander" }
            val elo = (profile?.elo ?: 1500).coerceIn(100, 5000)
            val uncertainty = (profile?.uncertainty ?: 250.0).coerceIn(10.0, 500.0)
            val mercList = mercenaries.distinct().take(Coordinate.BARRACKS_CLASS_COUNT).ifEmpty {
                GameState.DEFAULT_MERCENARIES
            }
            val initialGameState = GameState.createInitial(
                mercenaries = mercList,
                isTournamentMimicMode = tournamentMimic,
                frontierTidesEnabled = true
            )
            val fen = initialGameState.toSsFen()
            val snapshotJson = GameStateSerializer.toJsonString(initialGameState)
            val roomCode = generateRoomCode()
            val safeMatchTime = matchTimerSeconds.coerceAtLeast(0)
            val safeTurnTime = turnTimerSeconds.coerceAtLeast(0)

            val docData = mapOf(
                "roomCode" to roomCode,
                "publicMatch" to publicMatch,
                "hostUid" to uid,
                "hostName" to safeName,
                "hostElo" to elo,
                "hostUncertainty" to uncertainty,
                "guestUid" to "",
                "guestName" to "",
                "guestElo" to 0,
                "guestUncertainty" to 0.0,
                "whiteUid" to "",
                "blackUid" to "",
                "participantUids" to listOf(uid),
                "status" to "WAITING",
                "winnerUid" to "",
                "winnerFaction" to "",
                "statusMessage" to "Waiting for opponent to join room $roomCode...",
                "currentFen" to fen,
                "stateSnapshotJson" to snapshotJson,
                "mercenaries" to mercList.map { it.name },
                "tournamentMimic" to tournamentMimic,
                "frontierTidesEnabled" to true,
                "matchTimerSeconds" to safeMatchTime,
                "turnTimerSeconds" to safeTurnTime,
                "whiteTimeRemaining" to safeMatchTime,
                "blackTimeRemaining" to safeMatchTime,
                "activeFaction" to Faction.WHITE.name,
                "moveCount" to 0,
                "lastMoveSsn" to "",
                "lastMoveByUid" to "",
                "drawOfferedByUid" to "",
                "rematchOfferedByUid" to "",
                "rematchMatchId" to "",
                "eloRecordedUids" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
                "lastMoveAt" to FieldValue.serverTimestamp()
            )

            db.collection("online_matches").document(matchId).set(docData).await()
            val snap = db.collection("online_matches").document(matchId).get().await()
            val created = snap.toObject(OnlineMatch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: OnlineMatch(
                    id = matchId,
                    roomCode = roomCode,
                    publicMatch = publicMatch,
                    hostUid = uid,
                    hostName = safeName,
                    hostElo = elo,
                    hostUncertainty = uncertainty,
                    participantUids = listOf(uid),
                    status = "WAITING",
                    currentFen = fen,
                    stateSnapshotJson = snapshotJson,
                    mercenaries = mercList.map { it.name },
                    tournamentMimic = tournamentMimic,
                    frontierTidesEnabled = true,
                    matchTimerSeconds = safeMatchTime,
                    turnTimerSeconds = safeTurnTime,
                    whiteTimeRemaining = safeMatchTime,
                    blackTimeRemaining = safeMatchTime
                )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun findAndJoinQuickMatch(
        profile: UserProfile?,
        mercenaries: List<PieceType>,
        tournamentMimic: Boolean,
        matchTimerSeconds: Int,
        turnTimerSeconds: Int
    ): Result<OnlineMatch> = withContext(Dispatchers.IO) {
        try {
            val uid = requireUserId()
            val waitingSnap = db.collection("online_matches")
                .whereEqualTo("status", "WAITING")
                .whereEqualTo("publicMatch", true)
                .limit(15)
                .get()
                .await()

            val candidates = waitingSnap.documents
                .mapNotNull { it.toObject(OnlineMatch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .filter { it.hostUid != uid && it.guestUid.isBlank() }
                .sortedBy { kotlin.math.abs(it.hostElo - (profile?.elo ?: 1500)) }

            for (candidate in candidates) {
                val joinRes = joinMatchRoom(candidate.id, profile)
                if (joinRes.isSuccess) {
                    return@withContext joinRes
                }
            }

            // No compatible waiting match found -> create a public open room
            createMatchRoom(
                profile = profile,
                mercenaries = mercenaries,
                tournamentMimic = tournamentMimic,
                matchTimerSeconds = matchTimerSeconds,
                turnTimerSeconds = turnTimerSeconds,
                publicMatch = true
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "online_matches")
            Result.failure(e)
        }
    }

    suspend fun joinByRoomCode(roomCode: String, profile: UserProfile?): Result<OnlineMatch> = withContext(Dispatchers.IO) {
        val cleanCode = roomCode.trim().uppercase()
        if (cleanCode.length != 6) {
            return@withContext Result.failure(IllegalArgumentException("Enter a valid 6-character room code."))
        }
        try {
            val uid = requireUserId()
            val snap = db.collection("online_matches")
                .whereEqualTo("roomCode", cleanCode)
                .whereEqualTo("status", "WAITING")
                .limit(1)
                .get()
                .await()

            val doc = snap.documents.firstOrNull()
                ?: return@withContext Result.failure(IllegalStateException("No open room found for code $cleanCode."))
            val target = doc.toObject(OnlineMatch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return@withContext Result.failure(IllegalStateException("Room unavailable."))

            if (target.hostUid == uid) {
                return@withContext Result.success(target)
            }
            joinMatchRoom(target.id, profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "online_matches")
            Result.failure(e)
        }
    }

    suspend fun joinMatchRoom(matchId: String, profile: UserProfile?): Result<OnlineMatch> = withContext(Dispatchers.IO) {
        val path = "online_matches/$matchId"
        try {
            val uid = requireUserId()
            val safeName = (profile?.displayName ?: auth.currentUser?.displayName ?: "Commander")
                .take(30).ifBlank { "Commander" }
            val guestElo = (profile?.elo ?: 1500).coerceIn(100, 5000)
            val guestUncertainty = (profile?.uncertainty ?: 250.0).coerceIn(10.0, 500.0)

            val docRef = db.collection("online_matches").document(matchId)
            val updated = db.runTransaction { tx ->
                val snap = tx.get(docRef)
                val room = snap.toObject(OnlineMatch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: throw IllegalStateException("Match room no longer exists.")

                if (room.hostUid == uid) {
                    return@runTransaction room
                }
                if (room.status != "WAITING" || room.guestUid.isNotBlank()) {
                    throw IllegalStateException("This challenge was already accepted.")
                }

                // Rulebook priority: Lower Elo goes first (White); if equal, Host goes first (White).
                val guestPlaysWhite = guestElo < room.hostElo
                val whiteUid = if (guestPlaysWhite) uid else room.hostUid
                val blackUid = if (guestPlaysWhite) room.hostUid else uid
                val whiteName = if (guestPlaysWhite) safeName else room.hostName
                val blackName = if (guestPlaysWhite) room.hostName else safeName

                val updates = mapOf(
                    "guestUid" to uid,
                    "guestName" to safeName,
                    "guestElo" to guestElo,
                    "guestUncertainty" to guestUncertainty,
                    "whiteUid" to whiteUid,
                    "blackUid" to blackUid,
                    "participantUids" to listOf(room.hostUid, uid),
                    "status" to "ACTIVE",
                    "statusMessage" to "$whiteName (White) vs $blackName (Black) — White to move!",
                    "updatedAt" to FieldValue.serverTimestamp(),
                    "lastMoveAt" to FieldValue.serverTimestamp()
                )
                tx.update(docRef, updates)
                room.copy(
                    guestUid = uid,
                    guestName = safeName,
                    guestElo = guestElo,
                    guestUncertainty = guestUncertainty,
                    whiteUid = whiteUid,
                    blackUid = blackUid,
                    participantUids = listOf(room.hostUid, uid),
                    status = "ACTIVE",
                    statusMessage = "$whiteName (White) vs $blackName (Black) — White to move!"
                )
            }.await()

            Result.success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelWaitingRoom(matchId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val path = "online_matches/$matchId"
        try {
            requireUserId()
            db.collection("online_matches").document(matchId).update(
                mapOf(
                    "status" to "CANCELLED",
                    "statusMessage" to "Challenge cancelled by host.",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitMove(
        matchId: String,
        nextState: GameState,
        lastMoveSsn: String,
        whiteTimeRemaining: Int,
        blackTimeRemaining: Int
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val path = "online_matches/$matchId"
        try {
            val uid = requireUserId()
            val firestoreStatus = mapGameStatusToFirestoreStatus(nextState.status)
            val winnerUid = when {
                nextState.winner == Faction.WHITE -> db.collection("online_matches").document(matchId).get().await()
                    .getString("whiteUid").orEmpty()
                nextState.winner == Faction.BLACK -> db.collection("online_matches").document(matchId).get().await()
                    .getString("blackUid").orEmpty()
                else -> ""
            }
            val winnerFaction = when {
                nextState.winner != null -> nextState.winner.name
                nextState.isDraw -> "DRAW"
                else -> ""
            }
            val updates = mapOf(
                "status" to firestoreStatus,
                "winnerUid" to winnerUid,
                "winnerFaction" to winnerFaction,
                "statusMessage" to nextState.statusMessage.take(300),
                "currentFen" to nextState.toSsFen(),
                "stateSnapshotJson" to GameStateSerializer.toJsonString(nextState),
                "whiteTimeRemaining" to whiteTimeRemaining.coerceAtLeast(0),
                "blackTimeRemaining" to blackTimeRemaining.coerceAtLeast(0),
                "activeFaction" to nextState.activeFaction.name,
                "moveCount" to nextState.moveHistory.size,
                "lastMoveSsn" to lastMoveSsn.take(64),
                "lastMoveByUid" to uid,
                "drawOfferedByUid" to "",
                "updatedAt" to FieldValue.serverTimestamp(),
                "lastMoveAt" to FieldValue.serverTimestamp()
            )
            db.collection("online_matches").document(matchId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitMoveWithRoom(
        match: OnlineMatch,
        nextState: GameState,
        lastMoveSsn: String,
        whiteTimeRemaining: Int,
        blackTimeRemaining: Int
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val path = "online_matches/${match.id}"
        try {
            val uid = requireUserId()
            val firestoreStatus = mapGameStatusToFirestoreStatus(nextState.status)
            val winnerUid = when (nextState.winner) {
                Faction.WHITE -> match.whiteUid
                Faction.BLACK -> match.blackUid
                null -> ""
            }
            val winnerFaction = when {
                nextState.winner != null -> nextState.winner.name
                nextState.isDraw -> "DRAW"
                else -> ""
            }
            val updates = mapOf(
                "status" to firestoreStatus,
                "winnerUid" to winnerUid,
                "winnerFaction" to winnerFaction,
                "statusMessage" to nextState.statusMessage.take(300),
                "currentFen" to nextState.toSsFen(),
                "stateSnapshotJson" to GameStateSerializer.toJsonString(nextState),
                "whiteTimeRemaining" to whiteTimeRemaining.coerceAtLeast(0),
                "blackTimeRemaining" to blackTimeRemaining.coerceAtLeast(0),
                "activeFaction" to nextState.activeFaction.name,
                "moveCount" to nextState.moveHistory.size,
                "lastMoveSsn" to lastMoveSsn.take(64),
                "lastMoveByUid" to uid,
                "drawOfferedByUid" to "",
                "updatedAt" to FieldValue.serverTimestamp(),
                "lastMoveAt" to FieldValue.serverTimestamp()
            )
            db.collection("online_matches").document(match.id).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun offerDraw(matchId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val path = "online_matches/$matchId"
        try {
            val uid = requireUserId()
            db.collection("online_matches").document(matchId).update(
                mapOf(
                    "drawOfferedByUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun declineDraw(matchId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val path = "online_matches/$matchId"
        try {
            requireUserId()
            db.collection("online_matches").document(matchId).update(
                mapOf(
                    "drawOfferedByUid" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun acceptDraw(match: OnlineMatch, currentState: GameState): Result<Unit> = withContext(Dispatchers.IO) {
        val path = "online_matches/${match.id}"
        try {
            requireUserId()
            val drawState = currentState.copy(
                status = GameStatus.STALEMATE,
                winner = null,
                statusMessage = "Draw agreed by mutual consent."
            )
            db.collection("online_matches").document(match.id).update(
                mapOf(
                    "status" to "STALEMATE",
                    "winnerUid" to "",
                    "winnerFaction" to "DRAW",
                    "statusMessage" to drawState.statusMessage,
                    "currentFen" to drawState.toSsFen(),
                    "stateSnapshotJson" to GameStateSerializer.toJsonString(drawState),
                    "drawOfferedByUid" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun resignMatch(match: OnlineMatch, currentState: GameState): Result<Unit> = withContext(Dispatchers.IO) {
        val path = "online_matches/${match.id}"
        try {
            val uid = requireUserId()
            val myFaction = match.getPlayerFaction(uid) ?: currentState.activeFaction
            val winnerFaction = myFaction.opponent
            val winnerUid = if (winnerFaction == Faction.WHITE) match.whiteUid else match.blackUid
            val myName = if (uid == match.hostUid) match.hostName else match.guestName
            val msg = "$myName (${myFaction.displayName}) resigned. ${winnerFaction.displayName} wins!"
            val resignedState = currentState.copy(
                status = GameStatus.RESIGNATION,
                winner = winnerFaction,
                statusMessage = msg
            )
            db.collection("online_matches").document(match.id).update(
                mapOf(
                    "status" to "RESIGNATION",
                    "winnerUid" to winnerUid,
                    "winnerFaction" to winnerFaction.name,
                    "statusMessage" to msg.take(300),
                    "currentFen" to resignedState.toSsFen(),
                    "stateSnapshotJson" to GameStateSerializer.toJsonString(resignedState),
                    "drawOfferedByUid" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun declareTimeout(
        match: OnlineMatch,
        currentState: GameState,
        flaggedFaction: Faction,
        message: String,
        whiteTimeRemaining: Int,
        blackTimeRemaining: Int
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val path = "online_matches/${match.id}"
        try {
            requireUserId()
            val winnerFaction = flaggedFaction.opponent
            val winnerUid = if (winnerFaction == Faction.WHITE) match.whiteUid else match.blackUid
            val timeoutState = currentState.copy(
                status = GameStatus.CHECKMATE,
                winner = winnerFaction,
                statusMessage = message
            )
            db.collection("online_matches").document(match.id).update(
                mapOf(
                    "status" to "TIMEOUT",
                    "winnerUid" to winnerUid,
                    "winnerFaction" to winnerFaction.name,
                    "statusMessage" to message.take(300),
                    "currentFen" to timeoutState.toSsFen(),
                    "stateSnapshotJson" to GameStateSerializer.toJsonString(timeoutState),
                    "whiteTimeRemaining" to whiteTimeRemaining.coerceAtLeast(0),
                    "blackTimeRemaining" to blackTimeRemaining.coerceAtLeast(0),
                    "drawOfferedByUid" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markEloRecorded(matchId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val path = "online_matches/$matchId"
        try {
            val uid = requireUserId()
            db.collection("online_matches").document(matchId).update(
                mapOf(
                    "eloRecordedUids" to FieldValue.arrayUnion(uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun offerRematch(matchId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val path = "online_matches/$matchId"
        try {
            val uid = requireUserId()
            db.collection("online_matches").document(matchId).update(
                mapOf(
                    "rematchOfferedByUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun acceptRematchAndCreateRoom(
        previousMatch: OnlineMatch,
        myProfile: UserProfile?
    ): Result<OnlineMatch> = withContext(Dispatchers.IO) {
        try {
            val uid = requireUserId()
            val mercs = previousMatch.mercenaries.mapNotNull { name ->
                PieceType.entries.find { it.name == name }
            }.distinct().take(Coordinate.BARRACKS_CLASS_COUNT).ifEmpty {
                GameState.DEFAULT_MERCENARIES
            }
            val newRoomRes = createMatchRoom(
                profile = myProfile,
                mercenaries = mercs,
                tournamentMimic = previousMatch.tournamentMimic,
                matchTimerSeconds = previousMatch.matchTimerSeconds,
                turnTimerSeconds = previousMatch.turnTimerSeconds,
                publicMatch = false
            )
            val newRoom = newRoomRes.getOrElse { return@withContext Result.failure(it) }
            db.collection("online_matches").document(previousMatch.id).update(
                mapOf(
                    "rematchMatchId" to newRoom.id,
                    "rematchOfferedByUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(newRoom)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "online_matches/${previousMatch.id}")
            Result.failure(e)
        }
    }

    private fun mapGameStatusToFirestoreStatus(status: GameStatus): String = when (status) {
        GameStatus.IN_PROGRESS, GameStatus.CHECK -> "ACTIVE"
        GameStatus.CHECKMATE -> "CHECKMATE"
        GameStatus.IMMOBILIZATION_VICTORY -> "IMMOBILIZATION_VICTORY"
        GameStatus.STALEMATE -> "STALEMATE"
        GameStatus.RESIGNATION -> "RESIGNATION"
        GameStatus.DRAW_REPETITION -> "DRAW_REPETITION"
        GameStatus.DRAW_FIFTY_MOVES -> "DRAW_FIFTY_MOVES"
        GameStatus.DRAW_EIGHTY_MOVES -> "DRAW_EIGHTY_MOVES"
        GameStatus.DRAW_INSUFFICIENT_MATERIAL -> "DRAW_INSUFFICIENT_MATERIAL"
    }
}
