const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfile(uid, nowOffsetMs = -5000) {
  const ts = new Date(Date.now() + nowOffsetMs);
  return {
    userId: uid,
    displayName: "Alice",
    dailyGoalMl: 2500,
    unit: "ML",
    remindersEnabled: true,
    reminderIntervalMinutes: 60,
    wakeHour: 8,
    wakeMinute: 0,
    sleepHour: 22,
    sleepMinute: 0,
    skipWhenGoalMet: true,
    quickPresetsMl: [150, 250, 350, 500],
    createdAt: ts,
    updatedAt: ts,
  };
}

function validLog(uid, overrides = {}) {
  const ts = new Date(Date.now() - 5000);
  return {
    userId: uid,
    amountMl: 250,
    beverageType: "WATER",
    dateKey: "2026-12-12",
    loggedAtMillis: Date.now() - 5000,
    createdAt: ts,
    updatedAt: ts,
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

test("Unauthenticated users cannot read or write profiles or logs", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID)));
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("logs").get()
  );
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("logs").doc("log_1").set(validLog(ALICE_UID))
  );
});

test("Owner can create, read, and partially update their profile", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ref = alice.collection("users").doc(ALICE_UID);

  await assertSucceeds(ref.set(validProfile(ALICE_UID)));
  await assertSucceeds(ref.get());
  await assertSucceeds(
    ref.update({
      dailyGoalMl: 3000,
      unit: "OZ",
      reminderIntervalMinutes: 90,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject listing top-level users collection
  await assertFails(alice.collection("users").get());
  // Reject immutable createdAt mutation
  await assertFails(
    ref.update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Reject ghost field injection
  await assertFails(
    ref.update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Reject future timestamp
  await assertFails(
    ref.update({
      dailyGoalMl: 2000,
      updatedAt: new Date(Date.now() + 60000),
    })
  );
  // Reject out-of-range goal
  await assertFails(
    ref.update({
      dailyGoalMl: 200,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Allow valid personalized goal metrics update
  await assertSucceeds(
    ref.update({
      dailyGoalMl: 2950,
      weightKg: 72,
      weightUnit: "KG",
      activityLevel: "MODERATE",
      weatherCondition: "WARM",
      humidOrDryAir: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Reject invalid weight bounds and invalid activity enum
  await assertFails(
    ref.update({
      weightKg: 10,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    ref.update({
      activityLevel: "SUPER_ACTIVE",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Cross-user access to profile and logs is strictly denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(BOB_UID).set(validProfile(BOB_UID));
    await db
      .collection("users")
      .doc(BOB_UID)
      .collection("logs")
      .doc("bob_log_1")
      .set(validLog(BOB_UID));
  });

  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(alice.collection("users").doc(BOB_UID).get());
  await assertFails(alice.collection("users").doc(BOB_UID).update({ dailyGoalMl: 1000 }));
  await assertFails(alice.collection("users").doc(BOB_UID).collection("logs").get());
  await assertFails(
    alice.collection("users").doc(BOB_UID).collection("logs").doc("bob_log_1").delete()
  );
  await assertFails(
    alice
      .collection("users")
      .doc(ALICE_UID)
      .collection("logs")
      .doc("spoof_log")
      .set(validLog(BOB_UID))
  );
});

test("Owner can create, query, update, and delete hydration logs with Kotlin-aligned payloads", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const logsRef = alice.collection("users").doc(ALICE_UID).collection("logs");

  // Empty subcollection list query succeeds
  await assertSucceeds(logsRef.orderBy("loggedAtMillis", "desc").limit(200).get());

  // Create without optional note and without @DocumentId "id"
  await assertSucceeds(logsRef.doc("log_1").set(validLog(ALICE_UID)));

  // Create with optional note
  await assertSucceeds(
    logsRef.doc("log_2").set(validLog(ALICE_UID, { beverageType: "TEA", note: "Chamomile" }))
  );

  // Reject redundant @DocumentId "id" field inside document body
  await assertFails(
    logsRef.doc("log_bad_id").set(validLog(ALICE_UID, { id: "log_bad_id" }))
  );

  // Reject invalid beverage enum casing
  await assertFails(
    logsRef.doc("log_bad_enum").set(validLog(ALICE_UID, { beverageType: "water" }))
  );

  // Reject invalid amount bounds
  await assertFails(
    logsRef.doc("log_bad_amt").set(validLog(ALICE_UID, { amountMl: 0 }))
  );
  await assertFails(
    logsRef.doc("log_bad_amt2").set(validLog(ALICE_UID, { amountMl: 9999 }))
  );

  // Reject invalid dateKey format
  await assertFails(
    logsRef.doc("log_bad_date").set(validLog(ALICE_UID, { dateKey: "12/12/2026" }))
  );

  // Reject null optional note (Kotlin must omit null keys)
  await assertFails(
    logsRef.doc("log_null_note").set(validLog(ALICE_UID, { note: null }))
  );

  // Valid partial update preserving createdAt and userId
  await assertSucceeds(
    logsRef.doc("log_1").update({
      amountMl: 350,
      note: "Refilled glass",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Ordered query matches Kotlin repository query
  await assertSucceeds(logsRef.orderBy("loggedAtMillis", "desc").limit(200).get());

  // Delete succeeds
  await assertSucceeds(logsRef.doc("log_1").delete());
});
