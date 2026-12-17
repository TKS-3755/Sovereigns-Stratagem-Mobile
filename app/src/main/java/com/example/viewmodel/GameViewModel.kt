package com.example.viewmodel

import android.app.Activity
import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.SoundManager
import com.example.data.MatchRecord
import com.example.data.MatchRepository
import com.example.data.SovereignDatabase
import com.example.engine.AiMoveResult
import com.example.engine.CloudBrainStats
import com.example.engine.FirebaseMctsService
import com.example.engine.RulesEngine
import com.example.engine.SovereignAI
import com.example.firestore.AuthHelper
import com.example.firestore.FirestoreMatchEntry
import com.example.firestore.OnlineMatch
import com.example.firestore.OnlineMatchRepository
import com.example.firestore.UserProfile
import com.example.firestore.UserRatingRepository
import com.example.model.*
import com.example.ui.theme.AppTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AppScreen {
    MAIN_MENU,
    ONLINE_LOBBY,
    IN_GAME,
    CODEX,
    MATCH_HISTORY
}

enum class GameMode(val displayName: String) {
    VS_AI("Play Vs. AI"),
    ONLINE("Play Online"),
    PASS_AND_PLAY("Pass & Play")
}

enum class MatchTimer(val seconds: Int?, val displayName: String) {
    CASUAL(null, "Casual (No Clock)"),
    RAPID_5(300, "5 Min Rapid"),
    BLITZ_10(600, "10 Min Blitz"),
    STANDARD_15(900, "15 Min Standard")
}

enum class TurnTimer(val seconds: Int?, val displayName: String, val shortLabel: String) {
    OFF(null, "Unlimited", "Off"),
    SEC_15(15, "15s (Bullet)", "15s"),
    SEC_30(30, "30s (Blitz)", "30s"),
    SEC_45(45, "45s (Rapid)", "45s"),
    SEC_60(60, "60s (Standard)", "60s")
}

data class GameUiState(
    val gameState: GameState = GameState.createInitial(),
    val currentScreen: AppScreen = AppScreen.MAIN_MENU,
    val gameMode: GameMode = GameMode.VS_AI,
    val humanFaction: Faction = Faction.WHITE,
    val isAiThinking: Boolean = false,
    val lastAiCommentary: String? = null,
    val lastAiResult: AiMoveResult? = null,
    val brainStats: CloudBrainStats = CloudBrainStats(),
    val selectedCoord: Coordinate? = null,
    val validMovesForSelected: List<Move> = emptyList(),
    val selectedDraftType: PieceType? = null,
    val validDropCoords: List<Coordinate> = emptyList(),
    val isBoardFlipped: Boolean = false,
    val autoFlipOnTurn: Boolean = false,
    val isSoundMuted: Boolean = false,
    val showBarracksSetup: Boolean = false,
    val showSaveLoadDialog: Boolean = false,
    val showEndDialog: Boolean = false,
    val matchTimerSetting: MatchTimer = MatchTimer.CASUAL,
    val turnTimerSetting: TurnTimer = TurnTimer.SEC_30,
    val whiteTimeRemaining: Int? = null,
    val blackTimeRemaining: Int? = null,
    val turnTimeRemaining: Int? = 30,
    val appTheme: AppTheme = AppTheme.CLASSIC_BENTO,
    val selectedBattalion: BattalionPreset = BattalionPreset.STANDARD_TOURNAMENT,
    val isTournamentMimicMode: Boolean = true,
    val activeMercenaries: List<PieceType> = GameState.DEFAULT_MERCENARIES,
    val sapperPlantMode: Boolean = false,
    val commanderTargetCoord: Coordinate? = null,
    val codexTargetType: PieceType? = null,
    val showAlmightyTransformDialog: Boolean = false,
    val availableAlmightyTransforms: List<PieceType?> = emptyList(),
    val showMercenaryRoster: Boolean = false,
    val mercenaryRosterInitialType: PieceType? = null,
    val selectedDetailMercenary: PieceType? = null,
    val undoStack: List<GameState> = emptyList(),
    val currentUserProfile: UserProfile? = null,
    val isOnlineUser: Boolean = false,
    val onlineEloDelta: Int? = null,
    val isSyncingElo: Boolean = false,
    val showSurrenderConfirmation: Boolean = false,
    val onlineMatch: OnlineMatch? = null,
    val openOnlineMatches: List<OnlineMatch> = emptyList(),
    val myOnlineMatches: List<OnlineMatch> = emptyList(),
    val cloudMatchHistory: List<FirestoreMatchEntry> = emptyList(),
    val isOnlineBusy: Boolean = false,
    val onlineErrorMessage: String? = null,
    val recordedOnlineMatchIds: Set<String> = emptySet(),
    val onlineMctsRecordedMatchIds: Set<String> = emptySet()
) {
    val isLocalPlayersTurn: Boolean
        get() = when (gameMode) {
            GameMode.PASS_AND_PLAY -> true
            GameMode.VS_AI -> gameState.activeFaction == humanFaction && !isAiThinking
            GameMode.ONLINE -> onlineMatch?.isActive == true && gameState.activeFaction == humanFaction
        }

    val canDraftNow: Boolean
        get() = currentScreen == AppScreen.IN_GAME &&
            (gameState.status == GameStatus.IN_PROGRESS || gameState.status == GameStatus.CHECK) &&
            isLocalPlayersTurn &&
            gameState.pendingBonusMoveCoord == null &&
            gameState.getSeals(gameState.activeFaction) > 0

    val draftBlockedReason: String?
        get() {
            if (currentScreen != AppScreen.IN_GAME) return null
            if (gameState.isGameOver) return "Match Finished — Browse Only"
            if (gameMode == GameMode.ONLINE && onlineMatch?.isWaiting == true) {
                return "Waiting for Opponent — Browse Only"
            }
            if (!isLocalPlayersTurn) {
                return if (gameMode == GameMode.VS_AI) {
                    "AI Thinking — Browse Only"
                } else {
                    "Opponent's Turn — Browse Only"
                }
            }
            if (gameState.pendingBonusMoveCoord != null) {
                return "Resolve Mystic Bonus Move First"
            }
            if (gameState.getSeals(gameState.activeFaction) <= 0) {
                return "No Draft Seals Remaining (0/${Coordinate.MAX_SEALS})"
            }
            return null
        }
}

class GameViewModel(application: Application) : AndroidViewModel(application) {

    private val database = SovereignDatabase.getInstance(application)
    private val repository = MatchRepository(database.matchDao())
    val firebaseMctsService = FirebaseMctsService(application, database.mctsDao())
    val userRatingRepository = UserRatingRepository(application)
    val onlineMatchRepository = OnlineMatchRepository(application)

    val savedGames: StateFlow<List<MatchRecord>>
    val completedMatches: StateFlow<List<MatchRecord>>

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private var timerJob: Job? = null
    private var aiTurnJob: Job? = null
    private var userProfileJob: Job? = null
    private var cloudMatchesJob: Job? = null
    private var openMatchesJob: Job? = null
    private var myMatchesJob: Job? = null
    private var activeOnlineMatchJob: Job? = null

    private val matchTrajectory = mutableListOf<Pair<GameState, Move>>()

    init {
        savedGames = repository.savedGames.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        completedMatches = repository.completedMatches.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        viewModelScope.launch {
            firebaseMctsService.brainStats.collect { stats ->
                _uiState.value = _uiState.value.copy(brainStats = stats)
            }
        }

        viewModelScope.launch {
            AuthHelper.authStateFlow().collect { user ->
                userProfileJob?.cancel()
                cloudMatchesJob?.cancel()
                myMatchesJob?.cancel()
                if (user != null) {
                    _uiState.value = _uiState.value.copy(isOnlineUser = true)
                    userRatingRepository.ensureProfile(user.uid, user.displayName)
                    userProfileJob = viewModelScope.launch {
                        userRatingRepository.observeProfile(user.uid).collect { profile ->
                            _uiState.value = _uiState.value.copy(currentUserProfile = profile)
                        }
                    }
                    cloudMatchesJob = viewModelScope.launch {
                        userRatingRepository.observeUserMatches(user.uid).collect { entries ->
                            _uiState.value = _uiState.value.copy(cloudMatchHistory = entries)
                        }
                    }
                    startMyMatchesObserver(user.uid)
                    firebaseMctsService.syncManager.onSignedIn()
                    if (_uiState.value.currentScreen == AppScreen.ONLINE_LOBBY) {
                        startOpenLobbyObserver()
                    }
                } else {
                    stopOpenLobbyObserver()
                    activeOnlineMatchJob?.cancel()
                    _uiState.value = _uiState.value.copy(
                        isOnlineUser = false,
                        currentUserProfile = null,
                        openOnlineMatches = emptyList(),
                        myOnlineMatches = emptyList(),
                        cloudMatchHistory = emptyList(),
                        onlineMatch = null,
                        recordedOnlineMatchIds = emptySet()
                    )
                }
            }
        }

        AuthHelper.attemptAutoSignIn(application)
    }

