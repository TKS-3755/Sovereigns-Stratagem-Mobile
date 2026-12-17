# Game Engine & Minimax AI (`com.example.engine`)

This package contains the deterministic game rules evaluator and the iterative-deepening Minimax (Negamax) Alpha-Beta AI engine.

## Files

- **`RulesEngine.kt`**
  - Generates legal maneuvers and Call to Arms drops across the 21x21 grid for all Base Units and 18 Mercenary classes (including special abilities such as Artillery screens, Assassin infiltration, Zealot Bloodlust chain kills, Ranger snipes, Hoplite directional shield immunity, Illusionist swaps and Mystic bonus moves, Falconer leap-checks, Inquisitor condemnation/regicide, Golem push/crush, Dervish cleave, Necromancer vanguard raise, Dragoon impale, Sapper plant/detonate mines, Commander 3x3 Brace Aura & Command Step, and Mimic/All Mighty transformations), plus mandatory cyclic Frontier River Tides across Rows 10–12.
  - Applies moves, maintains 50-move / 80-move / threefold repetition / stalemate / insufficient material draw checks, and emits structured `GameLogEntry` records.

- **`SovereignAI.kt`**
  - Executes iterative-deepening Negamax search with Alpha-Beta pruning, triangular Principal Variation (PV) tracking, killer move ordering, MVV-LVA capture ordering, and bounded quiescence capture search.
  - Queries prior visit/win statistics from `FirebaseMctsService` to bias root move ordering and break close evaluations using the collective opening book.

- **`FirebaseMctsService.kt`**
  - Bridges the local Room `MctsDao` cache with `MctsDataSyncManager` so completed match trajectories update local statistics immediately and synchronize periodically with Cloud Firestore (`sovereign_mcts_brain` and `sovereign_mcts_meta`).
