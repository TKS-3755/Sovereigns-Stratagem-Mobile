package com.example.model

enum class PieceType(
    val code: Char,
    val unitName: String,
    val subtitle: String,
    val isMercenary: Boolean,
    val description: String,
    val movementRules: String,
    val abilityDescription: String,
    val strategicTip: String,
    val aiValue: Int
) {
    // Base Units (Always in Play)
    SOVEREIGN(
        code = 'L',
        unitName = "Sovereign",
        subtitle = "The Monarch (Lord)",
        isMercenary = false,
        description = "The supreme leader of the realm. Its loss spells instant defeat.",
        movementRules = "Moves 1 square in any direction (orthogonal or diagonal). Must never leave the 3x3 Citadel.",
        abilityDescription = "Royal Decree: Cannot step outside the Citadel. All threats must be neutralized immediately.",
        strategicTip = "Keep guard sentinels close and draft protectors adjacent to your Sovereign when breached.",
        aiValue = 10000
    ),
    SENTINEL(
        code = 'P',
        unitName = "Sentinel",
        subtitle = "The Homeland Guard (Protector)",
        isMercenary = false,
        description = "Sworn defenders dedicated to homeland preservation.",
        movementRules = "Moves 1 to 2 squares diagonally and orthogonally. Jumps over intervening pieces.",
        abilityDescription = "Oath of Defense: Sworn to homeland defense; may never step onto the Frontier (Row 6) or cross into enemy territory.",
        strategicTip = "Excellent early-game jumping guards to interdict rushing flankers within home territory.",
        aiValue = 350
    ),
    PIKEMAN(
        code = 'F',
        unitName = "Pikeman",
        subtitle = "The Vanguard (Foot Soldier)",
        isMercenary = false,
        description = "Disciplined foot soldiers forming the core battle line.",
        movementRules = "Moves 1 square straight forward. Captures 1 square diagonally forward.",
        abilityDescription = "Spatial Buff: Promotes to Veteran upon actively stepping onto the Frontier (Row 6) or beyond.",
        strategicTip = "Advance steadily to gain Veteran status and unlock versatile horizontal combat options.",
        aiValue = 100
    ),
    VETERAN(
        code = 'V',
        unitName = "Veteran",
        subtitle = "Hardened Vanguard",
        isMercenary = false,
        description = "A promoted Pikeman that has crossed the Frontier.",
        movementRules = "Moves and captures 1 square forward, 1 square diagonally forward, and 1 square horizontally left or right. At the final row, moves horizontally.",
        abilityDescription = "Frontier Mastery: Gained lateral movement and capture ability.",
        strategicTip = "Use lateral sweeps in enemy ranks to control multiple files and pin defenders.",
        aiValue = 220
    ),

    // 15 Tournament Mercenaries (Shared Draft Pool) + 1 Special Mimic (Almighty)
    CAVALRY(
        code = 'C',
        unitName = "Cavalry",
        subtitle = "Flanker",
        isMercenary = true,
        description = "High-mobility shock horsemen able to leap over obstacles.",
        movementRules = "Moves in an 'L' shape (2 squares orthogonally, then 1 square to the side). Jumps over all intervening pieces.",
        abilityDescription = "Leap: Can hop past dense formations to strike critical backline targets.",
        strategicTip = "Ideal for infiltrating the enemy Citadel or executing unexpected forks.",
        aiValue = 380
    ),
    ARTILLERY(
        code = 'A',
        unitName = "Artillery",
        subtitle = "Siege Weapon",
        isMercenary = true,
        description = "Long-range siege engine that fires projectile bombardment over screens.",
        movementRules = "Moves orthogonally any number of empty squares without jumping.",
        abilityDescription = "Siege Volley: Captures along orthogonal lines by jumping over exactly ONE piece (friend or foe Screen) to strike the enemy.",
        strategicTip = "Position screens carefully to threaten enemy pieces through your own defensive lines.",
        aiValue = 420
    ),
    CHARIOT(
        code = 'R',
        unitName = "Chariot",
        subtitle = "Line Breaker (Rook-like)",
        isMercenary = true,
        description = "Swift war carriage that dominates open ranks and files.",
        movementRules = "Moves orthogonally any number of empty squares. Standard capture by replacement. Cannot jump.",
        abilityDescription = "Rapid Assault: Unrivaled orthogonal board control across open files.",
        strategicTip = "Clear files with Pikemen to allow Chariots to dominate the board.",
        aiValue = 500
    ),
    ASSASSIN(
        code = 'K',
        unitName = "Assassin",
        subtitle = "Infiltrator (Killer)",
        isMercenary = true,
        description = "Deadly shadow operative specializing in forward deployment.",
        movementRules = "Moves and captures exactly 1 square orthogonally or 2 squares diagonally (requires clear diagonal path).",
        abilityDescription = "Frontier Infiltration: When recruited via Call to Arms, may drop directly onto any empty square in the Frontier (Row 6).",
        strategicTip = "Drop immediately on the River to pressure the enemy center or strike diagonally 2 squares away.",
        aiValue = 390
    ),
    ZEALOT(
        code = 'Z',
        unitName = "Zealot",
        subtitle = "Berserker",
        isMercenary = true,
        description = "Fanatical warrior fueled by battle fury.",
        movementRules = "Moves and captures exactly 1 square diagonally.",
        abilityDescription = "Bloodlust: Upon executing a capture, may immediately move 1 additional square in any direction (orthogonal or diagonal) into an empty square (suppressed if landing adjacent to an Inquisitor).",
        strategicTip = "Strike an exposed unit and instantly retreat to safety or push deeper into the breach.",
        aiValue = 370
    ),
    RANGER(
        code = 'S',
        unitName = "Ranger",
        subtitle = "Sniper",
        isMercenary = true,
        description = "Deadly archer capable of picking off targets from afar.",
        movementRules = "Moves 1 square in any direction. Standard capture on 1-square step.",
        abilityDescription = "Volley: May capture an enemy piece exactly 5 squares away orthogonally without moving (requires clear line of sight).",
        strategicTip = "Establish long 5-square orthogonal sightlines across the plains to snipe high-value targets without moving.",
        aiValue = 410
    ),
    HOPLITE(
        code = 'H',
        unitName = "Hoplite",
        subtitle = "Phalanx",
        isMercenary = true,
        description = "Heavily armored warrior with an impenetrable frontal tower shield.",
        movementRules = "Moves and captures 1 square straight forward or 1 square horizontally.",
        abilityDescription = "Shield Wall: Immune to captures directly from the front. Must be attacked from sides, diagonals, or behind.",
        strategicTip = "Advance as an unstoppable mobile fortress against enemy forward chargers.",
        aiValue = 390
    ),
    MYSTIC(
        code = 'B',
        unitName = "Mystic",
        subtitle = "Bishop-like Mage",
        isMercenary = true,
        description = "Arcane scholar wielding long-range diagonal energy.",
        movementRules = "Moves diagonally any number of empty squares. Cannot jump. Standard capture.",
        abilityDescription = "Arcane Projection: Dominates diagonals across the entire board. Gains an immediate bonus move if swapped by an Illusionist.",
        strategicTip = "Pair with an Illusionist to teleport onto new diagonals and strike immediately with a bonus move.",
        aiValue = 460
    ),
    ILLUSIONIST(
        code = 'I',
        unitName = "Illusionist",
        subtitle = "Trickster",
        isMercenary = true,
        description = "Master of spatial deception and reality manipulation.",
        movementRules = "Cannot move normally. Must swap places with a friendly piece within a 5x5 zone. Cannot capture or threaten the enemy Sovereign.",
        abilityDescription = "Transposition: Swaps places with any friendly piece in a 5x5 zone (neither in enemy Citadel). Cannot swap with Sentinels, Chariots, Inquisitors, base-form Mimic, or pieces adjacent to an Inquisitor. Can swap with Sovereign only if Illusionist is inside its Citadel. Mystics gain a bonus move on swap.",
        strategicTip = "Teleport strong attackers forward or swap with a Mystic to trigger an immediate diagonal strike.",
        aiValue = 440
    ),
    FALCONER(
        code = 'T',
        unitName = "Falconer",
        subtitle = "Scout (Traveler)",
        isMercenary = true,
        description = "Precision avian scout that leaps across fixed distances to threaten royalty.",
        movementRules = "Moves exactly 3 squares in a straight orthogonal or diagonal line. Jumps over all intervening pieces. Cannot capture.",
        abilityDescription = "Apex Leap: Jumps 3 squares orthogonally or diagonally. Cannot capture pieces, but threatens (delivers Check and covers escape squares for) the enemy Sovereign.",
        strategicTip = "Leap past dense defensive walls to lock down enemy Sovereign escape squares and deliver Check.",
        aiValue = 340
    ),
    INQUISITOR(
        code = 'Q',
        unitName = "Inquisitor",
        subtitle = "The Silencer",
        isMercenary = true,
        description = "Zealous judge whose aura silences enemy magic and movement.",
        movementRules = "Moves 1 square in any direction (orthogonal or diagonal). Cannot move on its next turn after moving once.",
        abilityDescription = "Step of Condemnation: All pieces (friend or foe, including the Sovereign) adjacent to an Inquisitor lose abilities and cannot move for 1 full turn. Neither player can drop units or use Illusionist swaps adjacent to an Inquisitor.",
        strategicTip = "Step adjacent to key defenders or the enemy Sovereign to paralyze them and seal nearby drops.",
        aiValue = 450
    ),
    GOLEM(
        code = 'G',
        unitName = "Golem",
        subtitle = "The Bulwark",
        isMercenary = true,
        description = "Enormous stone juggernaut that shoves adversaries backward.",
        movementRules = "Moves 1 square orthogonally.",
        abilityDescription = "Push: Moves into an enemy square to shove that enemy 1 square backward. If blocked by another piece or edge, crushes and captures it.",
        strategicTip = "Push enemy units off key defensive squares or crush them against their own Citadel walls.",
        aiValue = 430
    ),
    DERVISH(
        code = 'W',
        unitName = "Dervish",
        subtitle = "Whirlwind",
        isMercenary = true,
        description = "Spinning blade-master who decimates light infantry formations.",
        movementRules = "Moves exactly 2 squares horizontally or vertically (jumps to empty square). Cannot capture during move.",
        abilityDescription = "Cleave: Upon landing, instantly captures all adjacent enemy Pikemen and Veterans (Elite Mercenaries and Sovereigns are immune).",
        strategicTip = "Drop or leap into the middle of advancing pawn chains to wipe out multiple units at once.",
        aiValue = 430
    ),
    NECROMANCER(
        code = 'N',
        unitName = "Necromancer",
        subtitle = "Reaper",
        isMercenary = true,
        description = "Dark summoner able to revive fallen vanguard soldiers from the void.",
        movementRules = "Moves and captures 3 squares diagonally (requires clear diagonal path).",
        abilityDescription = "Raise Vanguard: As a maneuver without moving, revives a permanently captured friendly Pikeman onto any adjacent empty square (max 6 on board).",
        strategicTip = "Sustain endless frontline reinforcements without spending valuable Draft Seals.",
        aiValue = 440
    ),
    DRAGOON(
        code = 'D',
        unitName = "Dragoon",
        subtitle = "The Lancer",
        isMercenary = true,
        description = "Armored heavy lancer charging through enemy ranks.",
        movementRules = "Moves exactly 3 squares in a straight orthogonal line without jumping.",
        abilityDescription = "Impale: Charges 3 squares orthogonally through 1 or 2 enemy pieces, capturing them and landing on the empty 3rd square behind them. Cannot capture if the 3rd square is occupied.",
        strategicTip = "Line up skewers with a clear 3rd square behind enemy defenders to pierce and crack open fortified lines.",
        aiValue = 470
    ),
    ALMIGHTY(
        code = 'M',
        unitName = "The Mimic",
        subtitle = "All Mighty (Shapeshifter)",
        isMercenary = true,
        description = "Enigmatic shapeshifter capable of assuming other mercenary forms.",
        movementRules = "Base: 1 square orthogonally (cannot threaten enemy Sovereign or transpose with Illusionist). Takes movement and abilities of transformed unit.",
        abilityDescription = "Mimic (Tournament): Transforms into any mercenary in the Barracks pool (except Assassin), remaining stationary for 2 turns (reverting has no penalty). All Mighty (Household): Transforms into any non-banned unit (1-turn stationary).",
        strategicTip = "Adapt dynamically to counters and defensive breaches by shapeshifting into the right Barracks unit.",
        aiValue = 500
    );

    val displayName: String get() = unitName

    companion object {
        val OFFICIAL_MERCENARIES: List<PieceType> = entries.filter { it.isMercenary }
        val ALL_MERCENARIES: List<PieceType> = entries.filter { it.isMercenary }

        fun fromCode(code: Char): PieceType? = entries.find { it.code.uppercaseChar() == code.uppercaseChar() }

        fun getRandomMercenaries(count: Int = 3, allowBannedMimic: Boolean = true): List<PieceType> {
            val pool = if (allowBannedMimic) ALL_MERCENARIES else OFFICIAL_MERCENARIES.filter { it != ALMIGHTY }
            return pool.shuffled().take(count)
        }
    }
}
