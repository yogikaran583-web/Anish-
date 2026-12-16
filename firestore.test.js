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
const ADMIN_UID = "admin_001";
const ADMIN_EMAIL = "jaishreeraam982943@gmail.com";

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

function nowMinus(ms = 1000) {
  return new Date(Date.now() - ms);
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("rooms").where("status", "==", "live").get());
  await assertFails(unauthDb.collection("publicProfiles").where("accountStatus", "==", "active").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
});

test("User onboarding creates private account & public profile with PII isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const ts = nowMinus(2000);

  const batch = aliceDb.batch();
  batch.set(aliceDb.collection("publicProfiles").doc(ALICE_UID), {
    userId: ALICE_UID,
    shortId: "VP-100001",
    username: "AliceDJ",
    bio: "Music host",
    gender: "Female",
    avatarKey: "aurora",
    online: true,
    popularityPoints: 0,
    receivedGiftsCount: 0,
    followersCount: 0,
    followingCount: 0,
    accountStatus: "active",
    createdAt: ts,
    updatedAt: ts,
  });
  batch.set(aliceDb.collection("users").doc(ALICE_UID), {
    userId: ALICE_UID,
    email: "alice@example.com",
    allowPrivateMessages: true,
    showOnlineStatus: true,
    communityRulesAccepted: true,
    createdAt: ts,
    updatedAt: ts,
  });
  await assertSucceeds(batch.commit());

  // Bob cannot read Alice's private PII account
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());

  // Bob CAN read active publicProfiles via filtered query, but NOT unfiltered list
  await assertSucceeds(bobDb.collection("publicProfiles").where("accountStatus", "==", "active").get());
  await assertFails(bobDb.collection("publicProfiles").get());

  // Alice cannot self-promote popularityPoints or accountStatus
  await assertFails(
    aliceDb.collection("publicProfiles").doc(ALICE_UID).update({
      accountStatus: "banned",
      updatedAt: nowMinus(500),
    })
  );
  await assertFails(
    aliceDb.collection("publicProfiles").doc(ALICE_UID).update({
      popularityPoints: 99999,
      updatedAt: nowMinus(500),
    })
  );
});

