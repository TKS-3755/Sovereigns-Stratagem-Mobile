package com.example.engine

import com.example.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.exp

data class AiCandidate(
    val move: Move,
    val winProbability: Float,
    val nodesEvaluated: Int,
    val notation: String,
    val commentary: String,
    val evaluationCentipawns: Int = 0
)

data class AiMoveResult(
    val move: Move,
    val commentary: String,
    val winProbability: Float,
    val nodesSearched: Int,
    val evaluationScore: Int,
    val cloudPriorsFound: Boolean,
    val cloudVisits: Long,
    val depthReached: Int = 1,
    val prunedBranches: Int = 0,
    val topCandidates: List<AiCandidate> = emptyList(),
    val pvLine: List<String> = emptyList()
)

private class SearchTimeoutException : RuntimeException()

/**
 * Sovereign AI - Mobile-Optimized Minimax (Negamax) Alpha-Beta Engine
 * Tuned for the 21x21 Battlefield, Sapper Mines, Commander Brace Aura, and Frontier Tides.
 */
object SovereignAI {

    private const val MATE_SCORE = 1_000_000
    private const val INF = 2_000_000
    private const val DEFAULT_MAX_DEPTH = 3
    private const val MAX_TIME_BUDGET_MS = 450L
    private const val QUIESCENCE_MAX_PLY = 2
    private const val MAX_KILLER_PLY = 16
    private const val MAX_PV_PLY = 16

