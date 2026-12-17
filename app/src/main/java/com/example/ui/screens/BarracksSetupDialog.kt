package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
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
import androidx.compose.ui.window.Dialog
import com.example.model.Coordinate
import com.example.model.PieceType
import com.example.ui.components.getPieceIcon
import com.example.ui.theme.*

@Composable
fun BarracksSetupDialog(
    initialSelection: List<PieceType>,
    onConfirm: (List<PieceType>) -> Unit,
    onOpenMercenaryRoster: (PieceType?) -> Unit = {},
    onDismiss: () -> Unit
) {
    val requiredCount = Coordinate.BARRACKS_CLASS_COUNT
    var selectedMercenaries by remember { mutableStateOf(initialSelection.take(requiredCount).toSet()) }
    val allMercenaries = remember { PieceType.getAllMercenaries() }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f),
            colors = CardDefaults.cardColors(containerColor = BentoSurface),
            shape = RoundedCornerShape(28.dp),
            border = BorderStroke(1.dp, BentoBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "BARRACKS DRAFT SETUP",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.5.sp,
                            color = BentoPrimary
                        )
                        Text(
                            text = "Select exactly $requiredCount Mercenaries (${selectedMercenaries.size}/$requiredCount)",
                            fontSize = 11.sp,
                            color = BentoTextSecondary
                        )
                    }

                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = BentoTextSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Quick Action Buttons Row: Roll Random & View 17+1 Mercenary Stats
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            selectedMercenaries = PieceType.getRandomMercenaries(requiredCount).toSet()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BentoPrimaryContainer),
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("button_random_draft")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Casino,
                            contentDescription = "Random",
                            tint = BentoPrimaryDark,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Roll Random $requiredCount",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = BentoPrimaryDark
                        )
                    }

                    Button(
                        onClick = { onOpenMercenaryRoster(null) },
                        colors = ButtonDefaults.buttonColors(containerColor = BentoSurfaceVariant),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, BentoPrimary.copy(alpha = 0.5f)),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1.15f)
                            .heightIn(min = 48.dp)
                            .testTag("button_open_roster_setup")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "Roster",
                            tint = BentoPrimary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "17+1 Units & Stats",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = BentoPrimary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Grid of 18 Mercenaries
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(allMercenaries) { type ->
                        val isSelected = selectedMercenaries.contains(type)
                        val canSelect = isSelected || selectedMercenaries.size < requiredCount

                        Box(
                            modifier = Modifier
                                .heightIn(min = 72.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (isSelected) BentoPrimary else BentoSurfaceVariant)
                                .border(
                                    1.dp,
                                    if (isSelected) BentoPrimary else BentoBorderLight,
                                    RoundedCornerShape(16.dp)
                                )
                                .clickable(enabled = canSelect) {
                                    selectedMercenaries = if (isSelected) {
                                        selectedMercenaries - type
                                    } else {
                                        if (selectedMercenaries.size < requiredCount) selectedMercenaries + type else selectedMercenaries
                                    }
                                }
                                .padding(8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelected) Color.White.copy(alpha = 0.2f) else BentoPrimaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = getPieceIcon(type),
                                        contentDescription = type.unitName,
                                        tint = if (isSelected) Color.White else BentoPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = type.unitName,
                                    fontSize = 10.sp,
                                    fontWeight = if (isSelected) FontWeight.Black else FontWeight.Bold,
                                    color = if (isSelected) Color.White else BentoTextPrimary,
                                    maxLines = 1
                                )
                                Text(
                                    text = type.subtitle,
                                    fontSize = 8.sp,
                                    color = if (isSelected) Color.White.copy(alpha = 0.8f) else BentoTextSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Confirm button
                Button(
                    onClick = {
                        if (selectedMercenaries.size == requiredCount) {
                            onConfirm(selectedMercenaries.toList())
                        }
                    },
                    enabled = selectedMercenaries.size == requiredCount,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BentoPrimary,
                        disabledContainerColor = BentoBorderLight
                    ),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("button_confirm_draft")
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Confirm",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Confirm Barracks Pool",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }
}
