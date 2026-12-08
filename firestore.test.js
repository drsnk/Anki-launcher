const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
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

test("Unauthenticated user: cannot read or write launcher profiles or flashcards", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      dockPosition: "RIGHT",
      themeMode: "SAGE_DARK",
      batteryEcoMode: true,
      dockPackages: ["com.android.settings"],
      dailyGoal: 20,
      reviewedToday: 0,
      streakDays: 3,
      lastReviewDate: "2026-12-07",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("flashcards").get()
  );
});

test("Authenticated owner: valid LauncherProfile create & partial updates succeed; shadow fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      dockPosition: "RIGHT",
      themeMode: "SAGE_DARK",
      batteryEcoMode: true,
      dockPackages: ["com.android.dialer", "com.android.settings"],
      dailyGoal: 25,
      reviewedToday: 0,
      streakDays: 5,
      lastReviewDate: "2026-12-06",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Action 1: Switch dock to LEFT & change theme
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      dockPosition: "LEFT",
      themeMode: "OLED_ECO",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Action 2: Record Anki review streak
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      reviewedToday: 1,
      streakDays: 6,
      lastReviewDate: "2026-12-07",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject shadow field or invalid dockPosition enum
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      dockPosition: "TOP",
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Authenticated owner: valid AnkiFlashcard create, list query, SM-2 update & edit succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Mirror Kotlin create payload (no @DocumentId `id` field)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("flashcards").doc("card_1").set({
      userId: ALICE_UID,
      deckName: "Neuroscience Core",
      front: "What is the resting membrane potential of a typical neuron?",
      back: "Approximately -70 mV, maintained primarily by the Na+/K+ ATPase pump and potassium leak channels.",
      hint: "Think negative millivolts near potassium equilibrium.",
      tags: ["neuro", "physiology"],
      intervalDays: 0,
      easeFactorPermille: 2500,
      repetitions: 0,
      lapses: 0,
      dueEpochMillis: 1700000000000,
      cardState: "NEW",
      lastRating: "NONE",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Mirror Kotlin list query on user subcollection
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("flashcards").get()
  );

  // Mirror Action 1: SM-2 review grading partial update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("flashcards").doc("card_1").update({
      intervalDays: 1,
      easeFactorPermille: 2500,
      repetitions: 1,
      lapses: 0,
      dueEpochMillis: 1700086400000,
      cardState: "REVIEW",
      lastRating: "GOOD",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Mirror Action 2: Edit card content partial update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("flashcards").doc("card_1").update({
      deckName: "Neuroscience Core",
      front: "What is the typical resting membrane potential of a neuron?",
      back: "-70 mV (maintained by K+ leak channels and Na+/K+ pump).",
      hint: "Around -70 mV",
      tags: ["neuro"],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject @DocumentId `id` key in document payload
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("flashcards").doc("card_2").set({
      id: "card_2",
      userId: ALICE_UID,
      deckName: "Neuroscience Core",
      front: "Q",
      back: "A",
      hint: "",
      tags: [],
      intervalDays: 0,
      easeFactorPermille: 2500,
      repetitions: 0,
      lapses: 0,
      dueEpochMillis: 1700000000000,
      cardState: "NEW",
      lastRating: "NONE",
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Cross-user isolation: Bob cannot read or write Alice's launcher profile or Anki flashcards", async () => {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("users").doc(ALICE_UID).collection("flashcards").doc("card_1").set({
      userId: ALICE_UID,
      deckName: "Deck",
      front: "Front",
      back: "Back",
      hint: "",
      tags: [],
      intervalDays: 1,
      easeFactorPermille: 2500,
      repetitions: 1,
      lapses: 0,
      dueEpochMillis: 1700000000000,
      cardState: "REVIEW",
      lastRating: "GOOD",
      createdAt: now,
      updatedAt: now,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("flashcards").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("flashcards").doc("card_1").delete()
  );
});
