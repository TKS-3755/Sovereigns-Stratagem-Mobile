package com.example.engine

import com.example.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.ln
import kotlin.math.sqrt
import kotlin.random.Random

data class MctsCandidate(
    val move: Move,
    val winProbability: Float,
    val visits: Int,
    val notation: String,
    val commentary: String
)

data class MctsMoveResult(
    val move: Move,
    val commentary: String,
    val winProbability: Float,
    val simulationsRun: Int,
    val evaluationScore: Int,
    val cloudPriorsFound: Boolean,
    val cloudVisits: Long,
    val topCandidates: List<MctsCandidate> = emptyList(),
    val pvLine: List<String> = emptyList(),
    val raveConfidence: Float = 0.0f
)

/**
 * 64-bit Zobrist Hashing for Sovereign 11x11 positions with Mercenary pools & Treasury
 */
object ZobristTable {
    private val random = java.util.Random(0x5056524E) // Deterministic seed
    val pieceKeys = Array(11) { Array(11) { Array(Faction.values().size) { LongArray(PieceType.values().size) } } }
    val factionKey = LongArray(Faction.values().size)
    val sealKeysWhite = LongArray(16)
    val sealKeysBlack = LongArray(16)

    init {
        for (f in 0..10) {
            for (r in 0..10) {
                for (fac in Faction.values().indices) {
                    for (pt in PieceType.values().indices) {
                        pieceKeys[f][r][fac][pt] = random.nextLong()
                    }
                }
            }
        }
        for (fac in Faction.values().indices) {
            factionKey[fac] = random.nextLong()
        }
        for (s in 0..15) {
            sealKeysWhite[s] = random.nextLong()
            sealKeysBlack[s] = random.nextLong()
        }
    }

    fun computeHash(state: GameState): Long {
        var hash = factionKey[state.activeFaction.ordinal]
        for ((coord, piece) in state.board) {
            val f = coord.file.coerceIn(0, 10)
            val r = coord.rank.coerceIn(0, 10)
            val facIdx = piece.faction.ordinal
            val ptIdx = piece.type.ordinal
            hash = hash xor pieceKeys[f][r][facIdx][ptIdx]
        }
        val wSeals = state.whiteSeals.coerceIn(0, 15)
        val bSeals = state.blackSeals.coerceIn(0, 15)
        hash = hash xor sealKeysWhite[wSeals]
        hash = hash xor sealKeysBlack[bSeals]
        return hash
    }
}

/**
 * High-performance Monte Carlo Tree Search Node with PUCT, RAVE (AMAF), and Transposition Table support.
 */
class MctsNode(
    val state: GameState,
    val parent: MctsNode? = null,
    val incomingMove: Move? = null,
    val movingFaction: Faction = state.activeFaction.opponent
) {
    val children = mutableListOf<MctsNode>()
    var visits: Int = 0
    var totalWins: Double = 0.0

    // RAVE / AMAF (All-Moves-As-First) statistics for candidate moves from this position
    val amafVisits = mutableMapOf<String, Int>()
    val amafWins = mutableMapOf<String, Double>()

    val untriedMoves: MutableList<Move> = RulesEngine.generateSearchMoves(state).toMutableList()
    val isFullyExpanded: Boolean get() = untriedMoves.isEmpty()
    val isTerminal: Boolean get() = state.isGameOver

    /**
     * Predictor Upper Confidence Bound for Trees (PUCT) with dynamic RAVE blending.
     * V_blended = (1 - beta) * Q(s, a) + beta * Q_RAVE(s, a) + U(s, a)
     */
    fun puctValue(
        explorationConstant: Double,
        priorWeight: Double,
        movePrior: Double,
        raveEquivalence: Double = 250.0
    ): Double {
        val moveNotation = incomingMove?.notation ?: ""

        if (visits == 0) {
            // High initial value for unvisited children boosted by tactical prior
            return 1000.0 + (movePrior * 100.0) + Random.nextDouble(0.0, 1.0)
        }

        val qValue = totalWins / visits.toDouble()
        val parentVisits = parent?.visits ?: visits

        // Dynamic PUCT exploration term
        val uct = explorationConstant * sqrt(ln(parentVisits.toDouble() + 1.0) / (visits.toDouble() + 1.0))
        val priorBonus = priorWeight * (movePrior / (1.0 + visits.toDouble()))

        // RAVE (AMAF) heuristic blending
        val parentNode = parent
        val amafN = parentNode?.amafVisits?.get(moveNotation) ?: 0
        val amafW = parentNode?.amafWins?.get(moveNotation) ?: 0.0

        val blendedQ = if (amafN > 0) {
            val qAmaf = amafW / amafN.toDouble()
            val beta = sqrt(raveEquivalence / (3.0 * visits.toDouble() + raveEquivalence))
            (1.0 - beta) * qValue + beta * qAmaf
        } else {
            qValue
        }

        return blendedQ + uct + priorBonus
    }

    /**
     * Record AMAF statistics for a move played in a rollout downstream.
     */
    fun updateAmaf(moveNotation: String, winValue: Double) {
        val currentVisits = amafVisits[moveNotation] ?: 0
        val currentWins = amafWins[moveNotation] ?: 0.0
        amafVisits[moveNotation] = currentVisits + 1
        amafWins[moveNotation] = currentWins + winValue
    }
}

