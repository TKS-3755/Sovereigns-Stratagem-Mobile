package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import com.example.firestore.OnlineMatch
import com.example.firestore.UserProfile
import com.example.model.Faction
import com.example.model.PieceType
import com.example.ui.theme.*
import com.example.viewmodel.MatchTimer
import com.example.viewmodel.TurnTimer
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

@Composable
fun OnlineLobbyScreen(
    userProfile: UserProfile?,
    isOnlineUser: Boolean,
    openMatches: List<OnlineMatch>,
    myMatches: List<OnlineMatch>,
    activeMercenaries: List<PieceType>,
    isTournamentMimicMode: Boolean,
    defaultMatchTimer: MatchTimer,
    defaultTurnTimer: TurnTimer,
    isOnlineBusy: Boolean,
    onlineErrorMessage: String?,
    onClearError: () -> Unit,
    onSignInWithGoogle: () -> Unit,
    onQuickPlay: (MatchTimer, TurnTimer, List<PieceType>, Boolean) -> Unit,
    onCreateChallenge: (MatchTimer, TurnTimer, List<PieceType>, Boolean, Boolean) -> Unit,
    onJoinMatchById: (String) -> Unit,
    onJoinMatchByCode: (String) -> Unit,
    onResumeMatch: (OnlineMatch) -> Unit,
    onCancelWaitingMatch: (String) -> Unit,
    onOpenBarracksSetup: () -> Unit,
    onToggleTournamentMimicMode: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    var selectedTimer by remember { mutableStateOf(if (defaultMatchTimer == MatchTimer.CASUAL) MatchTimer.BLITZ_10 else defaultMatchTimer) }
    var selectedTurnTimer by remember { mutableStateOf(defaultTurnTimer) }
    var roomCodeInput by remember { mutableStateOf("") }
    val currentUid = Firebase.auth.currentUser?.uid

    Scaffold(
        containerColor = BentoBg,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BentoSurface)
                    .border(1.dp, BentoBorder)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("button_online_lobby_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Main Menu",
                            tint = BentoTextPrimary
                        )
                    }
                    Column {
                        Text(
                            text = "ONLINE ARENA",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.8.sp,
                            color = BentoPrimary
                        )
                        Text(
                            text = "Real-Time Ranked Matchmaking",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = BentoTextSecondary
                        )
                    }
                }

                val elo = userProfile?.elo ?: 1500
                val provisional = userProfile?.isProvisional ?: true
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(BentoPrimaryDark)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = if (provisional) "$elo? ELO" else "$elo ELO",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White
                    )
                }
            }
        },
        modifier = modifier
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (onlineErrorMessage != null) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = BentoErrorContainer),
                        border = BorderStroke(1.dp, BentoError.copy(alpha = 0.4f)),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = onlineErrorMessage,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = BentoError,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = onClearError,
                                modifier = Modifier.testTag("button_dismiss_online_error")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Dismiss error",
                                    tint = BentoError
                                )
                            }
                        }
                    }
                }
            }

            if (!isOnlineUser) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = BentoPrimaryContainer),
                        border = BorderStroke(1.5.dp, BentoPrimary),
                        shape = RoundedCornerShape(22.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Public,
                                    contentDescription = null,
                                    tint = BentoPrimaryDark,
                                    modifier = Modifier.size(24.dp)
                                )
                                Text(
                                    text = "SIGN IN REQUIRED FOR ONLINE PLAY",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Black,
                                    color = BentoPrimaryDark
                                )
                            }
                            Text(
                                text = "Sign in with Google to challenge live opponents, sync moves in real time via Cloud Firestore, and earn verified CBE-v2 Elo ratings.",
                                fontSize = 11.5.sp,
                                color = BentoTextPrimary,
                                lineHeight = 16.sp
                            )
                            Button(
                                onClick = onSignInWithGoogle,
                                colors = ButtonDefaults.buttonColors(containerColor = BentoPrimary),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("online_signin_google_button")
                            ) {
                                Icon(imageVector = Icons.Default.AccountCircle, contentDescription = null, tint = Color.White)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Sign in with Google", fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                    }
                }
            }

            // Chess.com-Style Play / Quick Match Setup Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = BentoSurface),
                    border = BorderStroke(1.dp, BentoBorder),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "PLAY ONLINE",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.8.sp,
                                color = BentoPrimary
                            )
                            Text(
                                text = "Lower Elo moves first (White)",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = BentoTextSecondary
                            )
                        }

                        // Match Time Control
                        Text(
                            text = "TIME CONTROL",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = BentoTextSecondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            MatchTimer.entries.forEach { timer ->
                                val isSelected = selectedTimer == timer
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (isSelected) BentoPrimaryDark else BentoSurfaceVariant)
                                        .border(1.dp, if (isSelected) BentoPrimaryDark else BentoBorder, RoundedCornerShape(12.dp))
                                        .clickable { selectedTimer = timer }
                                        .padding(horizontal = 4.dp, vertical = 8.dp)
                                        .testTag("online_timer_${timer.name.lowercase()}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = timer.displayName.split(" ").first(),
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) Color.White else BentoTextPrimary
                                    )
                                }
                            }
                        }

                        // Per-Move Turn Limit
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TurnTimer.entries.forEach { turnOpt ->
                                val isSelected = selectedTurnTimer == turnOpt
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (isSelected) BentoPrimary else BentoSurfaceVariant)
                                        .border(1.dp, if (isSelected) BentoPrimary else BentoBorder, RoundedCornerShape(12.dp))
                                        .clickable { selectedTurnTimer = turnOpt }
                                        .padding(horizontal = 4.dp, vertical = 8.dp)
                                        .testTag("online_turn_timer_${turnOpt.name.lowercase()}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (turnOpt == TurnTimer.OFF) "No Cap" else "${turnOpt.shortLabel}/mv",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) Color.White else BentoTextPrimary
                                    )
                                }
                            }
                        }

                        // Barracks + Ruleset summary strip
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(BentoSurfaceVariant)
                                    .border(1.dp, BentoBorder, RoundedCornerShape(12.dp))
                                    .clickable { onOpenBarracksSetup() }
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                                    .testTag("online_edit_barracks"),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Column {
                                    Text("BARRACKS POOL", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = BentoTextSecondary)
                                    Text(
                                        text = activeMercenaries.joinToString(" • ") { it.unitName },
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = BentoTextPrimary,
                                        maxLines = 1
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(BentoSurfaceVariant)
                                    .border(1.dp, BentoBorder, RoundedCornerShape(12.dp))
                                    .clickable { onToggleTournamentMimicMode() }
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                                    .testTag("online_toggle_ruleset"),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("RULESET", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = BentoTextSecondary)
                                    Text(
                                        text = if (isTournamentMimicMode) "Mimic" else "All Mighty",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Black,
                                        color = BentoPrimary
                                    )
                                }
                            }
                        }

                        // Quick Match Primary CTA
                        Button(
                            onClick = {
                                onQuickPlay(selectedTimer, selectedTurnTimer, activeMercenaries, isTournamentMimicMode)
                            },
                            enabled = isOnlineUser && !isOnlineBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = BentoPrimary),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("button_quick_play_online")
                        ) {
                            if (isOnlineBusy) {
                                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("CONNECTING...", fontWeight = FontWeight.Black, color = Color.White)
                            } else {
                                Icon(imageVector = Icons.Default.FlashOn, contentDescription = null, tint = Color.White)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("QUICK MATCH (AUTO-PAIR)", fontSize = 12.5.sp, fontWeight = FontWeight.Black, color = Color.White)
                            }
                        }

                        // Create Public / Create Private Friend Challenge
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    onCreateChallenge(selectedTimer, selectedTurnTimer, activeMercenaries, isTournamentMimicMode, true)
                                },
                                enabled = isOnlineUser && !isOnlineBusy,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, BentoPrimary),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("button_create_public_room")
                            ) {
                                Icon(imageVector = Icons.Default.Public, contentDescription = null, tint = BentoPrimary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Open Challenge", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = BentoPrimary)
                            }

                            OutlinedButton(
                                onClick = {
                                    onCreateChallenge(selectedTimer, selectedTurnTimer, activeMercenaries, isTournamentMimicMode, false)
                                },
                                enabled = isOnlineUser && !isOnlineBusy,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, BentoBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("button_create_private_room")
                            ) {
                                Icon(imageVector = Icons.Default.Lock, contentDescription = null, tint = BentoTextPrimary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Friend Room", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = BentoTextPrimary)
                            }
                        }
                    }
                }
            }

            // Play a Friend: Join by 6-Character Room Code
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = BentoSurface),
                    border = BorderStroke(1.dp, BentoBorder),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "JOIN FRIEND BY CODE",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            color = BentoTextSecondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = roomCodeInput,
                                onValueChange = { input ->
                                    roomCodeInput = input.uppercase().filter { it.isLetterOrDigit() }.take(6)
                                },
                                placeholder = { Text("e.g. K7P9M2", fontSize = 12.sp) },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("input_room_code")
                            )
                            Button(
                                onClick = { onJoinMatchByCode(roomCodeInput) },
                                enabled = isOnlineUser && !isOnlineBusy && roomCodeInput.length == 6,
                                colors = ButtonDefaults.buttonColors(containerColor = BentoPrimaryDark),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .heightIn(min = 52.dp)
                                    .testTag("button_join_room_code")
                            ) {
                                Text("JOIN", fontWeight = FontWeight.Black, color = Color.White)
                            }
                        }
                    }
                }
            }

            // My Active & Waiting Matches
            val resumableMatches = myMatches.filter { it.isActive || it.isWaiting }
            if (resumableMatches.isNotEmpty()) {
                item {
                    Text(
                        text = "YOUR ACTIVE GAMES (${resumableMatches.size})",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.8.sp,
                        color = BentoPrimary,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
                items(resumableMatches, key = { it.id }) { match ->
                    val myFaction = match.getPlayerFaction(currentUid)
                    val isMyTurn = match.isActive && myFaction?.name == match.activeFaction
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (isMyTurn) BentoPrimaryContainer.copy(alpha = 0.55f) else BentoSurface
                        ),
                        border = BorderStroke(1.dp, if (isMyTurn) BentoPrimary else BentoBorder),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = if (match.isWaiting) "Waiting • Code ${match.roomCode}" else "vs ${match.getOpponentName(currentUid)} (${match.getOpponentElo(currentUid)})",
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = BentoTextPrimary
                                    )
                                }
                                Text(
                                    text = when {
                                        match.isWaiting -> "Open for opponent to join"
                                        isMyTurn -> "YOUR TURN (${myFaction?.displayName}) • Move ${(match.moveCount / 2) + 1}"
                                        else -> "Opponent's Turn • Move ${(match.moveCount / 2) + 1}"
                                    },
                                    fontSize = 10.sp,
                                    fontWeight = if (isMyTurn) FontWeight.Black else FontWeight.Medium,
                                    color = if (isMyTurn) BentoPrimaryDark else BentoTextSecondary
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (match.isWaiting && match.hostUid == currentUid) {
                                    OutlinedButton(
                                        onClick = { onCancelWaitingMatch(match.id) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("button_cancel_room_${match.id}")
                                    ) {
                                        Text("Cancel", fontSize = 11.sp, color = BentoError)
                                    }
                                }
                                Button(
                                    onClick = { onResumeMatch(match) },
                                    colors = ButtonDefaults.buttonColors(containerColor = BentoPrimary),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("button_resume_match_${match.id}")
                                ) {
                                    Text(if (match.isWaiting) "Open" else "Play", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }
                        }
                    }
                }
            }

            // Live Open Challenges Lobby
            val joinableChallenges = openMatches.filter { it.hostUid != currentUid && it.guestUid.isBlank() }
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "OPEN CHALLENGES (${joinableChallenges.size})",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.8.sp,
                        color = BentoTextSecondary
                    )
                    Text(
                        text = "Live via Firestore",
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = BentoPrimary
                    )
                }
            }

            if (joinableChallenges.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = BentoSurfaceVariant),
                        border = BorderStroke(1.dp, BentoBorder),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.HourglassEmpty,
                                contentDescription = null,
                                tint = BentoTextSecondary,
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = "No open challenges in lobby right now.",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = BentoTextPrimary
                            )
                            Text(
                                text = "Tap Quick Match or Open Challenge above to host one and invite players!",
                                fontSize = 10.5.sp,
                                color = BentoTextSecondary
                            )
                        }
                    }
                }
            } else {
                items(joinableChallenges, key = { it.id }) { room ->
                    val clockLabel = if (room.matchTimerSeconds > 0) "${room.matchTimerSeconds / 60}m" else "Casual"
                    val turnLabel = if (room.turnTimerSeconds > 0) "${room.turnTimerSeconds}s/mv" else "Unlimited"
                    val mercCodes = room.mercenaries.mapNotNull { name ->
                        PieceType.entries.find { it.name == name }?.code
                    }.joinToString("")
                    Card(
                        colors = CardDefaults.cardColors(containerColor = BentoSurface),
                        border = BorderStroke(1.dp, BentoBorder),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(BentoPrimaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = room.hostName.take(1).uppercase(),
                                        fontWeight = FontWeight.Black,
                                        color = BentoPrimaryDark
                                    )
                                }
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = room.hostName,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = BentoTextPrimary
                                        )
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(BentoPrimaryDark)
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text("${room.hostElo}", fontSize = 9.sp, fontWeight = FontWeight.Black, color = Color.White)
                                        }
                                    }
                                    Text(
                                        text = "$clockLabel • $turnLabel • Pool [$mercCodes] • ${if (room.tournamentMimic) "Mimic" else "All Mighty"}",
                                        fontSize = 9.5.sp,
                                        color = BentoTextSecondary
                                    )
                                }
                            }

                            Button(
                                onClick = { onJoinMatchById(room.id) },
                                enabled = isOnlineUser && !isOnlineBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = BentoPrimary),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("button_accept_challenge_${room.id}")
                            ) {
                                Text("Play", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                    }
                }
            }

            // Completed Online Games saved in Firestore
            val completedOnlineMatches = myMatches.filter { it.isTerminal }
            if (completedOnlineMatches.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "RECENT CLOUD MATCHES (${completedOnlineMatches.size})",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.8.sp,
                            color = BentoPrimaryDark
                        )
                        Text(
                            text = "Saved in Firestore",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = BentoPrimary
                        )
                    }
                }
                items(completedOnlineMatches, key = { "done_${it.id}" }) { match ->
                    val myFaction = match.getPlayerFaction(currentUid)
                    val isDraw = match.winnerFaction == "DRAW"
                    val isWin = !isDraw && (match.winnerUid == currentUid || (myFaction != null && match.winnerFaction == myFaction.name))
                    val outcomeBadge = when {
                        isDraw -> "DRAW"
                        isWin -> "WIN"
                        else -> "LOSS"
                    }
                    Card(
                        colors = CardDefaults.cardColors(containerColor = BentoSurface),
                        border = BorderStroke(1.dp, BentoBorder),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(
                                                when {
                                                    isWin -> BentoPrimaryContainer
                                                    isDraw -> BentoSurfaceVariant
                                                    else -> BentoErrorContainer
                                                }
                                            )
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = outcomeBadge,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Black,
                                            color = when {
                                                isWin -> BentoPrimaryDark
                                                isDraw -> BentoTextSecondary
                                                else -> BentoError
                                            }
                                        )
                                    }
                                    Text(
                                        text = "vs ${match.getOpponentName(currentUid)} #${match.roomCode}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = BentoTextPrimary
                                    )
                                }
                                Text(
                                    text = "${match.status} • ${match.moveCount} plies",
                                    fontSize = 10.sp,
                                    color = BentoTextSecondary
                                )
                            }

                            OutlinedButton(
                                onClick = { onResumeMatch(match) },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, BentoPrimary),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("button_inspect_match_${match.id}")
                            ) {
                                Text(
                                    text = "Inspect",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BentoPrimary
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}
