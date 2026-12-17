package com.example.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.List
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.Faction
import com.example.model.GameState
import com.example.model.PieceType
import com.example.ui.theme.*

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BarracksDock(
    state: GameState,
    selectedDraftType: PieceType?,
    onSelectDraftType: (PieceType?) -> Unit,
    onOpenCodexForType: (PieceType) -> Unit,
    onOpenMercenaryRoster: (PieceType?) -> Unit = {},
    onOpenMercenaryDetail: (PieceType) -> Unit = {},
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
            .height(148.dp),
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
                            text = "$sealsRemaining/5",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black,
                            color = BentoPrimary
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Seal tokens
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (i in 1..5) {
                            val isAvailable = i <= sealsRemaining
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(if (isAvailable) BentoPrimary else BentoBorder.copy(alpha = 0.5f))
                                    .border(1.5.dp, Color.White, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (isWhite) "W" else "B",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isAvailable) Color.White else BentoTextSecondary
                                )
                            }
                        }
                    }
                }

                // Call to Arms Button
                val hasAvailablePool = state.barracksPool.any { it.value > 0 }
                val canCallToArms = sealsRemaining > 0 && hasAvailablePool

                Button(
                    onClick = {
                        if (selectedDraftType != null) {
                            onSelectDraftType(null)
                        } else {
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
                    contentPadding = PaddingValues(vertical = 10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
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
                    .weight(1f)
                    .shadow(1.dp, RoundedCornerShape(20.dp))
                    .clip(RoundedCornerShape(20.dp))
                    .background(BentoSurface)
                    .border(1.dp, BentoBorder, RoundedCornerShape(20.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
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
                        Text(
                            text = "BARRACKS POOL",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            color = BentoTextSecondary
                        )

                        // 15 Mercenaries Roster & Stats Modal Trigger Button
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(BentoPrimaryContainer)
                                .clickable { onOpenMercenaryRoster(null) }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                .testTag("button_open_roster_dock")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = "Roster",
                                tint = BentoPrimaryDark,
                                modifier = Modifier.size(10.dp)
                            )
                            Text(
                                text = "15 ROSTER",
                                fontSize = 7.5.sp,
                                fontWeight = FontWeight.Black,
                                color = BentoPrimaryDark
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for ((type, count) in state.barracksPool) {
                            val isSelected = selectedDraftType == type
                            val isAvailable = count > 0 && sealsRemaining > 0

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) BentoPrimaryLight else Color.Transparent)
                                    .combinedClickable(
                                        onClick = {
                                            if (isAvailable) {
                                                onSelectDraftType(if (isSelected) null else type)
                                            } else {
                                                onOpenMercenaryDetail(type)
                                            }
                                        },
                                        onLongClick = { onOpenMercenaryDetail(type) }
                                    )
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                    .testTag("barracks_unit_${type.name}")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelected) BentoPrimary else BentoPrimaryContainer)
                                        .testTag("barracks_unit_icon_${type.name}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = getPieceIcon(type),
                                        contentDescription = type.unitName,
                                        tint = if (isSelected) Color.White else BentoPrimaryDark,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                                Text(
                                    text = "$count/4",
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (count > 0) BentoTextPrimary else BentoError
                                )
                            }
                        }
                    }
                }
            }

            // Bento Cell 3: Action / Maneuver Status Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .shadow(1.dp, RoundedCornerShape(20.dp))
                    .clip(RoundedCornerShape(20.dp))
                    .background(BentoPrimaryDark)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val showTransformAction = canTransformSelected && selectedDraftType == null
                    Column {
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
                            color = Color.White
                        )
                    }

                    if (showTransformAction) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White)
                                .clickable { onOpenAlmightyTransform() }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("button_dock_transform")
                        ) {
                            Text(
                                text = "TRANSFORM",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Black,
                                color = BentoPrimaryDark
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.2f))
                                .then(
                                    if (selectedDraftType != null) {
                                        Modifier
                                            .clickable { onOpenMercenaryDetail(selectedDraftType) }
                                            .testTag("button_inspect_selected_draft")
                                    } else {
                                        Modifier
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (selectedDraftType != null) Icons.Default.Info else Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = if (selectedDraftType != null) "Inspect ${selectedDraftType.unitName}" else null,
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
