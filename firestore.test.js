const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");
const crypto = require("node:crypto");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";
const CHARLIE_UID = "charlie_uid_789";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function sha256(str) {
  return crypto.createHash("sha256").update(str.trim().toLowerCase()).digest("hex");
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

test("Unauthenticated user cannot read or write directory, users, or conversations", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("directory").limit(10).get());
  await assertFails(unauthDb.collection("conversations").where("memberUids", "array-contains", ALICE_UID).get());
});

test("Private /users/{uid} enforces strict owner isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);
  const hash = sha256("alice@example.com");

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      emailHash: hash,
      userNumber: "482910",
      nickname: "Alice",
      publicKeyBase64: "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE1234567890abcdef1234567890abcdef",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      nickname: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Directory supports borders, banners, emailVerified, email hash, and 6-digit number lookup without listing", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);
  const aliceEmailHash = sha256("eyediamond89@gmail.com");

  await assertSucceeds(
    aliceDb.collection("directory").doc(ALICE_UID).set({
      uid: ALICE_UID,
      userNumber: "482910",
      nickname: "Alice",
      nicknameLower: "alice",
      avatarEmoji: "",
      avatarColorIndex: 0,
      avatarBorderId: "diamond_prism",
      bannerThumbnailBase64: "AQIDBA==",
      emailVerified: true,
      publicKeyBase64: "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE1234567890abcdef1234567890abcdef",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("email_lookup").doc(aliceEmailHash).set({
      uid: ALICE_UID,
      userNumber: "482910",
      nickname: "Alice",
      avatarEmoji: "",
      avatarColorIndex: 0,
      avatarBorderId: "diamond_prism",
      emailVerified: true,
      publicKeyBase64: "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE1234567890abcdef1234567890abcdef",
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("number_lookup").doc("482910").set({
      uid: ALICE_UID,
      userNumber: "482910",
      nickname: "Alice",
      avatarEmoji: "",
      avatarColorIndex: 0,
      avatarBorderId: "diamond_prism",
      bannerThumbnailBase64: "AQIDBA==",
      emailVerified: true,
      publicKeyBase64: "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE1234567890abcdef1234567890abcdef",
      updatedAt: now,
    })
  );

  // Invalid border ID is rejected
  await assertFails(
    bobDb.collection("directory").doc(BOB_UID).set({
      uid: BOB_UID,
      userNumber: "987654",
      nickname: "Bob",
      nicknameLower: "bob",
      avatarColorIndex: 1,
      avatarBorderId: "hacked_border",
      publicKeyBase64: "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEfedcba0987654321fedcba0987654321",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    bobDb.collection("directory")
      .where("nicknameLower", ">=", "ali")
      .where("nicknameLower", "<=", "ali\uf8ff")
      .limit(20)
      .get()
  );

  await assertFails(bobDb.collection("directory").get());
  await assertSucceeds(bobDb.collection("email_lookup").doc(aliceEmailHash).get());
  await assertFails(bobDb.collection("email_lookup").get());
  await assertSucceeds(bobDb.collection("number_lookup").doc("482910").get());
  await assertFails(bobDb.collection("number_lookup").get());
});

test("Conversations, VOICE/STICKER messages, and member-only readByUids updates enforce isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 1000);

  const convId = "inet_alice_bob";
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).set({
      type: "DIRECT",
      title: "Encrypted Chat",
      creatorUid: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      memberNicknames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      memberEmojis: { [ALICE_UID]: "", [BOB_UID]: "" },
      memberColors: { [ALICE_UID]: 0, [BOB_UID]: 1 },
      memberBorders: { [ALICE_UID]: "diamond_prism", [BOB_UID]: "classic" },
      memberPublicKeys: {
        [ALICE_UID]: "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE1234567890abcdef1234567890abcdef",
        [BOB_UID]: "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEfedcba0987654321fedcba0987654321",
      },
      wrappedRoomKeys: {},
      ephemeralTtlSeconds: 0,
      lastMessagePreview: "Encrypted chat started",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice sends encrypted VOICE message
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("msg_voice_1").set({
      memberUids: [ALICE_UID, BOB_UID],
      senderUid: ALICE_UID,
      senderName: "Alice",
      senderAvatarEmoji: "",
      senderAvatarColorIndex: 0,
      senderBorderId: "diamond_prism",
      type: "VOICE",
      ciphertextBase64: "ZW5jcnlwdGVkX3ZvaWNl",
      ivBase64: "MTIzNDU2Nzg5MDEy",
      mediaCiphertextBase64: "QVVESU9fQllURVM=",
      mediaIvBase64: "MTIzNDU2Nzg5MDEy",
      readByUids: [ALICE_UID],
      ttlSeconds: 0,
      createdAt: now,
    })
  );

  // Bob sends encrypted STICKER message
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("msg_sticker_1").set({
      memberUids: [ALICE_UID, BOB_UID],
      senderUid: BOB_UID,
      senderName: "Bob",
      senderAvatarColorIndex: 1,
      senderBorderId: "cyber_gold",
      type: "STICKER",
      ciphertextBase64: "ZW5jcnlwdGVkX3N0aWNrZXI=",
      ivBase64: "MTIzNDU2Nzg5MDEy",
      readByUids: [BOB_UID],
      ttlSeconds: 0,
      createdAt: now,
    })
  );

  // Bob marks Alice's message as read by appending BOB_UID
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("msg_voice_1").update({
      readByUids: [ALICE_UID, BOB_UID],
    })
  );

  // Bob CANNOT remove Alice from readByUids or tamper ciphertext
  await assertFails(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("msg_voice_1").update({
      readByUids: [BOB_UID],
    })
  );
  await assertFails(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("msg_voice_1").update({
      ciphertextBase64: "dGFtcGVyZWQ=",
      readByUids: [ALICE_UID, BOB_UID],
    })
  );

  // Bob CANNOT inject non-member Charlie into message memberUids
  await assertFails(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("msg_inject_1").set({
      memberUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      senderUid: BOB_UID,
      senderName: "Bob",
      senderAvatarColorIndex: 1,
      type: "TEXT",
      ciphertextBase64: "ZW5jcnlwdGVk",
      ivBase64: "MTIzNDU2Nzg5MDEy",
      readByUids: [BOB_UID],
      ttlSeconds: 0,
      createdAt: now,
    })
  );

  // Paginated ordered messages query succeeds for member
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("messages")
      .where("memberUids", "array-contains", BOB_UID)
      .orderBy("createdAt", "desc")
      .limit(30)
      .get()
  );

  // Bob CAN react to Alice's TEXT/VOICE message under his own UID, and remove his own reaction
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("msg_voice_1").update({
      [`reactions.${BOB_UID}`]: "🔥",
    })
  );
  // Bob CANNOT spoof Alice's reaction
  await assertFails(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("msg_voice_1").update({
      [`reactions.${ALICE_UID}`]: "😂",
    })
  );
  // Alice sends a TEXT message and edits it; Bob CANNOT edit Alice's text message
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("msg_text_1").set({
      memberUids: [ALICE_UID, BOB_UID],
      senderUid: ALICE_UID,
      senderName: "Alice",
      senderAvatarColorIndex: 0,
      senderBorderId: "diamond_prism",
      type: "TEXT",
      ciphertextBase64: "b3JpZ2luYWw=",
      ivBase64: "MTIzNDU2Nzg5MDEy",
      readByUids: [ALICE_UID],
      ttlSeconds: 0,
      createdAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("msg_text_1").update({
      ciphertextBase64: "ZWRpdGVk",
      ivBase64: "OTg3NjU0MzIxMDEy",
      editedAtLong: Date.now(),
    })
  );
  await assertFails(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("msg_text_1").update({
      ciphertextBase64: "aGlqYWNrZWQ=",
      ivBase64: "OTg3NjU0MzIxMDEy",
      editedAtLong: Date.now(),
    })
  );

  // Bob CANNOT forge Charlie's read receipt
  await assertFails(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("msg_voice_1").update({
      readByUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
    })
  );

  // Charlie cannot read or mark read
  await assertFails(
    charlieDb.collection("conversations").doc(convId).collection("messages").doc("msg_voice_1").update({
      readByUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
    })
  );
  await assertFails(
    charlieDb.collection("conversations").doc(convId).collection("messages")
      .where("memberUids", "array-contains", ALICE_UID).get()
  );
});

test("Group room invite lookup lets a new member join without reading all invites", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 1000);
  const convId = "inet_room_AB12CD";

  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).set({
      type: "GROUP_ROOM",
      title: "Trail Team",
      roomCode: "AB12CD",
      creatorUid: ALICE_UID,
      memberUids: [ALICE_UID],
      memberNicknames: { [ALICE_UID]: "Alice" },
      memberEmojis: { [ALICE_UID]: "" },
      memberColors: { [ALICE_UID]: 0 },
      memberBorders: { [ALICE_UID]: "diamond_prism" },
      memberPublicKeys: { [ALICE_UID]: "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE1234567890abcdef1234567890abcdef" },
      wrappedRoomKeys: { [ALICE_UID]: "d3JhcHBlZF9rZXk=" },
      ephemeralTtlSeconds: 0,
      lastMessagePreview: "Room created",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("room_invites").doc("AB12CD").set({
      roomCode: "AB12CD",
      conversationId: convId,
      title: "Trail Team",
      creatorUid: ALICE_UID,
      createdAt: now,
    })
  );

  await assertSucceeds(charlieDb.collection("room_invites").doc("AB12CD").get());
  await assertFails(charlieDb.collection("room_invites").get());

  // Joining non-member CANNOT overwrite existing member's nickname/border/public key
  await assertFails(
    charlieDb.collection("conversations").doc(convId).update({
      memberUids: [ALICE_UID, CHARLIE_UID],
      memberNicknames: { [ALICE_UID]: "HijackedAlice", [CHARLIE_UID]: "Charlie" },
      memberEmojis: { [ALICE_UID]: "", [CHARLIE_UID]: "" },
      memberColors: { [ALICE_UID]: 0, [CHARLIE_UID]: 2 },
      memberBorders: { [ALICE_UID]: "classic", [CHARLIE_UID]: "classic" },
      memberPublicKeys: {
        [ALICE_UID]: "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE1234567890abcdef1234567890abcdef",
        [CHARLIE_UID]: "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEabcdef1234567890abcdef1234567890",
      },
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Joining non-member CAN add only themselves
  await assertSucceeds(
    charlieDb.collection("conversations").doc(convId).update({
      memberUids: [ALICE_UID, CHARLIE_UID],
      memberNicknames: { [ALICE_UID]: "Alice", [CHARLIE_UID]: "Charlie" },
      memberEmojis: { [ALICE_UID]: "", [CHARLIE_UID]: "" },
      memberColors: { [ALICE_UID]: 0, [CHARLIE_UID]: 2 },
      memberBorders: { [ALICE_UID]: "diamond_prism", [CHARLIE_UID]: "classic" },
      memberPublicKeys: {
        [ALICE_UID]: "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE1234567890abcdef1234567890abcdef",
        [CHARLIE_UID]: "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEabcdef1234567890abcdef1234567890",
      },
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Alice (member) updates group description, memberRoles, avatar & banner
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).update({
      groupDescription: "Updated team charter",
      memberRoles: { [ALICE_UID]: "OWNER", [CHARLIE_UID]: "VIP" },
      groupAvatarThumbnailBase64: "AQIDBA==",
      groupBannerThumbnailBase64: "BQYHCA==",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Oversized group avatar is rejected
  await assertFails(
    aliceDb.collection("conversations").doc(convId).update({
      groupAvatarThumbnailBase64: "A".repeat(26000),
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Directory accepts new borders, animatedBannerStyle, bio, socialLink, gender, and earnedBadgeIds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("directory").doc(ALICE_UID).set({
      uid: ALICE_UID,
      userNumber: "112233",
      nickname: "Alice",
      nicknameLower: "alice",
      avatarColorIndex: 3,
      avatarBorderId: "astral_ripple",
      animatedBannerStyle: "calm_aurora",
      bio: "Mesh builder & call champion",
      socialLink: "https://example.com/alice",
      gender: "Female",
      earnedBadgeIds: ["og_pioneer", "story_creator", "call_champion"],
      emailVerified: true,
      publicKeyBase64: "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE1234567890abcdef1234567890abcdef",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Invalid animated banner style is rejected
  await assertFails(
    aliceDb.collection("directory").doc(ALICE_UID).update({
      animatedBannerStyle: "invalid_style",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // crimson_eclipse border is allowed
  await assertSucceeds(
    aliceDb.collection("directory").doc(ALICE_UID).update({
      avatarBorderId: "crimson_eclipse",
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Stories enforce author ownership and allow signed-in viewers to record view", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const nowMs = Date.now();

  await assertFails(unauthDb.collection("stories").limit(20).get());

  await assertSucceeds(
    aliceDb.collection("stories").doc("story_1").set({
      id: "story_1",
      authorUid: ALICE_UID,
      authorName: "Alice",
      authorAvatarColorIndex: 0,
      authorBorderId: "prismatic_nebula",
      authorBadges: ["story_creator"],
      text: "Hello NearChat!",
      mediaType: "TEXT_GRADIENT",
      gradientIndex: 2,
      fontStyle: "mono",
      textAlign: "left",
      mediaBase64: null,
      viewersList: [ALICE_UID],
      reactions: {},
      viewerTimestamps: { [ALICE_UID]: nowMs },
      createdAtLong: nowMs,
      expiresAtLong: nowMs + 86400000,
    })
  );

  // Server-filtered active stories query succeeds
  await assertSucceeds(
    bobDb.collection("stories")
      .where("expiresAtLong", ">", nowMs)
      .orderBy("expiresAtLong", "desc")
      .limit(50)
      .get()
  );
  // Bob CANNOT spoof Charlie in viewersList or reactions
  await assertFails(
    bobDb.collection("stories").doc("story_1").update({
      viewersList: [ALICE_UID, BOB_UID, CHARLIE_UID],
    })
  );
  await assertFails(
    bobDb.collection("stories").doc("story_1").update({
      [`reactions.${CHARLIE_UID}`]: "❤️",
    })
  );
  // Bob CAN record his own view + timestamp and his own reaction
  await assertSucceeds(
    bobDb.collection("stories").doc("story_1").update({
      viewersList: [ALICE_UID, BOB_UID],
      [`viewerTimestamps.${BOB_UID}`]: nowMs + 500,
    })
  );
  await assertSucceeds(
    bobDb.collection("stories").doc("story_1").update({
      [`reactions.${BOB_UID}`]: "🔥",
    })
  );

  // Bob cannot delete Alice's story; Alice can
  await assertFails(bobDb.collection("stories").doc("story_1").delete());
  await assertSucceeds(aliceDb.collection("stories").doc("story_1").delete());
});

test("Calls, signals, reports, and VIP number_grants enforce strict access controls", async () => {
  const vipDb = testEnv.authenticatedContext(ALICE_UID, { email: "eyediamond89@gmail.com", email_verified: true }).firestore();
  const unverifiedVipDb = testEnv.authenticatedContext("fake_vip_uid", { email: "eyediamond89@gmail.com", email_verified: false }).firestore();
  const vipJordanDb = testEnv.authenticatedContext(CHARLIE_UID, { email: "akujeramitambahjordan@gmail.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const nowMs = Date.now();
  const nowDate = new Date(nowMs - 1000);

  // Unverified VIP email cannot perform admin actions
  await assertFails(
    unverifiedVipDb.collection("banned_users").doc("ban_fake").set({
      id: "ban_fake",
      targetId: "bob@example.com",
      reason: "Spoof",
      bannedByEmail: "eyediamond89@gmail.com",
      bannedAtLong: nowMs,
    })
  );

  // Self-call is rejected
  await assertFails(
    vipDb.collection("calls").doc("call_self").set({
      callId: "call_self",
      callerUid: ALICE_UID,
      calleeUid: ALICE_UID,
      memberUids: [ALICE_UID, ALICE_UID],
      callerName: "Alice",
      callType: "VOICE",
      status: "RINGING",
      createdAtLong: nowMs,
      updatedAtLong: nowMs,
    })
  );

  // Call session + signals (including optional callerAvatarThumbnailBase64)
  await assertSucceeds(
    vipDb.collection("calls").doc("call_1").set({
      callId: "call_1",
      callerUid: ALICE_UID,
      calleeUid: BOB_UID,
      memberUids: [ALICE_UID, BOB_UID],
      callerName: "Alice",
      callerBorderId: "diamond_prism",
      callerAvatarColorIndex: 0,
      callerAvatarThumbnailBase64: "AQIDBA==",
      callType: "VIDEO",
      status: "RINGING",
      createdAtLong: nowMs,
      updatedAtLong: nowMs,
    })
  );
  await assertFails(
    vipDb.collection("calls").doc("call_oversized_avatar").set({
      callId: "call_oversized_avatar",
      callerUid: ALICE_UID,
      calleeUid: BOB_UID,
      memberUids: [ALICE_UID, BOB_UID],
      callerName: "Alice",
      callerBorderId: "diamond_prism",
      callerAvatarColorIndex: 0,
      callerAvatarThumbnailBase64: "A".repeat(26000),
      callType: "VOICE",
      status: "RINGING",
      createdAtLong: nowMs,
      updatedAtLong: nowMs,
    })
  );

  await assertSucceeds(
    bobDb.collection("calls").doc("call_1").collection("signals").doc("sig_1").set({
      memberUids: [ALICE_UID, BOB_UID],
      senderUid: BOB_UID,
      signalType: "ANSWER",
      payloadBase64: "b2s=",
      timestampLong: nowMs,
    })
  );

  // Signal cannot inject outsider UID into memberUids
  await assertFails(
    bobDb.collection("calls").doc("call_1").collection("signals").doc("sig_bad").set({
      memberUids: [BOB_UID, CHARLIE_UID],
      senderUid: BOB_UID,
      signalType: "AUDIO",
      payloadBase64: "b2s=",
      timestampLong: nowMs,
    })
  );

  // Unfiltered signal list fails; filtered bounded signal list succeeds
  await assertFails(
    vipDb.collection("calls").doc("call_1").collection("signals").get()
  );
  await assertSucceeds(
    vipDb.collection("calls").doc("call_1").collection("signals")
      .where("memberUids", "array-contains", ALICE_UID)
      .orderBy("timestampLong", "desc")
      .limit(30)
      .get()
  );

  // Filtered incoming calls query succeeds for callee
  await assertSucceeds(
    bobDb.collection("calls")
      .where("memberUids", "array-contains", BOB_UID)
      .where("calleeUid", "==", BOB_UID)
      .where("status", "==", "RINGING")
      .where("updatedAtLong", ">=", nowMs - 90000)
      .limit(10)
      .get()
  );

  // Charlie cannot read call or signals
  await assertFails(vipJordanDb.collection("calls").doc("call_1").get());
  await assertFails(vipJordanDb.collection("calls").doc("call_1").collection("signals").doc("sig_1").get());

  // Reports: Bob submits report; VIP admins can list bounded reports; unbounded list fails
  await assertSucceeds(
    bobDb.collection("reports").doc("rep_1").set({
      id: "rep_1",
      reporterUid: BOB_UID,
      reporterName: "Bob",
      targetUid: CHARLIE_UID,
      targetName: "Charlie",
      reason: "Spam link",
      timestampLong: nowMs,
    })
  );

  await assertFails(vipDb.collection("reports").get());
  await assertSucceeds(vipDb.collection("reports").orderBy("timestampLong", "desc").limit(50).get());
  await assertFails(bobDb.collection("reports").limit(50).get());

  // Register Bob's userNumber in /users/{BOB_UID}
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).set({
      uid: BOB_UID,
      emailHash: sha256("bob@example.com"),
      userNumber: "654321",
      nickname: "Bob",
      publicKeyBase64: "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEfedcba0987654321fedcba0987654321",
      createdAt: nowDate,
      updatedAt: nowDate,
    })
  );

  // VIP grants: only verified VIP admins can write number_grants; owner can read only their own
  await assertSucceeds(
    vipJordanDb.collection("number_grants").doc("grant_1").set({
      id: "grant_1",
      targetUserNumber: "654321",
      grantType: "BORDER",
      grantValue: "prismatic_nebula",
      grantedByEmail: "akujeramitambahjordan@gmail.com",
      createdAtLong: nowMs,
    })
  );
  await assertSucceeds(
    bobDb.collection("number_grants").where("targetUserNumber", "==", "654321").limit(20).get()
  );
  await assertFails(
    bobDb.collection("number_grants").where("targetUserNumber", "==", "999999").limit(20).get()
  );
  await assertFails(
    bobDb.collection("number_grants").doc("grant_2").set({
      id: "grant_2",
      targetUserNumber: "654321",
      grantType: "BORDER",
      grantValue: "diamond_prism",
      grantedByEmail: "bob@example.com",
      createdAtLong: nowMs,
    })
  );

  // VIP bans: only verified VIP admins can create/list/update/delete; non-VIP can only get deterministic ID
  await assertSucceeds(
    vipDb.collection("banned_users").doc("ban_bob_example_com").set({
      id: "ban_bob_example_com",
      targetId: "bob@example.com",
      reason: "Abuse",
      adminNotes: "Repeated spam reports",
      bannedUserNumber: "654321",
      appealContact: "eyediamond89@gmail.com",
      bannedByEmail: "eyediamond89@gmail.com",
      bannedAtLong: nowMs,
      expiresAtLong: nowMs + 86400000,
    })
  );
  await assertFails(bobDb.collection("banned_users").limit(50).get());
  await assertSucceeds(bobDb.collection("banned_users").doc("ban_bob_example_com").get());
  await assertSucceeds(vipDb.collection("banned_users").orderBy("bannedAtLong", "desc").limit(50).get());
  await assertFails(
    bobDb.collection("banned_users").doc("ban_2").set({
      id: "ban_2",
      targetId: "alice@example.com",
      reason: "Unauthorized",
      bannedByEmail: "bob@example.com",
      bannedAtLong: nowMs,
    })
  );
  await assertFails(bobDb.collection("banned_users").doc("ban_bob_example_com").delete());
  await assertSucceeds(vipJordanDb.collection("banned_users").doc("ban_bob_example_com").delete());
});
