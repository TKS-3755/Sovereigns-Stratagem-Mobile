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
# 👑 SOVEREIGN’S STRATAGEM: OFFICIAL EDITION
**A Game of Perfect Information, Spatial Control, and Dynamic Drafting**
*Two rival monarchs stare across the fractured 21x21 plains. Their standing armies are disciplined, and their treasuries are vast. Victory will not go to the ruler with the largest brute force, but to the one who best adapts to the battlefield by buying the right mercenaries at the exact right moment and mastering the cyclic Frontier River Tides.*

---

### 📦 Components
*   **1 Board** (21x21 Grid: Files A–U horizontally, Ranks 1–21 vertically; dead-center File `K`)
*   **3 Bordered Structures** (Two thematically colored 5x5 Citadels and a 3-row center Frontier River across Rows 10–12)
*   **48 Base Pieces** (24 White, 24 Black: 1 Sovereign, 2 Sentinels, 21 Pikemen per player)
*   **16 Draft Seals** (8 White, 8 Black)
*   **72 Mercenary Pieces** (18 Mercenary Classes: 17 Standard Tournament Units + 1 Shapeshifter, 4 identical pieces per class)
*   **18 Mercenary Reference Cards and 1 Rule/Reference Book** (Explaining movement/abilities for each class and a Ruleset guide)

---

### 🗺️ The Battlefield & Spatial Zones
The game is played on an **odd-column 21x21 square grid**. Coordinates run **A–U** horizontally (with **File K** as the exact dead-center column) and **1–21** vertically.

*   **The Citadels (Safehold):** Two marked **5x5** zones centered at the rear of each player’s side (**I1–M5** for White / Player 1; **I17–M21** for Black / Player 2).
*   **The Frontier (The River):** The exact middle **3 rows** (**Rows 10, 11, and 12**).
*   **Home Territory:** **Rows 1–9** for White / Player 1; **Rows 13–21** for Black / Player 2.

---

### ♟️ Game Setup

**1. The Starting Formation (24 Base Units per Player)**
Each player sets up their Base Units on symmetrical coordinates:
*   **Sovereign (`M`):** Placed at the dead-center back rank of the 5x5 Citadel (**K1** for White / **K21** for Black).
*   **Sentinels (`E`):** Placed flanking the Sovereign (**J1, L1** for White / **J21, L21** for Black).
*   **Alternating Dual-Row Pikemen (`P`, 21 per Player):**
    *   **White:** Placed on even-numbered columns of Row 2 (**B2, D2, F2, H2, J2, L2, N2, P2, R2, T2** — 10 Pikemen) and odd-numbered columns of Row 3 (**A3, C3, E3, G3, I3, K3, M3, O3, Q3, S3, U3** — 11 Pikemen).
    *   **Black:** Placed on even-numbered columns of Row 20 (**B20, D20, F20, H20, J20, L20, N20, P20, R20, T20** — 10 Pikemen) and odd-numbered columns of Row 19 (**A19, C19, E19, G19, I19, K19, M19, O19, Q19, S19, U19** — 11 Pikemen).
    *   *Shielded Center File:* Because **`K3`** and **`K19`** begin occupied by protecting Pikemen while `K2` and `K20` stay open, neither Sovereign faces an immediate opening check along File `K`.

**2. The Barracks (The 4-Class Draft Pool)**
Select the active Mercenary pool for the match using the chosen game mode:
*   **Official / Tournament Mode:** Uses **The Mimic** (The All Mighty is excluded).
*   **Household / Casual Mode:** May enable **The All Mighty** in place of The Mimic.

Draw **4 Mercenary Reference Cards at random** (or select a 4-class Battalion Preset; default: **Cavalry, Artillery, Ranger, Commander**). Place them face-up beside the board.
Gather the physical pieces for these 4 chosen classes and place them near the cards. **There are exactly 4 pieces of each chosen Mercenary class available (16 total mercenaries in play).** This is a shared pool; if a unit class runs out of pieces, no more can be drafted.

**3. The Treasury**
Each player begins with exactly **8 Draft Seals**.

