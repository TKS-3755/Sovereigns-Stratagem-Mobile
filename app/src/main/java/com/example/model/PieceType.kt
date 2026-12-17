package com.example.model

/**
 * Defines all 22 unique unit types across the Official 21x21 Expansion:
 * 4 Base Army Units + 17 Standard Tournament Barracks Mercenaries + 1 Shapeshifter (The Mimic / All Mighty).
 */
enum class PieceType(
    val code: Char,
    val displayName: String,
    val subtitle: String,
    val shortName: String,
    val isMercenary: Boolean,
    val aiValue: Int,
    val description: String,
    val movementRules: String,
    val abilityDescription: String,
    val strategicTip: String
) {
    // Base Army Units (4)
    SOVEREIGN(
        code = 'M',
        displayName = "Sovereign",
        subtitle = "Supreme Monarch",
        shortName = "Sov",
        isMercenary = false,
        aiValue = 20000,
        description = "The supreme ruler of your realm. Defend the Sovereign at all costs inside the 5x5 Citadel.",
        movementRules = "Moves and captures 1 square in any direction (orthogonal or diagonal).",
        abilityDescription = "Royal Sanctuary: Strictly confined inside your 5x5 Citadel (I1–M5 for White, I17–M21 for Black).",
        strategicTip = "Keep escape squares open inside your 5x5 Citadel and guard against Regicide from encroaching Inquisitors."
    ),
    SENTINEL(
        code = 'E',
        displayName = "Sentinel",
        subtitle = "Citadel Warden",
        shortName = "Snt",
        isMercenary = false,
        aiValue = 250,
        description = "Stalwart royal guardian defending the approaches to your Citadel.",
        movementRules = "Moves and captures 1 or 2 squares orthogonally or diagonally (cannot jump).",
        abilityDescription = "Loyal Warden: Strictly restricted to Home Territory (behind Frontier Rows 10–12).",
        strategicTip = "Guard flanks and block Chariot/Dragoon corridors before invaders cross the Frontier River."
    ),
    PIKEMAN(
        code = 'P',
        displayName = "Pikeman",
        subtitle = "Vanguard Footman",
        shortName = "Pik",
        isMercenary = false,
        aiValue = 100,
        description = "Disciplined vanguard infantry advancing across the 21x21 battlefield.",
        movementRules = "Moves 1 square straight forward (non-capturing) and captures 1 square diagonally forward.",
        abilityDescription = "Frontier Promotion: Reaching or crossing onto the Frontier (Rows 10–12) promotes permanently to Veteran (V).",
        strategicTip = "Maintain staggered phalanx formation and contest the Frontier River to promote early."
    ),
    VETERAN(
        code = 'V',
        displayName = "Veteran",
        subtitle = "Promoted Vanguard",
        shortName = "Vet",
        isMercenary = false,
        aiValue = 280,
        description = "Battle-hardened Pikeman forged at the Frontier River.",
        movementRules = "Moves and captures 1 square straight forward, diagonally forward, or horizontally sideways (never backward).",
        abilityDescription = "Phalanx Mastery: Lateral mobility lets Veterans sweep across files and reinforce Artillery screens.",
        strategicTip = "During Tailwind Relay, Veterans standing on the Frontier gain 1-step backward diagonal agility."
    ),

    // 17 Standard Tournament Mercenaries + 1 Special Mimic (Almighty) = 18 Mercenary Classes
    CAVALRY(
        code = 'C',
        displayName = "Cavalry",
        subtitle = "Shock Flanker",
        shortName = "Cav",
        isMercenary = true,
        aiValue = 350,
        description = "Swift mounted knights capable of leaping clean over enemy shield walls.",
        movementRules = "Standard Knight L-leap (2 squares orthogonal, then 1 perpendicular), jumping freely over units.",
        abilityDescription = "Shock Mobility: Jumps directly over phalanx lines, Frontier mines without stepping on mid-squares, and Artillery screens.",
        strategicTip = "Fork backline Sentinels and Sovereign inside the Citadel from unguarded flank outposts."
    ),
    ARTILLERY(
        code = 'A',
        displayName = "Artillery",
        subtitle = "Long-Range Siege Cannon",
        shortName = "Art",
        isMercenary = true,
        aiValue = 450,
        description = "Deadly siege bombardier inspired by Xiangqi cannon tactics.",
        movementRules = "Moves peacefully any distance orthogonally. Captures only by jumping over exactly 1 intervening screen piece.",
        abilityDescription = "Siege Volley (Screen Jump): Threatens and captures distant targets behind a friendly or enemy screen unit.",
        strategicTip = "Align friendly Pikemen or enemy Hoplites along File K or central ranks to lock down the enemy Citadel."
    ),
    CHARIOT(
        code = 'R',
        displayName = "Chariot",
        subtitle = "Heavy Line Breaker",
        shortName = "Chr",
        isMercenary = true,
        aiValue = 460,
        description = "Unstoppable armored war-wagon dominating open orthogonal avenues.",
        movementRules = "Slides any unobstructed distance horizontally or vertically like a Rook.",
        abilityDescription = "File Dominance: Exerts long-range orthogonal check and controls entire 21-square ranks.",
        strategicTip = "Open files early with Pikeman exchanges so your Chariot can patrol Rows 10–12 and pressure the enemy Citadel."
    ),
    ASSASSIN(
        code = 'K',
        displayName = "Assassin",
        subtitle = "Frontier Infiltrator",
        shortName = "Asn",
        isMercenary = true,
        aiValue = 420,
        description = "Shadow operative deploying directly behind enemy lines or along the Frontier.",
        movementRules = "Moves and captures 1 square orthogonally OR up to 2 squares diagonally (unblocked).",
        abilityDescription = "Ambush Deployment: Draft Drops ignore Citadel limits! May deploy on any empty back-rank square (Row 1/21) OR any empty Frontier square (Rows 10–12).",
        strategicTip = "Drop along Row 21 or Rows 10–12 (outside Frostlock Current and Inquisitor auras) to ambush undefended backline artillery."
    ),
    ZEALOT(
        code = 'Z',
        displayName = "Zealot",
        subtitle = "Berserker Vanguard",
        shortName = "Zlt",
        isMercenary = true,
        aiValue = 380,
        description = "Relentless shock duelist who feeds on momentum after every kill.",
        movementRules = "Moves and captures 1 square diagonally in any direction.",
        abilityDescription = "Bloodlust Chain: Upon capturing an enemy, immediately takes a bonus 1-square step (empty move or second capture).",
        strategicTip = "Aim at staggered Pikeman diagonals to claim double chain-kills in a single turn."
    ),
    RANGER(
        code = 'S',
        displayName = "Ranger",
        subtitle = "Precision Sniper",
        shortName = "Rng",
        isMercenary = true,
        aiValue = 400,
        description = "Deadeye sharpshooter eliminating key targets from afar without exposing position.",
        movementRules = "Moves and captures 1 square in any direction (orthogonal or diagonal).",
        abilityDescription = "Stationary Volley: Eliminates an enemy exactly 5 squares away orthogonally with clear line of sight, without moving.",
        strategicTip = "Park on key files 5 ranks away from the enemy Citadel to snipe defenders safely."
    ),
    HOPLITE(
        code = 'H',
        displayName = "Hoplite",
        subtitle = "Phalanx Tower Guard",
        shortName = "Hop",
        isMercenary = true,
        aiValue = 340,
        description = "Armored shieldbearer anchoring the front lines against direct assaults.",
        movementRules = "Moves and captures 1 square straight forward or 1 square horizontally sideways.",
        abilityDescription = "Frontal Shield Wall: Immune to captures originating directly from the square in front of it along its file (unless condemned by an Inquisitor).",
        strategicTip = "Plant Hoplites in front of enemy Chariots and Dragoons to shut down vertical highways."
    ),
    MYSTIC(
        code = 'B',
        displayName = "Mystic",
        subtitle = "Arcane Projection Mage",
        shortName = "Mys",
        isMercenary = true,
        aiValue = 400,
        description = "Astral channeler weaving across sweeping 21x21 diagonals.",
        movementRules = "Slides any unobstructed distance diagonally.",
        abilityDescription = "Chrono-Swap Resonance: Whenever an Illusionist swaps with a Mystic, the Mystic immediately earns a free bonus turn!",
        strategicTip = "Pair Mystic with Illusionist to slingshot an unstoppable two-step diagonal assault into the Citadel."
    ),
    ILLUSIONIST(
        code = 'I',
        displayName = "Illusionist",
        subtitle = "Spatial Trickster",
        shortName = "Ils",
        isMercenary = true,
        aiValue = 390,
        description = "Master of battlefield misdirection who rearranges allied forces instantaneously.",
        movementRules = "Pure Transposition: Swaps positions with any eligible friendly piece anywhere on the board (respecting Sentinel/Sovereign zone limits).",
        abilityDescription = "Phase Swap & Smoke Veil: Swapping shrouds the Illusionist's new square in smoke immunity until the opponent's next turn ends.",
        strategicTip = "Swap your Sovereign deeper inside the 5x5 Citadel to safety, or warp a Heavy piece straight onto the Frontier."
    ),
    FALCONER(
        code = 'T',
        displayName = "Falconer",
        subtitle = "Avian Scout & Royal Threat",
        shortName = "Flc",
        isMercenary = true,
        aiValue = 320,
        description = "High-altitude spotter whose falcons bypass obstacles to rattle enemy royalty.",
        movementRules = "Leaps strictly to the 3rd square orthogonally or diagonally (empty squares only), jumping over any pieces.",
        abilityDescription = "Scouting Siege: Cannot capture units directly, yet exerts Check and covers Sovereign escape squares (cannot deliver solitary checkmate).",
        strategicTip = "Combine Falconer checks with Artillery or Chariot pressure to trap the enemy Sovereign inside its 5x5 Citadel."
    ),
    INQUISITOR(
        code = 'Q',
        displayName = "Inquisitor",
        subtitle = "The Silencer & Disrupter",
        shortName = "Inq",
        isMercenary = true,
        aiValue = 440,
        description = "Zealous magistrate wielding an anti-magic aura of absolute silence.",
        movementRules = "Moves and captures 1 square in any direction. Enters a mandatory 1-turn movement cooldown after each move.",
        abilityDescription = "Condemnation & Regicide: Condemns adjacent allies and foes for 1 turn, blocks Draft Drops & Mines in 3x3, suppresses passives, and delivers Regicide if adjacent to a Citadel Sovereign (unless Sovereign can capture it).",
        strategicTip = "Escort the Inquisitor with a long-range Chariot or Ranger so its adjacent check on the enemy Sovereign triggers instant Regicide."
    ),
    GOLEM(
        code = 'G',
        displayName = "Golem",
        subtitle = "Stone Bulwark Juggernaut",
        shortName = "Gol",
        isMercenary = true,
        aiValue = 420,
        description = "Colossal monolith that shoves enemy lines aside or crushes them against obstacles.",
        movementRules = "Moves peacefully 1 square orthogonally. Against an adjacent enemy, triggers Siege Slam.",
        abilityDescription = "Siege Slam: Pushes non-Sovereign enemies 1 square away; crushes & captures if blocked by a board edge or another piece (Commander Brace Aura blocks push/crush).",
        strategicTip = "Drive enemy defenders into their own Citadel walls or onto hidden/visible Frontier mines!"
    ),
    DERVISH(
        code = 'W',
        displayName = "Dervish",
        subtitle = "Spinning Blade Master",
        shortName = "Drv",
        isMercenary = true,
        aiValue = 410,
        description = "Whirlwind duelist specializing in clearing massed vanguard formations.",
        movementRules = "Leaps exactly 2 squares orthogonally onto an empty square, ignoring intervening units.",
        abilityDescription = "Whirlwind Cleave: Upon landing, instantly slays all adjacent enemy Pikemen and Veterans (suppressed if landing next to an Inquisitor).",
        strategicTip = "With 21 Pikemen per side, Dervish cleaves slice through staggered double-row phalanxes effortlessly."
    ),
    NECROMANCER(
        code = 'N',
        displayName = "Necromancer",
        subtitle = "Dark Void Summoner",
        shortName = "Ncr",
        isMercenary = true,
        aiValue = 410,
        description = "Binder of fallen infantry who replenishes exhausted vanguard ranks.",
        movementRules = "Moves and captures 1 to 3 squares diagonally along an unblocked path.",
        abilityDescription = "Raise Vanguard: Stationary dark ritual reviving a captured friendly Pikeman onto an adjacent empty square (up to 21 Pikemen on board).",
        strategicTip = "Maintain an endless wave of Pikemen screens for your Artillery and contest Golden Tide promotions."
    ),
    DRAGOON(
        code = 'D',
        displayName = "Dragoon",
        subtitle = "Heavy Piercing Lancer",
        shortName = "Drg",
        isMercenary = true,
        aiValue = 480,
        description = "Armored lance-charger capable of skewering entire columns in a single charge.",
        movementRules = "Charges strictly 3 squares orthogonally onto an empty landing square (cannot jump friendly pieces).",
        abilityDescription = "Line-Charge Impale: Any 1 or 2 enemies standing along squares 1 and 2 of the charge path are pierced and captured simultaneously.",
        strategicTip = "Line up double-captures against the staggered Pikeman rows on Rows 2–3 and 19–20."
    ),
    SAPPER(
        code = 'X',
        displayName = "Sapper",
        subtitle = "Demolition Engineer",
        shortName = "Sap",
        isMercenary = true,
        aiValue = 410,
        description = "Battlefield engineer rigging lethal tactical mines and clearing fortified enemy vanguard.",
        movementRules = "Moves and captures 1 square in any direction (orthogonal or diagonal).",
        abilityDescription = "Minefield & Shrapnel: Plants visible mines on adjacent empty non-Citadel squares outside Inquisitor auras (max 2 active/faction). Enemies landing/pushed onto a mine are captured immediately; enemy Sappers safely defuse mines. Can also stationary-detonate a friendly mine to eliminate adjacent enemy Pikemen & Veterans (unless Braced by Commander).",
        strategicTip = "Anchor River chokes in Rows 10–12 with mines to punish Dragoon/Cavalry surges, then detonate near staggered Pikeman waves."
    ),
    COMMANDER(
        code = 'O',
        displayName = "Commander",
        subtitle = "Tactical Marshal",
        shortName = "Cmd",
        isMercenary = true,
        aiValue = 430,
        description = "Field strategist stabilizing allies against River hazards and issuing precision tactical orders.",
        movementRules = "Moves and captures 1 square orthogonally OR 1 to 2 squares diagonally (unblocked).",
        abilityDescription = "3x3 Brace Aura & Command Step: Projects a 3x3 aura shielding nearby allies (and self) from Frontier Nerf Tides, Golem Slam, and Sapper Shrapnel. Stationary Command Step shifts any non-condemned ally within 2 squares by 1 empty step.",
        strategicTip = "Escort key units through Quicksand Mire and Frostlock Current inside your Brace Aura, or Command-Step a Pikeman into sudden promotion!"
    ),
    ALMIGHTY(
        code = 'U',
        displayName = "The Mimic",
        subtitle = "Adaptive Shapeshifter",
        shortName = "Mim",
        isMercenary = true,
        aiValue = 500,
        description = "Enigmatic protean warrior mirroring the combat arts of allied and rival mercenaries.",
        movementRules = "Base: 1 square orthogonally (cannot capture or check Sovereign). Transformed: Executes the mimicked unit's exact movement & skills.",
        abilityDescription = "Shapeshift: Tournament Mode transforms into any non-Assassin mercenary in this match's 4-class Barracks (2-turn stationary cooldown). Household Mode (All Mighty) copies nearly any unit (1-turn cooldown).",
        strategicTip = "Morph into Commander or Sapper on demand to adapt your army's synergy mid-match."
    );

    val unitName: String get() = displayName

    companion object {
        fun getAllBaseTypes(): List<PieceType> =
            listOf(SOVEREIGN, SENTINEL, PIKEMAN, VETERAN)

        /**
         * All 18 Mercenary classes (17 standard tournament units + The Mimic).
         */
        fun getAllMercenaries(): List<PieceType> =
            entries.filter { it.isMercenary }

        /**
         * 17 Standard Tournament Mercenary classes (excluding The Mimic unless drawn).
         */
        fun getStandardMercenaries(): List<PieceType> =
            entries.filter { it.isMercenary && it != ALMIGHTY }

        fun getRandomMercenaries(count: Int = Coordinate.BARRACKS_CLASS_COUNT, includeMimic: Boolean = true): List<PieceType> {
            val pool = if (includeMimic) getAllMercenaries() else getStandardMercenaries()
            return pool.shuffled().take(count)
        }

        fun fromCode(code: Char, isMerc: Boolean? = null): PieceType? {
            if (code == 'K') {
                return ASSASSIN
            }
            if (code == 'M') {
                return if (isMerc == true) ALMIGHTY else SOVEREIGN
            }
            return entries.find { it.code == code }
        }
    }
}
