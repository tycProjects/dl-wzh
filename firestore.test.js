const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_ethio_01";
const BOB_UID = "bob_ethio_02";
const ADMIN_UID = "admin_ethio_99";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastTime(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

function futureTime() {
  return new Date(Date.now() + 120000);
}

function validUserProfile(uid, username = "abebe_creator") {
  const ts = pastTime();
  return {
    userId: uid,
    username,
    displayName: "Abebe Bikila",
    bio: "Addis Ababa creator",
    avatarUrl: "",
    visibility: "public",
    verified: false,
    followersCount: 0,
    followingCount: 0,
    likesCount: 0,
    videosCount: 0,
    language: "am",
    category: "Music",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validVideoPayload(uid) {
  const ts = pastTime();
  return {
    creatorId: uid,
    creatorUsername: "abebe_creator",
    creatorDisplayName: "Abebe Bikila",
    creatorAvatarUrl: "",
    caption: "Addis twilight groove #ethiotik #addis",
    videoUrl: "https://example.com/hls/master.m3u8",
    thumbnailUrl: "",
    soundId: "sound_1",
    soundTitle: "Tizita Modern Beat",
    hashtags: ["ethiotik", "addis"],
    category: "Music",
    language: "am",
    filterName: "Addis Gold",
    durationSec: 28,
    resolution: "1080x1920",
    visibility: "public",
    status: "published",
    likesCount: 0,
    commentsCount: 0,
    sharesCount: 0,
    viewsCount: 0,
    favoritesCount: 0,
    createdAt: ts,
    updatedAt: ts,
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

test("Unauthenticated users are blocked from reading and writing all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("videos").where("visibility", "==", "public").where("status", "==", "published").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID)));
  await assertFails(unauthDb.collection("videos").doc("vid_1").set(validVideoPayload(ALICE_UID)));
});

test("User profile creation, self-update, verified anti-escalation, and PII isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Valid create
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID)));

  // Reject self-verification escalation on create
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      ...validUserProfile(BOB_UID, "bob_creator"),
      verified: true,
    })
  );

  // Reject ghost field shadow update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      bio: "Updated bio",
      ghostField: "hack",
      updatedAt: pastTime(1000),
    })
  );

  // Valid partial profile edit
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      bio: "Filmmaker in Addis Ababa",
      updatedAt: pastTime(1000),
    })
  );

  // Private PII doc is owner-only
  const privPayload = {
    userId: ALICE_UID,
    email: "alice@example.com",
    privateAccount: false,
    allowComments: true,
    allowDuet: true,
    allowMessages: true,
    preferredLanguage: "am",
    preferredCategories: ["Music", "Dance"],
    coinBalance: 500,
    creatorEarningsEtb: 120.5,
    blockedUserIds: [],
    createdAt: pastTime(),
    updatedAt: pastTime(),
  };
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("private").doc("settings").set(privPayload)
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("private").doc("settings").get()
  );

  // Public creators list query succeeds with visibility filter; unfiltered fails
  await assertSucceeds(bobDb.collection("users").where("visibility", "==", "public").get());
  await assertFails(bobDb.collection("users").get());
});

test("Video creation, filtered feed queries, engagement updates, and comment parent gate", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Create video
  await assertSucceeds(aliceDb.collection("videos").doc("vid_01").set(validVideoPayload(ALICE_UID)));

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("videos").doc("vid_future").set({
      ...validVideoPayload(ALICE_UID),
      createdAt: futureTime(),
    })
  );

  // Reject extra @DocumentId 'id' field
  await assertFails(
    aliceDb.collection("videos").doc("vid_extra_id").set({
      id: "vid_extra_id",
      ...validVideoPayload(ALICE_UID),
    })
  );

  // Filtered Kotlin feed query succeeds; unfiltered fails
  await assertSucceeds(
    bobDb.collection("videos")
      .where("visibility", "==", "public")
      .where("status", "==", "published")
      .get()
  );
  await assertFails(bobDb.collection("videos").get());

  // Bob likes video (+1) succeeds, +50 fails
  await assertSucceeds(
    bobDb.collection("videos").doc("vid_01").update({
      likesCount: 1,
      updatedAt: pastTime(1000),
    })
  );
  await assertFails(
    bobDb.collection("videos").doc("vid_01").update({
      likesCount: 51,
      updatedAt: pastTime(500),
    })
  );

  // Bob cannot hijack Alice's caption
  await assertFails(
    bobDb.collection("videos").doc("vid_01").update({
      caption: "Hijacked",
      updatedAt: pastTime(500),
    })
  );

  // Comment create succeeds on existing video, fails on non-existent video
  const commentPayload = {
    videoId: "vid_01",
    authorId: BOB_UID,
    authorUsername: "bob_creator",
    authorAvatarUrl: "",
    text: "Incredible vibe!",
    likesCount: 0,
    createdAt: pastTime(1000),
    updatedAt: pastTime(1000),
  };
  await assertSucceeds(
    bobDb.collection("videos").doc("vid_01").collection("comments").doc("c_1").set(commentPayload)
  );
  await assertSucceeds(
    bobDb.collection("videos").doc("vid_01").collection("comments").where("videoId", "==", "vid_01").get()
  );
  await assertFails(
    bobDb.collection("videos").doc("missing_vid").collection("comments").doc("c_2").set({
      ...commentPayload,
      videoId: "missing_vid",
    })
  );
});

