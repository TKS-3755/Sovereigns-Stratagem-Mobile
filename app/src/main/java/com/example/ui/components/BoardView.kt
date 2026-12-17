package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.*
import com.example.ui.theme.*
import kotlinx.coroutines.launch

@Composable
fun BoardView(
    state: GameState,
    selectedCoord: Coordinate?,
    validMoves: List<Move>,
    draftingType: PieceType?,
    validDropCoords: List<Coordinate>,
    onSquareClicked: (Coordinate) -> Unit,
    onDraftTargetClicked: (Coordinate) -> Unit,
    modifier: Modifier = Modifier,
    isFlipped: Boolean = false
) {
    val lastMove = state.moveHistory.lastOrNull()

    val infiniteTransition = rememberInfiniteTransition(label = "check_pulse")
    val checkGlowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "checkAlpha"
    )

    // Outer Bento Board Card
    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(2.dp, RoundedCornerShape(20.dp))
            .clip(RoundedCornerShape(20.dp))
            .background(BentoSurface)
            .border(1.dp, BentoBorder, RoundedCornerShape(20.dp))
            .padding(4.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(10.dp))
                .border(1.dp, BentoBorder, RoundedCornerShape(10.dp))
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                val ranks = if (isFlipped) (0..10).toList() else (10 downTo 0).toList()
                val files = if (isFlipped) (10 downTo 0).toList() else (0..10).toList()

                for (r in ranks) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        for (f in files) {
                            val coord = Coordinate(f, r)
                            val piece = state.board[coord]
                            val isSelected = selectedCoord == coord
                            val moveForSquare = validMoves.find { move ->
                                when (move) {
                                    is Move.StandardMove -> move.to == coord
                                    is Move.CaptureMove -> move.to == coord
                                    is Move.IllusionistSwap -> move.targetCoord == coord
                                    is Move.RangerVolley -> move.targetCoord == coord
                                    is Move.ZealotBloodlust -> move.bonusCoord == coord
                                    is Move.GolemPush -> move.enemyCoord == coord
                                    is Move.DervishCleave -> move.to == coord
                                    is Move.NecromancerRaise -> move.spawnCoord == coord
                                    is Move.DragoonImpale -> move.landingCoord == coord
                                    is Move.AlmightyTransform -> move.coord == coord
                                    is Move.PassBonusMove -> false
                                    is Move.DropMove -> move.to == coord
                                }
                            }
                            val isValidDrop = draftingType != null && validDropCoords.contains(coord)

                            val isLastMoveSrc = when (lastMove) {
                                is Move.StandardMove -> lastMove.from == coord
                                is Move.CaptureMove -> lastMove.from == coord
                                is Move.IllusionistSwap -> lastMove.from == coord
                                is Move.GolemPush -> lastMove.from == coord
                                is Move.DervishCleave -> lastMove.from == coord
                                is Move.DragoonImpale -> lastMove.from == coord
                                is Move.AlmightyTransform -> lastMove.coord == coord
                                else -> false
                            }
                            val isLastMoveDst = when (lastMove) {
                                is Move.StandardMove -> lastMove.to == coord
                                is Move.CaptureMove -> lastMove.to == coord
                                is Move.DropMove -> lastMove.to == coord
                                is Move.IllusionistSwap -> lastMove.targetCoord == coord
                                is Move.RangerVolley -> lastMove.targetCoord == coord
                                is Move.ZealotBloodlust -> lastMove.bonusCoord == coord
                                is Move.GolemPush -> lastMove.enemyCoord == coord
                                is Move.DervishCleave -> lastMove.to == coord
                                is Move.NecromancerRaise -> lastMove.spawnCoord == coord
                                is Move.DragoonImpale -> lastMove.landingCoord == coord
                                is Move.AlmightyTransform -> lastMove.coord == coord
                                is Move.PassBonusMove -> lastMove.coord == coord
                                null -> false
                            }
                            val isLastMoveDrop = lastMove is Move.DropMove && lastMove.to == coord

                            val isSovereignInCheck = piece?.type == PieceType.SOVEREIGN &&
                                    (state.status == GameStatus.CHECK || state.status == GameStatus.CHECKMATE) &&
                                    piece.faction == state.activeFaction

                            BoardSquare(
                                coord = coord,
                                piece = piece,
                                isSelected = isSelected,
                                moveForSquare = moveForSquare,
                                isValidDrop = isValidDrop,
                                isLastMove = isLastMoveSrc || isLastMoveDst,
                                isLastMoveDst = isLastMoveDst,
                                isLastMoveDrop = isLastMoveDrop,
                                isSovereignInCheck = isSovereignInCheck,
                                checkGlowAlpha = checkGlowAlpha,
                                showRankCoord = if (isFlipped) f == 10 else f == 0,
                                showFileCoord = if (isFlipped) r == 10 else r == 0,
                                onClick = {
                                    if (draftingType != null) {
                                        onDraftTargetClicked(coord)
                                    } else {
                                        onSquareClicked(coord)
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .testTag("square_${coord.notation}")
                            )
                        }
                    }
                }
            }

            // High-impact dynamic skill and movement visual FX layer
            SkillAnimationOverlay(
                lastMove = lastMove,
                isFlipped = isFlipped,
                modifier = Modifier.fillMaxSize()
            )

            // Direct On-Board Victory & Defeat Duel Sprite Animation Layer
            if (state.isGameOver && state.winner != null) {
                BoardVictoryDuelOverlay(
                    state = state,
                    isFlipped = isFlipped,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
private fun BoardSquare(
    coord: Coordinate,
    piece: Piece?,
    isSelected: Boolean,
    moveForSquare: Move?,
    isValidDrop: Boolean,
    isLastMove: Boolean,
    isLastMoveDst: Boolean,
    isLastMoveDrop: Boolean,
    isSovereignInCheck: Boolean,
    checkGlowAlpha: Float,
    showRankCoord: Boolean,
    showFileCoord: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = (coord.file + coord.rank) % 2 == 1
    val isCitadelWhite = coord.isCitadel(Faction.WHITE)
    val isCitadelBlack = coord.isCitadel(Faction.BLACK)
    val isFrontier = coord.isFrontier

    val targetSquareColor = when {
        isSovereignInCheck -> BentoError.copy(alpha = checkGlowAlpha)
        isSelected -> SelectedSquareHighlight
        isLastMove -> LastMoveHighlight
        isCitadelWhite -> if (isDark) Color(0xFFD1C4E9) else Color(0xFFEDE7F6)
        isCitadelBlack -> if (isDark) Color(0xFFC5CAE9) else Color(0xFFE8EAF6)
        isFrontier -> Color(0xFFCAC4D0).copy(alpha = 0.45f)
        isDark -> BoardDarkSquare
        else -> BoardLightSquare
    }

    val squareColor by animateColorAsState(
        targetValue = targetSquareColor,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "square_color_${coord.notation}"
    )

    val borderModifier = when {
        isCitadelWhite -> Modifier.border(1.2.dp, BentoPrimary.copy(alpha = 0.6f))
        isCitadelBlack -> Modifier.border(1.2.dp, BentoPrimaryDark.copy(alpha = 0.6f))
        isFrontier -> Modifier.border(0.5.dp, BentoTextSecondary.copy(alpha = 0.35f))
        else -> Modifier.border(0.2.dp, Color(0x15000000))
    }

    // Expanding spatial feedback ripple when unit arrives at this square
    val rippleScale = remember { Animatable(0.4f) }
    val rippleAlpha = remember { Animatable(0f) }

    LaunchedEffect(isLastMoveDst) {
        if (isLastMoveDst) {
            rippleScale.snapTo(if (isLastMoveDrop) 0.25f else 0.4f)
            rippleAlpha.snapTo(if (isLastMoveDrop) 0.9f else 0.7f)
            launch {
                rippleScale.animateTo(
                    targetValue = if (isLastMoveDrop) 1.35f else 1.15f,
                    animationSpec = tween(durationMillis = if (isLastMoveDrop) 600 else 420, easing = FastOutSlowInEasing)
                )
            }
            launch {
                rippleAlpha.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = if (isLastMoveDrop) 600 else 420, easing = FastOutSlowInEasing)
                )
            }
        }
    }

    Box(
        modifier = modifier
            .background(squareColor)
            .then(borderModifier)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        // Frontier river indicator
        if (isFrontier && coord.file == 5) {
            Text(
                text = "RIVER",
                fontSize = 5.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 0.3.sp,
                color = BentoTextSecondary.copy(alpha = 0.4f)
            )
        }

        // Coordinate markers
        if (showRankCoord) {
            Text(
                text = coord.rankNum.toString(),
                fontSize = 7.sp,
                fontWeight = FontWeight.Bold,
                color = BentoTextSecondary.copy(alpha = 0.45f),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 1.dp, top = 0.5.dp)
            )
        }
        if (showFileCoord) {
            Text(
                text = coord.fileChar.toString(),
                fontSize = 7.sp,
                fontWeight = FontWeight.Bold,
                color = BentoTextSecondary.copy(alpha = 0.45f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 1.dp, bottom = 0.5.dp)
            )
        }

        // Spatial ripple effect for newly occupied destination cell
        if (rippleAlpha.value > 0.01f) {
            val ringColor = if (isLastMoveDrop) Color(0xFFFFD54F) else BentoPrimary
            Box(
                modifier = Modifier
                    .fillMaxSize(0.92f)
                    .scale(rippleScale.value)
                    .alpha(rippleAlpha.value)
                    .border(if (isLastMoveDrop) 2.dp else 1.6.dp, ringColor, CircleShape)
            )
        }

        // Piece Token
        if (piece != null) {
            PieceToken(
                piece = piece,
                isSelected = isSelected,
                isArrival = isLastMoveDst,
                isDrop = isLastMoveDrop,
                size = 26.dp
            )
        }

        // Sovereign check icon indicator
        if (isSovereignInCheck) {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = "Check",
                tint = BentoError,
                modifier = Modifier
                    .size(12.dp)
                    .align(Alignment.TopEnd)
                    .padding(0.5.dp)
            )
        }

        // Move target indicators
        if (moveForSquare != null) {
            when (moveForSquare) {
                is Move.StandardMove -> {
                    // Deep Purple dot
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(BentoPrimary)
                            .border(0.8.dp, Color.White, CircleShape)
                    )
                }
                is Move.CaptureMove -> {
                    // Crimson ring
                    Box(
                        modifier = Modifier
                            .fillMaxSize(0.9f)
                            .border(2.dp, BentoError, CircleShape)
                    )
                }
                is Move.IllusionistSwap, is Move.RangerVolley, is Move.GolemPush,
                is Move.DervishCleave, is Move.NecromancerRaise, is Move.DragoonImpale,
                is Move.ZealotBloodlust, is Move.AlmightyTransform -> {
                    // Special action ring
                    Box(
                        modifier = Modifier
                            .fillMaxSize(0.88f)
                            .border(1.8.dp, SpecialAbilityIndicator, CircleShape)
                    )
                }
                is Move.DropMove -> {
                    // Drop target ring
                    Box(
                        modifier = Modifier
                            .fillMaxSize(0.85f)
                            .border(1.8.dp, BentoPrimary, RoundedCornerShape(3.dp))
                    )
                }
                is Move.PassBonusMove -> {}
            }
        }

        // Drop highlight when drafting
        if (isValidDrop) {
            Box(
                modifier = Modifier
                    .fillMaxSize(0.88f)
                    .clip(RoundedCornerShape(3.dp))
                    .background(BentoPrimaryLight.copy(alpha = 0.5f))
                    .border(1.2.dp, BentoPrimary, RoundedCornerShape(3.dp))
            )
        }
    }
}
