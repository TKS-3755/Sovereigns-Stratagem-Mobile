package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.window.Dialog
import com.example.data.MatchRecord
import com.example.model.GameState
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun SaveLoadDialog(
    currentGameState: GameState?,
    savedGames: List<MatchRecord>,
    onSaveGame: (String) -> Unit,
    onLoadGame: (MatchRecord) -> Unit,
    onDeleteGame: (Long) -> Unit,
    onImportFen: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableStateOf(if (currentGameState != null) 0 else 1) }
    var saveNameInput by remember {
        mutableStateOf("Match ${SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date())}")
    }
    var importFenInput by remember { mutableStateOf("") }
    var fenError by remember { mutableStateOf<String?>(null) }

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
                    Text(
                        text = "SAVE / LOAD MATCHES",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.5.sp,
                        color = BentoPrimary
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = BentoTextSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Tab Selector
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = BentoSurface,
                    contentColor = BentoPrimary,
                    divider = { HorizontalDivider(color = BentoBorderLight) }
                ) {
                    if (currentGameState != null) {
                        Tab(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            text = { Text("Save Active", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                        )
                    }
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Saved (${savedGames.size})", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = { Text("Custom FEN", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                when (selectedTab) {
                    0 -> {
                        // Save Active Game Tab
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(vertical = 8.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = "Name your save state:",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = BentoTextPrimary
                                )
                                OutlinedTextField(
                                    value = saveNameInput,
                                    onValueChange = { saveNameInput = it },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = BentoPrimary,
                                        unfocusedBorderColor = BentoBorder
                                    ),
                                    modifier = Modifier.fillMaxWidth().testTag("input_save_name")
                                )

                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = BentoPrimaryContainer),
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(
                                            text = "SNAPSHOT DETAILS",
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = BentoPrimaryDark
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "• Active Turn: ${currentGameState?.activeFaction?.displayName}\n" +
                                                    "• Turn Number: ${currentGameState?.fullMoveCount}\n" +
                                                    "• Draft Seals: White ${currentGameState?.whiteSeals}/${com.example.model.Coordinate.MAX_SEALS}, Black ${currentGameState?.blackSeals}/${com.example.model.Coordinate.MAX_SEALS}\n" +
                                                    "• Total Pieces on Board: ${currentGameState?.board?.size ?: 0}",
                                            fontSize = 11.sp,
                                            color = BentoPrimaryDark,
                                            lineHeight = 16.sp
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    if (saveNameInput.isNotBlank()) {
                                        onSaveGame(saveNameInput)
                                        Toast.makeText(context, "Match saved successfully!", Toast.LENGTH_SHORT).show()
                                        onDismiss()
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = BentoPrimary),
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("button_save_confirm")
                            ) {
                                Icon(imageVector = Icons.Default.Save, contentDescription = null, tint = Color.White)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save Current Match", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                    }

                    1 -> {
                        // Load Saved Games Tab
                        if (savedGames.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = Icons.Default.BookmarkBorder,
                                        contentDescription = null,
                                        tint = BentoTextSecondary.copy(alpha = 0.5f),
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "No saved matches found",
                                        fontSize = 12.sp,
                                        color = BentoTextSecondary
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(savedGames) { record ->
                                    val dateStr = SimpleDateFormat("MMM d, yyyy HH:mm", Locale.getDefault()).format(Date(record.timestamp))
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = CardDefaults.cardColors(containerColor = BentoSurfaceVariant),
                                        border = BorderStroke(1.dp, BentoBorderLight),
                                        shape = RoundedCornerShape(16.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = record.title,
                                                    fontSize = 12.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = BentoTextPrimary
                                                )
                                                Text(
                                                    text = "$dateStr • Turn ${record.moveCount}",
                                                    fontSize = 10.sp,
                                                    color = BentoTextSecondary
                                                )
                                            }

                                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                                IconButton(
                                                    onClick = { onDeleteGame(record.id) }
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.DeleteOutline,
                                                        contentDescription = "Delete",
                                                        tint = BentoError,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }

                                                Button(
                                                    onClick = {
                                                        onLoadGame(record)
                                                        onDismiss()
                                                    },
                                                    colors = ButtonDefaults.buttonColors(containerColor = BentoPrimary),
                                                    shape = RoundedCornerShape(12.dp),
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                                    modifier = Modifier.heightIn(min = 48.dp).testTag("button_load_${record.id}")
                                                ) {
                                                    Text("Load", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        // Custom FEN Import Tab
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(vertical = 8.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Paste Sovereign's Stratagem FEN (SS-FEN) string:",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = BentoTextPrimary
                                )
                                OutlinedTextField(
                                    value = importFenInput,
                                    onValueChange = {
                                        importFenInput = it
                                        fenError = null
                                    },
                                    placeholder = { Text("[4C4A4S4O] 8 8 W - 0 1/9eme9/...", fontSize = 10.sp) },
                                    shape = RoundedCornerShape(14.dp),
                                    maxLines = 3,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = BentoPrimary,
                                        unfocusedBorderColor = BentoBorder
                                    ),
                                    modifier = Modifier.fillMaxWidth().testTag("input_fen")
                                )

                                if (fenError != null) {
                                    Text(
                                        text = fenError ?: "",
                                        fontSize = 10.sp,
                                        color = BentoError,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            val clip = clipboard.primaryClip
                                            if (clip != null && clip.itemCount > 0) {
                                                importFenInput = clip.getItemAt(0).text.toString().trim()
                                            }
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(imageVector = Icons.Default.ContentPaste, contentDescription = null, tint = BentoPrimary)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Paste Clipboard", fontSize = 10.5.sp, color = BentoTextPrimary)
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            importFenInput = GameState.createInitial().toSsFen()
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Default Initial", fontSize = 10.5.sp, color = BentoTextPrimary)
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    try {
                                        if (importFenInput.isBlank()) {
                                            fenError = "Please enter an SS-FEN string"
                                            return@Button
                                        }
                                        onImportFen(importFenInput.trim())
                                        Toast.makeText(context, "Board state loaded from FEN!", Toast.LENGTH_SHORT).show()
                                        onDismiss()
                                    } catch (e: Exception) {
                                        fenError = "Invalid SS-FEN format: ${e.localizedMessage}"
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = BentoPrimary),
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("button_import_fen")
                            ) {
                                Icon(imageVector = Icons.Default.Upload, contentDescription = null, tint = Color.White)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Load Custom Position", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }
}
