package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.Faction
import com.example.model.GameLogEntry
import com.example.model.GameLogEventType
import com.example.ui.theme.*

@Composable
fun GameLogView(
    logs: List<GameLogEntry>,
    modifier: Modifier = Modifier,
    isExpandedDefault: Boolean = false
) {
    var isExpanded by remember { mutableStateOf(isExpandedDefault) }
    val listState = rememberLazyListState()

    // Auto-scroll to the newest log entry when a new move happens
    LaunchedEffect(logs.size) {
        if (logs.isNotEmpty()) {
            listState.animateScrollToItem(logs.size - 1)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(BentoSurface)
            .border(1.dp, BentoBorder, RoundedCornerShape(14.dp))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Header Bar / Accordion Toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { isExpanded = !isExpanded }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("game_log_header"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.List,
                        contentDescription = "Game Log",
                        tint = BentoPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "MATCH CHRONICLE & LOGS (${logs.size})",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.5.sp,
                        color = BentoPrimaryDark
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val latestLog = logs.lastOrNull()
                    if (!isExpanded && latestLog != null) {
                        Text(
                            text = "#${latestLog.moveNumber} ${latestLog.notation}",
                            fontSize = 8.5.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = BentoTextSecondary,
                            maxLines = 1
                        )
                    }

                    Icon(
                        imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = if (isExpanded) "Collapse Logs" else "Expand Logs",
                        tint = BentoPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Scrollable Game Log View
            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Divider(color = BentoBorderLight, thickness = 1.dp)

                    if (logs.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(60.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Match initialized. Tactical moves, promotions, and captures will appear here.",
                                fontSize = 9.sp,
                                color = BentoTextSecondary,
                                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                            )
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 120.dp)
                                .testTag("game_log_list"),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            contentPadding = PaddingValues(vertical = 4.dp)
                        ) {
                            itemsIndexed(logs, key = { _, item -> item.id }) { index, entry ->
                                GameLogItemRow(entry = entry, isLatest = index == logs.size - 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GameLogItemRow(
    entry: GameLogEntry,
    isLatest: Boolean
) {
    val (badgeBg, badgeText, badgeColor) = when (entry.eventType) {
        GameLogEventType.CAPTURE -> Triple(BentoErrorContainer, "CAPT", BentoError)
        GameLogEventType.PROMOTION -> Triple(BentoSuccessContainer, "PROM", BentoSuccess)
        GameLogEventType.CALL_TO_ACTION -> Triple(BentoPrimaryContainer, "DRAFT", BentoPrimaryDark)
        GameLogEventType.SPECIAL_ABILITY -> Triple(Color(0xFFFFE0B2), "SKILL", Color(0xFFE65100))
        GameLogEventType.CHECK -> Triple(BentoErrorContainer, "CHECK", BentoError)
        GameLogEventType.INSUFFICIENT_MATERIAL_BOUNTY -> Triple(Color(0xFFE1BEE7), "BOUNTY", BentoPrimaryDark)
        GameLogEventType.FIFTY_MOVE_WARNING -> Triple(Color(0xFFFFF9C4), "50-MOV", Color(0xFFF57F17))
        GameLogEventType.GAME_OVER -> Triple(BentoPrimaryContainer, "FINAL", BentoPrimaryDark)
        GameLogEventType.MOVE -> Triple(BentoSurfaceVariant, "MOVE", BentoTextSecondary)
    }

    val factionColor = if (entry.faction == Faction.WHITE) BentoWhitePlayer else BentoBlackPlayer

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (isLatest) BentoPrimaryContainer.copy(alpha = 0.35f) else BentoSurfaceVariant.copy(alpha = 0.5f))
            .padding(horizontal = 6.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Move Number & Faction Indicator
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier.width(36.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(factionColor)
            )
            Text(
                text = "${entry.moveNumber}.",
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Black,
                color = BentoTextPrimary
            )
        }

        // Event Badge
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(badgeBg)
                .padding(horizontal = 4.dp, vertical = 1.dp)
        ) {
            Text(
                text = badgeText,
                fontSize = 7.sp,
                fontWeight = FontWeight.Black,
                color = badgeColor
            )
        }

        // Notation (SSN)
        Text(
            text = entry.notation,
            fontSize = 8.5.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            color = BentoPrimaryDark,
            modifier = Modifier.width(50.dp)
        )

        // Description
        Text(
            text = entry.description,
            fontSize = 8.sp,
            fontWeight = FontWeight.Medium,
            color = BentoTextPrimary,
            modifier = Modifier.weight(1f),
            maxLines = 2
        )
    }
}
