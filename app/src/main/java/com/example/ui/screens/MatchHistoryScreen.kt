package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import com.example.firestore.FirestoreMatchEntry
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

private data class HistoryDisplayItem(
    val key: String,
    val title: String,
    val timestampMs: Long,
    val status: String,
    val winnerFaction: String?,
    val moveCount: Int,
    val ssnHistory: String,
    val currentFen: String,
    val isCloud: Boolean,
    val modeLabel: String,
    val eloDelta: Int? = null,
    val opponentSummary: String? = null,
    val localRecord: MatchRecord? = null,
    val cloudEntry: FirestoreMatchEntry? = null
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatchHistoryScreen(
    matchHistory: List<MatchRecord>,
    cloudMatchHistory: List<FirestoreMatchEntry> = emptyList(),
    onOpenLocalMatch: (MatchRecord) -> Unit = {},
    onOpenCloudMatch: (FirestoreMatchEntry) -> Unit = {},
    onDeleteMatch: (Long) -> Unit,
    onClearAllHistory: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    var viewingItem by remember { mutableStateOf<HistoryDisplayItem?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }

    val displayItems = remember(matchHistory, cloudMatchHistory) {
        val cloudItems = cloudMatchHistory.map { entry ->
            val fallbackTitle = buildString {
                append(
                    when (entry.mode) {
                        "ONLINE" -> "Online"
                        "VS_AI" -> "vs AI"
                        "PASS_AND_PLAY" -> "Pass & Play"
                        else -> entry.mode
                    }
                )
                if (entry.opponentName.isNotBlank()) {
                    append(" vs ${entry.opponentName}")
                }
                if (entry.roomCode.isNotBlank()) {
                    append(" #${entry.roomCode}")
                }
            }
            val resolvedTitle = entry.title.ifBlank { fallbackTitle }
            val resolvedStatus = entry.status.ifBlank {
                "${entry.outcome} • ${entry.userFaction} vs ${entry.winnerFaction}"
            }
            val ts = entry.createdAt?.toDate()?.time ?: 0L
            val oppSummary = if (entry.opponentName.isNotBlank()) {
                if (entry.opponentElo > 0) "vs ${entry.opponentName} (${entry.opponentElo})" else "vs ${entry.opponentName}"
            } else null

            HistoryDisplayItem(
                key = "cloud_${entry.id.ifBlank { entry.matchId }}",
                title = resolvedTitle,
                timestampMs = ts,
                status = resolvedStatus,
                winnerFaction = entry.winnerFaction.takeIf { it == "WHITE" || it == "BLACK" },
                moveCount = entry.movesCount,
                ssnHistory = entry.ssnHistory,
                currentFen = entry.currentFen,
                isCloud = true,
                modeLabel = entry.mode,
                eloDelta = entry.eloDelta,
                opponentSummary = oppSummary,
                cloudEntry = entry
            )
        }

        val localItems = matchHistory.mapNotNull { record ->
            val duplicatedInCloud = cloudItems.any { cloud ->
                (record.currentFen.isNotBlank() && cloud.currentFen == record.currentFen &&
                    (cloud.title == record.title || kotlin.math.abs(cloud.timestampMs - record.timestamp) < 120_000L))
            }
            if (duplicatedInCloud) {
                null
            } else {
                HistoryDisplayItem(
                    key = "local_${record.id}",
                    title = record.title,
                    timestampMs = record.timestamp,
                    status = record.status,
                    winnerFaction = record.winnerFaction,
                    moveCount = record.moveCount,
                    ssnHistory = record.ssnHistory,
                    currentFen = record.currentFen,
                    isCloud = false,
                    modeLabel = "LOCAL",
                    localRecord = record
                )
            }
        }

        (cloudItems + localItems).sortedByDescending { it.timestampMs }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "PAST MATCH HISTORY",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.5.sp,
                            color = BentoPrimary
                        )
                        if (cloudMatchHistory.isNotEmpty()) {
                            Text(
                                text = "${cloudMatchHistory.size} saved in Cloud Firestore",
                                fontSize = 10.sp,
                                color = BentoTextSecondary
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("history_back")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = BentoTextPrimary
                        )
                    }
                },
                actions = {
                    if (matchHistory.isNotEmpty()) {
                        IconButton(
                            onClick = { showClearConfirm = true },
                            modifier = Modifier.testTag("history_clear_all")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteSweep,
                                contentDescription = "Clear Local History",
                                tint = BentoError
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BentoSurface)
            )
        },
        containerColor = BentoBg,
        modifier = modifier
    ) { padding ->
        if (displayItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(BentoPrimaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = null,
                            tint = BentoPrimary,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "No recorded matches yet",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = BentoTextPrimary
                    )
                    Text(
                        text = "Completed online & local matches will appear here",
                        fontSize = 11.5.sp,
                        color = BentoTextSecondary,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(displayItems, key = { it.key }) { item ->
                    val dateStr = if (item.timestampMs > 0L) {
                        SimpleDateFormat("MMM d, yyyy • HH:mm", Locale.getDefault()).format(Date(item.timestampMs))
                    } else {
                        "Cloud Archive"
                    }
                    val isWhiteWin = item.winnerFaction == "WHITE"
                    val isBlackWin = item.winnerFaction == "BLACK"
                    val isDraw = item.winnerFaction == null

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewingItem = item }
                            .testTag("history_item_card_${item.key}"),
                        colors = CardDefaults.cardColors(containerColor = BentoSurface),
                        border = BorderStroke(1.dp, if (item.isCloud) BentoPrimary.copy(alpha = 0.35f) else BentoBorder),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(
                                                when {
                                                    isWhiteWin -> BentoPrimaryLight
                                                    isBlackWin -> BentoPrimaryDark
                                                    else -> BentoSurfaceVariant
                                                }
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (isDraw) Icons.Default.Handshake else Icons.Default.EmojiEvents,
                                            contentDescription = null,
                                            tint = when {
                                                isWhiteWin -> BentoPrimaryDark
                                                isBlackWin -> Color.White
                                                else -> BentoTextSecondary
                                            },
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = item.title,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = BentoTextPrimary
                                            )
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(if (item.isCloud) BentoPrimaryContainer else BentoSurfaceVariant)
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = if (item.isCloud) "CLOUD" else "LOCAL",
                                                    fontSize = 8.5.sp,
                                                    fontWeight = FontWeight.Black,
                                                    color = if (item.isCloud) BentoPrimaryDark else BentoTextSecondary
                                                )
                                            }
                                            val delta = item.eloDelta
                                            if (delta != null && delta != 0) {
                                                val sign = if (delta > 0) "+" else ""
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(if (delta > 0) BentoPrimary.copy(alpha = 0.14f) else BentoErrorContainer)
                                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                                ) {
                                                    Text(
                                                        text = "$sign$delta ELO",
                                                        fontSize = 8.5.sp,
                                                        fontWeight = FontWeight.Black,
                                                        color = if (delta > 0) BentoPrimaryDark else BentoError
                                                    )
                                                }
                                            }
                                            Text(
                                                text = dateStr,
                                                fontSize = 10.sp,
                                                color = BentoTextSecondary
                                            )
                                        }
                                    }
                                }

                                if (item.localRecord != null) {
                                    IconButton(
                                        onClick = { onDeleteMatch(item.localRecord.id) }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = "Delete local match",
                                            tint = BentoError,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.CloudDone,
                                        contentDescription = "Saved in Firestore",
                                        tint = BentoPrimary,
                                        modifier = Modifier
                                            .padding(horizontal = 12.dp)
                                            .size(18.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            HorizontalDivider(color = BentoBorderLight, thickness = 0.8.dp)
                            Spacer(modifier = Modifier.height(6.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = item.status,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isDraw) BentoTextSecondary else BentoPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${item.moveCount} Moves",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BentoTextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Interactive Match Replayer / Viewer Dialog
    if (viewingItem != null) {
        val item = viewingItem!!
        Dialog(onDismissRequest = { viewingItem = null }) {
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
                    // Title Bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Black,
                                color = BentoPrimary
                            )
                            Text(
                                text = item.status,
                                fontSize = 11.sp,
                                color = BentoTextSecondary
                            )
                            if (item.opponentSummary != null || item.isCloud) {
                                Text(
                                    text = listOfNotNull(
                                        if (item.isCloud) "Saved in Cloud Firestore" else "Saved Locally",
                                        item.opponentSummary,
                                        item.cloudEntry?.let { "Elo ${it.eloBefore} → ${it.eloAfter}" }
                                    ).joinToString(" • "),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = BentoPrimaryDark,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                        }
                        IconButton(onClick = { viewingItem = null }) {
                            Icon(imageVector = Icons.Default.Close, contentDescription = "Close", tint = BentoTextSecondary)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Notation Log
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        colors = CardDefaults.cardColors(containerColor = BentoSurfaceVariant),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "SOVEREIGN NOTATION (SSN)",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BentoPrimary
                                )
                                IconButton(
                                    onClick = {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        val clip = ClipData.newPlainText("SSN", item.ssnHistory)
                                        clipboard.setPrimaryClip(clip)
                                        Toast.makeText(context, "SSN copied to clipboard!", Toast.LENGTH_SHORT).show()
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = "Copy SSN",
                                        tint = BentoTextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            HorizontalDivider(color = BentoBorderLight, thickness = 0.5.dp)
                            Spacer(modifier = Modifier.height(6.dp))

                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                val moveTokens = item.ssnHistory.split(" ").filter { it.isNotBlank() }
                                item {
                                    Text(
                                        text = if (moveTokens.isEmpty()) "No move notation captured" else item.ssnHistory,
                                        fontSize = 11.5.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = BentoTextPrimary,
                                        lineHeight = 18.sp
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    val canInspectBoard = item.currentFen.isNotBlank() || !item.cloudEntry?.stateSnapshotJson.isNullOrBlank()
                    if (canInspectBoard) {
                        Button(
                            onClick = {
                                val cloud = item.cloudEntry
                                val local = item.localRecord
                                viewingItem = null
                                if (cloud != null) {
                                    onOpenCloudMatch(cloud)
                                } else if (local != null) {
                                    onOpenLocalMatch(local)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = BentoPrimaryDark),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("history_inspect_board_button")
                        ) {
                            Icon(imageVector = Icons.Default.Visibility, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Inspect Final Board", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    // Copy FEN & Close actions
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                val clip = ClipData.newPlainText("SS-FEN", item.currentFen)
                                clipboard.setPrimaryClip(clip)
                                Toast.makeText(context, "Final SS-FEN copied!", Toast.LENGTH_SHORT).show()
                            },
                            enabled = item.currentFen.isNotBlank(),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Copy Final FEN", fontSize = 11.sp, color = BentoTextPrimary)
                        }

                        Button(
                            onClick = { viewingItem = null },
                            colors = ButtonDefaults.buttonColors(containerColor = BentoPrimary),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Close", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
            }
        }
    }

    // Clear confirmation dialog
    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = BentoSurface,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Clear Local Match History?", fontWeight = FontWeight.Black, color = BentoPrimary) },
            text = { Text("This will remove locally cached match records on this device. Matches saved in Cloud Firestore remain preserved.") },
            confirmButton = {
                Button(
                    onClick = {
                        onClearAllHistory()
                        showClearConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BentoError)
                ) {
                    Text("Clear Local", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("Cancel", color = BentoTextSecondary)
                }
            }
        )
    }
}
