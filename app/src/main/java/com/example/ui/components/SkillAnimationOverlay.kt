package com.example.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.example.model.*
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import kotlin.math.*

/**
 * High-performance Compose Canvas overlay for unit movement trails and unique mercenary skill FX.
 */
@Composable
fun SkillAnimationOverlay(
    lastMove: Move?,
    isFlipped: Boolean,
    modifier: Modifier = Modifier
) {
    if (lastMove == null) return

    val animProgress = remember(lastMove) { Animatable(0f) }
    val pulseProgress = remember(lastMove) { Animatable(0f) }

    LaunchedEffect(lastMove) {
        animProgress.snapTo(0f)
        pulseProgress.snapTo(0f)
        launch {
            animProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing)
            )
        }
        launch {
            pulseProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 800, easing = LinearEasing)
            )
        }
    }

    val progress = animProgress.value
    val pulse = pulseProgress.value
    if (progress >= 1f && pulse >= 1f) return

    Canvas(modifier = modifier.fillMaxSize()) {
        val boardDiv = Coordinate.BOARD_SIZE.toFloat()
        val maxIdx = Coordinate.MAX_INDEX
        val cellWidth = size.width / boardDiv
        val cellHeight = size.height / boardDiv

        fun getCenter(coord: Coordinate): Offset {
            val cx = if (isFlipped) {
                ((maxIdx - coord.file) + 0.5f) * cellWidth
            } else {
                (coord.file + 0.5f) * cellWidth
            }
            val cy = if (isFlipped) {
                (coord.rank + 0.5f) * cellHeight
            } else {
                ((maxIdx - coord.rank) + 0.5f) * cellHeight
            }
            return Offset(cx, cy)
        }

        when (lastMove) {
            is Move.StandardMove -> {
                drawStandardMoveTrail(
                    from = getCenter(lastMove.from),
                    to = getCenter(lastMove.to),
                    progress = progress,
                    isWhite = lastMove.piece.faction == Faction.WHITE,
                    cellSize = cellWidth
                )
            }
            is Move.CaptureMove -> {
                drawCaptureStrikeFX(
                    from = getCenter(lastMove.from),
                    to = getCenter(lastMove.to),
                    progress = progress,
                    cellSize = cellWidth
                )
            }
            is Move.DropMove -> {
                drawSummoningBeaconFX(
                    target = getCenter(lastMove.to),
                    progress = progress,
                    cellSize = cellWidth
                )
            }
            is Move.RangerVolley -> {
                drawRangerVolleyFX(
                    from = getCenter(lastMove.rangerCoord),
                    target = getCenter(lastMove.targetCoord),
                    progress = progress,
                    cellSize = cellWidth
                )
            }
            is Move.IllusionistSwap -> {
                drawIllusionistSwapFX(
                    posA = getCenter(lastMove.from),
                    posB = getCenter(lastMove.targetCoord),
                    progress = progress,
                    cellSize = cellWidth
                )
            }
            is Move.ZealotBloodlust -> {
                drawZealotBloodlustFX(
                    from = getCenter(lastMove.from),
                    strike = getCenter(lastMove.captureCoord),
                    bonus = getCenter(lastMove.bonusCoord),
                    progress = progress,
                    cellSize = cellWidth
                )
            }
            is Move.GolemPush -> {
                drawGolemPushFX(
                    from = getCenter(lastMove.from),
                    enemy = getCenter(lastMove.enemyCoord),
                    pushed = lastMove.pushedCoord?.let { getCenter(it) },
                    isCrush = lastMove.isCrushCapture,
                    progress = progress,
                    cellSize = cellWidth
                )
            }
            is Move.DervishCleave -> {
                drawDervishWhirlwindFX(
                    center = getCenter(lastMove.to),
                    cleavedTargets = lastMove.cleavedPieces.map { getCenter(it.first) },
                    progress = progress,
                    cellSize = cellWidth
                )
            }
            is Move.NecromancerRaise -> {
                drawNecromancerRitualFX(
                    necroPos = getCenter(lastMove.necromancerCoord),
                    spawnPos = getCenter(lastMove.spawnCoord),
                    progress = progress,
                    cellSize = cellWidth
                )
            }
            is Move.DragoonImpale -> {
                drawDragoonImpaleFX(
                    from = getCenter(lastMove.from),
                    landing = getCenter(lastMove.landingCoord),
                    impaledTargets = lastMove.impaledPieces.map { getCenter(it.first) },
                    progress = progress,
                    cellSize = cellWidth
                )
            }
            is Move.AlmightyTransform -> {
                drawAlmightyMorphFX(
                    pos = getCenter(lastMove.coord),
                    isRevert = lastMove.targetType == null,
                    progress = progress,
                    cellSize = cellWidth
                )
            }
            is Move.PlantMine -> {
                drawSummoningBeaconFX(
                    target = getCenter(lastMove.mineCoord),
                    progress = progress,
                    cellSize = cellWidth
                )
            }
            is Move.DetonateMine -> {
                drawDervishWhirlwindFX(
                    center = getCenter(lastMove.mineCoord),
                    cleavedTargets = lastMove.detonatedPieces.map { getCenter(it.first) },
                    progress = progress,
                    cellSize = cellWidth
                )
            }
            is Move.CommandReposition -> {
                drawStandardMoveTrail(
                    from = getCenter(lastMove.targetCoord),
                    to = getCenter(lastMove.destinationCoord),
                    progress = progress,
                    isWhite = lastMove.faction == Faction.WHITE,
                    cellSize = cellWidth
                )
            }
            is Move.TrebuchetBombard -> {
                val targetCenter = lastMove.targetZoneCoords.firstOrNull()?.let { getCenter(it) }
                    ?: getCenter(lastMove.trebuchetCoord)
                drawCaptureStrikeFX(
                    from = getCenter(lastMove.trebuchetCoord),
                    to = targetCenter,
                    progress = progress,
                    cellSize = cellWidth
                )
            }
            is Move.PassBonusMove -> {}
        }
    }
}