    /**
     * Evaluates candidate maneuvers with Iterative Deepening Minimax Alpha-Beta search.
     */
    suspend fun chooseMove(
        state: GameState,
        mctsService: FirebaseMctsService? = null,
        maxDepth: Int? = null,
        timeBudgetMs: Long = MAX_TIME_BUDGET_MS
    ): AiMoveResult? = withContext(Dispatchers.Default) {
        val legalMoves = RulesEngine.generateSearchMoves(state)
        if (legalMoves.isEmpty()) return@withContext null

        if (legalMoves.size == 1) {
            val single = legalMoves.first()
            val nextState = RulesEngine.applyMoveFast(state, single)
            val cp = evaluateCentipawns(nextState)
            val sideSign = if (state.activeFaction == Faction.WHITE) 1 else -1
            val sideCp = cp * sideSign
            val winProb = centipawnsToWinProb(sideCp)
            return@withContext AiMoveResult(
                move = single,
                commentary = "Forced tactical response: ${single.toSsnString()}",
                winProbability = winProb,
                nodesSearched = 1,
                evaluationScore = sideCp,
                cloudPriorsFound = false,
                cloudVisits = 0,
                depthReached = 1,
                prunedBranches = 0,
                topCandidates = listOf(
                    AiCandidate(
                        move = single,
                        winProbability = winProb,
                        nodesEvaluated = 1,
                        notation = single.toSsnString(),
                        commentary = "Only legal move (eval: ${formatCp(sideCp)})",
                        evaluationCentipawns = sideCp
                    )
                ),
                pvLine = listOf(single.toSsnString())
            )
        }

        val startTime = System.currentTimeMillis()
        val deadline = startTime + timeBudgetMs.coerceAtLeast(100L)

        val cloudPrior = mctsService?.getPriorsForState(state)
        val cloudMovePriors: Map<String, Double> = cloudPrior?.movePriors ?: emptyMap()
        val cloudVisits = cloudPrior?.totalVisits ?: 0L
        val cloudFound = cloudPrior != null && cloudMovePriors.isNotEmpty()

        val adaptiveTargetDepth = maxDepth ?: calculateAdaptiveDepth(state, legalMoves.size)
        val killerMoves = Array(MAX_KILLER_PLY) { arrayOfNulls<String>(2) }
        val pvTable = Array(MAX_PV_PLY) { arrayOfNulls<String>(MAX_PV_PLY) }
        val pvLength = IntArray(MAX_PV_PLY)

        val activeColor = if (state.activeFaction == Faction.WHITE) 1 else -1

        var totalNodesSearched = 0
        var totalPrunedBranches = 0
        var completedDepth = 0
        var bestOrderedRootScores: List<Pair<Move, Int>> = emptyList()
        var bestCompletedPvLine: List<String> = emptyList()

        var currentDepthLimit = 1
        var nodesInIteration = 0

        fun checkDeadline() {
            if (currentDepthLimit > 1 && (nodesInIteration and 63) == 0) {
                if (System.currentTimeMillis() >= deadline) {
                    throw SearchTimeoutException()
                }
            }
        }

        fun recordKiller(ply: Int, notation: String) {
            if (ply in 0 until MAX_KILLER_PLY) {
                if (killerMoves[ply][0] != notation) {
                    killerMoves[ply][1] = killerMoves[ply][0]
                    killerMoves[ply][0] = notation
                }
            }
        }

        fun updatePv(ply: Int, moveSsn: String) {
            if (ply !in 0 until MAX_PV_PLY) return
            pvTable[ply][ply] = moveSsn
            val childLen = if (ply + 1 < MAX_PV_PLY) pvLength[ply + 1] else ply + 1
            for (nextPly in (ply + 1) until childLen.coerceAtMost(MAX_PV_PLY)) {
                pvTable[ply][nextPly] = pvTable[ply + 1][nextPly]
            }
            pvLength[ply] = childLen.coerceAtLeast(ply + 1).coerceAtMost(MAX_PV_PLY)
        }

        fun quiescence(
            qState: GameState,
            qPly: Int,
            ply: Int,
            alphaIn: Int,
            beta: Int,
            color: Int
        ): Int {
            nodesInIteration++
            totalNodesSearched++
            checkDeadline()

            if (qState.isGameOver) {
                return when {
                    qState.winner == Faction.WHITE -> color * (MATE_SCORE - ply)
                    qState.winner == Faction.BLACK -> color * (-MATE_SCORE + ply)
                    else -> 0
                }
            }

            var alpha = alphaIn
            val standPat = color * evaluateCentipawns(qState)
            if (standPat >= beta) return standPat
            if (standPat > alpha) alpha = standPat

            if (qPly >= QUIESCENCE_MAX_PLY) return alpha

            val tacticalMoves = RulesEngine.generateSearchMoves(qState)
                .filter { isCaptureOrHighTacticalMove(it) }
                .sortedByDescending { scoreMoveForOrdering(qState, it, null, ply, killerMoves, emptyMap(), 0L) }
                .take(12)

            var bestScore = standPat
            for (move in tacticalMoves) {
                val nextState = RulesEngine.applyMoveFast(qState, move)
                val sameSideBonus = nextState.activeFaction == qState.activeFaction
                val score = if (sameSideBonus) {
                    quiescence(nextState, qPly + 1, ply + 1, alpha, beta, color)
                } else {
                    -quiescence(nextState, qPly + 1, ply + 1, -beta, -alpha, -color)
                }
                if (score > bestScore) bestScore = score
                if (score >= beta) {
                    totalPrunedBranches++
                    return score
                }
                if (score > alpha) alpha = score
            }
            return bestScore
        }

        fun negamax(
            nodeState: GameState,
            depth: Int,
            ply: Int,
            alphaIn: Int,
            beta: Int,
            color: Int
        ): Int {
            nodesInIteration++
            totalNodesSearched++
            checkDeadline()

            if (ply in 0 until MAX_PV_PLY) {
                pvLength[ply] = ply
            }

            if (nodeState.isGameOver) {
                return when {
                    nodeState.winner == Faction.WHITE -> color * (MATE_SCORE - ply)
                    nodeState.winner == Faction.BLACK -> color * (-MATE_SCORE + ply)
                    else -> 0
                }
            }

            if (depth <= 0) {
                return quiescence(nodeState, 0, ply, alphaIn, beta, color)
            }

            val rawMoves = RulesEngine.generateSearchMoves(nodeState)
            if (rawMoves.isEmpty()) {
                val ownSov = nodeState.getSovereignCoord(nodeState.activeFaction)
                val inCheck = ownSov != null && RulesEngine.isSquareAttacked(nodeState, ownSov, nodeState.activeFaction.opponent)
                return if (inCheck) -(MATE_SCORE - ply) else 0
            }

            val scoredMoves = rawMoves.map { move ->
                move to scoreMoveForOrdering(nodeState, move, null, ply, killerMoves, emptyMap(), 0L)
            }
            val orderedMoves = if (scoredMoves.size <= 48) {
                scoredMoves.sortedByDescending { it.second }.map { it.first }
            } else {
                val (drops, nonDrops) = scoredMoves.partition { it.first is Move.DropMove }
                val topNonDrops = nonDrops.sortedByDescending { it.second }.take(36)
                val topDrops = drops.sortedByDescending { it.second }.take(12)
                (topNonDrops + topDrops).sortedByDescending { it.second }.map { it.first }
            }

            var alpha = alphaIn
            var bestScore = -INF

            for (move in orderedMoves) {
                if (isImmediateSovereignCapture(nodeState, move)) {
                    val mateScore = MATE_SCORE - (ply + 1)
                    if (ply + 1 < MAX_PV_PLY) pvLength[ply + 1] = ply + 1
                    updatePv(ply, move.toSsnString())
                    return mateScore
                }

                val nextState = RulesEngine.applyMoveFast(nodeState, move)
                val sameSideBonus = nextState.activeFaction == nodeState.activeFaction
                val score = if (sameSideBonus) {
                    negamax(nextState, depth - 1, ply + 1, alpha, beta, color)
                } else {
                    -negamax(nextState, depth - 1, ply + 1, -beta, -alpha, -color)
                }

                if (score > bestScore) {
                    bestScore = score
                }
                if (score > alpha) {
                    alpha = score
                    updatePv(ply, move.toSsnString())
                }
                if (alpha >= beta) {
                    totalPrunedBranches++
                    if (!isCaptureOrHighTacticalMove(move)) {
                        recordKiller(ply, move.notation)
                    }
                    break
                }
            }

            return bestScore
        }

        for (depth in 1..adaptiveTargetDepth) {
            if (depth > 1 && System.currentTimeMillis() >= deadline) break
            currentDepthLimit = depth
            nodesInIteration = 0
            pvLength[0] = 0

            try {
                val prevBestNotation = bestOrderedRootScores.firstOrNull()?.first?.notation
                val orderedRootMoves = legalMoves.sortedByDescending { move ->
                    scoreMoveForOrdering(state, move, prevBestNotation, 0, killerMoves, cloudMovePriors, cloudVisits)
                }

                var alpha = -INF
                val beta = INF
                var bestRootMove: Move? = null
                val currentRootScores = mutableListOf<Pair<Move, Int>>()

                for (move in orderedRootMoves) {
                    if (isImmediateSovereignCapture(state, move)) {
                        val mateScore = MATE_SCORE - 1
                        currentRootScores.add(move to mateScore)
                        bestRootMove = move
                        alpha = mateScore
                        pvLength[1] = 1
                        updatePv(0, move.toSsnString())
                        break
                    }

                    val nextState = RulesEngine.applyMoveFast(state, move)
                    val sameSideBonus = nextState.activeFaction == state.activeFaction
                    val score = if (sameSideBonus) {
                        negamax(nextState, depth - 1, 1, alpha, beta, activeColor)
                    } else {
                        -negamax(nextState, depth - 1, 1, -beta, -alpha, -activeColor)
                    }

                    currentRootScores.add(move to score)
                    if (score > alpha) {
                        alpha = score
                        bestRootMove = move
                        updatePv(0, move.toSsnString())
                    }
                }

                val chosenBest = bestRootMove
                val sortedScores = if (chosenBest != null) {
                    val bestEntry = currentRootScores.firstOrNull { it.first.notation == chosenBest.notation }
                    val others = currentRootScores
                        .filter { it.first.notation != chosenBest.notation }
                        .sortedWith(
                            compareByDescending<Pair<Move, Int>> { it.second }
                                .thenByDescending { cloudMovePriors[it.first.notation] ?: 0.5 }
                        )
                    if (bestEntry != null) listOf(bestEntry) + others else others
                } else {
                    currentRootScores.sortedWith(
                        compareByDescending<Pair<Move, Int>> { it.second }
                            .thenByDescending { cloudMovePriors[it.first.notation] ?: 0.5 }
                    )
                }

                if (sortedScores.isNotEmpty()) {
                    bestOrderedRootScores = sortedScores
                    completedDepth = depth
                    val pvCount = pvLength[0].coerceAtMost(4)
                    bestCompletedPvLine = (0 until pvCount).mapNotNull { pvTable[0][it] }

                    if (sortedScores.first().second >= MATE_SCORE - 50) {
                        break
                    }
                }
            } catch (_: SearchTimeoutException) {
                break
            }
        }

        val bestPair = bestOrderedRootScores.firstOrNull() ?: return@withContext null
        val bestMove = bestPair.first
        val bestScoreCp = bestPair.second
        val winProb = centipawnsToWinProb(bestScoreCp)

        val pvLine = bestCompletedPvLine.ifEmpty { listOf(bestMove.toSsnString()) }

        val topCandidates = bestOrderedRootScores.take(3).mapIndexed { idx, (m, scoreCp) ->
            val prob = centipawnsToWinProb(scoreCp)
            val displayEval = formatCp(scoreCp)
            AiCandidate(
                move = m,
                winProbability = prob,
                nodesEvaluated = totalNodesSearched,
                notation = m.toSsnString(),
                commentary = "Rank #${idx + 1} • Eval: $displayEval (${(prob * 100).toInt()}% win prob)",
                evaluationCentipawns = scoreCp
            )
        }

        val commentary = buildMinimaxCommentary(
            move = bestMove,
            winProb = winProb,
            scoreCp = bestScoreCp,
            depthReached = completedDepth.coerceAtLeast(1),
            nodesSearched = totalNodesSearched,
            prunedBranches = totalPrunedBranches,
            cloudFound = cloudFound,
            cloudVisits = cloudVisits,
            pvLine = pvLine
        )

        return@withContext AiMoveResult(
            move = bestMove,
            commentary = commentary,
            winProbability = winProb,
            nodesSearched = totalNodesSearched,
            evaluationScore = bestScoreCp,
            cloudPriorsFound = cloudFound,
            cloudVisits = cloudVisits,
            depthReached = completedDepth.coerceAtLeast(1),
            prunedBranches = totalPrunedBranches,
            topCandidates = topCandidates,
            pvLine = pvLine
        )
    }

