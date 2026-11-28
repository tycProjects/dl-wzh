const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_01";
const BOB_UID = "bob_uid_02";
const CHARLIE_UID = "charlie_uid_03";
const ADMIN_UID = "admin_uid_00";
const ADMIN_EMAIL = "vansang2019lk@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 2000) {
  return new Date(Date.now() - msOffset);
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

test("Unauthenticated users are denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("public_profiles").where("discoverable", "==", true).get());
  await assertFails(unauthDb.collection("posts").where("audience", "==", "PUBLIC").get());
  await assertFails(unauthDb.collection("stories").where("audience", "==", "PUBLIC").get());
  await assertFails(
    unauthDb.collection("posts").doc("p1").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      authorHandle: "alice",
      caption: "Hello",
      hashtags: [],
      mediaTypes: ["PHOTO"],
      mediaDataList: ["abc"],
      mediaLocalUris: [""],
      mediaFilters: ["ORIGINAL"],
      mediaRotations: [0],
      audience: "PUBLIC",
      allowedUids: [ALICE_UID],
      likeCount: 0,
      commentCount: 0,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("User onboarding: claim username, create user account + public profile, and reject cross-user hijacking", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("usernames").doc("alice_vn").set({
      uid: ALICE_UID,
      createdAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      username: "alice_vn",
      displayName: "Alice",
      bio: "Hello",
      defaultAudience: "FRIENDS",
      discoverable: true,
      blockedUids: [],
      notifyLikes: true,
      notifyComments: true,
      notifyFriends: true,
      notifyMessages: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("public_profiles").doc(ALICE_UID).set({
      uid: ALICE_UID,
      username: "alice_vn",
      displayName: "Alice",
      bio: "Hello",
      discoverable: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Alice can read own account and update settings without mutating createdAt
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      defaultAudience: "PUBLIC",
      discoverable: false,
      updatedAt: pastDate(500),
    })
  );

  // Tampering createdAt fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(100),
      updatedAt: pastDate(100),
    })
  );

  // Bob cannot read Alice's private user doc or steal Alice's username
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("usernames").doc("alice_vn").delete());
  await assertSucceeds(bobDb.collection("public_profiles").doc(ALICE_UID).get());
  await assertSucceeds(bobDb.collection("public_profiles").where("discoverable", "==", true).get());
});