test("VoiceRoom atomic batch create, participant seat join, chat, gift, and WebRTC signaling", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = nowMinus(3000);

  // Create Alice & Bob profiles
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("publicProfiles").doc(ALICE_UID).set({
      userId: ALICE_UID, shortId: "VP-100001", username: "Alice", bio: "", gender: "Female",
      avatarKey: "aurora", online: true, popularityPoints: 0, receivedGiftsCount: 0,
      followersCount: 0, followingCount: 0, accountStatus: "active", createdAt: ts, updatedAt: ts,
    });
    await db.collection("publicProfiles").doc(BOB_UID).set({
      userId: BOB_UID, shortId: "VP-100002", username: "Bob", bio: "", gender: "Male",
      avatarKey: "cyber", online: true, popularityPoints: 0, receivedGiftsCount: 0,
      followersCount: 0, followingCount: 0, accountStatus: "active", createdAt: ts, updatedAt: ts,
    });
  });

  // Alice creates a room atomically with owner participant & system message
  const roomRef = aliceDb.collection("rooms").doc("room_1");
  const batch = aliceDb.batch();
  batch.set(roomRef, {
    shortRoomId: "884210",
    title: "Neon Chill",
    topic: "Late night music",
    category: "Music",
    ownerId: ALICE_UID,
    ownerName: "Alice",
    ownerAvatarKey: "aurora",
    coverKey: "music",
    status: "live",
    participantCount: 1,
    speakerCount: 1,
    maxSpeakers: 12,
    moderatorIds: [],
    pinnedNotice: "Welcome!",
    trendingScore: 10,
    createdAt: ts,
    updatedAt: ts,
  });
  batch.set(roomRef.collection("participants").doc(ALICE_UID), {
    userId: ALICE_UID,
    roomId: "room_1",
    username: "Alice",
    avatarKey: "aurora",
    role: "owner",
    seatIndex: 0,
    muted: false,
    speaking: false,
    handRaised: false,
    joinedAt: ts,
    updatedAt: ts,
  });
  batch.set(roomRef.collection("messages").doc("msg_0"), {
    roomId: "room_1",
    senderId: ALICE_UID,
    senderName: "Alice",
    senderAvatarKey: "aurora",
    type: "system",
    text: "Alice started the voice party!",
    giftValue: 0,
    createdAt: ts,
  });
  await assertSucceeds(batch.commit());

  // Filtered live rooms query succeeds; unfiltered query fails
  await assertSucceeds(bobDb.collection("rooms").where("status", "==", "live").get());
  await assertFails(bobDb.collection("rooms").get());

  // Bob joins as listener, cannot self-assign owner role
  await assertFails(
    bobDb.collection("rooms").doc("room_1").collection("participants").doc(BOB_UID).set({
      userId: BOB_UID, roomId: "room_1", username: "Bob", avatarKey: "cyber",
      role: "owner", seatIndex: 1, muted: false, speaking: false, handRaised: false,
      joinedAt: ts, updatedAt: ts,
    })
  );
  await assertSucceeds(
    bobDb.collection("rooms").doc("room_1").collection("participants").doc(BOB_UID).set({
      userId: BOB_UID, roomId: "room_1", username: "Bob", avatarKey: "cyber",
      role: "listener", seatIndex: -1, muted: true, speaking: false, handRaised: false,
      joinedAt: ts, updatedAt: ts,
    })
  );

  // Filtered participant & message queries succeed
  await assertSucceeds(bobDb.collection("rooms").doc("room_1").collection("participants").where("roomId", "==", "room_1").get());
  await assertSucceeds(bobDb.collection("rooms").doc("room_1").collection("messages").where("roomId", "==", "room_1").get());

  // Bob sends WebRTC offer to Alice; only Alice can query signals addressed to Alice
  await assertSucceeds(
    bobDb.collection("rooms").doc("room_1").collection("signals").doc("sig_1").set({
      roomId: "room_1",
      fromUid: BOB_UID,
      toUid: ALICE_UID,
      type: "offer",
      sdp: "v=0...",
      createdAt: ts,
    })
  );
  await assertSucceeds(aliceDb.collection("rooms").doc("room_1").collection("signals").where("toUid", "==", ALICE_UID).get());
  await assertFails(bobDb.collection("rooms").doc("room_1").collection("signals").where("toUid", "==", ALICE_UID).get());

  // Host ends room, then non-admin Bob can still delete his own participant doc to leave cleanly
  await assertSucceeds(
    aliceDb.collection("rooms").doc("room_1").update({
      status: "ended",
      participantCount: 0,
      speakerCount: 0,
      updatedAt: nowMinus(100),
    })
  );
  await assertSucceeds(
    bobDb.collection("rooms").doc("room_1").collection("participants").doc(BOB_UID).delete()
  );
});

test("Direct messaging & Admin panel moderation rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const spoofAdminDb = testEnv.authenticatedContext("spoof", { email: ADMIN_EMAIL, email_verified: false }).firestore();
  const ts = nowMinus(2000);

  // Atomic DM conversation + message creation
  const convId = `${ALICE_UID}_${BOB_UID}`;
  const batch = aliceDb.batch();
  batch.set(aliceDb.collection("conversations").doc(convId), {
    participantIds: [ALICE_UID, BOB_UID],
    participantNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
    participantAvatars: { [ALICE_UID]: "aurora", [BOB_UID]: "cyber" },
    lastMessage: "Hey Bob!",
    lastSenderId: ALICE_UID,
    createdAt: ts,
    updatedAt: ts,
  });
  batch.set(aliceDb.collection("conversations").doc(convId).collection("messages").doc("dm_1"), {
    conversationId: convId,
    memberUids: [ALICE_UID, BOB_UID],
    senderId: ALICE_UID,
    text: "Hey Bob!",
    createdAt: ts,
  });
  await assertSucceeds(batch.commit());

  await assertSucceeds(bobDb.collection("conversations").where("participantIds", "array-contains", BOB_UID).get());
  await assertSucceeds(bobDb.collection("conversations").doc(convId).collection("messages").where("memberUids", "array-contains", BOB_UID).get());

  // Reports: Alice submits pending report, cannot set resolved
  await assertFails(
    aliceDb.collection("reports").doc("rep_bad").set({
      reporterId: ALICE_UID, reporterName: "Alice", targetUserId: BOB_UID, targetName: "Bob",
      reason: "Spam", details: "Spamming", status: "resolved", createdAt: ts, updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("reports").doc("rep_1").set({
      reporterId: ALICE_UID, reporterName: "Alice", targetUserId: BOB_UID, targetName: "Bob",
      reason: "Spam", details: "Spamming chat", status: "pending", createdAt: ts, updatedAt: ts,
    })
  );

  // Unverified email spoof admin fails; verified admin succeeds
  await assertFails(spoofAdminDb.collection("reports").get());
  await assertSucceeds(adminDb.collection("reports").get());
  await assertSucceeds(
    adminDb.collection("reports").doc("rep_1").update({
      status: "resolved",
      adminNote: "Handled",
      updatedAt: nowMinus(200),
    })
  );
});

test("App distribution config enforces admin-only HTTPS URL writes and signed-in reads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const ts = nowMinus(1000);

  // Regular user cannot write appConfig/distribution
  await assertFails(
    aliceDb.collection("appConfig").doc("distribution").set({
      apkDownloadUrl: "https://example.com/voiceparty.apk",
      versionName: "1.0",
      releaseNotes: "Latest APK",
      updatedBy: ALICE_UID,
      updatedAt: ts,
    })
  );

  // Admin cannot save non-HTTPS URL
  await assertFails(
    adminDb.collection("appConfig").doc("distribution").set({
      apkDownloadUrl: "http://insecure.example.com/voiceparty.apk",
      versionName: "1.0",
      releaseNotes: "Insecure",
      updatedBy: ADMIN_UID,
      updatedAt: ts,
    })
  );

  // Admin saves valid HTTPS distribution URL; regular user can read
  await assertSucceeds(
    adminDb.collection("appConfig").doc("distribution").set({
      apkDownloadUrl: "https://releases.example.com/VoiceParty-v1.1.apk",
      versionName: "1.1",
      releaseNotes: "Latest Voice Party release",
      updatedBy: ADMIN_UID,
      updatedAt: ts,
    })
  );
  await assertSucceeds(aliceDb.collection("appConfig").doc("distribution").get());
});

