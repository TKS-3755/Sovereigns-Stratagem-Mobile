package com.example.ui.components

import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.Coordinate
import com.example.model.PieceType
import com.example.ui.screens.MERCENARY_STATS_REGISTRY
import com.example.ui.screens.MercenaryStats
import com.example.ui.theme.*

/**
 * Detailed Lore, Cooldown specifications, and Tactical metrics for each mercenary unit.
 */
data class MercenaryLoreAndCooldown(
    val type: PieceType,
    val loreOrigin: String,
    val realmFaction: String,
    val cooldownLabel: String,
    val cooldownDetails: String,
    val mobilityRating: Int, // 1 to 5
    val disruptionRating: Int, // 1 to 5
    val attackRating: Int, // 1 to 5
    val threatRangeLabel: String,
    val rulesRestrictions: String,
    val proComboTip: String
)

val MERCENARY_LORE_REGISTRY: Map<PieceType, MercenaryLoreAndCooldown> = mapOf(
    PieceType.CAVALRY to MercenaryLoreAndCooldown(
        type = PieceType.CAVALRY,
        loreOrigin = "Hailing from the wind-swept Steppes of Karth, the Silvermane Lancers ride bred war-steeds trained to leap over defensive palisades and unbroken spear hedges without breaking stride. In the ancient Sovereign Wars, their shock charges routinely fragmented stagnant frontline phalanxes.",
        realmFaction = "Steppes of Karth • Shock Guild",
        cooldownLabel = "Continuous Passive (0 Turn Cooldown)",
        cooldownDetails = "Ready every turn with zero resting duration. Can execute 'L'-shaped leaps consecutively every turn across friendly or enemy formations.",
        mobilityRating = 5,
        disruptionRating = 3,
        attackRating = 4,
        threatRangeLabel = "Jumping L-Shape (2x1 squares)",
        rulesRestrictions = "Cannot jump off the 21x21 board edges. Standard capture by replacement upon landing on an enemy unit.",
        proComboTip = "Position screens or infantry to corral enemy pieces into L-shape fork coordinates, pinning the monarch or high-tier pieces."
    ),
    PieceType.ARTILLERY to MercenaryLoreAndCooldown(
        type = PieceType.ARTILLERY,
        loreOrigin = "Forged in the subterranean iron foundries of Mount Grim, these heavy bronze siege cannons lob explosive iron-shot in a high parabolic trajectory over standing armies. Without an intervening unit to serve as a ballistic screen, however, the spotters cannot establish firing elevation.",
        realmFaction = "Mount Grim Foundries • Siege Guild",
        cooldownLabel = "Continuous Passive (0 Turn Cooldown)",
        cooldownDetails = "Can fire repeatedly on any turn as long as a valid intervening Screen (friend or foe) is aligned between the weapon and the target.",
        mobilityRating = 4,
        disruptionRating = 4,
        attackRating = 5,
        threatRangeLabel = "Full Orthogonal File/Rank (via Screen)",
        rulesRestrictions = "To capture, it MUST jump over exactly one piece (known as the Screen). It cannot capture without a screen, and moves normally only across completely empty orthogonal squares.",
        proComboTip = "Place friendly Pikemen or Sentinels ahead as mobile screens to bombard enemy defenders safely from your own 5x5 Citadel."
    ),
    PieceType.CHARIOT to MercenaryLoreAndCooldown(
        type = PieceType.CHARIOT,
        loreOrigin = "Twin-scythed heavy iron war carriages driven by royal shock-drivers. Engineered for wide-open battlefields, their ferocious momentum crushes anything in their path along open ranks and files, completely immune to the phase-warping spells of Illusionists.",
        realmFaction = "Royal Chariot Corps • Line Breakers",
        cooldownLabel = "Continuous Passive (0 Turn Cooldown)",
        cooldownDetails = "No cooldown. Exercises continuous orthogonal board control across unblocked files and ranks.",
        mobilityRating = 5,
        disruptionRating = 3,
        attackRating = 5,
        threatRangeLabel = "Infinite Orthogonal Line (Unblocked)",
        rulesRestrictions = "Cannot jump over intervening pieces. Cannot be transposed by an Illusionist in any circumstance.",
        proComboTip = "Advance Pikemen laterally to open central files (I through M), allowing your Chariot to lock down the 21x21 board."
    ),
    PieceType.ASSASSIN to MercenaryLoreAndCooldown(
        type = PieceType.ASSASSIN,
        loreOrigin = "Initiates of the Obsidian Veil who operate deep behind enemy battle lines. Trained in amphibious infiltration, they swim submerged along the 3-row River Frontier, springing onto the muddy banks to assassinate key sentinels and disrupt defensive deployments.",
        realmFaction = "Obsidian Veil • Infiltration Order",
        cooldownLabel = "Instant Deployment • 0 Turn Cooldown",
        cooldownDetails = "Frontier Infiltration triggers upon recruitment via Call to Arms. Once placed on Frontier Rows 10–12 or Row 1/21, moves 1-step orthogonal or up to 2-step diagonal.",
        mobilityRating = 4,
        disruptionRating = 4,
        attackRating = 4,
        threatRangeLabel = "1-Step Orthogonal / 2-Step Diagonal",
        rulesRestrictions = "2-step diagonal movement requires the intermediate square to be unoccupied. Drops on Rows 10–12 or Row 1/21 must obey Instant Threat and Frostlock Current limits.",
        proComboTip = "Drop onto Rows 10–12 to instantly threaten enemy Pikemen from behind or set up long 2-square diagonal forks against advancing mercenaries."
    ),
    PieceType.ZEALOT to MercenaryLoreAndCooldown(
        type = PieceType.ZEALOT,
        loreOrigin = "Fanatics of the Blood Moon Covenant who fight in an ecstatic frenzy. When their jagged crescent cleavers draw first blood, the adrenaline surge sends them lunging forward in a secondary burst of kinetic momentum.",
        realmFaction = "Blood Moon Covenant • Frenzy Vanguard",
        cooldownLabel = "Trigger on Capture • 0 Cooldown",
        cooldownDetails = "Bloodlust triggers immediately whenever a capture is made. The bonus step can be made in any direction (orthogonal or diagonal). Suppressed completely if landing adjacent to an Inquisitor.",
        mobilityRating = 3,
        disruptionRating = 3,
        attackRating = 4,
        threatRangeLabel = "1 Diagonal Step (+1 Any on Kill)",
        rulesRestrictions = "Cannot capture twice in a single turn. The bonus momentum step must land on an empty square or return to origin.",
        proComboTip = "Use Bloodlust to eliminate an overextended enemy pawn, then immediately retreat into safety or push into a flanking outpost."
    ),
    PieceType.RANGER to MercenaryLoreAndCooldown(
        type = PieceType.RANGER,
        loreOrigin = "Deadeye trackers from the Ghostwood Wilds equipped with composite reflex bows strung with braided wyrm-gut. Concealed in tall steppe grass, they release deadly broadhead arrows that pierce armor from extreme distances without giving away their position.",
        realmFaction = "Ghostwood Wardens • Marksmen Guild",
        cooldownLabel = "Maneuver-Activated (Stationary Required)",
        cooldownDetails = "Volley can be used repeatedly every turn provided the Ranger remains stationary and has a clean, unblocked 5-square orthogonal sightline.",
        mobilityRating = 3,
        disruptionRating = 4,
        attackRating = 4,
        threatRangeLabel = "Exact 5 Squares Orthogonal (Volley)",
        rulesRestrictions = "Squares 1 through 4 along the volley file or rank must be completely vacant. Cannot shoot through friendly or enemy units.",
        proComboTip = "Park the Ranger on files E, F, or G five squares away from the enemy Citadel to snipe approaching defenders without risking exposure."
    ),
    PieceType.HOPLITE to MercenaryLoreAndCooldown(
        type = PieceType.HOPLITE,
        loreOrigin = "Veteran phalanx legionnaires bearing heavy interlocking bronze tower shields. When locking shields toward the front, they form a wall of metal that deflects all frontal lances, requiring foes to flank them from the side or strike from the rear.",
        realmFaction = "Aegis Phalanx • Homeland Fortress",
        cooldownLabel = "Continuous Passive Shield (Suppressed if Silenced)",
        cooldownDetails = "Shield Wall is continuously active against frontal attacks. If the Hoplite is condemned or positioned adjacent to an Inquisitor, the Shield Wall collapses immediately.",
        mobilityRating = 2,
        disruptionRating = 3,
        attackRating = 3,
        threatRangeLabel = "1 Square Forward or Lateral",
        rulesRestrictions = "Cannot be captured directly from the front (the square straight ahead facing toward the enemy side). Flank attacks from left, right, diagonals, or behind succeed normally.",
        proComboTip = "Anchor your Hoplite on the central file to form an immovable roadblock against enemy Chariots and Dragoons."
    ),
    PieceType.MYSTIC to MercenaryLoreAndCooldown(
        type = PieceType.MYSTIC,
        loreOrigin = "Arcane conduits of the Celestial Observatory who channel luminous energy across diagonal constellations. When caught in an Illusionist's spatial displacement, the etheric resonance re-energizes their core, granting an immediate secondary arcane stride.",
        realmFaction = "Celestial Observatory • Astral Order",
        cooldownLabel = "Passive Trait • Instant Resonance Reaction",
        cooldownDetails = "No cooldown. Every time an Illusionist swaps positions with this Mystic, the Mystic immediately receives a free bonus diagonal move on the active player's turn.",
        mobilityRating = 5,
        disruptionRating = 3,
        attackRating = 5,
        threatRangeLabel = "Board-Wide Unblocked Diagonals",
        rulesRestrictions = "Cannot jump over intervening units. Player may pass the bonus move using the 'Skip Bonus' action.",
        proComboTip = "Pair with an Illusionist for a game-winning combo: swap the Mystic deep onto an open diagonal, then immediately strike the enemy Sovereign!"
    ),
    PieceType.ILLUSIONIST to MercenaryLoreAndCooldown(
        type = PieceType.ILLUSIONIST,
        loreOrigin = "Tricksters of the Shifting Sands who perceive the physical world as malleable smoke. Snapping their fingers, they invert coordinates across the battlefield, teleporting heavy hitters forward while rescuing vulnerable monarchs.",
        realmFaction = "Shifting Mirage • Spatial Coven",
        cooldownLabel = "Maneuver-Based Action (No cooldown)",
        cooldownDetails = "May execute a 5x5 transposition swap every turn as its maneuver. Cannot move normally without swapping.",
        mobilityRating = 5,
        disruptionRating = 5,
        attackRating = 1,
        threatRangeLabel = "5x5 Spatial Grid (Chebyshev Dist 2)",
        rulesRestrictions = "Neither piece may be inside the enemy Citadel. Cannot swap Sentinels, Chariots, Inquisitors, or base-form Mimics. Swapping with friendly Sovereign is permitted ONLY when the Illusionist is already inside its Citadel.",
        proComboTip = "Place the Illusionist inside your Citadel to allow instantaneous emergency escape swaps for your Sovereign if checked!"
    ),
    PieceType.FALCONER to MercenaryLoreAndCooldown(
        type = PieceType.FALCONER,
        loreOrigin = "Royal scout-masters who command predatory gyrfalcons. Leaping across rugged ravines, they deploy soaring avian hunters that circle above the enemy monarch, cutting off escape routes and herding royalty into lethal ambushes.",
        realmFaction = "Falconspire Eyrie • Avian Scouts",
        cooldownLabel = "Continuous Passive Threat (No cooldown)",
        cooldownDetails = "Cannot capture pieces, but permanently exerts direct threat on the enemy Sovereign. Can check and cover escape squares every single turn.",
        mobilityRating = 4,
        disruptionRating = 4,
        attackRating = 1,
        threatRangeLabel = "Exact 3 Squares Orthogonal or Diagonal",
        rulesRestrictions = "Moves only to empty squares 3 steps away in a straight line, jumping all intervening units. Cannot capture enemy units.",
        proComboTip = "Leap 3 squares diagonally across enemy lines to deliver unavoidable Checks against the Sovereign while your ground troops close the net."
    ),
    PieceType.INQUISITOR to MercenaryLoreAndCooldown(
        type = PieceType.INQUISITOR,
        loreOrigin = "Grand judges of the Null Inquisition clad in black steel plates. They carry censers burning with null-ash; wherever they tread, spells fizzle out, sword arms turn limp, and adjacent units are bound in chains of silent condemnation.",
        realmFaction = "Null Inquisition • Silent Synod",
        cooldownLabel = "STRICT 1-TURN COOLDOWN AFTER MOVING",
        cooldownDetails = "After performing a move, the Inquisitor CANNOT MOVE on the player's next turn (1-turn cooldown). All adjacent units (friend or foe, including Sovereigns) are condemned for 1 full turn: losing all movement and abilities.",
        mobilityRating = 2,
        disruptionRating = 5,
        attackRating = 3,
        threatRangeLabel = "Adjacent 3x3 Aura (Radius 1)",
        rulesRestrictions = "Neither player may draft-and-drop adjacent to an Inquisitor. Illusionist swaps adjacent to an Inquisitor are prohibited. Silences Hoplite Shield Wall and suppresses Zealot Bloodlust.",
        proComboTip = "Move adjacent to an aggressive enemy Chariot or the enemy Sovereign to completely freeze them in place for an entire turn cycle!"
    ),
    PieceType.GOLEM to MercenaryLoreAndCooldown(
        type = PieceType.GOLEM,
        loreOrigin = "Ancient ambulatory megaliths carved from bedrock and enchanted with primordial kinetic runes. Ponderous yet unstoppable, their crushing bulk physically shoves adversaries backward, shattering bodies against stone walls.",
        realmFaction = "Earthen Bulwark • Rune Golems",
        cooldownLabel = "Action on Move (No cooldown)",
        cooldownDetails = "Can shove enemy units on any turn. If the target cannot be pushed backward due to a wall or unit, crush capture occurs immediately.",
        mobilityRating = 2,
        disruptionRating = 5,
        attackRating = 4,
        threatRangeLabel = "1 Square Orthogonal (Push/Crush)",
        rulesRestrictions = "Shoves enemy 1 square in line of movement. If destination is off-board, occupied, or pushes a Sovereign outside its Citadel, the enemy is crushed and removed from play.",
        proComboTip = "Push enemy Sovereigns against the outer perimeter of their Citadel: because Sovereigns cannot leave the Citadel, they are crushed and defeated!"
    ),
    PieceType.DERVISH to MercenaryLoreAndCooldown(
        type = PieceType.DERVISH,
        loreOrigin = "Swirling blade-dancers of the Great Waste who spin with twin curved scimitars. As they leap into infantry formations, the vortex of steel decapitates foot soldiers simultaneously in a 360-degree storm.",
        realmFaction = "Sandstorm Blades • Whirling Dervishes",
        cooldownLabel = "On-Landing Trigger (No cooldown)",
        cooldownDetails = "Cleave triggers automatically upon landing from a 2-square jump. Slays all adjacent enemy Pikemen and Veterans instantly.",
        mobilityRating = 4,
        disruptionRating = 4,
        attackRating = 4,
        threatRangeLabel = "2-Square Jump Orthogonal • 3x3 Cleave",
        rulesRestrictions = "Cleave affects ONLY light infantry (Pikemen and Veterans). Elite mercenaries and Sovereigns are completely immune to Cleave. Cleave is suppressed if landing adjacent to an Inquisitor.",
        proComboTip = "Jump into the center of advancing enemy Pikemen chains to annihilate 2 to 4 foot soldiers with a single maneuver!"
    ),
    PieceType.NECROMANCER to MercenaryLoreAndCooldown(
        type = PieceType.NECROMANCER,
        loreOrigin = "Masters of the Obsidian Crypts who command the lingering spirits of fallen vanguards. Chanting forbidden rites, they summon slain foot soldiers from the void, recycling their souls into fresh shock troops on the battlefield.",
        realmFaction = "Obsidian Crypts • Void Summoners",
        cooldownLabel = "Action-Activated (No cooldown, Max 21 Limit)",
        cooldownDetails = "Raise Vanguard can be executed every turn as a stationary maneuver without moving, provided captured friendly Pikemen exist and current board count is under 21.",
        mobilityRating = 3,
        disruptionRating = 3,
        attackRating = 4,
        threatRangeLabel = "3 Squares Diagonal • Adjacent Summon",
        rulesRestrictions = "Moves 1 to 3 squares diagonally (path must be unblocked). Summoned Pikemen must be placed on an empty adjacent square.",
        proComboTip = "Replenish your vanguard continuously without spending valuable Draft Seals, creating an endless wall of foot soldiers."
    ),
    PieceType.DRAGOON to MercenaryLoreAndCooldown(
        type = PieceType.DRAGOON,
        loreOrigin = "The armored Cataphracts of the Iron March who carry 18-foot solid steel lances. Riding heavy destriers at galloping speed, their momentum skewers through multiple enemy ranks, leaving a corridor of devastation.",
        realmFaction = "Iron March • Royal Cataphracts",
        cooldownLabel = "Action on Charge (Exact 3-Square Requirement)",
        cooldownDetails = "Usable whenever a 3-square straight orthogonal charge path with an empty landing square exists. Can impale 1 or 2 consecutive enemy units.",
        mobilityRating = 4,
        disruptionRating = 4,
        attackRating = 5,
        threatRangeLabel = "Exact 3 Squares Orthogonal Charge",
        rulesRestrictions = "Must land on the empty 3rd square directly behind victims. Cannot jump friendly pieces. Blocked if any victim has frontal Hoplite Shield Wall protection.",
        proComboTip = "Line up straight charges across files to impale two enemy units at once, breaking defensive bunkers with a single decisive stroke."
    ),
    PieceType.SAPPER to MercenaryLoreAndCooldown(
        type = PieceType.SAPPER,
        loreOrigin = "Combat sappers from the Quarry Bastions who rig black-powder charges along muddy river crossings. Their visible mines force enemy heavy cavalry and charging lancers to detour or risk instant annihilation.",
        realmFaction = "Quarry Bastions • Demolition Corps",
        cooldownLabel = "Max 2 Active Mines / Faction (0 Turn Cooldown)",
        cooldownDetails = "May step 1 square in any direction, plant a visible mine on an adjacent empty non-Citadel square, or remotely detonate an active friendly mine.",
        mobilityRating = 3,
        disruptionRating = 5,
        attackRating = 4,
        threatRangeLabel = "1-Step Any • 3x3 Shrapnel Blast",
        rulesRestrictions = "Cannot plant inside either 5x5 Citadel or adjacent to an Inquisitor. Enemy Sappers step onto mines to safely defuse them; all other enemies landing or pushed onto a mine are captured immediately.",
        proComboTip = "Plant mines across Frontier Rows 10–12 to block Dragoon/Chariot corridors, then detonate near advancing Pikemen waves."
    ),
    PieceType.COMMANDER to MercenaryLoreAndCooldown(
        type = PieceType.COMMANDER,
        loreOrigin = "Decorated field marshals of the High Banner who coordinate shield walls under hostile weather and direct vanguard maneuvers with crisp whistle signals.",
        realmFaction = "High Banner • War Council",
        cooldownLabel = "Continuous 3x3 Brace Aura + Command Step",
        cooldownDetails = "Passively braces allies and self in 3x3 against Frontier Nerf Tides, Golem Slam, and Sapper Shrapnel (suppressed if condemned). Can spend a turn to Command-Step an ally within 2 squares by 1 empty step.",
        mobilityRating = 4,
        disruptionRating = 4,
        attackRating = 3,
        threatRangeLabel = "1 Ortho / 1–2 Diag • 2-Sq Command Step",
        rulesRestrictions = "Command Step targets non-condemned allies within Chebyshev distance 2 and moves them 1 empty square, obeying Citadel/Sentinel territory locks and never leaving own Sovereign in check.",
        proComboTip = "Project Brace Aura across Quicksand Mire or Frostlock Current so friendly Strikers can keep advancing unhindered."
    ),
    PieceType.ALMIGHTY to MercenaryLoreAndCooldown(
        type = PieceType.ALMIGHTY,
        loreOrigin = "A legendary amorphous anomaly of living liquid mercury. In official tournament competition, strict laws bind the Mimic to copy only contracted mercenaries from the Barracks with a period of crystallization; in casual household games, its unrestrained power shifts at will.",
        realmFaction = "Mirror Void • The Shapeshifter",
        cooldownLabel = "Tournament Mimic: 2-Turn Stationary Cooldown",
        cooldownDetails = "Tournament Mode (The Mimic): Remains stationary for 2 full player turns after shapeshifting into a 4-class Barracks unit (reverting to base form has 0 penalty). Household Mode (All Mighty): Stationary for 1 player turn.",
        mobilityRating = 3,
        disruptionRating = 5,
        attackRating = 5,
        threatRangeLabel = "Base: 1-Step Ortho • Transformed: Copied Unit",
        rulesRestrictions = "Base form cannot capture or threaten the Sovereign and cannot transpose with an Illusionist. Tournament Mimic transforms ONLY into active Barracks pool mercenaries (except Assassin).",
        proComboTip = "Transform early behind defensive lines into a Commander or Sapper to adapt your frontline utility mid-game."
    )
)