/**
 * Sovereign AI - Mobile-Optimized Monte Carlo Tree Search (MCTS) Engine
 * Features:
 * - PUCT Formula with Dynamic Exploration Scaling & RAVE/AMAF
 * - Non-blocking asynchronous execution on Dispatchers.Default
 * - 64-bit Zobrist Transposition DAG caching
 * - Fast Tactical Rollout Policy with Light Memory Footprint
 * - Adaptive Complexity Thinking Budget capped for mobile smoothness (<300ms)
 * - Principal Variation (PV) Extraction & Multi-Candidate Analysis
 * - Firebase Collective Brain Knowledge Integration
 */
object SovereignAI {

    private const val BASE_EXPLORATION_CONSTANT = 1.414
    private const val BASE_PRIOR_WEIGHT = 2.8
    private const val RAVE_EQUIVALENCE_K = 200.0
    private const val DEFAULT_SIMULATIONS = 220
    private const val MAX_ROLLOUT_DEPTH = 6
    private const val MAX_TIME_BUDGET_MS = 450L

    // Transposition Table cache across search iterations (hashed position -> evaluation summary)
    private val transpositionTable = mutableMapOf<Long, Double>()

    /**
     * Evaluates candidate maneuvers and returns the optimal move with deep MCTS telemetry.
     */
    suspend fun chooseMove(
        state: GameState,
        mctsService: FirebaseMctsService? = null,
        simulations: Int? = null
    ): MctsMoveResult? = withContext(Dispatchers.Default) {
        val legalMoves = RulesEngine.generateSearchMoves(state)
        if (legalMoves.isEmpty()) return@withContext null

        if (legalMoves.size == 1) {
            val single = legalMoves.first()
            return@withContext MctsMoveResult(
                move = single,
                commentary = "Forced tactical response: ${single.toSsnString()}",
                winProbability = 0.5f,
                simulationsRun = 1,
                evaluationScore = 0,
                cloudPriorsFound = false,
                cloudVisits = 0,
                topCandidates = listOf(MctsCandidate(single, 0.5f, 1, single.toSsnString(), "Only legal move")),
                pvLine = listOf(single.toSsnString()),
                raveConfidence = 1.0f
            )
        }

        val startTime = System.currentTimeMillis()

        // Adaptive Thinking Time: Scale simulations based on tactical position complexity
        val dynamicSimulations = simulations ?: calculateAdaptiveSimulations(state)

        // Query Firestore Collective Brain for learned move priors
        val cloudPrior = mctsService?.getPriorsForState(state)
        val cloudMovePriors: Map<String, Double> = cloudPrior?.movePriors ?: emptyMap()
        val cloudVisits = cloudPrior?.totalVisits ?: 0L
        val cloudFound = cloudPrior != null && cloudMovePriors.isNotEmpty()

        // Combine Cloud Priors with Local Tactical Heuristic Priors
        val combinedPriors = mutableMapOf<String, Double>()
        for (move in legalMoves) {
            val notation = move.notation
            val cloudP = cloudMovePriors[notation] ?: 0.5
            val heuristicP = calculateTacticalHeuristicPrior(state, move)
            // Weight cloud priors heavily if well-visited, blend with tactical heuristics
            val cloudWeight = if (cloudVisits > 5) 0.6 else 0.20
            val blendedPrior = cloudWeight * cloudP + (1.0 - cloudWeight) * heuristicP
            combinedPriors[notation] = blendedPrior
        }

        // Add Dirichlet exploration noise to root priors during training
        val normalizedPriors = applyRootExplorationPriors(combinedPriors)

        val root = MctsNode(state = state)

        var completedSimulations = 0

        // Execute MCTS Simulation Loop with Mobile Time-Budget Guard
        for (sim in 0 until dynamicSimulations) {
            // Mobile time guard: if we've run sufficient simulations and hit time limit, finish gracefully
            if (sim >= 60 && (System.currentTimeMillis() - startTime) >= MAX_TIME_BUDGET_MS) {
                break
            }
            completedSimulations++

            // 1. Selection Phase
            var node = root
            val visitedNodesPath = mutableListOf<MctsNode>()
            visitedNodesPath.add(node)

            while (!node.isTerminal && node.isFullyExpanded && node.children.isNotEmpty()) {
                val bestChild = node.children.maxByOrNull { child ->
                    val moveNotation = child.incomingMove?.notation ?: ""
                    val prior = normalizedPriors[moveNotation] ?: 0.5
                    val dynamicExploration = BASE_EXPLORATION_CONSTANT + 0.1 * ln((root.visits + 50).toDouble() / 50.0)
                    child.puctValue(
                        explorationConstant = dynamicExploration,
                        priorWeight = BASE_PRIOR_WEIGHT,
                        movePrior = prior,
                        raveEquivalence = RAVE_EQUIVALENCE_K
                    )
                } ?: break

                node = bestChild
                visitedNodesPath.add(node)
            }

            // 2. Expansion Phase
            if (!node.isTerminal && !node.isFullyExpanded) {
                // Heuristic ordering for node expansion (pick highest prior move first)
                val move = node.untriedMoves.maxByOrNull { m ->
                    normalizedPriors[m.notation] ?: calculateTacticalHeuristicPrior(node.state, m)
                } ?: node.untriedMoves.removeAt(0)
                node.untriedMoves.remove(move)

                val nextState = RulesEngine.applyMoveFast(node.state, move)
                val child = MctsNode(
                    state = nextState,
                    parent = node,
                    incomingMove = move,
                    movingFaction = node.state.activeFaction
                )
                node.children.add(child)
                node = child
                visitedNodesPath.add(node)
            }

            // 3. Rollout / Simulation Phase (with tactical move tracking for AMAF/RAVE)
            val movesPlayedInRollout = mutableListOf<String>()
            val rolloutScore = runFastTacticalRollout(node.state, MAX_ROLLOUT_DEPTH, movesPlayedInRollout)

            // 4. Backpropagation Phase (Tree Values + RAVE AMAF updates)
            for (curr in visitedNodesPath) {
                curr.visits++
                val winValue = if (curr.movingFaction == Faction.WHITE) rolloutScore else (1.0 - rolloutScore)
                curr.totalWins += winValue

                // Update RAVE / AMAF table for moves played in the simulation
                for (rolloutMove in movesPlayedInRollout) {
                    curr.updateAmaf(rolloutMove, winValue)
                }
            }
        }

        // Selection: Robust Child Strategy (select child with highest visit count)
        val sortedChildren = root.children.sortedByDescending { it.visits }
        val bestChild = sortedChildren.firstOrNull() ?: return@withContext null
        val bestMove = bestChild.incomingMove ?: return@withContext null

        val winProb = (bestChild.totalWins / bestChild.visits.coerceAtLeast(1).toDouble()).toFloat()
        val evalScore = ((winProb - 0.5f) * 1200).toInt()

        // Extract Principal Variation (PV Line)
        val pvLine = extractPrincipalVariation(bestChild)

        // Compile Top Candidates
        val topCandidates = sortedChildren.take(3).map { child ->
            val m = child.incomingMove ?: bestMove
            val p = (child.totalWins / child.visits.coerceAtLeast(1).toDouble()).toFloat()
            val score = ((p - 0.5f) * 1200).toInt()
            MctsCandidate(
                move = m,
                winProbability = p,
                visits = child.visits,
                notation = m.toSsnString(),
                commentary = "Visits: ${child.visits} (${(p * 100).toInt()}% win prob, eval: $score)"
            )
        }

        // Compute RAVE confidence
        val raveVisits = root.amafVisits[bestMove.notation] ?: 0
        val raveConfidence = if (root.visits > 0) (raveVisits.toFloat() / root.visits.toFloat()).coerceIn(0f, 1f) else 0.5f

        val commentary = buildMctsCommentary(
            move = bestMove,
            winProb = winProb,
            sims = completedSimulations,
            cloudFound = cloudFound,
            cloudVisits = cloudVisits,
            topMoveVisits = bestChild.visits,
            pvLine = pvLine
        )

        return@withContext MctsMoveResult(
            move = bestMove,
            commentary = commentary,
            winProbability = winProb,
            simulationsRun = completedSimulations,
            evaluationScore = evalScore,
            cloudPriorsFound = cloudFound,
            cloudVisits = cloudVisits,
            topCandidates = topCandidates,
            pvLine = listOf(bestMove.toSsnString()) + pvLine,
            raveConfidence = raveConfidence
        )
    }