// 1. Standard Move Motion Trail
private fun DrawScope.drawStandardMoveTrail(
    from: Offset,
    to: Offset,
    progress: Float,
    isWhite: Boolean,
    cellSize: Float
) {
    val alpha = (1f - progress).coerceIn(0f, 1f)
    val color = if (isWhite) BentoPrimary else BentoPrimaryDark
    val currentPos = Offset(
        x = from.x + (to.x - from.x) * progress,
        y = from.y + (to.y - from.y) * progress
    )

    // Motion line
    drawLine(
        brush = Brush.linearGradient(
            colors = listOf(color.copy(alpha = 0.1f), color.copy(alpha = alpha * 0.7f)),
            start = from,
            end = currentPos
        ),
        start = from,
        end = currentPos,
        strokeWidth = 3f,
        cap = StrokeCap.Round
    )

    // Floating leading orb
    drawCircle(
        color = color.copy(alpha = alpha * 0.9f),
        radius = cellSize * 0.14f * (1f - progress * 0.3f),
        center = currentPos
    )
    drawCircle(
        color = Color.White.copy(alpha = alpha),
        radius = cellSize * 0.07f,
        center = currentPos
    )
}

// 2. Capture Strike FX
private fun DrawScope.drawCaptureStrikeFX(
    from: Offset,
    to: Offset,
    progress: Float,
    cellSize: Float
) {
    val alpha = (1f - progress).coerceIn(0f, 1f)

    // Dash trail
    drawLine(
        brush = Brush.linearGradient(
            colors = listOf(BentoPrimary.copy(alpha = alpha * 0.2f), BentoError.copy(alpha = alpha * 0.8f)),
            start = from,
            end = to
        ),
        start = from,
        end = to,
        strokeWidth = 4f,
        cap = StrokeCap.Round
    )

    // Impact blast ring on destination
    val ringRadius = cellSize * (0.3f + progress * 0.6f)
    drawCircle(
        color = BentoError.copy(alpha = alpha * 0.8f),
        radius = ringRadius,
        center = to,
        style = Stroke(width = 4f * (1f - progress))
    )

    // Impact cross slash sparks
    val sparkLen = cellSize * 0.45f * (1f - progress)
    for (i in 0..3) {
        val angle = (i * 90f + 45f) * (PI / 180f).toFloat()
        val sparkEnd = Offset(
            x = to.x + cos(angle) * sparkLen,
            y = to.y + sin(angle) * sparkLen
        )
        drawLine(
            color = Color(0xFFFFD54F).copy(alpha = alpha),
            start = to,
            end = sparkEnd,
            strokeWidth = 2.5f,
            cap = StrokeCap.Round
        )
    }
}

