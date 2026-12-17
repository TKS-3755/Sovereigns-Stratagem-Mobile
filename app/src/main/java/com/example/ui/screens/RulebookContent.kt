package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast

fun exportRulebook(context: Context) {
    try {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val clip = ClipData.newPlainText("Sovereign's Stratagem Rulebook", OFFICIAL_FULL_RULEBOOK_TEXT)
        clipboard?.setPrimaryClip(clip)

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Sovereign's Stratagem: Complete Official Rulebook")
            putExtra(Intent.EXTRA_TEXT, OFFICIAL_FULL_RULEBOOK_TEXT)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Download / Export Rulebook"))
        Toast.makeText(context, "Rulebook copied to clipboard & opened export sheet!", Toast.LENGTH_SHORT).show()
    } catch (_: Exception) {
        Toast.makeText(context, "Rulebook copied to clipboard!", Toast.LENGTH_SHORT).show()
    }
}

val OFFICIAL_FULL_RULEBOOK_TEXT: String = """
# 👑 SOVEREIGN’S STRATAGEM: ORIGINAL
**The Official Rulebook & Game Design Document (v5.2)**
*A Deterministic Strategy Game of Perfect Information, Spatial Control, and Dynamic Drafting*

---

> "Two rival monarchs stare across the fractured plains. Their standing armies are small, but their treasuries are vast. Victory will not go to the ruler with the largest initial force, but to the one who best adapts to the battlefield by buying the right mercenaries at the exact right moment."

---

## 📦 1. Components & Physical Manifest
* 1 Board: 11×11 square grid (121 total squares), labeled files A–K horizontally and ranks 1–11 vertically.
* 3 Bordered Structures:
  - White Citadel: Marked 3×3 square zone at the center-rear (Squares E1–G3).
  - Black Citadel: Marked 3×3 square zone at the center-rear (Squares E9–G11).
  - The Frontier (The River): Central horizontal line (Rank 6).
* 18 Base Pieces (9 White, 9 Black):
  - 1 Sovereign (Lord / King)
  - 2 Sentinels (Protectors / Homeland Guards)
  - 6 Pikemen (Foot Soldiers / Vanguard)
* 10 Draft Seals: Wooden tokens (5 White, 5 Black).
* 64 Mercenary Pieces: 16 Unit Classes (4 identical pieces per class in the shared Barracks pool).
* 16 Mercenary Codex Reference Cards.

---

## 🗺️ 2. The Battlefield & Spatial Zones
* The Citadels (Safeholds): E1–G3 (White) and E9–G11 (Black). Sovereigns must NEVER leave their 3×3 Citadel.
* The Frontier (The River): Row 6, the exact middle row. Stepping onto or crossing Row 6 triggers promotions and allows Assassin drops.
* Home Territory: Rows 1–5 for White, Rows 7–11 for Black.

---

## ♟️ 3. Game Setup & Initial State
1. Starting Formation:
   - Sovereign (L): F1 (White), F11 (Black).
   - Sentinels (P): E1, G1 (White), E11, G11 (Black).
   - Pikemen (F): Alternating 3rd/9th rank squares: A3, C3, E3, G3, I3, K3 (White); A9, C9, E9, G9, I9, K9 (Black).
2. The Barracks Draft Pool:
   - 3 Mercenary classes are randomly drawn to form the shared Barracks pool (4 pieces each).
3. The Treasury:
   - Each player receives 5 Draft Seals.
4. Turn Priority:
   - Lowest Elo player goes first; if tied, player with fewer recent head-to-head wins; otherwise White goes first.

---

## ⚙️ 4. Turn Structure & Economy
On your turn, you MUST execute exactly ONE of two actions:

### Action 1: Maneuver (Move or Capture)
- Move one friendly piece according to its rules.
- Capture by Replacement: Permanently removes the enemy piece from the match. No friendly fire.

### Action 2: Call to Arms (Draft & Drop)
1. Discard 1 Draft Seal (max 5 per match).
2. Select 1 available piece from the shared Barracks pool.
3. Drop onto any empty square inside your Citadel OR adjacent (3×3 zone) to your Sovereign.
   - Exception (Assassin): May drop onto any empty square along Row 6 (The Frontier).
   - Inquisitor Aura: Neither player may drop adjacent to an active Inquisitor.
4. Instant Threat Rule: A dropped unit cannot immediately deliver Check on the turn it is placed.

---

## 🛡️ 5. Unit Codex (Base & Mercenaries)

### Base Units
* 👑 Sovereign (L): Moves 1 square in any direction inside 3×3 Citadel. Never steps outside. Loss = defeat.
* 🛡️ Sentinel (P): Jumps 1–2 squares orthogonally/diagonally in home territory only. Never steps on Row 6+. Cannot swap with Illusionist.
* 🗡️ Pikeman (F): Moves 1 straight forward, captures 1 diagonally forward. Promotes to Veteran upon actively stepping onto Row 6+.
* ⚔️ Veteran (V): Hardened Pikeman. Moves & captures 1 square forward, 1 diagonally forward, and 1 square horizontally left/right.

### Mercenary Roster
* 🐎 Cavalry (C): Moves in 'L' shape (2 ortho, 1 perp). Jumps over all pieces.
* 💥 Artillery (A): Moves orthogonally. Captures by jumping over exactly 1 piece (Screen) to strike enemy.
* 🛷 Chariot (R): Moves orthogonally any distance. Cannot jump. Immune to Illusionist swap.
* 🥷 Assassin (K): Moves 1 ortho or 2 diag. Can drop directly onto Row 6 during Call to Arms.
* 🪓 Zealot (Z): Moves 1 diag. Bloodlust: On capture, immediately moves 1 additional square in any direction.
* 🏹 Ranger (S): Moves 1 square in any direction. Volley (!x): Captures enemy exactly 5 squares away orthogonally without moving (clear LOS).
* 🛡️ Hoplite (H): Moves 1 forward or 1 horizontal. Shield Wall: Immune to captures from directly in front.
* 🦉 Mystic (B): Moves diagonally. If swapped by an Illusionist, gains an immediate free bonus move.
* 🪤 Illusionist (I): Swaps places with friendly unit in 5×5 zone (neither in enemy Citadel). Cannot capture or check. Sentinels, Chariots, Inquisitors, base Mimics immune.
* 🦅 Falconer (T): Jumps exactly 3 squares ortho or diag. Cannot capture pieces, but can threaten/check enemy Sovereign.
* ⛓️ Inquisitor (Q): Moves 1 square. Cannot move on turn after moving. All adjacent pieces lose abilities and cannot move for 1 full turn.
* 🧱 Golem (G): Moves 1 ortho. Push (/): Shoves enemy 1 square backward; if blocked by piece or edge, crushes and captures it.
* 🌪️ Dervish (W): Jumps exactly 2 squares horizontally/vertically. Cleave (*): Instantly captures all adjacent enemy Pikemen/Veterans upon landing.
* 🧛 Necromancer (N): Moves 3 diag. Raise Vanguard (+): Revives a captured Pikeman adjacent to itself without moving (max 6 on board).
* 🏇 Dragoon (D): Moves 3 ortho without jumping. Impale: Charges through 1–2 enemy pieces, capturing them and landing on the empty 3rd square behind them.
* 🧿 Mimic / All Mighty (M): Base moves 1 ortho. Tournament Mimic copies Barracks units (2 turns stationary). Household All Mighty banned in tournaments.

---

## 🏆 6. Victory, Draws & Momentum
1. Checkmate: Inescapable threat to enemy Sovereign wins.
2. Complete Immobilization: Player with no legal moves loses (if opponent can move).
3. Threefold Repetition: Exact same position 3 times = Draw.
4. 50-Move Rule: 50 moves without capture, promotion, or draft = Claimable Draw.
5. 80-Move Low Momentum Rule: 30 moves without capture, draft, or Frontier crossing enters Low Momentum; 80 moves = Automatic Draw.
6. Unwinnable Game Reset: If insufficient material and 0 seals left, seals reset to 5 and Barracks refilled (once per match).

---

## 📝 7. Sovereign's Stratagem Notation (SSN) & FEN
- Move: Fe4 | Capture: Axd5 | Drop: K@e5 | Promotion: Fe6=V
- Special: I<>e4 (Swap), S!xc5 (Volley), Zxd5>>e6 (Bloodlust), Ge4/Fd5-d6 (Push), Wd5*xc4 (Cleave), N+Fe4 (Revive), Dxd5d6 (Impale), Me5»Q° (Mimic)
- Starting SS-FEN: 4plp4/11/f1f1f1f1f1f/11/11/11/11/11/F1F1F1F1F1F/11/4PLP4 [4I4A4K] 5 5 b - 0 1
""".trimIndent()
