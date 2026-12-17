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
import com.example.engine.CloudBrainStats
import com.example.engine.FirebaseMctsService
import com.example.engine.MctsMoveResult
import com.example.engine.RulesEngine
import com.example.engine.SovereignAI
import com.example.firestore.AuthHelper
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
    IN_GAME,
    CODEX,
    MATCH_HISTORY
}

enum class GameMode(val displayName: String) {
    VS_AI("Play vs Sovereign MCTS AI"),
    PASS_AND_PLAY("Pass & Play (2 Players)"),
    AI_VS_AI("MCTS Self-Play (Train Cloud Brain)")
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
    val lastMctsResult: MctsMoveResult? = null,
    val brainStats: CloudBrainStats = CloudBrainStats(),
    val isSpectatorPaused: Boolean = false,
    val spectatorDelayMs: Long = 800L,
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
    val activeMercenaries: List<PieceType> = listOf(PieceType.CAVALRY, PieceType.ARTILLERY, PieceType.RANGER),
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
    val showSurrenderConfirmation: Boolean = false
)

class GameViewModel(application: Application) : AndroidViewModel(application) {

    private val database = SovereignDatabase.getInstance(application)
    private val repository = MatchRepository(database.matchDao())
    val firebaseMctsService = FirebaseMctsService(application, database.mctsDao())
    val userRatingRepository = UserRatingRepository(application)

    val savedGames: StateFlow<List<MatchRecord>>
    val completedMatches: StateFlow<List<MatchRecord>>

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private var timerJob: Job? = null
    private var aiTurnJob: Job? = null
    private var userProfileJob: Job? = null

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
                if (user != null) {
                    _uiState.value = _uiState.value.copy(isOnlineUser = true)
                    userRatingRepository.ensureProfile(user.uid, user.displayName)
                    userProfileJob = viewModelScope.launch {
                        userRatingRepository.observeProfile(user.uid).collect { profile ->
                            _uiState.value = _uiState.value.copy(currentUserProfile = profile)
                        }
                    }
                    firebaseMctsService.syncManager.onSignedIn()
                } else {
                    _uiState.value = _uiState.value.copy(
                        isOnlineUser = false,
                        currentUserProfile = null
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
        timerJob?.cancel()
        aiTurnJob?.cancel()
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
            lastMctsResult = null,
            isSpectatorPaused = false,
            selectedCoord = null,
            validMovesForSelected = emptyList(),
            selectedDraftType = null,
            validDropCoords = emptyList(),
            activeMercenaries = mercenaries,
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
            showSurrenderConfirmation = false
        )

        startTimerIfNeeded()
        triggerAiTurnIfNeeded()
    }

    fun setTurnTimer(turnTimer: TurnTimer) {
        _uiState.value = _uiState.value.copy(
            turnTimerSetting = turnTimer,
            turnTimeRemaining = turnTimer.seconds
        )
        startTimerIfNeeded()
    }

