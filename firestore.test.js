const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const DATABASE_ID = "ai-studio-android-kokborue-d96bd207-9324-40ed-942c-942ca7ba18eb";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";
const ADMIN_UID = "admin_owner_001";
const OWNER_EMAIL = "nursultanbaibolotov335@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validUserPayload(uid, now) {
  return {
    userId: uid,
    nickname: "Аргымакчы",
    rankTier: "Новичок",
    rating: 1000,
    coins: 1800,
    tulpars: 25,
    matchesPlayed: 0,
    matchesWon: 0,
    goalsScored: 0,
    tackles: 0,
    selectedHorseId: "argymak_bay",
    selectedSkinId: "coat_bay_classic",
    selectedKitId: "nat_red_white",
    enemyKitId: "club_osh",
    headgear: "helmet",
    riderNumber: 7,
    riderTag: "КЫРГЫЗ",
    blocked: false,
    createdAt: now,
    updatedAt: now,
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("1. Unauthenticated access is denied across all collections", async () => {
  const db = testEnv.unauthenticatedContext().firestore(DATABASE_ID);
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("players_public").where("searchable", "==", true).get());
  await assertFails(db.collection("catalog_items").where("active", "==", true).get());
  await assertFails(db.collection("match_rooms").where("privateRoom", "==", false).get());
  await assertFails(db.collection("asset_packs").where("published", "==", true).get());
});

test("2. Owner profile creation, allowed loadout edits, and wallet tampering denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore(DATABASE_ID);
  const now = new Date(Date.now() - 2000);

  // Valid create matching Kotlin payload (no `id` key)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID, now))
  );

  // Tampered starter coins on fresh user fails
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).set({
      ...validUserPayload(BOB_UID, now),
      coins: 999999,
    })
  );

  // Allowed equipment update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      selectedHorseId: "tulpar_buckskin",
      headgear: "kalpak",
      riderNumber: 10,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Client cannot increment coins/tulpars/wins directly
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      coins: 50000,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Shadow update with ghost field fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      nickname: "Hack",
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("3. PII isolation and cross-user denial on /users and /private", async () => {
  const now = new Date(Date.now() - 2000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore(DATABASE_ID);
    await db.collection("users").doc(BOB_UID).set(validUserPayload(BOB_UID, now));
    await db.collection("users").doc(BOB_UID).collection("private").doc("info").set({
      userId: BOB_UID,
      email: "bob@example.com",
      platform: "android",
      createdAt: now,
      updatedAt: now,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore(DATABASE_ID);
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore(DATABASE_ID);

  await assertSucceeds(bobDb.collection("users").doc(BOB_UID).collection("private").doc("info").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("private").doc("info").get());
  await assertFails(aliceDb.collection("users").get());
});

test("4. Inventory tampering denied & Custom Loadout CRUD succeeds for owner", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore(DATABASE_ID);
  const now = new Date(Date.now() - 2000);

  // Client cannot self-grant paid inventory items
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("inventory").doc("limited_gold_tulpar").set({
      userId: ALICE_UID,
      itemId: "limited_gold_tulpar",
      itemType: "horse_skin",
      source: "client_hack",
      acquiredAt: now,
    })
  );

  // Owner custom teammate loadout succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("custom_loadouts").doc("slot_1").set({
      userId: ALICE_UID,
      slotIndex: 1,
      slotName: "Защитник #2",
      kitId: "nat_red_white",
      headgear: "helmet_braid",
      primaryColor: "#b91c1c",
      secondaryColor: "#facc15",
      riderNumber: 4,
      riderTag: "БААТЫР",
      armorEnabled: true,
      ornamentEnabled: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("custom_loadouts").get()
  );
});

test("5. Public player search & Multiplayer rooms action/terminal rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore(DATABASE_ID);
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore(DATABASE_ID);
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("players_public").doc(ALICE_UID).set({
      userId: ALICE_UID,
      nickname: "Баатыр",
      nicknameLower: "баатыр",
      rankTier: "Новичок",
      rating: 1000,
      matchesWon: 0,
      goalsScored: 0,
      searchable: true,
      online: true,
      updatedAt: now,
    })
  );

  // Filtered query matching rule succeeds; unfiltered fails
  await assertSucceeds(bobDb.collection("players_public").where("searchable", "==", true).get());
  await assertFails(bobDb.collection("players_public").get());

  // Room creation by Alice
  await assertSucceeds(
    aliceDb.collection("match_rooms").doc("room_abc").set({
      hostUid: ALICE_UID,
      code: "KGZ777",
      mode: "quick",
      format: "4v4",
      stadiumId: "national",
      weatherId: "clear",
      privateRoom: false,
      status: "waiting",
      maxPlayers: 8,
      memberUids: [ALICE_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob joins waiting room
  await assertSucceeds(
    bobDb.collection("match_rooms").doc("room_abc").update({
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob cannot cancel Alice's room
  await assertFails(
    bobDb.collection("match_rooms").doc("room_abc").update({
      status: "cancelled",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Host cancels room -> terminal lock blocks Bob rejoining
  await assertSucceeds(
    aliceDb.collection("match_rooms").doc("room_abc").update({
      status: "cancelled",
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(
    bobDb.collection("match_rooms").doc("room_abc").update({
      memberUids: [ALICE_UID],
      updatedAt: new Date(Date.now() - 300),
    })
  );
});

test("6. Email Spoofing Test & Trusted Admin RBAC", async () => {
  const now = new Date(Date.now() - 1000);
  // Spoofed email_verified: false must fail admin check!
  const spoofDb = testEnv.authenticatedContext("spoof_uid", {
    email: OWNER_EMAIL,
    email_verified: false,
  }).firestore(DATABASE_ID);

  await assertFails(
    spoofDb.collection("catalog_items").doc("horse_black").set({
      itemId: "horse_black",
      category: "horse",
      rarity: "premium",
      title: "Кара-Байыр",
      coinPrice: 2500,
      tulparPrice: 0,
      active: true,
      updatedAt: now,
    })
  );

  // Verified owner admin succeeds + can write large asset pack without size cap
  const ownerAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: OWNER_EMAIL,
    email_verified: true,
  }).firestore(DATABASE_ID);

  await assertSucceeds(
    ownerAdminDb.collection("asset_packs").doc("hq_4k_pack_v1").set({
      packId: "hq_4k_pack_v1",
      packType: "models_hq",
      platform: "all",
      version: "1.2.0",
      sha256: "a".repeat(64),
      totalBytes: 8589934592, // 8 GB pack -> zero arbitrary byte cap!
      chunkSizeBytes: 5242880,
      chunkCount: 1639,
      published: true,
      updatedAt: now,
    })
  );
});