/**
 * High-fidelity Expandable Modal Bottom Sheet providing deep-dive lore,
 * detailed ability cooldowns, tactical stat meters, and direct draft actions
 * for any tapped mercenary unit.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MercenaryDetailBottomSheet(
    pieceType: PieceType,
    currentBarracksPool: Map<PieceType, Int> = emptyMap(),
    activeMercenaries: List<PieceType> = emptyList(),
    isDraftingPhase: Boolean = false,
    draftBlockedReason: String? = null,
    availableSeals: Int = Coordinate.MAX_SEALS,
    isTournamentMimicMode: Boolean = true,
    onDraftMercenary: (PieceType) -> Unit = {},
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val stats = MERCENARY_STATS_REGISTRY.find { it.type == pieceType } ?: return
    val lore = MERCENARY_LORE_REGISTRY[pieceType] ?: return

    val poolCount = currentBarracksPool[pieceType]
    val isInPool = poolCount != null || activeMercenaries.contains(pieceType)
    val remainingCount = poolCount ?: if (activeMercenaries.contains(pieceType)) 4 else 0
    val canDraftThis = isDraftingPhase && isInPool && remainingCount > 0 && availableSeals > 0

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = BentoSurface,
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                color = BentoPrimary.copy(alpha = 0.5f),
                modifier = Modifier.padding(top = 10.dp, bottom = 6.dp)
            )
        },
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        modifier = Modifier.testTag("mercenary_detail_bottom_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .padding(horizontal = 18.dp)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header: Unit Crest, Titles, and Code
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(if (isInPool) BentoPrimaryContainer else BentoSurfaceVariant)
                            .border(2.dp, if (isInPool) BentoPrimary else BentoBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = getPieceIcon(pieceType),
                            contentDescription = pieceType.unitName,
                            tint = if (isInPool) BentoPrimaryDark else BentoTextPrimary,
                            modifier = Modifier.size(30.dp)
                        )
                    }

                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = pieceType.unitName,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Black,
                                color = BentoTextPrimary
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(BentoPrimaryContainer)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "['${pieceType.code}']",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    color = BentoPrimaryDark
                                )
                            }
                        }
                        Text(
                            text = "${pieceType.subtitle} • ${stats.role}",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = BentoTextSecondary
                        )
                    }
                }

                // Barracks Status Chip
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isInPool) BentoPrimary else BentoSurfaceVariant)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = if (isInPool) "IN BARRACKS ($remainingCount/4)" else "NOT IN BARRACKS",
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Black,
                        color = if (isInPool) Color.White else BentoTextSecondary
                    )
                }
            }

            HorizontalDivider(color = BentoBorderLight, thickness = 1.dp)

            // Section 1: Detailed Lore & Historical Realm Background
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = BentoSurfaceVariant.copy(alpha = 0.6f)),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, BentoBorderLight)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            imageVector = Icons.Default.AutoStories,
                            contentDescription = "Lore",
                            tint = BentoPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "REALM LORE & ORIGIN",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.8.sp,
                            color = BentoPrimary
                        )
                    }
                    Text(
                        text = lore.realmFaction,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = BentoTextSecondary,
                        modifier = Modifier.padding(top = 2.dp, bottom = 6.dp)
                    )
                    Text(
                        text = lore.loreOrigin,
                        fontSize = 12.sp,
                        color = BentoTextPrimary,
                        lineHeight = 17.5.sp
                    )
                }
            }

            // Section 2: Detailed Ability Mechanics & Cooldowns
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = BentoPrimaryContainer.copy(alpha = 0.45f)),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, BentoPrimary.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = BentoPrimaryDark,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "UNIQUE ABILITY: ${stats.abilityTitle.uppercase()}",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Black,
                                color = BentoPrimaryDark
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Explicit Cooldown Highlight Box
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White)
                            .border(1.dp, BentoPrimary.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                            .padding(10.dp)
                    ) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(
                                    imageVector = Icons.Default.Timer,
                                    contentDescription = "Cooldown",
                                    tint = BentoPrimary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = lore.cooldownLabel,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Black,
                                    color = BentoPrimary
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = lore.cooldownDetails,
                                fontSize = 11.sp,
                                color = BentoTextPrimary,
                                lineHeight = 15.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "ABILITY DESCRIPTION & CONDITIONS:",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                        color = BentoPrimaryDark
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = pieceType.abilityDescription,
                        fontSize = 11.5.sp,
                        color = BentoTextPrimary,
                        lineHeight = 16.5.sp
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "OPERATIONAL RESTRICTIONS:",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                        color = BentoPrimaryDark
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = lore.rulesRestrictions,
                        fontSize = 11.sp,
                        color = BentoTextPrimary,
                        lineHeight = 15.sp
                    )
                }
            }

            // Section 3: Tactical Metrics & Radar Meters
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = BentoSurfaceVariant),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, BentoBorder)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "TACTICAL PERFORMANCE METRICS",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.8.sp,
                        color = BentoTextSecondary
                    )

                    MetricMeterRow(label = "Mobility & Traverse", rating = lore.mobilityRating, maxRating = 5)
                    MetricMeterRow(label = "Disruption & Control", rating = lore.disruptionRating, maxRating = 5)
                    MetricMeterRow(label = "Combat Power & Value", rating = lore.attackRating, maxRating = 5)

                    Spacer(modifier = Modifier.height(4.dp))
                    HorizontalDivider(color = BentoBorderLight, thickness = 0.8.dp)
                    Spacer(modifier = Modifier.height(4.dp))

                    // Threat Range and Movement Overview
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(BentoSurface)
                                .padding(8.dp)
                        ) {
                            Column {
                                Text(text = "THREAT RANGE", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = BentoTextSecondary)
                                Text(text = lore.threatRangeLabel, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = BentoTextPrimary)
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(BentoSurface)
                                .padding(8.dp)
                        ) {
                            Column {
                                Text(text = "AI VALUE TIER", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = BentoTextSecondary)
                                Text(text = "${pieceType.aiValue} pts (${stats.tier})", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = BentoPrimary)
                            }
                        }
                    }
                }
            }

            // Section 4: Movement Rules & Pro Synergy Tip
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = BentoSurface),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, BentoBorder)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.DirectionsRun,
                            contentDescription = "Movement",
                            tint = BentoTextPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "MOVEMENT RULES",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            color = BentoTextPrimary
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = pieceType.movementRules,
                        fontSize = 11.5.sp,
                        color = BentoTextPrimary,
                        lineHeight = 16.sp
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = BentoBorderLight, thickness = 0.8.dp)
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            imageVector = Icons.Default.Lightbulb,
                            contentDescription = "Pro Tip",
                            tint = BentoPrimaryDark,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "PRO SYNERGY & COUNTERPLAY",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Black,
                            color = BentoPrimaryDark
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = lore.proComboTip,
                        fontSize = 11.sp,
                        color = BentoPrimaryDark,
                        lineHeight = 15.5.sp
                    )
                }
            }

            // Draft Action Button (Available ONLY during local player's active turn with seals & stock)
            if (isDraftingPhase && canDraftThis) {
                Button(
                    onClick = {
                        onDraftMercenary(pieceType)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BentoPrimary),
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("button_draft_from_bottom_sheet")
                ) {
                    Icon(
                        imageVector = Icons.Default.GroupAdd,
                        contentDescription = "Draft",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "DRAFT ${pieceType.unitName.uppercase()} (-1 SEAL)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.8.sp,
                        color = Color.White
                    )
                }
            } else {
                val unavailableReason = when {
                    draftBlockedReason != null -> draftBlockedReason
                    isDraftingPhase && !isInPool -> "Not in Active Match Barracks"
                    isDraftingPhase && remainingCount <= 0 -> "All 4 Copies Deployed (0/4 Stock)"
                    else -> null
                }
                if (unavailableReason != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(BentoSurfaceVariant)
                            .border(1.dp, BentoBorder, RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag("sheet_draft_unavailable_banner"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = BentoTextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = unavailableReason,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = BentoTextSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricMeterRow(label: String, rating: Int, maxRating: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = BentoTextPrimary
        )

        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (i in 1..maxRating) {
                val isActive = i <= rating
                Box(
                    modifier = Modifier
                        .width(20.dp)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (isActive) BentoPrimary else BentoBorderLight)
                )
            }
        }
    }
}
