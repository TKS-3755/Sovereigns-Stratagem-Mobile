package com.example.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.Faction
import com.example.ui.theme.*
import com.example.viewmodel.TurnTimer

/**
 * Visual Turn Timer component that limits move decision time,
 * displaying an animated progress bar, seconds countdown, and a dynamic 3-phase
 * visual warning alert (Normal -> Low Time Warning -> Critical Siren Danger).
 */
@Composable
fun TurnTimerComponent(
    turnTimerSetting: TurnTimer,
    turnTimeRemaining: Int?,
    activeFaction: Faction,
    isAiThinking: Boolean = false,
    isGameOver: Boolean = false,
    onChangeTurnTimer: ((TurnTimer) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (turnTimerSetting == TurnTimer.OFF || turnTimeRemaining == null || isGameOver) {
        return
    }

    val totalSeconds = turnTimerSetting.seconds ?: 30
    val remaining = turnTimeRemaining.coerceIn(0, totalSeconds)
    val progress = (remaining.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)

    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(durationMillis = 600, easing = LinearEasing),
        label = "timer_progress"
    )

    val isCritical = remaining in 1..5
    val isWarning = remaining in 6..10

    // Pulsing animations for warning and critical states
    val infiniteTransition = rememberInfiniteTransition(label = "turn_timer_warning")
    val criticalPulseScale by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "critical_pulse"
    )
    val criticalGlowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "critical_glow"
    )

    val warningPulseScale by infiniteTransition.animateFloat(
        initialValue = 0.98f,
        targetValue = 1.02f,
        animationSpec = infiniteRepeatable(
            animation = tween(700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "warning_pulse"
    )

    // Dynamic color theme based on urgency
    val alertColor = when {
        isCritical -> BentoError
        isWarning -> Color(0xFFFFA000) // Vibrant Amber
        activeFaction == Faction.WHITE -> BentoPrimary
        else -> BentoPrimaryDark
    }

    val containerBgBrush = when {
        isCritical -> Brush.horizontalGradient(
            listOf(
                Color(0xFFFFEBEE).copy(alpha = criticalGlowAlpha),
                Color(0xFFFFCDD2).copy(alpha = 0.95f)
            )
        )
        isWarning -> Brush.horizontalGradient(
            listOf(
                Color(0xFFFFF8E1),
                Color(0xFFFFECB3)
            )
        )
        else -> Brush.horizontalGradient(
            listOf(
                BentoSurface,
                BentoSurfaceVariant
            )
        )
    }

    val borderColor = when {
        isCritical -> BentoError.copy(alpha = criticalGlowAlpha)
        isWarning -> Color(0xFFFFA000)
        else -> BentoBorder
    }

    val scaleModifier = when {
        isCritical -> Modifier.scale(criticalPulseScale)
        isWarning -> Modifier.scale(warningPulseScale)
        else -> Modifier
    }

    var showSelectorMenu by remember { mutableStateOf(false) }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .then(scaleModifier)
            .testTag("turn_timer_container")
            .border(
                width = if (isCritical) 2.dp else if (isWarning) 1.5.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(16.dp)
            )
            .shadow(
                elevation = if (isCritical) 6.dp else if (isWarning) 3.dp else 1.dp,
                shape = RoundedCornerShape(16.dp)
            ),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = RoundedCornerShape(16.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(containerBgBrush)
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Header Row: Timer Label / Urgent Warning & Countdown Clock
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left: Status Badge / Warning Icon
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(alertColor.copy(alpha = if (isCritical) 1f else 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = when {
                                    isCritical -> Icons.Default.Alarm
                                    isWarning -> Icons.Default.HourglassTop
                                    else -> Icons.Default.Timer
                                },
                                contentDescription = "Turn Timer",
                                tint = if (isCritical) Color.White else alertColor,
                                modifier = Modifier.size(13.dp)
                            )
                        }

                        Column {
                            Text(
                                text = when {
                                    isCritical -> "CRITICAL: TIME EXPIRING!"
                                    isWarning -> "DECISION TIME LOW"
                                    isAiThinking -> "AI DECISION TURN"
                                    else -> "MOVE DECISION TIME"
                                },
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.6.sp,
                                color = if (isCritical) BentoError else if (isWarning) Color(0xFFE65100) else BentoTextPrimary
                            )

                            Text(
                                text = "${activeFaction.displayName}'s turn (${turnTimerSetting.shortLabel} limit)",
                                fontSize = 7.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isCritical) BentoError.copy(alpha = 0.8f) else BentoTextSecondary
                            )
                        }
                    }

                    // Right: Big Countdown Badge & Settings Pill
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Countdown Number Badge
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isCritical) BentoError else alertColor.copy(alpha = 0.18f))
                                .border(
                                    width = 1.dp,
                                    color = if (isCritical) BentoError else alertColor.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                                .testTag("turn_timer_countdown")
                        ) {
                            Text(
                                text = if (remaining < 10) "0${remaining}s" else "${remaining}s",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.5.sp,
                                color = if (isCritical) Color.White else alertColor
                            )
                        }

                        // Option to toggle / switch turn timer on the fly
                        if (onChangeTurnTimer != null) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(BentoSurfaceVariant)
                                    .clickable { showSelectorMenu = true }
                                    .padding(horizontal = 5.dp, vertical = 2.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Tune,
                                        contentDescription = "Change Turn Timer",
                                        tint = BentoTextSecondary,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text(
                                        text = turnTimerSetting.shortLabel,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = BentoTextSecondary
                                    )
                                }

                                DropdownMenu(
                                    expanded = showSelectorMenu,
                                    onDismissRequest = { showSelectorMenu = false }
                                ) {
                                    TurnTimer.entries.forEach { option ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = option.displayName,
                                                    fontSize = 11.sp,
                                                    fontWeight = if (option == turnTimerSetting) FontWeight.Black else FontWeight.Normal
                                                )
                                            },
                                            onClick = {
                                                onChangeTurnTimer(option)
                                                showSelectorMenu = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Progress Bar: Linear Animated Depletion Gauge
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(
                            if (isCritical) BentoError.copy(alpha = 0.2f)
                            else if (isWarning) Color(0x33FFA000)
                            else BentoSurfaceVariant
                        )
                ) {
                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(3.dp)),
                        color = alertColor,
                        trackColor = Color.Transparent,
                        strokeCap = StrokeCap.Round
                    )
                }
            }
        }
    }
}