    // -------------------------------------------------------------------------
    // Offline & Local Match Start
    // -------------------------------------------------------------------------

    fun startNewGame(
        gameMode: GameMode = _uiState.value.gameMode,
        humanFaction: Faction = _uiState.value.humanFaction,
        mercenaries: List<PieceType> = _uiState.value.activeMercenaries,
        timerSetting: MatchTimer = _uiState.value.matchTimerSetting,
        turnTimer: TurnTimer = _uiState.value.turnTimerSetting,
        autoFlip: Boolean = _uiState.value.autoFlipOnTurn,
        tournamentMimicMode: Boolean = _uiState.value.isTournamentMimicMode
    ) {
        if (gameMode == GameMode.ONLINE) {
            openOnlineLobby()
            return
        }
        timerJob?.cancel()
        aiTurnJob?.cancel()
        activeOnlineMatchJob?.cancel()
        matchTrajectory.clear()

        val initial = GameState.createInitial(
            mercenaries = mercenaries,
            isTournamentMimicMode = tournamentMimicMode
        )

        val flipBoard = (gameMode == GameMode.VS_AI && humanFaction == Faction.BLACK)

        _uiState.value = _uiState.value.copy(
            gameState = initial,
            currentScreen = AppScreen.IN_GAME,
            gameMode = gameMode,
            humanFaction = humanFaction,
            isAiThinking = false,
            lastAiCommentary = null,
            lastAiResult = null,
            selectedCoord = null,
            validMovesForSelected = emptyList(),
            selectedDraftType = null,
            validDropCoords = emptyList(),
            sapperPlantMode = false,
            commanderTargetCoord = null,
            activeMercenaries = mercenaries,
            isTournamentMimicMode = tournamentMimicMode,
            matchTimerSetting = timerSetting,
            turnTimerSetting = turnTimer,
            autoFlipOnTurn = if (gameMode == GameMode.PASS_AND_PLAY) autoFlip else false,
            isBoardFlipped = flipBoard,
            whiteTimeRemaining = timerSetting.seconds,
            blackTimeRemaining = timerSetting.seconds,
            turnTimeRemaining = turnTimer.seconds,
            showEndDialog = false,
            undoStack = emptyList(),
            onlineEloDelta = null,
            showSurrenderConfirmation = false,
            onlineMatch = null,
            onlineErrorMessage = null
        )

        startTimerIfNeeded()
        triggerAiTurnIfNeeded()
    }

    fun setTurnTimer(turnTimer: TurnTimer) {
        if (_uiState.value.gameMode == GameMode.ONLINE) return
        _uiState.value = _uiState.value.copy(
            turnTimerSetting = turnTimer,
            turnTimeRemaining = turnTimer.seconds
        )
        startTimerIfNeeded()
    }

    fun navigateTo(screen: AppScreen, codexType: PieceType? = null) {
        if (screen == AppScreen.ONLINE_LOBBY) {
            openOnlineLobby()
            return
        }
        if (screen != AppScreen.ONLINE_LOBBY) {
            stopOpenLobbyObserver()
        }
        if (screen == AppScreen.MAIN_MENU && _uiState.value.gameMode == GameMode.ONLINE) {
            timerJob?.cancel()
            activeOnlineMatchJob?.cancel()
        }
        _uiState.value = _uiState.value.copy(
            currentScreen = screen,
            codexTargetType = codexType
        )
    }

    // -------------------------------------------------------------------------
    // Online Arena (Chess.com-style Firestore Multiplayer)
    // -------------------------------------------------------------------------

    fun openOnlineLobby() {
        stopOpenLobbyObserver()
        _uiState.value = _uiState.value.copy(
            currentScreen = AppScreen.ONLINE_LOBBY,
            onlineErrorMessage = null
        )
        val uid = Firebase.auth.currentUser?.uid
        if (uid != null) {
            startOpenLobbyObserver()
            if (myMatchesJob?.isActive != true) {
                startMyMatchesObserver(uid)
            }
        }
    }

    private fun startOpenLobbyObserver() {
        openMatchesJob?.cancel()
        openMatchesJob = viewModelScope.launch {
            onlineMatchRepository.observeOpenPublicMatches().collect { openRooms ->
                _uiState.value = _uiState.value.copy(openOnlineMatches = openRooms)
            }
        }
    }

    private fun startMyMatchesObserver(uid: String) {
        myMatchesJob?.cancel()
        myMatchesJob = viewModelScope.launch {
            onlineMatchRepository.observeMyMatches(uid).collect { myRooms ->
                _uiState.value = _uiState.value.copy(myOnlineMatches = myRooms)
                myRooms.forEach { room ->
                    if (room.isTerminal &&
                        !room.eloRecordedUids.contains(uid) &&
                        !_uiState.value.recordedOnlineMatchIds.contains(room.id)
                    ) {
                        archiveTerminalOnlineMatchIfNeeded(
                            match = room,
                            uid = uid,
                            parsedState = null,
                            updateActiveMatchUi = (_uiState.value.onlineMatch?.id == room.id)
                        )
                    }
                }
            }
        }
    }

    private fun stopOpenLobbyObserver() {
        openMatchesJob?.cancel()
    }

    fun clearOnlineError() {
        _uiState.value = _uiState.value.copy(onlineErrorMessage = null)
    }