**4. Who Plays First**
*   **Online / Official OTB Rule:** The player with the lowest Elo goes first. If both players are equal in Elo, the player with the fewest wins against the other in recent matches plays first. If none of these conditions apply, White plays first.
*   **Casual / Digital Play:** Players may choose who commands White (default: White moves first).

---

### 🌊 Frontier River Tides (Mandatory Core Rule — Zero RNG)
The 3-row center Frontier (**Rows 10–12**) is a living river governed by a **deterministic, zero-RNG ply schedule** active in every match so the game remains 100% perfect information:

*   **Plies 0–29 — Calm Opening:** During the first 15 full moves, Frontier Rows 10–12 operate under standard River rules while both armies mobilize.
*   **Ply 30+ — Infinite 100-Ply Tide Cycle (20 Plies per Phase):**
    1.  **Buff A — Tailwind Relay (Plies 30–49, +100k):** Occupying any square on Frontier Rows 10–12 with a non-condemned friendly unit unlocks **Call to Arms Draft Drops onto orthogonally adjacent empty River squares**. In addition, **Veterans** standing on Rows 10–12 gain **1-step backward diagonal agility** (move and capture).
    2.  **Nerf A — Quicksand Mire (Plies 50–69, +100k):** Unbraced units starting their turn on Rows 10–12 are **capped to maximum 1-step movement** and **cannot fire Artillery screen shots or Ranger Volleys** from the River.
    3.  **Buff B — Golden Tide (Plies 70–89, +100k):** Unpromoted **Pikemen** standing on Rows 10–12 temporarily fight with **Veteran 1-step horizontal movement and capture**. The **first Frontier capture or promotion per faction per cycle awards +1 Draft Seal** (up to the maximum treasury cap of 8).
    4.  **Nerf B — Frostlock Current (Plies 90–109, +100k):** Unbraced units starting on Rows 10–12 have **active special abilities suppressed** (Bloodlust, Cleave, Slam, Volley, Screen Jump, Sapper Mine/Detonate, Command Step, Necromancer Raise, Illusionist Swap, and Mimic Transform), and **all Draft Drops onto Rows 10–12 (including Assassin infiltration and Tailwind drops) are blocked**.
    5.  **Calm Ebbing Break (Plies 110–129, +100k):** A 20-ply neutral rest window under calm River rules before Tailwind Relay begins the next 100-ply cycle.
*   **Commander Brace Protection:** Any friendly unit (or the Commander itself) standing inside a **Commander's 3x3 Brace Aura** is completely shielded from **Quicksand Mire** and **Frostlock Current** (unless the Commander is condemned or adjacent to an Inquisitor).

---

### ⚙️ Turn Structure
On each turn, the active player MUST execute ONE of two actions:

#### Action 1: Maneuver (Move, Capture, or Special Skill)
Move one of your pieces already on the board according to its specific movement rules, or activate a stationary skill (Ranger Volley, Necromancer Raise Vanguard, Sapper Plant/Detonate Mine, Commander Command Step, Illusionist Swap, or Mimic Shapeshift).
*   **Capture by Replacement:** If you land on a square occupied by an enemy piece, the enemy is captured and **permanently removed from the game** (Drafted mercenaries do not return to the Barracks).
*   **No Friendly Fire:** You cannot move into a square occupied by your own piece.

#### Action 2: Call to Arms (Draft & Drop)
Spend **1 Draft Seal** to the box. Choose one available Mercenary piece from the shared 4-class Barracks pool and **Drop** it onto an empty square on the board.
*   **The Drop Rule:** You may drop the drafted unit onto **any empty square inside your 5x5 Citadel**, OR onto **any empty square adjacent (in a 3x3 zone) to your own Sovereign** (plus Assassin infiltration squares or Tailwind Relay River squares when eligible). Drops can only target empty squares and can never capture an enemy piece on placement.
*   **Instant Threat (No Check on Drop):** A drop is **illegal** if the enemy Sovereign would be attacked/in check immediately after the placement **for any reason**—whether directly by the dropped unit or indirectly (such as supplying an Artillery Screen).
*   **Inquisitor & Hazard Restrictions:** Neither player may drop a piece onto a square adjacent to any Inquisitor, onto an active Sapper Mine, or onto Frontier Rows 10–12 during **Frostlock Current**.
*   *Treasury Note:* Each player begins with **8 Draft Seals** (spending up to 8 per game unless replenished by **Golden Tide** seal rewards or a one-time **Unwinnable Game Reset**).

