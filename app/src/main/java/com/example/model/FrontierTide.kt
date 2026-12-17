package com.example.model

/**
 * Deterministic, zero-RNG tactical cycles across the 3-row center Frontier (Rows 10–12).
 *
 * Schedule:
 * - Plies 0–29: Calm Opening (standard River rules)
 * - Ply 30+: Infinite 100-ply cycle of 20-ply phases:
 *   Buff A (Tailwind Relay) -> Nerf A (Quicksand Mire) -> Buff B (Golden Tide)
 *   -> Nerf B (Frostlock Current) -> 20-Ply Calm Break -> repeats.
 */
enum class FrontierTidePhase(
    val displayName: String,
    val shortLabel: String,
    val isBuff: Boolean,
    val isNerf: Boolean,
    val effectSummary: String
) {
    CALM_OPENING(
        displayName = "Calm Opening",
        shortLabel = "Calm (0–29)",
        isBuff = false,
        isNerf = false,
        effectSummary = "Opening maneuvers across Rows 10–12 proceed under standard River rules until Ply 30."
    ),
    BUFF_A_TAILWIND(
        displayName = "Tailwind Relay",
        shortLabel = "Buff A: Tailwind",
        isBuff = true,
        isNerf = false,
        effectSummary = "Having a non-condemned friendly piece on the River enables Draft Drops onto adjacent empty River squares. Veterans on the River gain 1-step backward diagonal steps."
    ),
    NERF_A_MIRE(
        displayName = "Quicksand Mire",
        shortLabel = "Nerf A: Mire",
        isBuff = false,
        isNerf = true,
        effectSummary = "Unbraced units starting on the River are capped to max 1-step movement and cannot fire Ranger Volley or Artillery shots from the River."
    ),
    BUFF_B_GOLDEN_TIDE(
        displayName = "Golden Tide",
        shortLabel = "Buff B: Gold Tide",
        isBuff = true,
        isNerf = false,
        effectSummary = "Unpromoted Pikemen on the River fight with Veteran horizontal steps. The first River capture or promotion per faction in this phase awards +1 Draft Seal (max 8)."
    ),
    NERF_B_FROSTLOCK(
        displayName = "Frostlock Current",
        shortLabel = "Nerf B: Frostlock",
        isBuff = false,
        isNerf = true,
        effectSummary = "Unbraced units on the River have active special abilities suppressed, and no Draft Drops (including Assassin) may land on the River."
    ),
    CALM_BREAK(
        displayName = "Calm Ebbing Break",
        shortLabel = "Calm Break",
        isBuff = false,
        isNerf = false,
        effectSummary = "A 20-ply neutral interval before Tailwind Relay restarts the next 100-ply River cycle."
    )
}

data class FrontierTideStatus(
    val enabled: Boolean,
    val phase: FrontierTidePhase,
    val ply: Int,
    val cycleIndex: Int,
    val pliesRemainingInPhase: Int,
    val nextPhase: FrontierTidePhase,
    val nextTransitionPly: Int
) {
    val cycleKey: String
        get() = "${phase.name}:$cycleIndex"
}

object FrontierTideEngine {
    const val OPENING_END_PLY = 30
    const val PHASE_LENGTH = 20
    const val CYCLE_LENGTH = 100

    fun evaluate(ply: Int, enabled: Boolean): FrontierTideStatus {
        val safePly = ply.coerceAtLeast(0)
        if (!enabled) {
            return FrontierTideStatus(
                enabled = false,
                phase = FrontierTidePhase.CALM_OPENING,
                ply = safePly,
                cycleIndex = 0,
                pliesRemainingInPhase = 0,
                nextPhase = FrontierTidePhase.CALM_OPENING,
                nextTransitionPly = 0
            )
        }
        if (safePly < OPENING_END_PLY) {
            val remaining = OPENING_END_PLY - safePly
            return FrontierTideStatus(
                enabled = true,
                phase = FrontierTidePhase.CALM_OPENING,
                ply = safePly,
                cycleIndex = 0,
                pliesRemainingInPhase = remaining,
                nextPhase = FrontierTidePhase.BUFF_A_TAILWIND,
                nextTransitionPly = OPENING_END_PLY
            )
        }

        val elapsed = safePly - OPENING_END_PLY
        val cycleIndex = elapsed / CYCLE_LENGTH
        val offset = elapsed % CYCLE_LENGTH

        return when (offset) {
            in 0..19 -> FrontierTideStatus(
                enabled = true,
                phase = FrontierTidePhase.BUFF_A_TAILWIND,
                ply = safePly,
                cycleIndex = cycleIndex,
                pliesRemainingInPhase = 20 - offset,
                nextPhase = FrontierTidePhase.NERF_A_MIRE,
                nextTransitionPly = safePly + (20 - offset)
            )
            in 20..39 -> FrontierTideStatus(
                enabled = true,
                phase = FrontierTidePhase.NERF_A_MIRE,
                ply = safePly,
                cycleIndex = cycleIndex,
                pliesRemainingInPhase = 40 - offset,
                nextPhase = FrontierTidePhase.BUFF_B_GOLDEN_TIDE,
                nextTransitionPly = safePly + (40 - offset)
            )
            in 40..59 -> FrontierTideStatus(
                enabled = true,
                phase = FrontierTidePhase.BUFF_B_GOLDEN_TIDE,
                ply = safePly,
                cycleIndex = cycleIndex,
                pliesRemainingInPhase = 60 - offset,
                nextPhase = FrontierTidePhase.NERF_B_FROSTLOCK,
                nextTransitionPly = safePly + (60 - offset)
            )
            in 60..79 -> FrontierTideStatus(
                enabled = true,
                phase = FrontierTidePhase.NERF_B_FROSTLOCK,
                ply = safePly,
                cycleIndex = cycleIndex,
                pliesRemainingInPhase = 80 - offset,
                nextPhase = FrontierTidePhase.CALM_BREAK,
                nextTransitionPly = safePly + (80 - offset)
            )
            else -> FrontierTideStatus(
                enabled = true,
                phase = FrontierTidePhase.CALM_BREAK,
                ply = safePly,
                cycleIndex = cycleIndex,
                pliesRemainingInPhase = 100 - offset,
                nextPhase = FrontierTidePhase.BUFF_A_TAILWIND,
                nextTransitionPly = safePly + (100 - offset)
            )
        }
    }

    fun cyclePhases(): List<FrontierTidePhase> = listOf(
        FrontierTidePhase.BUFF_A_TAILWIND,
        FrontierTidePhase.NERF_A_MIRE,
        FrontierTidePhase.BUFF_B_GOLDEN_TIDE,
        FrontierTidePhase.NERF_B_FROSTLOCK,
        FrontierTidePhase.CALM_BREAK
    )
}

/**
 * Visible tactical mine planted by a Sapper (max 2 active per faction).
 */
data class FrontierMine(
    val coord: Coordinate,
    val faction: Faction
)
