package com.example.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.Coordinate
import com.example.model.Faction
import com.example.model.GameState
import com.example.model.PieceType
import com.example.ui.theme.*
import kotlin.math.*
import kotlin.random.Random

/**
 * Keyframe Stage definition for 6-step Sprite Animation Sequences.
 */
enum class AnimationKind(
    val title: String,
    val subtitle: String,
    val isHoly: Boolean,
    val isWinner: Boolean,
    val drawableResId: Int,
    val keyframeNames: List<String>,
    val primaryColor: Color,
    val accentColor: Color
) {
    HOLY_ENTHRONEMENT(
        title = "HOLY ENTHRONEMENT",
        subtitle = "White Sovereign Ascends to Celestial Winged Throne",
        isHoly = true,
        isWinner = true,
        drawableResId = R.drawable.img_anim_holy_throne_1788028623074,
        keyframeNames = listOf("1. Genesis Light", "2. Wing Manifest", "3. Throne Rise", "4. Sovereign Seat", "5. Scepter Corona", "6. Divine Zenith"),
        primaryColor = Color(0xFFFFD54F),
        accentColor = Color(0xFF00E5FF)
    ),
    DEMONIC_ENTHRONEMENT(
        title = "DEMONIC CORONATION",
        subtitle = "Black Sovereign Claims Obsidian Horned Hellfire Throne",
        isHoly = false,
        isWinner = true,
        drawableResId = R.drawable.img_anim_demonic_throne_1788028638778,
        keyframeNames = listOf("1. Hellfire Rift", "2. Horn Spikes", "3. Crimson Eye", "4. Sovereign Seat", "5. Dark Scepter", "6. Infernal Climax"),
        primaryColor = Color(0xFFD0BCFF),
        accentColor = Color(0xFFFF1744)
    ),
    DEMONIC_SWORD_STRIKE(
        title = "DEMONIC STRIKE",
        subtitle = "White Sovereign Struck Down by Hellfire Broadsword",
        isHoly = false,
        isWinner = false,
        drawableResId = R.drawable.img_anim_demonic_strike_1788028660659,
        keyframeNames = listOf("1. Dark Gathering", "2. Blade Descent", "3. Terminal Drop", "4. HELL IMPACT", "5. Crown Shatter", "6. Obsidian Smolder"),
        primaryColor = Color(0xFFFF1744),
        accentColor = Color(0xFF7C4DFF)
    ),
    HOLY_SWORD_STRIKE(
        title = "CELESTIAL JUDGMENT",
        subtitle = "Black Sovereign Struck Down by Holy Radiant Blade",
        isHoly = true,
        isWinner = false,
        drawableResId = R.drawable.img_anim_holy_strike_1788028674554,
        keyframeNames = listOf("1. Heaven Aperture", "2. Winged Plunge", "3. Solar Trajectory", "4. HOLY BURST", "5. Light Fracture", "6. Divine Afterglow"),
        primaryColor = Color(0xFFFFD54F),
        accentColor = Color(0xFF00E5FF)
    )
}

/**
 * DIRECT ON-BOARD VICTORY DUEL ANIMATION OVERLAY.
 * Renders simultaneously on the real 11x11 board:
 * 1. Winner Sovereign square: Throne materializes and victor piece takes the seat with divine/hellfire halos.
 * 2. Loser Sovereign square: Giant Holy / Demonic sword drops and impales the tile, exploding in shockwaves and shattered crown shards.
 * 3. Board Connection: Dynamic celestial/infernal energy arc connecting both sovereign squares across the battlefield.
 */
