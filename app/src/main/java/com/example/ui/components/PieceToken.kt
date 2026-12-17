package com.example.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.Faction
import com.example.model.Piece
import com.example.model.PieceType
import com.example.ui.theme.*
import kotlinx.coroutines.launch

@Composable
fun PieceToken(
    piece: Piece,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp,
    isSelected: Boolean = false,
    isArrival: Boolean = false,
    isDrop: Boolean = false
) {
    val isWhite = piece.faction == Faction.WHITE

    val tokenBg = if (isWhite) Color.White else BentoPrimaryDark
    val tokenBorder = when {
        isSelected -> BentoPrimary
        isWhite -> BentoPrimary.copy(alpha = 0.5f)
        else -> BentoPrimaryLight.copy(alpha = 0.6f)
    }

    val iconColor = if (isWhite) {
        if (piece.type == PieceType.SOVEREIGN) BentoPrimary else BentoTextPrimary
    } else {
        if (piece.type == PieceType.SOVEREIGN) BentoPrimaryLight else Color(0xFFF3EDF7)
    }

    // Subtle selection scale & shadow elevation transition
    val animatedSelectionScale by animateFloatAsState(
        targetValue = if (isSelected) 1.08f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "piece_selection_scale"
    )
    val animatedElevation by animateDpAsState(
        targetValue = if (isSelected) 6.dp else 2.dp,
        animationSpec = tween(180),
        label = "piece_elevation"
    )

    // Call to Arms Drop Entry Animation (altitude drop, scale descent, and impact settle)
    val dropOffsetY = remember(piece.id, isDrop) { Animatable(if (isDrop) -32f else 0f) }
    val dropScale = remember(piece.id, isDrop) { Animatable(if (isDrop) 1.35f else 1f) }
    val dropAlpha = remember(piece.id, isDrop) { Animatable(if (isDrop) 0.1f else 1f) }
    val dropGlow = remember(piece.id, isDrop) { Animatable(if (isDrop) 1f else 0f) }

    LaunchedEffect(piece.id, isDrop) {
        if (isDrop) {
            launch {
                dropAlpha.animateTo(1f, tween(durationMillis = 200, easing = LinearOutSlowInEasing))
            }
            launch {
                dropOffsetY.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioLowBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
            }
            launch {
                dropScale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
            }
            launch {
                dropGlow.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing)
                )
            }
        }
    }

    // Standard movement arrival spring when piece occupies a new square
    val arrivalScale = remember(piece.id, isArrival, isDrop) {
        Animatable(if (isArrival && !isDrop) 0.82f else 1f)
    }
    val arrivalAlpha = remember(piece.id, isArrival, isDrop) {
        Animatable(if (isArrival && !isDrop) 0.7f else 1f)
    }

    LaunchedEffect(piece.id, isArrival, isDrop) {
        if (isArrival && !isDrop) {
            launch {
                arrivalAlpha.animateTo(1f, tween(180, easing = LinearOutSlowInEasing))
            }
            launch {
                arrivalScale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessLow
                    )
                )
            }
        }
    }

    val totalScale = animatedSelectionScale * arrivalScale.value * dropScale.value
    val totalAlpha = arrivalAlpha.value * dropAlpha.value
    val finalBorder = if (dropGlow.value > 0.05f) {
        BentoPrimary.copy(alpha = dropGlow.value)
    } else {
        tokenBorder
    }

    Box(
        modifier = modifier
            .size(size)
            .offset(y = dropOffsetY.value.dp)
            .scale(totalScale)
            .alpha(totalAlpha)
            .shadow(
                elevation = if (dropOffsetY.value < -2f) 8.dp else animatedElevation,
                shape = CircleShape
            )
            .clip(CircleShape)
            .background(tokenBg)
            .border(
                width = if (isSelected || dropGlow.value > 0.1f) 2.dp else 1.2.dp,
                color = finalBorder,
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        if (size >= 20.dp) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                val icon = getPieceIcon(piece.activeType)
                Icon(
                    imageVector = icon,
                    contentDescription = piece.activeType.unitName,
                    tint = iconColor,
                    modifier = Modifier.size(size * 0.54f)
                )

                // Letter / Star badge
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (piece.isPromoted) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = "Veteran",
                            tint = if (isWhite) BentoPrimary else BentoPrimaryLight,
                            modifier = Modifier.size(7.dp)
                        )
                    }
                    Text(
                        text = "${piece.activeType.code}${if (piece.isTransformed) "°" else ""}",
                        fontSize = 7.sp,
                        fontWeight = FontWeight.Black,
                        color = iconColor.copy(alpha = 0.85f),
                        lineHeight = 7.sp
                    )
                }
            }
        } else {
            // High-density 21x21 mobile board token: full icon + crisp corner pips
            Icon(
                imageVector = getPieceIcon(piece.activeType),
                contentDescription = piece.activeType.unitName,
                tint = iconColor,
                modifier = Modifier.size(size * 0.68f)
            )
            if (piece.isPromoted) {
                Box(
                    modifier = Modifier
                        .size(4.5.dp)
                        .align(Alignment.TopEnd)
                        .clip(CircleShape)
                        .background(if (isWhite) BentoPrimary else Color(0xFFFFD54F))
                        .border(0.5.dp, Color.White, CircleShape)
                )
            } else if (piece.isTransformed) {
                Box(
                    modifier = Modifier
                        .size(4.5.dp)
                        .align(Alignment.BottomEnd)
                        .clip(CircleShape)
                        .background(Color(0xFF00E5FF))
                        .border(0.5.dp, Color.White, CircleShape)
                )
            }
        }

        // Stationary cooldown indicator
        if (piece.isStationary) {
            Box(
                modifier = Modifier
                    .size(if (size >= 20.dp) 10.dp else 6.dp)
                    .align(Alignment.TopStart)
                    .padding(0.5.dp)
                    .clip(CircleShape)
                    .background(BentoPrimaryDark.copy(alpha = 0.85f))
                    .border(0.5.dp, BentoPrimaryLight, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (size >= 20.dp) {
                    Icon(
                        imageVector = Icons.Default.HourglassEmpty,
                        contentDescription = "Stationary",
                        tint = Color.White,
                        modifier = Modifier.size(6.dp)
                    )
                }
            }
        }

        // Condemnation chains overlay if condemned
        if (piece.isCondemned) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x9949454F)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Condemned",
                    tint = Color.White,
                    modifier = Modifier.size(size * 0.45f)
                )
            }
        }
    }
}