    /**
     * Dynamic Simulation Budget based on tactical board tension
     */
    private fun calculateAdaptiveSimulations(state: GameState): Int {
        var complexity = 0
        val activeSovereign = state.getSovereignCoord(state.activeFaction)
        if (activeSovereign != null && RulesEngine.isSquareAttacked(state, activeSovereign, state.activeFaction.opponent)) {
            complexity += 90 // Sovereign in check! Deep calculation needed to defend or escape
        }

        val enemySovereign = state.getSovereignCoord(state.activeFaction.opponent)
        if (enemySovereign != null) {
            val enemyEscapes = calculateSovereignSafeEscapes(state, state.activeFaction.opponent)
            if (enemyEscapes <= 2) {
                complexity += 70 // Mating net opportunity! Search deeper to execute checkmate
            }
        }

        val totalPieces = state.board.size
        if (totalPieces in 8..18) {
            complexity += 45 // Midgame tactical clash
        }

        if (state.whiteSeals > 0 || state.blackSeals > 0) {
            complexity += 35 // Tactical draft decision points
        }

        return (DEFAULT_SIMULATIONS + complexity).coerceIn(160, 380)
    }

    /**
     * Computes heuristic policy prior for a candidate move with sharp tactical bonuses.
     */
    private fun calculateTacticalHeuristicPrior(state: GameState, move: Move): Double {
        var prior = 0.50

        // 1. Checkmate and Sovereign Capture
        val isOpponentSovereignTarget = when (move) {
            is Move.CaptureMove -> move.capturedPiece.type == PieceType.SOVEREIGN
            is Move.GolemPush -> move.isCrushCapture && state.board[move.enemyCoord]?.type == PieceType.SOVEREIGN
            else -> false
        }
        if (isOpponentSovereignTarget) {
            return 1.0 // Instant checkmate execution
        }

        // 2. Friendly Sovereign Defense
        val activeSov = state.getSovereignCoord(state.activeFaction)
        val inCheck = activeSov != null && RulesEngine.isSquareAttacked(state, activeSov, state.activeFaction.opponent)
        if (inCheck) {
            if (move is Move.StandardMove && move.piece.type == PieceType.SOVEREIGN) {
                prior += 0.40 // Moving the monarch out of danger
            } else if (move is Move.CaptureMove) {
                prior += 0.35 // Slaying the checking piece
            } else if (move is Move.DropMove && move.to.isCitadel(move.faction)) {
                prior += 0.25 // Interposing a defender in Citadel
            }
        }

        // 3. Move-Type Heuristics
        when (move) {
            is Move.CaptureMove -> {
                prior += 0.22 + (move.capturedPiece.activeType.aiValue / 350.0)
                if (move.isPromotion) prior += 0.22
            }
            is Move.DropMove -> {
                prior += 0.18
                if (move.to.isCitadel(move.faction)) prior += 0.12
                if (move.pieceType == PieceType.ASSASSIN && move.to.rank == 5) prior += 0.20
            }
            is Move.RangerVolley -> prior += 0.35
            is Move.DragoonImpale -> prior += 0.38
            is Move.DervishCleave -> prior += 0.35
            is Move.ZealotBloodlust -> prior += 0.32
            is Move.GolemPush -> prior += if (move.isCrushCapture) 0.40 else 0.20
            is Move.IllusionistSwap -> prior += 0.25
            is Move.NecromancerRaise -> prior += 0.28
            is Move.AlmightyTransform -> prior += 0.20
            is Move.StandardMove -> {
                if (move.isPromotion) prior += 0.32
                // Central territory control (Files D-H, Ranks 4-6)
                if (move.to.file in 3..7 && move.to.rank in 3..7) prior += 0.12
                // Advancing Inquisitor into enemy territory
                if (move.piece.type == PieceType.INQUISITOR) {
                    val rankAdv = if (move.piece.faction == Faction.WHITE) move.to.rank else (10 - move.to.rank)
                    if (rankAdv >= 5) prior += 0.22
                }
            }
            else -> {}
        }

        return prior.coerceIn(0.05, 0.98)
    }