---

### 🛡️ The Base Units (Always in play)

*   **👑 The Sovereign (`M` — The Monarch)**
    *   **Movement:** 1 square in any direction (orthogonal or diagonal). Cannot transpose with an Illusionist unless the Illusionist is inside the player's own 5x5 Citadel.
    *   **Restriction:** The Sovereign may **never** leave its 5x5 Citadel (**I1–M5** for White; **I17–M21** for Black).
    *   **Check, Checkmate & Stalemate:**
        *   **Check:** When a Sovereign is under direct attack, the player must resolve the threat on their next turn (move the Sovereign inside its Citadel, block, capture the attacker, or drop a shielding piece onto an empty square).
        *   **Checkmate (Win Condition):** If the Sovereign is in check and has no legal moves or responses (including legal Maneuvers or legal Call-to-Arms drops) to neutralize the threat, the game ends immediately in **Checkmate** and the attacking player wins. *(The Sovereign is never physically captured. Note the Falconer exception: a Falconer cannot deliver final checkmate on its own).*
        *   **Stalemate (Draw Condition):** If the active player is **not** in check and has **no legal moves** (no legal Maneuvers, and either 0 Draft Seals or no legal Drops), the game ends immediately in a **Draw by Stalemate**.

*   **🛡️ The Sentinel (`E` — The Citadel Warden)**
    *   **Movement:** Moves and captures 1 to 2 squares diagonally or orthogonally along an unobstructed path (cannot jump intervening units).
    *   **Restriction:** Sentinels are sworn to homeland defense. They may **never** step onto Frontier Rows 10–12 or cross into enemy territory, nor can they be pushed onto or past the Frontier by a Golem or shifted there by a Commander's Command Step. Cannot transpose with an Illusionist if the Illusionist is on or beyond the Frontier.

*   **🗡️ The Pikeman (`P`) & Veteran (`V` — The Vanguard)**
    *   **Movement:** Moves 1 square straight forward (non-capturing).
    *   **Capture:** Captures 1 square diagonally forward.
    *   **Spatial Buff (Promotion):** A Pikeman promotes permanently into a **Veteran (`V`)** upon advancing onto Frontier Rows 10–12 or beyond. A Veteran moves *and* captures 1 square straight forward, diagonally forward, or horizontally left or right. (Upon reaching the final rank, Row 21 or Row 1, a Veteran moves/captures horizontally; during **Tailwind Relay**, Veterans on Rows 10–12 also gain 1-step backward diagonal movement and capture).

---

### ⚔️ The Barracks Roster (Randomized Variability)
*In every match, 4 of these 18 Mercenary classes are selected for the shared Barracks (4 copies per class = 16 mercenaries).*

**1. 🐎 Cavalry (`C` — Flanker)**
*   Moves in an "L" shape (2 squares orthogonally, then 1 square perpendicular). It jumps cleanly over all intervening pieces and mid-path mines.

**2. 💥 Artillery (`A` — Siege Weapon)**
*   Moves orthogonally any number of empty squares without jumping.
*   *Capture Rule (Xiangqi Cannon):* To capture, it **must jump over exactly one piece** (friend or foe, known as the "Screen") along that orthogonal line and strike an enemy piece at **any distance behind the Screen** (provided all squares between the Screen and the target are empty). Cannot fire screen shots if Mired or Frostlocked on the Frontier without Commander Brace.

**3. 🛷 Chariot (`R` — Line Breaker)**
*   Moves and captures orthogonally any number of empty squares. Cannot jump.

