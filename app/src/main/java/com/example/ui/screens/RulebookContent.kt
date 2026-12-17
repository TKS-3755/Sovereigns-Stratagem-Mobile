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
**A Game of Perfect Information, Spatial Control, and Dynamic Drafting**
*Two rival monarchs stare across the fractured plains. Their standing armies are small, but their treasuries are vast. Victory will not go to the ruler with the largest initial force, but to the one who best adapts to the battlefield by buying the right mercenaries at the exact right moment.*

---

### 📦 Components
*   **1 Board** (11x11 Grid)
*   **3 Bordered Structures** (2 thematically colored 3x3 box Citadels and a 1x11 Frontier line, allowing for rule-bending custom games)
*   **18 Base Pieces** (9 White, 9 Black: 1 Sovereign, 2 Sentinels, 6 Pikemen per player)
*   **10 Draft Seals** (Wooden tokens: 5 White, 5 Black)
*   **64 Mercenary Pieces** (16 Unit Classes, 4 identical pieces per class)
*   **16 Mercenary Reference Cards and 1 Rule/Reference Book** (Explaining movement/abilities for each class and a Ruleset guide)

---

### 🗺️ The Battlefield & Spatial Zones
The game is played on an **11x11 square grid**. Coordinates run A-K horizontally, 1-11 vertically.

*   **The Citadels (Safehold):** A marked 3x3 zone at the center-rear of each player’s side (Squares E1-G3 for Player 1; E9-G11 for Player 2).
*   **The Frontier (The River):** The exact middle row (Row 6).
*   **Home Territory:** Rows 1-5 for Player 1, Rows 7-11 for Player 2.

---

### ♟️ Game Setup

**1. The Starting Formation**
Unlike Chess, the board starts sparse. Each player sets up their Base Units:
*   **Sovereign:** Placed at the back-center of the Citadel (F1 / F11).
*   **Sentinels:** Placed flanking the Sovereign (E1, G1 / E11, G11).
*   **Pikemen:** Placed on alternating squares of the 3rd/9th rows (A3, C3, E3, G3, I3, K3 / A9, C9, E9, G9, I9, K9).

**2. The Barracks (The Draft Pool)**
Select the active Mercenary pool for the match using the chosen game mode:
*   **Official / Tournament Mode:** Uses **The Mimic** (The Almighty is excluded).
*   **Household / Casual Mode:** May enable **The Almighty** in place of The Mimic.

Draw **3 Mercenary Reference Cards at random** from the 16-card deck and place them face-up beside the board. *(In tabletop play, the starting player shuffles the face-down deck and the opponent draws 3 cards; in digital play, 3 are selected randomly via RNG.)*
Gather the physical pieces for these 3 chosen classes and place them near the cards. **There are exactly 4 pieces of each chosen Mercenary class available.** This is a shared pool. If a unit class runs out of pieces, no more can be drafted.

**3. The Treasury**
Each player receives exactly **5 Draft Seals**.

**4. Who Plays First**
*   **Online / Official OTB Rule:** The player with the lowest Elo goes first. If both players are equal in Elo, the player with the fewest wins against the other in recent matches plays first. If none of these conditions apply, White plays first.
*   **Casual / Digital Play:** Players may choose who moves first (default: White).

---

### ⚙️ Turn Structure
On each turn, the active player MUST take ONE of two actions:

#### Action 1: Maneuver (Move or Capture)
Move one of your pieces already on the board according to its specific movement rules.
*   **Capture by Replacement:** If you land on a square occupied by an enemy piece, the enemy is captured and **permanently removed from the game**. (They do not return to the Barracks).
*   **No Friendly Fire:** You cannot move into a square occupied by your own piece.

#### Action 2: Call to Arms (Draft & Drop)
Discard **1 Draft Seal** to the box. Choose one available Mercenary piece from the shared Barracks pool and **Drop** it onto an empty square on the board.
*   **The Drop Rule:** You may drop the drafted unit onto **any empty square inside your Citadel**, OR onto **any empty square adjacent (in a 3×3 zone, even if the Sovereign stands on the Citadel edge) to your own Sovereign**. *(Drops can only target empty squares and can never capture an enemy piece on placement).*
*   **Instant Threat (No Check on Drop):** A drop is **illegal** if the enemy Sovereign would be attacked/in check after the placement **for any reason**—whether directly by the dropped unit or indirectly (such as providing a Screen for an Artillery piece).
*   **Inquisitor Restriction:** Neither player may drop a piece onto a square adjacent to any Inquisitor.
*   *Note: Because you only have 5 Draft Seals, you can only use this action 5 times per game (unless an Unwinnable Game reset occurs). Spend them wisely.*

---

### 🛡️ The Base Units (Always in play)

