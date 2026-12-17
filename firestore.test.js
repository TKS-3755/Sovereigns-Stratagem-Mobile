const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";
const CHARLIE_UID = "charlie_789";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function buildValidWaitingRoom(hostUid, overrides = {}) {
  const past = new Date(Date.now() - 1000);
  return {
    roomCode: "AB12CD",
    publicMatch: true,
    hostUid,
    hostName: "Alice",
    hostElo: 1500,
    hostUncertainty: 250.0,
    guestUid: "",
    guestName: "",
    guestElo: 0,
    guestUncertainty: 0.0,
    whiteUid: "",
    blackUid: "",
    participantUids: [hostUid],
    status: "WAITING",
    winnerUid: "",
    winnerFaction: "",
    statusMessage: "Waiting for opponent...",
    currentFen: "4glg4/11/p1p1p1p1p1p/11/11/11/11/11/P1P1P1P1P1P/11/4GLG4 [4C4A4S] 5 5 w - 0 1",
    stateSnapshotJson: "{\"activeFaction\":\"WHITE\"}",
    mercenaries: ["CAVALRY", "ARTILLERY", "RANGER"],
    tournamentMimic: true,
    matchTimerSeconds: 600,
    turnTimerSeconds: 30,
    whiteTimeRemaining: 600,
    blackTimeRemaining: 600,
    activeFaction: "WHITE",
    moveCount: 0,
    lastMoveSsn: "",
    lastMoveByUid: "",
    drawOfferedByUid: "",
    rematchOfferedByUid: "",
    rematchMatchId: "",
    eloRecordedUids: [],
    createdAt: past,
    updatedAt: past,
    lastMoveAt: past,
    ...overrides,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user: cannot read or write user profiles, match records, or online matches", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      elo: 1500,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(unauthDb.collection("online_matches").doc("room_1").get());
  await assertFails(unauthDb.collection("online_matches").doc("room_1").set(buildValidWaitingRoom(ALICE_UID)));
});

test("Authenticated owner: can create and update own profile with CBE-v2 fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Commander Alice",
      elo: 1500,
      uncertainty: 250.0,
      streakCharges: 0,
      residuals: [],
      wins: 0,
      losses: 0,
      draws: 0,
      surrenders: 0,
      gamesPlayed: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      elo: 1476,
      uncertainty: 235.5,
      streakCharges: 0,
      residuals: [-0.45],
      losses: 1,
      surrenders: 1,
      gamesPlayed: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      elo: 1500,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Authenticated user: can record full CBE-v2 and online match archive under own subcollection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("matches").doc("om_match_1").set({
      matchId: "om_match_1",
      userId: ALICE_UID,
      outcome: "SURRENDER",
      mode: "ONLINE",
      winnerFaction: "BLACK",
      userFaction: "WHITE",
      movesCount: 14,
      eloBefore: 1500,
      eloAfter: 1476,
      eloDelta: -24,
      uncertaintyBefore: 250.0,
      uncertaintyAfter: 235.5,
      onlineMatchId: "om_match_1",
      roomCode: "AB12CD",
      opponentUid: BOB_UID,
      opponentName: "Bob",
      opponentElo: 1520,
      title: "Online vs Bob #AB12CD",
      status: "Alice resigned. Black wins!",
      currentFen: "4glg4/11/p1p1p1p1p1p/11/11/11/11/11/P1P1P1P1P1P/11/4GLG4 [4C4A4S] 5 5 b - 0 1",
      ssnHistory: "1. Pa4 Pa8",
      activeMercenaries: "CAVALRY,ARTILLERY,RANGER",
      stateSnapshotJson: "{\"activeFaction\":\"BLACK\"}",
      createdAt: now,
    })
  );

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("matches").doc("om_match_1").get());
});

