package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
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
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.PieceType
import com.example.ui.components.getPieceIcon
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CodexScreen(
    initialType: PieceType? = null,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedType by remember { mutableStateOf(initialType ?: PieceType.SOVEREIGN) }
    var selectedTab by remember { mutableStateOf(if (initialType != null) 0 else 1) } // 0: Unit Codex, 1: Complete GDD, 2: Notation Rules

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "ROYAL CODEX & RULEBOOK",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.5.sp,
                            color = BentoPrimary
                        )
                        Text(
                            text = "Sovereign's Stratagem: Original",
                            fontSize = 9.sp,
                            color = BentoTextSecondary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("codex_back")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = BentoTextPrimary
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { exportRulebook(context) },
                        modifier = Modifier.testTag("codex_export_rulebook")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Export Rulebook",
                            tint = BentoPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BentoSurface)
            )
        },
        containerColor = BentoBg,
        modifier = modifier
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Tab Selector
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = BentoSurface,
                contentColor = BentoPrimary,
                divider = { HorizontalDivider(color = BentoBorderLight) }
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("20 Units", fontWeight = FontWeight.Bold, fontSize = 11.5.sp) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Complete GDD", fontWeight = FontWeight.Bold, fontSize = 11.5.sp) }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("SSN & FEN", fontWeight = FontWeight.Bold, fontSize = 11.5.sp) }
                )
            }

            when (selectedTab) {
                0 -> UnitCodexTab(selectedType = selectedType, onSelectType = { selectedType = it })
                1 -> FullGddRulebookTab(onExportRulebook = { exportRulebook(context) })
                2 -> NotationRulesTab()
            }
        }
    }
}

