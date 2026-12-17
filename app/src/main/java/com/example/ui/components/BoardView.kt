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
import androidx.compose.material.icons.filled.Build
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.RulesEngine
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
    isFlipped: Boolean = false,
    sapperPlantMode: Boolean = false,
    commanderTargetCoord: Coordinate? = null
) {
    val lastMove = state.moveHistory.lastOrNull()
    val tideStatus = state.currentTideStatus
    val selectedPiece = selectedCoord?.let { state.board[it] }
    val isSapperSelected = selectedPiece?.activeType == PieceType.SAPPER
    val isCommanderSelected = selectedPiece?.activeType == PieceType.COMMANDER

    val minesByCoord = remember(state.activeMines) {
        state.activeMines.associateBy { it.coord }
    }

    val activeBraceCoords = remember(state.board, state.activeFaction, state.condemnedPieceIds) {
        buildSet {
            for ((coord, piece) in state.board) {
                if (piece.faction == state.activeFaction &&
                    piece.activeType == PieceType.COMMANDER &&
                    RulesEngine.isProtectedByCommanderBrace(state, coord, state.activeFaction)
                ) {
                    for (df in -1..1) {
                        for (dr in -1..1) {
                            coord.offset(df, dr)?.let { add(it) }
                        }
                    }
                }
            }
        }
    }

    val commanderStepTargets = remember(validMoves, commanderTargetCoord) {
        if (commanderTargetCoord == null) {
            emptySet()
        } else {
            validMoves.filterIsInstance<Move.CommandReposition>()
                .filter { it.targetCoord == commanderTargetCoord }
                .map { it.destinationCoord }
                .toSet()
        }
    }

    val commanderEligibleAllies = remember(validMoves, isCommanderSelected, commanderTargetCoord) {
        if (!isCommanderSelected || commanderTargetCoord != null) {
            emptySet()
        } else {
            validMoves.filterIsInstance<Move.CommandReposition>()
                .map { it.targetCoord }
                .toSet()
        }
    }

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
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(10.dp))
                .border(1.dp, BentoBorder, RoundedCornerShape(10.dp))
        ) {
            val cellDp = maxWidth / Coordinate.BOARD_SIZE.toFloat()
            val tokenSize = (cellDp * 0.88f).coerceIn(13.dp, 36.dp)

            Column(modifier = Modifier.fillMaxSize()) {
                val maxIdx = Coordinate.MAX_INDEX
                val ranks = if (isFlipped) (0..maxIdx).toList() else (maxIdx downTo 0).toList()
                val files = if (isFlipped) (maxIdx downTo 0).toList() else (0..maxIdx).toList()

                for (r in ranks) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        for (f in files) {
                            val coord = Coordinate(f, r)
                            val piece = state.board[coord]
                            val mine = minesByCoord[coord]
                            val isSelected = selectedCoord == coord
                            val isCommanderChosenAlly = commanderTargetCoord == coord
                            val isCommanderStepDest = commanderStepTargets.contains(coord)
                            val isCommanderEligibleAlly = commanderEligibleAllies.contains(coord)

                            val moveForSquare = when {
                                commanderTargetCoord != null -> {
                                    validMoves.find { move ->
                                        move is Move.CommandReposition &&
                                            move.targetCoord == commanderTargetCoord &&
                                            move.destinationCoord == coord
                                    }
                                }
                                isSapperSelected && sapperPlantMode -> {
                                    validMoves.find { move ->
                                        (move is Move.PlantMine && move.mineCoord == coord) ||
                                            (move is Move.DetonateMine && move.mineCoord == coord)
                                    }
                                }
                                else -> {
                                    validMoves.find { move ->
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
                                            is Move.DetonateMine -> move.mineCoord == coord
                                            is Move.TrebuchetBombard -> move.targetZoneCoords.contains(coord)
                                            is Move.PlantMine,
                                            is Move.CommandReposition,
                                            is Move.PassBonusMove,
                                            is Move.DropMove -> false
                                        }
                                    }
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
                                is Move.PlantMine -> lastMove.sapperCoord == coord
                                is Move.DetonateMine -> lastMove.sapperCoord == coord
                                is Move.CommandReposition -> lastMove.targetCoord == coord
                                is Move.TrebuchetBombard -> lastMove.trebuchetCoord == coord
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
                                is Move.PlantMine -> lastMove.mineCoord == coord
                                is Move.DetonateMine -> lastMove.mineCoord == coord
                                is Move.CommandReposition -> lastMove.destinationCoord == coord
                                is Move.TrebuchetBombard -> lastMove.targetZoneCoords.contains(coord)
                                null -> false
                            }
                            val isLastMoveDrop = lastMove is Move.DropMove && lastMove.to == coord

                            val isSovereignInCheck = piece?.type == PieceType.SOVEREIGN &&
                                (state.status == GameStatus.CHECK || state.status == GameStatus.CHECKMATE) &&
                                piece.faction == state.activeFaction

                            BoardSquare(
                                coord = coord,
                                piece = piece,
                                mine = mine,
                                tokenSize = tokenSize,
                                tideStatus = tideStatus,
                                isCommanderBraced = activeBraceCoords.contains(coord),
                                isSelected = isSelected || isCommanderChosenAlly,
                                isCommanderEligibleAlly = isCommanderEligibleAlly,
                                isCommanderStepDest = isCommanderStepDest,
                                moveForSquare = moveForSquare,
                                isValidDrop = isValidDrop,
                                isLastMove = isLastMoveSrc || isLastMoveDst,
                                isLastMoveDst = isLastMoveDst,
                                isLastMoveDrop = isLastMoveDrop,
                                isSovereignInCheck = isSovereignInCheck,
                                checkGlowAlpha = checkGlowAlpha,
                                showRankCoord = if (isFlipped) f == maxIdx else f == 0,
                                showFileCoord = if (isFlipped) r == maxIdx else r == 0,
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
    mine: FrontierMine?,
    tokenSize: Dp,
    tideStatus: FrontierTideStatus,
    isCommanderBraced: Boolean,
    isSelected: Boolean,
    isCommanderEligibleAlly: Boolean,
    isCommanderStepDest: Boolean,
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

    val frontierColor = if (!tideStatus.enabled) {
        Color(0xFFCAC4D0).copy(alpha = 0.45f)
    } else {
        when (tideStatus.phase) {
            FrontierTidePhase.BUFF_A_TAILWIND -> Color(0xFF80DEEA).copy(alpha = if (isDark) 0.42f else 0.30f)
            FrontierTidePhase.NERF_A_MIRE -> Color(0xFFFFCC80).copy(alpha = if (isDark) 0.44f else 0.32f)
            FrontierTidePhase.BUFF_B_GOLDEN_TIDE -> Color(0xFFFFE082).copy(alpha = if (isDark) 0.46f else 0.34f)
            FrontierTidePhase.NERF_B_FROSTLOCK -> Color(0xFF90CAF9).copy(alpha = if (isDark) 0.46f else 0.34f)
            FrontierTidePhase.CALM_OPENING,
            FrontierTidePhase.CALM_BREAK -> Color(0xFFCAC4D0).copy(alpha = 0.45f)
        }
    }

    val targetSquareColor = when {
        isSovereignInCheck -> BentoError.copy(alpha = checkGlowAlpha)
        isSelected -> SelectedSquareHighlight
        isLastMove -> LastMoveHighlight
        isCitadelWhite -> if (isDark) Color(0xFFD1C4E9) else Color(0xFFEDE7F6)
        isCitadelBlack -> if (isDark) Color(0xFFC5CAE9) else Color(0xFFE8EAF6)
        isFrontier -> frontierColor
        isDark -> BoardDarkSquare
        else -> BoardLightSquare
    }

    val squareColor by animateColorAsState(
        targetValue = targetSquareColor,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "square_color_${coord.notation}"
    )

    val borderModifier = when {
        isCommanderBraced -> Modifier.border(0.8.dp, Color(0xFF00BFA5).copy(alpha = 0.65f))
        isCitadelWhite -> Modifier.border(1.dp, BentoPrimary.copy(alpha = 0.55f))
        isCitadelBlack -> Modifier.border(1.dp, BentoPrimaryDark.copy(alpha = 0.55f))
        isFrontier -> Modifier.border(0.4.dp, BentoTextSecondary.copy(alpha = 0.32f))
        else -> Modifier.border(0.15.dp, Color(0x15000000))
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
        // Center Frontier River label on K11 when empty
        if (isFrontier && coord.file == Coordinate.CENTER_FILE && coord.rank == 10 && piece == null && mine == null) {
            Text(
                text = "RIVER",
                fontSize = 4.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 0.2.sp,
                color = BentoTextSecondary.copy(alpha = 0.45f)
            )
        }

        // Coordinate markers (edge ranks & files)
        if (showRankCoord) {
            Text(
                text = coord.rankNumber.toString(),
                fontSize = 5.5.sp,
                fontWeight = FontWeight.Bold,
                color = BentoTextSecondary.copy(alpha = 0.5f),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 0.5.dp)
            )
        }
        if (showFileCoord) {
            Text(
                text = coord.fileChar.toString(),
                fontSize = 5.5.sp,
                fontWeight = FontWeight.Bold,
                color = BentoTextSecondary.copy(alpha = 0.5f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 0.5.dp)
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
                    .border(if (isLastMoveDrop) 1.6.dp else 1.2.dp, ringColor, CircleShape)
            )
        }

        // Visible Sapper Frontier Mine Marker
        if (mine != null && piece == null) {
            val mineColor = if (mine.faction == Faction.WHITE) Color(0xFFFF6D00) else Color(0xFFD50000)
            Box(
                modifier = Modifier
                    .size((tokenSize * 0.72f).coerceAtLeast(10.dp))
                    .clip(CircleShape)
                    .background(mineColor.copy(alpha = 0.22f))
                    .border(1.dp, mineColor, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Build,
                    contentDescription = "${mine.faction.displayName} Mine",
                    tint = mineColor,
                    modifier = Modifier.size((tokenSize * 0.44f).coerceAtLeast(7.dp))
                )
            }
        }

        // Piece Token
        if (piece != null) {
            PieceToken(
                piece = piece,
                isSelected = isSelected,
                isArrival = isLastMoveDst,
                isDrop = isLastMoveDrop,
                size = tokenSize
            )
        }

        // Sovereign check icon indicator
        if (isSovereignInCheck) {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = "Check",
                tint = BentoError,
                modifier = Modifier
                    .size(9.dp)
                    .align(Alignment.TopEnd)
                    .padding(0.5.dp)
            )
        }

        // Commander eligible ally indicator (tap to enter Command Step)
        if (isCommanderEligibleAlly) {
            Box(
                modifier = Modifier
                    .fillMaxSize(0.92f)
                    .border(1.6.dp, Color(0xFF00BFA5), CircleShape)
            )
        }

        // Commander Command Step destination indicator
        if (isCommanderStepDest) {
            Box(
                modifier = Modifier
                    .size((tokenSize * 0.46f).coerceAtLeast(6.dp))
                    .clip(CircleShape)
                    .background(Color(0xFF00BFA5))
                    .border(0.8.dp, Color.White, CircleShape)
            )
        }

        // Move target indicators
        if (moveForSquare != null) {
            when (moveForSquare) {
                is Move.StandardMove -> {
                    Box(
                        modifier = Modifier
                            .size((tokenSize * 0.42f).coerceAtLeast(6.dp))
                            .clip(CircleShape)
                            .background(BentoPrimary)
                            .border(0.8.dp, Color.White, CircleShape)
                    )
                }
                is Move.CaptureMove -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize(0.9f)
                            .border(1.6.dp, BentoError, CircleShape)
                    )
                }
                is Move.PlantMine -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize(0.86f)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(0xFFFF9100).copy(alpha = 0.28f))
                            .border(1.4.dp, Color(0xFFFF6D00), RoundedCornerShape(3.dp))
                    )
                }
                is Move.DetonateMine -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize(0.92f)
                            .border(1.8.dp, Color(0xFFD50000), RoundedCornerShape(3.dp))
                    )
                }
                is Move.IllusionistSwap, is Move.RangerVolley, is Move.GolemPush,
                is Move.DervishCleave, is Move.NecromancerRaise, is Move.DragoonImpale,
                is Move.ZealotBloodlust, is Move.AlmightyTransform, is Move.TrebuchetBombard -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize(0.88f)
                            .border(1.5.dp, SpecialAbilityIndicator, CircleShape)
                    )
                }
                is Move.CommandReposition -> {
                    Box(
                        modifier = Modifier
                            .size((tokenSize * 0.46f).coerceAtLeast(6.dp))
                            .clip(CircleShape)
                            .background(Color(0xFF00BFA5))
                            .border(0.8.dp, Color.White, CircleShape)
                    )
                }
                is Move.DropMove -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize(0.85f)
                            .border(1.5.dp, BentoPrimary, RoundedCornerShape(3.dp))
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
