package com.example.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.CloudBrainStats
import com.example.model.Faction
import com.example.model.GameState
import com.example.ui.theme.*

@Composable
fun GameTopBar(
    state: GameState,
    whiteTimeSeconds: Int?,
    blackTimeSeconds: Int?,
    isSoundMuted: Boolean,
    isAiThinking: Boolean,
    brainStats: CloudBrainStats,
    onToggleSound: () -> Unit,
    onUndo: () -> Unit,
    onFlipBoard: () -> Unit,
    onOpenCodex: () -> Unit,
    onOpenMenu: () -> Unit,
    canUndo: Boolean,
    onOpenMercenaryRoster: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isWhite = state.activeFaction == Faction.WHITE

    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, BentoBorder, RoundedCornerShape(20.dp)),
        colors = CardDefaults.cardColors(containerColor = BentoSurface),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            // Header Row: Title and Active Turn Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "SOVEREIGN'S STRATAGEM",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.5.sp,
                            color = BentoPrimary
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (brainStats.isOnline) BentoPrimaryContainer else BentoSurfaceVariant)
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = if (brainStats.isOnline) "CLOUD MINIMAX" else "OFFLINE MINIMAX",
                                fontSize = 7.5.sp,
                                fontWeight = FontWeight.Black,
                                color = if (brainStats.isOnline) BentoPrimaryDark else BentoTextSecondary
                            )
                        }
                    }
                    Text(
                        text = "11x11 BATTLEFIELD",
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        color = BentoTextSecondary
                    )
                }

                if (isAiThinking) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(BentoPrimary)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(10.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "MINIMAX THINKING...",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.5.sp,
                            color = Color.White
                        )
                    }
                } else {
                    // Turn Badge Pill
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (isWhite) BentoPrimaryLight else BentoPrimaryDark)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background((if (isWhite) BentoPrimaryDark else Color.White).copy(alpha = pulseAlpha))
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isWhite) "WHITE'S TURN" else "BLACK'S TURN",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.5.sp,
                            color = if (isWhite) BentoPrimaryDark else Color.White
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            HorizontalDivider(color = BentoBorderLight, thickness = 0.8.dp)
            Spacer(modifier = Modifier.height(4.dp))

            // Action Icons & Clock Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onOpenMenu,
                        modifier = Modifier.size(32.dp).testTag("button_menu")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Menu,
                            contentDescription = "Menu",
                            tint = BentoTextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onOpenCodex,
                        modifier = Modifier.size(32.dp).testTag("button_codex")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.MenuBook,
                            contentDescription = "Codex",
                            tint = BentoTextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onOpenMercenaryRoster,
                        modifier = Modifier.size(32.dp).testTag("button_mercenary_roster")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Groups,
                            contentDescription = "15 Mercenaries Roster",
                            tint = BentoPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onUndo,
                        enabled = canUndo,
                        modifier = Modifier.size(32.dp).testTag("button_undo")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Undo,
                            contentDescription = "Undo",
                            tint = if (canUndo) BentoTextPrimary else BentoTextSecondary.copy(alpha = 0.3f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Clocks or Move Tracker with 50-Move Draw clock
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (whiteTimeSeconds != null && blackTimeSeconds != null) {
                        val wMin = whiteTimeSeconds / 60
                        val wSec = whiteTimeSeconds % 60
                        val bMin = blackTimeSeconds / 60
                        val bSec = blackTimeSeconds % 60
                        Text(
                            text = "W: ${String.format("%02d:%02d", wMin, wSec)} | B: ${String.format("%02d:%02d", bMin, bSec)} (50M: ${state.halfMoveClock}/100)",
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = BentoTextSecondary
                        )
                    } else {
                        Text(
                            text = "Move ${state.fullMoveCount} • 50M Clock: ${state.halfMoveClock}/100",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (state.halfMoveClock >= 80) BentoError else BentoTextSecondary
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onFlipBoard,
                        modifier = Modifier.size(32.dp).testTag("button_flip")
                    ) {
                        Icon(
                            imageVector = Icons.Default.SwapVert,
                            contentDescription = "Flip Board",
                            tint = BentoTextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onToggleSound,
                        modifier = Modifier.size(32.dp).testTag("button_sound")
                    ) {
                        Icon(
                            imageVector = if (isSoundMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Sound",
                            tint = if (isSoundMuted) BentoTextSecondary else BentoPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