@Composable
private fun UnitCodexTab(
    selectedType: PieceType,
    onSelectType: (PieceType) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
    ) {
        // Horizontal Carousel of Piece Type Chips
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
        ) {
            items(PieceType.entries) { type ->
                val isSelected = type == selectedType
                val icon = getPieceIcon(type)
                val bgColor = if (isSelected) BentoPrimary else BentoSurface
                val contentColor = if (isSelected) Color.White else BentoTextPrimary
                val borderColor = if (isSelected) BentoPrimary else BentoBorder

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(bgColor)
                        .border(1.dp, borderColor, RoundedCornerShape(14.dp))
                        .clickable { onSelectType(type) }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("codex_chip_${type.name}"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = type.unitName,
                            fontSize = 11.5.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = contentColor
                        )
                    }
                }
            }
        }

        // Details for Selected Unit
        val selectedIcon = getPieceIcon(selectedType)

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = BentoSurface),
                    border = BorderStroke(1.dp, BentoBorder),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(BentoPrimaryContainer)
                                    .border(1.5.dp, BentoPrimary, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = selectedIcon,
                                    contentDescription = null,
                                    tint = BentoPrimary,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = selectedType.unitName,
                                        fontSize = 15.sp,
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
                                            text = if (selectedType.isMercenary) "Mercenary ['${selectedType.code}']" else "Base Unit ['${selectedType.code}']",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selectedType.isMercenary) BentoPrimary else BentoTextSecondary
                                        )
                                    }
                                }
                                Text(
                                    text = selectedType.subtitle,
                                    fontSize = 11.sp,
                                    color = BentoTextSecondary
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = selectedType.description,
                            fontSize = 12.5.sp,
                            color = BentoTextPrimary,
                            lineHeight = 17.sp
                        )
                    }
                }
            }

            item {
                SectionCard(title = "MOVEMENT RULES", icon = Icons.Default.DirectionsRun) {
                    Text(
                        text = selectedType.movementRules,
                        fontSize = 12.sp,
                        color = BentoTextPrimary,
                        lineHeight = 17.sp
                    )
                }
            }

            item {
                SectionCard(title = "UNIQUE ABILITY", icon = Icons.Default.AutoAwesome, accentColor = BentoPrimary) {
                    Text(
                        text = selectedType.abilityDescription,
                        fontSize = 12.sp,
                        color = BentoTextPrimary,
                        lineHeight = 17.sp
                    )
                }
            }

            item {
                SectionCard(title = "TACTICAL MASTERCLASS", icon = Icons.Default.Lightbulb, accentColor = BentoPrimaryDark) {
                    Text(
                        text = selectedType.strategicTip,
                        fontSize = 12.sp,
                        color = BentoTextPrimary,
                        lineHeight = 17.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun FullGddRulebookTab(onExportRulebook: () -> Unit) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GddHeaderCard()
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = BentoPrimaryContainer),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, BentoPrimary.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(
                                imageVector = Icons.Default.Description,
                                contentDescription = null,
                                tint = BentoPrimaryDark,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "COMPLETE RULEBOOK (.MD)",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Black,
                                color = BentoPrimaryDark
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Download or export the full unabridged rulebook, unit codex, and SSN notation specification.",
                            fontSize = 10.sp,
                            color = BentoTextSecondary,
                            lineHeight = 14.sp
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = onExportRulebook,
                        colors = ButtonDefaults.buttonColors(containerColor = BentoPrimary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("button_export_rulebook_banner")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Export", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                    }
                }
            }
        }

        item {
            GddSectionCard(
                title = "1. Game Overview & Philosophy",
                badge = "PHILOSOPHY",
                content = "Sovereign's Stratagem: Original is a deterministic game of perfect information, spatial control, and dynamic drafting for two players.\n\n" +
                        "Two rival monarchs stare across the fractured plains. Their standing armies are small, but their treasuries are vast. Victory will not go to the ruler with the largest initial force, but to the one who best adapts to the battlefield by buying the right mercenaries at the exact right moment."
            )
        }

        item {
            GddSectionCard(
                title = "2. Components & Board Zones (11x11 Grid)",
                badge = "COMPONENTS",
                content = "• 1 Board: 11x11 Square Grid (Coordinates A–K horizontally, 1–11 vertically).\n" +
                        "• 2 Citadels: Marked 3x3 zones at E1–G3 (Player 1) and E9–G11 (Player 2). Sovereigns must NEVER step outside their Citadel.\n" +
                        "• 1 Frontier (The River): Row 6, the exact middle row.\n" +
                        "• Home Territory: Rows 1–5 for Player 1, Rows 7–11 for Player 2.\n" +
                        "• 18 Base Pieces: 9 White, 9 Black (1 Sovereign, 2 Sentinels, 6 Pikemen per player).\n" +
                        "• 10 Draft Seals: 5 White, 5 Black.\n" +
                        "• 64 Mercenary Pieces: 16 Unit Classes (4 identical pieces per class in the shared Barracks pool)."
            )
        }

        item {
            GddSectionCard(
                title = "3. Starting Formation & Who Plays First",
                badge = "SETUP",
                content = "STARTING FORMATION:\n" +
                        "• Sovereign: Placed at back-center of Citadel (F1 / F11).\n" +
                        "• Sentinels: Placed flanking Sovereign (E1, G1 / E11, G11).\n" +
                        "• Pikemen: Placed on alternating squares of 3rd/9th rows (A3, C3, E3, G3, I3, K3 / A9, C9, E9, G9, I9, K9).\n\n" +
                        "THE BARRACKS:\n" +
                        "Shuffle the 16 Mercenary classes and draw 3 for the shared pool (4 pieces each).\n\n" +
                        "WHO PLAYS FIRST:\n" +
                        "The player with the lowest Elo goes first. If both are equal, the player with fewest recent head-to-head wins plays first. Otherwise, White plays first."
            )
        }

        item {
            GddSectionCard(
                title = "4. Turn Structure & The Draft Economy",
                badge = "TURN STRUCTURE",
                content = "On your turn, you MUST execute exactly ONE of two actions:\n\n" +
                        "ACTION 1: MANEUVER (Move or Capture)\n" +
                        "Move one of your pieces on the board according to its unit rules. Capturing permanently removes the enemy piece from the game. No friendly fire.\n\n" +
                        "ACTION 2: CALL TO ARMS (Draft & Drop)\n" +
                        "1. Discard 1 Draft Seal (5 seals max per game).\n" +
                        "2. Choose 1 available Mercenary piece from the shared Barracks pool (4 pieces per class).\n" +
                        "3. Drop onto any empty square inside your Citadel OR adjacent (3x3 zone) to your Sovereign.\n" +
                        "   * Exception (Assassin): May drop onto any empty square along Row 6 (Frontier) OR onto back ranks of either army (Row 1 or Row 11).\n" +
                        "   * Inquisitor Aura: Neither player may draft-and-drop adjacent to any Inquisitor.\n\n" +
                        "⚠️ INSTANT THREAT RULE:\n" +
                        "A drop is illegal if the enemy Sovereign would be in check after placement for ANY reason (directly by the dropped unit or indirectly providing a screen)."
            )
        }

        item {
            GddSectionCard(
                title = "5. Base Units & Special Mechanics",
                badge = "CORE RULES",
                content = "• 👑 Sovereign (L): Moves 1 square in any direction inside its 3x3 Citadel. Cannot leave Citadel. If attacked only by Falconer, may step into Falconer threat square.\n" +
                        "• 🛡️ Sentinel (P): Jumps 1-2 squares in home territory only. Cannot be pushed onto/past Row 6 by Golem. Cannot swap with Illusionist if Illusionist is on or beyond Row 6.\n" +
                        "• 🗡️ Pikeman (F) -> Veteran (V): Promotes only by actively stepping forward onto Row 6 (Frontier) or beyond—never via Illusionist swap.\n" +
                        "• 🛷 Chariot (R): Moves orthogonally any distance; can be transposed by an Illusionist.\n" +
                        "• 🪤 Illusionist (I): Transposition has unlimited board range (neither in enemy Citadel). Smoke Bomb: Cannot be captured for 1 turn after swap.\n" +
                        "• 🦅 Falconer (T): Jumps 3 squares ortho/diag; cannot capture pieces, exerts check. Cannot deliver solitary checkmate!\n" +
                        "• ⛓️ Inquisitor (Q): 1-turn cooldown. Step of Condemnation holds adjacent pieces for 1 full turn. Regicide: Entering Citadel adjacent to Sovereign wins unless Sovereign can immediately capture it!\n" +
                        "• 🧱 Golem (G): Pushes enemy; crushes if blocked. Cannot push/crush Sovereign; cannot push Sentinel onto/past Row 6.\n" +
                        "• 🌪️ Dervish (W): Leaps 2 squares over intervening piece; Cleave instantly captures adjacent enemy Pikemen/Veterans.\n" +
                        "• 🧛 Necromancer (N): Moves 1-3 squares diagonally. Reanimates captured Pikeman adjacent.\n" +
                        "• 🪓 Zealot (Z): Bloodlust allows bonus move to empty square OR enemy square to chain kill (capture second piece).\n" +
                        "• 🧿 The Mimic / All Mighty (M): Tournament Mimic copies Barracks units (2-turn cooldown); Household All Mighty copies any unit (1-turn cooldown)."
            )
        }

        item {
            GddSectionCard(
                title = "6. Victory, Stalemate, Momentum & Unwinnable Reset",
                badge = "VICTORY & DRAWS",
                content = "1. CHECKMATE (WIN):\n" +
                        "Delivering an inescapable attack to the enemy Sovereign wins the match.\n\n" +
                        "2. REGICIDE (INSTANT WIN):\n" +
                        "An Inquisitor steps into the enemy Citadel adjacent to the enemy Sovereign, provided it is defended or cannot be captured.\n\n" +
                        "3. RESIGNATION / SURRENDER (WIN):\n" +
                        "A player may surrender at any time via the game menu, immediately conceding and updating ratings.\n\n" +
                        "4. STALEMATE (DRAW):\n" +
                        "If a player is not in check and has no legal moves (including drops), the game ends immediately in a Draw by Stalemate.\n\n" +
                        "5. THREEFOLD REPETITION (DRAW):\n" +
                        "If the exact same board position occurs 3 times with the same player to move, an automatic Draw occurs. (Draft seals and Barracks counts are excluded; held piece status is included).\n\n" +
                        "6. 50-MOVE & 80-MOVE LOW MOMENTUM DRAW:\n" +
                        "50 moves without capture, draft, or promotion = Draw. 30 moves without capture/draft/river crossing enters Low Momentum; 80 moves = Automatic Draw.\n\n" +
                        "7. UNWINNABLE GAME RESET (ONCE PER MATCH):\n" +
                        "If both players lack sufficient material to force checkmate and have 0 seals left, seals reset to 5 and Barracks refills."
            )
        }

        item {
            GddSectionCard(
                title = "7. Calibrated Bayesian Elo v2 (CBE-v2) Rating System",
                badge = "RATING SYSTEM",
                content = "Sovereign's Stratagem uses an enhanced Bayesian Elo rating system with dynamic uncertainty:\n\n" +
                        "• Starting Baseline: μ = 1500, σ = 250 (Provisional status for first 10 matches).\n" +
                        "• Scale Factor: S_scale = 340 (calibrated for 11x11 deterministic skill gap).\n" +
                        "• Dynamic Uncertainty: Inactivity expansion τ = 20 / month, contraction factor c = 0.25 (range 35 ≤ σ ≤ 300).\n" +
                        "• Skill Update: K = K_base * (σ / β) * (1 + streak bonus), where K_base = 64, β = 150, K_streak = 1.5 multiplier for 3+ win streaks.\n" +
                        "• Anti-Sandbagging / Positive Streak: Consecutive wins accelerate skill gains while preserving volatility until calibrated.\n" +
                        "• Conservative Rating: Displayed as max(100, round(μ - 2σ)) during provisional matches."
            )
        }
    }
}

