const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_vitals_123";
const BOB_UID = "bob_vitals_456";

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

test("Unauthenticated user cannot read or write profiles or readings", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("readings").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("readings").doc("r1").set({
      userId: ALICE_UID,
      localTimestampMs: Date.now() - 1000,
      source: "MANUAL",
      heartRate: 72,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create and update valid profile; cross-user access denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      name: "Alice Kumar",
      age: 29,
      gender: "FEMALE",
      heightCm: 165,
      weightKg: 60,
      activityLevel: "MODERATE",
      emergencyName: "Priya",
      emergencyPhone: "9876543210",
      dailyStepsGoal: 8000,
      sleepHoursGoal: 8,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid partial update preserving createdAt
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      dailyStepsGoal: 10000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user read & write blocked
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ name: "Hijack" }));

  // Immutable createdAt mutation blocked
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Valid MANUAL reading succeeds; DEMO reading & invalid BP rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("readings").doc("r_manual_1").set({
      userId: ALICE_UID,
      localTimestampMs: Date.now() - 2000,
      heartRate: 74,
      systolic: 118,
      diastolic: 76,
      steps: 6200,
      sleepHours: 7.5,
      source: "MANUAL",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // List own readings succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("readings").get()
  );

  // DEMO source MUST be rejected by rules
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("readings").doc("r_demo_bad").set({
      userId: ALICE_UID,
      localTimestampMs: Date.now() - 2000,
      heartRate: 70,
      source: "DEMO",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Diastolic >= Systolic rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("readings").doc("r_bad_bp").set({
      userId: ALICE_UID,
      localTimestampMs: Date.now() - 2000,
      systolic: 90,
      diastolic: 100,
      source: "MANUAL",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Extra ghost field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("readings").doc("r_ghost").set({
      userId: ALICE_UID,
      localTimestampMs: Date.now() - 2000,
      source: "MANUAL",
      isAdmin: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Predictions strictly isolated to owning user", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("predictions").doc("p1").set({
      userId: ALICE_UID,
      riskLevel: "LOW",
      riskScore: 10,
      stressScore: 24,
      factorsSummary: "No elevated risk factors",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("predictions").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("predictions").doc("p1").delete()
  );
});