test("Online Match Lifecycle: create room, query lobby, join with lower-Elo White, submit moves, terminal lock, rematch", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  const matchRef = aliceDb.collection("online_matches").doc("match_online_1");
  await assertSucceeds(matchRef.set(buildValidWaitingRoom(ALICE_UID, { hostElo: 1520 })));

  // Public lobby query succeeds for Bob
  await assertSucceeds(
    bobDb.collection("online_matches")
      .where("status", "==", "WAITING")
      .where("publicMatch", "==", true)
      .get()
  );

  // Room code query succeeds for Bob
  await assertSucceeds(
    bobDb.collection("online_matches")
      .where("roomCode", "==", "AB12CD")
      .where("status", "==", "WAITING")
      .get()
  );

  // Unfiltered list query is denied
  await assertFails(bobDb.collection("online_matches").get());

  // Host cannot join their own room as guest
  await assertFails(
    aliceDb.collection("online_matches").doc("match_online_1").update({
      guestUid: ALICE_UID,
      guestName: "Alice",
      guestElo: 1520,
      guestUncertainty: 250.0,
      whiteUid: ALICE_UID,
      blackUid: ALICE_UID,
      participantUids: [ALICE_UID, ALICE_UID],
      status: "ACTIVE",
      statusMessage: "Invalid",
      updatedAt: new Date(Date.now() - 500),
      lastMoveAt: new Date(Date.now() - 500),
    })
  );

  // Bob (Elo 1480 < Alice 1520) joins as guest -> Bob gets White!
  await assertSucceeds(
    bobDb.collection("online_matches").doc("match_online_1").update({
      guestUid: BOB_UID,
      guestName: "Bob",
      guestElo: 1480,
      guestUncertainty: 240.0,
      whiteUid: BOB_UID,
      blackUid: ALICE_UID,
      participantUids: [ALICE_UID, BOB_UID],
      status: "ACTIVE",
      statusMessage: "Bob (White, 1480) vs Alice (Black, 1520) — White to move!",
      updatedAt: new Date(Date.now() - 400),
      lastMoveAt: new Date(Date.now() - 400),
    })
  );

  // Both participants can query their active matches
  await assertSucceeds(
    aliceDb.collection("online_matches").where("participantUids", "array-contains", ALICE_UID).get()
  );
  await assertSucceeds(
    bobDb.collection("online_matches").where("participantUids", "array-contains", BOB_UID).get()
  );

  // Charlie (non-participant) cannot modify an active match or list Alice's matches
  await assertFails(
    charlieDb.collection("online_matches").where("participantUids", "array-contains", ALICE_UID).get()
  );
  await assertFails(
    charlieDb.collection("online_matches").doc("match_online_1").update({
      moveCount: 1,
      activeFaction: "BLACK",
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Bob submits first move
  await assertSucceeds(
    bobDb.collection("online_matches").doc("match_online_1").update({
      activeFaction: "BLACK",
      moveCount: 1,
      lastMoveSsn: "Pa4",
      lastMoveByUid: BOB_UID,
      blackTimeRemaining: 595,
      whiteTimeRemaining: 592,
      currentFen: "4glg4/11/p1p1p1p1p1p/11/11/11/11/P11/2p1p1p1p1p/11/4GLG4 [4C4A4S] 5 5 b - 0 1",
      stateSnapshotJson: "{\"activeFaction\":\"BLACK\"}",
      statusMessage: "Alice's turn",
      updatedAt: new Date(Date.now() - 250),
      lastMoveAt: new Date(Date.now() - 250),
    })
  );

  // Cannot decrease moveCount
  await assertFails(
    aliceDb.collection("online_matches").doc("match_online_1").update({
      moveCount: 0,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Alice resigns -> Terminal status
  await assertSucceeds(
    aliceDb.collection("online_matches").doc("match_online_1").update({
      status: "RESIGNATION",
      winnerUid: BOB_UID,
      winnerFaction: "BLACK",
      statusMessage: "Alice resigned. Bob wins!",
      updatedAt: new Date(Date.now() - 150),
    })
  );

  // Terminal lock: neither player can alter winner or moveCount afterwards
  await assertFails(
    aliceDb.collection("online_matches").doc("match_online_1").update({
      winnerUid: ALICE_UID,
      winnerFaction: "WHITE",
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Terminal post-game: Alice records own Elo and offers rematch
  await assertSucceeds(
    aliceDb.collection("online_matches").doc("match_online_1").update({
      eloRecordedUids: [ALICE_UID],
      rematchOfferedByUid: ALICE_UID,
      updatedAt: new Date(Date.now() - 50),
    })
  );

  // Neither player can delete the match document
  await assertFails(aliceDb.collection("online_matches").doc("match_online_1").delete());
});

test("Collective MCTS Brain: authenticated users can push and pull position heuristics", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("sovereign_mcts_brain").doc("pos_hash_1").set({
      visits: 12,
      whiteWins: 6.5,
      blackWins: 5.5,
      draws: 0.0,
      bestMove: "P_e4",
      lastUpdated: Date.now(),
    })
  );

  await assertSucceeds(
    aliceDb.collection("sovereign_mcts_meta").doc("global_stats").set({
      totalGamesPlayed: 5,
      totalUniquePositions: 42,
      totalSimulations: 350,
      lastActive: Date.now(),
    })
  );

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertSucceeds(bobDb.collection("sovereign_mcts_brain").doc("pos_hash_1").get());
  await assertSucceeds(bobDb.collection("sovereign_mcts_meta").doc("global_stats").get());
});