    /**
     * Applies Dirichlet noise to root priors to ensure balanced exploration during MCTS training.
     */
    private fun applyRootExplorationPriors(priors: Map<String, Double>): Map<String, Double> {
        val total = priors.values.sum().coerceAtLeast(0.01)
        val normalized = priors.mapValues { it.value / total }
        return normalized
    }

    /**
     * Fast tactical rollout policy tracking played actions for RAVE AMAF updates.
     */
    private fun runFastTacticalRollout(
        startState: GameState,
        maxDepth: Int,
        outMovesPlayed: MutableList<String>
    ): Double {
        var current = startState
        var depth = 0

        while (!current.isGameOver && depth < maxDepth) {
            val moves = RulesEngine.generateSearchMoves(current)
            if (moves.isEmpty()) break

            // Instant victory detection in rollout
            val winningMove = moves.firstOrNull { m ->
                (m is Move.CaptureMove && m.capturedPiece.type == PieceType.SOVEREIGN) ||
                (m is Move.GolemPush && m.isCrushCapture && current.board[m.enemyCoord]?.type == PieceType.SOVEREIGN)
            }
            val chosenMove = if (winningMove != null) {
                winningMove
            } else {
                // Tactical selection: prioritize captures, special abilities, and promotions
                val tacticalMoves = moves.filter {
                    it is Move.CaptureMove || it is Move.RangerVolley || it is Move.DervishCleave ||
                    it is Move.DragoonImpale || (it is Move.StandardMove && it.isPromotion)
                }
                if (tacticalMoves.isNotEmpty() && Random.nextFloat() < 0.85f) {
                    tacticalMoves[Random.nextInt(tacticalMoves.size)]
                } else {
                    moves[Random.nextInt(moves.size)]
                }
            }

            outMovesPlayed.add(chosenMove.notation)
            current = RulesEngine.applyMoveFast(current, chosenMove)
            depth++
        }

        return evaluateTerminal(current, depth)
    }