    fun navigateTo(screen: AppScreen, codexType: PieceType? = null) {
        _uiState.value = _uiState.value.copy(
            currentScreen = screen,
            codexTargetType = codexType
        )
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

    fun setAppTheme(theme: AppTheme) {
        _uiState.value = _uiState.value.copy(appTheme = theme)
    }

    fun toggleTournamentMimicMode() {
        _uiState.value = _uiState.value.copy(isTournamentMimicMode = !_uiState.value.isTournamentMimicMode)
    }

    fun selectBattalion(preset: BattalionPreset) {
        when (preset) {
            BattalionPreset.RANDOM_DRAFT -> {
                val rolled = PieceType.getRandomMercenaries(3)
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

    fun toggleSpectatorPause() {
        val newPaused = !_uiState.value.isSpectatorPaused
        _uiState.value = _uiState.value.copy(isSpectatorPaused = newPaused)
        if (!newPaused) {
            triggerAiTurnIfNeeded()
        }
    }

    fun setSpectatorSpeed(delayMs: Long) {
        _uiState.value = _uiState.value.copy(spectatorDelayMs = delayMs)
    }

    fun stepSpectatorMove() {
        if (_uiState.value.gameMode == GameMode.AI_VS_AI && !_uiState.value.gameState.isGameOver) {
            performSingleAiStep()
        }
    }

    private fun isTurnBlockedForLocalPlayer(): Boolean {
        val state = _uiState.value
        return when (state.gameMode) {
            GameMode.PASS_AND_PLAY -> false
            GameMode.VS_AI -> state.gameState.activeFaction != state.humanFaction
            GameMode.AI_VS_AI -> true
        }
    }

    private fun isCurrentTurnAiControlled(): Boolean {
        val state = _uiState.value
        return when (state.gameMode) {
            GameMode.PASS_AND_PLAY -> false
            GameMode.VS_AI -> state.gameState.activeFaction != state.humanFaction
            GameMode.AI_VS_AI -> true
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

        if (currentSelected != null) {
            val matchingMove = _uiState.value.validMovesForSelected.find { move ->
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
                    is Move.AlmightyTransform -> false
                    is Move.PassBonusMove -> false
                    is Move.DropMove -> false
                }
            }

            if (matchingMove != null) {
                executeMove(matchingMove)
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
                showAlmightyTransformDialog = shouldOpenTransform,
                availableAlmightyTransforms = transforms
            )
        } else {
            _uiState.value = _uiState.value.copy(
                selectedCoord = null,
                validMovesForSelected = emptyList(),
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
        val currentState = _uiState.value.gameState
        if (currentState.status != GameStatus.IN_PROGRESS && currentState.status != GameStatus.CHECK) return
        if (currentState.pendingBonusMoveCoord != null) return
        if (isTurnBlockedForLocalPlayer()) return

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
            validMovesForSelected = emptyList()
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
            is Move.ZealotBloodlust -> SoundManager.playSpecialAbility()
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

    private fun executeMove(move: Move, aiCommentary: String? = null, mctsResult: MctsMoveResult? = null) {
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
            GameMode.AI_VS_AI -> true
        }
        val autoSelectedCoord = if (bonusCoord != null && !aiControlledNext) bonusCoord else null
        val autoValidMoves = if (autoSelectedCoord != null) RulesEngine.getLegalMovesForPiece(nextState, autoSelectedCoord) else emptyList()

        _uiState.value = _uiState.value.copy(
            gameState = nextState,
            selectedCoord = autoSelectedCoord,
            validMovesForSelected = autoValidMoves,
            selectedDraftType = null,
            validDropCoords = emptyList(),
            lastAiCommentary = aiCommentary,
            lastMctsResult = mctsResult,
            isBoardFlipped = if (shouldFlip) nextState.activeFaction == Faction.BLACK else _uiState.value.isBoardFlipped,
            turnTimeRemaining = _uiState.value.turnTimerSetting.seconds,
            undoStack = updatedUndo,
            showEndDialog = nextState.isGameOver
        )

        if (nextState.isGameOver) {
            timerJob?.cancel()
            firebaseMctsService.recordMatchTrajectory(
                trajectory = matchTrajectory.toList(),
                winner = nextState.winner,
                isDraw = nextState.isDraw
            )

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
                        modeName = _uiState.value.gameMode.name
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
                val modeTitle = when (_uiState.value.gameMode) {
                    GameMode.PASS_AND_PLAY -> "Pass & Play"
                    GameMode.VS_AI -> "vs Sovereign MCTS AI"
                    GameMode.AI_VS_AI -> "MCTS Cloud Self-Play"
                }
                val title = "$modeTitle #${System.currentTimeMillis() % 10000}"
                repository.archiveCompletedMatch(nextState, title)
            }
        } else {
            triggerAiTurnIfNeeded()
        }
    }

    private fun triggerAiTurnIfNeeded() {
        if (!isCurrentTurnAiControlled()) return
        if (_uiState.value.gameState.isGameOver) return
        if (_uiState.value.gameMode == GameMode.AI_VS_AI && _uiState.value.isSpectatorPaused) return

        aiTurnJob?.cancel()
        aiTurnJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isAiThinking = true)

            val delayDuration = if (_uiState.value.gameMode == GameMode.AI_VS_AI) {
                _uiState.value.spectatorDelayMs
            } else {
                350L
            }
            delay(delayDuration)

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
                    modeName = _uiState.value.gameMode.name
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
            val title = "Surrender Match #${System.currentTimeMillis() % 10000}"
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
                activeMercenaries = restoredState.activeMercenaries,
                undoStack = emptyList()
            )
            matchTrajectory.clear()
        } catch (_: Exception) {}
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

                var nextWhiteTime = state.whiteTimeRemaining
                var nextBlackTime = state.blackTimeRemaining
                var nextTurnTime = state.turnTimeRemaining

                if (state.turnTimerSetting != TurnTimer.OFF && nextTurnTime != null) {
                    val remaining = nextTurnTime - 1
                    if (remaining <= 0) {
                        handleTurnTimeOut(state.gameState.activeFaction, state.turnTimerSetting.seconds ?: 30)
                        break
                    }

                    if (remaining in 1..5) {
                        SoundManager.playTimerWarning()
                    } else if (remaining in 6..10) {
                        SoundManager.playTimerTick()
                    }
                    nextTurnTime = remaining
                }

                if (state.matchTimerSetting != MatchTimer.CASUAL) {
                    if (state.gameState.activeFaction == Faction.WHITE) {
                        val remaining = (nextWhiteTime ?: 300) - 1
                        if (remaining <= 0) {
                            handleMatchTimeOut(Faction.WHITE)
                            break
                        }
                        nextWhiteTime = remaining
                    } else {
                        val remaining = (nextBlackTime ?: 300) - 1
                        if (remaining <= 0) {
                            handleMatchTimeOut(Faction.BLACK)
                            break
                        }
                        nextBlackTime = remaining
                    }
                }

                _uiState.value = state.copy(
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
    }
}
