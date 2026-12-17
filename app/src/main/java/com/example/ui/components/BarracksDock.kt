package com.example.ui.components

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.Faction
import com.example.model.GameState
import com.example.model.PieceType
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val HOLD_INFO_DURATION_MS = 3000L
private const val HOLD_INFO_GRACE_MS = 120L

@Composable
fun BarracksDock(
    state: GameState,
    selectedDraftType: PieceType?,
    onSelectDraftType: (PieceType?) -> Unit,
    onOpenCodexForType: (PieceType) -> Unit = {},
    onOpenMercenaryRoster: (PieceType?) -> Unit = {},
    onOpenMercenaryDetail: (PieceType) -> Unit = {},
    canDraftThisTurn: Boolean = true,
    canTransformSelected: Boolean = false,
    onOpenAlmightyTransform: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val activeFaction = state.activeFaction
    val sealsRemaining = state.getSeals(activeFaction)
    val isWhite = activeFaction == Faction.WHITE

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(174.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Bento Cell 1 (Left, Span 2 Rows): Treasury & Call to Arms
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .shadow(1.dp, RoundedCornerShape(24.dp))
                .clip(RoundedCornerShape(24.dp))
                .background(BentoPrimaryContainer)
                .border(1.dp, BentoBorder, RoundedCornerShape(24.dp))
                .padding(12.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "TREASURY",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            color = BentoTextSecondary
                        )
                        Text(
                            text = "$sealsRemaining/${com.example.model.Coordinate.MAX_SEALS}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black,
                            color = BentoPrimary
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // 8 Seal tokens rendered in two clean rows of 4
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (row in 0..1) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                for (col in 1..4) {
                                    val i = row * 4 + col
                                    val isAvailable = i <= sealsRemaining
                                    Box(
                                        modifier = Modifier
                                            .size(19.dp)
                                            .clip(CircleShape)
                                            .background(if (isAvailable) BentoPrimary else BentoBorder.copy(alpha = 0.5f))
                                            .border(1.2.dp, Color.White, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (isWhite) "W" else "B",
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isAvailable) Color.White else BentoTextSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Call to Arms Button
                val hasAvailablePool = state.barracksPool.any { it.value > 0 }
                val canCallToArms = selectedDraftType != null ||
                    (canDraftThisTurn && sealsRemaining > 0 && hasAvailablePool)

                Button(
                    onClick = {
                        if (selectedDraftType != null) {
                            onSelectDraftType(null)
                        } else if (canDraftThisTurn && sealsRemaining > 0) {
                            val firstAvailable = state.barracksPool.entries.firstOrNull { it.value > 0 }?.key
                            if (firstAvailable != null) {
                                onSelectDraftType(firstAvailable)
                            }
                        }
                    },
                    enabled = canCallToArms,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BentoPrimary,
                        disabledContainerColor = BentoBorder
                    ),
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("button_call_to_arms")
                ) {
                    Text(
                        text = if (selectedDraftType != null) "CANCEL DRAFT" else "CALL TO ARMS",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        color = Color.White
                    )
                }
            }
        }

        // Bento Column 2 (Right): 2 stacked cards (Barracks Pool + Action Maneuver)
        Column(
            modifier = Modifier
                .weight(1.15f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Bento Cell 2: Barracks Pool Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1.42f)
                    .shadow(1.dp, RoundedCornerShape(20.dp))
                    .clip(RoundedCornerShape(20.dp))
                    .background(BentoSurface)
                    .border(1.dp, BentoBorder, RoundedCornerShape(20.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "BARRACKS POOL",
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                                color = BentoTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (canDraftThisTurn) "Tap: Draft • Hold 3s: Info" else "Hold 3s: Unit Info",
                                fontSize = 7.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = BentoTextSecondary.copy(alpha = 0.8f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // 15 Mercenaries Roster & Stats Modal Trigger Button (48.dp touch target)
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onOpenMercenaryRoster(null) }
                                .testTag("button_open_roster_dock"),
                            contentAlignment = Alignment.CenterEnd
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(BentoPrimaryContainer)
                                    .padding(horizontal = 6.dp, vertical = 3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = "Roster",
                                    tint = BentoPrimaryDark,
                                    modifier = Modifier.size(10.dp)
                                )
                                Text(
                                    text = "17 ROSTER",
                                    fontSize = 7.5.sp,
                                    fontWeight = FontWeight.Black,
                                    color = BentoPrimaryDark
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for ((type, count) in state.barracksPool) {
                            val isSelected = selectedDraftType == type
                            val canDraftUnit = canDraftThisTurn && count > 0 && sealsRemaining > 0

                            BarracksUnitSlot(
                                type = type,
                                count = count,
                                isSelected = isSelected,
                                canDraftUnit = canDraftUnit,
                                onSelectDraftType = onSelectDraftType,
                                onOpenMercenaryDetail = onOpenMercenaryDetail,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Bento Cell 3: Action / Maneuver Status Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.82f)
                    .shadow(1.dp, RoundedCornerShape(20.dp))
                    .clip(RoundedCornerShape(20.dp))
                    .background(BentoPrimaryDark)
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val showTransformAction = canTransformSelected && selectedDraftType == null
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ACTION",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 1.sp,
                            color = Color.White.copy(alpha = 0.7f)
                        )
                        Text(
                            text = when {
                                selectedDraftType != null -> "Drop ${selectedDraftType.unitName}"
                                showTransformAction -> "Shapeshift Ready"
                                else -> "Maneuver"
                            },
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (showTransformAction) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White)
                                .clickable { onOpenAlmightyTransform() }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("button_dock_transform"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "TRANSFORM",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Black,
                                color = BentoPrimaryDark
                            )
                        }
                    } else if (selectedDraftType != null) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .clickable { onOpenMercenaryDetail(selectedDraftType) }
                                .testTag("button_inspect_selected_draft"),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = "Inspect ${selectedDraftType.unitName}",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BarracksUnitSlot(
    type: PieceType,
    count: Int,
    isSelected: Boolean,
    canDraftUnit: Boolean,
    onSelectDraftType: (PieceType?) -> Unit,
    onOpenMercenaryDetail: (PieceType) -> Unit,
    modifier: Modifier = Modifier
) {
    val currentIsSelected by rememberUpdatedState(isSelected)
    val currentCanDraftUnit by rememberUpdatedState(canDraftUnit)
    val currentOnSelectDraftType by rememberUpdatedState(onSelectDraftType)
    val currentOnOpenDetail by rememberUpdatedState(onOpenMercenaryDetail)
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val interactionSource = remember { MutableInteractionSource() }
    var holdProgress by remember { mutableFloatStateOf(0f) }

    val slotBackground = when {
        isSelected -> BentoPrimaryLight
        holdProgress > 0f -> BentoPrimaryContainer.copy(alpha = 0.55f)
        else -> Color.Transparent
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(slotBackground)
            .then(
                if (isSelected) {
                    Modifier.border(1.dp, BentoPrimary, RoundedCornerShape(10.dp))
                } else {
                    Modifier
                }
            )
            .indication(interactionSource, LocalIndication.current)
            .semantics(mergeDescendants = true) {
                onClick(
                    label = if (canDraftUnit) "Draft ${type.unitName}" else "${type.unitName} unavailable"
                ) {
                    if (currentCanDraftUnit) {
                        currentOnSelectDraftType(if (currentIsSelected) null else type)
                        true
                    } else {
                        false
                    }
                }
                onLongClick(label = "Hold 3 seconds to inspect ${type.unitName}") {
                    currentOnOpenDetail(type)
                    true
                }
            }
            .pointerInput(type) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val press = PressInteraction.Press(down.position)
                    interactionSource.tryEmit(press)

                    var holdCompleted = false
                    val holdJob = scope.launch {
                        delay(HOLD_INFO_GRACE_MS)
                        val startTime = SystemClock.uptimeMillis()
                        val animWindow = (HOLD_INFO_DURATION_MS - HOLD_INFO_GRACE_MS).toFloat()
                        while (isActive) {
                            val elapsed = SystemClock.uptimeMillis() - startTime
                            val progress = (elapsed / animWindow).coerceIn(0f, 1f)
                            holdProgress = progress
                            if (progress >= 1f) {
                                holdCompleted = true
                                holdProgress = 0f
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                currentOnOpenDetail(type)
                                break
                            }
                            delay(16L)
                        }
                    }

                    val up = waitForUpOrCancellation()
                    holdJob.cancel()
                    holdProgress = 0f
                    if (up != null) {
                        interactionSource.tryEmit(PressInteraction.Release(press))
                        if (!holdCompleted) {
                            up.consume()
                            if (currentCanDraftUnit) {
                                currentOnSelectDraftType(if (currentIsSelected) null else type)
                            }
                        }
                    } else {
                        interactionSource.tryEmit(PressInteraction.Cancel(press))
                    }
                }
            }
            .padding(horizontal = 2.dp, vertical = 2.dp)
            .testTag("barracks_unit_${type.name}")
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .alpha(if (canDraftUnit || isSelected || holdProgress > 0f) 1f else 0.55f),
            contentAlignment = Alignment.Center
        ) {
            if (holdProgress > 0f) {
                val trackColor = BentoBorder.copy(alpha = 0.45f)
                val arcColor = if (isSelected) Color.White else BentoPrimary
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                    drawArc(
                        color = trackColor,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = stroke
                    )
                    drawArc(
                        color = arcColor,
                        startAngle = -90f,
                        sweepAngle = 360f * holdProgress,
                        useCenter = false,
                        style = stroke
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            isSelected -> BentoPrimary
                            canDraftUnit -> BentoPrimaryContainer
                            else -> BentoSurfaceVariant
                        }
                    )
                    .testTag("barracks_unit_icon_${type.name}"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = getPieceIcon(type),
                    contentDescription = type.unitName,
                    tint = when {
                        isSelected -> Color.White
                        canDraftUnit -> BentoPrimaryDark
                        else -> BentoTextSecondary
                    },
                    modifier = Modifier.size(14.dp)
                )
            }
        }

        Text(
            text = if (holdProgress > 0f) "INFO ${(holdProgress * 100).toInt()}%" else "$count/4",
            fontSize = if (holdProgress > 0f) 7.sp else 8.sp,
            fontWeight = FontWeight.Bold,
            color = when {
                holdProgress > 0f -> BentoPrimaryDark
                count == 0 -> BentoError
                canDraftUnit || isSelected -> BentoTextPrimary
                else -> BentoTextSecondary
            },
            maxLines = 1
        )
    }
}