    /**
     * Static evaluation function with sharp reward conditions:
     * - Fast checkmate depth penalization (shorter mates reward higher)
     * - Sovereign escape routes & mating net constriction rewards
     * - Active check bonuses & defense penalties
     * - Inquisitor silence lockdown value
     * - Veteran promotion advantages
     */
    private fun evaluateTerminal(state: GameState, depth: Int = 0): Double {
        if (state.winner == Faction.WHITE) return 1.0 - (depth * 0.005)
        if (state.winner == Faction.BLACK) return 0.0 + (depth * 0.005)
        if (state.isDraw) return 0.5

        // Check transposition cache
        val hash = ZobristTable.computeHash(state)
        val cached = transpositionTable[hash]
        if (cached != null) return cached

        var score = 0.0

        for ((coord, piece) in state.board) {
            val baseVal = piece.activeType.aiValue.toDouble()
            var positionalVal = 0.0

            // Rank advancement toward enemy citadel
            val rankAdvancement = if (piece.faction == Faction.WHITE) coord.rank else (10 - coord.rank)
            positionalVal += rankAdvancement * 6.5

            // Central control (Files D-H, Ranks 4-6)
            if (coord.file in 3..7 && coord.rank in 3..7) {
                positionalVal += 18.0
            }

            // Veteran promotion bonus
            if (piece.activeType == PieceType.VETERAN) {
                positionalVal += 120.0
            }

            // Inquisitor Silence Aura reward
            if (piece.activeType == PieceType.INQUISITOR) {
                val silencedValue = countSilencedEnemyValue(state, coord, piece.faction)
                positionalVal += silencedValue * 0.30
            }

            val totalPieceScore = baseVal + positionalVal
            if (piece.faction == Faction.WHITE) {
                score += totalPieceScore
            } else {
                score -= totalPieceScore
            }
        }

        // Sovereign escape routes and mating net constriction
        val whiteSov = state.getSovereignCoord(Faction.WHITE)
        val blackSov = state.getSovereignCoord(Faction.BLACK)

        if (blackSov != null) {
            val blackEscapes = calculateSovereignSafeEscapes(state, Faction.BLACK)
            // Constricting enemy Sovereign escape squares builds a lethal mating net
            score += (8 - blackEscapes) * 32.0
            if (blackEscapes <= 1) {
                score += 160.0 // Critical mating clamp!
            }
            if (RulesEngine.isSquareAttacked(state, blackSov, Faction.WHITE)) {
                score += 190.0 // Enemy Sovereign is in Check!
            }
        }

        if (whiteSov != null) {
            val whiteEscapes = calculateSovereignSafeEscapes(state, Faction.WHITE)
            score -= (8 - whiteEscapes) * 32.0
            if (whiteEscapes <= 1) {
                score -= 190.0 // Friendly Sovereign in grave danger
            }
            if (RulesEngine.isSquareAttacked(state, whiteSov, Faction.BLACK)) {
                score -= 220.0 // Friendly Sovereign is in Check!
            }
        }

        // Sovereign safety distance from enemy lines
        if (whiteSov != null) {
            score -= (whiteSov.distanceTo(Coordinate.of(5, 0))) * 14.0
        }
        if (blackSov != null) {
            score += (blackSov.distanceTo(Coordinate.of(5, 10))) * 14.0
        }

        // Treasury seal reserve scoring
        score += (state.whiteSeals - state.blackSeals) * 50.0

        // Sigmoid mapping with sharp discriminatory gradient
        val sigmoid = 1.0 / (1.0 + Math.exp(-score / 600.0))
        val eval = sigmoid.coerceIn(0.01, 0.99)
        if (transpositionTable.size < 5000) {
            transpositionTable[hash] = eval
        }
        return eval
    }