**4. 🥷 Assassin (`K` — Infiltrator)**
*   Moves and captures either 1 square orthogonally or up to 2 squares diagonally (unblocked).
*   *Unique Ability (Ambush Deployment):* When drafted via *Call to Arms*, in addition to standard drop squares (your 5x5 Citadel or adjacent to your Sovereign), you may drop the Assassin onto **any empty square on Frontier Rows 10–12** (unless **Frostlock Current** forbids River drops) OR onto **any empty square on either army's back rank (Row 1 or Row 21)**.
    *   *(Standard drop rules still apply: cannot drop adjacent to any Inquisitor, onto an active Sapper mine, or cause immediate check on the enemy Sovereign).*

**5. 🪓 Zealot (`Z` — Berserker)**
*   Moves and captures 1 square diagonally in any direction.
*   *Unique Ability (Bloodlust / Chain Kill):* If a Zealot's maneuver results in a capture, you may optionally immediately take **1 additional square step in any direction (3x3 range)** onto an empty square (including the square it just vacated) **or onto a second enemy-occupied square to chain kill** (unless suppressed by Inquisitor or unbraced Frostlock). Cannot step onto a friendly piece.

**6. 🏹 Ranger (`S` — Sniper)**
*   Moves and captures 1 square in any direction (orthogonal or diagonal).
*   *Unique Ability (Volley):* As its Maneuver action, the Ranger may capture an enemy piece **exactly 5 squares away orthogonally *without moving***. Line of sight across the 4 intervening squares must be completely empty. Cannot snipe if condemned, adjacent to an Inquisitor, or unbraced in Quicksand Mire / Frostlock Current on the River.

**7. 🛡️ Hoplite (`H` — Phalanx)**
*   Moves and captures 1 square straight forward or 1 square horizontally left or right.
*   *Unique Ability (Frontal Shield Wall):* The Hoplite **cannot be captured from directly in front** ("front" is the vertical line directly ahead of it toward the enemy side), unless it is condemned or standing adjacent to an Inquisitor. Flankers, diagonal strikers, and rear attacks capture it normally.

**8. 🦉 Mystic (`B` — Spellweaver)**
*   Moves and captures diagonally any number of empty squares.
*   *Unique Ability (Chrono-Swap Resonance):* Whenever an Illusionist transposes with a Mystic, the Mystic immediately earns an **optional free bonus move** on that same turn (or may pass the bonus step).

**9. 🪤 Illusionist (`I` — Trickster)**
*   Does not move or capture conventionally.
*   *Unique Ability (Transposition & Smoke Veil):* Swaps places with any eligible friendly piece anywhere on the board (unlimited range), provided neither piece is inside the enemy's 5x5 Citadel.
    *   *Restrictions:* Cannot swap with Sentinels if the Illusionist is on or beyond Frontier Rows 10–12; cannot swap with Inquisitors, a base un-transformed Mimic, the Sovereign unless the Illusionist is inside its own friendly Citadel, or any piece adjacent to an Inquisitor; suppressed when unbraced on the River during Frostlock Current.
    *   *Illusion (Smoke Bomb):* Immediately after transposing, the Illusionist cannot be captured until after the opponent's next turn ends.

**10. 🦅 Falconer (`T` — Bird of Prey)**
*   Moves by jumping strictly 3 squares in any orthogonal or diagonal direction onto an empty square (jumping over all intervening units).
*   *Unique Ability:* The Falconer **cannot capture pieces**, yet exerts Check and covers squares around the enemy Sovereign.
*   *Restriction (No Solitary Mate):* A Falconer **cannot deliver checkmate on its own**. If an enemy Sovereign is attacked *only* by Falconers and has escape squares covered *only* by Falconers, the Sovereign may step safely onto those Falconer-covered squares. Checkmate requires at least one non-Falconer threat or support.