    private fun calculateAdaptiveDepth(state: GameState, legalMoveCount: Int): Int {
        val activeSov = state.getSovereignCoord(state.activeFaction)
        val inCheck = activeSov != null && RulesEngine.isSquareAttacked(state, activeSov, state.activeFaction.opponent)
        return when {
            legalMoveCount <= 18 -> 4
            inCheck -> 4
            state.board.size <= 14 -> 4
            else -> DEFAULT_MAX_DEPTH
        }
    }

    private fun isImmediateSovereignCapture(state: GameState, move: Move): Boolean {
        return when (move) {
            is Move.CaptureMove -> move.capturedPiece.type == PieceType.SOVEREIGN
            is Move.RangerVolley -> move.capturedPiece.type == PieceType.SOVEREIGN
            is Move.ZealotBloodlust -> move.capturedPiece.type == PieceType.SOVEREIGN || move.bonusVictim?.type == PieceType.SOVEREIGN
            is Move.DragoonImpale -> move.impaledPieces.any { it.second.type == PieceType.SOVEREIGN }
            is Move.DervishCleave -> move.cleavedPieces.any { it.second.type == PieceType.SOVEREIGN }
            is Move.GolemPush -> move.isCrushCapture && state.board[move.enemyCoord]?.type == PieceType.SOVEREIGN
            else -> false
        }
    }

