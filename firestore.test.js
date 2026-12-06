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

test("Unauthenticated user cannot read or write Prime Family data", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("chats").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      phoneNumber: "+1 555 0100",
      displayName: "Alice",
      familyRole: "Head of Family",
      autoReplyEnabled: false,
      autoReplyText: "",
      chatTheme: "OBSIDIAN_GOLD",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create and update UserProfile, ChatThread, and ChatMessage", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      phoneNumber: "+1 555 0100",
      displayName: "Hamza",
      familyRole: "Head of Family",
      autoReplyEnabled: false,
      autoReplyText: "I will call back soon.",
      chatTheme: "OBSIDIAN_GOLD",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      autoReplyEnabled: true,
      lastBackupLabel: "Backed up just now",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("chats").doc("baba").set({
      userId: ALICE_UID,
      contactName: "Baba",
      contactRole: "Father",
      avatarKey: "baba",
      lastMessage: "Assalam o Alaikum",
      lastTimeLabel: "09:15 AM",
      unreadCount: 1,
      online: true,
      goldenVerified: true,
      groupChat: false,
      secretMode: false,
      hiddenChat: false,
      themeId: "OBSIDIAN_GOLD",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("chats").doc("baba")
      .collection("messages").doc("msg_1").set({
        userId: ALICE_UID,
        senderName: "Baba",
        fromMe: false,
        text: "Khairiyat?",
        messageType: "TEXT",
        destroyed: false,
        timeLabel: "09:15 AM",
        createdAt: created,
        updatedAt: created,
      })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("chats").doc("baba")
      .collection("messages").doc("msg_1").update({
        translatedText: "All well?",
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  // Reject ghost field & future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("chats").doc("baba").update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("chats").doc("future").set({
      userId: ALICE_UID,
      contactName: "Future",
      contactRole: "Test",
      avatarKey: "baba",
      lastMessage: "Hi",
      lastTimeLabel: "Now",
      unreadCount: 0,
      online: true,
      goldenVerified: true,
      groupChat: false,
      secretMode: false,
      hiddenChat: false,
      themeId: "OBSIDIAN_GOLD",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Owner can manage Kharcha, CalendarEvents, Reels, SOS, and Statuses; cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("kharcha").doc("k1").set({
      userId: ALICE_UID,
      title: "Grocery & Dates",
      amount: 4500,
      category: "Groceries",
      paidBy: "Baba",
      dateLabel: "Today",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("calendarEvents").doc("c1").set({
      userId: ALICE_UID,
      title: "Ammi Birthday",
      dateLabel: "Dec 18",
      category: "BIRTHDAY",
      notes: "Family dinner",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("reels").doc("r1").set({
      userId: ALICE_UID,
      title: "Sunday Family Tea",
      authorName: "Sara",
      musicTitle: "Golden Dusk",
      accentStyle: "GOLD",
      liked: false,
      likesCount: 12,
      commentsCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("reels").doc("r1").update({
      liked: true,
      likesCount: 13,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sosAlerts").doc("s1").set({
      userId: ALICE_UID,
      latitude: 24.8607,
      longitude: 67.0011,
      status: "ACTIVE",
      createdAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("statuses").doc("st1").set({
      userId: ALICE_UID,
      authorName: "Sara",
      caption: "Evening chai with family",
      musicTrack: "Sufi Gold Lo-Fi",
      createdAt: created,
    })
  );

  // Cross-user isolation checks
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("chats").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("kharcha").doc("k1").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("kharcha").doc("k2").set({
      userId: BOB_UID,
      title: "Hack",
      amount: 100,
      category: "Bills",
      paidBy: "Bob",
      dateLabel: "Today",
      createdAt: created,
      updatedAt: created,
    })
  );
});