// 3. Summoning / Drop Beacon FX
private fun DrawScope.drawSummoningBeaconFX(
    target: Offset,
    progress: Float,
    cellSize: Float
) {
    val alpha = (1f - progress).coerceIn(0f, 1f)
    val ringRadius = cellSize * (0.2f + progress * 0.7f)

    // Expanding celestial summon circle
    drawCircle(
        color = BentoPrimary.copy(alpha = alpha * 0.85f),
        radius = ringRadius,
        center = target,
        style = Stroke(width = 3.5f * (1f - progress))
    )

    // Concentric inner rune
    drawCircle(
        color = BentoPrimaryLight.copy(alpha = alpha * 0.6f),
        radius = ringRadius * 0.6f,
        center = target,
        style = Stroke(width = 2f)
    )

    // Descending vertical light beam effect
    val beamHeight = cellSize * 2f * (1f - progress)
    drawLine(
        brush = Brush.verticalGradient(
            colors = listOf(Color.Transparent, BentoPrimaryLight.copy(alpha = alpha * 0.8f), Color.White.copy(alpha = alpha)),
            startY = target.y - beamHeight,
            endY = target.y
        ),
        start = Offset(target.x, target.y - beamHeight),
        end = target,
        strokeWidth = 6f,
        cap = StrokeCap.Round
    )
}

// 4. Ranger Sniper Volley FX
private fun DrawScope.drawRangerVolleyFX(
    from: Offset,
    target: Offset,
    progress: Float,
    cellSize: Float
) {
    val alpha = (1f - progress).coerceIn(0f, 1f)
    val arrowPos = Offset(
        x = from.x + (target.x - from.x) * progress.coerceIn(0f, 1f),
        y = from.y + (target.y - from.y) * progress.coerceIn(0f, 1f)
    )

    // Emerald Sniper laser sight
    drawLine(
        color = Color(0xFF00E676).copy(alpha = alpha * 0.5f),
        start = from,
        end = target,
        strokeWidth = 2f,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), progress * 20f)
    )

    // Flying energy arrow
    val angle = atan2(target.y - from.y, target.x - from.x)
    val arrowLen = cellSize * 0.35f
    val arrowBack = Offset(
        x = arrowPos.x - cos(angle) * arrowLen,
        y = arrowPos.y - sin(angle) * arrowLen
    )
    drawLine(
        brush = Brush.linearGradient(
            colors = listOf(Color.Transparent, Color(0xFF00E676).copy(alpha = alpha), Color.White.copy(alpha = alpha)),
            start = arrowBack,
            end = arrowPos
        ),
        start = arrowBack,
        end = arrowPos,
        strokeWidth = 4f,
        cap = StrokeCap.Round
    )

    // Target crosshair reticle
    val reticleRadius = cellSize * 0.4f * (1f - progress * 0.4f)
    drawCircle(
        color = Color(0xFF00E676).copy(alpha = alpha * 0.9f),
        radius = reticleRadius,
        center = target,
        style = Stroke(width = 2.5f)
    )
    // Crosshair ticks
    val tickSize = cellSize * 0.15f
    drawLine(
        color = Color.White.copy(alpha = alpha),
        start = Offset(target.x - reticleRadius - tickSize, target.y),
        end = Offset(target.x - reticleRadius + tickSize, target.y),
        strokeWidth = 2f
    )
    drawLine(
        color = Color.White.copy(alpha = alpha),
        start = Offset(target.x + reticleRadius - tickSize, target.y),
        end = Offset(target.x + reticleRadius + tickSize, target.y),
        strokeWidth = 2f
    )
    drawLine(
        color = Color.White.copy(alpha = alpha),
        start = Offset(target.x, target.y - reticleRadius - tickSize),
        end = Offset(target.x, target.y - reticleRadius + tickSize),
        strokeWidth = 2f
    )
    drawLine(
        color = Color.White.copy(alpha = alpha),
        start = Offset(target.x, target.y + reticleRadius - tickSize),
        end = Offset(target.x, target.y + reticleRadius + tickSize),
        strokeWidth = 2f
    )
}