    private fun isCaptureOrHighTacticalMove(move: Move): Boolean {
        return when (move) {
            is Move.CaptureMove,
            is Move.RangerVolley,
            is Move.DragoonImpale,
            is Move.DervishCleave,
            is Move.ZealotBloodlust -> true
            is Move.DetonateMine -> move.detonatedPieces.isNotEmpty()
            is Move.GolemPush -> move.isCrushCapture
            else -> false
        }
    }

    private fun scoreMoveForOrdering(
        state: GameState,
        move: Move,
        prevBestNotation: String?,
        ply: Int,
        killerMoves: Array<Array<String?>>,
        cloudMovePriors: Map<String, Double>,
        cloudVisits: Long
    ): Int {
        if (prevBestNotation != null && move.notation == prevBestNotation) {
            return 2_000_000
        }
        if (isImmediateSovereignCapture(state, move)) {
            return 1_500_000
        }

        var score = 0
        when (move) {
            is Move.CaptureMove -> {
                score += 120_000 + move.capturedPiece.activeType.aiValue * 10 - move.piece.activeType.aiValue
                if (move.isPromotion) score += 20_000
            }
            is Move.DragoonImpale -> {
                score += 115_000 + move.impaledPieces.sumOf { it.second.activeType.aiValue } * 10
            }
            is Move.DervishCleave -> {
                score += 112_000 + move.cleavedPieces.sumOf { it.second.activeType.aiValue } * 10
            }
            is Move.RangerVolley -> {
                score += 110_000 + move.capturedPiece.activeType.aiValue * 10
            }
            is Move.ZealotBloodlust -> {
                val bonusVal = move.bonusVictim?.activeType?.aiValue ?: 0
                score += 110_000 + (move.capturedPiece.activeType.aiValue + bonusVal) * 10
            }
            is Move.DetonateMine -> {
                if (move.detonatedPieces.isNotEmpty()) {
                    score += 108_000 + move.detonatedPieces.sumOf { it.second.activeType.aiValue } * 10
                } else {
                    score -= 5_000
                }
            }
            is Move.GolemPush -> {
                val enemyVal = state.board[move.enemyCoord]?.activeType?.aiValue ?: 100
                score += if (move.isCrushCapture) 108_000 + enemyVal * 10 else 14_000
            }
            is Move.StandardMove -> {
                if (move.isPromotion) score += 80_000
                if (move.to.file in 6..14 && move.to.rank in 6..14) score += 2_500
                if (move.to.isFrontier) score += 1_500
                if (move.piece.type == PieceType.INQUISITOR) {
                    val rankAdv = if (move.piece.faction == Faction.WHITE) move.to.rank else (Coordinate.MAX_INDEX - move.to.rank)
                    if (rankAdv >= Coordinate.FRONTIER_RANKS.first) score += 3_500
                }
                // Defusing an enemy mine with a Sapper is high value
                val mineAtTo = state.getMineAt(move.to)
                if (mineAtTo != null && mineAtTo.faction != move.faction) {
                    score += if (move.piece.activeType == PieceType.SAPPER) 16_000 else -15_000
                }
            }
            is Move.DropMove -> {
                score += 2_200 + (move.pieceType.aiValue / 4)
                if (move.to.isCitadel(move.faction)) score += 600
                if (move.to.isFrontier) score += 1_200
            }
            is Move.PlantMine -> {
                score += 14_500 + if (move.mineCoord.isFrontier) 3_500 else 0
            }
            is Move.CommandReposition -> {
                score += 13_500 + if (move.destinationCoord.isFrontier) 2_500 else 0
            }
            is Move.IllusionistSwap -> score += 15_000
            is Move.NecromancerRaise -> score += 18_000
            is Move.AlmightyTransform -> score += 9_000
            is Move.PassBonusMove -> score += 100
            is Move.TrebuchetBombard -> score += 105_000
        }

        if (ply in 0 until MAX_KILLER_PLY) {
            if (killerMoves[ply][0] == move.notation) score += 60_000
            else if (killerMoves[ply][1] == move.notation) score += 50_000
        }

        if (cloudMovePriors.isNotEmpty() && cloudVisits > 0) {
            val cloudP = cloudMovePriors[move.notation] ?: 0.5
            if (cloudP > 0.52) {
                score += ((cloudP - 0.5) * 18_000.0).toInt()
            } else if (cloudP < 0.42) {
                score -= ((0.5 - cloudP) * 8_000.0).toInt()
            }
        }

        return score
    }

