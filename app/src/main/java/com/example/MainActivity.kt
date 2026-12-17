package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.example.audio.SoundManager
import com.example.ui.components.MercenaryDetailBottomSheet
import com.example.ui.screens.*
import com.example.ui.theme.SovereignTheme
import com.example.viewmodel.AppScreen
import com.example.viewmodel.GameViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SoundManager.init(applicationContext)
        enableEdgeToEdge()
        setContent {
            val uiState by viewModel.uiState.collectAsState()
            SovereignTheme(appTheme = uiState.appTheme) {
                Surface(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding(),
                    color = androidx.compose.material3.MaterialTheme.colorScheme.background
                ) {
                    SovereignApp(viewModel = viewModel, activity = this@MainActivity)
                }
            }
        }
    }
}

@Composable
fun SovereignApp(viewModel: GameViewModel, activity: ComponentActivity) {
    val uiState by viewModel.uiState.collectAsState()
    val savedGames by viewModel.savedGames.collectAsState()
    val completedMatches by viewModel.completedMatches.collectAsState()

    when (uiState.currentScreen) {
        AppScreen.MAIN_MENU -> {
            MainMenuScreen(
                activeMercenaries = uiState.activeMercenaries,
                autoFlipOnTurn = uiState.autoFlipOnTurn,
                isTournamentMimicMode = uiState.isTournamentMimicMode,
                brainStats = uiState.brainStats,
                userProfile = uiState.currentUserProfile,
                isOnlineUser = uiState.isOnlineUser,
                onStartGame = { mode, faction, mercs, timer, turnTimer, autoFlip ->
                    viewModel.startNewGame(
                        gameMode = mode,
                        humanFaction = faction,
                        mercenaries = mercs,
                        timerSetting = timer,
                        turnTimer = turnTimer,
                        autoFlip = autoFlip
                    )
                },
                onToggleAutoFlip = { viewModel.toggleAutoFlip() },
                onToggleTournamentMimicMode = { viewModel.toggleTournamentMimicMode() },
                onOpenBarracksSetup = { viewModel.setBarracksSetupDialog(true) },
                onOpenSaveLoad = { viewModel.setSaveLoadDialog(true) },
                onOpenHistory = { viewModel.navigateTo(AppScreen.MATCH_HISTORY) },
                onOpenCodex = { viewModel.navigateTo(AppScreen.CODEX) },
                onOpenMercenaryRoster = { viewModel.setMercenaryRosterDialog(true) },
                onSyncMctsBrain = { viewModel.syncMctsBrainNow() },
                onSignInWithGoogle = { viewModel.signInWithGoogle(activity) },
                onSignOut = { viewModel.signOut(activity) },
                onOpenOnlineLobby = { viewModel.openOnlineLobby() }
            )
        }

        AppScreen.ONLINE_LOBBY -> {
            OnlineLobbyScreen(
                userProfile = uiState.currentUserProfile,
                isOnlineUser = uiState.isOnlineUser,
                openMatches = uiState.openOnlineMatches,
                myMatches = uiState.myOnlineMatches,
                activeMercenaries = uiState.activeMercenaries,
                isTournamentMimicMode = uiState.isTournamentMimicMode,
                defaultMatchTimer = uiState.matchTimerSetting,
                defaultTurnTimer = uiState.turnTimerSetting,
                isOnlineBusy = uiState.isOnlineBusy,
                onlineErrorMessage = uiState.onlineErrorMessage,
                onClearError = { viewModel.clearOnlineError() },
                onSignInWithGoogle = { viewModel.signInWithGoogle(activity) },
                onQuickPlay = { timer, turnTimer, mercs, mimic ->
                    viewModel.quickPlayOnline(timer, turnTimer, mercs, mimic)
                },
                onCreateChallenge = { timer, turnTimer, mercs, mimic, isPublic ->
                    viewModel.createOnlineChallenge(timer, turnTimer, mercs, mimic, isPublic)
                },
                onJoinMatchById = { matchId -> viewModel.joinOnlineChallengeById(matchId) },
                onJoinMatchByCode = { code -> viewModel.joinOnlineChallengeByCode(code) },
                onResumeMatch = { match -> viewModel.resumeOnlineMatch(match) },
                onCancelWaitingMatch = { matchId -> viewModel.cancelWaitingRoomById(matchId) },
                onOpenBarracksSetup = { viewModel.setBarracksSetupDialog(true) },
                onToggleTournamentMimicMode = { viewModel.toggleTournamentMimicMode() },
                onBack = { viewModel.navigateTo(AppScreen.MAIN_MENU) }
            )
        }

        AppScreen.IN_GAME -> {
            GameScreen(
                uiState = uiState,
                savedGames = savedGames,
                onSquareClicked = { coord -> viewModel.selectSquare(coord) },
                onDraftTargetClicked = { coord -> viewModel.dropDraftedUnit(coord) },
                onSelectDraftType = { type -> viewModel.selectDraftType(type) },
                onOpenCodexForType = { type -> viewModel.navigateTo(AppScreen.CODEX, type) },
                onOpenCodex = { viewModel.navigateTo(AppScreen.CODEX) },
                onToggleSound = { viewModel.toggleSound() },
                onUndo = { viewModel.undoMove() },
                onFlipBoard = { viewModel.flipBoard() },
                onResign = { viewModel.resignActivePlayer() },
                onConfirmSurrender = { viewModel.confirmSurrender() },
                onRematch = { viewModel.startNewGame() },
                onSaveGame = { title -> viewModel.saveCurrentGame(title) },
                onLoadGame = { record -> viewModel.loadGame(record) },
                onDeleteSavedGame = { id -> viewModel.deleteSavedGame(id) },
                onImportFen = { fen -> viewModel.loadFromFen(fen) },
                onOpenSaveLoad = { viewModel.setSaveLoadDialog(true) },
                onCloseSaveLoad = { viewModel.setSaveLoadDialog(false) },
                onExecuteAlmightyTransform = { targetType -> viewModel.executeAlmightyTransform(targetType) },
                onOpenAlmightyTransform = { viewModel.openAlmightyTransformDialog() },
                onDismissAlmightyTransform = { viewModel.dismissAlmightyTransformDialog() },
                onPassMysticBonusMove = { viewModel.passMysticBonusMove() },
                onClaimFiftyMoveDraw = { viewModel.claimFiftyMoveDraw() },
                onSetTurnTimer = { timer -> viewModel.setTurnTimer(timer) },
                onOpenMercenaryRoster = { type -> viewModel.setMercenaryRosterDialog(true, type) },
                onOpenMercenaryDetail = { type -> viewModel.openMercenaryDetail(type) },
                onOfferOnlineDraw = { viewModel.offerOnlineDraw() },
                onAcceptOnlineDraw = { viewModel.acceptOnlineDraw() },
                onDeclineOnlineDraw = { viewModel.declineOnlineDraw() },
                onClaimOnlineTimeout = { viewModel.claimOnlineOpponentTimeout() },
                onCancelWaitingRoom = { viewModel.cancelCurrentWaitingRoom() },
                onOfferOrAcceptOnlineRematch = { viewModel.offerOrAcceptOnlineRematch() },
                onBackToOnlineLobby = { viewModel.openOnlineLobby() },
                onSetSapperPlantMode = { plantMode -> viewModel.setSapperPlantMode(plantMode) },
                onClearCommanderTarget = { viewModel.clearCommanderTarget() },
                onMainMenu = { viewModel.navigateTo(AppScreen.MAIN_MENU) }
            )
        }

        AppScreen.CODEX -> {
            CodexScreen(
                initialType = uiState.codexTargetType,
                onBack = {
                    val prevScreen = if (uiState.gameState.moveHistory.isNotEmpty() || uiState.onlineMatch != null) AppScreen.IN_GAME else AppScreen.MAIN_MENU
                    viewModel.navigateTo(prevScreen)
                }
            )
        }

        AppScreen.MATCH_HISTORY -> {
            MatchHistoryScreen(
                matchHistory = completedMatches,
                cloudMatchHistory = uiState.cloudMatchHistory,
                onOpenLocalMatch = { record -> viewModel.loadGame(record) },
                onOpenCloudMatch = { entry -> viewModel.loadFromCloudMatch(entry) },
                onDeleteMatch = { id -> viewModel.deleteSavedGame(id) },
                onClearAllHistory = { viewModel.clearMatchHistory() },
                onBack = { viewModel.navigateTo(AppScreen.MAIN_MENU) }
            )
        }
    }

    val detailMercenary = uiState.selectedDetailMercenary
    if (detailMercenary != null) {
        MercenaryDetailBottomSheet(
            pieceType = detailMercenary,
            currentBarracksPool = uiState.gameState.barracksPool,
            activeMercenaries = uiState.activeMercenaries,
            isDraftingPhase = uiState.canDraftNow,
            draftBlockedReason = if (uiState.currentScreen == AppScreen.IN_GAME) uiState.draftBlockedReason else null,
            availableSeals = uiState.gameState.getSeals(uiState.gameState.activeFaction),
            isTournamentMimicMode = uiState.isTournamentMimicMode,
            onDraftMercenary = { type ->
                viewModel.draftFromInspector(type)
            },
            onDismiss = { viewModel.openMercenaryDetail(null) }
        )
    }

    if (uiState.showMercenaryRoster) {
        MercenaryRosterDialog(
            currentBarracksPool = uiState.gameState.barracksPool,
            activeMercenaries = uiState.activeMercenaries,
            isDraftingPhase = uiState.canDraftNow,
            draftBlockedReason = if (uiState.currentScreen == AppScreen.IN_GAME) uiState.draftBlockedReason else null,
            availableSeals = uiState.gameState.getSeals(uiState.gameState.activeFaction),
            isTournamentMimicMode = uiState.isTournamentMimicMode,
            initialType = uiState.mercenaryRosterInitialType,
            onDraftMercenary = { type ->
                viewModel.draftFromInspector(type)
            },
            onOpenMercenaryDetail = { type ->
                viewModel.openMercenaryDetail(type)
            },
            onDismiss = { viewModel.setMercenaryRosterDialog(false) }
        )
    }

    if (uiState.showBarracksSetup) {
        BarracksSetupDialog(
            initialSelection = uiState.activeMercenaries,
            onConfirm = { selectedMercs -> viewModel.updateMercenaries(selectedMercs) },
            onOpenMercenaryRoster = { type -> viewModel.setMercenaryRosterDialog(true, type) },
            onDismiss = { viewModel.setBarracksSetupDialog(false) }
        )
    }

    if (uiState.showSaveLoadDialog && uiState.currentScreen == AppScreen.MAIN_MENU) {
        SaveLoadDialog(
            currentGameState = null,
            savedGames = savedGames,
            onSaveGame = {},
            onLoadGame = { record -> viewModel.loadGame(record) },
            onDeleteGame = { id -> viewModel.deleteSavedGame(id) },
            onImportFen = { fen -> viewModel.loadFromFen(fen) },
            onDismiss = { viewModel.setSaveLoadDialog(false) }
        )
    }
}
