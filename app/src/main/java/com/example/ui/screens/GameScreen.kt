package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.MatchRecord
import com.example.model.Faction
import com.example.model.PieceType
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.viewmodel.GameMode
import com.example.viewmodel.GameUiState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

@Composable
fun GameScreen(
    uiState: GameUiState,
    savedGames: List<MatchRecord>,
    onSquareClicked: (com.example.model.Coordinate) -> Unit,
    onDraftTargetClicked: (com.example.model.Coordinate) -> Unit,
    onSelectDraftType: (PieceType?) -> Unit,
    onOpenCodexForType: (PieceType) -> Unit,
    onOpenCodex: () -> Unit,
    onToggleSound: () -> Unit,
    onUndo: () -> Unit,
    onFlipBoard: () -> Unit,
    onResign: () -> Unit,
    onRematch: () -> Unit,
    onSaveGame: (String) -> Unit,
    onLoadGame: (MatchRecord) -> Unit,
    onDeleteSavedGame: (Long) -> Unit,
    onImportFen: (String) -> Unit,
    onOpenSaveLoad: () -> Unit,
    onCloseSaveLoad: () -> Unit,
    onExecuteAlmightyTransform: (PieceType?) -> Unit = {},
    onOpenAlmightyTransform: () -> Unit = {},
    onDismissAlmightyTransform: () -> Unit = {},
    onPassMysticBonusMove: () -> Unit = {},
    onClaimFiftyMoveDraw: () -> Unit = {},
    onSetTurnTimer: (com.example.viewmodel.TurnTimer) -> Unit = {},
    onOpenMercenaryRoster: (PieceType?) -> Unit = {},
    onOpenMercenaryDetail: (PieceType) -> Unit = {},
    onConfirmSurrender: () -> Unit = onResign,
    onOfferOnlineDraw: () -> Unit = {},
    onAcceptOnlineDraw: () -> Unit = {},
    onDeclineOnlineDraw: () -> Unit = {},
    onClaimOnlineTimeout: () -> Unit = {},
    onCancelWaitingRoom: () -> Unit = {},
    onOfferOrAcceptOnlineRematch: () -> Unit = {},
    onBackToOnlineLobby: () -> Unit = {},
    onSetSapperPlantMode: (Boolean) -> Unit = {},
    onClearCommanderTarget: () -> Unit = {},
    onMainMenu: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showPauseMenu by remember { mutableStateOf(false) }
    var showSurrenderConfirmDialog by remember { mutableStateOf(false) }
    val currentUid = Firebase.auth.currentUser?.uid
    val onlineMatch = uiState.onlineMatch
    val isOnlineMatch = uiState.gameMode == GameMode.ONLINE && onlineMatch != null

    Scaffold(
        containerColor = BentoBg,
        modifier = modifier
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Bento Header Bar
            GameTopBar(
                state = uiState.gameState,
                whiteTimeSeconds = uiState.whiteTimeRemaining,
                blackTimeSeconds = uiState.blackTimeRemaining,
                isSoundMuted = uiState.isSoundMuted,
                isAiThinking = uiState.isAiThinking,
                brainStats = uiState.brainStats,
                onToggleSound = onToggleSound,
                onUndo = onUndo,
                onFlipBoard = onFlipBoard,
                onOpenCodex = onOpenCodex,
                onOpenMenu = { showPauseMenu = true },
                canUndo = uiState.gameMode == GameMode.PASS_AND_PLAY && uiState.undoStack.isNotEmpty(),
                onOpenMercenaryRoster = { onOpenMercenaryRoster(null) }
            )

            // Visual Turn Indicator with ruleset structure and dynamic feedback
            TurnIndicator(
                state = uiState.gameState,
                turnTimerSetting = uiState.turnTimerSetting,
                turnTimeRemaining = uiState.turnTimeRemaining,
                isAiThinking = uiState.isAiThinking,
                modifier = Modifier.padding(vertical = 1.dp)
            )

            // Dedicated Visual Turn Timer with Animated Countdown and Low-Time Warning Alert
            if (uiState.turnTimerSetting != com.example.viewmodel.TurnTimer.OFF && !uiState.gameState.isGameOver && (!isOnlineMatch || onlineMatch?.isActive == true)) {
                TurnTimerComponent(
                    turnTimerSetting = uiState.turnTimerSetting,
                    turnTimeRemaining = uiState.turnTimeRemaining,
                    activeFaction = uiState.gameState.activeFaction,
                    isAiThinking = uiState.isAiThinking,
                    isGameOver = uiState.gameState.isGameOver,
                    onChangeTurnTimer = onSetTurnTimer,
                    modifier = Modifier.padding(vertical = 1.dp)
                )
            }

            // Deterministic Zero-RNG Frontier River Tide Timeline & Mines HUD
            if (!uiState.gameState.isGameOver) {
                FrontierTideHud(
                    state = uiState.gameState,
                    modifier = Modifier.padding(vertical = 1.dp)
                )
            }

            // Online Arena: Waiting Room, Opponent Bar, and Draw Offer Banner
            if (isOnlineMatch && onlineMatch != null) {
                if (onlineMatch.isWaiting) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(BentoPrimaryContainer)
                            .border(1.dp, BentoPrimary, RoundedCornerShape(14.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "WAITING FOR OPPONENT • CODE: ${onlineMatch.roomCode}",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                color = BentoPrimaryDark
                            )
                            Text(
                                text = if (onlineMatch.publicMatch) "Listed in Public Lobby • Tap code to copy" else "Private Room • Share code with a friend",
                                fontSize = 8.5.sp,
                                color = BentoTextSecondary
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            OutlinedButton(
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(ClipData.newPlainText("Room Code", onlineMatch.roomCode))
                                    Toast.makeText(context, "Room code ${onlineMatch.roomCode} copied!", Toast.LENGTH_SHORT).show()
                                },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("button_copy_room_code")
                            ) {
                                Icon(imageVector = Icons.Default.ContentCopy, contentDescription = "Copy Room Code", tint = BentoPrimaryDark, modifier = Modifier.size(14.dp))
                            }
                            Button(
                                onClick = onCancelWaitingRoom,
                                colors = ButtonDefaults.buttonColors(containerColor = BentoError),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("button_cancel_waiting_room")
                            ) {
                                Text("Cancel", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                    }
                } else {
                    val oppFaction = uiState.humanFaction.opponent
                    val oppName = onlineMatch.getOpponentName(currentUid)
                    val oppElo = onlineMatch.getOpponentElo(currentUid)
                    val oppTurn = onlineMatch.isActive && uiState.gameState.activeFaction == oppFaction
                    val oppClockSec = if (oppFaction == Faction.WHITE) uiState.whiteTimeRemaining else uiState.blackTimeRemaining
                    val canClaimTimeout = oppTurn && (
                        (uiState.matchTimerSetting != com.example.viewmodel.MatchTimer.CASUAL && (oppClockSec ?: 1) <= 0) ||
                            (uiState.turnTimerSetting != com.example.viewmodel.TurnTimer.OFF && (uiState.turnTimeRemaining ?: 1) <= 0)
                        )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (oppTurn) BentoPrimaryContainer.copy(alpha = 0.65f) else BentoSurface)
                            .border(1.dp, if (oppTurn) BentoPrimary else BentoBorder, RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(if (oppFaction == Faction.WHITE) Color.White else Color(0xFF1F1F24))
                                    .border(1.dp, BentoBorder, CircleShape)
                            )
                            Text(
                                text = "$oppName ($oppElo)",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = BentoTextPrimary,
                                maxLines = 1
                            )
                            if (oppTurn) {
                                Text(
                                    text = "• THINKING",
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Black,
                                    color = BentoPrimaryDark
                                )
                            }
                        }

                        if (canClaimTimeout) {
                            Button(
                                onClick = onClaimOnlineTimeout,
                                colors = ButtonDefaults.buttonColors(containerColor = BentoError),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("button_claim_timeout")
                            ) {
                                Text("CLAIM TIME WIN", fontSize = 9.sp, fontWeight = FontWeight.Black, color = Color.White)
                            }
                        } else if (oppClockSec != null) {
                            Text(
                                text = String.format("%02d:%02d", oppClockSec / 60, oppClockSec % 60),
                                fontSize = 10.5.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                color = if (oppClockSec <= 30) BentoError else BentoTextPrimary
                            )
                        }
                    }

                    if (onlineMatch.isActive && onlineMatch.drawOfferedByUid.isNotBlank() && onlineMatch.drawOfferedByUid != currentUid) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFFFF8E1))
                                .border(1.dp, Color(0xFFFFA000), RoundedCornerShape(12.dp))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "$oppName offers a Draw",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFE65100),
                                modifier = Modifier.weight(1f)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = onDeclineOnlineDraw,
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.minimumInteractiveComponentSize().testTag("button_decline_draw")
                                ) {
                                    Text("Decline", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = BentoTextPrimary)
                                }
                                Button(
                                    onClick = onAcceptOnlineDraw,
                                    colors = ButtonDefaults.buttonColors(containerColor = BentoPrimary),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.minimumInteractiveComponentSize().testTag("button_accept_draw")
                                ) {
                                    Text("Accept", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }
                        }
                    }
                }
            }

            // MCTS Collective Intelligence Bar / Commentary
            if (uiState.lastAiCommentary != null && !uiState.gameState.isGameOver) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(BentoPrimaryContainer.copy(alpha = 0.7f))
                        .border(1.dp, BentoPrimary.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Hub,
                                contentDescription = null,
                                tint = BentoPrimaryDark,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = uiState.lastAiCommentary,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = BentoPrimaryDark,
                                maxLines = 1
                            )
                        }

                        if (uiState.lastAiResult?.cloudPriorsFound == true) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(BentoPrimaryDark)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "FIREBASE PRIORS",
                                    fontSize = 7.5.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }

            // Mystic Bonus Move Banner (after Illusionist swap with friendly Mystic)
            if (uiState.gameState.pendingBonusMoveCoord != null && !uiState.isAiThinking && !uiState.gameState.isGameOver) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(BentoPrimaryContainer)
                        .border(1.dp, BentoPrimary, RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoFixHigh,
                            contentDescription = "Mystic Bonus",
                            tint = BentoPrimaryDark,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Mystic Bonus Move (${uiState.gameState.pendingBonusMoveCoord.notation}): Tap diagonal square or Skip",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = BentoPrimaryDark
                        )
                    }
                    Button(
                        onClick = onPassMysticBonusMove,
                        colors = ButtonDefaults.buttonColors(containerColor = BentoPrimaryDark),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        modifier = Modifier.height(26.dp).testTag("button_pass_bonus_move")
                    ) {
                        Text("Skip Bonus", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }

            // Claim 50-Move Draw Action Banner
            if (uiState.gameState.canClaimFiftyMoveDraw && !uiState.isAiThinking) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFFFF8E1))
                        .border(1.dp, Color(0xFFFFA000), RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "50-Move Draw Available (${uiState.gameState.halfMoveClock / 2} moves without capture/promo/draft)",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFE65100),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = onClaimFiftyMoveDraw,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE65100)),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        modifier = Modifier.height(26.dp).testTag("button_claim_fifty_draw")
                    ) {
                        Text("Claim Draw", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }

            // All Mighty / The Mimic Transform & Cooldown Banner
            val selectedPiece = uiState.selectedCoord?.let { uiState.gameState.board[it] }
            val canTransformSelected = selectedPiece != null &&
                selectedPiece.type == PieceType.ALMIGHTY &&
                selectedPiece.faction == uiState.gameState.activeFaction &&
                !uiState.isAiThinking &&
                !uiState.gameState.isGameOver &&
                !selectedPiece.isStationary &&
                uiState.availableAlmightyTransforms.isNotEmpty()

            if (selectedPiece != null &&
                selectedPiece.type == PieceType.ALMIGHTY &&
                selectedPiece.faction == uiState.gameState.activeFaction &&
                !uiState.isAiThinking &&
                !uiState.gameState.isGameOver
            ) {
                val formName = if (uiState.gameState.isTournamentMimicMode) "The Mimic" else "All Mighty"
                if (selectedPiece.isStationary) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFFFF8E1))
                            .border(1.dp, Color(0xFFFFA000), RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.HourglassBottom,
                            contentDescription = "Crystallizing",
                            tint = Color(0xFFE65100),
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "$formName Crystallizing (${selectedPiece.stationaryTurnsRemaining} turn cooldown remaining) — cannot move or transform yet.",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFE65100)
                        )
                    }
                } else if (uiState.availableAlmightyTransforms.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(BentoPrimaryContainer)
                            .border(1.dp, BentoPrimary, RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = "Shapeshift Ready",
                                tint = BentoPrimaryDark,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "${selectedPiece.activeType.unitName}: Tap Transform (or tap piece again) to shapeshift",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = BentoPrimaryDark
                            )
                        }
                        Button(
                            onClick = onOpenAlmightyTransform,
                            colors = ButtonDefaults.buttonColors(containerColor = BentoPrimaryDark),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            modifier = Modifier
                                .height(26.dp)
                                .testTag("button_open_almighty_transform")
                        ) {
                            Text("TRANSFORM", fontSize = 9.sp, fontWeight = FontWeight.Black, color = Color.White)
                        }
                    }
                }
            }

            // Sapper Tactical Banner (Move / Plant Mine toggle + Detonate guidance)
            if (selectedPiece != null &&
                selectedPiece.activeType == PieceType.SAPPER &&
                selectedPiece.faction == uiState.gameState.activeFaction &&
                !uiState.isAiThinking &&
                !uiState.gameState.isGameOver
            ) {
                val plantMovesCount = uiState.validMovesForSelected.count { it is com.example.model.Move.PlantMine }
                val detonateMovesCount = uiState.validMovesForSelected.count { it is com.example.model.Move.DetonateMine }
                val friendlyMinesCount = uiState.gameState.friendlyMines(uiState.gameState.activeFaction).size
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFFFF3E0))
                        .border(1.dp, Color(0xFFFF6D00).copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (uiState.sapperPlantMode) {
                                "PLANT MINE ($friendlyMinesCount/2): Tap orange square"
                            } else if (detonateMovesCount > 0) {
                                "SAPPER: Move, or tap friendly mine to Detonate"
                            } else {
                                "SAPPER: 1-Step Move/Strike or Plant Mine ($friendlyMinesCount/2)"
                            },
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFE65100)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(
                            onClick = { onSetSapperPlantMode(false) },
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("button_sapper_move_mode")
                        ) {
                            Text(
                                text = "Move",
                                fontSize = 9.sp,
                                fontWeight = if (!uiState.sapperPlantMode) FontWeight.Black else FontWeight.Medium,
                                color = if (!uiState.sapperPlantMode) BentoPrimaryDark else BentoTextSecondary
                            )
                        }
                        if (plantMovesCount > 0) {
                            Button(
                                onClick = { onSetSapperPlantMode(!uiState.sapperPlantMode) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (uiState.sapperPlantMode) Color(0xFFE65100) else Color(0xFFFF8F00)
                                ),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("button_sapper_plant_mode")
                            ) {
                                Text("Plant Mine", fontSize = 9.sp, fontWeight = FontWeight.Black, color = Color.White)
                            }
                        }
                    }
                }
            }

            // Commander Tactical Banner (Brace Aura + 2-tap Command Step)
            if (selectedPiece != null &&
                selectedPiece.activeType == PieceType.COMMANDER &&
                selectedPiece.faction == uiState.gameState.activeFaction &&
                !uiState.isAiThinking &&
                !uiState.gameState.isGameOver
            ) {
                val hasCommandSteps = uiState.validMovesForSelected.any { it is com.example.model.Move.CommandReposition }
                val targetCoord = uiState.commanderTargetCoord
                if (hasCommandSteps || targetCoord != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFE0F2F1))
                            .border(1.dp, Color(0xFF00897B).copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (targetCoord != null) {
                                "COMMAND STEP (${targetCoord.notation}): Tap cyan dot, or tap ally again to select"
                            } else {
                                "COMMANDER (3×3 Brace Aura): Tap teal-ringed ally for Command Step"
                            },
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF004D40),
                            modifier = Modifier.weight(1f)
                        )
                        if (targetCoord != null) {
                            TextButton(
                                onClick = onClearCommanderTarget,
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("button_cancel_commander_step")
                            ) {
                                Text("Cancel", fontSize = 9.sp, fontWeight = FontWeight.Black, color = Color(0xFF00695C))
                            }
                        }
                    }
                }
            }

            // The Bento 21x21 Board View
            BoardView(
                state = uiState.gameState,
                selectedCoord = uiState.selectedCoord,
                validMoves = uiState.validMovesForSelected,
                draftingType = uiState.selectedDraftType,
                validDropCoords = uiState.validDropCoords,
                onSquareClicked = onSquareClicked,
                onDraftTargetClicked = onDraftTargetClicked,
                isFlipped = uiState.isBoardFlipped,
                sapperPlantMode = uiState.sapperPlantMode,
                commanderTargetCoord = uiState.commanderTargetCoord,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .padding(vertical = 2.dp)
            )

            // Self Player Bar in Online Match Mode
            if (isOnlineMatch && onlineMatch != null && !onlineMatch.isWaiting) {
                val myTurn = onlineMatch.isActive && uiState.gameState.activeFaction == uiState.humanFaction
                val myClockSec = if (uiState.humanFaction == Faction.WHITE) uiState.whiteTimeRemaining else uiState.blackTimeRemaining
                val myName = uiState.currentUserProfile?.displayName ?: "You"
                val myElo = uiState.currentUserProfile?.elo ?: 1500
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (myTurn) BentoPrimaryContainer.copy(alpha = 0.65f) else BentoSurface)
                        .border(1.dp, if (myTurn) BentoPrimary else BentoBorder, RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(if (uiState.humanFaction == Faction.WHITE) Color.White else Color(0xFF1F1F24))
                                .border(1.dp, BentoBorder, CircleShape)
                        )
                        Text(
                            text = "$myName ($myElo)",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = BentoTextPrimary
                        )
                        if (myTurn) {
                            Text(
                                text = "• YOUR TURN",
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Black,
                                color = BentoPrimary
                            )
                        }
                    }

                    if (myClockSec != null) {
                        Text(
                            text = String.format("%02d:%02d", myClockSec / 60, myClockSec % 60),
                            fontSize = 10.5.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            color = if (myClockSec <= 30) BentoError else BentoTextPrimary
                        )
                    }
                }
            }

            // Bento Compartment: Treasury + Barracks Pool + Action status
            BarracksDock(
                state = uiState.gameState,
                selectedDraftType = uiState.selectedDraftType,
                onSelectDraftType = onSelectDraftType,
                onOpenCodexForType = onOpenCodexForType,
                onOpenMercenaryRoster = onOpenMercenaryRoster,
                onOpenMercenaryDetail = onOpenMercenaryDetail,
                canDraftThisTurn = uiState.canDraftNow,
                canTransformSelected = canTransformSelected,
                onOpenAlmightyTransform = onOpenAlmightyTransform
            )

            // Scrollable Game Log View for match event chronicle & rule triggers
            GameLogView(
                logs = uiState.gameState.gameLogs,
                isExpandedDefault = false,
                modifier = Modifier.fillMaxWidth().testTag("game_log_container")
            )

            // Bento Footer: SS-FEN & Cloud Status
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(BentoSurfaceVariant)
                    .border(1.dp, BentoBorder, RoundedCornerShape(14.dp))
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "FIREBASE MINIMAX",
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = BentoPrimary
                        )
                        Text(
                            text = "• COPY FEN",
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = BentoTextSecondary
                        )
                    }

                    val fenNotation = uiState.gameState.toSsFen()
                    Text(
                        text = fenNotation.take(26) + if (fenNotation.length > 26) "..." else "",
                        fontSize = 8.5.sp,
                        fontFamily = FontFamily.Monospace,
                        color = BentoTextSecondary,
                        modifier = Modifier.clickable {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val clip = ClipData.newPlainText("SS-FEN", fenNotation)
                            clipboard.setPrimaryClip(clip)
                            Toast.makeText(context, "SS-FEN copied to clipboard!", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            }
        }
    }

    // In-game pause / action menu modal
    if (showPauseMenu) {
        AlertDialog(
            onDismissRequest = { showPauseMenu = false },
            containerColor = BentoSurface,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    text = "MATCH OPTIONS",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp,
                    color = BentoPrimary
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isOnlineMatch && onlineMatch != null) {
                        if (onlineMatch.isActive) {
                            val alreadyOffered = onlineMatch.drawOfferedByUid == currentUid
                            Button(
                                onClick = {
                                    showPauseMenu = false
                                    onOfferOnlineDraw()
                                },
                                enabled = !alreadyOffered,
                                colors = ButtonDefaults.buttonColors(containerColor = BentoPrimaryContainer),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().testTag("menu_offer_draw")
                            ) {
                                Icon(imageVector = Icons.Default.Handshake, contentDescription = null, tint = BentoPrimaryDark)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    if (alreadyOffered) "Draw Offer Sent" else "Offer Draw",
                                    color = BentoPrimaryDark,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Button(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("Room Code", onlineMatch.roomCode))
                                Toast.makeText(context, "Room code ${onlineMatch.roomCode} copied!", Toast.LENGTH_SHORT).show()
                                showPauseMenu = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = BentoSurfaceVariant),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("menu_copy_room_code")
                        ) {
                            Icon(imageVector = Icons.Default.ContentCopy, contentDescription = null, tint = BentoTextPrimary)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Room Code: ${onlineMatch.roomCode}", color = BentoTextPrimary, fontWeight = FontWeight.Bold)
                        }

                        if (!uiState.gameState.isGameOver && onlineMatch.isActive) {
                            Button(
                                onClick = {
                                    showPauseMenu = false
                                    showSurrenderConfirmDialog = true
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = BentoErrorContainer),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().testTag("menu_resign_match")
                            ) {
                                Icon(imageVector = Icons.Default.Flag, contentDescription = null, tint = BentoError)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Surrender / Resign", color = BentoError, fontWeight = FontWeight.Bold)
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                showPauseMenu = false
                                onBackToOnlineLobby()
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("menu_online_lobby")
                        ) {
                            Icon(imageVector = Icons.Default.Public, contentDescription = null, tint = BentoPrimary)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Back to Online Arena", color = BentoPrimary, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Button(
                            onClick = {
                                showPauseMenu = false
                                onOpenSaveLoad()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = BentoPrimaryContainer),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("menu_save_game")
                        ) {
                            Icon(imageVector = Icons.Default.BookmarkBorder, contentDescription = null, tint = BentoPrimaryDark)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save / Load Match", color = BentoPrimaryDark, fontWeight = FontWeight.Bold)
                        }

                        if (uiState.gameMode == GameMode.PASS_AND_PLAY) {
                            Button(
                                onClick = {
                                    showPauseMenu = false
                                    onUndo()
                                },
                                enabled = uiState.undoStack.isNotEmpty(),
                                colors = ButtonDefaults.buttonColors(containerColor = BentoSurfaceVariant),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().testTag("menu_undo_move")
                            ) {
                                Icon(imageVector = Icons.AutoMirrored.Filled.Undo, contentDescription = null, tint = BentoTextPrimary)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    if (uiState.undoStack.isNotEmpty()) "Undo Last Move (${uiState.undoStack.size})" else "Undo Last Move",
                                    color = BentoTextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Button(
                            onClick = {
                                showPauseMenu = false
                                onRematch()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = BentoSurfaceVariant),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("menu_restart_match")
                        ) {
                            Icon(imageVector = Icons.Default.Refresh, contentDescription = null, tint = BentoTextPrimary)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Restart Match", color = BentoTextPrimary, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = {
                                showPauseMenu = false
                                showSurrenderConfirmDialog = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = BentoErrorContainer),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("menu_resign_match")
                        ) {
                            Icon(imageVector = Icons.Default.Flag, contentDescription = null, tint = BentoError)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Surrender / Resign", color = BentoError, fontWeight = FontWeight.Bold)
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            showPauseMenu = false
                            onMainMenu()
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("menu_return_main")
                    ) {
                        Icon(imageVector = Icons.Default.Home, contentDescription = null, tint = BentoTextSecondary)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Exit to Main Menu", color = BentoTextPrimary, fontWeight = FontWeight.Bold)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPauseMenu = false }) {
                    Text("Resume Match", color = BentoPrimary, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    // Save & Load Dialog
    if (uiState.showSaveLoadDialog) {
        SaveLoadDialog(
            currentGameState = uiState.gameState,
            savedGames = savedGames,
            onSaveGame = onSaveGame,
            onLoadGame = onLoadGame,
            onDeleteGame = onDeleteSavedGame,
            onImportFen = onImportFen,
            onDismiss = onCloseSaveLoad
        )
    }

    // Almighty Shapeshift Dialog
    if (uiState.showAlmightyTransformDialog) {
        AlertDialog(
            onDismissRequest = onDismissAlmightyTransform,
            containerColor = BentoSurface,
            shape = RoundedCornerShape(24.dp),
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = "Shapeshift",
                        tint = BentoPrimary
                    )
                    val isTournament = uiState.gameState.isTournamentMimicMode
                    Text(
                        text = if (isTournament) "THE MIMIC (TOURNAMENT)" else "ALL MIGHTY (HOUSEHOLD)",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.8.sp,
                        color = BentoPrimary
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val isTournament = uiState.gameState.isTournamentMimicMode
                    Text(
                        text = if (isTournament) {
                            "Select a Barracks mercenary to mimic (Assassin excluded). Remains stationary for 2 turns after transforming; reverting to base form has no penalty."
                        } else {
                            "Select a unit class to transform into. Remains stationary for 1 turn after transforming; reverting to base form has no penalty."
                        },
                        fontSize = 12.sp,
                        color = BentoTextSecondary,
                        lineHeight = 16.sp
                    )

                    val nonNullTransforms = uiState.availableAlmightyTransforms.filterNotNull()
                    val canRevert = uiState.availableAlmightyTransforms.contains(null)

                    if (canRevert) {
                        Button(
                            onClick = { onExecuteAlmightyTransform(null) },
                            colors = ButtonDefaults.buttonColors(containerColor = BentoPrimaryContainer),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("almighty_revert_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Restore,
                                contentDescription = null,
                                tint = BentoPrimaryDark,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Revert to Base Form (M)",
                                color = BentoPrimaryDark,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                    ) {
                        androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                            columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(3),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(nonNullTransforms.size) { idx ->
                                val target = nonNullTransforms[idx]
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = BentoSurfaceVariant),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onExecuteAlmightyTransform(target) }
                                        .testTag("almighty_transform_${target.code}")
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 8.dp, horizontal = 4.dp)
                                    ) {
                                        Icon(
                                            imageVector = getPieceIcon(target),
                                            contentDescription = target.displayName,
                                            tint = BentoPrimary,
                                            modifier = Modifier.size(24.dp)
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = target.code.toString(),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Black,
                                            color = BentoTextPrimary
                                        )
                                        Text(
                                            text = target.unitName,
                                            fontSize = 9.sp,
                                            color = BentoTextSecondary,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onDismissAlmightyTransform) {
                    Text("Cancel", color = BentoTextSecondary, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    // Surrender Confirmation Dialog
    if (showSurrenderConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showSurrenderConfirmDialog = false },
            containerColor = BentoSurface,
            shape = RoundedCornerShape(24.dp),
            icon = {
                Icon(
                    imageVector = Icons.Default.Flag,
                    contentDescription = "Surrender",
                    tint = BentoError,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = {
                Text(
                    text = "CONFIRM SURRENDER",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.8.sp,
                    color = BentoError
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Are you sure you want to surrender this match?",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = BentoTextPrimary
                    )
                    Text(
                        text = "Conceding will immediately end the match in defeat and update your Firestore Elo rating upon confirmation.",
                        fontSize = 11.5.sp,
                        color = BentoTextSecondary,
                        lineHeight = 16.sp
                    )
                    val currentElo = uiState.currentUserProfile?.elo ?: 1500
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(BentoErrorContainer.copy(alpha = 0.5f))
                            .border(1.dp, BentoError.copy(alpha = 0.3f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "Current Rating: $currentElo • Estimated Deduction: ~24 ELO",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = BentoError
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSurrenderConfirmDialog = false
                        onConfirmSurrender()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BentoError),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("confirm_surrender_button")
                ) {
                    Text("Surrender & Update Elo", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showSurrenderConfirmDialog = false },
                    modifier = Modifier.testTag("cancel_surrender_button")
                ) {
                    Text("Keep Playing", color = BentoTextSecondary, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    // Match End Dialog
    if (uiState.showEndDialog) {
        val rematchOfferedByMe = isOnlineMatch && onlineMatch?.rematchOfferedByUid == currentUid && !currentUid.isNullOrBlank()
        val rematchOfferedByOpp = isOnlineMatch && !onlineMatch?.rematchOfferedByUid.isNullOrBlank() && onlineMatch?.rematchOfferedByUid != currentUid
        MatchEndDialog(
            state = uiState.gameState,
            onRematch = if (isOnlineMatch) onBackToOnlineLobby else onRematch,
            onMainMenu = onMainMenu,
            isOnlineMode = isOnlineMatch || uiState.isOnlineUser,
            eloDelta = uiState.onlineEloDelta,
            currentElo = uiState.currentUserProfile?.elo,
            onlineMctsTrained = true,
            rematchOfferedByMe = rematchOfferedByMe,
            rematchOfferedByOpponent = rematchOfferedByOpp,
            onOfferOrAcceptRematch = onOfferOrAcceptOnlineRematch
        )
    }
}