    /**
     * Static evaluation in signed centipawns from White's perspective (+ = White ahead, - = Black ahead).
     */
    private fun evaluateCentipawns(state: GameState): Int {
        if (state.winner == Faction.WHITE) return MATE_SCORE
        if (state.winner == Faction.BLACK) return -MATE_SCORE
        if (state.isDraw) return 0

        var score = 0.0
        val tideStatus = state.currentTideStatus
        val isNerfTide = tideStatus.enabled && tideStatus.phase.isNerf

        for ((coord, piece) in state.board) {
            val baseVal = piece.activeType.aiValue.toDouble()
            var positionalVal = 0.0

            val rankAdvancement = if (piece.faction == Faction.WHITE) coord.rank else (Coordinate.MAX_INDEX - coord.rank)
            positionalVal += rankAdvancement * 4.5

            // Central 9x9 territory & Frontier Rows 10–12 control
            if (coord.file in 6..14 && coord.rank in 6..14) {
                positionalVal += 18.0
            }
            if (coord.isFrontier) {
                positionalVal += 24.0
            }

            if (piece.activeType == PieceType.VETERAN) {
                positionalVal += 120.0
            }

            if (piece.activeType == PieceType.INQUISITOR) {
                val silencedValue = countSilencedEnemyValue(state, coord, piece.faction)
                positionalVal += silencedValue * 0.35
            }

            // Commander 3x3 Brace Aura value (scales higher during River Nerf Tides)
            if (piece.activeType == PieceType.COMMANDER && !state.condemnedPieceIds.contains(piece.id)) {
                val bracedAllies = state.board.count { (ac, ap) ->
                    ac != coord && ap.faction == piece.faction && ac.chebyshevDistanceTo(coord) <= 1
                }
                val perAllyBonus = if (isNerfTide) 35.0 else 20.0
                positionalVal += bracedAllies * perAllyBonus
            }

            if (piece.isStationary || state.condemnedPieceIds.contains(piece.id)) {
                positionalVal -= 35.0
            }

            val totalPieceScore = baseVal + positionalVal
            if (piece.faction == Faction.WHITE) {
                score += totalPieceScore
            } else {
                score -= totalPieceScore
            }
        }

        // Sapper Frontier Mines control
        for (mine in state.activeMines) {
            val mineVal = 45.0 + if (mine.coord.isFrontier) 35.0 else 0.0
            if (mine.faction == Faction.WHITE) score += mineVal else score -= mineVal
        }

        val whiteSov = state.getSovereignCoord(Faction.WHITE)
        val blackSov = state.getSovereignCoord(Faction.BLACK)

        if (blackSov != null) {
            val blackEscapes = calculateSovereignSafeEscapes(state, Faction.BLACK)
            score += (8 - blackEscapes) * 32.0
            if (blackEscapes <= 1) score += 160.0
            if (RulesEngine.isSquareAttacked(state, blackSov, Faction.WHITE)) score += 190.0
            score += (blackSov.distanceTo(Coordinate.of(10, 20))) * 12.0
        }

        if (whiteSov != null) {
            val whiteEscapes = calculateSovereignSafeEscapes(state, Faction.WHITE)
            score -= (8 - whiteEscapes) * 32.0
            if (whiteEscapes <= 1) score -= 190.0
            if (RulesEngine.isSquareAttacked(state, whiteSov, Faction.BLACK)) score -= 220.0
            score -= (whiteSov.distanceTo(Coordinate.of(10, 0))) * 12.0
        }

        // Treasury seal reserve scoring
        val hasBarracksStock = state.barracksPool.values.any { it > 0 }
        val sealValue = if (hasBarracksStock) 280.0 else 0.0
        score += (state.whiteSeals - state.blackSeals) * sealValue

        return score.toInt()
    }