@Composable
fun BoardVictoryDuelOverlay(
    state: GameState,
    isFlipped: Boolean,
    modifier: Modifier = Modifier
) {
    if (!state.isGameOver || state.winner == null) return

    val winnerFaction = state.winner!!
    val loserFaction = winnerFaction.opponent

    // Find real coordinates on the board
    val winnerCoord = state.board.entries.find { it.value.type == PieceType.SOVEREIGN && it.value.faction == winnerFaction }?.key
        ?: if (winnerFaction == Faction.WHITE) Coordinate(Coordinate.CENTER_FILE, 0) else Coordinate(Coordinate.CENTER_FILE, Coordinate.MAX_INDEX)

    val loserCoord = state.board.entries.find { it.value.type == PieceType.SOVEREIGN && it.value.faction == loserFaction }?.key
        ?: if (loserFaction == Faction.WHITE) Coordinate(Coordinate.CENTER_FILE, 0) else Coordinate(Coordinate.CENTER_FILE, Coordinate.MAX_INDEX)

    val winnerAnimKind = if (winnerFaction == Faction.WHITE) {
        AnimationKind.HOLY_ENTHRONEMENT
    } else {
        AnimationKind.DEMONIC_ENTHRONEMENT
    }

    val loserAnimKind = if (loserFaction == Faction.WHITE) {
        AnimationKind.DEMONIC_SWORD_STRIKE
    } else {
        AnimationKind.HOLY_SWORD_STRIKE
    }

    val winnerImage = ImageBitmap.imageResource(id = winnerAnimKind.drawableResId)
    val loserImage = ImageBitmap.imageResource(id = loserAnimKind.drawableResId)
    val frameCount = 6

    val infiniteTransition = rememberInfiniteTransition(label = "board_victory_duel")
    val animProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "duel_progress"
    )

    val activeFrame = (animProgress * frameCount).toInt().coerceIn(0, frameCount - 1)
    val subFrameProgress = (animProgress * frameCount) - activeFrame
    val isImpactFrame = activeFrame == 3 || activeFrame == 4

    // Board shake upon sword impact
    val shakeY = if (isImpactFrame) sin(subFrameProgress * PI * 8).toFloat() * (if (activeFrame == 3) 4.5f else 2f) else 0f
    val shakeX = if (isImpactFrame) cos(subFrameProgress * PI * 8).toFloat() * (if (activeFrame == 3) 3f else 1f) else 0f

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .testTag("board_victory_duel_overlay")
    ) {
        val boardW = size.width
        val boardH = size.height
        val cellSize = boardW / Coordinate.BOARD_SIZE.toFloat()
        val maxIdx = Coordinate.MAX_INDEX

        // Convert coordinate to board center pixel offset
        fun coordToCenter(coord: Coordinate): Offset {
            val fx = if (isFlipped) maxIdx - coord.file else coord.file
            val fy = if (isFlipped) coord.rank else maxIdx - coord.rank
            val cx = (fx + 0.5f) * cellSize + shakeX
            val cy = (fy + 0.5f) * cellSize + shakeY
            return Offset(cx, cy)
        }

        val winnerCenter = coordToCenter(winnerCoord)
        val loserCenter = coordToCenter(loserCoord)

        // 1. Draw Battlefield Connecting Ley-Line / Energy Arc between both Sovereigns
        drawBattlefieldEnergyArc(
            start = winnerCenter,
            end = loserCenter,
            progress = animProgress,
            activeFrame = activeFrame,
            winnerColor = winnerAnimKind.primaryColor,
            loserColor = loserAnimKind.primaryColor
        )

        // 2. Render Loser: Giant Sword Struck Animation on Loser's Square
        drawBoardKeyframeSprite(
            center = loserCenter,
            imageBitmap = loserImage,
            activeFrame = activeFrame,
            frameCount = frameCount,
            cellSize = cellSize,
            animKind = loserAnimKind
        )

        // Loser Ground Shockwave & Shattered Crown on Impact
        if (isImpactFrame) {
            drawOnBoardImpactFX(
                center = loserCenter,
                subProgress = subFrameProgress,
                cellSize = cellSize,
                primaryColor = loserAnimKind.primaryColor,
                accentColor = loserAnimKind.accentColor,
                isHoly = loserAnimKind.isHoly
            )
        }

        // 3. Render Winner: Glorious Throne Coronation on Winner's Square
        drawBoardKeyframeSprite(
            center = winnerCenter,
            imageBitmap = winnerImage,
            activeFrame = activeFrame,
            frameCount = frameCount,
            cellSize = cellSize,
            animKind = winnerAnimKind
        )

        // Winner Sovereign God-Rays & Divine/Hellfire Aura Halo on Board
        drawOnBoardVictorHalo(
            center = winnerCenter,
            activeFrame = activeFrame,
            subProgress = subFrameProgress,
            cellSize = cellSize,
            primaryColor = winnerAnimKind.primaryColor,
            accentColor = winnerAnimKind.accentColor,
            isHoly = winnerAnimKind.isHoly,
            time = animProgress
        )

        // 4. Ambient battlefield sparks & embers drifting across the 11x11 board
        drawBoardAmbientEmbers(
            winnerCenter = winnerCenter,
            loserCenter = loserCenter,
            time = animProgress,
            boardW = boardW,
            boardH = boardH,
            primaryColor = winnerAnimKind.primaryColor,
            accentColor = loserAnimKind.primaryColor
        )
    }
}

