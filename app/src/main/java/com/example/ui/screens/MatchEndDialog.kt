package com.example.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.model.GameState
import com.example.ui.components.VictoryCelebrationOverlay

/**
 * Match End UI Component delegating to the specialized VictoryCelebrationOverlay
 * with real-time physics particle animations, victorious player spotlight,
 * and optional Online Elo rating delta & Rematch controls.
 */
@Composable
fun MatchEndDialog(
    state: GameState,
    onRematch: () -> Unit,
    onMainMenu: () -> Unit,
    isOnlineMode: Boolean = false,
    eloDelta: Int? = null,
    currentElo: Int? = null,
    onlineMctsTrained: Boolean = false,
    rematchOfferedByMe: Boolean = false,
    rematchOfferedByOpponent: Boolean = false,
    onOfferOrAcceptRematch: () -> Unit = onRematch,
    modifier: Modifier = Modifier
) {
    VictoryCelebrationOverlay(
        state = state,
        onRematch = onRematch,
        onMainMenu = onMainMenu,
        isOnlineMode = isOnlineMode,
        eloDelta = eloDelta,
        currentElo = currentElo,
        onlineMctsTrained = onlineMctsTrained,
        rematchOfferedByMe = rematchOfferedByMe,
        rematchOfferedByOpponent = rematchOfferedByOpponent,
        onOfferOrAcceptRematch = onOfferOrAcceptRematch,
        modifier = modifier
    )
}