*   **👑 The Sovereign (The King)**
    *   **Movement:** 1 square in any direction (orthogonal or diagonal). Cannot transpose with an Illusionist unless the Illusionist is inside the player's own Citadel (then it can).
    *   **Restriction:** The Sovereign may **never** leave their 3x3 Citadel.
    *   **Check, Checkmate & Stalemate (Standard Chess Rules):**
        *   **Check:** When a Sovereign is under direct attack, the player must resolve the threat on their next turn (move the Sovereign, block, capture the attacker, or drop a shielding piece onto an empty square).
        *   **Checkmate (Win Condition):** If the Sovereign is in check and has no legal moves or responses (including legal Maneuvers or legal Call-to-Arms drops) to escape or neutralize the threat, the game ends immediately in **Checkmate** and the attacking player wins. *(The Sovereign is never physically captured. Note the Falconer exception: a Falconer cannot deliver the final mating check on its own).*
        *   **Stalemate (Draw Condition):** If the active player is **not** in check and has **no legal moves** (no legal Maneuvers, and either 0 Draft Seals remaining or no legal Drops), the game ends immediately in a **Draw by Stalemate**.

*   **🛡️ The Sentinel (The Guards)**
    *   **Movement:** 1 to 2 squares diagonally and orthogonally. It **jumps** over any intervening piece.
    *   **Restriction:** Sentinels are sworn to homeland defense. They may **never** step onto the Frontier (Row 6) or cross into enemy territory, nor can they be pushed onto or past the Frontier by a Golem. This piece cannot transpose with an Illusionist if the illusionist is beyond or on the frontier.

*   **🗡️ The Pikeman (The Vanguard)**
    *   **Movement:** Moves 1 square straight forward.
    *   **Capture:** Captures 1 square diagonally forward.
    *   **Spatial Buff (Promotion):** A Pikeman becomes a **Veteran** only by executing a standard forward Maneuver step onto the Frontier (Row 6) or beyond. It may now also move *and* capture 1 square horizontally left or right. (If a Veteran reaches the final row of the board, it can only move/capture horizontally).

---

### ⚔️ The Barracks Roster (Randomized Variability)
*In every game, 3 of these 16 will be randomly selected for the shared Barracks.*

**1. 🐎 Cavalry (Flanker)**
*   Moves in an "L" shape (2 squares orthogonally, then 1 square to the side). It jumps over all intervening pieces.

**2. 💥 Artillery (Siege Weapon)**
*   Moves orthogonally any number of empty squares.
*   *Capture Rule (Xiangqi Cannon):* To capture, it **must jump over exactly one piece** (friend or foe, known as the "Screen") along that orthogonal line and capture an enemy piece at **any distance behind the Screen** (provided all squares between the Screen and the target enemy piece are empty). It cannot capture without a Screen.

**3. 🛷 Chariot (Line Breaker)**
*   Moves orthogonally any number of empty squares. Cannot jump. *(Can be transposed by an Illusionist).*

**4. 🥷 Assassin (Infiltrator)**
*   Moves either exactly 1 square orthogonally or 2 squares diagonally.
*   *Unique Ability:* When recruited via *Call to Arms*, in addition to standard drop squares (your Citadel or adjacent to your Sovereign), you may drop the Assassin onto **any empty square in the Frontier (Row 6)**, OR onto **any empty square in the back ranks of either army (Row 1 or Row 11 only)**.
    *   *(Standard drop rules still apply: it cannot be dropped adjacent to an Inquisitor, and the drop cannot result in an immediate check on the enemy Sovereign. Dropping adjacent to non-Inquisitor pieces is allowed).*

**5. 🪓 Zealot (Berserker)**
*   Moves exactly 1 square diagonally.
*   *Unique Ability (Bloodlust / Chain Kill):* If a Zealot's Maneuver results in a capture, you may optionally immediately move the Zealot **1 additional square in any direction (3x3 range)** onto an empty square (including the square it just left) **or onto an enemy-occupied square to chain kill** (capturing a second piece). It cannot step onto a square occupied by a friendly piece.

**6. 🏹 Ranger (Sniper)**
*   Moves exactly 1 square in any direction.
*   *Unique Ability (Volley):* As your Maneuver action, the Ranger may capture an enemy piece exactly 5 squares away orthogonally *without moving*. Remove the enemy piece; the Ranger stays where it is. It cannot jump over a piece to do this (line of sight must be clear).

**7. 🛡️ Hoplite (Phalanx)**
*   Moves exactly 1 square straight forward or 1 square horizontally.
*   *Unique Ability (Shield Wall):* The Hoplite **cannot be captured from the front** ("front" is the square directly ahead of it toward the enemy side). It must be flanked from the side, attacked from the rear, or struck by diagonal attacks.

**8. 🦉 Mystic (Spellweaver)**
*   Moves diagonally any number of empty squares.
*   *Unique Ability:* If an Illusionist transposes with a Mystic, the Mystic gets an **immediate, optional free move** on that same turn.

