package com.example.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.*
import com.example.ui.theme.*
import com.example.viewmodel.TurnTimer

/**
 * Visual Turn Indicator component highlighting active turn initiative,
 * turn structure options (Maneuver, Call to Arms, or Skill), Draft Seals count,
 * move ply/clock, and ruleset status (Check, Immobilization, Draw countdown).
 */
@Composable
fun TurnIndicator(
    state: GameState,
    turnTimerSetting: TurnTimer = TurnTimer.OFF,
    turnTimeRemaining: Int? = null,
    isAiThinking: Boolean = false,
    modifier: Modifier = Modifier
) {
    val isWhite = state.activeFaction == Faction.WHITE
    val activeSeals = state.getSeals(state.activeFaction)
    val hasSeals = activeSeals > 0
    val isCheck = state.status == GameStatus.CHECK
    val isGameOver = state.isGameOver

    val isTurnTimerActive = turnTimerSetting != TurnTimer.OFF && turnTimeRemaining != null && !isGameOver
    val isCritical = isTurnTimerActive && (turnTimeRemaining ?: 30) <= 5
    val isWarning = isTurnTimerActive && (turnTimeRemaining ?: 30) in 6..10

    // Pulsing initiative glow animation
    val infiniteTransition = rememberInfiniteTransition(label = "turn_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.95f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_alpha"
    )

    // Animated container colors based on active faction
    val targetBgGradient = when {
        isGameOver -> listOf(BentoSurface, BentoSurfaceVariant)
        isCheck -> listOf(Color(0xFFFFF3F3), Color(0xFFFFEBEE))
        isWhite -> listOf(Color(0xFFFAF9F6), Color(0xFFF3EDF7))
        else -> listOf(Color(0xFF2C2738), Color(0xFF1E1B24))
    }

    val targetBorderColor = when {
        isGameOver -> BentoBorder
        isCheck -> BentoError
        isWhite -> BentoPrimary.copy(alpha = 0.6f)
        else -> BentoPrimaryDark
    }

    val textColor = when {
        isGameOver -> BentoTextPrimary
        isCheck -> BentoError
        isWhite -> BentoTextPrimary
        else -> Color(0xFFEDE7F6)
    }

    val subTextColor = when {
        isGameOver -> BentoTextSecondary
        isCheck -> BentoError.copy(alpha = 0.85f)
        isWhite -> BentoTextSecondary
        else -> Color(0xFFB39DDB)
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("turn_indicator_card")
            .border(
                width = if (isCheck) 1.5.dp else 1.dp,
                color = targetBorderColor,
                shape = RoundedCornerShape(16.dp)
            )
            .shadow(if (isCheck) 4.dp else 2.dp, RoundedCornerShape(16.dp)),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = RoundedCornerShape(16.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.horizontalGradient(targetBgGradient))
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Top Row: Faction Turn Crest & Status / Move Count
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left: Active Faction Badge
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Faction Crest Token with pulsing halo
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .scale(if (!isGameOver) pulseScale else 1f)
                                .clip(CircleShape)
                                .background(
                                    if (isWhite) Color.White else Color(0xFF151022)
                                )
                                .border(
                                    width = 1.5.dp,
                                    color = if (isCheck) BentoError else if (isWhite) BentoPrimary else Color(0xFFD0BCFF),
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isWhite) Icons.Default.WbSunny else Icons.Default.Shield,
                                contentDescription = if (isWhite) "White Faction" else "Black Faction",
                                tint = if (isCheck) BentoError else if (isWhite) BentoPrimary else Color(0xFFD0BCFF),
                                modifier = Modifier.size(13.dp)
                            )
                        }

                        Column {
                            AnimatedContent(
                                targetState = if (isGameOver) "GAME OVER" else if (isWhite) "WHITE TO MOVE" else "BLACK TO MOVE",
                                transitionSpec = {
                                    (slideInVertically { height -> height } + fadeIn())
                                        .togetherWith(slideOutVertically { height -> -height } + fadeOut())
                                },
                                label = "turn_title"
                            ) { titleText ->
                                Text(
                                    text = titleText,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 0.6.sp,
                                    color = textColor
                                )
                            }

                            Text(
                                text = "Move ${state.fullMoveCount} • Ply ${state.moveHistory.size + 1}",
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = subTextColor
                            )
                        }
                    }

                    // Right: Action / Check / AI Thinking Badge
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (isAiThinking) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(BentoPrimary)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        strokeWidth = 1.5.dp,
                                        modifier = Modifier.size(9.dp)
                                    )
                                    Text(
                                        text = "CALCULATING",
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Black,
                                        color = Color.White
                                    )
                                }
                            }
                        } else if (isCheck) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(BentoError)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Warning,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(10.dp)
                                    )
                                    Text(
                                        text = "CHECK!",
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.Black,
                                        color = Color.White
                                    )
                                }
                            }
                        } else if (!isGameOver) {
                            // Turn Countdown Clock & Draft Seals Indicators
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (isTurnTimerActive) {
                                    val timerBg = when {
                                        isCritical -> BentoError
                                        isWarning -> Color(0xFFFFA000)
                                        isWhite -> Color(0x186750A4)
                                        else -> Color(0x33D0BCFF)
                                    }
                                    val timerTextColor = when {
                                        isCritical || isWarning -> Color.White
                                        isWhite -> BentoPrimary
                                        else -> Color(0xFFD0BCFF)
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(timerBg)
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isCritical) Icons.Default.Alarm else Icons.Default.Timer,
                                            contentDescription = "Turn Clock",
                                            tint = timerTextColor,
                                            modifier = Modifier.size(11.dp)
                                        )
                                        Text(
                                            text = "${turnTimeRemaining}s",
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.Black,
                                            color = timerTextColor
                                        )
                                    }
                                }

                                // Turn Draft Seals Indicator
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            if (isWhite) Color(0x186750A4) else Color(0x33D0BCFF)
                                        )
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Stars,
                                        contentDescription = "Draft Seals",
                                        tint = if (hasSeals) (if (isWhite) BentoPrimary else Color(0xFFFFD54F)) else BentoTextSecondary,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text(
                                        text = "$activeSeals/${Coordinate.MAX_SEALS} SEALS",
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Black,
                                        color = if (hasSeals) textColor else subTextColor
                                    )
                                }
                            }
                        }
                    }
                }

                // Bottom Row: Turn Structure Options, Low Momentum, & Draw Clock Gauge
                if (!isGameOver) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Action choices according to ruleset
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (state.pendingBonusMoveCoord != null) {
                                ActionChoicePill(
                                    label = "Mystic Bonus (${state.pendingBonusMoveCoord.notation})",
                                    icon = Icons.Default.AutoFixHigh,
                                    isAvailable = true,
                                    isWhite = isWhite
                                )
                            } else {
                                Text(
                                    text = "Action:",
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = subTextColor
                                )

                                ActionChoicePill(
                                    label = "Maneuver / Skill",
                                    icon = Icons.Default.Navigation,
                                    isAvailable = true,
                                    isWhite = isWhite
                                )

                                ActionChoicePill(
                                    label = "Call to Arms",
                                    icon = Icons.Default.GroupAdd,
                                    isAvailable = hasSeals,
                                    isWhite = isWhite
                                )
                            }
                        }

                        // Low Momentum badge + 50/80-Move Rule Ply Counter
                        val halfMoves = state.halfMoveClock
                        val isLowMomentum = state.isLowMomentum
                        val isNearDraw = halfMoves >= 100 || isLowMomentum
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (isLowMomentum) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xFFFFA000).copy(alpha = 0.22f))
                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                ) {
                                    Text(
                                        text = "LOW MOMENTUM",
                                        fontSize = 7.sp,
                                        fontWeight = FontWeight.Black,
                                        color = if (isWhite) Color(0xFFE65100) else Color(0xFFFFD54F)
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Default.Timer,
                                contentDescription = "Draw Clock",
                                tint = if (isNearDraw) BentoError else subTextColor,
                                modifier = Modifier.size(9.dp)
                            )
                            Text(
                                text = "${halfMoves}/160",
                                fontSize = 7.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isNearDraw) BentoError else subTextColor
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionChoicePill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isAvailable: Boolean,
    isWhite: Boolean
) {
    val pillBg = when {
        !isAvailable -> Color(0x10000000)
        isWhite -> Color(0x226750A4)
        else -> Color(0x33D0BCFF)
    }
    val pillTint = when {
        !isAvailable -> BentoTextSecondary.copy(alpha = 0.5f)
        isWhite -> BentoPrimary
        else -> Color(0xFFD0BCFF)
    }

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(pillBg)
            .padding(horizontal = 5.dp, vertical = 1.5.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = pillTint,
                modifier = Modifier.size(9.dp)
            )
            Text(
                text = label,
                fontSize = 7.5.sp,
                fontWeight = FontWeight.Bold,
                color = pillTint
            )
        }
    }
}
