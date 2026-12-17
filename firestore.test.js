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

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

test("Unauthenticated user: cannot read or write user profiles or match records", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      elo: 1200,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Authenticated owner: can create and update own profile with valid Elo", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 1000);

  // Valid profile creation
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Commander Alice",
      elo: 1200,
      wins: 0,
      losses: 0,
      draws: 0,
      surrenders: 0,
      gamesPlayed: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Update Elo rating after match/surrender
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      elo: 1176,
      losses: 1,
      surrenders: 1,
      gamesPlayed: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cannot modify another user's profile
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      elo: 1200,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Authenticated user: can record surrender match history under own subcollection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("matches").doc("match_1").set({
      matchId: "match_1",
      userId: ALICE_UID,
      outcome: "SURRENDER",
      mode: "VS_AI",
      winnerFaction: "BLACK",
      userFaction: "WHITE",
      movesCount: 14,
      eloBefore: 1200,
      eloAfter: 1176,
      eloDelta: -24,
      createdAt: now,
    })
  );

  // Bob cannot read Alice's match history
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("matches").doc("match_1").get());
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

  // Bob can pull collective heuristics
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertSucceeds(bobDb.collection("sovereign_mcts_brain").doc("pos_hash_1").get());
  await assertSucceeds(bobDb.collection("sovereign_mcts_meta").doc("global_stats").get());
});
