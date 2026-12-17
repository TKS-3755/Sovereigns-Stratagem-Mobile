package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.Coordinate
import com.example.model.PieceType
import com.example.ui.components.MERCENARY_LORE_REGISTRY
import com.example.ui.components.getPieceIcon
import com.example.ui.theme.*

/**
 * Filter categories for organizing the 17+1 unique mercenary units.
 */
enum class MercenaryFilter(val label: String) {
    ALL("All 17+1 Units"),
    IN_BARRACKS("In Barracks Pool"),
    ASSAULT("Assault & Mobility"),
    SIEGE_RANGED("Siege & Ranged"),
    CONTROL("Control & Disruption"),
    TACTICAL_MAGIC("Tactical & Magic")
}

/**
 * Metadata descriptor for mercenary combat tier, role, and capabilities.
 */
data class MercenaryStats(
    val type: PieceType,
    val role: String,
    val filterCategory: MercenaryFilter,
    val tier: String,
    val starRating: Int,
    val rangeSummary: String,
    val abilityTitle: String,
    val tacticalSynergy: String
)

/**
 * Official registry of stats, tactical roles, and abilities for the 15 unique tournament mercenaries
 * plus the special shapeshifter.
 */
val MERCENARY_STATS_REGISTRY: List<MercenaryStats> = listOf(
    MercenaryStats(
        type = PieceType.CAVALRY,
        role = "Shock Flanker",
        filterCategory = MercenaryFilter.ASSAULT,
        tier = "Tier A (Shock)",
        starRating = 4,
        rangeSummary = "Jumping L-Shape (2 squares orthogonal, 1 to side)",
        abilityTitle = "Leap & Infiltration",
        tacticalSynergy = "Bypasses frontline pikemen shields to threaten backline guards and execute sudden sovereign forks."
    ),
    MercenaryStats(
        type = PieceType.ARTILLERY,
        role = "Long-Range Siege Cannon",
        filterCategory = MercenaryFilter.SIEGE_RANGED,
        tier = "Tier A+ (Siege)",
        starRating = 4,
        rangeSummary = "Unrestricted Orthogonal Line (Screen Jump)",
        abilityTitle = "Siege Volley (Screen Jump)",
        tacticalSynergy = "Must jump over exactly one friendly or enemy piece ('Screen') to strike. Position pawns to set up screens."
    ),
    MercenaryStats(
        type = PieceType.CHARIOT,
        role = "Heavy Line Breaker",
        filterCategory = MercenaryFilter.ASSAULT,
        tier = "Tier S (Dominance)",
        starRating = 5,
        rangeSummary = "Unrestricted Orthogonal Line (Standard Capture)",
        abilityTitle = "Rapid Assault & File Dominance",
        tacticalSynergy = "Clear central files to sweep across the board. Immune to Illusionist transposition."
    ),
    MercenaryStats(
        type = PieceType.ASSASSIN,
        role = "Frontier Infiltrator",
        filterCategory = MercenaryFilter.TACTICAL_MAGIC,
        tier = "Tier A (Infiltrator)",
        starRating = 4,
        rangeSummary = "1-Step Orthogonal or 2-Step Diagonal (Clear Path)",
        abilityTitle = "Frontier Infiltration (Rows 10–12 Drop)",
        tacticalSynergy = "When recruited via Call to Arms, may drop directly onto any empty square along Frontier Rows 10–12 or Row 1/21 back ranks."
    ),
    MercenaryStats(
        type = PieceType.ZEALOT,
        role = "Berserker Vanguard",
        filterCategory = MercenaryFilter.ASSAULT,
        tier = "Tier B+ (Momentum)",
        starRating = 3,
        rangeSummary = "1-Step Diagonal + 1-Step Any on Kill",
        abilityTitle = "Bloodlust Momentum Step",
        tacticalSynergy = "Upon executing a capture, gains an immediate free step in any direction. Suppressed if landing next to an Inquisitor."
    ),
    MercenaryStats(
        type = PieceType.RANGER,
        role = "Precision Sniper",
        filterCategory = MercenaryFilter.SIEGE_RANGED,
        tier = "Tier A (Sniper)",
        starRating = 4,
        rangeSummary = "1-Step Any • 5-Square Orthogonal Volley",
        abilityTitle = "Stationary Orthogonal Volley (5 Squares)",
        tacticalSynergy = "Removes enemy pieces 5 squares away orthogonally without moving. Requires an unblocked sightline."
    ),
    MercenaryStats(
        type = PieceType.HOPLITE,
        role = "Phalanx Tower Guard",
        filterCategory = MercenaryFilter.CONTROL,
        tier = "Tier A (Defense)",
        starRating = 4,
        rangeSummary = "1-Step Forward or 1-Step Horizontal",
        abilityTitle = "Frontal Shield Wall",
        tacticalSynergy = "Immune to frontal captures from the forward direction. Flank from sides or diagonals to eliminate."
    ),
    MercenaryStats(
        type = PieceType.MYSTIC,
        role = "Arcane Projection Mage",
        filterCategory = MercenaryFilter.TACTICAL_MAGIC,
        tier = "Tier S (Arcane)",
        starRating = 5,
        rangeSummary = "Unrestricted Diagonal Line (Unblocked)",
        abilityTitle = "Arcane Projection & Swap Bonus Move",
        tacticalSynergy = "Dominates open diagonals. If an Illusionist swaps with it, the Mystic immediately moves again!"
    ),
    MercenaryStats(
        type = PieceType.ILLUSIONIST,
        role = "Spatial Trickster",
        filterCategory = MercenaryFilter.TACTICAL_MAGIC,
        tier = "Tier A+ (Spatial)",
        starRating = 4,
        rangeSummary = "5x5 Spatial Transposition (No solo move)",
        abilityTitle = "Transposition (5x5 Swap)",
        tacticalSynergy = "Swaps with friendly pieces in 5x5 zone (cannot swap Sentinels, Chariots, Inquisitors, or with Sovereign unless inside Citadel)."
    ),
    MercenaryStats(
        type = PieceType.FALCONER,
        role = "Avian Scout & Royal Threat",
        filterCategory = MercenaryFilter.CONTROL,
        tier = "Tier B+ (Threat)",
        starRating = 3,
        rangeSummary = "3-Square Orthogonal or Diagonal Jump",
        abilityTitle = "Apex Leap & Royal Threat",
        tacticalSynergy = "Jumps 3 squares in a straight line. Cannot capture pieces, but delivers Check and locks Sovereign escape squares."
    ),
    MercenaryStats(
        type = PieceType.INQUISITOR,
        role = "The Silencer & Disrupter",
        filterCategory = MercenaryFilter.CONTROL,
        tier = "Tier A+ (Disruption)",
        starRating = 5,
        rangeSummary = "1-Step Any Direction (1-Turn Cooldown)",
        abilityTitle = "Step of Condemnation Aura",
        tacticalSynergy = "Silences all adjacent pieces (friend & foe) for 1 full turn. Neither player can drop units adjacent to an Inquisitor."
    ),
    MercenaryStats(
        type = PieceType.GOLEM,
        role = "Stone Bulwark Juggernaut",
        filterCategory = MercenaryFilter.CONTROL,
        tier = "Tier A+ (Bulwark)",
        starRating = 4,
        rangeSummary = "1-Step Orthogonal",
        abilityTitle = "Bulwark Push & Citadel Wall Crush",
        tacticalSynergy = "Shoves enemy pieces 1 square backward. If blocked or shoved out of Citadel, crushes and captures the piece."
    ),
    MercenaryStats(
        type = PieceType.DERVISH,
        role = "Spinning Blade Master",
        filterCategory = MercenaryFilter.CONTROL,
        tier = "Tier A+ (Area Slay)",
        starRating = 4,
        rangeSummary = "2-Square Orthogonal Jump (Empty target)",
        abilityTitle = "Light Infantry Cleave",
        tacticalSynergy = "Instantly slays all adjacent enemy Pikemen and Veterans upon landing. Jump into advancing pawn chains."
    ),
    MercenaryStats(
        type = PieceType.NECROMANCER,
        role = "Dark Void Summoner",
        filterCategory = MercenaryFilter.TACTICAL_MAGIC,
        tier = "Tier A+ (Summoner)",
        starRating = 4,
        rangeSummary = "3-Square Diagonal Move (Clear Path)",
        abilityTitle = "Raise Vanguard (Reanimation)",
        tacticalSynergy = "As a maneuver without moving, revives a fallen Pikeman on any adjacent empty square (up to 21 max on board)."
    ),
    MercenaryStats(
        type = PieceType.DRAGOON,
        role = "Heavy Piercing Lancer",
        filterCategory = MercenaryFilter.ASSAULT,
        tier = "Tier S (Piercing)",
        starRating = 5,
        rangeSummary = "3-Square Straight Orthogonal Charge",
        abilityTitle = "Piercing Impale Charge",
        tacticalSynergy = "Charges through 1 or 2 enemy units along its 3-square line, capturing both and landing on the empty 3rd square."
    ),
    MercenaryStats(
        type = PieceType.SAPPER,
        role = "Demolition Engineer",
        filterCategory = MercenaryFilter.CONTROL,
        tier = "Tier A+ (Zone Denial)",
        starRating = 4,
        rangeSummary = "1-Step Any • Plant & Detonate Visible Mines",
        abilityTitle = "Minefield & Shrapnel Detonation",
        tacticalSynergy = "Plants visible mines (max 2/faction) on adjacent empty non-Citadel squares to trap chargers or detonate 3x3 enemy Pikemen/Veterans."
    ),
    MercenaryStats(
        type = PieceType.COMMANDER,
        role = "Tactical Marshal",
        filterCategory = MercenaryFilter.CONTROL,
        tier = "Tier S (Aura Support)",
        starRating = 5,
        rangeSummary = "1-Step Ortho or 1–2 Diag • 2-Sq Command Step",
        abilityTitle = "3x3 Brace Aura & Command Step",
        tacticalSynergy = "Shields nearby allies from Frontier Nerf Tides, Golem Slam, and Shrapnel; shifts allies within 2 squares by 1 empty step."
    ),
    MercenaryStats(
        type = PieceType.ALMIGHTY,
        role = "The Mimic / Shapeshifter",
        filterCategory = MercenaryFilter.TACTICAL_MAGIC,
        tier = "Tier S+ (Shapeshifter)",
        starRating = 5,
        rangeSummary = "Base: 1-Step Ortho • Transformed: Copied Unit",
        abilityTitle = "The Mimic (Tournament) / All Mighty (Household)",
        tacticalSynergy = "Tournament Mimic copies any unit in this match's 4-class Barracks pool (except Assassin) with 2-turn stationary cooldown."
    )
)