    private fun centipawnsToWinProb(scoreCp: Int): Float {
        if (scoreCp >= MATE_SCORE - 500) return 0.995f
        if (scoreCp <= -MATE_SCORE + 500) return 0.005f
        val sigmoid = 1.0 / (1.0 + exp(-scoreCp / 600.0))
        return sigmoid.toFloat().coerceIn(0.01f, 0.99f)
    }

    private fun formatCp(scoreCp: Int): String {
        return when {
            scoreCp >= MATE_SCORE - 500 -> "+M"
            scoreCp <= -MATE_SCORE + 500 -> "-M"
            scoreCp > 0 -> "+$scoreCp"
            else -> "$scoreCp"
        }
    }

    private fun calculateSovereignSafeEscapes(state: GameState, faction: Faction): Int {
        val sovCoord = state.getSovereignCoord(faction) ?: return 0
        var safeEscapes = 0
        val opponent = faction.opponent
        for (df in -1..1) {
            for (dr in -1..1) {
                if (df == 0 && dr == 0) continue
                val to = sovCoord.offset(df, dr) ?: continue
                if (to.isCitadel(faction)) {
                    val occ = state.board[to]
                    if (occ == null || occ.faction != faction) {
                        if (!RulesEngine.isSquareAttacked(state, to, opponent)) {
                            safeEscapes++
                        }
                    }
                }
            }
        }
        return safeEscapes
    }