**11. ⛓️ Inquisitor (`Q` — Suppressor)**
*   Moves and captures 1 square in any direction.
*   *Cooldown:* Mandatory 1-turn movement cooldown (2 plies) after every move.
*   *Aura of Condemnation:* Pieces beginning or ending near an Inquisitor (3x3 zone, friend or foe) are **condemned for 1 full turn** (silencing active/passive abilities, Sapper defusal, Commander Brace Aura, and Hoplite Shield Wall). Neither player may drop pieces or plant/detonate Sapper mines adjacent to any Inquisitor, and Illusionists cannot swap condemned pieces.
*   *Unique Ability (Regicide):* If an Inquisitor enters the enemy 5x5 Citadel adjacent to the enemy Sovereign, the Inquisitor's player wins immediately by **Regicide**, **unless** the enemy Sovereign can legally capture that Inquisitor immediately on its next turn (e.g., if undefended).

**12. 🧱 Golem (`G` — Living Wall)**
*   Moves peacefully 1 square orthogonally.
*   *Unique Ability (Siege Slam — Push / Crush):* Moving into an adjacent enemy piece pushes that enemy **1 square backward** along the direction of movement.
    *   *Crush:* If the square behind the enemy is blocked by another piece or the board edge, the pushed enemy is **crushed and captured**. Pushing an enemy onto a friendly Sapper Mine also triggers that mine immediately!
    *   *Restrictions:* Cannot push or crush a Sovereign; cannot push a Sentinel onto or past the Frontier; blocked against any enemy protected by a **Commander's 3x3 Brace Aura**; suppressed when unbraced in Frostlock Current.

**13. 🌪️ Dervish (`W` — Whirlwind)**
*   Moves by leaping exactly 2 squares horizontally or vertically onto an empty square (jumping over any intervening unit).
*   *Unique Ability (Whirlwind Cleave):* Upon landing, it **immediately captures all adjacent enemy Pikemen and Veterans** (suppressed if landing adjacent to an Inquisitor or Frostlocked without Brace). Mercenaries, Sentinels, and Sovereigns are immune to Cleave.

**14. 🧛 Necromancer (`N` — Deathcaller)**
*   Moves and captures 1, 2, or 3 squares diagonally without jumping.
*   *Unique Ability (Raise Vanguard):* As its Maneuver action, revives one fallen friendly Pikeman and places it on any empty square adjacent to the Necromancer. *(A player can never exceed 21 total Pikemen/Veterans on the board at once).*

**15. 🏇 Dragoon (`D` — Lancer)**
*   Charges strictly 3 squares orthogonally onto an empty landing square (cannot jump friendly pieces).
*   *Unique Ability (Line-Charge Impale):* May pass through and simultaneously capture **1 or 2 enemy pieces** standing on the 1st and 2nd squares along the charge path.

