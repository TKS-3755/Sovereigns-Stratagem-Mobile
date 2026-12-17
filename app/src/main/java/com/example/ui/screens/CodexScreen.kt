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
                            text = "Sovereign's Stratagem • Official 21x21 Expansion",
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
                    text = { Text("22 Units", fontWeight = FontWeight.Bold, fontSize = 11.5.sp) }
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
                content = "Sovereign's Stratagem: Official Edition is a deterministic game of perfect information, spatial control, dynamic drafting, and cyclic river tides for two players.\n\n" +
                        "Two rival monarchs stare across the fractured 21x21 plains. Their standing armies are disciplined, and their treasuries are vast. Victory will not go to the ruler with the largest brute force, but to the one who best adapts to the battlefield by buying the right mercenaries at the exact right moment and mastering the cyclic Frontier River Tides."
            )
        }

        item {
            GddSectionCard(
                title = "2. Components & Board Zones (21x21 Grid)",
                badge = "COMPONENTS",
                content = "• 1 Board: 21x21 Square Grid (Files A–U horizontally, Ranks 1–21 vertically; center File K).\n" +
                        "• 2 Citadels (Safeholds): Marked 5x5 zones at I1–M5 (White) and I17–M21 (Black). Sovereigns must NEVER step outside their 5x5 Citadel.\n" +
                        "• 1 Frontier (The River): The exact middle 3 rows — Rows 10, 11, and 12.\n" +
                        "• Home Territory: Rows 1–9 for White, Rows 13–21 for Black.\n" +
                        "• 48 Base Pieces: 24 White, 24 Black (1 Sovereign, 2 Sentinels, 21 Pikemen per player).\n" +
                        "• 16 Draft Seals: 8 White, 8 Black.\n" +
                        "• 72 Mercenary Pieces: 18 Mercenary Classes (17 Standard Tournament Units + 1 Shapeshifter, 4 identical pieces per class in the shared 4-class Barracks)."
            )
        }

        item {
            GddSectionCard(
                title = "3. Starting Formation & Who Plays First",
                badge = "SETUP",
                content = "THE STARTING FORMATION (24 BASE UNITS PER PLAYER):\n" +
                        "• Sovereign (M): Dead-center back rank of Citadel (K1 / K21).\n" +
                        "• Sentinels (E): Flanking the Sovereign (J1, L1 / J21, L21).\n" +
                        "• Alternating Dual-Row Pikemen (21 per side):\n" +
                        "  - White Row 2 (even files B,D,F,H,J,L,N,P,R,T) & Row 3 (odd files A,C,E,G,I,K,M,O,Q,S,U).\n" +
                        "  - Black Row 20 (even files) & Row 19 (odd files).\n" +
                        "  - Shielded Center File: K3 & K19 begin occupied by Pikemen while K2 & K20 stay open, preventing immediate central-file checks.\n\n" +
                        "THE BARRACKS (4-CLASS DRAFT POOL):\n" +
                        "• Official / Tournament Mode: Uses The Mimic (The All Mighty excluded).\n" +
                        "• Household / Casual Mode: Enables The All Mighty.\n" +
                        "Draw 4 Mercenary classes (4 pieces each = 16 mercenaries total; default: Cavalry, Artillery, Ranger, Commander).\n\n" +
                        "THE TREASURY & TURN ORDER:\n" +
                        "Each player begins with 8 Draft Seals. In Online/Official play, the lower-Elo player plays White first (ties broken by fewest recent head-to-head wins, otherwise White)."
            )
        }

        item {
            GddSectionCard(
                title = "4. Frontier River Tides (Mandatory Core Rule)",
                badge = "RIVER TIDES",
                content = "Frontier River Tides across Rows 10–12 are a permanent, zero-RNG core rule in every match:\n\n" +
                        "• Plies 0–29 — Calm Opening: Standard River rules for the first 15 full moves.\n" +
                        "• Ply 30+ — Infinite 100-Ply Cycle (20 plies per phase):\n" +
                        "  1. Buff A — Tailwind Relay (Plies 30–49, +100k): Occupying any Frontier square with a non-condemned friendly unit unlocks Call to Arms Draft Drops onto orthogonally adjacent empty River squares. Veterans on Rows 10–12 gain 1-step backward diagonal agility (move & capture).\n" +
                        "  2. Nerf A — Quicksand Mire (Plies 50–69, +100k): Unbraced units starting their turn on Rows 10–12 are capped to max 1-step movement and cannot fire Artillery screen shots or Ranger Volleys from the River.\n" +
                        "  3. Buff B — Golden Tide (Plies 70–89, +100k): Unpromoted Pikemen on Rows 10–12 fight with Veteran 1-step horizontal movement & capture. The first Frontier capture or promotion per faction per cycle awards +1 Draft Seal (max 8).\n" +
                        "  4. Nerf B — Frostlock Current (Plies 90–109, +100k): Unbraced units on Rows 10–12 have active special abilities suppressed, and all Draft Drops onto Rows 10–12 (including Assassin & Tailwind drops) are blocked.\n" +
                        "  5. Calm Ebbing Break (Plies 110–129, +100k): 20-ply neutral calm interval before Tailwind Relay resumes.\n\n" +
                        "COMMANDER BRACE COUNTERPLAY: Allies (and the Commander itself) inside a friendly Commander's 3x3 Brace Aura ignore Quicksand Mire and Frostlock Current (unless condemned or Inquisitor-adjacent)."
            )
        }

        item {
            GddSectionCard(
                title = "5. Turn Structure & Drop Rules",
                badge = "TURN STRUCTURE",
                content = "On each turn, the active player executes ONE of two actions:\n\n" +
                        "ACTION 1: MANEUVER (Move, Capture, or Special Skill)\n" +
                        "Move one piece, execute a stationary skill (Ranger Volley, Necromancer Raise, Sapper Plant/Detonate, Commander Command Step, Mimic Shapeshift), or Illusionist Swap. Captured pieces are permanently removed (no friendly fire).\n\n" +
                        "ACTION 2: CALL TO ARMS (Draft & Drop)\n" +
                        "Spend 1 Draft Seal (8 max unless replenished) to place an available Mercenary onto an empty square:\n" +
                        "• Standard Drops: Any empty square inside your 5x5 Citadel OR 3x3 adjacent to your Sovereign (plus Assassin infiltration or Tailwind Relay River squares).\n" +
                        "• Instant Threat Rule: Drops that place the enemy Sovereign in immediate check (directly or as an Artillery Screen) are illegal.\n" +
                        "• Aura & Hazard Locks: Drops cannot land adjacent to any Inquisitor, on an active Sapper Mine, or on Rows 10–12 during Frostlock Current."
            )
        }

        item {
            GddSectionCard(
                title = "6. The Base Units (Always in Play)",
                badge = "BASE UNITS",
                content = "• 👑 The Sovereign (M): Moves/captures 1 square any direction; strictly confined inside 5x5 Citadel (I1–M5 / I17–M21). Cannot swap with Illusionist unless Illusionist is inside its own Citadel.\n\n" +
                        "• 🛡️ The Sentinel (E): Moves/captures 1–2 squares diagonally or orthogonally (cannot jump). Sworn to Home Territory (Rows 1–9 / 13–21); can never step onto Frontier Rows 10–12, be pushed/shifted there, or transpose beyond Home Territory.\n\n" +
                        "• 🗡️ The Pikeman (P) -> Veteran (V): Moves 1 square straight forward; captures 1 square diagonally forward. Promotes permanently to Veteran (V) upon reaching Frontier Rows 10–12 or beyond, gaining 1-step horizontal move/capture (and 1-step backward diagonal agility on the River during Tailwind Relay)."
            )
        }

        item {
            GddSectionCard(
                title = "7A. Barracks Roster: Classes 1–9",
                badge = "MERCENARIES I",
                content = "1. 🐎 Cavalry (C): Knight L-leap (2+1), jumping over pieces & mid-path mines.\n" +
                        "2. 💥 Artillery (A): Slides orthogonally; captures only by jumping over exactly 1 intervening Screen piece (blocked if unbraced in Mire/Frostlock).\n" +
                        "3. 🛷 Chariot (R): Slides orthogonally any unobstructed distance.\n" +
                        "4. 🥷 Assassin (K): Moves 1 ortho or 1–2 diag unblocked. May also Draft Drop on Row 1/21 or Frontier Rows 10–12 (outside Frostlock/Inquisitor auras).\n" +
                        "5. 🪓 Zealot (Z): Moves 1 diag. Bloodlust: upon capture, optionally steps 1 square any direction (empty move or chain kill).\n" +
                        "6. 🏹 Ranger (S): Moves 1 any dir. Stationary Volley: eliminates an enemy 5 squares orthogonally with clear LOS.\n" +
                        "7. 🛡️ Hoplite (H): Moves 1 forward or sideways. Frontal Shield Wall: immune to direct frontal vertical captures unless condemned.\n" +
                        "8. 🦉 Mystic (B): Slides diagonally any distance. Gains an immediate free bonus move when transposed by an Illusionist.\n" +
                        "9. 🪤 Illusionist (I): Unlimited-range friendly swap (respecting enemy Citadel, Sovereign/Sentinel, Inquisitor & base Mimic locks) + 1-turn Smoke immunity."
            )
        }

        item {
            GddSectionCard(
                title = "7B. Barracks Roster: Classes 10–18",
                badge = "MERCENARIES II",
                content = "10. 🦅 Falconer (T): Jumps 3 squares ortho/diag; exerts Check without capturing (cannot deliver solitary checkmate).\n" +
                        "11. ⛓️ Inquisitor (Q): Moves 1 any dir (1-turn cooldown). Condemns 3x3 neighbors for 1 turn, blocks Drops/Mines/Brace, and wins by Regicide in enemy Citadel unless Sovereign captures immediately.\n" +
                        "12. 🧱 Golem (G): Moves 1 ortho; pushes enemy 1 square away (crushes against edge/obstacle or triggers enemy mines; blocked by Commander Brace).\n" +
                        "13. 🌪️ Dervish (W): Leaps 2 ortho to empty square; Cleaves all adjacent enemy Pikemen/Veterans.\n" +
                        "14. 🧛 Necromancer (N): Slides 1–3 diag; stationary Raise revives a fallen Pikeman adjacent (up to 21 Pikemen/Veterans on board).\n" +
                        "15. 🏇 Dragoon (D): Charges 3 ortho to empty square, impaling up to 2 enemies along the path.\n" +
                        "16. 🔧 Sapper (X): Steps 1 any dir. Stationary Plant Mine places visible non-Citadel mine (max 2/faction) capturing movers/Golem victims (enemy Sappers safely defuse). Stationary Detonate Mine clears 3x3 enemy Pikemen/Veterans (sparing Braced units).\n" +
                        "17. 🚩 Commander (O): Moves 1 ortho or 1–2 diag unblocked. Passive 3x3 Brace Aura shields allies/self from Mire, Frostlock, Golem Slam, & Shrapnel. Stationary Command Step shifts ally within 2 sq by 1 empty step.\n" +
                        "18. 🧿 The Mimic (U) / The All Mighty (M): Base 1 ortho (no Sovereign capture/check). Tournament Mimic shifts into Barracks classes (2-turn cooldown); Household All Mighty copies nearly any unit (1-turn cooldown)."
            )
        }

        item {
            GddSectionCard(
                title = "8. Victory, Stalemate, Momentum & Reset",
                badge = "VICTORY & DRAWS",
                content = "• CHECKMATE / REGICIDE / RESIGNATION / TIMEOUT: Wins the match.\n" +
                        "• STALEMATE: Automatic draw if active player is not in check and has no legal maneuvers or drops.\n" +
                        "• THREEFOLD REPETITION: Automatic draw when the exact canonized board state (pieces, seals, Barracks pool, timers, smoke, mines, Tide phase/claims) repeats 3 times.\n" +
                        "• 50-MOVE & 80-MOVE LOW MOMENTUM: Claimable draw at 50 full moves without capture/promotion/draft; automatic draw at 80 full moves in Low Momentum.\n" +
                        "• UNWINNABLE GAME RESET (ONCE PER MATCH): If both sides hold 0 Draft Seals and insufficient mating material remains, seals reset to 8 and the 4-class Barracks refills to 4."
            )
        }

        item {
            GddSectionCard(
                title = "9. Calibrated Bayesian Elo v2 (CBE-v2) Rating System",
                badge = "RATING SYSTEM",
                content = "Sovereign's Stratagem uses an enhanced Bayesian Elo rating system with dynamic uncertainty:\n\n" +
                        "• Starting Baseline: μ = 1500, σ = 250 (Provisional status for first 10 matches).\n" +
                        "• Scale Factor: S_scale = 340 (calibrated for 21x21 deterministic skill gap).\n" +
                        "• Dynamic Uncertainty: τ = 20 / month expansion, contraction factor c = 0.25 (35 ≤ σ ≤ 300).\n" +
                        "• Skill Update: K = K_base * (σ / β) * (1 + streak bonus), K_base = 64, β = 150, accelerated on 3+ win streaks."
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
                content = "21x21 Coordinate System: Files A–U (center File K), Ranks 1–21 (Frontier Rows 10–12).\n\n" +
                        "PIECE CODES:\n" +
                        "• M: Sovereign | E: Sentinel | P / F: Pikeman | V: Veteran\n" +
                        "• C: Cavalry | A: Artillery | R: Chariot | K: Assassin\n" +
                        "• Z: Zealot | S: Ranger | H: Hoplite | B: Mystic\n" +
                        "• I: Illusionist | T: Falconer | Q: Inquisitor\n" +
                        "• G: Golem | W: Dervish | N: Necromancer | D: Dragoon\n" +
                        "• X: Sapper | O: Commander\n" +
                        "• U / M: The Mimic / All Mighty (Transformed units keep ° e.g. Q°k11)\n\n" +
                        "CORE SYNTAX:\n" +
                        "• Move: Fk4 (Pikeman to k4)\n" +
                        "• Capture: Axk11 (Artillery captures k11)\n" +
                        "• Drop: *K@k11 (Drop Assassin on k11)\n" +
                        "• Promotion: Fk10=V (Pikeman promotes to Veteran on Row 10)\n" +
                        "• Check (+), Checkmate/Regicide (#), Draw (= or 1/2-1/2)\n\n" +
                        "SPECIAL ABILITY SYNTAX:\n" +
                        "• Illusionist Swap: I(k4)<->k9\n" +
                        "• Ranger Volley: S!xk15 (5 squares orthogonal, clear LOS)\n" +
                        "• Zealot Bloodlust / Chain Kill: Zxj10>>k11 (Sprint) or Zxj10>>xk11 (Chain kill)\n" +
                        "• Golem Push / Crush: G>k10-k11 or GxFk11\n" +
                        "• Dervish Cleave: Wk11(xj11,xl11)\n" +
                        "• Necromancer Reanimate: N+F@j4\n" +
                        "• Dragoon Impale: Dxk10,xk11k12\n" +
                        "• Sapper Mine / Detonate: X+m@k11 | X*k11(x2)\n" +
                        "• Commander Command Step: O>k10-k11\n" +
                        "• Mimic Transform: Mk5»O°, M«O°k5"
            )
        }

        item {
            GddSectionCard(
                title = "Official Match Metadata & SS-FEN",
                badge = "SS-FEN",
                content = "Canonical SS-FEN for 21x21 Grid, 48 Base Units, 4 Barracks Classes, 8 Seals & Hidden State Tags:\n\n" +
                        "FORMAT:\n" +
                        "[Pool] WhiteSeals BlackSeals Turn CanonTags HalfMove FullMove/Rows21..1\n\n" +
                        "EXAMPLE STARTING SS-FEN:\n" +
                        "[4C4A4S4O] 8 8 W - 0 1/9eme9/1p1p1p1p1p1p1p1p1p1p1/p1p1p1p1p1p1p1p1p1p1p/21/21/21/21/21/21/21/21/21/21/21/21/21/21/21/P1P1P1P1P1P1P1P1P1P1P/1P1P1P1P1P1P1P1P1P1P1/9EME9\n\n" +
                        "CANONIZED HIDDEN STATE TAGS (FIELD 5):\n" +
                        "• C[id:t]: Sorted Inquisitor condemnation timers\n" +
                        "• I[id:t]: Sorted Inquisitor move cooldown timers\n" +
                        "• B[coord]: Pending Mystic post-swap bonus move\n" +
                        "• S[coord:t]: Illusionist smoke shield turns remaining\n" +
                        "• M[coordF]: Sorted active Sapper mines (e.g. k11W,m12B)\n" +
                        "• P[ply]: Current ply counter for mandatory cyclic Frontier Tides\n" +
                        "• G[claims]: Sorted Golden Tide seal-grant claims\n" +
                        "• H[0]: Present in Household All Mighty mode\n" +
                        "• X[coord:Type:stat:promo]: Sorted transformed/stationary/promoted piece flags"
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
                    text = "👑 SOVEREIGN’S STRATAGEM: OFFICIAL",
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
                        text = "21×21",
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