test("Posts visibility, queries, reactions, comments, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const ts = pastDate(8000);

  // Alice creates a PUBLIC post
  await assertSucceeds(
    aliceDb.collection("posts").doc("post_pub").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      authorHandle: "alice_vn",
      caption: "Sunset #travel",
      hashtags: ["travel"],
      location: "Da Nang",
      mediaTypes: ["PHOTO"],
      mediaDataList: ["base64_thumb"],
      mediaLocalUris: [""],
      mediaFilters: ["OCEANIC"],
      mediaRotations: [0],
      audience: "PUBLIC",
      allowedUids: [ALICE_UID],
      likeCount: 0,
      commentCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Alice creates a SPECIFIC post visible only to Bob
  await assertSucceeds(
    aliceDb.collection("posts").doc("post_bob").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      authorHandle: "alice_vn",
      caption: "Private to Bob",
      hashtags: [],
      mediaTypes: ["PHOTO"],
      mediaDataList: ["base64_thumb"],
      mediaLocalUris: [""],
      mediaFilters: ["ORIGINAL"],
      mediaRotations: [0],
      audience: "SPECIFIC",
      allowedUids: [ALICE_UID, BOB_UID],
      likeCount: 0,
      commentCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Alice creates a PRIVATE (Only me) post
  await assertSucceeds(
    aliceDb.collection("posts").doc("post_priv").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      authorHandle: "alice_vn",
      caption: "Only me",
      hashtags: [],
      mediaTypes: ["PHOTO"],
      mediaDataList: ["base64_thumb"],
      mediaLocalUris: [""],
      mediaFilters: ["NOIR"],
      mediaRotations: [90],
      audience: "PRIVATE",
      allowedUids: [ALICE_UID],
      likeCount: 0,
      commentCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Extra @DocumentId 'id' key must fail
  await assertFails(
    aliceDb.collection("posts").doc("post_bad").set({
      id: "post_bad",
      authorId: ALICE_UID,
      authorName: "Alice",
      authorHandle: "alice_vn",
      caption: "Invalid",
      hashtags: [],
      mediaTypes: ["PHOTO"],
      mediaDataList: ["x"],
      mediaLocalUris: [""],
      mediaFilters: ["ORIGINAL"],
      mediaRotations: [0],
      audience: "PUBLIC",
      allowedUids: [ALICE_UID],
      likeCount: 0,
      commentCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob can read post_pub and post_bob, but NOT post_priv
  await assertSucceeds(bobDb.collection("posts").doc("post_pub").get());
  await assertSucceeds(bobDb.collection("posts").doc("post_bob").get());
  await assertFails(bobDb.collection("posts").doc("post_priv").get());

  // Charlie cannot read post_bob or post_priv
  await assertFails(charlieDb.collection("posts").doc("post_bob").get());
  await assertFails(charlieDb.collection("posts").doc("post_priv").get());

  // Filtered Kotlin repository queries succeed; unfiltered collection list fails
  await assertSucceeds(bobDb.collection("posts").where("audience", "==", "PUBLIC").get());
  await assertSucceeds(bobDb.collection("posts").where("allowedUids", "array-contains", BOB_UID).get());
  await assertFails(bobDb.collection("posts").get());

  // Bob checks non-existent reaction doc first (mirrors toggleReaction), then creates reaction + increments likeCount
  await assertSucceeds(
    bobDb.collection("posts").doc("post_pub").collection("reactions").doc(BOB_UID).get()
  );
  await assertSucceeds(
    bobDb.collection("posts").doc("post_pub").collection("reactions").doc(BOB_UID).set({
      userId: BOB_UID,
      postAuthorId: ALICE_UID,
      audience: "PUBLIC",
      allowedUids: [ALICE_UID],
      reaction: "LOVE",
      createdAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    bobDb.collection("posts").doc("post_pub").update({
      likeCount: 1,
      updatedAt: pastDate(900),
    })
  );

  // Bob cannot edit Alice's caption or delete Alice's post
  await assertFails(
    bobDb.collection("posts").doc("post_pub").update({
      caption: "Hacked",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(bobDb.collection("posts").doc("post_pub").delete());

  // Bob can comment on post_pub and read public comments; Charlie cannot read comments on post_bob
  await assertSucceeds(
    bobDb.collection("posts").doc("post_pub").collection("comments").doc("c1").set({
      authorId: BOB_UID,
      authorName: "Bob",
      authorHandle: "bob_vn",
      postAuthorId: ALICE_UID,
      audience: "PUBLIC",
      allowedUids: [ALICE_UID],
      text: "Great shot @alice_vn!",
      mentions: ["alice_vn"],
      createdAt: pastDate(800),
    })
  );
  await assertSucceeds(
    bobDb.collection("posts").doc("post_pub").collection("comments").where("audience", "==", "PUBLIC").get()
  );
  await assertFails(
    charlieDb.collection("posts").doc("post_bob").collection("comments").where("allowedUids", "array-contains", BOB_UID).get()
  );
});

test("Stories, friendships, shared albums, inbox, notifications, DMs, and reports", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const ts = pastDate(5000);

  // Story
  await assertSucceeds(
    aliceDb.collection("stories").doc("s1").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      authorHandle: "alice_vn",
      mediaType: "PHOTO",
      mediaData: "story_b64",
      audience: "FRIENDS",
      allowedUids: [ALICE_UID, BOB_UID],
      createdAt: ts,
      expiresAtMillis: Date.now() + 86400000,
    })
  );
  await assertSucceeds(bobDb.collection("stories").where("allowedUids", "array-contains", BOB_UID).get());
  await assertFails(charlieDb.collection("stories").doc("s1").get());

  // Friendship request & acceptance
  const pairId = `${ALICE_UID}_${BOB_UID}`;
  await assertSucceeds(
    aliceDb.collection("friendships").doc(pairId).set({
      uids: [ALICE_UID, BOB_UID],
      requesterId: ALICE_UID,
      recipientId: BOB_UID,
      status: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  // Requester cannot self-accept
  await assertFails(
    aliceDb.collection("friendships").doc(pairId).update({
      status: "ACCEPTED",
      updatedAt: pastDate(500),
    })
  );
  // Recipient accepts
  await assertSucceeds(
    bobDb.collection("friendships").doc(pairId).update({
      status: "ACCEPTED",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(charlieDb.collection("friendships").doc(pairId).get());

  // Shared album & item addition by member Bob
  await assertSucceeds(
    aliceDb.collection("albums").doc("alb_1").set({
      ownerId: ALICE_UID,
      title: "Hoi An Trip",
      memberUids: [ALICE_UID, BOB_UID],
      itemCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    bobDb.collection("albums").doc("alb_1").collection("items").doc("item_1").set({
      albumId: "alb_1",
      uploaderId: BOB_UID,
      uploaderName: "Bob",
      memberUids: [ALICE_UID, BOB_UID],
      mediaType: "PHOTO",
      mediaData: "album_img_b64",
      createdAt: pastDate(400),
    })
  );
  await assertSucceeds(
    bobDb.collection("albums").doc("alb_1").update({
      coverData: "album_img_b64",
      itemCount: 1,
      updatedAt: pastDate(300),
    })
  );
  await assertFails(charlieDb.collection("albums").doc("alb_1").get());

  // Saved, Shared Inbox, Notifications
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("saved").doc("post_pub").set({
      postId: "post_pub",
      createdAt: pastDate(300),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(BOB_UID).collection("shared_inbox").doc("sh_1").set({
      recipientId: BOB_UID,
      senderId: ALICE_UID,
      senderName: "Alice",
      senderHandle: "alice_vn",
      postId: "post_pub",
      note: "Check this out",
      createdAt: pastDate(300),
    })
  );
  await assertFails(charlieDb.collection("users").doc(BOB_UID).collection("shared_inbox").get());

  await assertSucceeds(
    aliceDb.collection("users").doc(BOB_UID).collection("notifications").doc("n1").set({
      recipientId: BOB_UID,
      actorId: ALICE_UID,
      actorName: "Alice",
      type: "SHARED_POST",
      targetId: "post_pub",
      read: false,
      createdAt: pastDate(300),
    })
  );
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("notifications").doc("n1").update({
      read: true,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("notifications").get()
  );

  // Direct Messages
  const threadId = `${ALICE_UID}_${BOB_UID}`;
  await assertSucceeds(aliceDb.collection("conversations").doc(threadId).get());
  await assertSucceeds(
    aliceDb.collection("conversations").doc(threadId).set({
      participantUids: [ALICE_UID, BOB_UID],
      participantNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      lastMessage: "Hi Bob!",
      lastSenderId: ALICE_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("conversations").doc(threadId).collection("messages").doc("m1").set({
      threadId,
      senderId: ALICE_UID,
      participantUids: [ALICE_UID, BOB_UID],
      text: "Hi Bob!",
      createdAt: pastDate(200),
    })
  );
  await assertSucceeds(
    bobDb.collection("conversations").doc(threadId).collection("messages").where("participantUids", "array-contains", BOB_UID).get()
  );
  await assertFails(charlieDb.collection("conversations").doc(threadId).get());

  // Safety reports
  await assertSucceeds(
    aliceDb.collection("reports").doc("r1").set({
      reporterId: ALICE_UID,
      targetUid: CHARLIE_UID,
      reason: "Spam",
      createdAt: pastDate(200),
    })
  );
  await assertFails(bobDb.collection("reports").doc("r1").get());
});

test("v1.1 MP3 music library & admin moderation rules enforce vansang2019lk@gmail.com", async () => {
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true })
    .firestore();
  const bobDb = testEnv
    .authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true })
    .firestore();
  const spoofAdminDb = testEnv
    .authenticatedContext(BOB_UID, { email: ADMIN_EMAIL, email_verified: false })
    .firestore();
  const ts = pastDate(5000);

  // Regular user and unverified email cannot upload MP3 tracks
  const trackPayload = {
    title: "Ocean Breeze",
    artist: "Memora",
    durationMs: 120000,
    fileSizeBytes: 512000,
    chunkCount: 1,
    uploadedByEmail: ADMIN_EMAIL,
    uploadedByUid: ADMIN_UID,
    createdAt: ts,
    updatedAt: ts,
  };
  await assertFails(aliceDb.collection("music_tracks").doc("trk_1").set(trackPayload));
  await assertFails(spoofAdminDb.collection("music_tracks").doc("trk_1").set(trackPayload));

  // Admin uploads MP3 track + chunk
  await assertSucceeds(adminDb.collection("music_tracks").doc("trk_1").set(trackPayload));
  await assertSucceeds(
    adminDb.collection("music_tracks").doc("trk_1").collection("chunks").doc("chunk_0").set({
      index: 0,
      data: "SUQzAwAAAA==",
    })
  );

  // Regular users CAN list & read tracks and chunks, but CANNOT delete them
  await assertSucceeds(aliceDb.collection("music_tracks").get());
  await assertSucceeds(aliceDb.collection("music_tracks").doc("trk_1").collection("chunks").get());
  await assertFails(aliceDb.collection("music_tracks").doc("trk_1").delete());

  // Seed user account, public profile, post, story, and report
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      username: "alice_v11",
      displayName: "Alice",
      defaultAudience: "PUBLIC",
      discoverable: true,
      blockedUids: [],
      notifyLikes: true,
      notifyComments: true,
      notifyFriends: true,
      notifyMessages: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("public_profiles").doc(ALICE_UID).set({
      uid: ALICE_UID,
      username: "alice_v11",
      displayName: "Alice",
      discoverable: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("posts").doc("p_mod").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      authorHandle: "alice_v11",
      caption: "Private moment",
      hashtags: [],
      mediaTypes: ["PHOTO"],
      mediaDataList: ["img"],
      mediaLocalUris: [""],
      mediaFilters: ["ORIGINAL"],
      mediaRotations: [0],
      audience: "PRIVATE",
      allowedUids: [ALICE_UID],
      likeCount: 0,
      commentCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    bobDb.collection("reports").doc("rep_1").set({
      reporterId: BOB_UID,
      targetUid: ALICE_UID,
      reason: "Test report",
      createdAt: pastDate(1000),
    })
  );

  // Non-admin cannot suspend themselves/others or list all reports/users
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      suspended: true,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(bobDb.collection("reports").get());

  // Admin can list users, posts, reports; suspend Alice; delete post; dismiss report; delete MP3
  await assertSucceeds(adminDb.collection("public_profiles").get());
  await assertSucceeds(adminDb.collection("posts").get());
  await assertSucceeds(adminDb.collection("reports").get());
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_UID).update({
      suspended: true,
      discoverable: false,
      updatedAt: pastDate(400),
    })
  );
  await assertSucceeds(
    adminDb.collection("public_profiles").doc(ALICE_UID).update({
      suspended: true,
      discoverable: false,
      updatedAt: pastDate(400),
    })
  );
  await assertSucceeds(adminDb.collection("posts").doc("p_mod").delete());
  await assertSucceeds(adminDb.collection("reports").doc("rep_1").delete());
  await assertSucceeds(adminDb.collection("music_tracks").doc("trk_1").collection("chunks").doc("chunk_0").delete());
  await assertSucceeds(adminDb.collection("music_tracks").doc("trk_1").delete());
});

test("v1.2 original_media uncompressed chunks, single-photo carousel delete, and album item delete", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const ts = pastDate(5000);

  // Alice uploads original uncompressed photo chunks (SPECIFIC to Alice + Bob)
  await assertSucceeds(
    aliceDb.collection("original_media").doc("orig_1").set({
      ownerId: ALICE_UID,
      audience: "SPECIFIC",
      allowedUids: [ALICE_UID, BOB_UID],
      mimeType: "image/jpeg",
      byteSize: 2048000,
      chunkCount: 1,
      createdAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("original_media").doc("orig_1").collection("chunks").doc("chunk_0").set({
      index: 0,
      data: "/9j/4AAQSkZJRg==",
    })
  );
  await assertSucceeds(
    aliceDb.collection("original_media").doc("orig_2").set({
      ownerId: ALICE_UID,
      audience: "SPECIFIC",
      allowedUids: [ALICE_UID, BOB_UID],
      mimeType: "image/png",
      byteSize: 4096000,
      chunkCount: 1,
      createdAt: ts,
    })
  );

  // Bob can read original_media + chunks; Charlie is denied; Bob cannot write chunks
  await assertSucceeds(bobDb.collection("original_media").doc("orig_1").get());
  await assertSucceeds(bobDb.collection("original_media").doc("orig_1").collection("chunks").get());
  await assertFails(charlieDb.collection("original_media").doc("orig_1").get());
  await assertFails(charlieDb.collection("original_media").doc("orig_1").collection("chunks").get());
  await assertFails(
    bobDb.collection("original_media").doc("orig_1").collection("chunks").doc("chunk_1").set({
      index: 1,
      data: "hacked",
    })
  );

  // Alice creates a 2-photo post with mediaOriginalIds, then removes one photo cleanly
  await assertSucceeds(
    aliceDb.collection("posts").doc("post_multi").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      authorHandle: "alice_v12",
      caption: "Two photos",
      hashtags: [],
      mediaTypes: ["PHOTO", "PHOTO"],
      mediaDataList: ["thumb1", "thumb2"],
      mediaLocalUris: ["", ""],
      mediaFilters: ["ORIGINAL", "OCEANIC"],
      mediaRotations: [0, 0],
      mediaOriginalIds: ["orig_1", "orig_2"],
      audience: "SPECIFIC",
      allowedUids: [ALICE_UID, BOB_UID],
      likeCount: 0,
      commentCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("posts").doc("post_multi").update({
      mediaTypes: ["PHOTO"],
      mediaDataList: ["thumb1"],
      mediaLocalUris: [""],
      mediaFilters: ["ORIGINAL"],
      mediaRotations: [0],
      mediaOriginalIds: ["orig_1"],
      updatedAt: pastDate(500),
    })
  );

  // Removing the last photo from array via update must fail (must delete whole post instead)
  await assertFails(
    aliceDb.collection("posts").doc("post_multi").update({
      mediaTypes: [],
      mediaDataList: [],
      updatedAt: pastDate(400),
    })
  );

  // Bob cannot delete Alice's original_media, Alice can
  await assertFails(bobDb.collection("original_media").doc("orig_2").delete());
  await assertSucceeds(aliceDb.collection("original_media").doc("orig_2").delete());

  // Album item with originalMediaId + deletion
  await assertSucceeds(
    aliceDb.collection("albums").doc("alb_v12").set({
      ownerId: ALICE_UID,
      title: "Trip",
      memberUids: [ALICE_UID, BOB_UID],
      itemCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    bobDb.collection("albums").doc("alb_v12").collection("items").doc("it_1").set({
      albumId: "alb_v12",
      uploaderId: BOB_UID,
      uploaderName: "Bob",
      memberUids: [ALICE_UID, BOB_UID],
      mediaType: "PHOTO",
      mediaData: "thumb_alb",
      originalMediaId: "orig_1",
      createdAt: pastDate(300),
    })
  );
  await assertSucceeds(
    bobDb.collection("albums").doc("alb_v12").update({
      itemCount: 1,
      updatedAt: pastDate(250),
    })
  );
  // Charlie cannot delete Bob's album item; Alice (album owner) can
  await assertFails(charlieDb.collection("albums").doc("alb_v12").collection("items").doc("it_1").delete());
  await assertSucceeds(aliceDb.collection("albums").doc("alb_v12").collection("items").doc("it_1").delete());
  await assertSucceeds(
    aliceDb.collection("albums").doc("alb_v12").update({
      itemCount: 0,
      updatedAt: pastDate(200),
    })
  );
});

test("v1.3 shared album invite link/code, optional password check, and newly joined member access", async () => {
  const crypto = require("node:crypto");
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const ts = pastDate(6000);

  const codeOpen = "MVOPEN23";
  const codeLocked = "MVLOCK89";
  const secretPass = "sunset2026";
  const validHash = crypto.createHash("sha256").update(`${codeLocked}:${secretPass}`).digest("hex");
  const wrongHash = crypto.createHash("sha256").update(`${codeLocked}:wrong`).digest("hex");

  // 1. Alice cannot create album with non-zero itemCount
  await assertFails(
    aliceDb.collection("albums").doc("alb_open").set({
      ownerId: ALICE_UID,
      title: "Beach Memories",
      memberUids: [ALICE_UID],
      itemCount: 1,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  // Proper create with itemCount = 0
  await assertSucceeds(
    aliceDb.collection("albums").doc("alb_open").set({
      ownerId: ALICE_UID,
      title: "Beach Memories",
      memberUids: [ALICE_UID],
      itemCount: 0,
      inviteCode: codeOpen,
      inviteEnabled: true,
      passwordProtected: false,
      passwordHash: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("album_invites").doc(codeOpen).set({
      inviteCode: codeOpen,
      albumId: "alb_open",
      albumTitle: "Beach Memories",
      ownerId: ALICE_UID,
      passwordProtected: false,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("original_media").doc("orig_alb_1").set({
      ownerId: ALICE_UID,
      audience: "SPECIFIC",
      allowedUids: [ALICE_UID],
      albumId: "alb_open",
      mimeType: "image/jpeg",
      byteSize: 1024000,
      chunkCount: 1,
      createdAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("albums").doc("alb_open").collection("items").doc("it_open_1").set({
      albumId: "alb_open",
      uploaderId: ALICE_UID,
      uploaderName: "Alice",
      memberUids: [ALICE_UID],
      mediaType: "PHOTO",
      mediaData: "thumb_open",
      originalMediaId: "orig_alb_1",
      createdAt: pastDate(5000),
    })
  );

  // Non-owner cannot list all invites or spoof an invite for Alice's album
  await assertFails(bobDb.collection("album_invites").get());
  await assertFails(
    bobDb.collection("album_invites").doc("MVFAKE99").set({
      inviteCode: "MVFAKE99",
      albumId: "alb_open",
      albumTitle: "Hijack",
      ownerId: BOB_UID,
      passwordProtected: false,
      active: true,
      createdAt: pastDate(4000),
      updatedAt: pastDate(4000),
    })
  );

  // Bob looks up open invite by code and self-joins
  await assertSucceeds(bobDb.collection("album_invites").doc(codeOpen).get());
  await assertFails(bobDb.collection("albums").doc("alb_open").collection("items").get());
  await assertSucceeds(
    bobDb.collection("albums").doc("alb_open").update({
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: pastDate(3000),
    })
  );

  // Newly joined Bob can list existing items and read album-linked original media
  await assertSucceeds(bobDb.collection("albums").doc("alb_open").collection("items").get());
  await assertSucceeds(bobDb.collection("original_media").doc("orig_alb_1").get());

  // 2. Alice creates a password-protected album + invite
  await assertSucceeds(
    aliceDb.collection("albums").doc("alb_locked").set({
      ownerId: ALICE_UID,
      title: "Secret Vault",
      memberUids: [ALICE_UID],
      itemCount: 0,
      inviteCode: codeLocked,
      inviteEnabled: true,
      passwordProtected: true,
      passwordHash: validHash,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("album_invites").doc(codeLocked).set({
      inviteCode: codeLocked,
      albumId: "alb_locked",
      albumTitle: "Secret Vault",
      ownerId: ALICE_UID,
      passwordProtected: true,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Charlie cannot join without passwordHash or with wrong hash or tamper album fields
  await assertFails(
    charlieDb.collection("albums").doc("alb_locked").update({
      memberUids: [ALICE_UID, CHARLIE_UID],
      updatedAt: pastDate(2000),
    })
  );
  await assertFails(
    charlieDb.collection("albums").doc("alb_locked").update({
      memberUids: [ALICE_UID, CHARLIE_UID],
      lastJoinHash: wrongHash,
      updatedAt: pastDate(2000),
    })
  );
  await assertFails(
    charlieDb.collection("albums").doc("alb_locked").update({
      memberUids: [ALICE_UID, CHARLIE_UID],
      lastJoinHash: validHash,
      title: "Hacked Title",
      updatedAt: pastDate(2000),
    })
  );

  // Charlie joins with matching password hash
  await assertSucceeds(
    charlieDb.collection("albums").doc("alb_locked").update({
      memberUids: [ALICE_UID, CHARLIE_UID],
      lastJoinHash: validHash,
      updatedAt: pastDate(1500),
    })
  );

  // Alice disables invite -> Bob cannot self-join anymore
  await assertSucceeds(
    aliceDb.collection("albums").doc("alb_locked").update({
      inviteEnabled: false,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    bobDb.collection("albums").doc("alb_locked").update({
      memberUids: [ALICE_UID, CHARLIE_UID, BOB_UID],
      lastJoinHash: validHash,
      updatedAt: pastDate(500),
    })
  );
});