/**
 * Draws a sliced sprite keyframe centered over a specific board tile with high visual fidelity.
 */
private fun DrawScope.drawBoardKeyframeSprite(
    center: Offset,
    imageBitmap: ImageBitmap,
    activeFrame: Int,
    frameCount: Int,
    cellSize: Float,
    animKind: AnimationKind
) {
    val imgW = imageBitmap.width
    val imgH = imageBitmap.height
    val singleFrameW = imgW / frameCount

    val srcX = activeFrame * singleFrameW
    val srcOffset = IntOffset(srcX, 0)
    val srcSize = IntSize(singleFrameW, imgH)

    // Make the animation span ~2.7 board cells for grand cinematic visibility
    val dstSizePx = (cellSize * 2.75f).toInt()
    val dstOffset = IntOffset(
        (center.x - dstSizePx / 2f).toInt(),
        (center.y - dstSizePx / 2f).toInt()
    )

    // Base glowing halo under the sprite
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                animKind.primaryColor.copy(alpha = 0.45f),
                animKind.accentColor.copy(alpha = 0.15f),
                Color.Transparent
            ),
            center = center,
            radius = dstSizePx * 0.55f
        ),
        radius = dstSizePx * 0.55f,
        center = center
    )

    // Draw Sliced High-Res Keyframe Sprite
    drawImage(
        image = imageBitmap,
        srcOffset = srcOffset,
        srcSize = srcSize,
        dstOffset = dstOffset,
        dstSize = IntSize(dstSizePx, dstSizePx),
        filterQuality = FilterQuality.High
    )
}

/**
 * Draws ground fissures, shockwave rings, and shattered crown sparks on the loser's tile.
 */
private fun DrawScope.drawOnBoardImpactFX(
    center: Offset,
    subProgress: Float,
    cellSize: Float,
    primaryColor: Color,
    accentColor: Color,
    isHoly: Boolean
) {
    val shockwaveRadius = (cellSize * 0.6f) + subProgress * (cellSize * 2.8f)
    val alpha = (1f - subProgress).coerceIn(0f, 1f)

    // Expanding Primary Shockwave Ring over surrounding board squares
    drawCircle(
        color = primaryColor.copy(alpha = alpha * 0.85f),
        radius = shockwaveRadius,
        center = center,
        style = Stroke(width = 3.5f * (1f - subProgress))
    )

    // Secondary Accent Ring
    drawCircle(
        color = accentColor.copy(alpha = alpha * 0.7f),
        radius = shockwaveRadius * 0.75f,
        center = center,
        style = Stroke(width = 2f)
    )

    // 8 Ground Cracks / Impact Fissures radiating into adjacent tiles
    val crackCount = 8
    for (i in 0 until crackCount) {
        val angle = (i * (360f / crackCount) + 22.5f) * (PI / 180f)
        val startDist = cellSize * 0.3f
        val endDist = cellSize * (1.2f + (i % 3) * 0.4f) * (0.6f + subProgress * 0.4f)

        val x1 = center.x + (cos(angle) * startDist).toFloat()
        val y1 = center.y + (sin(angle) * startDist).toFloat()
        val x2 = center.x + (cos(angle) * endDist).toFloat()
        val y2 = center.y + (sin(angle) * endDist).toFloat()

        drawLine(
            color = primaryColor.copy(alpha = alpha),
            start = Offset(x1, y1),
            end = Offset(x2, y2),
            strokeWidth = 2.5f * (1f - subProgress)
        )
    }

    // Shattered Crown / Spark Particles bursting over the board
    val sparkCount = 14
    for (i in 0 until sparkCount) {
        val sparkAngle = (i * (360f / sparkCount) + subProgress * 60f) * (PI / 180f)
        val dist = subProgress * (cellSize * 2.2f) * (0.7f + (i % 4) * 0.2f)
        val sx = center.x + (cos(sparkAngle) * dist).toFloat()
        val sy = center.y + (sin(sparkAngle) * dist).toFloat()

        drawCircle(
            color = if (i % 2 == 0) primaryColor.copy(alpha = alpha) else accentColor.copy(alpha = alpha),
            radius = 3f * (1f - subProgress),
            center = Offset(sx, sy)
        )
    }
}

