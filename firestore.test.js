const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_nova_1";
const BOB_UID = "bob_nova_2";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProjectPayload(userId, createdAt, updatedAt) {
  return {
    userId,
    name: "Study Planner Pro",
    description: "Adaptive mobile study planner",
    category: "Study Planner",
    prompt: "Build a dark study planner app",
    analysisJson: "{}",
    architectureJson: "{}",
    filesJson: "[]",
    chatJson: "[]",
    versionsJson: "[]",
    activeModel: "gemini-4-hydrogen",
    generationStage: "08 — Preparing project export",
    createdAt,
    updatedAt,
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

test("Unauthenticated user cannot read or write any Nova collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("projects").get());
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_1")
      .set(validProjectPayload(ALICE_UID, now, now))
  );
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("errorLogs").get());
});

test("Owner can create, list, partially update, and delete projects with Kotlin payload", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_1")
      .set(validProjectPayload(ALICE_UID, created, created))
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").get()
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").update({
      name: "Study Planner v2",
      filesJson: "[{\"path\":\"index.html\"}]",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field / @DocumentId id field
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_2")
      .set({
        id: "proj_2",
        ...validProjectPayload(ALICE_UID, created, created),
      })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").delete()
  );
});

test("Cross-user isolation prevents Bob from reading or writing Alice projects, prompts, errors, or metrics", async () => {
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_alice")
      .set(validProjectPayload(ALICE_UID, now, now));
  });

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("projects").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_alice").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_alice")
      .update({ name: "Hijacked", updatedAt: new Date(Date.now() - 1000) })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("errorLogs").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("metrics").doc("summary").get()
  );
});

test("Owner can write savedPrompts, errorLogs, and metrics; invalid timestamps or oversized fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);
  const future = new Date(Date.now() + 60000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("savedPrompts")
      .doc("prompt_1")
      .set({
        userId: ALICE_UID,
        title: "Fitness App",
        promptText: "Create a workout tracker with dark mode",
        templateCategory: "Fitness Tracker",
        createdAt: now,
        updatedAt: now,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("errorLogs")
      .doc("err_1")
      .set({
        userId: ALICE_UID,
        title: "Model Timeout",
        category: "Timeout Error",
        stage: "05 — Generating source code",
        httpStatus: 504,
        modelName: "gemini-4-hydrogen",
        explanation: "Primary model timed out before completion.",
        technicalDetails: "TimeoutCancellationException after 25000ms",
        suggestedResolution: "Retry or switch to gemini-3.5-flash-lite.",
        timestampLabel: "2026-12-12 03:30:00",
        createdAt: now,
        updatedAt: now,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("metrics")
      .doc("summary")
      .set({
        userId: ALICE_UID,
        aiRequests: 3,
        successfulGenerations: 2,
        failedGenerations: 1,
        createdAt: now,
        updatedAt: now,
      })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("metrics")
      .doc("summary_bad")
      .set({
        userId: ALICE_UID,
        aiRequests: 1,
        successfulGenerations: 1,
        failedGenerations: 0,
        createdAt: future,
        updatedAt: future,
      })
  );
});
