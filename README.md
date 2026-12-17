# Sovereign's Stratagem

An Android strategy board game built with Kotlin, Jetpack Compose, Room, and Cloud Firestore. Two monarchs command compact starting armies on an 11x11 grid and spend Draft Seals to deploy mercenaries from a shared, randomized 3-class Barracks pool.

## Core Gameplay

- **11x11 Battlefield**: Features two 3x3 Citadels (`E1-G3` for White, `E9-G11` for Black) and the Frontier river (`Row 6`).
- **Base Units**: 1 Sovereign, 2 Sentinels, and 6 Pikemen per player.
- **Dynamic Barracks Drafting**: Each match selects 3 mercenary classes (4 shared pieces each) from 16 classes, using either Official/Tournament Mode (**The Mimic**) or Household/Casual Mode (**All Mighty**).
- **Draft Seals**: Each player starts with 5 Draft Seals to Call to Arms onto their Citadel or adjacent to their Sovereign (plus class-specific drop rules).
- **Notation & Serialization**: Supports SS-FEN board strings, SSN move notation, and full lossless `GameStateSerializer` JSON snapshots.

## Game Modes

- **Play vs Sovereign Minimax AI**: Challenge an AI powered by iterative-deepening Minimax α-β pruning backed by local Room caching and collective Cloud Firestore opening priors.
- **Online Arena**: Real-time multiplayer using Cloud Firestore and Google Sign-In, featuring quick-match auto-pairing, open lobby challenges, 6-character private friend room codes, lower-Elo-first turn priority, live clocks, draw offers, timeout claims, rematches, and CBE-v2 Elo rating updates.
- **Pass & Play**: Local 2-player mode with optional board auto-flip, move undo, and save/load match snapshots.
- **Minimax Self-Play**: Autonomous AI vs. AI simulation mode to train and synchronize opening priors globally.

## Project Structure

- `app/` — Android application module (Kotlin, Jetpack Compose UI, ViewModel, Room, Minimax α-β engine, Firestore multiplayer). See [`app/README.md`](app/README.md).
- `firebase-blueprint.json` — Firestore entity schemas (`UserProfile`, `MatchRecord`, `OnlineMatch`, `MctsBrainNode`, `MctsGlobalStats`).
- `firestore.rules` — Zero-trust Firestore security rules enforcing authentication, participant scoping, and state-transition invariants.
- `firestore.test.js` — Node.js security rules test suite targeting the local Firestore emulator.
- `firebase.json` — Firebase project and emulator configuration.

## Build & Verification

- **Compile Android debug Kotlin**:
  ```bash
  ./gradlew :app:compileDebugKotlin
  ```
- **Run JVM unit tests**:
  ```bash
  ./gradlew :app:testDebugUnitTest --tests com.example.SovereignGameTest --tests com.example.GameLogTest --tests com.example.ExampleUnitTest
  ```
- **Run Firestore security rules tests** (with Firestore emulator running on port `8085`):
  ```bash
  FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
  ```