/**
 * Draws celestial god-rays, royal corona, and divine aura over the winner's tile.
 */
private fun DrawScope.drawOnBoardVictorHalo(
    center: Offset,
    activeFrame: Int,
    subProgress: Float,
    cellSize: Float,
    primaryColor: Color,
    accentColor: Color,
    isHoly: Boolean,
    time: Float
) {
    val haloRadius = cellSize * (1.4f + (activeFrame / 6f) * 0.3f)

    // Outer divine halo ring
    drawCircle(
        color = primaryColor.copy(alpha = 0.6f),
        radius = haloRadius,
        center = center,
        style = Stroke(width = 2.2f)
    )

    // Rotating 360-degree God-Rays
    val rayCount = if (isHoly) 12 else 8
    val rotOffset = (time * 180f) % 360f

    for (i in 0 until rayCount) {
        val angle = (i * (360f / rayCount) + rotOffset) * (PI / 180f)
        val rayLen = cellSize * (1.6f + sin(time * 6.28f + i) * 0.3f)
        val rx = center.x + (cos(angle) * rayLen).toFloat()
        val ry = center.y + (sin(angle) * rayLen).toFloat()

        drawLine(
            color = if (i % 2 == 0) primaryColor.copy(alpha = 0.45f) else accentColor.copy(alpha = 0.3f),
            start = center,
            end = Offset(rx, ry),
            strokeWidth = if (isHoly) 2.2f else 1.8f
        )
    }
}

/**
 * Draws energy arc connecting the two sovereign tiles on the board.
 */
private fun DrawScope.drawBattlefieldEnergyArc(
    start: Offset,
    end: Offset,
    progress: Float,
    activeFrame: Int,
    winnerColor: Color,
    loserColor: Color
) {
    // Pulsing battlefield line
    val pulseAlpha = (0.25f + sin(progress * PI * 4).toFloat() * 0.15f).coerceIn(0.1f, 0.5f)

    drawLine(
        brush = Brush.linearGradient(
            colors = listOf(winnerColor.copy(alpha = pulseAlpha), loserColor.copy(alpha = pulseAlpha)),
            start = start,
            end = end
        ),
        start = start,
        end = end,
        strokeWidth = 2.5f
    )

    // Traveling energy sparks along the line
    for (i in 0..2) {
        val sparkPos = (progress * 2f + i * 0.33f) % 1f
        val sx = start.x + (end.x - start.x) * sparkPos
        val sy = start.y + (end.y - start.y) * sparkPos

        drawCircle(
            color = if (i % 2 == 0) winnerColor else loserColor,
            radius = 3.5f,
            center = Offset(sx, sy)
        )
    }
}

/**
 * Draws floating motes and embers over the whole 11x11 board canvas.
 */
