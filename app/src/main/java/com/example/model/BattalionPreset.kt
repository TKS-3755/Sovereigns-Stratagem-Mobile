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
        subtitle = "Cavalry • Artillery • Ranger",
        description = "Balanced official tournament configuration combining jumping flanking, long-range siege screen volleys, and fixed sniper pressure.",
        mercenaryTypes = listOf(PieceType.CAVALRY, PieceType.ARTILLERY, PieceType.RANGER),
        iconEmoji = "⚔️"
    ),
    VANGUARD_SHOCK(
        title = "Vanguard Shock",
        subtitle = "Cavalry • Falconer • Zealot",
        description = "High-velocity mobility and combo assault. Falconers leap 3 squares, Cavalry jumps flanks, and Zealots execute bonus combo steps on kill.",
        mercenaryTypes = listOf(PieceType.CAVALRY, PieceType.FALCONER, PieceType.ZEALOT),
        iconEmoji = "⚡"
    ),
    IRON_PHALANX(
        title = "Iron Phalanx & Siege",
        subtitle = "Artillery • Golem • Hoplite",
        description = "Heavy defensive bastion. Hoplites are immune to frontal attacks, Golems shove enemies back or crush them against walls, and Artillery bombards from safety.",
        mercenaryTypes = listOf(PieceType.ARTILLERY, PieceType.GOLEM, PieceType.HOPLITE),
        iconEmoji = "🛡️"
    ),
    ARCANE_DOMINION(
        title = "Arcane Dominion",
        subtitle = "Mystic • Illusionist • Necromancer",
        description = "Magical mastery and board manipulation. Mystics sweep diagonals, Illusionists swap friendly units across 5x5 zones, and Necromancers revive fallen vanguards.",
        mercenaryTypes = listOf(PieceType.MYSTIC, PieceType.ILLUSIONIST, PieceType.NECROMANCER),
        iconEmoji = "🔮"
    ),
    INQUISITION_CONTROL(
        title = "Holy Inquisition",
        subtitle = "Inquisitor • Dragoon • Assassin",
        description = "Territory lockdown and devastating line skewers. Inquisitors silence adjacent enemies, Dragoons impale double units in line, and Assassins infiltrate the Frontier.",
        mercenaryTypes = listOf(PieceType.INQUISITOR, PieceType.DRAGOON, PieceType.ASSASSIN),
        iconEmoji = "⚖️"
    ),
    TEMPEST_SKIRMISH(
        title = "Tempest Skirmishers",
        subtitle = "Dervish • Chariot • Ranger",
        description = "Rook-style orthogonal dominance combined with Dervish pawn-cleaving whirlwinds and Ranger standoff archery.",
        mercenaryTypes = listOf(PieceType.DERVISH, PieceType.CHARIOT, PieceType.RANGER),
        iconEmoji = "🌪️"
    ),
    SHAPESHIFTER_CHAOS(
        title = "Shapeshifter Chaos",
        subtitle = "All Mighty • Inquisitor • Zealot",
        description = "Unpredictable battle line featuring the legendary All Mighty mimic capable of copying any mercenary role, backed by silencers and berserkers.",
        mercenaryTypes = listOf(PieceType.ALMIGHTY, PieceType.INQUISITOR, PieceType.ZEALOT),
        iconEmoji = "👑"
    ),
    RANDOM_DRAFT(
        title = "Random Draft Pool",
        subtitle = "Dynamic 3 Mercenaries",
        description = "Randomly selects 3 mercenaries from the 15+ official tournament roster at match launch for fresh strategic improvisations every game.",
        mercenaryTypes = emptyList(),
        iconEmoji = "🎲"
    ),
    CUSTOM_LOADOUT(
        title = "Custom Roster",
        subtitle = "Pick Any 3 Mercenaries",
        description = "Freely customize your own 3-mercenary squad from the complete roster of 16 Sovereign units.",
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
