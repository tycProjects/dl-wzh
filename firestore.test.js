const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_enterprise_123";
const BOB_UID = "bob_enterprise_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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

test("Unauthenticated user: denied across all Nexus AI collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("conversations").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("canvasDocs").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("knowledgeDocs").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("auditLogs").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Intruder",
      roleTitle: "Hacker",
      customInstructions: "",
      preferredLanguage: "Auto",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("UserProfile: owner create/update succeeds; shadow fields, future timestamps, and cross-user access denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      roleTitle: "Principal AI Architect",
      customInstructions: "Be concise and architectural.",
      preferredLanguage: "Auto",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Partial update preserving createdAt and userId
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      roleTitle: "Staff AI Engineer",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject shadow/ghost field injection
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject cross-user read and write
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      roleTitle: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Reject listing /users root
  await assertFails(aliceDb.collection("users").get());
});

test("Conversations & Messages: owner CRUD, list query, and security bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  const convRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("conversations")
    .doc("conv_1");

  await assertSucceeds(
    convRef.set({
      userId: ALICE_UID,
      title: "Enterprise Architecture Design",
      agentRole: "PLANNER",
      engineId: "gemini-3.8-flash",
      lastMessagePreview: "Let's design a resilient AI gateway.",
      messageCount: 1,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject @DocumentId "id" key in create payload
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("conversations")
      .doc("conv_bad")
      .set({
        id: "conv_bad",
        userId: ALICE_UID,
        title: "Bad ID",
        agentRole: "ORCHESTRATOR",
        engineId: "gemini-3.8-flash",
        lastMessagePreview: "",
        messageCount: 0,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Reject tampered future timestamp
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("conversations")
      .doc("conv_future")
      .set({
        userId: ALICE_UID,
        title: "Future",
        agentRole: "ORCHESTRATOR",
        engineId: "gemini-3.8-flash",
        lastMessagePreview: "",
        messageCount: 0,
        createdAt: new Date(Date.now() + 60000),
        updatedAt: new Date(Date.now() + 60000),
      })
  );

  // Owner list query succeeds; Bob list query fails
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("conversations").get()
  );

  // Messages subcollection create & list
  const msgRef = convRef.collection("messages").doc("msg_1");
  await assertSucceeds(
    msgRef.set({
      userId: ALICE_UID,
      role: "assistant",
      content: "Here is the multi-agent architecture plan.",
      engineLabel: "Gemini 3.8 Flash",
      agentRole: "PLANNER",
      latencyMs: 820,
      ragSourcesCount: 2,
      piiScrubbedCount: 1,
      createdAt: created,
    })
  );

  await assertSucceeds(convRef.collection("messages").get());
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("conversations")
      .doc("conv_1")
      .collection("messages")
      .get()
  );

  // Messages are append-only (update denied)
  await assertFails(msgRef.update({ content: "Tampered" }));
});

test("CanvasDocs, KnowledgeDocs & AuditLogs: owner operations succeed, cross-user & invalid payloads fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  // CanvasDoc
  const canvasRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("canvasDocs")
    .doc("canvas_1");
  await assertSucceeds(
    canvasRef.set({
      userId: ALICE_UID,
      title: "API Gateway Spec",
      language: "Kotlin",
      content: "fun routeRequest() = Unit",
      summary: "Gateway router prototype",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    canvasRef.update({
      content: "fun routeRequest(id: String) = id",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("canvasDocs")
      .doc("canvas_1")
      .get()
  );

  // KnowledgeDoc (RAG)
  const kbRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("knowledgeDocs")
    .doc("kb_1");
  await assertSucceeds(
    kbRef.set({
      userId: ALICE_UID,
      title: "Security Policy",
      category: "Policy",
      content: "Always scrub PII before routing external inference requests.",
      tags: ["security", "pii", "rag"],
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    kbRef.update({
      active: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Oversized tags array (> 10) rejected
  await assertFails(
    kbRef.update({
      tags: ["1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11"],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // AuditLog (append-only)
  const auditRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("auditLogs")
    .doc("log_1");
  await assertSucceeds(
    auditRef.set({
      userId: ALICE_UID,
      engine: "Gemini AI Logic",
      modelName: "gemini-3.8-flash",
      agentRole: "CODING",
      actionType: "chat",
      status: "success",
      latencyMs: 640,
      piiRedacted: 0,
      createdAt: created,
    })
  );
  await assertFails(auditRef.update({ status: "error" }));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("auditLogs").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("auditLogs").get()
  );
});