    fun quickPlayOnline(
        matchTimer: MatchTimer = _uiState.value.matchTimerSetting,
        turnTimer: TurnTimer = _uiState.value.turnTimerSetting,
        mercenaries: List<PieceType> = _uiState.value.activeMercenaries,
        tournamentMimic: Boolean = _uiState.value.isTournamentMimicMode
    ) {
        if (Firebase.auth.currentUser == null) {
            _uiState.value = _uiState.value.copy(onlineErrorMessage = "Sign in with Google first to play Online.")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isOnlineBusy = true, onlineErrorMessage = null)
            val res = onlineMatchRepository.findAndJoinQuickMatch(
                profile = _uiState.value.currentUserProfile,
                mercenaries = mercenaries,
                tournamentMimic = tournamentMimic,
                matchTimerSeconds = matchTimer.seconds ?: 0,
                turnTimerSeconds = turnTimer.seconds ?: 0
            )
            _uiState.value = _uiState.value.copy(isOnlineBusy = false)
            res.onSuccess { match -> enterOnlineMatchRoom(match) }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(
                        onlineErrorMessage = err.localizedMessage ?: "Unable to join matchmaking."
                    )
                }
        }
    }

    fun createOnlineChallenge(
        matchTimer: MatchTimer,
        turnTimer: TurnTimer,
        mercenaries: List<PieceType>,
        tournamentMimic: Boolean,
        publicMatch: Boolean
    ) {
        if (Firebase.auth.currentUser == null) {
            _uiState.value = _uiState.value.copy(onlineErrorMessage = "Sign in with Google first to host a match.")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isOnlineBusy = true, onlineErrorMessage = null)
            val res = onlineMatchRepository.createMatchRoom(
                profile = _uiState.value.currentUserProfile,
                mercenaries = mercenaries,
                tournamentMimic = tournamentMimic,
                matchTimerSeconds = matchTimer.seconds ?: 0,
                turnTimerSeconds = turnTimer.seconds ?: 0,
                publicMatch = publicMatch
            )
            _uiState.value = _uiState.value.copy(isOnlineBusy = false)
            res.onSuccess { match -> enterOnlineMatchRoom(match) }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(
                        onlineErrorMessage = err.localizedMessage ?: "Unable to create challenge."
                    )
                }
        }
    }

    fun joinOnlineChallengeById(matchId: String) {
        if (Firebase.auth.currentUser == null) {
            _uiState.value = _uiState.value.copy(onlineErrorMessage = "Sign in with Google first to join a match.")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isOnlineBusy = true, onlineErrorMessage = null)
            val res = onlineMatchRepository.joinMatchRoom(matchId, _uiState.value.currentUserProfile)
            _uiState.value = _uiState.value.copy(isOnlineBusy = false)
            res.onSuccess { match -> enterOnlineMatchRoom(match) }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(
                        onlineErrorMessage = err.localizedMessage ?: "Could not join challenge."
                    )
                }
        }
    }

    fun joinOnlineChallengeByCode(roomCode: String) {
        if (Firebase.auth.currentUser == null) {
            _uiState.value = _uiState.value.copy(onlineErrorMessage = "Sign in with Google first to join by code.")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isOnlineBusy = true, onlineErrorMessage = null)
            val res = onlineMatchRepository.joinByRoomCode(roomCode, _uiState.value.currentUserProfile)
            _uiState.value = _uiState.value.copy(isOnlineBusy = false)
            res.onSuccess { match -> enterOnlineMatchRoom(match) }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(
                        onlineErrorMessage = err.localizedMessage ?: "Room code not found."
                    )
                }
        }
    }

    fun resumeOnlineMatch(match: OnlineMatch) {
        enterOnlineMatchRoom(match)
    }

    fun cancelCurrentWaitingRoom() {
        val match = _uiState.value.onlineMatch ?: return
        val uid = Firebase.auth.currentUser?.uid ?: return
        if (!match.isWaiting || match.hostUid != uid) {
            openOnlineLobby()
            return
        }
        viewModelScope.launch {
            onlineMatchRepository.cancelWaitingRoom(match.id)
            timerJob?.cancel()
            activeOnlineMatchJob?.cancel()
            _uiState.value = _uiState.value.copy(onlineMatch = null)
            openOnlineLobby()
        }
    }

    fun cancelWaitingRoomById(matchId: String) {
        viewModelScope.launch {
            onlineMatchRepository.cancelWaitingRoom(matchId)
        }
    }

    private fun enterOnlineMatchRoom(match: OnlineMatch) {
        timerJob?.cancel()
        aiTurnJob?.cancel()
        activeOnlineMatchJob?.cancel()
        stopOpenLobbyObserver()
        matchTrajectory.clear()

        val uid = Firebase.auth.currentUser?.uid
        val parsedState = GameStateSerializer.fromJsonString(match.stateSnapshotJson)
            ?: GameState.fromSsFen(match.currentFen)
        val myFaction = match.getPlayerFaction(uid) ?: Faction.WHITE
        val matchTimer = MatchTimer.entries.find { (it.seconds ?: 0) == match.matchTimerSeconds } ?: MatchTimer.CASUAL
        val turnTimer = TurnTimer.entries.find { (it.seconds ?: 0) == match.turnTimerSeconds } ?: TurnTimer.OFF
        val mercs = match.mercenaries.mapNotNull { name -> PieceType.entries.find { it.name == name } }
            .ifEmpty { parsedState.activeMercenaries }

        _uiState.value = _uiState.value.copy(
            gameState = parsedState,
            currentScreen = AppScreen.IN_GAME,
            gameMode = GameMode.ONLINE,
            humanFaction = myFaction,
            isAiThinking = false,
            lastAiCommentary = null,
            lastAiResult = null,
            selectedCoord = null,
            validMovesForSelected = emptyList(),
            selectedDraftType = null,
            validDropCoords = emptyList(),
            sapperPlantMode = false,
            commanderTargetCoord = null,
            activeMercenaries = mercs,
            isTournamentMimicMode = match.tournamentMimic,
            matchTimerSetting = matchTimer,
            turnTimerSetting = turnTimer,
            autoFlipOnTurn = false,
            isBoardFlipped = myFaction == Faction.BLACK,
            whiteTimeRemaining = if (match.matchTimerSeconds > 0) match.whiteTimeRemaining else null,
            blackTimeRemaining = if (match.matchTimerSeconds > 0) match.blackTimeRemaining else null,
            turnTimeRemaining = if (match.turnTimerSeconds > 0) match.turnTimerSeconds else null,
            showEndDialog = match.isTerminal,
            undoStack = emptyList(),
            onlineEloDelta = null,
            showSurrenderConfirmation = false,
            onlineMatch = match,
            onlineErrorMessage = null
        )

        if (match.isActive) {
            startTimerIfNeeded()
        }

        activeOnlineMatchJob = viewModelScope.launch {
            onlineMatchRepository.observeMatch(match.id).collect { updated ->
                if (updated != null) {
                    onOnlineMatchSnapshot(updated)
                }
            }
        }
    }

    private fun onOnlineMatchSnapshot(match: OnlineMatch) {
        val currentUi = _uiState.value
        if (currentUi.gameMode != GameMode.ONLINE) return
        val uid = Firebase.auth.currentUser?.uid ?: return

        if (match.status == "CANCELLED") {
            timerJob?.cancel()
            activeOnlineMatchJob?.cancel()
            _uiState.value = currentUi.copy(
                onlineMatch = null,
                onlineErrorMessage = "This challenge was cancelled."
            )
            openOnlineLobby()
            return
        }

        // Auto-follow rematch if opponent accepted and created linked room
        if (match.rematchMatchId.isNotBlank() && match.rematchMatchId != match.id) {
            joinOnlineChallengeById(match.rematchMatchId)
            return
        }

        val prevMatch = currentUi.onlineMatch
        val wasWaiting = prevMatch?.isWaiting == true
        val prevMoveCount = prevMatch?.moveCount ?: currentUi.gameState.moveHistory.size
        val parsedState = GameStateSerializer.fromJsonString(match.stateSnapshotJson)
            ?: GameState.fromSsFen(match.currentFen)
        val myFaction = match.getPlayerFaction(uid) ?: currentUi.humanFaction

        val newMoveArrived = match.moveCount > prevMoveCount
        val moveByOpponent = newMoveArrived && match.lastMoveByUid != uid
        if (moveByOpponent) {
            val latestMove = parsedState.moveHistory.lastOrNull()
            if (latestMove != null) {
                playAudioForMove(latestMove, currentUi.gameState, parsedState)
            } else {
                SoundManager.playTurnTransition()
            }
        } else if (wasWaiting && match.isActive) {
            SoundManager.playTurnTransition()
        }

        val bonusCoord = parsedState.pendingBonusMoveCoord
        val myTurn = match.isActive && parsedState.activeFaction == myFaction
        val autoSelected = if (moveByOpponent && myTurn && bonusCoord != null) bonusCoord else if (moveByOpponent) null else currentUi.selectedCoord
        val autoValid = if (moveByOpponent && autoSelected != null) RulesEngine.getLegalMovesForPiece(parsedState, autoSelected) else if (moveByOpponent) emptyList() else currentUi.validMovesForSelected

        val keepLocalClocks = !moveByOpponent && !wasWaiting && prevMatch?.isActive == true
        val nextWhiteClock = if (match.matchTimerSeconds > 0) {
            if (keepLocalClocks) currentUi.whiteTimeRemaining ?: match.whiteTimeRemaining else match.whiteTimeRemaining
        } else null
        val nextBlackClock = if (match.matchTimerSeconds > 0) {
            if (keepLocalClocks) currentUi.blackTimeRemaining ?: match.blackTimeRemaining else match.blackTimeRemaining
        } else null
        val nextTurnClock = if (match.turnTimerSeconds > 0) {
            if (newMoveArrived || wasWaiting) match.turnTimerSeconds else currentUi.turnTimeRemaining ?: match.turnTimerSeconds
        } else null

        _uiState.value = currentUi.copy(
            onlineMatch = match,
            gameState = parsedState,
            humanFaction = myFaction,
            isBoardFlipped = if (wasWaiting && match.isActive) (myFaction == Faction.BLACK) else currentUi.isBoardFlipped,
            selectedCoord = autoSelected,
            validMovesForSelected = autoValid,
            selectedDraftType = if (moveByOpponent) null else currentUi.selectedDraftType,
            validDropCoords = if (moveByOpponent) emptyList() else currentUi.validDropCoords,
            sapperPlantMode = if (moveByOpponent) false else currentUi.sapperPlantMode,
            commanderTargetCoord = if (moveByOpponent) null else currentUi.commanderTargetCoord,
            whiteTimeRemaining = nextWhiteClock,
            blackTimeRemaining = nextBlackClock,
            turnTimeRemaining = nextTurnClock,
            showEndDialog = match.isTerminal
        )

        if (wasWaiting && match.isActive) {
            startTimerIfNeeded()
        }

        if (match.isTerminal) {
            timerJob?.cancel()
            if (!currentUi.onlineMctsRecordedMatchIds.contains(match.id) && matchTrajectory.isNotEmpty()) {
                _uiState.value = _uiState.value.copy(
                    onlineMctsRecordedMatchIds = _uiState.value.onlineMctsRecordedMatchIds + match.id
                )
                firebaseMctsService.recordMatchTrajectory(
                    trajectory = matchTrajectory.toList(),
                    winner = parsedState.winner,
                    isDraw = parsedState.isDraw
                )
            }

            archiveTerminalOnlineMatchIfNeeded(
                match = match,
                uid = uid,
                parsedState = parsedState,
                updateActiveMatchUi = true
            )
        }
    }

    private fun archiveTerminalOnlineMatchIfNeeded(
        match: OnlineMatch,
        uid: String,
        parsedState: GameState? = null,
        updateActiveMatchUi: Boolean = false
    ) {
        if (!match.isTerminal) return
        if (match.eloRecordedUids.contains(uid) || _uiState.value.recordedOnlineMatchIds.contains(match.id)) {
            return
        }
        val stateObj = parsedState
            ?: GameStateSerializer.fromJsonString(match.stateSnapshotJson)
            ?: GameState.fromSsFen(match.currentFen)
        val myFaction = match.getPlayerFaction(uid) ?: stateObj.activeFaction
        val isDraw = match.winnerFaction == "DRAW" || stateObj.isDraw
        val isWin = !isDraw && (match.winnerUid == uid || match.winnerFaction == myFaction.name)
        val oppUid = match.getOpponentUid(uid)
        val oppName = match.getOpponentName(uid)
        val oppElo = match.getOpponentElo(uid)
        val oppUnc = match.getOpponentUncertainty(uid)
        val displayName = Firebase.auth.currentUser?.displayName
        val movesCount = maxOf(match.moveCount, stateObj.moveHistory.size)
        val title = "Online vs $oppName #${match.roomCode}"
        val statusSummary = match.statusMessage.ifBlank { stateObj.statusMessage }
        val fen = match.currentFen.ifBlank { stateObj.toSsFen() }
        val ssn = formatSsnHistory(stateObj)
        val mercs = match.mercenaries.takeIf { it.isNotEmpty() }?.joinToString(",")
            ?: formatMercenaries(stateObj)
        val snapshotJson = match.stateSnapshotJson.ifBlank { GameStateSerializer.toJsonString(stateObj) }

        _uiState.value = _uiState.value.copy(
            recordedOnlineMatchIds = _uiState.value.recordedOnlineMatchIds + match.id,
            isSyncingElo = if (updateActiveMatchUi) true else _uiState.value.isSyncingElo
        )

        viewModelScope.launch {
            val outcomeRes = if (match.status == "RESIGNATION" && !isWin) {
                userRatingRepository.recordSurrender(
                    userId = uid,
                    displayName = displayName,
                    userFaction = myFaction.name,
                    movesCount = movesCount,
                    modeName = "ONLINE",
                    opponentElo = oppElo,
                    opponentUncertainty = oppUnc,
                    onlineMatchId = match.id,
                    roomCode = match.roomCode,
                    opponentUid = oppUid,
                    opponentName = oppName,
                    title = title,
                    status = statusSummary,
                    currentFen = fen,
                    ssnHistory = ssn,
                    activeMercenaries = mercs,
                    stateSnapshotJson = snapshotJson
                )
            } else {
                userRatingRepository.recordMatchOutcome(
                    userId = uid,
                    displayName = displayName,
                    isWin = isWin,
                    isDraw = isDraw,
                    userFaction = myFaction.name,
                    movesCount = movesCount,
                    modeName = "ONLINE",
                    opponentElo = oppElo,
                    opponentUncertainty = oppUnc,
                    onlineMatchId = match.id,
                    roomCode = match.roomCode,
                    opponentUid = oppUid,
                    opponentName = oppName,
                    title = title,
                    status = statusSummary,
                    currentFen = fen,
                    ssnHistory = ssn,
                    activeMercenaries = mercs,
                    stateSnapshotJson = snapshotJson
                )
            }
            outcomeRes.onSuccess { (delta, newElo) ->
                if (updateActiveMatchUi) {
                    _uiState.value = _uiState.value.copy(
                        onlineEloDelta = delta,
                        isSyncingElo = false,
                        currentUserProfile = _uiState.value.currentUserProfile?.copy(elo = newElo)
                    )
                }
            }.onFailure { err ->
                if (updateActiveMatchUi) {
                    _uiState.value = _uiState.value.copy(
                        isSyncingElo = false,
                        onlineErrorMessage = err.localizedMessage ?: "Failed to save match to Cloud Firestore."
                    )
                }
            }
            onlineMatchRepository.markEloRecorded(match.id)
            if (updateActiveMatchUi) {
                repository.archiveCompletedMatch(stateObj, title)
            }
        }
    }

    private fun formatSsnHistory(state: GameState): String =
        state.moveHistory.mapIndexed { idx, move ->
            val turn = (idx / 2) + 1
            if (idx % 2 == 0) "$turn. ${move.toSsnString()}" else move.toSsnString()
        }.joinToString(" ")

    private fun formatMercenaries(state: GameState): String =
        state.barracksPool.keys.joinToString(",") { it.name }

    fun offerOnlineDraw() {
        val match = _uiState.value.onlineMatch ?: return
        if (!match.isActive) return
        viewModelScope.launch {
            onlineMatchRepository.offerDraw(match.id).onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    onlineErrorMessage = err.localizedMessage ?: "Could not offer draw in Firestore."
                )
            }
        }
    }

    fun acceptOnlineDraw() {
        val match = _uiState.value.onlineMatch ?: return
        if (!match.isActive) return
        viewModelScope.launch {
            onlineMatchRepository.acceptDraw(match, _uiState.value.gameState).onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    onlineErrorMessage = err.localizedMessage ?: "Could not record draw in Firestore."
                )
            }
        }
    }

    fun declineOnlineDraw() {
        val match = _uiState.value.onlineMatch ?: return
        if (!match.isActive) return
        viewModelScope.launch {
            onlineMatchRepository.declineDraw(match.id).onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    onlineErrorMessage = err.localizedMessage ?: "Could not decline draw in Firestore."
                )
            }
        }
    }

    fun claimOnlineOpponentTimeout() {
        val state = _uiState.value
        val match = state.onlineMatch ?: return
        if (!match.isActive) return
        val oppFaction = state.humanFaction.opponent
        if (state.gameState.activeFaction != oppFaction) return
        val matchClockZero = state.matchTimerSetting != MatchTimer.CASUAL &&
            ((oppFaction == Faction.WHITE && (state.whiteTimeRemaining ?: 1) <= 0) ||
                (oppFaction == Faction.BLACK && (state.blackTimeRemaining ?: 1) <= 0))
        val turnClockZero = state.turnTimerSetting != TurnTimer.OFF && (state.turnTimeRemaining ?: 1) <= 0
        if (!matchClockZero && !turnClockZero) return

        val msg = "${match.getOpponentName(Firebase.auth.currentUser?.uid)} ran out of time! ${state.humanFaction.displayName} wins on clock."
        viewModelScope.launch {
            onlineMatchRepository.declareTimeout(
                match = match,
                currentState = state.gameState,
                flaggedFaction = oppFaction,
                message = msg,
                whiteTimeRemaining = state.whiteTimeRemaining ?: 0,
                blackTimeRemaining = state.blackTimeRemaining ?: 0
            ).onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    onlineErrorMessage = err.localizedMessage ?: "Could not declare timeout in Firestore."
                )
            }
        }
    }

    fun offerOrAcceptOnlineRematch() {
        val match = _uiState.value.onlineMatch ?: return
        val uid = Firebase.auth.currentUser?.uid ?: return
        if (!match.isTerminal) return

        viewModelScope.launch {
            if (match.rematchOfferedByUid.isBlank()) {
                onlineMatchRepository.offerRematch(match.id).onFailure { err ->
                    _uiState.value = _uiState.value.copy(
                        onlineErrorMessage = err.localizedMessage ?: "Could not send rematch request."
                    )
                }
            } else if (match.rematchOfferedByUid != uid) {
                val res = onlineMatchRepository.acceptRematchAndCreateRoom(
                    previousMatch = match,
                    myProfile = _uiState.value.currentUserProfile
                )
                res.onSuccess { newRoom -> enterOnlineMatchRoom(newRoom) }
                    .onFailure { err ->
                        _uiState.value = _uiState.value.copy(
                            onlineErrorMessage = err.localizedMessage ?: "Could not start rematch room."
                        )
                    }
            }
        }
    }

    fun setBarracksSetupDialog(show: Boolean) {
        _uiState.value = _uiState.value.copy(showBarracksSetup = show)
    }

    fun setSaveLoadDialog(show: Boolean) {
        _uiState.value = _uiState.value.copy(showSaveLoadDialog = show)
    }

    fun setMercenaryRosterDialog(show: Boolean, initialType: PieceType? = null) {
        _uiState.value = _uiState.value.copy(
            showMercenaryRoster = show,
            mercenaryRosterInitialType = initialType
        )
    }

    fun openMercenaryDetail(pieceType: PieceType?) {
        _uiState.value = _uiState.value.copy(selectedDetailMercenary = pieceType)
    }

    fun draftFromInspector(type: PieceType) {
        val ui = _uiState.value
        val canDraft = ui.canDraftNow && (ui.gameState.barracksPool[type] ?: 0) > 0
        _uiState.value = ui.copy(
            showMercenaryRoster = false,
            mercenaryRosterInitialType = null,
            selectedDetailMercenary = null
        )
        if (canDraft) {
            selectDraftType(type)
        }
    }

    fun setAppTheme(theme: AppTheme) {
        _uiState.value = _uiState.value.copy(appTheme = theme)
    }

    fun toggleTournamentMimicMode() {
        _uiState.value = _uiState.value.copy(isTournamentMimicMode = !_uiState.value.isTournamentMimicMode)
    }

    fun setSapperPlantMode(plantMode: Boolean) {
        _uiState.value = _uiState.value.copy(sapperPlantMode = plantMode)
    }

    fun clearCommanderTarget() {
        _uiState.value = _uiState.value.copy(commanderTargetCoord = null)
    }

    fun selectBattalion(preset: BattalionPreset) {
        when (preset) {
            BattalionPreset.RANDOM_DRAFT -> {
                val rolled = PieceType.getRandomMercenaries(Coordinate.BARRACKS_CLASS_COUNT)
                _uiState.value = _uiState.value.copy(
                    selectedBattalion = preset,
                    activeMercenaries = rolled
                )
            }
            BattalionPreset.CUSTOM_LOADOUT -> {
                _uiState.value = _uiState.value.copy(
                    selectedBattalion = preset,
                    showBarracksSetup = true
                )
            }
            else -> {
                _uiState.value = _uiState.value.copy(
                    selectedBattalion = preset,
                    activeMercenaries = preset.mercenaryTypes
                )
            }
        }
    }

    fun updateMercenaries(newMercs: List<PieceType>) {
        val matchingPreset = BattalionPreset.findMatchingPreset(newMercs)
        _uiState.value = _uiState.value.copy(
            activeMercenaries = newMercs,
            selectedBattalion = matchingPreset,
            showBarracksSetup = false
        )
    }

    fun toggleAutoFlip() {
        _uiState.value = _uiState.value.copy(autoFlipOnTurn = !_uiState.value.autoFlipOnTurn)
    }

    fun flipBoard() {
        _uiState.value = _uiState.value.copy(isBoardFlipped = !_uiState.value.isBoardFlipped)
    }

    fun toggleSound() {
        val newMuted = !_uiState.value.isSoundMuted
        SoundManager.setMuted(newMuted)
        _uiState.value = _uiState.value.copy(isSoundMuted = newMuted)
    }

    private fun isTurnBlockedForLocalPlayer(): Boolean {
        val state = _uiState.value
        return when (state.gameMode) {
            GameMode.PASS_AND_PLAY -> false
            GameMode.VS_AI -> state.gameState.activeFaction != state.humanFaction
            GameMode.ONLINE -> {
                val match = state.onlineMatch ?: return true
                !match.isActive || state.gameState.activeFaction != state.humanFaction
            }
        }
    }

    private fun isCurrentTurnAiControlled(): Boolean {
        val state = _uiState.value
        return when (state.gameMode) {
            GameMode.PASS_AND_PLAY -> false
            GameMode.VS_AI -> state.gameState.activeFaction != state.humanFaction
            GameMode.ONLINE -> false
        }
    }

    fun selectSquare(coord: Coordinate) {
        val currentState = _uiState.value.gameState
        if (currentState.status != GameStatus.IN_PROGRESS && currentState.status != GameStatus.CHECK) return
        if (isTurnBlockedForLocalPlayer()) return

        if (_uiState.value.selectedDraftType != null) {
            _uiState.value = _uiState.value.copy(
                selectedDraftType = null,
                validDropCoords = emptyList()
            )
        }

        val clickedPiece = currentState.board[coord]
        val currentSelected = _uiState.value.selectedCoord
        val selectedPiece = currentSelected?.let { currentState.board[it] }
        val activeCommanderTarget = _uiState.value.commanderTargetCoord

        if (currentSelected != null && activeCommanderTarget != null) {
            val commandMove = _uiState.value.validMovesForSelected.find { move ->
                move is Move.CommandReposition &&
                    move.targetCoord == activeCommanderTarget &&
                    move.destinationCoord == coord
            }
            if (commandMove != null) {
                executeMove(commandMove)
                return
            }
            if (coord == activeCommanderTarget && clickedPiece != null && clickedPiece.faction == currentState.activeFaction) {
                // Second tap on chosen ally switches piece selection normally
                val validMoves = RulesEngine.getLegalMovesForPiece(currentState, coord)
                val transforms = validMoves.filterIsInstance<Move.AlmightyTransform>().map { it.targetType }
                _uiState.value = _uiState.value.copy(
                    selectedCoord = coord,
                    validMovesForSelected = validMoves,
                    sapperPlantMode = false,
                    commanderTargetCoord = null,
                    showAlmightyTransformDialog = false,
                    availableAlmightyTransforms = transforms
                )
                return
            }
            if (coord == currentSelected) {
                _uiState.value = _uiState.value.copy(commanderTargetCoord = null)
                return
            }
        }

        if (currentSelected != null) {
            val isSapperPlant = selectedPiece?.activeType == PieceType.SAPPER && _uiState.value.sapperPlantMode
            val matchingMove = if (isSapperPlant) {
                _uiState.value.validMovesForSelected.find { move ->
                    (move is Move.PlantMine && move.mineCoord == coord) ||
                        (move is Move.DetonateMine && move.mineCoord == coord)
                }
            } else {
                _uiState.value.validMovesForSelected.find { move ->
                    when (move) {
                        is Move.StandardMove -> move.to == coord
                        is Move.CaptureMove -> move.to == coord
                        is Move.IllusionistSwap -> move.targetCoord == coord
                        is Move.RangerVolley -> move.targetCoord == coord
                        is Move.ZealotBloodlust -> move.bonusCoord == coord
                        is Move.GolemPush -> move.enemyCoord == coord
                        is Move.DervishCleave -> move.to == coord
                        is Move.NecromancerRaise -> move.spawnCoord == coord
                        is Move.DragoonImpale -> move.landingCoord == coord
                        is Move.DetonateMine -> move.mineCoord == coord
                        is Move.TrebuchetBombard -> move.targetZoneCoords.contains(coord)
                        is Move.PlantMine,
                        is Move.CommandReposition,
                        is Move.AlmightyTransform,
                        is Move.PassBonusMove,
                        is Move.DropMove -> false
                    }
                }
            }

            if (matchingMove != null) {
                executeMove(matchingMove)
                return
            }

            // Commander Command Step ally selection (first tap enters Command Step targeting)
            if (selectedPiece?.activeType == PieceType.COMMANDER &&
                _uiState.value.validMovesForSelected.any { it is Move.CommandReposition && it.targetCoord == coord }
            ) {
                _uiState.value = _uiState.value.copy(commanderTargetCoord = coord)
                return
            }
        }

        val bonusCoord = currentState.pendingBonusMoveCoord
        if (bonusCoord != null) {
            if (coord == bonusCoord) {
                val validMoves = RulesEngine.getLegalMovesForPiece(currentState, bonusCoord)
                _uiState.value = _uiState.value.copy(
                    selectedCoord = bonusCoord,
                    validMovesForSelected = validMoves,
                    sapperPlantMode = false,
                    commanderTargetCoord = null,
                    showAlmightyTransformDialog = false,
                    availableAlmightyTransforms = emptyList()
                )
            }
            return
        }

        if (clickedPiece != null && clickedPiece.faction == currentState.activeFaction) {
            val validMoves = RulesEngine.getLegalMovesForPiece(currentState, coord)
            val transforms = validMoves.filterIsInstance<Move.AlmightyTransform>().map { it.targetType }
            val shouldOpenTransform = currentSelected == coord && transforms.isNotEmpty()

            _uiState.value = _uiState.value.copy(
                selectedCoord = coord,
                validMovesForSelected = validMoves,
                sapperPlantMode = false,
                commanderTargetCoord = null,
                showAlmightyTransformDialog = shouldOpenTransform,
                availableAlmightyTransforms = transforms
            )
        } else {
            _uiState.value = _uiState.value.copy(
                selectedCoord = null,
                validMovesForSelected = emptyList(),
                sapperPlantMode = false,
                commanderTargetCoord = null,
                showAlmightyTransformDialog = false,
                availableAlmightyTransforms = emptyList()
            )
        }
    }

    fun openAlmightyTransformDialog() {
        val transforms = _uiState.value.validMovesForSelected
            .filterIsInstance<Move.AlmightyTransform>()
            .map { it.targetType }
        if (transforms.isNotEmpty()) {
            _uiState.value = _uiState.value.copy(
                showAlmightyTransformDialog = true,
                availableAlmightyTransforms = transforms
            )
        }
    }

    fun dismissAlmightyTransformDialog() {
        _uiState.value = _uiState.value.copy(showAlmightyTransformDialog = false)
    }

    fun executeAlmightyTransform(targetType: PieceType?) {
        val selectedCoord = _uiState.value.selectedCoord ?: return
        val matchingTransform = _uiState.value.validMovesForSelected
            .filterIsInstance<Move.AlmightyTransform>()
            .find { it.coord == selectedCoord && it.targetType == targetType }
        if (matchingTransform != null) {
            _uiState.value = _uiState.value.copy(showAlmightyTransformDialog = false)
            executeMove(matchingTransform)
        }
    }

    fun selectDraftType(type: PieceType?) {
        val ui = _uiState.value
        val currentState = ui.gameState
        if (currentState.status != GameStatus.IN_PROGRESS && currentState.status != GameStatus.CHECK) return
        if (currentState.pendingBonusMoveCoord != null) return
        if (isTurnBlockedForLocalPlayer() || !ui.isLocalPlayersTurn) return

        if (type == null) {
            _uiState.value = _uiState.value.copy(
                selectedDraftType = null,
                validDropCoords = emptyList()
            )
            return
        }

        val seals = currentState.getSeals(currentState.activeFaction)
        val poolCount = currentState.barracksPool[type] ?: 0
        if (seals <= 0 || poolCount <= 0) return

        val validDrops = RulesEngine.getValidDropCoordinates(currentState, currentState.activeFaction, type)

        _uiState.value = _uiState.value.copy(
            selectedDraftType = type,
            validDropCoords = validDrops,
            selectedCoord = null,
            validMovesForSelected = emptyList(),
            sapperPlantMode = false,
            commanderTargetCoord = null
        )
    }

    fun dropDraftedUnit(coord: Coordinate) {
        val currentState = _uiState.value.gameState
        val draftType = _uiState.value.selectedDraftType ?: return
        if (isTurnBlockedForLocalPlayer()) return
        if (!_uiState.value.validDropCoords.contains(coord)) return

        val dropMove = Move.DropMove(
            to = coord,
            pieceType = draftType,
            faction = currentState.activeFaction
        )

        executeMove(dropMove)
    }

    private fun playAudioForMove(move: Move, prevState: GameState, nextState: GameState) {
        when (move) {
            is Move.CaptureMove -> SoundManager.playCapture()
            is Move.DropMove -> {
                SoundManager.playUnitPlacement()
                SoundManager.playDraft()
            }
            is Move.IllusionistSwap, is Move.RangerVolley, is Move.GolemPush,
            is Move.DervishCleave, is Move.NecromancerRaise, is Move.DragoonImpale,
            is Move.ZealotBloodlust, is Move.PlantMine, is Move.DetonateMine,
            is Move.CommandReposition, is Move.TrebuchetBombard -> SoundManager.playSpecialAbility()
            else -> SoundManager.playUnitPlacement()
        }

        if (nextState.status == GameStatus.CHECK) {
            SoundManager.playCheck()
        } else if (nextState.isGameOver) {
            SoundManager.playVictory()
        } else if (nextState.activeFaction != prevState.activeFaction) {
            SoundManager.playTurnTransition()
        }
    }

    private fun executeMove(move: Move, aiCommentary: String? = null, aiResult: AiMoveResult? = null) {
        val currentState = _uiState.value.gameState
        matchTrajectory.add(currentState to move)
        val nextState = RulesEngine.applyMove(currentState, move)
        playAudioForMove(move, currentState, nextState)

        val updatedUndo = _uiState.value.undoStack + currentState

        val shouldFlip = _uiState.value.autoFlipOnTurn &&
            _uiState.value.gameMode == GameMode.PASS_AND_PLAY &&
            (nextState.status == GameStatus.IN_PROGRESS || nextState.status == GameStatus.CHECK)

        val bonusCoord = nextState.pendingBonusMoveCoord
        val aiControlledNext = when (_uiState.value.gameMode) {
            GameMode.PASS_AND_PLAY -> false
            GameMode.VS_AI -> nextState.activeFaction != _uiState.value.humanFaction
            GameMode.ONLINE -> false
        }
        val autoSelectedCoord = if (bonusCoord != null && !aiControlledNext && (_uiState.value.gameMode != GameMode.ONLINE || nextState.activeFaction == _uiState.value.humanFaction)) bonusCoord else null
        val autoValidMoves = if (autoSelectedCoord != null) RulesEngine.getLegalMovesForPiece(nextState, autoSelectedCoord) else emptyList()

        _uiState.value = _uiState.value.copy(
            gameState = nextState,
            selectedCoord = autoSelectedCoord,
            validMovesForSelected = autoValidMoves,
            selectedDraftType = null,
            validDropCoords = emptyList(),
            sapperPlantMode = false,
            commanderTargetCoord = null,
            lastAiCommentary = aiCommentary,
            lastAiResult = aiResult,
            isBoardFlipped = if (shouldFlip) nextState.activeFaction == Faction.BLACK else _uiState.value.isBoardFlipped,
            turnTimeRemaining = _uiState.value.turnTimerSetting.seconds,
            undoStack = updatedUndo,
            showEndDialog = nextState.isGameOver
        )

        if (_uiState.value.gameMode == GameMode.ONLINE) {
            val match = _uiState.value.onlineMatch
            if (match != null) {
                val whiteRem = _uiState.value.whiteTimeRemaining ?: match.whiteTimeRemaining
                val blackRem = _uiState.value.blackTimeRemaining ?: match.blackTimeRemaining
                viewModelScope.launch {
                    onlineMatchRepository.submitMoveWithRoom(
                        match = match,
                        nextState = nextState,
                        lastMoveSsn = move.toSsnString(),
                        whiteTimeRemaining = whiteRem,
                        blackTimeRemaining = blackRem
                    ).onFailure { err ->
                        _uiState.value = _uiState.value.copy(
                            onlineErrorMessage = err.localizedMessage ?: "Failed to save move to Cloud Firestore."
                        )
                    }
                }
            }
            return
        }

        if (nextState.isGameOver) {
            timerJob?.cancel()
            firebaseMctsService.recordMatchTrajectory(
                trajectory = matchTrajectory.toList(),
                winner = nextState.winner,
                isDraw = nextState.isDraw
            )

            val modeTitle = when (_uiState.value.gameMode) {
                GameMode.PASS_AND_PLAY -> "Pass & Play"
                GameMode.VS_AI -> "Vs. AI"
                GameMode.ONLINE -> "Online Arena"
            }
            val title = "$modeTitle #${System.currentTimeMillis() % 10000}"
            val fen = nextState.toSsFen()
            val ssn = formatSsnHistory(nextState)
            val mercs = formatMercenaries(nextState)
            val snapshotJson = GameStateSerializer.toJsonString(nextState)

            val user = Firebase.auth.currentUser
            if (user != null) {
                val isWin = nextState.winner == _uiState.value.humanFaction
                val isDraw = nextState.isDraw
                viewModelScope.launch {
                    val outcomeRes = userRatingRepository.recordMatchOutcome(
                        userId = user.uid,
                        displayName = user.displayName,
                        isWin = isWin,
                        isDraw = isDraw,
                        userFaction = _uiState.value.humanFaction.name,
                        movesCount = nextState.moveHistory.size,
                        modeName = _uiState.value.gameMode.name,
                        title = title,
                        status = nextState.statusMessage,
                        currentFen = fen,
                        ssnHistory = ssn,
                        activeMercenaries = mercs,
                        stateSnapshotJson = snapshotJson
                    )
                    outcomeRes.onSuccess { (delta, newElo) ->
                        _uiState.value = _uiState.value.copy(
                            onlineEloDelta = delta,
                            currentUserProfile = _uiState.value.currentUserProfile?.copy(elo = newElo)
                        )
                    }
                }
            }

            viewModelScope.launch {
                repository.archiveCompletedMatch(nextState, title)
            }
        } else {
            triggerAiTurnIfNeeded()
        }
    }

    private fun triggerAiTurnIfNeeded() {
        if (!isCurrentTurnAiControlled()) return
        if (_uiState.value.gameState.isGameOver) return

        aiTurnJob?.cancel()
        aiTurnJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isAiThinking = true)
            delay(350L)
            performSingleAiStep()
        }
    }

    private fun performSingleAiStep() {
        viewModelScope.launch(Dispatchers.Default) {
            val currentState = _uiState.value.gameState
            if (currentState.isGameOver) {
                withContext(Dispatchers.Main) {
                    _uiState.value = _uiState.value.copy(isAiThinking = false)
                }
                return@launch
            }

            val result = SovereignAI.chooseMove(currentState, firebaseMctsService)
            withContext(Dispatchers.Main) {
                _uiState.value = _uiState.value.copy(isAiThinking = false)
                if (result != null) {
                    executeMove(result.move, result.commentary, result)
                }
            }
        }
    }

    fun undoMove() {
        if (_uiState.value.gameMode != GameMode.PASS_AND_PLAY) return
        val stack = _uiState.value.undoStack
        if (stack.isEmpty()) return

        aiTurnJob?.cancel()

        val targetIndex = stack.size - 1
        val restoredState = stack[targetIndex]
        val newStack = stack.take(targetIndex)
        if (matchTrajectory.isNotEmpty()) {
            val removeCount = stack.size - targetIndex
            repeat(minOf(removeCount, matchTrajectory.size)) {
                matchTrajectory.removeAt(matchTrajectory.size - 1)
            }
        }

        val shouldFlip = _uiState.value.autoFlipOnTurn &&
            _uiState.value.gameMode == GameMode.PASS_AND_PLAY &&
            (restoredState.status == GameStatus.IN_PROGRESS || restoredState.status == GameStatus.CHECK)

        _uiState.value = _uiState.value.copy(
            gameState = restoredState,
            selectedCoord = null,
            validMovesForSelected = emptyList(),
            selectedDraftType = null,
            validDropCoords = emptyList(),
            sapperPlantMode = false,
            commanderTargetCoord = null,
            undoStack = newStack,
            showEndDialog = false,
            isAiThinking = false,
            isBoardFlipped = if (shouldFlip) restoredState.activeFaction == Faction.BLACK else _uiState.value.isBoardFlipped,
            turnTimeRemaining = _uiState.value.turnTimerSetting.seconds
        )

        SoundManager.playTurnTransition()
    }

    fun requestSurrenderConfirmation() {
        if (!_uiState.value.gameState.isGameOver) {
            _uiState.value = _uiState.value.copy(showSurrenderConfirmation = true)
        }
    }

    fun dismissSurrenderConfirmation() {
        _uiState.value = _uiState.value.copy(showSurrenderConfirmation = false)
    }

    fun resignActivePlayer() {
        confirmSurrender()
    }

    fun confirmSurrender() {
        val current = _uiState.value.gameState
        if (current.isGameOver) return

        if (_uiState.value.gameMode == GameMode.ONLINE) {
            val match = _uiState.value.onlineMatch ?: return
            timerJob?.cancel()
            _uiState.value = _uiState.value.copy(showSurrenderConfirmation = false)
            viewModelScope.launch {
                onlineMatchRepository.resignMatch(match, current).onFailure { err ->
                    _uiState.value = _uiState.value.copy(
                        onlineErrorMessage = err.localizedMessage ?: "Failed to record resignation in Firestore."
                    )
                }
            }
            return
        }

        timerJob?.cancel()

        val humanFaction = _uiState.value.humanFaction
        val winner = humanFaction.opponent
        val reason = "${humanFaction.displayName} has surrendered. ${winner.displayName} wins!"
        val resignedState = current.copy(
            status = GameStatus.RESIGNATION,
            winner = winner,
            statusMessage = reason
        )

        val user = Firebase.auth.currentUser
        val movesCount = resignedState.moveHistory.size
        val title = "Surrender Match #${System.currentTimeMillis() % 10000}"
        val fen = resignedState.toSsFen()
        val ssn = formatSsnHistory(resignedState)
        val mercs = formatMercenaries(resignedState)
        val snapshotJson = GameStateSerializer.toJsonString(resignedState)

        viewModelScope.launch {
            if (user != null) {
                _uiState.value = _uiState.value.copy(
                    isSyncingElo = true,
                    showSurrenderConfirmation = false
                )
                val res = userRatingRepository.recordSurrender(
                    userId = user.uid,
                    displayName = user.displayName,
                    userFaction = humanFaction.name,
                    movesCount = movesCount,
                    modeName = _uiState.value.gameMode.name,
                    title = title,
                    status = reason,
                    currentFen = fen,
                    ssnHistory = ssn,
                    activeMercenaries = mercs,
                    stateSnapshotJson = snapshotJson
                )
                res.onSuccess { (delta, newElo) ->
                    val updated = _uiState.value.currentUserProfile?.copy(
                        elo = newElo,
                        losses = (_uiState.value.currentUserProfile?.losses ?: 0) + 1,
                        surrenders = (_uiState.value.currentUserProfile?.surrenders ?: 0) + 1,
                        gamesPlayed = (_uiState.value.currentUserProfile?.gamesPlayed ?: 0) + 1
                    ) ?: UserProfile(id = user.uid, userId = user.uid, elo = newElo)
                    _uiState.value = _uiState.value.copy(
                        gameState = resignedState,
                        showEndDialog = true,
                        currentUserProfile = updated,
                        onlineEloDelta = delta,
                        isSyncingElo = false
                    )
                }.onFailure {
                    _uiState.value = _uiState.value.copy(
                        gameState = resignedState,
                        showEndDialog = true,
                        onlineEloDelta = -24,
                        isSyncingElo = false
                    )
                }
            } else {
                _uiState.value = _uiState.value.copy(
                    gameState = resignedState,
                    showEndDialog = true,
                    onlineEloDelta = -24,
                    showSurrenderConfirmation = false
                )
            }
            SoundManager.playVictory()
        }

        firebaseMctsService.recordMatchTrajectory(
            trajectory = matchTrajectory.toList(),
            winner = winner,
            isDraw = false
        )

        viewModelScope.launch {
            repository.archiveCompletedMatch(resignedState, title)
        }
    }

    fun syncMctsBrainNow() {
        firebaseMctsService.syncManager.triggerImmediateSync()
    }

    fun signInWithGoogle(activity: Activity) {
        AuthHelper.signInWithGoogle(
            activity = activity,
            scope = viewModelScope,
            onAuthSuccess = { user ->
                viewModelScope.launch {
                    userRatingRepository.ensureProfile(user.uid, user.displayName)
                    firebaseMctsService.syncManager.onSignedIn()
                }
            },
            onAuthError = { Log.w("GameViewModel", "Auth error: $it") }
        )
    }

    fun signOut(context: Context) {
        AuthHelper.signOut(context, viewModelScope) {
            _uiState.value = _uiState.value.copy(
                currentUserProfile = null,
                isOnlineUser = false
            )
        }
    }

    fun passMysticBonusMove() {
        val current = _uiState.value.gameState
        val bonusCoord = current.pendingBonusMoveCoord ?: return
        if (isTurnBlockedForLocalPlayer()) return
        executeMove(Move.PassBonusMove(bonusCoord, current.activeFaction))
    }

    fun claimFiftyMoveDraw() {
        val current = _uiState.value.gameState
        if (!current.canClaimFiftyMoveDraw || isTurnBlockedForLocalPlayer()) return

        timerJob?.cancel()
        aiTurnJob?.cancel()
        val reason = "Draw Claimed under 50-Move Rule (${current.halfMoveClock / 2} moves without capture, promotion, or draft)."
        val drawState = current.copy(
            status = GameStatus.DRAW_FIFTY_MOVES,
            winner = null,
            statusMessage = reason
        )

        if (_uiState.value.gameMode == GameMode.ONLINE) {
            val match = _uiState.value.onlineMatch ?: return
            viewModelScope.launch {
                onlineMatchRepository.submitMoveWithRoom(
                    match = match,
                    nextState = drawState,
                    lastMoveSsn = "50M-DRAW",
                    whiteTimeRemaining = _uiState.value.whiteTimeRemaining ?: match.whiteTimeRemaining,
                    blackTimeRemaining = _uiState.value.blackTimeRemaining ?: match.blackTimeRemaining
                ).onFailure { err ->
                    _uiState.value = _uiState.value.copy(
                        onlineErrorMessage = err.localizedMessage ?: "Failed to record draw claim in Firestore."
                    )
                }
            }
            return
        }

        _uiState.value = _uiState.value.copy(
            gameState = drawState,
            selectedCoord = null,
            validMovesForSelected = emptyList(),
            showEndDialog = true
        )
        SoundManager.playVictory()

        firebaseMctsService.recordMatchTrajectory(
            trajectory = matchTrajectory.toList(),
            winner = null,
            isDraw = true
        )

        viewModelScope.launch {
            val title = "50-Move Draw #${System.currentTimeMillis() % 10000}"
            repository.archiveCompletedMatch(drawState, title)
        }
    }

    fun saveCurrentGame(title: String) {
        viewModelScope.launch {
            val saveTitle = if (title.isBlank()) "Saved Match #${System.currentTimeMillis() % 10000}" else title
            repository.saveOngoingGame(_uiState.value.gameState, saveTitle)
            _uiState.value = _uiState.value.copy(showSaveLoadDialog = false)
        }
    }

    fun loadGame(record: MatchRecord) {
        val restoredState = GameState.fromSsFen(record.currentFen)
        _uiState.value = _uiState.value.copy(
            gameState = restoredState,
            currentScreen = AppScreen.IN_GAME,
            gameMode = GameMode.PASS_AND_PLAY,
            showSaveLoadDialog = false,
            showEndDialog = restoredState.isGameOver,
            selectedCoord = null,
            validMovesForSelected = emptyList(),
            selectedDraftType = null,
            validDropCoords = emptyList(),
            sapperPlantMode = false,
            commanderTargetCoord = null,
            activeMercenaries = restoredState.activeMercenaries,
            undoStack = emptyList()
        )
        matchTrajectory.clear()
    }

    fun loadFromFen(fen: String) {
        try {
            val restoredState = GameState.fromSsFen(fen)
            _uiState.value = _uiState.value.copy(
                gameState = restoredState,
                currentScreen = AppScreen.IN_GAME,
                gameMode = GameMode.PASS_AND_PLAY,
                showSaveLoadDialog = false,
                showEndDialog = restoredState.isGameOver,
                selectedCoord = null,
                validMovesForSelected = emptyList(),
                selectedDraftType = null,
                validDropCoords = emptyList(),
                sapperPlantMode = false,
                commanderTargetCoord = null,
                activeMercenaries = restoredState.activeMercenaries,
                undoStack = emptyList()
            )
            matchTrajectory.clear()
        } catch (_: Exception) {}
    }

    fun loadFromCloudMatch(entry: FirestoreMatchEntry) {
        val restoredState = GameStateSerializer.fromJsonString(entry.stateSnapshotJson)
            ?: entry.currentFen.takeIf { it.isNotBlank() }?.let { fen ->
                runCatching { GameState.fromSsFen(fen) }.getOrNull()
            }
            ?: return
        val myFaction = Faction.entries.find { it.name.equals(entry.userFaction, ignoreCase = true) } ?: Faction.WHITE
        _uiState.value = _uiState.value.copy(
            gameState = restoredState,
            currentScreen = AppScreen.IN_GAME,
            gameMode = GameMode.PASS_AND_PLAY,
            humanFaction = myFaction,
            isBoardFlipped = myFaction == Faction.BLACK,
            showSaveLoadDialog = false,
            showEndDialog = restoredState.isGameOver,
            selectedCoord = null,
            validMovesForSelected = emptyList(),
            selectedDraftType = null,
            validDropCoords = emptyList(),
            sapperPlantMode = false,
            commanderTargetCoord = null,
            activeMercenaries = restoredState.activeMercenaries,
            undoStack = emptyList(),
            onlineMatch = null,
            onlineEloDelta = entry.eloDelta
        )
        matchTrajectory.clear()
    }

    fun deleteSavedGame(id: Long) {
        viewModelScope.launch {
            repository.deleteMatch(id)
        }
    }

    fun clearMatchHistory() {
        viewModelScope.launch {
            repository.clearHistory()
        }
    }

    private fun startTimerIfNeeded() {
        val hasMatchTimer = _uiState.value.matchTimerSetting != MatchTimer.CASUAL
        val hasTurnTimer = _uiState.value.turnTimerSetting != TurnTimer.OFF

        if (!hasMatchTimer && !hasTurnTimer) {
            timerJob?.cancel()
            return
        }

        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val state = _uiState.value
                if (state.gameState.isGameOver || state.isAiThinking) continue
                if (state.gameMode == GameMode.ONLINE && state.onlineMatch?.isActive != true) continue

                var nextWhiteTime = state.whiteTimeRemaining
                var nextBlackTime = state.blackTimeRemaining
                var nextTurnTime = state.turnTimeRemaining

                if (state.turnTimerSetting != TurnTimer.OFF && nextTurnTime != null) {
                    val remaining = (nextTurnTime - 1).coerceAtLeast(0)
                    if (remaining <= 0) {
                        if (state.gameMode == GameMode.ONLINE) {
                            if (state.gameState.activeFaction == state.humanFaction) {
                                handleTurnTimeOut(state.gameState.activeFaction, state.turnTimerSetting.seconds ?: 30)
                                break
                            } else {
                                nextTurnTime = 0
                            }
                        } else {
                            handleTurnTimeOut(state.gameState.activeFaction, state.turnTimerSetting.seconds ?: 30)
                            break
                        }
                    } else {
                        if (state.gameMode != GameMode.ONLINE || state.gameState.activeFaction == state.humanFaction) {
                            if (remaining in 1..5) {
                                SoundManager.playTimerWarning()
                            } else if (remaining in 6..10) {
                                SoundManager.playTimerTick()
                            }
                        }
                        nextTurnTime = remaining
                    }
                }

                if (state.matchTimerSetting != MatchTimer.CASUAL) {
                    if (state.gameState.activeFaction == Faction.WHITE) {
                        val remaining = ((nextWhiteTime ?: 300) - 1).coerceAtLeast(0)
                        if (remaining <= 0) {
                            if (state.gameMode == GameMode.ONLINE) {
                                if (state.humanFaction == Faction.WHITE) {
                                    handleMatchTimeOut(Faction.WHITE)
                                    break
                                } else {
                                    nextWhiteTime = 0
                                }
                            } else {
                                handleMatchTimeOut(Faction.WHITE)
                                break
                            }
                        } else {
                            nextWhiteTime = remaining
                        }
                    } else {
                        val remaining = ((nextBlackTime ?: 300) - 1).coerceAtLeast(0)
                        if (remaining <= 0) {
                            if (state.gameMode == GameMode.ONLINE) {
                                if (state.humanFaction == Faction.BLACK) {
                                    handleMatchTimeOut(Faction.BLACK)
                                    break
                                } else {
                                    nextBlackTime = 0
                                }
                            } else {
                                handleMatchTimeOut(Faction.BLACK)
                                break
                            }
                        } else {
                            nextBlackTime = remaining
                        }
                    }
                }

                _uiState.value = _uiState.value.copy(
                    whiteTimeRemaining = nextWhiteTime,
                    blackTimeRemaining = nextBlackTime,
                    turnTimeRemaining = nextTurnTime
                )
            }
        }
    }

    private fun handleTurnTimeOut(flaggedFaction: Faction, limitSeconds: Int) {
        val winner = flaggedFaction.opponent
        val reason = "${flaggedFaction.displayName} ran out of move decision time (${limitSeconds}s limit)! ${winner.displayName} wins on turn clock."

        if (_uiState.value.gameMode == GameMode.ONLINE) {
            val match = _uiState.value.onlineMatch ?: return
            viewModelScope.launch {
                onlineMatchRepository.declareTimeout(
                    match = match,
                    currentState = _uiState.value.gameState,
                    flaggedFaction = flaggedFaction,
                    message = reason,
                    whiteTimeRemaining = _uiState.value.whiteTimeRemaining ?: 0,
                    blackTimeRemaining = _uiState.value.blackTimeRemaining ?: 0
                )
            }
            return
        }

        val timeoutState = _uiState.value.gameState.copy(
            status = GameStatus.CHECKMATE,
            winner = winner,
            statusMessage = reason
        )
        _uiState.value = _uiState.value.copy(
            gameState = timeoutState,
            turnTimeRemaining = 0,
            showEndDialog = true
        )
        SoundManager.playVictory()

        firebaseMctsService.recordMatchTrajectory(
            trajectory = matchTrajectory.toList(),
            winner = winner,
            isDraw = false
        )

        viewModelScope.launch {
            val title = "Turn Timeout Match #${System.currentTimeMillis() % 10000}"
            repository.archiveCompletedMatch(timeoutState, title)
        }
    }

    private fun handleMatchTimeOut(flaggedFaction: Faction) {
        val winner = flaggedFaction.opponent
        val reason = "${flaggedFaction.displayName} ran out of match time! ${winner.displayName} wins on clock."

        if (_uiState.value.gameMode == GameMode.ONLINE) {
            val match = _uiState.value.onlineMatch ?: return
            viewModelScope.launch {
                onlineMatchRepository.declareTimeout(
                    match = match,
                    currentState = _uiState.value.gameState,
                    flaggedFaction = flaggedFaction,
                    message = reason,
                    whiteTimeRemaining = if (flaggedFaction == Faction.WHITE) 0 else (_uiState.value.whiteTimeRemaining ?: 0),
                    blackTimeRemaining = if (flaggedFaction == Faction.BLACK) 0 else (_uiState.value.blackTimeRemaining ?: 0)
                )
            }
            return
        }

        val timeoutState = _uiState.value.gameState.copy(
            status = GameStatus.CHECKMATE,
            winner = winner,
            statusMessage = reason
        )
        _uiState.value = _uiState.value.copy(
            gameState = timeoutState,
            showEndDialog = true
        )
        SoundManager.playVictory()

        firebaseMctsService.recordMatchTrajectory(
            trajectory = matchTrajectory.toList(),
            winner = winner,
            isDraw = false
        )

        viewModelScope.launch {
            val title = "Match Clock Timeout #${System.currentTimeMillis() % 10000}"
            repository.archiveCompletedMatch(timeoutState, title)
        }
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
        aiTurnJob?.cancel()
        userProfileJob?.cancel()
        cloudMatchesJob?.cancel()
        openMatchesJob?.cancel()
        myMatchesJob?.cancel()
        activeOnlineMatchJob?.cancel()
    }
}