// 5. Illusionist Dimensional Swap FX
private fun DrawScope.drawIllusionistSwapFX(
    posA: Offset,
    posB: Offset,
    progress: Float,
    cellSize: Float
) {
    val alpha = (1f - progress).coerceIn(0f, 1f)
    val rotation = progress * 360f

    // Dual vortex portals on PosA and PosB
    for (pos in listOf(posA, posB)) {
        val portalRadius = cellSize * 0.42f * (sin(progress * PI.toFloat()))
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFE040FB).copy(alpha = alpha * 0.8f), Color(0xFF7C4DFF).copy(alpha = alpha * 0.4f), Color.Transparent),
                center = pos,
                radius = portalRadius
            ),
            radius = portalRadius,
            center = pos
        )
        drawCircle(
            color = Color(0xFFEA80FC).copy(alpha = alpha),
            radius = portalRadius,
            center = pos,
            style = Stroke(width = 2.5f)
        )
    }

    // Intertwined spiraling swap beam between A and B
    val mid = Offset((posA.x + posB.x) / 2f, (posA.y + posB.y) / 2f)
    val dx = posB.x - posA.x
    val dy = posB.y - posA.y
    val normal = Offset(-dy, dx)
    val normLen = sqrt(normal.x * normal.x + normal.y * normal.y)
    val unitNormal = if (normLen > 0) Offset(normal.x / normLen, normal.y / normLen) else Offset.Zero

    val curveDist = cellSize * 0.6f * sin(progress * PI.toFloat())
    val ctrl1 = Offset(mid.x + unitNormal.x * curveDist, mid.y + unitNormal.y * curveDist)
    val ctrl2 = Offset(mid.x - unitNormal.x * curveDist, mid.y - unitNormal.y * curveDist)

    val path1 = Path().apply {
        moveTo(posA.x, posA.y)
        quadraticBezierTo(ctrl1.x, ctrl1.y, posB.x, posB.y)
    }
    val path2 = Path().apply {
        moveTo(posB.x, posB.y)
        quadraticBezierTo(ctrl2.x, ctrl2.y, posA.x, posA.y)
    }

    drawPath(
        path = path1,
        color = Color(0xFFE040FB).copy(alpha = alpha * 0.85f),
        style = Stroke(width = 3f, cap = StrokeCap.Round)
    )
    drawPath(
        path = path2,
        color = Color(0xFF00E5FF).copy(alpha = alpha * 0.85f),
        style = Stroke(width = 3f, cap = StrokeCap.Round)
    )
}

// 6. Zealot Bloodlust Frenzy FX
private fun DrawScope.drawZealotBloodlustFX(
    from: Offset,
    strike: Offset,
    bonus: Offset,
    progress: Float,
    cellSize: Float
) {
    val alpha = (1f - progress).coerceIn(0f, 1f)

    // Phase 1: Strike at captureCoord
    drawLine(
        brush = Brush.linearGradient(
            colors = listOf(BentoPrimaryDark.copy(alpha = alpha * 0.5f), Color(0xFFFF1744).copy(alpha = alpha)),
            start = from,
            end = strike
        ),
        start = from,
        end = strike,
        strokeWidth = 4f,
        cap = StrokeCap.Round
    )

    // Burst at strike
    drawCircle(
        color = Color(0xFFFF1744).copy(alpha = alpha * 0.9f),
        radius = cellSize * 0.35f * (1f - progress),
        center = strike,
        style = Stroke(width = 3f)
    )

    // Phase 2: Frenzy Surge Dash to bonusCoord
    drawLine(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFFFF1744).copy(alpha = alpha), Color(0xFFFF9100).copy(alpha = alpha)),
            start = strike,
            end = bonus
        ),
        start = strike,
        end = bonus,
        strokeWidth = 5f,
        cap = StrokeCap.Round
    )

    // Berserk Flaming Aura at bonus destination
    val auraRadius = cellSize * (0.3f + progress * 0.5f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFF1744).copy(alpha = alpha * 0.7f), Color(0xFFFF9100).copy(alpha = alpha * 0.3f), Color.Transparent),
            center = bonus,
            radius = auraRadius
        ),
        radius = auraRadius,
        center = bonus
    )
}