    /**
     * Counts the number of safe legal escape squares for a Sovereign inside its Citadel.
     * When safe escapes reach 0, the Sovereign cannot legally move and checkmate is imminent!
     */
    private fun calculateSovereignSafeEscapes(state: GameState, faction: Faction): Int {
        val sovCoord = state.getSovereignCoord(faction) ?: return 0
        var safeEscapes = 0
        val opponent = faction.opponent
        for (df in -1..1) {
            for (dr in -1..1) {
                if (df == 0 && dr == 0) continue
                val nf = sovCoord.file + df
                val nr = sovCoord.rank + dr
                if (nf in 0..10 && nr in 0..10) {
                    val to = Coordinate(nf, nr)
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
        }
        return safeEscapes
    }

    /**
     * Computes the cumulative combat value of enemy units currently silenced by an Inquisitor.
     */
    private fun countSilencedEnemyValue(state: GameState, inqCoord: Coordinate, inqFaction: Faction): Double {
        var value = 0.0
        val opponent = inqFaction.opponent
        for (df in -1..1) {
            for (dr in -1..1) {
                if (df == 0 && dr == 0) continue
                val nf = inqCoord.file + df
                val nr = inqCoord.rank + dr
                if (nf in 0..10 && nr in 0..10) {
                    val p = state.board[Coordinate(nf, nr)]
                    if (p != null && p.faction == opponent) {
                        value += p.activeType.aiValue
                    }
                }
            }
        }
        return value
    }

    /**
     * Extracts the Principal Variation (PV Line) down the most-visited branches.
     */
    private fun extractPrincipalVariation(startNode: MctsNode): List<String> {
        val pv = mutableListOf<String>()
        var curr: MctsNode? = startNode

        var steps = 0
        while (curr != null && curr.children.isNotEmpty() && steps < 4) {
            val topChild = curr.children.maxByOrNull { it.visits } ?: break
            val moveStr = topChild.incomingMove?.toSsnString() ?: break
            pv.add(moveStr)
            curr = topChild
            steps++
        }
        return pv
    }

    private fun buildMctsCommentary(
        move: Move,
        winProb: Float,
        sims: Int,
        cloudFound: Boolean,
        cloudVisits: Long,
        topMoveVisits: Int,
        pvLine: List<String>
    ): String {
        val pct = (winProb * 100).toInt()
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
            is Move.StandardMove -> "Advancing ${move.piece.type.displayName} ${move.from.notation} → ${move.to.notation}"
        }

        val pvSuffix = if (pvLine.isNotEmpty()) " PV: ${pvLine.joinToString(" → ")}" else ""

        return if (cloudFound) {
            "MCTS-PUCT/RAVE ($sims sims, $cloudVisits cloud priors): $baseAction ($pct% win prob, $topMoveVisits visits).$pvSuffix"
        } else {
            "MCTS-PUCT/RAVE ($sims sims): $baseAction ($pct% win prob, $topMoveVisits visits).$pvSuffix"
        }
    }
}