private fun DrawScope.drawBoardAmbientEmbers(
    winnerCenter: Offset,
    loserCenter: Offset,
    time: Float,
    boardW: Float,
    boardH: Float,
    primaryColor: Color,
    accentColor: Color
) {
    val count = 16
    for (i in 0 until count) {
        val phase = (time * 1.5f + i * (1f / count)) % 1f
        val angle = i * (2 * PI / count)
        val radius = 40f + phase * (boardW * 0.45f)

        val x = ((winnerCenter.x + loserCenter.x) / 2f + cos(angle + phase * 2f) * radius).toFloat()
        val y = ((winnerCenter.y + loserCenter.y) / 2f + sin(angle + phase * 2f) * radius - phase * 50f).toFloat()

        if (x in 0f..boardW && y in 0f..boardH) {
            val alpha = (sin(phase * PI) * 0.6f).toFloat().coerceIn(0f, 1f)
            drawCircle(
                color = if (i % 2 == 0) primaryColor.copy(alpha = alpha) else accentColor.copy(alpha = alpha),
                radius = 2.2f * (1f - phase * 0.4f),
                center = Offset(x, y)
            )
        }
    }
}

/**
 * Natural 6-Frame Sprite & Keyframe Animator component (used for inspector/codex).
 */
@Composable
fun SpriteKeyframeAnimator(
    animationKind: AnimationKind,
    modifier: Modifier = Modifier
) {
    val imageBitmap = ImageBitmap.imageResource(id = animationKind.drawableResId)
    val frameCount = 6

    var isPaused by remember { mutableStateOf(false) }
    var manualFrame by remember { mutableIntStateOf(0) }
    var playbackSpeed by remember { mutableFloatStateOf(1f) }

    val infiniteTransition = rememberInfiniteTransition(label = "sprite_keyframe_loop")

    val animProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween((3600 / playbackSpeed).toInt(), easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "keyframe_progress"
    )

    val activeFrame = if (isPaused) manualFrame.coerceIn(0, frameCount - 1) else (animProgress * frameCount).toInt().coerceIn(0, frameCount - 1)
    val subFrameProgress = if (isPaused) 0.5f else (animProgress * frameCount) - activeFrame

    val isImpactFrame = activeFrame == 3 || activeFrame == 4
    val cameraShakeY = if (isImpactFrame && !isPaused) sin(subFrameProgress * PI * 6).toFloat() * (if (activeFrame == 3) 5.5f else 2.5f) else 0f
    val cameraShakeX = if (isImpactFrame && !isPaused) cos(subFrameProgress * PI * 6).toFloat() * (if (activeFrame == 3) 3.5f else 1.5f) else 0f

    val keyframeScale = when (activeFrame) {
        3 -> 1.06f + (1f - subFrameProgress) * 0.04f
        4 -> 1.03f
        5 -> 1.01f
        else -> 1.0f
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.verticalGradient(
                    colors = if (animationKind.isHoly) listOf(Color(0xFF191428), Color(0xFF241A38), Color(0xFF100C1B)) else listOf(Color(0xFF220812), Color(0xFF2A0C1A), Color(0xFF0F0308))
                )
            )
            .border(
                1.5.dp,
                Brush.horizontalGradient(listOf(animationKind.accentColor.copy(alpha = 0.5f), animationKind.primaryColor, animationKind.accentColor.copy(alpha = 0.5f))),
                RoundedCornerShape(18.dp)
            )
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    shape = CircleShape,
                    color = animationKind.primaryColor.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, animationKind.primaryColor)
                ) {
                    Icon(
                        imageVector = if (animationKind.isWinner) Icons.Default.EmojiEvents else Icons.Default.Shield,
                        contentDescription = null,
                        tint = animationKind.primaryColor,
                        modifier = Modifier.padding(4.dp).size(13.dp)
                    )
                }

                Column {
                    Text(text = animationKind.title, fontSize = 11.sp, fontWeight = FontWeight.Black, color = Color.White, letterSpacing = 0.8.sp)
                    Text(text = animationKind.subtitle, fontSize = 9.sp, fontWeight = FontWeight.Medium, color = BentoTextSecondary)
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = BentoSurfaceVariant,
                border = BorderStroke(1.dp, BentoBorderLight),
                modifier = Modifier.clickable { playbackSpeed = if (playbackSpeed == 1f) 0.5f else 1f }
            ) {
                Text(
                    text = if (playbackSpeed == 1f) "1.0x (60fps)" else "0.5x (Slow-Mo)",
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = animationKind.accentColor,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.Black)
                .border(1.dp, animationKind.primaryColor.copy(alpha = 0.4f), RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize().scale(keyframeScale)) {
                val canvasW = size.width
                val canvasH = size.height

                val imgW = imageBitmap.width
                val imgH = imageBitmap.height
                val singleFrameWidth = imgW / frameCount

                val srcX = activeFrame * singleFrameWidth
                val srcOffset = IntOffset(srcX, 0)
                val srcSize = IntSize(singleFrameWidth, imgH)

                val scale = min(canvasW / singleFrameWidth.toFloat(), canvasH / imgH.toFloat()) * 1.02f
                val dstW = (singleFrameWidth * scale).toInt()
                val dstH = (imgH * scale).toInt()
                val dstX = ((canvasW - dstW) / 2f + cameraShakeX).toInt()
                val dstY = ((canvasH - dstH) / 2f + cameraShakeY).toInt()

                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(animationKind.primaryColor.copy(alpha = if (isImpactFrame) 0.35f else 0.15f), animationKind.accentColor.copy(alpha = 0.05f), Color.Transparent),
                        center = Offset(canvasW / 2f, canvasH / 2f),
                        radius = canvasW * 0.65f
                    )
                )

                drawImage(
                    image = imageBitmap,
                    srcOffset = srcOffset,
                    srcSize = srcSize,
                    dstOffset = IntOffset(dstX, dstY),
                    dstSize = IntSize(dstW, dstH),
                    filterQuality = FilterQuality.High
                )

                if (isImpactFrame) {
                    val shockwaveRadius = 20f + subFrameProgress * 95f
                    val alpha = (1f - subFrameProgress).coerceIn(0f, 1f)
                    drawCircle(color = animationKind.primaryColor.copy(alpha = alpha * 0.9f), radius = shockwaveRadius, center = Offset(canvasW / 2f, canvasH * 0.58f), style = Stroke(width = 3.5f * (1f - subFrameProgress)))
                }

                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f)),
                        center = Offset(canvasW / 2f, canvasH / 2f),
                        radius = canvasW * 0.72f
                    )
                )
            }

            Surface(
                modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp),
                color = Color.Black.copy(alpha = 0.75f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, animationKind.primaryColor.copy(alpha = 0.8f))
            ) {
                Text(
                    text = "Keyframe ${activeFrame + 1}/6: ${animationKind.keyframeNames.getOrElse(activeFrame) { "Active" }}",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = animationKind.primaryColor,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            for (i in 0 until frameCount) {
                val isCurrent = activeFrame == i
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            isPaused = true
                            manualFrame = i
                        },
                    color = if (isCurrent) animationKind.primaryColor else BentoSurfaceVariant,
                    border = BorderStroke(if (isCurrent) 1.5.dp else 1.dp, if (isCurrent) Color.White else BentoBorderLight),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(text = "F${i + 1}", fontSize = 10.sp, fontWeight = if (isCurrent) FontWeight.Black else FontWeight.Normal, color = if (isCurrent) Color.Black else BentoTextSecondary)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(onClick = { isPaused = true; manualFrame = if (activeFrame <= 0) frameCount - 1 else activeFrame - 1 }, modifier = Modifier.size(30.dp)) {
                    Icon(imageVector = Icons.Default.SkipPrevious, contentDescription = "Previous Frame", tint = Color.White, modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = { isPaused = !isPaused }, modifier = Modifier.size(30.dp)) {
                    Icon(imageVector = if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause, contentDescription = if (isPaused) "Play" else "Pause", tint = animationKind.primaryColor, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = { isPaused = true; manualFrame = (activeFrame + 1) % frameCount }, modifier = Modifier.size(30.dp)) {
                    Icon(imageVector = Icons.Default.SkipNext, contentDescription = "Next Frame", tint = Color.White, modifier = Modifier.size(16.dp))
                }
            }

            Text(text = if (isPaused) "⏸ Paused (Tap frames)" else "▶ Keyframe Sequence", fontSize = 9.sp, fontWeight = FontWeight.Medium, color = BentoTextSecondary)

            IconButton(onClick = { isPaused = false; manualFrame = 0 }, modifier = Modifier.size(30.dp)) {
                Icon(imageVector = Icons.Default.Refresh, contentDescription = "Loop Animation", tint = animationKind.accentColor, modifier = Modifier.size(16.dp))
            }
        }
    }
}

