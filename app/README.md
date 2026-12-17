# Android App Module (`app/`)

This module implements the Jetpack Compose UI, MVVM state management, local Room persistence, Minimax α-β engine, and Firebase Firestore integrations for **Sovereign's Stratagem**.

## Package Architecture (`com.example`)

- `MainActivity.kt` — Edge-to-edge activity host and top-level screen router (`AppScreen`).
- `viewmodel/GameViewModel.kt` — Central `AndroidViewModel` managing `GameUiState`, local/AI matches, timers, Google Sign-In state, and real-time online match synchronization.
- `model/` — Immutable domain models:
  - `GameState.kt`, `GameStateSerializer.kt`
  - `Piece.kt`, `PieceType.kt`, `Faction.kt`, `Coordinate.kt`
  - `Move.kt`, `GameLogEntry.kt`, `BattalionPreset.kt`
- `engine/` — Deterministic 21x21 rules validation, Minimax α-β search, and collective opening-book sync. See [`engine/README.md`](src/main/java/com/example/engine/README.md).
- `firestore/` — Online Arena multiplayer, Google Credential Manager authentication, and CBE-v2 Elo ratings. See [`firestore/README.md`](src/main/java/com/example/firestore/README.md).
- `data/` — Local Room database (`SovereignDatabase.kt`), match archive (`MatchDao.kt`, `MatchRepository.kt`), and local cloud-book cache (`MctsDao.kt`, `MctsNodeEntity.kt`, `MctsDataSyncManager.kt`).
- `audio/SoundManager.kt` — Sound effects for unit placement, captures, drafts, special abilities, checks, timers, and match completion.
- `ui/` — Material 3 Bento-styled Jetpack Compose interface:
  - `screens/` — `MainMenuScreen`, `OnlineLobbyScreen`, `GameScreen`, `CodexScreen`, `MatchHistoryScreen`, `BarracksSetupDialog`, `MercenaryRosterDialog`, `SaveLoadDialog`, `MatchEndDialog`, `RulebookContent`.
  - `components/` — `BoardView`, `PieceToken`, `BarracksDock`, `FrontierTideHud`, `GameTopBar`, `TurnIndicator`, `TurnTimerComponent`, `GameLogView`, `MercenaryDetailBottomSheet`, `SkillAnimationOverlay`, `VictoryCelebrationOverlay`, `VictoryDuelAnimations`.
  - `theme/` — Material 3 theme definitions (`AppTheme`).