// 7. Golem Kinetic Push / Crush FX
private fun DrawScope.drawGolemPushFX(
    from: Offset,
    enemy: Offset,
    pushed: Offset?,
    isCrush: Boolean,
    progress: Float,
    cellSize: Float
) {
    val alpha = (1f - progress).coerceIn(0f, 1f)

    // Heavy Golem bash wave
    drawLine(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFF8D6E63).copy(alpha = alpha * 0.5f), Color(0xFFFFB300).copy(alpha = alpha)),
            start = from,
            end = enemy
        ),
        start = from,
        end = enemy,
        strokeWidth = 6f,
        cap = StrokeCap.Square
    )

    // Shockwave ring on enemy
    val shockRadius = cellSize * (0.25f + progress * 0.6f)
    drawCircle(
        color = Color(0xFFFFB300).copy(alpha = alpha * 0.8f),
        radius = shockRadius,
        center = enemy,
        style = Stroke(width = 4f * (1f - progress))
    )

    if (isCrush) {
        // Wall crush splinter blast
        for (i in 0..7) {
            val angle = (i * 45f) * (PI / 180f).toFloat()
            val shardLen = cellSize * 0.4f * progress
            val end = Offset(enemy.x + cos(angle) * shardLen, enemy.y + sin(angle) * shardLen)
            drawLine(
                color = BentoError.copy(alpha = alpha),
                start = enemy,
                end = end,
                strokeWidth = 3f,
                cap = StrokeCap.Round
            )
        }
    } else if (pushed != null) {
        // Push sliding dust trail to pushed Coord
        drawLine(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFFFFB300).copy(alpha = alpha * 0.8f), Color.Transparent),
                start = enemy,
                end = pushed
            ),
            start = enemy,
            end = pushed,
            strokeWidth = 5f,
            cap = StrokeCap.Round
        )
        drawCircle(
            color = Color(0xFFFFB300).copy(alpha = alpha * 0.7f),
            radius = cellSize * 0.28f * (1f - progress),
            center = pushed,
            style = Stroke(width = 2.5f)
        )
    }
}

// 8. Dervish Whirlwind Cleave FX
private fun DrawScope.drawDervishWhirlwindFX(
    center: Offset,
    cleavedTargets: List<Offset>,
    progress: Float,
    cellSize: Float
) {
    val alpha = (1f - progress).coerceIn(0f, 1f)
    val cycloneRadius = cellSize * (0.6f + progress * 0.8f)

    // 360 Cyclone Wind Storm
    rotate(degrees = progress * 360f, pivot = center) {
        drawCircle(
            brush = Brush.sweepGradient(
                colors = listOf(Color(0xFF00E5FF).copy(alpha = alpha * 0.9f), Color(0xFF7C4DFF).copy(alpha = alpha * 0.6f), Color.Transparent),
                center = center
            ),
            radius = cycloneRadius,
            center = center,
            style = Stroke(width = 4f * (1f - progress))
        )
    }

    // Radial cleave strike slashes on hit squares
    for (target in cleavedTargets) {
        val slashLen = cellSize * 0.35f * (1f - progress)
        drawLine(
            color = Color(0xFF00E5FF).copy(alpha = alpha),
            start = Offset(target.x - slashLen, target.y - slashLen),
            end = Offset(target.x + slashLen, target.y + slashLen),
            strokeWidth = 3.5f,
            cap = StrokeCap.Round
        )
        drawCircle(
            color = Color(0xFF00E5FF).copy(alpha = alpha * 0.7f),
            radius = cellSize * 0.25f,
            center = target,
            style = Stroke(width = 2f)
        )
    }
}