    private fun countSilencedEnemyValue(state: GameState, inqCoord: Coordinate, inqFaction: Faction): Double {
        var value = 0.0
        val opponent = inqFaction.opponent
        for (df in -1..1) {
            for (dr in -1..1) {
                if (df == 0 && dr == 0) continue
                val adj = inqCoord.offset(df, dr) ?: continue
                val p = state.board[adj]
                if (p != null && p.faction == opponent) {
                    value += p.activeType.aiValue
                }
            }
        }
        return value
    }

    private fun buildMinimaxCommentary(
        move: Move,
        winProb: Float,
        scoreCp: Int,
        depthReached: Int,
        nodesSearched: Int,
        prunedBranches: Int,
        cloudFound: Boolean,
        cloudVisits: Long,
        pvLine: List<String>
    ): String {
        val pct = (winProb * 100).toInt()
        val evalStr = formatCp(scoreCp)
        val baseAction = when (move) {
            is Move.DropMove -> "Drafting ${move.pieceType.displayName} to ${move.to.notation}"
            is Move.CaptureMove -> "Capturing ${move.capturedPiece.type.displayName} on ${move.to.notation}"
            is Move.DragoonImpale -> "Dragoon Impale striking ${move.landingCoord.notation}"
            is Move.RangerVolley -> "Ranger Volley hitting ${move.targetCoord.notation}"
            is Move.DervishCleave -> "Dervish Cleave striking ${move.to.notation}"
            is Move.GolemPush -> "Golem Push against ${move.enemyCoord.notation}"
            is Move.ZealotBloodlust -> "Zealot Bloodlust at ${move.captureCoord.notation}"
            is Move.IllusionistSwap -> "Illusionist Phase Swap with ${move.targetCoord.notation}"
            is Move.NecromancerRaise -> "Necromancer Raising Vanguard at ${move.spawnCoord.notation}"
            is Move.AlmightyTransform -> "Almighty Shapeshift to ${move.targetType?.displayName ?: "Base Form"} on ${move.coord.notation}"
            is Move.PassBonusMove -> "Passing Mystic bonus move at ${move.coord.notation}"
            is Move.PlantMine -> "Sapper planting mine at ${move.mineCoord.notation}"
            is Move.DetonateMine -> "Sapper detonating mine at ${move.mineCoord.notation}"
            is Move.CommandReposition -> "Commander shifting ${move.targetPiece.type.displayName} to ${move.destinationCoord.notation}"
            is Move.TrebuchetBombard -> "Trebuchet bombarding ${move.targetZoneCoords.firstOrNull()?.notation ?: ""}"
            is Move.StandardMove -> "Advancing ${move.piece.type.displayName} ${move.from.notation} → ${move.to.notation}"
        }

        val pvSuffix = if (pvLine.isNotEmpty()) " PV: ${pvLine.joinToString(" → ")}" else ""

        return if (cloudFound) {
            "Minimax α-β (D$depthReached, $nodesSearched nodes, $prunedBranches pruned, $cloudVisits book priors): $baseAction (eval $evalStr, $pct%).$pvSuffix"
        } else {
            "Minimax α-β (D$depthReached, $nodesSearched nodes, $prunedBranches pruned): $baseAction (eval $evalStr, $pct%).$pvSuffix"
        }
    }
}
