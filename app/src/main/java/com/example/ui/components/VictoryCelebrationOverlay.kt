package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.model.Faction
import com.example.model.GameState
import com.example.model.GameStatus
import com.example.ui.theme.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * High-impact Victory Celebration Overlay with:
 * - Real-time Physics Particle System (Confetti & Sparkles)
 * - "On The Throne" coronation animation for the Victor
 * - "Sword Struck" defeat animation for the Loser
 * - Match statistics, SSN notation, and "Inspect Board" mode.
 */
@Composable
fun VictoryCelebrationOverlay(
    state: GameState,
    onRematch: () -> Unit,
    onMainMenu: () -> Unit,
    isOnlineMode: Boolean = false,
    eloDelta: Int? = null,
    currentElo: Int? = null,
    onlineMctsTrained: Boolean = false,
    rematchOfferedByMe: Boolean = false,
    rematchOfferedByOpponent: Boolean = false,
    onOfferOrAcceptRematch: () -> Unit = onRematch,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isDismissedForInspection by remember { mutableStateOf(true) }

    val isWin = state.winner != null
    val isWhiteWin = state.winner == Faction.WHITE
    val isBlackWin = state.winner == Faction.BLACK

    // Faction-Specific Particle and Highlight Theme Palettes
    val primaryVictorColor = when {
        isWhiteWin -> BentoPrimary // Royal Sovereign Purple & Gold
        isBlackWin -> Color(0xFFD0BCFF) // Obsidian Neon Violet & Crimson
        else -> Color(0xFF81C784) // Balanced Emerald for Draw
    }

    val victorAccentColor = when {
        isWhiteWin -> Color(0xFFFFD54F) // Radiant Imperial Gold
        isBlackWin -> Color(0xFFFF5252) // Neon Crimson Flare
        else -> Color(0xFFFFB74D) // Amber
    }

    val victorTitle = when {
        isWhiteWin -> "WHITE SOVEREIGN TRIUMPHANT!"
        isBlackWin -> "BLACK SHADOW SOVEREIGN WINS!"
        else -> "HONORABLE STALEMATE"
    }

    val victorySubtitle = when (state.status) {
        GameStatus.CHECKMATE -> if (state.statusMessage.contains("time", ignoreCase = true)) "${state.winner?.displayName?.uppercase()} Wins on Time" else "Sovereign Checkmate • Decisive Conquest"
        GameStatus.IMMOBILIZATION_VICTORY -> "Total Sovereign Immobilization"
        GameStatus.RESIGNATION -> "${state.winner?.displayName?.uppercase()} Wins by Resignation"
        GameStatus.DRAW_FIFTY_MOVES -> "Draw Declared • 50-Move Rule"
        GameStatus.DRAW_EIGHTY_MOVES -> "Draw Declared • 80-Move Low Momentum Rule"
        GameStatus.DRAW_INSUFFICIENT_MATERIAL -> "Draw Declared • Insufficient Material"
        GameStatus.DRAW_REPETITION -> "Draw Declared • Threefold Repetition"
        GameStatus.STALEMATE -> "Peaceful Stalemate • No Legal Moves"
        else -> state.statusMessage
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Continuous Ambient Particle Canvas (Sparkles & Confetti drifting over the screen)
        VictoryParticleCanvas(
            isWhiteWin = isWhiteWin,
            isBlackWin = isBlackWin,
            modifier = Modifier.fillMaxSize()
        )

        if (isDismissedForInspection) {
            // Floating pill button allowing player to view board duel with direct match controls
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp, start = 12.dp, end = 12.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .testTag("button_reopen_victory_modal"),
                color = BentoPrimaryDark,
                shadowElevation = 8.dp,
                border = BorderStroke(1.5.dp, primaryVictorColor)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .clickable { isDismissedForInspection = false }
                            .padding(end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = "Victory",
                            tint = victorAccentColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "STATS & SSN",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            color = Color.White,
                            letterSpacing = 0.5.sp
                        )
                    }

                    VerticalDivider(modifier = Modifier.height(20.dp), color = BentoBorderLight)

                    // Quick Rematch / Online Rematch Button
                    Button(
                        onClick = if (isOnlineMode && !rematchOfferedByMe) onOfferOrAcceptRematch else onRematch,
                        colors = ButtonDefaults.buttonColors(containerColor = primaryVictorColor),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("quick_button_rematch")
                    ) {
                        Icon(imageVector = Icons.Default.Refresh, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        val quickLabel = when {
                            !isOnlineMode -> "Rematch"
                            rematchOfferedByOpponent -> "Accept Rematch"
                            rematchOfferedByMe -> "Lobby"
                            else -> "Rematch"
                        }
                        Text(quickLabel, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }

                    // Quick Menu Button
                    OutlinedButton(
                        onClick = onMainMenu,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, BentoBorderLight),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("quick_button_main_menu")
                    ) {
                        Icon(imageVector = Icons.Default.Home, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("Menu", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        } else {
            // Main Victory Spotlight Modal Card
            Dialog(onDismissRequest = { isDismissedForInspection = true }) {
                VictoryDialogCard(
                    state = state,
                    isWhiteWin = isWhiteWin,
                    isBlackWin = isBlackWin,
                    isWin = isWin,
                    victorTitle = victorTitle,
                    victorySubtitle = victorySubtitle,
                    primaryVictorColor = primaryVictorColor,
                    victorAccentColor = victorAccentColor,
                    isOnlineMode = isOnlineMode,
                    eloDelta = eloDelta,
                    currentElo = currentElo,
                    onlineMctsTrained = onlineMctsTrained,
                    rematchOfferedByMe = rematchOfferedByMe,
                    rematchOfferedByOpponent = rematchOfferedByOpponent,
                    onInspectBoard = { isDismissedForInspection = true },
                    onRematch = onRematch,
                    onOfferOrAcceptRematch = onOfferOrAcceptRematch,
                    onMainMenu = onMainMenu,
                    context = context
                )
            }
        }
    }
}

/**
 * Animated Particle System rendering confetti bursts, star sparks, and glowing embers.
 */
@Composable
fun VictoryParticleCanvas(
    isWhiteWin: Boolean,
    isBlackWin: Boolean,
    modifier: Modifier = Modifier
) {
    val particleColors = remember(isWhiteWin, isBlackWin) {
        when {
            isWhiteWin -> listOf(
                Color(0xFFFFD54F), // Gold
                Color(0xFFFFA000), // Amber
                Color(0xFF6750A4), // Royal Sovereign Purple
                Color(0xFFFFFFFF), // Platinum White
                Color(0xFFE8DEF8)  // Lavender
            )
            isBlackWin -> listOf(
                Color(0xFFD0BCFF), // Neon Violet
                Color(0xFFFF5252), // Crimson
                Color(0xFF7C4DFF), // Deep Indigo
                Color(0xFF00E5FF), // Electric Cyan
                Color(0xFFFAFAFA)  // Silver
            )
            else -> listOf(
                Color(0xFF81C784), // Emerald
                Color(0xFFFFD54F), // Gold
                Color(0xFF64B5F6), // Sky Blue
                Color(0xFFFFFFFF)
            )
        }
    }

    // Initialize 85 active celebration particles with random trajectories
    val particles = remember {
        List(85) {
            CelebrationParticle(
                x = Random.nextFloat(),
                y = Random.nextFloat() * 0.4f, // Spawn across upper screen
                vx = (Random.nextFloat() - 0.5f) * 0.008f,
                vy = Random.nextFloat() * 0.005f + 0.002f,
                size = Random.nextFloat() * 8f + 4f,
                rotation = Random.nextFloat() * 360f,
                rotationSpeed = (Random.nextFloat() - 0.5f) * 8f,
                colorIndex = Random.nextInt(particleColors.size),
                shape = if (Random.nextBoolean()) ParticleShape.RECTANGLE else ParticleShape.STAR,
                alpha = Random.nextFloat() * 0.7f + 0.3f
            )
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "particles_animation")
    val frame by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "particle_frame"
    )

    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height

        for (p in particles) {
            // Update particle state dynamically
            p.x = (p.x + p.vx).let { if (it < 0f) 1f else if (it > 1f) 0f else it }
            p.y = (p.y + p.vy).let { if (it > 1.1f) -0.05f else it }
            p.rotation = (p.rotation + p.rotationSpeed) % 360f

            val px = p.x * width
            val py = p.y * height
            val color = particleColors[p.colorIndex % particleColors.size].copy(alpha = p.alpha)

            when (p.shape) {
                ParticleShape.RECTANGLE -> {
                    rotate(degrees = p.rotation, pivot = Offset(px, py)) {
                        drawRect(
                            color = color,
                            topLeft = Offset(px - p.size, py - p.size * 0.5f),
                            size = Size(p.size * 2f, p.size)
                        )
                    }
                }
                ParticleShape.STAR -> {
                    drawCircle(
                        color = color,
                        radius = p.size * 0.6f,
                        center = Offset(px, py)
                    )
                }
            }
        }
    }
}

private enum class ParticleShape {
    RECTANGLE,
    STAR
}

private class CelebrationParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var size: Float,
    var rotation: Float,
    var rotationSpeed: Float,
    var colorIndex: Int,
    var shape: ParticleShape,
    var alpha: Float
)

/**
 * Victorious Player Spotlight Dialog with:
 * - On The Throne animation for the Winner
 * - Sword Struck animation for the Loser
 * - Match analytics & SSN export
 */
@Composable
private fun VictoryDialogCard(
    state: GameState,
    isWhiteWin: Boolean,
    isBlackWin: Boolean,
    isWin: Boolean,
    victorTitle: String,
    victorySubtitle: String,
    primaryVictorColor: Color,
    victorAccentColor: Color,
    isOnlineMode: Boolean,
    eloDelta: Int?,
    currentElo: Int?,
    onlineMctsTrained: Boolean,
    rematchOfferedByMe: Boolean,
    rematchOfferedByOpponent: Boolean,
    onInspectBoard: () -> Unit,
    onRematch: () -> Unit,
    onOfferOrAcceptRematch: () -> Unit,
    onMainMenu: () -> Unit,
    context: Context
) {
    // Pulsing aura animation for the Victorious Player Crown
    val infiniteTransition = rememberInfiniteTransition(label = "crown_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.95f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    var showNotationDetails by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.92f),
        colors = CardDefaults.cardColors(containerColor = BentoSurface),
        shape = RoundedCornerShape(28.dp),
        border = BorderStroke(1.5.dp, primaryVictorColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Victor Spotlight Header Badge with Radiating Ring
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .scale(pulseScale)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                victorAccentColor.copy(alpha = 0.45f),
                                primaryVictorColor.copy(alpha = 0.2f),
                                Color.Transparent
                            )
                        )
                    )
                    .border(2.dp, primaryVictorColor, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when {
                        isWhiteWin -> Icons.Default.Shield
                        isBlackWin -> Icons.Default.AutoAwesome
                        else -> Icons.Default.Handshake
                    },
                    contentDescription = "Victor Badge",
                    tint = primaryVictorColor,
                    modifier = Modifier.size(30.dp)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Victor Banner Title
            Text(
                text = victorTitle,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center,
                letterSpacing = 0.8.sp,
                color = if (isBlackWin) Color(0xFFD0BCFF) else BentoPrimaryDark
            )

            // Victory Mechanism Subtitle
            Text(
                text = victorySubtitle,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                color = BentoTextSecondary,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
            )

            Spacer(modifier = Modifier.height(8.dp))

            // --- ANIMATION STAGE: On The Throne & Sword Struck ---
            if (state.winner != null) {
                val winner = state.winner!!
                val loser = winner.opponent
                VictoryDuelCinematicStage(
                    winnerFaction = winner,
                    loserFaction = loser,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                // If draw, show both factions
                VictoryDuelCinematicStage(
                    winnerFaction = Faction.WHITE,
                    loserFaction = Faction.BLACK,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Victorious Match Summary Bento Stats
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(BentoSurfaceVariant)
                    .border(1.dp, BentoBorderLight, RoundedCornerShape(14.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                VictoryStatColumn(
                    label = "TURNS",
                    value = "${state.fullMoveCount}",
                    icon = Icons.Default.History
                )
                VerticalDivider(modifier = Modifier.height(26.dp), color = BentoBorderLight)
                VictoryStatColumn(
                    label = "CAPTURES",
                    value = "${state.capturedWhitePieces.size + state.capturedBlackPieces.size}",
                    icon = Icons.Default.Gavel
                )
                VerticalDivider(modifier = Modifier.height(26.dp), color = BentoBorderLight)
                VictoryStatColumn(
                    label = "WINNER",
                    value = state.winner?.displayName ?: "DRAW",
                    icon = Icons.Default.EmojiEvents
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (isOnlineMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(BentoPrimaryContainer.copy(alpha = 0.7f))
                        .border(1.dp, BentoPrimary.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val deltaStr = when {
                        eloDelta == null -> "Updating Elo..."
                        eloDelta > 0 -> "+$eloDelta ELO"
                        eloDelta < 0 -> "$eloDelta ELO"
                        else -> "±0 ELO"
                    }
                    val deltaColor = when {
                        eloDelta == null -> BentoPrimaryDark
                        eloDelta > 0 -> Color(0xFF2E7D32)
                        eloDelta < 0 -> BentoError
                        else -> BentoPrimaryDark
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(imageVector = Icons.Default.EmojiEvents, contentDescription = null, tint = deltaColor, modifier = Modifier.size(16.dp))
                        Text(
                            text = if (currentElo != null) "$deltaStr • Rating: $currentElo" else deltaStr,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            color = deltaColor
                        )
                    }
                    if (onlineMctsTrained) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(BentoPrimaryDark)
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "AI BOOK TRAINED",
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.White
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            // Match Notation (SSN) Viewer Toggle Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = BentoSurfaceVariant),
                border = BorderStroke(1.dp, BentoBorderLight),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showNotationDetails = !showNotationDetails },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (showNotationDetails) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                contentDescription = null,
                                tint = BentoPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "MATCH NOTATION (SSN) • ${state.moveHistory.size} MOVES",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = BentoPrimary
                            )
                        }

                        IconButton(
                            onClick = {
                                val ssnMoves = state.moveHistory.mapIndexed { idx, move ->
                                    val turn = (idx / 2) + 1
                                    if (idx % 2 == 0) "$turn. ${move.toSsnString()}" else move.toSsnString()
                                }.joinToString(" ")
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                val clip = ClipData.newPlainText("SSN Notation", ssnMoves)
                                clipboard.setPrimaryClip(clip)
                                Toast.makeText(context, "SSN copied to clipboard!", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = "Copy SSN",
                                tint = BentoTextSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }

                    if (showNotationDetails) {
                        HorizontalDivider(color = BentoBorderLight, thickness = 0.5.dp, modifier = Modifier.padding(vertical = 4.dp))

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 140.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val turns = state.moveHistory.chunked(2)
                            turns.forEachIndexed { index, pair ->
                                val turnNum = index + 1
                                val whiteMove = pair.getOrNull(0)?.toSsnString() ?: ""
                                val blackMove = pair.getOrNull(1)?.toSsnString() ?: ""
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "$turnNum.",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = BentoTextSecondary,
                                        modifier = Modifier.width(26.dp)
                                    )
                                    Text(
                                        text = whiteMove,
                                        fontSize = 10.sp,
                                        color = BentoTextPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = blackMove,
                                        fontSize = 10.sp,
                                        color = BentoTextSecondary,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Action Buttons: Inspect Board, Main Menu, Rematch
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = onInspectBoard,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, BentoBorder),
                    modifier = Modifier.weight(1f).testTag("button_inspect_board"),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                ) {
                    Icon(imageVector = Icons.Default.Visibility, contentDescription = null, tint = BentoTextSecondary, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Inspect", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = BentoTextPrimary)
                }

                OutlinedButton(
                    onClick = onMainMenu,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, BentoBorder),
                    modifier = Modifier.weight(1f).testTag("button_main_menu"),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                ) {
                    Icon(imageVector = Icons.Default.Home, contentDescription = null, tint = BentoTextSecondary, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Menu", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = BentoTextPrimary)
                }

                Button(
                    onClick = if (isOnlineMode) {
                        if (rematchOfferedByMe) onRematch else onOfferOrAcceptRematch
                    } else {
                        onRematch
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = primaryVictorColor),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1.2f).testTag("button_rematch"),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                ) {
                    Icon(imageVector = Icons.Default.Refresh, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    val btnLabel = when {
                        !isOnlineMode -> "Rematch"
                        rematchOfferedByOpponent -> "Accept Rematch"
                        rematchOfferedByMe -> "Online Arena"
                        else -> "Offer Rematch"
                    }
                    Text(btnLabel, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun VictoryStatColumn(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = BentoPrimary, modifier = Modifier.size(12.dp))
            Text(text = label, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = BentoTextSecondary)
        }
        Text(text = value, fontSize = 11.sp, fontWeight = FontWeight.Black, color = BentoTextPrimary)
    }
}