@Composable
private fun NotationRulesTab() {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GddSectionCard(
                title = "Sovereign's Stratagem Notation (SSN)",
                badge = "SSN SPEC",
                content = "11x11 Coordinate System: Files A–K, Ranks 1–11.\n\n" +
                        "PIECE CODES:\n" +
                        "• L: Sovereign (Lord) | P: Sentinel (Protector)\n" +
                        "• F: Pikeman (Foot soldier) | V: Veteran\n" +
                        "• C: Cavalry | A: Artillery | R: Chariot | K: Assassin\n" +
                        "• Z: Zealot | S: Ranger | H: Hoplite | B: Mystic (Bishop-like)\n" +
                        "• I: Illusionist | T: Falconer (Traveler) | Q: Inquisitor\n" +
                        "• G: Golem | W: Dervish | N: Necromancer | D: Dragoon\n" +
                        "• M: Mimic / All Mighty (Transformed units keep ° e.g. Q°e6)\n\n" +
                        "CORE SYNTAX:\n" +
                        "• Move: Fe4 (Pikeman to e4)\n" +
                        "• Capture: Axd5 (Artillery captures d5)\n" +
                        "• Drop: K@e5 (Drop Assassin on e5)\n" +
                        "• Promotion: Fe6=V (Pikeman promotes to Veteran on Row 6)\n" +
                        "• Check (+), Checkmate/Regicide (#), Draw (= or 1/2-1/2)\n\n" +
                        "SPECIAL ABILITY SYNTAX:\n" +
                        "• Illusionist Swap: I<>e4\n" +
                        "• Ranger Volley: S!xc5 (5 squares orthogonal, clear LOS)\n" +
                        "• Zealot Bloodlust / Chain Kill: Zxd5>>e6 (Sprint) or Zxd5>>xxe6 (Chain kill)\n" +
                        "• Golem Push / Crush: Ge4/Fd5-d6 or GxFd5\n" +
                        "• Dervish Cleave: Wd5*xc4,xe4\n" +
                        "• Necromancer Reanimate: N+Fe4\n" +
                        "• Dragoon Impale: Dxd5d6\n" +
                        "• Mimic Transform: Me5»Q°, M«Q°e5, Q°e6"
            )
        }

        item {
            GddSectionCard(
                title = "Official Match Metadata & SS-FEN",
                badge = "SS-FEN",
                content = "Standard SS-FEN for 11x11 Grid with 18 Base Units:\n\n" +
                        "STARTING SS-FEN:\n" +
                        "4plp4/11/f1f1f1f1f1f/11/11/11/11/11/F1F1F1F1F1F/11/4PLP4 [4I4A4K] 5 5 b - 0 1\n\n" +
                        "BREAKDOWN:\n" +
                        "• Row 11: 4 empty, Sentinel (p), Sovereign (l), Sentinel (p), 4 empty (4plp4)\n" +
                        "• Row 10: 11 empty (11)\n" +
                        "• Row 9: Alternating Black Pikemen (f1f1f1f1f1f) — 6 pieces\n" +
                        "• Rows 8–4: 11 empty each (11/11/11/11/11)\n" +
                        "• Row 3: Alternating White Pikemen (F1F1F1F1F1F) — 6 pieces\n" +
                        "• Row 2: 11 empty (11)\n" +
                        "• Row 1: 4 empty, Sentinel (P), Sovereign (L), Sentinel (P), 4 empty (4PLP4)\n" +
                        "• [4I4A4K]: Shared Barracks Pool\n" +
                        "• 5 5: White & Black Draft Seals\n" +
                        "• w/b: Active Turn"
            )
        }
    }
}

@Composable
private fun GddHeaderCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = BentoSurface),
        border = BorderStroke(1.dp, BentoBorder),
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "👑 SOVEREIGN’S STRATAGEM: ORIGINAL",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Black,
                    color = BentoPrimary
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(BentoPrimaryContainer)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "ORIGINAL",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = BentoPrimary
                    )
                }
            }
            Text(
                text = "By TONMOY KS (MAHIDUL ISLAM TONMOY) • August 26, 2026",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = BentoTextSecondary,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

@Composable
private fun GddSectionCard(
    title: String,
    badge: String,
    content: String
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = BentoSurface),
        border = BorderStroke(1.dp, BentoBorder),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Black,
                    color = BentoPrimaryDark
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(BentoPrimaryContainer)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = badge,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = BentoPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = BentoBorderLight, thickness = 0.5.dp)
            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = content,
                fontSize = 11.5.sp,
                color = BentoTextPrimary,
                lineHeight = 17.sp
            )
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accentColor: Color = BentoPrimary,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = BentoSurface),
        border = BorderStroke(1.dp, BentoBorder),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = title,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.5.sp,
                    color = accentColor
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            content()
        }
    }
}
