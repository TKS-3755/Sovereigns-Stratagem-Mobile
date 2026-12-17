# Sovereign's Stratagem

An Android strategy board game built with Kotlin, Jetpack Compose, Room, and Cloud Firestore. Two monarchs command symmetrical starting armies across a grand 21x21 grid and spend Draft Seals to deploy mercenaries from a shared 4-class Barracks pool while navigating deterministic Frontier River Tides.

## Core Gameplay

- **21x21 Battlefield (Odd-Column Symmetry)**: Features two 5x5 Citadels (`I1–M5` for White, `I17–M21` for Black), center file `K`, and a 3-row Frontier River (`Rows 10–12`).
- **48 Base Units**: 1 Sovereign (`K1`/`K21`), 2 Sentinels (`J1,L1`/`J21,L21`), and 21 alternating dual-row Pikemen per player (`Rows 2–3` and `19–20`, with `K3`/`K19` shielding center file `K` from opening checks).
- **Dynamic 4-Class Barracks Drafting**: Each match selects 4 mercenary classes (4 shared pieces each = 16 mercenaries) from 18 classes (17 standard mercenaries including **Sapper** and **Commander** + **The Mimic / All Mighty**).
- **8 Draft Seals**: Each player starts with 8 Draft Seals to Call to Arms onto their 5x5 Citadel or adjacent to their Sovereign (plus class-specific and Tailwind drop rules).
- **Mandatory Frontier River Tides**: Zero-RNG ply schedule active in every match across Rows `10–12` (`Plies 0–29` Calm Opening, then repeating 100-ply cycles of 20-ply phases: `Buff A: Tailwind Relay` -> `Nerf A: Quicksand Mire` -> `Buff B: Golden Tide` -> `Nerf B: Frostlock Current` -> `20-Ply Calm Break`).
- **Canonized Hidden State & Serialization**: Supports SS-FEN board strings with canonized hidden state tags (`C`, `I`, `B`, `S`, `M`, `P`, `G`, `H`, `X`), SSN move notation, deterministic `toPositionKey()` repetition hashing, and lossless `GameStateSerializer` JSON snapshots.

## Game Modes

- **Play Vs. AI**: Challenge an AI powered by iterative-deepening Minimax α-β pruning backed by local Room caching and collective Cloud Firestore opening priors.
- **Online Arena**: Real-time multiplayer using Cloud Firestore and Google Sign-In, featuring quick-match auto-pairing, open lobby challenges, 6-character private friend room codes, lower-Elo-first turn priority, live clocks, draw offers, timeout claims, rematches, and CBE-v2 Elo rating updates.
- **Pass & Play**: Local 2-player mode with optional board auto-flip, move undo, and save/load match snapshots.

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