fun getPieceIcon(type: PieceType): ImageVector = when (type) {
    PieceType.SOVEREIGN -> Icons.Default.MilitaryTech
    PieceType.SENTINEL -> Icons.Default.Shield
    PieceType.PIKEMAN -> Icons.Default.Navigation
    PieceType.VETERAN -> Icons.Default.Star
    PieceType.CAVALRY -> Icons.Default.Pets
    PieceType.ARTILLERY -> Icons.Default.Whatshot
    PieceType.CHARIOT -> Icons.Default.DirectionsCar
    PieceType.ASSASSIN -> Icons.Default.VisibilityOff
    PieceType.ZEALOT -> Icons.Default.FlashOn
    PieceType.RANGER -> Icons.Default.GpsFixed
    PieceType.HOPLITE -> Icons.Default.Security
    PieceType.MYSTIC -> Icons.Default.AutoFixHigh
    PieceType.ILLUSIONIST -> Icons.Default.SyncAlt
    PieceType.FALCONER -> Icons.Default.Air
    PieceType.INQUISITOR -> Icons.Default.Balance
    PieceType.GOLEM -> Icons.Default.SquareFoot
    PieceType.DERVISH -> Icons.Default.Cyclone
    PieceType.NECROMANCER -> Icons.Default.Healing
    PieceType.DRAGOON -> Icons.Default.DoubleArrow
    PieceType.SAPPER -> Icons.Default.Build
    PieceType.COMMANDER -> Icons.Default.Flag
    PieceType.ALMIGHTY -> Icons.Default.AutoAwesome
}