// 9. Necromancer Dark Ritual FX
private fun DrawScope.drawNecromancerRitualFX(
    necroPos: Offset,
    spawnPos: Offset,
    progress: Float,
    cellSize: Float
) {
    val alpha = (1f - progress).coerceIn(0f, 1f)

    // Dark energy tether from Necromancer to Spawn square
    drawLine(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFF7B1FA2).copy(alpha = alpha * 0.8f), Color(0xFF64FFDA).copy(alpha = alpha * 0.9f)),
            start = necroPos,
            end = spawnPos
        ),
        start = necroPos,
        end = spawnPos,
        strokeWidth = 3.5f,
        cap = StrokeCap.Round
    )

    // Necromantic Summoning Pentagram Ring
    val ritualRadius = cellSize * (0.3f + progress * 0.5f)
    drawCircle(
        color = Color(0xFF64FFDA).copy(alpha = alpha * 0.85f),
        radius = ritualRadius,
        center = spawnPos,
        style = Stroke(width = 3f * (1f - progress))
    )
    drawCircle(
        color = Color(0xFF7B1FA2).copy(alpha = alpha * 0.6f),
        radius = ritualRadius * 0.6f,
        center = spawnPos,
        style = Stroke(width = 1.8f)
    )

    // Rising soul embers
    for (i in 0..4) {
        val offsetX = (sin(i * 1.5f) * cellSize * 0.3f)
        val riseY = spawnPos.y - (progress * cellSize * (0.5f + i * 0.2f))
        drawCircle(
            color = Color(0xFF64FFDA).copy(alpha = alpha * (1f - (i * 0.15f))),
            radius = 3.5f * (1f - progress),
            center = Offset(spawnPos.x + offsetX, riseY)
        )
    }
}

// 10. Dragoon Impale Piercing Strike FX
private fun DrawScope.drawDragoonImpaleFX(
    from: Offset,
    landing: Offset,
    impaledTargets: List<Offset>,
    progress: Float,
    cellSize: Float
) {
    val alpha = (1f - progress).coerceIn(0f, 1f)

    // Blazing golden lance trajectory cutting through all targets
    drawLine(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFFFFD700).copy(alpha = alpha * 0.4f), Color(0xFFFF6D00).copy(alpha = alpha), Color.White.copy(alpha = alpha)),
            start = from,
            end = landing
        ),
        start = from,
        end = landing,
        strokeWidth = 5f,
        cap = StrokeCap.Round
    )

    // Electric sparks and bursts at impaled enemy coordinates
    for (target in impaledTargets) {
        drawCircle(
            color = Color(0xFFFF6D00).copy(alpha = alpha * 0.9f),
            radius = cellSize * 0.3f * (1f - progress),
            center = target,
            style = Stroke(width = 3f)
        )
        // Cross sparks
        val sparkSize = cellSize * 0.2f * (1f - progress)
        drawLine(
            color = Color.White.copy(alpha = alpha),
            start = Offset(target.x - sparkSize, target.y),
            end = Offset(target.x + sparkSize, target.y),
            strokeWidth = 2f
        )
        drawLine(
            color = Color.White.copy(alpha = alpha),
            start = Offset(target.x, target.y - sparkSize),
            end = Offset(target.x, target.y + sparkSize),
            strokeWidth = 2f
        )
    }

    // Landing shockwave
    drawCircle(
        color = Color(0xFFFFD700).copy(alpha = alpha * 0.8f),
        radius = cellSize * (0.25f + progress * 0.5f),
        center = landing,
        style = Stroke(width = 3.5f * (1f - progress))
    )
}

// 11. Almighty Morph / Shapeshift FX
private fun DrawScope.drawAlmightyMorphFX(
    pos: Offset,
    isRevert: Boolean,
    progress: Float,
    cellSize: Float
) {
    val alpha = (1f - progress).coerceIn(0f, 1f)
    val morphRadius = cellSize * (0.3f + progress * 0.6f)

    // Prismatic Morphing Starburst / Aurora Aura
    val primaryColor = if (isRevert) Color(0xFF6750A4) else Color(0xFFFF4081)
    val secondaryColor = if (isRevert) Color(0xFF9C27B0) else Color(0xFF00E5FF)

    rotate(degrees = progress * 180f, pivot = pos) {
        drawCircle(
            brush = Brush.sweepGradient(
                colors = listOf(primaryColor.copy(alpha = alpha * 0.8f), secondaryColor.copy(alpha = alpha * 0.8f), primaryColor.copy(alpha = alpha * 0.8f)),
                center = pos
            ),
            radius = morphRadius,
            center = pos,
            style = Stroke(width = 3.5f * (1f - progress))
        )
    }

    // Star points radiating outwards
    for (i in 0..5) {
        val angle = (i * 60f + progress * 90f) * (PI / 180f).toFloat()
        val pLen = morphRadius * 1.15f
        val starPoint = Offset(pos.x + cos(angle) * pLen, pos.y + sin(angle) * pLen)
        drawCircle(
            color = Color.White.copy(alpha = alpha),
            radius = 3f * (1f - progress),
            center = starPoint
        )
    }
}
