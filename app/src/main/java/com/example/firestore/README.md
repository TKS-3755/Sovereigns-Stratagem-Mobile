# Firestore Multiplayer, Auth & Ratings (`com.example.firestore`)

This package manages authentication, player Elo profiles, match history records, and real-time online matches against the configured named Cloud Firestore database (`R.string.firestore_database_id`).

## Files

- **`AuthHelper.kt`**
  - Handles Google Sign-In and sign-out via Android Jetpack `CredentialManager` (`GetSignInWithGoogleOption` / `GetGoogleIdOption`) integrated with Firebase Auth.

- **`UserProfile.kt` & `UserRatingRepository.kt`**
  - Implements **Calibrated Bayesian Elo v2 (`CalibratedBayesianEloV2`)** with starting rating `1500`, dynamic uncertainty (`sigma`), inactivity expansion, positive streak acceleration, and first-turn advantage adjustment.
  - Persists player stats to `/users/{userId}` and archives full completed match logs (outcome, CBE-v2 Elo deltas, room code, opponent metadata, final SS-FEN, full SSN move history, and serialized board snapshots) to `/users/{userId}/matches/{matchId}`, streamed live via `observeUserMatches`.

- **`OnlineMatch.kt` & `OnlineMatchRepository.kt`**
  - Powers the **Online Arena** (`/online_matches/{matchId}`):
    - Real-time snapshot listeners (`observeOpenPublicMatches`, `observeMyMatches`, `observeMatch`).
    - Matchmaking and room lifecycle: `findAndJoinQuickMatch`, `createMatchRoom`, `joinByRoomCode`, `joinMatchRoom`, and `cancelWaitingRoom`.
    - Enforces the rulebook's online first-turn rule when an opponent joins: the player with the lower Elo rating is assigned White (with host as default on ties).
    - Synchronizes and permanently retains completed rooms (`CHECKMATE`, `RESIGNATION`, `TIMEOUT`, draws) with full `GameStateSerializer` snapshots, clocks, and rematch links in Firestore.

- **`FirestoreErrorHandler.kt`**
  - Logs structured JSON diagnostics (`handleFirestoreError`) for all failed Firestore operations.

## Security Rules & Testing

Schema definitions, security rules, and unit tests live at the project root in `/firebase-blueprint.json`, `/firestore.rules`, and `/firestore.test.js`.
