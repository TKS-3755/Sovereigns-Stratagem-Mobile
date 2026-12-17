package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.CloudBrainStats
import com.example.firestore.UserProfile
import com.example.model.Faction
import com.example.model.PieceType
import com.example.ui.components.getPieceIcon
import com.example.ui.theme.*
import com.example.viewmodel.GameMode
import com.example.viewmodel.MatchTimer
import com.example.viewmodel.TurnTimer

@Composable
fun MainMenuScreen(
    activeMercenaries: List<PieceType>,
    autoFlipOnTurn: Boolean,
    isTournamentMimicMode: Boolean = true,
    brainStats: CloudBrainStats,
    userProfile: UserProfile? = null,
    isOnlineUser: Boolean = false,
    onStartGame: (GameMode, Faction, List<PieceType>, MatchTimer, TurnTimer, Boolean) -> Unit,
    onToggleAutoFlip: () -> Unit,
    onToggleTournamentMimicMode: () -> Unit = {},
    onOpenBarracksSetup: () -> Unit,
    onOpenSaveLoad: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenCodex: () -> Unit,
    onOpenMercenaryRoster: () -> Unit = {},
    onSyncMctsBrain: () -> Unit = {},
    onSignInWithGoogle: () -> Unit = {},
    onSignOut: () -> Unit = {},
    onOpenOnlineLobby: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedMode by remember { mutableStateOf(GameMode.VS_AI) }
    var humanFaction by remember { mutableStateOf(Faction.WHITE) }
    var selectedTimer by remember { mutableStateOf(MatchTimer.CASUAL) }
    var selectedTurnTimer by remember { mutableStateOf(TurnTimer.SEC_30) }
    var autoFlipState by remember { mutableStateOf(autoFlipOnTurn) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(BentoBg)
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Bento Hero Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(2.dp, RoundedCornerShape(28.dp))
                    .clip(RoundedCornerShape(28.dp))
                    .background(BentoSurface)
                    .border(1.dp, BentoBorder, RoundedCornerShape(28.dp))
                    .padding(vertical = 20.dp, horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .shadow(3.dp, CircleShape)
                            .clip(CircleShape)
                            .background(BentoPrimaryContainer)
                            .border(1.5.dp, BentoPrimary, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Hub,
                            contentDescription = null,
                            tint = BentoPrimary,
                            modifier = Modifier.size(32.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "SOVEREIGN'S STRATAGEM",
                        fontSize = 18.5.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp,
                        color = BentoPrimary,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = "Original Edition • 11x11 Grid • Minimax α-β + Cloud Book",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = BentoTextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        }

        // Centralized Firebase MCTS Collective Intelligence Bento Box
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = BentoPrimaryContainer.copy(alpha = 0.5f)),
                border = BorderStroke(1.dp, BentoPrimary.copy(alpha = 0.3f)),
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(
                                imageVector = Icons.Default.CloudSync,
                                contentDescription = null,
                                tint = BentoPrimaryDark,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "COLLECTIVE MINIMAX BOOK",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.8.sp,
                                color = BentoPrimaryDark
                            )
                        }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (brainStats.isOnline) BentoPrimaryDark else BentoSurfaceVariant)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = if (brainStats.isOnline) "FIREBASE SYNCED" else "OFFLINE CACHE",
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (brainStats.isOnline) Color.White else BentoTextSecondary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Iterative-deepening Minimax α-β AI paired with a global Firebase Firestore opening book. Match trajectories commit to Cloud Firestore to sharpen move ordering across all devices.",
                        fontSize = 10.sp,
                        color = BentoTextPrimary,
                        lineHeight = 14.sp
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(BentoSurface)
                                .border(1.dp, BentoBorder, RoundedCornerShape(12.dp))
                                .padding(8.dp)
                        ) {
                            Column {
                                Text("GLOBAL GAMES", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = BentoTextSecondary)
                                Text("${brainStats.totalGlobalGames}", fontSize = 14.sp, fontWeight = FontWeight.Black, color = BentoPrimaryDark)
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(BentoSurface)
                                .border(1.dp, BentoBorder, RoundedCornerShape(12.dp))
                                .padding(8.dp)
                        ) {
                            Column {
                                Text("POSITIONS LEARNED", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = BentoTextSecondary)
                                Text("${brainStats.totalPositionsLearned}", fontSize = 14.sp, fontWeight = FontWeight.Black, color = BentoPrimaryDark)
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(BentoSurface)
                                .border(1.dp, BentoBorder, RoundedCornerShape(12.dp))
                                .padding(8.dp)
                        ) {
                            Column {
                                Text("SEARCH DEPTH", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = BentoTextSecondary)
                                Text("α-β Depth 4", fontSize = 14.sp, fontWeight = FontWeight.Black, color = BentoPrimaryDark)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Sync Status Strip & Manual Sync Trigger Button
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(BentoSurface)
                            .border(1.dp, BentoBorder, RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = brainStats.syncStatus,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = BentoPrimaryDark,
                            modifier = Modifier.weight(1f)
                        )

                        Button(
                            onClick = onSyncMctsBrain,
                            enabled = !brainStats.isSyncing,
                            colors = ButtonDefaults.buttonColors(containerColor = BentoPrimaryDark),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.height(26.dp).testTag("button_sync_mcts_brain")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Sync,
                                contentDescription = "Sync",
                                tint = Color.White,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (brainStats.isSyncing) "Syncing..." else "Sync AI Now",
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }

        // Commander Firestore Elo Rating & Profile Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = BentoSurface),
                border = BorderStroke(1.dp, BentoBorder),
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(BentoPrimaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Shield,
                                    contentDescription = null,
                                    tint = BentoPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = userProfile?.displayName ?: if (isOnlineUser) "Commander" else "Local Commander",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Black,
                                    color = BentoPrimary
                                )
                                Text(
                                    text = if (isOnlineUser) "Firestore Elo Verified" else "Sign in to persist Elo to Cloud",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = BentoTextSecondary
                                )
                            }
                        }

                        // Rating badge
                        val elo = userProfile?.elo ?: 1500
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(BentoPrimaryDark)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "$elo ELO",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.White
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "WINS" to (userProfile?.wins ?: 0),
                            "LOSSES" to (userProfile?.losses ?: 0),
                            "SURRENDERS" to (userProfile?.surrenders ?: 0),
                            "GAMES" to (userProfile?.gamesPlayed ?: 0)
                        ).forEach { (label, value) ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(BentoSurfaceVariant)
                                    .padding(vertical = 6.dp, horizontal = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(label, fontSize = 7.5.sp, fontWeight = FontWeight.Bold, color = BentoTextSecondary)
                                    Text("$value", fontSize = 11.sp, fontWeight = FontWeight.Black, color = BentoTextPrimary)
                                }
                            }
                        }
                    }

                    if (!isOnlineUser) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = onSignInWithGoogle,
                            colors = ButtonDefaults.buttonColors(containerColor = BentoPrimary),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("button_signin_google")
                        ) {
                            Icon(imageVector = Icons.Default.AccountCircle, contentDescription = null, tint = Color.White)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Sign in with Google (Sync Elo & AI)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
            }
        }

        // Game Mode Bento Selector Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = BentoSurface),
                border = BorderStroke(1.dp, BentoBorder),
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "GAME MODE",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        color = BentoTextSecondary
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GameMode.entries.chunked(2).forEach { rowModes ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                rowModes.forEach { mode ->
                                    val isSelected = selectedMode == mode
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 52.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(if (isSelected) BentoPrimaryDark else BentoSurfaceVariant)
                                            .border(1.dp, if (isSelected) BentoPrimaryDark else BentoBorder, RoundedCornerShape(14.dp))
                                            .clickable { selectedMode = mode }
                                            .padding(vertical = 10.dp, horizontal = 6.dp)
                                            .testTag("mode_${mode.name.lowercase()}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = when (mode) {
                                                    GameMode.VS_AI -> Icons.Default.SmartToy
                                                    GameMode.ONLINE -> Icons.Default.Public
                                                    GameMode.PASS_AND_PLAY -> Icons.Default.People
                                                    GameMode.AI_VS_AI -> Icons.Default.AutoMode
                                                },
                                                contentDescription = null,
                                                tint = if (isSelected) Color.White else BentoPrimary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = when (mode) {
                                                    GameMode.VS_AI -> "Play vs Minimax"
                                                    GameMode.ONLINE -> "Play Online"
                                                    GameMode.PASS_AND_PLAY -> "Pass & Play"
                                                    GameMode.AI_VS_AI -> "Self-Play Train"
                                                },
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isSelected) Color.White else BentoTextPrimary,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Mode Configuration Sub-card
                    if (selectedMode == GameMode.VS_AI) {
                        Spacer(modifier = Modifier.height(12.dp))
                        HorizontalDivider(color = BentoBorderLight, thickness = 0.8.dp)
                        Spacer(modifier = Modifier.height(10.dp))

                        // Player Faction Selection
                        Text(
                            text = "YOUR FACTION",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = BentoTextSecondary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Faction.entries.forEach { faction ->
                                val isSelected = humanFaction == faction
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (isSelected) BentoPrimaryContainer else BentoSurfaceVariant)
                                        .border(1.dp, if (isSelected) BentoPrimary else BentoBorder, RoundedCornerShape(12.dp))
                                        .clickable { humanFaction = faction }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${faction.displayName} (Goes ${if (faction == Faction.WHITE) "First" else "Second"})",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) BentoPrimaryDark else BentoTextPrimary
                                    )
                                }
                            }
                        }
                    } else if (selectedMode == GameMode.ONLINE) {
                        Spacer(modifier = Modifier.height(12.dp))
                        HorizontalDivider(color = BentoBorderLight, thickness = 0.8.dp)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Chess.com-style live multiplayer powered by Cloud Firestore: Quick Match pairing, Friend Room Codes, live clocks, draw offers, rematches & CBE-v2 Elo.",
                            fontSize = 9.5.sp,
                            color = BentoTextSecondary,
                            lineHeight = 13.sp
                        )
                    } else if (selectedMode == GameMode.AI_VS_AI) {
                        Spacer(modifier = Modifier.height(12.dp))
                        HorizontalDivider(color = BentoBorderLight, thickness = 0.8.dp)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Minimax Self-Play Simulation mode plays autonomous α-β games on the 11x11 board and trains the local & cloud opening book cache.",
                            fontSize = 9.5.sp,
                            color = BentoTextSecondary,
                            lineHeight = 13.sp
                        )
                    }
                }
            }
        }

        // Active Barracks Draft Pool Bento Preview
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenBarracksSetup() },
                colors = CardDefaults.cardColors(containerColor = BentoSurface),
                border = BorderStroke(1.dp, BentoBorder),
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "ACTIVE BARRACKS MERCENARIES",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            color = BentoTextSecondary
                        )

                        Text(
                            text = "CUSTOMIZE",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.5.sp,
                            color = BentoPrimary
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        activeMercenaries.forEach { merc ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(BentoSurfaceVariant)
                                    .border(1.dp, BentoBorder, RoundedCornerShape(14.dp))
                                    .padding(8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = getPieceIcon(merc),
                                        contentDescription = merc.displayName,
                                        tint = BentoPrimaryDark,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = merc.displayName,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = BentoTextPrimary
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    // View All 15 Mercenaries Stats & Abilities Button
                    Button(
                        onClick = onOpenMercenaryRoster,
                        colors = ButtonDefaults.buttonColors(containerColor = BentoPrimaryContainer),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(38.dp)
                            .testTag("button_open_roster_main_menu")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Groups,
                            contentDescription = "Mercenary Roster",
                            tint = BentoPrimaryDark,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "View 15 Mercenary Stats & Abilities",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = BentoPrimaryDark
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = BentoBorderLight, thickness = 0.8.dp)
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(BentoSurfaceVariant)
                            .clickable { onToggleTournamentMimicMode() }
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                            .testTag("toggle_mimic_ruleset"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isTournamentMimicMode) "Ruleset: Tournament (The Mimic)" else "Ruleset: Household (All Mighty)",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = BentoTextPrimary
                            )
                            Text(
                                text = if (isTournamentMimicMode) {
                                    "Mimic copies Barracks pool only (2-turn stationary)."
                                } else {
                                    "All Mighty banned from official tournaments (any unit, 1-turn)."
                                },
                                fontSize = 8.5.sp,
                                color = BentoTextSecondary
                            )
                        }
                        Switch(
                            checked = isTournamentMimicMode,
                            onCheckedChange = { onToggleTournamentMimicMode() }
                        )
                    }
                }
            }
        }

        // Match Clock Timer Bento Selector
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = BentoSurface),
                border = BorderStroke(1.dp, BentoBorder),
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "MATCH CLOCK (TOTAL TIME)",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        color = BentoTextSecondary
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MatchTimer.entries.forEach { timer ->
                            val isSelected = selectedTimer == timer
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isSelected) BentoPrimaryDark else BentoSurfaceVariant)
                                    .border(1.dp, if (isSelected) BentoPrimaryDark else BentoBorder, RoundedCornerShape(12.dp))
                                    .clickable { selectedTimer = timer }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = timer.displayName.split(" ").first(),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) Color.White else BentoTextPrimary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Turn Decision Timer (Per Move) Bento Selector
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = BentoSurface),
                border = BorderStroke(1.dp, BentoBorder),
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "TURN TIMER (LIMIT PER MOVE)",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            color = BentoTextSecondary
                        )
                        Text(
                            text = selectedTurnTimer.displayName,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = BentoPrimary
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        TurnTimer.entries.forEach { turnOpt ->
                            val isSelected = selectedTurnTimer == turnOpt
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isSelected) BentoPrimaryDark else BentoSurfaceVariant)
                                    .border(1.dp, if (isSelected) BentoPrimaryDark else BentoBorder, RoundedCornerShape(12.dp))
                                    .clickable { selectedTurnTimer = turnOpt }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = turnOpt.shortLabel,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) Color.White else BentoTextPrimary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Start Match Primary Action Button
        item {
            Button(
                onClick = {
                    if (selectedMode == GameMode.ONLINE) {
                        onOpenOnlineLobby()
                    } else {
                        onStartGame(
                            selectedMode,
                            humanFaction,
                            activeMercenaries,
                            selectedTimer,
                            selectedTurnTimer,
                            autoFlipState
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = BentoPrimary),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("button_start_match")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (selectedMode == GameMode.ONLINE) Icons.Default.Public else Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = when (selectedMode) {
                            GameMode.VS_AI -> "START MATCH VS MINIMAX AI"
                            GameMode.ONLINE -> "ENTER ONLINE ARENA"
                            GameMode.PASS_AND_PLAY -> "START PASS & PLAY"
                            GameMode.AI_VS_AI -> "LAUNCH MINIMAX SELF-PLAY"
                        },
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp,
                        color = Color.White
                    )
                }
            }
        }

        // Secondary Utilities Bento Grid
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Tactical Codex Button
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(BentoSurface)
                        .border(1.dp, BentoBorder, RoundedCornerShape(18.dp))
                        .clickable { onOpenCodex() }
                        .padding(vertical = 12.dp, horizontal = 8.dp)
                        .testTag("button_open_codex"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(imageVector = Icons.Default.MenuBook, contentDescription = null, tint = BentoPrimary, modifier = Modifier.size(16.dp))
                        Text("Tactical Codex", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = BentoTextPrimary)
                    }
                }

                // Match Archives Button
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(BentoSurface)
                        .border(1.dp, BentoBorder, RoundedCornerShape(18.dp))
                        .clickable { onOpenHistory() }
                        .padding(vertical = 12.dp, horizontal = 8.dp)
                        .testTag("button_open_history"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(imageVector = Icons.Default.History, contentDescription = null, tint = BentoPrimary, modifier = Modifier.size(16.dp))
                        Text("Match History", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = BentoTextPrimary)
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}