test("User subcollections (likes, favorites, following, notifications, transactions) and DMs", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("likes").doc("vid_01").set({
      videoId: "vid_01",
      creatorId: BOB_UID,
      createdAt: pastTime(),
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("likes").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("likes").get());

  // Cross-user notification creation succeeds for actor, read restricted to recipient
  await assertSucceeds(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_1").set({
      recipientId: ALICE_UID,
      actorId: BOB_UID,
      actorUsername: "bob_creator",
      type: "like",
      title: "New Like",
      body: "@bob_creator liked your video",
      targetVideoId: "vid_01",
      unread: true,
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("notifications").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("notifications").get());

  // Direct message conversation & participant isolation
  const convId = `${ALICE_UID}_${BOB_UID}`;
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).set({
      participantIds: [ALICE_UID, BOB_UID],
      participantNames: { [ALICE_UID]: "Abebe", [BOB_UID]: "Bob" },
      lastMessage: "Selam!",
      lastSenderId: ALICE_UID,
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );
  await assertSucceeds(
    bobDb.collection("conversations").where("participantIds", "array-contains", BOB_UID).get()
  );
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("m_1").set({
      conversationId: convId,
      senderId: BOB_UID,
      senderUsername: "bob_creator",
      participantIds: [ALICE_UID, BOB_UID],
      text: "Selam Abebe!",
      createdAt: pastTime(1000),
    })
  );

  // Outsider cannot read conversation, unfiltered messages, or specific message
  const carolDb = testEnv.authenticatedContext("carol_outsider").firestore();
  await assertFails(carolDb.collection("conversations").doc(convId).get());
  await assertFails(carolDb.collection("conversations").doc(convId).collection("messages").get());
  await assertFails(carolDb.collection("conversations").doc(convId).collection("messages").doc("m_1").get());
});

test("LIVE session terminal state locking and Admin moderation checks email_verified", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const spoofAdminDb = testEnv.authenticatedContext("spoof_uid", {
    email: "ahma49089@gmail.com",
    email_verified: false,
  }).firestore();
  const realAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: "ahma49089@gmail.com",
    email_verified: true,
  }).firestore();

  // Start and end LIVE session
  await assertSucceeds(
    aliceDb.collection("liveSessions").doc("live_1").set({
      hostId: ALICE_UID,
      hostUsername: "abebe_creator",
      hostDisplayName: "Abebe",
      title: "Addis Jazz Jam",
      category: "Music",
      status: "live",
      viewerCount: 1,
      likesCount: 0,
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );
  await assertSucceeds(
    aliceDb.collection("liveSessions").doc("live_1").update({
      status: "ended",
      updatedAt: pastTime(1000),
    })
  );
  // Once ended, host cannot reopen
  await assertFails(
    aliceDb.collection("liveSessions").doc("live_1").update({
      status: "live",
      updatedAt: pastTime(500),
    })
  );

  // Moderation report
  await assertSucceeds(
    aliceDb.collection("reports").doc("rep_1").set({
      reporterId: ALICE_UID,
      targetType: "video",
      targetId: "vid_01",
      reason: "Spam",
      details: "Duplicate spam upload",
      status: "open",
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );

  // Unverified spoof email rejected; verified admin allowed
  await assertFails(
    spoofAdminDb.collection("reports").doc("rep_1").update({
      status: "resolved",
      updatedAt: pastTime(500),
    })
  );
  await assertSucceeds(
    realAdminDb.collection("reports").doc("rep_1").update({
      status: "resolved",
      updatedAt: pastTime(500),
    })
  );
});