test("1-to-1 voice calls, Giridih/Lucky 77 game profiles, rounds, and admin game config rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_789").firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const ts = nowMinus(1000);

  // 1-to-1 call: Alice calls Bob; Charlie cannot read or update
  await assertSucceeds(
    aliceDb.collection("voiceCalls").doc("call_1").set({
      callerId: ALICE_UID,
      callerName: "Alice",
      callerAvatarKey: "aurora",
      calleeId: BOB_UID,
      calleeName: "Bob",
      calleeAvatarKey: "cyber",
      memberUids: [ALICE_UID, BOB_UID],
      status: "ringing",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(bobDb.collection("voiceCalls").where("memberUids", "array-contains", BOB_UID).get());
  await assertFails(charlieDb.collection("voiceCalls").doc("call_1").get());
  await assertSucceeds(
    bobDb.collection("voiceCalls").doc("call_1").update({
      status: "active",
      updatedAt: nowMinus(500),
    })
  );

  // Game profile: Alice creates bounded starter profile, cannot cheat +100000 coins
  await assertSucceeds(
    aliceDb.collection("gameProfiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "Alice",
      avatarKey: "aurora",
      giridihPoints: 200,
      giridihPlayed: 0,
      giridihWins: 0,
      lucky77Coins: 500,
      lucky77Played: 0,
      lucky77Wins: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("gameProfiles").doc(ALICE_UID).update({
      lucky77Coins: 100000,
      updatedAt: nowMinus(300),
    })
  );
  await assertSucceeds(
    adminDb.collection("gameProfiles").doc(ALICE_UID).update({
      lucky77Coins: 5000,
      updatedAt: nowMinus(200),
    })
  );

  // Game rounds: Alice logs own round; Bob cannot read Alice's private round history
  await assertSucceeds(
    aliceDb.collection("gameRounds").doc("round_1").set({
      userId: ALICE_UID,
      username: "Alice",
      gameType: "lucky77",
      stake: 50,
      pickLabel: "Spin 77",
      resultLabel: "7 · 7 · 7",
      payout: 500,
      netDelta: 450,
      won: true,
      fairSeed: "seed_ab12cd34",
      createdAt: ts,
    })
  );
  await assertFails(bobDb.collection("gameRounds").doc("round_1").get());
  await assertSucceeds(adminDb.collection("gameRounds").get());

  // Admin games config
  await assertFails(
    aliceDb.collection("appConfig").doc("games").set({
      giridihEnabled: false,
      lucky77Enabled: true,
      giridihDailyBonus: 200,
      lucky77DailyReward: 500,
      updatedBy: ALICE_UID,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    adminDb.collection("appConfig").doc("games").set({
      giridihEnabled: true,
      lucky77Enabled: true,
      giridihDailyBonus: 300,
      lucky77DailyReward: 600,
      updatedBy: ADMIN_UID,
      updatedAt: ts,
    })
  );
});