**9. 🪤 Illusionist (Trickster)**
*   Does not move like a normal piece.
*   *Unique Ability (Transposition):* It may swap places with any friendly piece anywhere on the board (range is unlimited across the board), provided neither piece is inside the *enemy* Citadel.
    *   *Restrictions:* Cannot capture pieces and cannot move independently. Cannot swap with:
        *   Sentinels if the Illusionist is on or beyond the Frontier.
        *   Inquisitors.
        *   The Sovereign, unless the Illusionist is already inside its own friendly Citadel.
        *   A base Mimic.
        *   Any piece that is currently adjacent to an Inquisitor.
    *   *Illusion (Smoke Bomb):* When transposed, an Illusionist cannot be captured for 1 turn (until after the opponent's next turn).

**10. 🦅 Falconer (Bird of Prey)**
*   Moves by jumping exactly 3 squares in any orthogonal or diagonal direction (it jumps over all intervening pieces).
*   *Unique Ability:* The Falconer **cannot capture pieces**. However, it exerts check on the enemy Sovereign.
*   *Restriction (No Solitary Mate):* A Falconer **cannot deliver checkmate on its own**. If an enemy Sovereign is attacked *only* by a Falconer, and has no legal moves other than squares covered *only* by the Falconer, the Sovereign may safely move onto a square attacked by that Falconer. Checkmate requires at least one non-Falconer threat or support.

**11. ⛓️ Inquisitor (Suppressor)**
*   Moves 1 square in any direction.
*   *Cooldown:* After moving, the Inquisitor cannot be moved again on its owner's next turn (1 turn cooldown / 2 plies).
*   *Step of Condemnation:* Any piece that begins its turn adjacent to an Inquisitor (friend or foe, including Sovereigns) loses all special abilities and cannot move for 1 full turn (held).
    *   Neither player may drop a piece onto a square adjacent to an Inquisitor.
    *   Illusionists cannot swap pieces adjacent to an Inquisitor.
*   *Unique Ability (Regicide):* If an Inquisitor enters the enemy Citadel onto a square adjacent to the enemy Sovereign, the game ends immediately in victory for the Inquisitor's owner, **unless** the Sovereign can immediately capture the Inquisitor on the very next turn. (If the Inquisitor is protected by a friendly piece or outside the Citadel, the Sovereign cannot capture it and loses immediately).

**12. 🧱 Golem (Living Wall)**
*   Moves 1 square orthogonally.
*   *Unique Ability (Push):* When moving into an enemy-occupied square, the Golem pushes the enemy piece 1 square backward (in the direction of the Golem's move).
    *   *Crush:* If the square behind the enemy piece is occupied by another piece (friend or foe) or is the board edge, the enemy piece is **crushed and captured** (permanently removed from the board).
    *   *Restrictions:* The Golem **cannot push or crush a Sovereign**, and **cannot push a Sentinel onto or past the Frontier**.

**13. 🌪️ Dervish (Whirlwind)**
*   Moves by leaping exactly 2 squares horizontally or vertically (it jumps over any piece on the intervening square). It cannot capture on its movement step.
*   *Unique Ability (Cleave):* Upon landing, it **immediately captures all adjacent enemy Pikemen and Veterans**. Elite Mercenaries, Sentinels, and Sovereigns are immune to Cleave.

**14. 🧛 Necromancer (Deathcaller)**
*   Moves 1, 2, or 3 squares diagonally without jumping.
*   *Unique Ability (Raise Vanguard):* As its Maneuver action, instead of moving, the Necromancer may revive one of its player's previously captured Pikemen and place it on any empty square adjacent to the Necromancer. (A player can never have more than 6 Pikemen/Veterans on the board at one time).

**15. 🏇 Dragoon (Lancer)**
*   Moves up to 3 squares orthogonally in a straight line. Cannot jump.
*   *Unique Ability (Impale):* It may move through and capture up to 2 enemy pieces in its path, provided the destination square is empty.

**16. 🧿 The Mimic (Chameleon) / The All Mighty**
*   **The Mimic (Official / Tournament Mode):**
    *   Base form: Moves 1 square orthogonally.
    *   Transformation: May transform into any Mercenary unit currently available in the Barracks pool.
    *   Cooldown: After transforming, it must remain stationary for 2 turns before it can use its new abilities or move.
*   **The All Mighty (Casual / Household Mode):**
    *   Can transform into ANY unit in the game (including units not in the Barracks).
    *   Cooldown: Requires only 1 turn of rest after transforming.

---

### 🏆 Victory & Stalemate Conditions

**1. Checkmate (Win Condition)**
An inescapable attack on the Sovereign. The attacker wins.

**2. Regicide (Instant Win Condition)**
An Inquisitor steps into the enemy Citadel adjacent to the enemy Sovereign, provided it is defended or the Sovereign cannot legally capture it.

**3. Resignation / Surrender (Win Condition)**
A player may surrender at any time via the game menu, immediately conceding the match and updating ratings.

**4. Stalemate (Draw Condition)**
If a player is not in check and has no legal moves (including drops), the game is drawn.

**5. Threefold Repetition (Draw Condition)**
If the exact same board position occurs 3 times with the same player to move, a draw occurs automatically. (Draft seals and Barracks counts are not considered part of the position for repetition; held pieces are).

**6. 50-Move Rule (Draw Condition)**
If 50 consecutive moves occur without a capture, draft, or pawn promotion, the game is a draw.

**7. Unwinnable Game Reset**
If both players have 0 Draft Seals and there is insufficient material to force checkmate, both players' Draft Seals are reset to 5 and the Barracks pool is replenished (can occur only once per game).

---

### 📈 Calibrated Bayesian Elo v2 (CBE-v2) Rating System

Sovereign’s Stratagem uses an enhanced Bayesian Elo rating system with dynamic uncertainty:

*   **Starting Baseline:** New players begin at `μ = 1500`, with uncertainty `σ = 250` (Provisional status).
*   **Scale Factor:** `S_scale = 340` (reflecting the 11x11 game's deterministic skill gap).
*   **Expected Score:**
    `E_A = 1 / (1 + 10^((μ_B - μ_A) / S_scale))`
*   **Inactivity Expansion:** Ratings experience uncertainty expansion over time:
    `σ_new = min(300, √(σ² + τ · Δt))`
    where `τ = 20` Elo² per month.
*   **Skill Update:**
    `μ_new = μ + K · (S - E)`
    where `K = K_base · (σ / β) · (1 + streak bonus)`.
    -   `K_base = 64`
    -   `β = 150`
    -   `K_streak = 1.5` multiplier when on a 3+ win streak.
*   **Uncertainty Contraction:**
    `σ_new = max(35, σ · (1 - c · E · (1 - E)))`
    where contraction factor `c = 0.25`.
*   **Anti-Sandbagging / Positive Streak:** Rapid consecutive wins significantly accelerate `μ` gains while maintaining volatility until performance stabilizes.
*   **Conservative Rating:** Displayed as `R_display = max(100, round(μ - 2σ))` during provisional phase (first 10 matches).

---

### 📝 Sovereign's Stratagem Notation (SSN) Specification

Matches are recorded in **SSN (Sovereign's Stratagem Notation)**:

*   **Move:** `Fe4` | **Capture:** `Axd5` | **Drop:** `K@e5` | **Promotion:** `Fe6=V`
*   **Transposition:** `I<>e4` (Illusionist swaps places with friendly unit on e4)
*   **Volley:** `S!xc5` (Ranger captures c5 from 5 squares away without moving)
*   **Zealot Bloodlust / Chain Kill:** `Zxd5>>e6` (Sprint to e6) or `Zxd5>>xxe6` (Chain kill on e6)
*   **Golem Push / Crush:** `Ge4/Fd5-d6` (Pushes Pikeman) or `GxFd5` (Crush)
*   **Dervish Cleave:** `Wd5*xc4,xe4` (Cleaves Pikemen on c4 and e4)
*   **Necromancer Revive:** `N+Fe4` (Revives Pikeman on e4)
*   **Dragoon Impale:** `Dxd5d6` (Impales unit on d5 and lands on d6)
*   **Mimic Transformation:** `Me5»Q°` (Transforms into Inquisitor), `M«Q°e5` (Reverts)
*   **Game State:** `+` (Check), `#` (Checkmate / Regicide), `=` or `1/2-1/2` (Draw)

---

### 📋 Sovereign FEN (SS-FEN) Specification

```text
4plp4/11/f1f1f1f1f1f/11/11/11/11/11/F1F1F1F1F1F/11/4PLP4 [4I4A4K] 5 5 b - 0 1
```
*   **Field 1 (Board Matrix):** Ranks 11 down to 1 separated by `/`. Lowercase = Black, Uppercase = White, numbers = consecutive empty squares.
*   **Field 2 (Barracks Pool):** Class count tags (e.g. `[4I4A4K]` = 4 Illusionists, 4 Artillery, 4 Assassins).
*   **Field 3 (White Draft Seals):** Integer 0–5.
*   **Field 4 (Black Draft Seals):** Integer 0–5.
*   **Field 5 (Active Turn):** `w` or `b`.
*   **Field 6 (Special Spatial Flag):** `-` (or active bonus move / pending state).
*   **Field 7 (Halfmove Clock):** Number of half-moves since last capture, promotion, or draft.
*   **Field 8 (Fullmove Counter):** Starts at 1 and increments after Black's move.
""".trimIndent()