/**
 * Dual Showcase Cinematic Stage featuring tabs for Winner & Loser
 */
@Composable
fun VictoryDuelCinematicStage(
    winnerFaction: Faction,
    loserFaction: Faction,
    modifier: Modifier = Modifier
) {
    var selectedAnim by remember {
        mutableStateOf(if (winnerFaction == Faction.WHITE) AnimationKind.HOLY_ENTHRONEMENT else AnimationKind.DEMONIC_ENTHRONEMENT)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(BentoSurfaceVariant)
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val winnerKind = if (winnerFaction == Faction.WHITE) AnimationKind.HOLY_ENTHRONEMENT else AnimationKind.DEMONIC_ENTHRONEMENT
            val loserKind = if (loserFaction == Faction.WHITE) AnimationKind.DEMONIC_SWORD_STRIKE else AnimationKind.HOLY_SWORD_STRIKE

            Button(
                onClick = { selectedAnim = winnerKind },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (selectedAnim == winnerKind) (if (winnerFaction == Faction.WHITE) BentoPrimary else Color(0xFF673AB7)) else Color.Transparent,
                    contentColor = if (selectedAnim == winnerKind) Color.White else BentoTextSecondary
                ),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(vertical = 6.dp)
            ) {
                Text(text = if (winnerFaction == Faction.WHITE) "👑 Holy Throne (Victor)" else "👑 Demonic Throne (Victor)", fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
            }

            Button(
                onClick = { selectedAnim = loserKind },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (selectedAnim == loserKind) (if (loserFaction == Faction.WHITE) Color(0xFFB71C1C) else Color(0xFF00838F)) else Color.Transparent,
                    contentColor = if (selectedAnim == loserKind) Color.White else BentoTextSecondary
                ),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(vertical = 6.dp)
            ) {
                Text(text = if (loserFaction == Faction.WHITE) "⚔️ Demonic Blade (Loser)" else "⚔️ Holy Blade (Loser)", fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            AnimationKind.values().forEach { kind ->
                val isSelected = selectedAnim == kind
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { selectedAnim = kind },
                    color = if (isSelected) kind.primaryColor.copy(alpha = 0.25f) else BentoSurfaceVariant,
                    border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) kind.primaryColor else BentoBorderLight),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Box(modifier = Modifier.padding(vertical = 4.dp, horizontal = 2.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = when (kind) {
                                AnimationKind.HOLY_ENTHRONEMENT -> "👑 Holy"
                                AnimationKind.DEMONIC_ENTHRONEMENT -> "👑 Demon"
                                AnimationKind.DEMONIC_SWORD_STRIKE -> "⚔️ D-Strike"
                                AnimationKind.HOLY_SWORD_STRIKE -> "⚔️ H-Strike"
                            },
                            fontSize = 8.5.sp,
                            fontWeight = if (isSelected) FontWeight.Black else FontWeight.Normal,
                            color = if (isSelected) Color.White else BentoTextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        SpriteKeyframeAnimator(
            animationKind = selectedAnim,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
