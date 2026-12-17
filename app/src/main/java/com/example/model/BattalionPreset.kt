package com.example.model

enum class BattalionPreset(
    val title: String,
    val subtitle: String,
    val description: String,
    val mercenaryTypes: List<PieceType>,
    val iconEmoji: String
) {
    STANDARD_TOURNAMENT(
        title = "Tournament Standard",
        subtitle = "Cavalry • Artillery • Ranger • Commander",
        description = "Balanced official 21x21 configuration combining jumping flanking, long-range siege screen volleys, sniper pressure, and Commander Brace Aura.",
        mercenaryTypes = listOf(PieceType.CAVALRY, PieceType.ARTILLERY, PieceType.RANGER, PieceType.COMMANDER),
        iconEmoji = "⚔️"
    ),
    FIELD_ENGINEERS(
        title = "Field Engineers",
        subtitle = "Sapper • Golem • Artillery • Dervish",
        description = "Demolition & fortification squadron. Sapper mines control the 3-row River, Golems shove foes into blasts, and Dervishes cleave vanguard waves.",
        mercenaryTypes = listOf(PieceType.SAPPER, PieceType.GOLEM, PieceType.ARTILLERY, PieceType.DERVISH),
        iconEmoji = "💣"
    ),
    VANGUARD_COMMAND(
        title = "Vanguard Command",
        subtitle = "Commander • Hoplite • Ranger • Zealot",
        description = "Resilient River phalanx anchored by Commander's 3x3 Brace Aura, shielding allies from Nerf Tides while guiding Zealots and Pikemen.",
        mercenaryTypes = listOf(PieceType.COMMANDER, PieceType.HOPLITE, PieceType.RANGER, PieceType.ZEALOT),
        iconEmoji = "🚩"
    ),
    VANGUARD_SHOCK(
        title = "Vanguard Shock",
        subtitle = "Cavalry • Falconer • Zealot • Dragoon",
        description = "High-velocity mobility and combo assault. Falconers leap 3 squares, Cavalry jumps flanks, Dragoons impale lines, and Zealots chain captures.",
        mercenaryTypes = listOf(PieceType.CAVALRY, PieceType.FALCONER, PieceType.ZEALOT, PieceType.DRAGOON),
        iconEmoji = "⚡"
    ),
    IRON_PHALANX(
        title = "Iron Phalanx & Siege",
        subtitle = "Artillery • Golem • Hoplite • Sapper",
        description = "Heavy defensive bastion. Hoplites deflect frontal hits, Golems shove foes into Sapper mines or walls, and Artillery bombards from behind.",
        mercenaryTypes = listOf(PieceType.ARTILLERY, PieceType.GOLEM, PieceType.HOPLITE, PieceType.SAPPER),
        iconEmoji = "🛡️"
    ),
    ARCANE_DOMINION(
        title = "Arcane Dominion",
        subtitle = "Mystic • Illusionist • Necromancer • Commander",
        description = "Magical mastery and board manipulation. Mystics sweep diagonals, Illusionists transpose allies, Necromancers revive vanguards, and Commanders stabilize.",
        mercenaryTypes = listOf(PieceType.MYSTIC, PieceType.ILLUSIONIST, PieceType.NECROMANCER, PieceType.COMMANDER),
        iconEmoji = "🔮"
    ),
    INQUISITION_CONTROL(
        title = "Holy Inquisition",
        subtitle = "Inquisitor • Dragoon • Assassin • Sapper",
        description = "Territory lockdown and lethal zone denial. Inquisitors silence adjacent units, Sappers trap chokes, Dragoons skewer lines, and Assassins ambush.",
        mercenaryTypes = listOf(PieceType.INQUISITOR, PieceType.DRAGOON, PieceType.ASSASSIN, PieceType.SAPPER),
        iconEmoji = "⚖️"
    ),
    TEMPEST_SKIRMISH(
        title = "Tempest Skirmishers",
        subtitle = "Dervish • Chariot • Ranger • Zealot",
        description = "Rook-style orthogonal dominance combined with Dervish pawn-cleaving whirlwinds, Zealot bloodlust, and Ranger standoff archery.",
        mercenaryTypes = listOf(PieceType.DERVISH, PieceType.CHARIOT, PieceType.RANGER, PieceType.ZEALOT),
        iconEmoji = "🌪️"
    ),
    SHAPESHIFTER_CHAOS(
        title = "Shapeshifter Chaos",
        subtitle = "The Mimic • Inquisitor • Zealot • Commander",
        description = "Unpredictable battle line featuring The Mimic capable of copying Barracks roles, backed by silencers, berserkers, and tactical commands.",
        mercenaryTypes = listOf(PieceType.ALMIGHTY, PieceType.INQUISITOR, PieceType.ZEALOT, PieceType.COMMANDER),
        iconEmoji = "👑"
    ),
    RANDOM_DRAFT(
        title = "Random Draft Pool",
        subtitle = "Dynamic 4 Mercenaries",
        description = "Randomly selects 4 mercenaries from the 17+1 official tournament roster at match launch for fresh strategic improvisations every game.",
        mercenaryTypes = emptyList(),
        iconEmoji = "🎲"
    ),
    CUSTOM_LOADOUT(
        title = "Custom Roster",
        subtitle = "Pick Any 4 Mercenaries",
        description = "Freely customize your own 4-mercenary squad from the complete roster of 22 Sovereign units.",
        mercenaryTypes = emptyList(),
        iconEmoji = "🛠️"
    );

    companion object {
        fun findMatchingPreset(mercenaries: List<PieceType>): BattalionPreset {
            val set = mercenaries.toSet()
            return entries.firstOrNull { it.mercenaryTypes.isNotEmpty() && it.mercenaryTypes.toSet() == set }
                ?: CUSTOM_LOADOUT
        }
    }
}