/**
 * High-polish List Interface allowing players to view the stats, combat tiers,
 * movement ranges, and unique abilities of the 17+1 unique mercenary units
 * before drafting (in main menu & barracks setup) and during the drafting phase.
 */
@Composable
fun MercenaryRosterDialog(
    currentBarracksPool: Map<PieceType, Int> = emptyMap(),
    activeMercenaries: List<PieceType> = emptyList(),
    isDraftingPhase: Boolean = false,
    draftBlockedReason: String? = null,
    availableSeals: Int = Coordinate.MAX_SEALS,
    isTournamentMimicMode: Boolean = true,
    initialType: PieceType? = null,
    onDraftMercenary: (PieceType) -> Unit = {},
    onOpenMercenaryDetail: (PieceType) -> Unit = {},
    onDismiss: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(MercenaryFilter.ALL) }
    var expandedUnit by remember { mutableStateOf<PieceType?>(initialType) }

    val filteredList = remember(searchQuery, selectedFilter, currentBarracksPool, activeMercenaries) {
        MERCENARY_STATS_REGISTRY.filter { entry ->
            val matchesSearch = searchQuery.isBlank() ||
                entry.type.unitName.contains(searchQuery, ignoreCase = true) ||
                entry.role.contains(searchQuery, ignoreCase = true) ||
                entry.type.abilityDescription.contains(searchQuery, ignoreCase = true) ||
                entry.abilityTitle.contains(searchQuery, ignoreCase = true) ||
                entry.type.movementRules.contains(searchQuery, ignoreCase = true)

            val matchesFilter = when (selectedFilter) {
                MercenaryFilter.ALL -> true
                MercenaryFilter.IN_BARRACKS -> {
                    currentBarracksPool.containsKey(entry.type) || activeMercenaries.contains(entry.type)
                }
                else -> entry.filterCategory == selectedFilter
            }

            matchesSearch && matchesFilter
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.92f)
                .padding(vertical = 12.dp)
                .testTag("mercenary_roster_dialog"),
            colors = CardDefaults.cardColors(containerColor = BentoSurface),
            shape = RoundedCornerShape(28.dp),
            border = BorderStroke(1.dp, BentoBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp)
            ) {
                // Header Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "MERCENARY ROSTER & CODEX",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.5.sp,
                                color = BentoPrimary
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(BentoPrimaryContainer)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "17+1 CLASSES",
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BentoPrimaryDark
                                )
                            }
                        }
                        Text(
                            text = when {
                                isDraftingPhase -> "Your Turn ($availableSeals Seals left) • Tap 'Draft' to select & return to board"
                                draftBlockedReason != null -> draftBlockedReason
                                else -> "Unit stats, tactical abilities & spatial ranges for Sovereign's Stratagem"
                            },
                            fontSize = 10.sp,
                            fontWeight = if (draftBlockedReason != null) FontWeight.Bold else FontWeight.Medium,
                            color = if (draftBlockedReason != null) BentoPrimaryDark else BentoTextSecondary
                        )
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("button_close_mercenary_roster")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = BentoTextSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Search Bar Field
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            text = "Search by unit name, ability (Volley, Impale, Cleave)...",
                            fontSize = 11.5.sp,
                            color = BentoTextSecondary.copy(alpha = 0.8f)
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search",
                            tint = BentoPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = "Clear",
                                    tint = BentoTextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = BentoPrimary,
                        unfocusedBorderColor = BentoBorder,
                        focusedContainerColor = BentoSurfaceVariant,
                        unfocusedContainerColor = BentoSurfaceVariant
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("mercenary_roster_search")
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Filter Category Chips Carousel
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(MercenaryFilter.entries) { filter ->
                        val isSelected = selectedFilter == filter
                        val chipBg = if (isSelected) BentoPrimary else BentoSurfaceVariant
                        val chipText = if (isSelected) Color.White else BentoTextPrimary
                        val chipBorder = if (isSelected) BentoPrimary else BentoBorderLight

                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { selectedFilter = filter }
                                .testTag("roster_filter_${filter.name}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(chipBg)
                                    .border(1.dp, chipBorder, RoundedCornerShape(12.dp))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = filter.label,
                                    fontSize = 10.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = chipText
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = BentoBorderLight, thickness = 0.8.dp)
                Spacer(modifier = Modifier.height(8.dp))

                // Mercenary Cards List
                if (filteredList.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.SearchOff,
                                contentDescription = null,
                                tint = BentoTextSecondary,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "No mercenaries matched '$searchQuery'",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = BentoTextSecondary
                            )
                            Text(
                                text = "Try clearing filters or search query",
                                fontSize = 10.sp,
                                color = BentoTextSecondary.copy(alpha = 0.7f)
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        items(filteredList, key = { it.type.name }) { item ->
                            val poolCount = currentBarracksPool[item.type]
                            val isInPool = poolCount != null || activeMercenaries.contains(item.type)
                            val remainingInPool = poolCount ?: if (activeMercenaries.contains(item.type)) 4 else 0
                            val canDraftThis = isDraftingPhase && isInPool && remainingInPool > 0 && availableSeals > 0

                            MercenaryCardItem(
                                stats = item,
                                isInPool = isInPool,
                                remainingCount = remainingInPool,
                                isDraftingPhase = isDraftingPhase,
                                canDraftThis = canDraftThis,
                                isExpanded = expandedUnit == item.type,
                                onToggleExpand = {
                                    expandedUnit = if (expandedUnit == item.type) null else item.type
                                },
                                onDraft = { onDraftMercenary(item.type) },
                                onOpenDetailSheet = { onOpenMercenaryDetail(item.type) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MercenaryCardItem(
    stats: MercenaryStats,
    isInPool: Boolean,
    remainingCount: Int,
    isDraftingPhase: Boolean,
    canDraftThis: Boolean,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onDraft: () -> Unit,
    onOpenDetailSheet: () -> Unit
) {
    val type = stats.type
    val lore = MERCENARY_LORE_REGISTRY[type]

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mercenary_card_${type.name}"),
        colors = CardDefaults.cardColors(containerColor = BentoSurfaceVariant),
        border = BorderStroke(
            width = if (isInPool) 1.5.dp else 1.dp,
            color = if (isInPool) BentoPrimary.copy(alpha = 0.7f) else BentoBorder
        ),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            // Top Row: Icon, Titles, Code, and Pool Status Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onOpenDetailSheet() }
                ) {
                    // Unit Icon Badge
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(if (isInPool) BentoPrimaryContainer else BentoSurface)
                            .border(1.5.dp, if (isInPool) BentoPrimary else BentoBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = getPieceIcon(type),
                            contentDescription = type.unitName,
                            tint = if (isInPool) BentoPrimaryDark else BentoTextPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = type.unitName,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Black,
                                color = BentoTextPrimary
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(BentoPrimaryContainer)
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = "['${type.code}']",
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Black,
                                    color = BentoPrimaryDark
                                )
                            }
                        }
                        Text(
                            text = "${type.subtitle} • ${stats.role}",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = BentoTextSecondary
                        )
                    }
                }

                // In Pool / Scarcity Badge
                Column(horizontalAlignment = Alignment.End) {
                    if (isInPool) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(BentoPrimary)
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = if (remainingCount > 0) "IN BARRACKS ($remainingCount/4)" else "DEPLETED (0/4)",
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.White
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(BentoSurface)
                                .border(1.dp, BentoBorder, RoundedCornerShape(8.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "NOT IN POOL",
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                color = BentoTextSecondary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Key Stats Pills Row (Power Rating, Movement Range, Draft Cost)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Combat Tier Badge
                InfoStatPill(
                    icon = Icons.Default.MilitaryTech,
                    label = stats.tier,
                    containerColor = BentoPrimaryContainer.copy(alpha = 0.7f),
                    contentColor = BentoPrimaryDark,
                    modifier = Modifier.weight(1f)
                )

                // Cost Pill
                InfoStatPill(
                    icon = Icons.Default.Stars,
                    label = "1 Draft Seal",
                    containerColor = BentoSurface,
                    contentColor = BentoTextPrimary,
                    modifier = Modifier.weight(0.9f)
                )

                // Expand/Collapse Details Action
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onToggleExpand() },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isExpanded) BentoPrimary else BentoSurface)
                            .border(1.dp, if (isExpanded) BentoPrimary else BentoBorder, RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (isExpanded) "Hide" else "Details",
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isExpanded) Color.White else BentoPrimary
                            )
                            Icon(
                                imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null,
                                tint = if (isExpanded) Color.White else BentoPrimary,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Highlighted Unique Ability Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(BentoSurface)
                    .border(1.dp, BentoPrimary.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                    .padding(8.dp)
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = BentoPrimary,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "ABILITY: ${stats.abilityTitle}",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Black,
                            color = BentoPrimary
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = type.abilityDescription,
                        fontSize = 10.sp,
                        color = BentoTextPrimary,
                        lineHeight = 14.sp
                    )
                }
            }

            // Expanded Section: Lore, Ability Cooldowns, Movement Rules & Tactical Synergy Tip
            AnimatedVisibility(visible = isExpanded) {
                Column(modifier = Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Deep Dive Lore Box
                    if (lore != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(BentoSurface)
                                .border(1.dp, BentoBorderLight, RoundedCornerShape(12.dp))
                                .padding(8.dp)
                        ) {
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(
                                        imageVector = Icons.Default.AutoStories,
                                        contentDescription = "Lore",
                                        tint = BentoPrimary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "REALM LORE & ORIGIN",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Black,
                                        color = BentoPrimary
                                    )
                                }
                                Text(
                                    text = lore.realmFaction,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BentoTextSecondary,
                                    modifier = Modifier.padding(top = 1.dp, bottom = 2.dp)
                                )
                                Text(
                                    text = lore.loreOrigin,
                                    fontSize = 9.5.sp,
                                    color = BentoTextPrimary,
                                    lineHeight = 13.5.sp
                                )
                            }
                        }

                        // Detailed Cooldown & Action Economy Box
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White)
                                .border(1.dp, BentoPrimary.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                .padding(8.dp)
                        ) {
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(
                                        imageVector = Icons.Default.Timer,
                                        contentDescription = "Cooldown",
                                        tint = BentoPrimary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = lore.cooldownLabel,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Black,
                                        color = BentoPrimary
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = lore.cooldownDetails,
                                    fontSize = 9.sp,
                                    color = BentoTextPrimary,
                                    lineHeight = 13.sp
                                )
                            }
                        }
                    }

                    // Movement Rules Box
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(BentoSurface)
                            .border(1.dp, BentoBorderLight, RoundedCornerShape(12.dp))
                            .padding(8.dp)
                    ) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.DirectionsRun,
                                    contentDescription = null,
                                    tint = BentoTextSecondary,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "MOVEMENT & TARGETING",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BentoTextSecondary
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = type.movementRules,
                                fontSize = 10.sp,
                                color = BentoTextPrimary,
                                lineHeight = 14.sp
                            )
                        }
                    }

                    // Tactical Tip Box
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(BentoPrimaryContainer.copy(alpha = 0.4f))
                            .border(1.dp, BentoPrimary.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                            .padding(8.dp)
                    ) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(
                                    imageVector = Icons.Default.Lightbulb,
                                    contentDescription = null,
                                    tint = BentoPrimaryDark,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "TACTICAL MASTERCLASS",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black,
                                    color = BentoPrimaryDark
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = type.strategicTip,
                                fontSize = 9.5.sp,
                                color = BentoPrimaryDark,
                                lineHeight = 13.5.sp
                            )
                        }
                    }

                    // Button to launch Full Deep-Dive Bottom Sheet
                    OutlinedButton(
                        onClick = onOpenDetailSheet,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = BentoPrimary),
                        border = BorderStroke(1.dp, BentoPrimary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("button_open_sheet_${type.name}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.OpenInFull,
                            contentDescription = null,
                            tint = BentoPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "OPEN DEEP-DIVE BOTTOM SHEET",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.5.sp,
                            color = BentoPrimary
                        )
                    }
                }
            }

            // In Drafting Phase: Direct Call-to-Arms Draft Action Button (48.dp touch target)
            if (isDraftingPhase && canDraftThis) {
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = onDraft,
                    colors = ButtonDefaults.buttonColors(containerColor = BentoPrimary),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("button_draft_roster_${type.name}")
                ) {
                    Icon(
                        imageVector = Icons.Default.GroupAdd,
                        contentDescription = "Draft",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "DRAFT THIS MERCENARY (-1 SEAL)",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun InfoStatPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(containerColor)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(11.dp)
            )
            Text(
                text = label,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Bold,
                color = contentColor,
                maxLines = 1
            )
        }
    }
}
