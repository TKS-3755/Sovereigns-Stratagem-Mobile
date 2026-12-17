package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.Faction
import com.example.model.FrontierTideEngine
import com.example.model.FrontierTidePhase
import com.example.model.GameState
import com.example.ui.theme.*

data class TideVisualStyle(
    val containerColor: Color,
    val accentColor: Color,
    val contentColor: Color,
    val icon: ImageVector,
    val kindLabel: String
)

fun tideStyleFor(phase: FrontierTidePhase, enabled: Boolean): TideVisualStyle {
    if (!enabled) {
        return TideVisualStyle(
            containerColor = BentoSurfaceVariant,
            accentColor = BentoTextSecondary,
            contentColor = BentoTextSecondary,
            icon = Icons.Default.WaterDrop,
            kindLabel = "DISABLED"
        )
    }
    return when (phase) {
        FrontierTidePhase.CALM_OPENING,
        FrontierTidePhase.CALM_BREAK -> TideVisualStyle(
            containerColor = BentoSurfaceVariant,
            accentColor = BentoPrimary,
            contentColor = BentoTextPrimary,
            icon = Icons.Default.Waves,
            kindLabel = "NEUTRAL"
        )
        FrontierTidePhase.BUFF_A_TAILWIND -> TideVisualStyle(
            containerColor = Color(0xFFE0F7FA),
            accentColor = Color(0xFF00838F),
            contentColor = Color(0xFF004D40),
            icon = Icons.Default.Air,
            kindLabel = "BUFF A"
        )
        FrontierTidePhase.NERF_A_MIRE -> TideVisualStyle(
            containerColor = Color(0xFFFFF3E0),
            accentColor = Color(0xFFE65100),
            contentColor = Color(0xFFBF360C),
            icon = Icons.Default.HourglassBottom,
            kindLabel = "NERF A"
        )
        FrontierTidePhase.BUFF_B_GOLDEN_TIDE -> TideVisualStyle(
            containerColor = Color(0xFFFFF8E1),
            accentColor = Color(0xFFF57F17),
            contentColor = Color(0xFF5D4037),
            icon = Icons.Default.AutoAwesome,
            kindLabel = "BUFF B"
        )
        FrontierTidePhase.NERF_B_FROSTLOCK -> TideVisualStyle(
            containerColor = Color(0xFFE3F2FD),
            accentColor = Color(0xFF1565C0),
            contentColor = Color(0xFF0D47A1),
            icon = Icons.Default.AcUnit,
            kindLabel = "NERF B"
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FrontierTideHud(
    state: GameState,
    modifier: Modifier = Modifier
) {
    var showAlmanac by remember { mutableStateOf(false) }
    val status = state.currentTideStatus
    val style = tideStyleFor(status.phase, status.enabled)

    val whiteMines = state.friendlyMines(Faction.WHITE).size
    val blackMines = state.friendlyMines(Faction.BLACK).size

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable { showAlmanac = true }
            .testTag("frontier_tide_hud"),
        shape = RoundedCornerShape(14.dp),
        color = style.containerColor,
        border = BorderStroke(1.dp, style.accentColor.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 5.dp),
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
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(style.accentColor.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = style.icon,
                        contentDescription = status.phase.displayName,
                        tint = style.accentColor,
                        modifier = Modifier.size(13.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(style.accentColor)
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = style.kindLabel,
                                fontSize = 7.5.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.White
                            )
                        }
                        Text(
                            text = if (status.enabled) status.phase.displayName else "River Tides Disabled",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            color = style.contentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (status.enabled && status.ply >= FrontierTideEngine.OPENING_END_PLY) {
                            Text(
                                text = "• C${status.cycleIndex + 1}",
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = style.accentColor
                            )
                        }
                    }

                    Text(
                        text = if (status.enabled) {
                            "Ply ${status.ply} • ${status.pliesRemainingInPhase}p left -> ${status.nextPhase.shortLabel} (Ply ${status.nextTransitionPly})"
                        } else {
                            "Standard Rows 10–12 River rules • Mines: W $whiteMines/2 | B $blackMines/2"
                        },
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Medium,
                        color = style.contentColor.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (whiteMines > 0 || blackMines > 0) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFFD32F2F).copy(alpha = 0.14f))
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "M $whiteMines:$blackMines",
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFFB71C1C)
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = "Open Frontier Tide Almanac",
                    tint = style.accentColor,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }

    if (showAlmanac) {
        ModalBottomSheet(
            onDismissRequest = { showAlmanac = false },
            containerColor = BentoSurface,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "FRONTIER RIVER TIDES",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.8.sp,
                            color = BentoPrimary
                        )
                        Text(
                            text = "Deterministic Zero-RNG Cycle on Rows 10–12",
                            fontSize = 11.sp,
                            color = BentoTextSecondary
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = style.containerColor,
                        border = BorderStroke(1.dp, style.accentColor.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = if (status.enabled) "PLY ${status.ply}" else "OFF",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            color = style.accentColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                // Active Status Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = style.containerColor),
                    border = BorderStroke(1.dp, style.accentColor.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (status.enabled) {
                                "CURRENT: ${status.phase.displayName} (${status.pliesRemainingInPhase} plies left)"
                            } else {
                                "River Tides are Disabled for this Match"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black,
                            color = style.contentColor
                        )
                        Text(
                            text = if (status.enabled) status.phase.effectSummary else "Frontier River Tides are active from Ply 30 onward.",
                            fontSize = 11.sp,
                            color = style.contentColor.copy(alpha = 0.85f),
                            lineHeight = 15.sp
                        )
                        if (status.enabled && status.phase == FrontierTidePhase.BUFF_B_GOLDEN_TIDE) {
                            val wClaimed = state.goldenTideClaimedCycles.contains("W:${status.cycleIndex}")
                            val bClaimed = state.goldenTideClaimedCycles.contains("B:${status.cycleIndex}")
                            Text(
                                text = "Cycle ${status.cycleIndex + 1} +1 Seal Bounty — White: ${if (wClaimed) "Claimed" else "Available"} • Black: ${if (bClaimed) "Claimed" else "Available"}",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = style.accentColor
                            )
                        }
                    }
                }

                // Active Sapper Mines summary
                Card(
                    colors = CardDefaults.cardColors(containerColor = BentoSurfaceVariant),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Build, contentDescription = null, tint = BentoPrimaryDark, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Active Sapper Mines",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = BentoTextPrimary
                            )
                        }
                        Text(
                            text = "White $whiteMines/2 • Black $blackMines/2",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            color = BentoPrimary
                        )
                    }
                }

                Text(
                    text = "FULL CYCLE SCHEDULE (100% PERFECT INFORMATION)",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.7.sp,
                    color = BentoTextSecondary
                )

                val scheduleItems = listOf(
                    FrontierTidePhase.CALM_OPENING to "Plies 0–29 (First 15 Full Moves)",
                    FrontierTidePhase.BUFF_A_TAILWIND to "Cycle Plies +0 to +19 (20 Plies)",
                    FrontierTidePhase.NERF_A_MIRE to "Cycle Plies +20 to +39 (20 Plies)",
                    FrontierTidePhase.BUFF_B_GOLDEN_TIDE to "Cycle Plies +40 to +59 (20 Plies)",
                    FrontierTidePhase.NERF_B_FROSTLOCK to "Cycle Plies +60 to +79 (20 Plies)",
                    FrontierTidePhase.CALM_BREAK to "Cycle Plies +80 to +99 (20 Plies, then repeats)"
                )

                scheduleItems.forEach { (phase, timing) ->
                    val pStyle = tideStyleFor(phase, enabled = true)
                    val isCurrent = status.enabled && status.phase == phase
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isCurrent) pStyle.containerColor else BentoSurfaceVariant.copy(alpha = 0.55f))
                            .border(
                                width = if (isCurrent) 1.5.dp else 0.8.dp,
                                color = if (isCurrent) pStyle.accentColor else BentoBorder,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = pStyle.icon,
                            contentDescription = null,
                            tint = pStyle.accentColor,
                            modifier = Modifier.padding(top = 2.dp).size(16.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = phase.displayName,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Black,
                                    color = BentoTextPrimary
                                )
                                Text(
                                    text = timing,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = pStyle.accentColor
                                )
                            }
                            Text(
                                text = phase.effectSummary,
                                fontSize = 10.sp,
                                color = BentoTextSecondary,
                                lineHeight = 14.sp
                            )
                        }
                    }
                }

                Text(
                    text = "Tip: Friendly Commanders project a 3×3 Brace Aura shielding themselves and allies on the River from Mire, Frostlock, Golem slams, and Sapper Shrapnel.",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = BentoPrimaryDark
                )
            }
        }
    }
}