**16. 🔧 Sapper (`X` — Demolition Engineer)**
*   Moves and captures 1 square in any direction (orthogonal or diagonal).
*   *Unique Ability 1 (Plant Mine):* Stationary skill placing a **visible tactical mine** onto any adjacent empty **non-Citadel** square outside all Inquisitor 3x3 auras (maximum **2 active mines per faction**). Any enemy piece landing on or Golem-pushed onto a mine is immediately captured and the mine is consumed; **enemy Sappers safely defuse mines** on contact unless condemned or adjacent to an Inquisitor.
*   *Unique Ability 2 (Detonate Mine):* Stationary skill sacrificing 1 active friendly mine (unless adjacent to an Inquisitor) to unleash shrapnel that **immediately captures all enemy Pikemen and Veterans adjacent (3x3) to that mine** (enemies sheltered inside a **Commander's 3x3 Brace Aura** survive Shrapnel).

**17. 🚩 Commander (`O` — Tactical Marshal)**
*   Moves and captures 1 square orthogonally OR 1 to 2 squares diagonally along an unblocked path.
*   *Unique Ability 1 (3x3 Brace Aura — Passive):* Friendly pieces (and the Commander itself) standing within 1 square (3x3 zone) of an un-condemned Commander not silenced by an Inquisitor are **Braced**: completely immune to **Quicksand Mire**, **Frostlock Current**, **Golem Slam Push/Crush**, and **Sapper Detonate Shrapnel**.
*   *Unique Ability 2 (Command Step — Stationary):* Reposition any non-condemned, non-stationary friendly piece within **2 squares** (Chebyshev distance) by **1 empty step** in any direction, strictly respecting Sovereign 5x5 Citadel and Sentinel Home Territory locks.

**18. 🧿 The Mimic (`U` — Chameleon) / The All Mighty (`M`)**
*   **The Mimic (Official / Tournament Mode):**
    *   *Base form:* Moves 1 square orthogonally (cannot capture or check the enemy Sovereign).
    *   *Transformation:* May spend a turn to shapeshift into any non-Assassin Mercenary class currently in this match's 4-class Barracks pool (or revert to Base form).
    *   *Cooldown:* After transforming, must remain stationary for **2 turns** before moving or using its copied abilities.
*   **The All Mighty (Household / Casual Mode):**
    *   May transform into **nearly any unit in the game** (even units absent from the Barracks, respecting Citadel/Frontier placement locks for Sentinel/Veteran and excluding Sovereign/Assassin/All Mighty).
    *   *Cooldown:* Requires only **1 turn** of stationary rest after transforming.

---

### 🏆 Victory & Stalemate Conditions

**1. Checkmate (Win Condition)**
An inescapable attack on the enemy Sovereign (excluding solitary Falconer mates). The attacker wins.

**2. Regicide (Instant Win Condition)**
An Inquisitor steps into the enemy 5x5 Citadel adjacent to the enemy Sovereign, provided it is defended or the Sovereign cannot legally capture it on the next turn.

**3. Resignation / Surrender & Timeout (Win Conditions)**
A player may surrender at any time via the game menu or lose on an expired match/turn clock, immediately ending the match and updating ratings.

**4. Stalemate (Draw Condition)**
If the active player is not in check and has no legal maneuvers or Call-to-Arms drops, the match ends immediately in a draw.

**5. Threefold Repetition (Draw Condition)**
If the exact same canonized board state—including piece orientations, active turn, Draft Seals, Barracks pool stock, condemnation/cooldown timers, Illusionist smoke, active Sapper mines, Frontier Tide phase/cycle, and Golden Tide claims—occurs **3 times**, the game is drawn automatically.

**6. 50-Move Claim & 80-Move Low Momentum Rule (Draw Conditions)**
*   **50-Move Rule:** After 50 full moves (100 plies) without a capture, promotion, or draft, players may claim a draw.
*   **80-Move Rule:** After 80 full moves (160 plies) in Low Momentum without a capture, promotion, or draft, the game ends automatically in a draw.

**7. Unwinnable Game Reset (Once per Match)**
If both players hold 0 Draft Seals and insufficient material remains on the board to force checkmate, both treasuries are automatically restored to **8 Draft Seals** and the 4-class Barracks pool refills to 4 pieces each (can occur **only once per game**).

---

### 📈 Calibrated Bayesian Elo v2 (CBE-v2) Rating System

Sovereign’s Stratagem uses an enhanced Bayesian Elo rating system with dynamic uncertainty:

*   **Starting Baseline:** New players begin at `μ = 1500`, with uncertainty `σ = 250` (Provisional status for first 10 matches).
*   **Scale Factor:** `S_scale = 340` (reflecting the 21x21 game's deterministic skill gap).
*   **Expected Score:**
    `E_A = 1 / (1 + 10^((μ_B - μ_A) / S_scale))`
*   **Inactivity Expansion:** Ratings experience uncertainty expansion over time:
    `σ_new = min(300, √(σ² + τ · Δt))`
    where `τ = 20` Elo² per month.
*   **Skill Update:**
    `μ_new = μ + K · (S - E)`
    where `K = K_base · (σ / β) · (1 + streak bonus)`, `K_base = 64`, `β = 150`, and `K_streak` accelerates on 3+ win streaks.
*   **Uncertainty Contraction:**
    `σ_new = max(35, σ · (1 - c · E · (1 - E)))`
    where contraction factor `c = 0.25`.
*   **Conservative Rating:** Displayed as `R_display = max(100, round(μ - 2σ))` during provisional phase (first 10 matches).

---

### 📝 Sovereign's Stratagem Notation (SSN) Specification

Matches are recorded in **SSN (Sovereign's Stratagem Notation)** across the **21x21** grid (`Files A–U`, `Ranks 1–21`, `Rows 10–12` Frontier):

*   **Base Move / Capture / Drop / Promotion:**
    *   **Move:** `Fk4` | **Capture:** `Axk11` | **Drop:** `*K@k11` | **Promotion:** `Fk10=V`
*   **Special Ability Syntax:**
    *   **Illusionist Transposition:** `I(k4)<->k9` (Swaps with ally at `k9`)
    *   **Ranger Volley:** `S!xk15` (Snipes `k15` from 5 squares away without moving)
    *   **Zealot Bloodlust / Chain Kill:** `Zxj10>>k11` (Bonus sprint) or `Zxj10>>xk11` (Chain kill)
    *   **Golem Push / Crush:** `G>k10-k11` (Pushes enemy to `k11`) or `GxFk10` (Crush capture)
    *   **Dervish Cleave:** `Wk11(xj11,xl11)` (Leaps and cleaves adjacent enemy Pikemen/Veterans)
    *   **Necromancer Raise:** `N+F@j4` (Revives fallen Pikeman at `j4`)
    *   **Dragoon Impale:** `Dxk10,xk11k12` (Impales up to 2 enemies and lands on `k12`)
    *   **Sapper Plant / Detonate Mine:** `X+m@k11` (Plant visible mine) | `X*k11(x2)` (Detonate mine, clearing `2` vanguard units)
    *   **Commander Command Step:** `O>k10-k11` (Shifts ally `k10` to `k11`)
    *   **Mimic Shapeshift:** `Mk5»O°` (Transforms into Commander), `M«O°k5` (Reverts to Base)
*   **Game State Suffixes:** `+` (Check), `#` (Checkmate / Regicide), `=` or `1/2-1/2` (Draw)

---

### 📋 Sovereign FEN (SS-FEN) Specification

```text
[4C4A4S4O] 8 8 W - 0 1/9eme9/1p1p1p1p1p1p1p1p1p1p1/p1p1p1p1p1p1p1p1p1p1p/21/21/21/21/21/21/21/21/21/21/21/21/21/21/21/P1P1P1P1P1P1P1P1P1P1P/1P1P1P1P1P1P1P1P1P1P1/9EME9
```
*   **Field 1 (Barracks Pool):** Class count tags (e.g. `[4C4A4S4O]` = 4 Cavalry, 4 Artillery, 4 Rangers, 4 Commanders).
*   **Field 2 (White Draft Seals):** Integer `0–8`.
*   **Field 3 (Black Draft Seals):** Integer `0–8`.
*   **Field 4 (Active Turn):** `W` or `B`.
*   **Field 5 (CanonTags — Hidden State Tags):** Deterministically sorted tags separated by `;` (or `-` when clean):
    *   `C[id:t]` — Sorted Inquisitor condemnation timers
    *   `I[id:t]` — Sorted Inquisitor cooldown timers
    *   `B[coord]` — Pending Mystic post-swap bonus square
    *   `S[coord:t]` — Illusionist smoke shield duration
    *   `M[coordF,...]` — Sorted active Sapper mines (`W`/`B`, e.g. `k11W,m12B`)
    *   `P[ply]` — Current match ply counter for deterministic Frontier River Tide phasing
    *   `G[claims]` — Sorted Golden Tide cycle seal-grant claims (e.g. `W:0,B:1`)
    *   `H[0]` — Present when Household All Mighty mode is active
    *   `X[coord:Type:stat:promo,...]` — Sorted transformed/stationary/promoted piece state flags
*   **Field 6 (Halfmove Clock):** Number of half-moves since last capture, promotion, or draft.
*   **Field 7 (Fullmove / Board Matrix):** Fullmove counter followed by `/`, then Ranks `21` down to `1` (`Uppercase` = White, `lowercase` = Black, numbers = consecutive empty squares).
""".trimIndent()
