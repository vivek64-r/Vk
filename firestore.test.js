const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_uid_001";
const ALICE_UID = "alice_uid_002";
const BOB_UID = "bob_uid_003";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function adminContext() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: "kharchukumar570@gmail.com",
    email_verified: true,
  });
}

function spoofedAdminContext() {
  return testEnv.authenticatedContext("spoof_uid", {
    email: "kharchukumar570@gmail.com",
    email_verified: false,
  });
}

function oldRemovedAdminContext() {
  return testEnv.authenticatedContext("old_admin_uid", {
    email: "kumarviky078@gmail.com",
    email_verified: true,
  });
}

async function seedActiveMember(uid, code = "YT0002", name = "Alice") {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const past = new Date(Date.now() - 5000);
    await db.collection("users").doc(uid).set({
      uid,
      memberCode: code,
      fullName: name,
      username: name.toLowerCase(),
      email: `${name.toLowerCase()}@example.com`,
      role: "MEMBER",
      status: "ACTIVE",
      canPost: true,
      totalCreators: 0,
      totalCompletedWork: 0,
      notifyPosts: true,
      notifyWork: true,
      notifyWallet: true,
      joinedAt: past,
      updatedAt: past,
    });
    await db.collection("wallets").doc(uid).set({
      memberUid: uid,
      memberCode: code,
      availableBalance: 1000,
      totalEarning: 1000,
      totalWithdrawn: 0,
      pendingWithdrawal: 0,
      bonusReceived: 200,
      referralCommission: 200,
      storyEarning: 50,
      penaltyDeduction: 0,
      updatedAt: past,
    });
  });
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("posts").get());
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("wallets").doc(ALICE_UID).get());
  await assertFails(db.collection("tasks").where("assignedToUid", "==", ALICE_UID).get());
});

test("Email spoofing attack with email_verified=false and removed old owner email cannot gain admin access", async () => {
  await seedActiveMember(ALICE_UID, "YT0002", "Alice");
  const spoofDb = spoofedAdminContext().firestore();
  await assertFails(spoofDb.collection("users").get());
  await assertFails(
    spoofDb.collection("adminUserNotes").doc(ALICE_UID).set({
      userId: ALICE_UID,
      note: "Spoofed note",
      updatedByUid: "spoof_uid",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Previous owner email kumarviky078@gmail.com no longer has bootstrapped owner access
  const oldAdminDb = oldRemovedAdminContext().firestore();
  await assertFails(oldAdminDb.collection("users").get());
  await assertFails(
    oldAdminDb.collection("admins").doc("old_admin_uid").set({
      uid: "old_admin_uid",
      email: "kumarviky078@gmail.com",
      createdAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    oldAdminDb.collection("users").doc("old_admin_uid").collection("privateSecurity").doc("adminCredentials").set({
      userId: "old_admin_uid",
      adminIdentifier: "vivek",
      passwordHash: "0JybL3cPf1iC7wiriFcpig==:cTp7bQ80W+Xji/BZXvkAwvDTb8Ma9qE9aENAvlrtnuE=",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Member registration, PII isolation, and Admin-only notes isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const admDb = adminContext().firestore();
  const now = new Date(Date.now() - 1000);

  // Alice registers herself as MEMBER without requiring Instagram or UPI fields
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      memberCode: "YT0002",
      fullName: "Alice Sharma",
      username: "alicesharma",
      email: "alice@example.com",
      role: "MEMBER",
      status: "ACTIVE",
      canPost: true,
      totalCreators: 0,
      totalCompletedWork: 0,
      joinedAt: now,
      updatedAt: now,
    })
  );

  // Alice cannot elevate her own role or status
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "ADMIN",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Alice can update allowed profile fields including phoneNumber and devices
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      phoneNumber: "9876543210",
      devices: ["Google Pixel"],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Alice can increment her own totalCreators by +1 (for creator registration) but not by +5
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      totalCreators: 1,
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      totalCreators: 5,
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Alice can store her own salted password hash; Bob and Admin cannot read it
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("privateSecurity").doc("credentials").set({
      userId: ALICE_UID,
      phoneNumber: "9876543210",
      passwordHash: "salt1234567890:hashedvalue1234567890",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("privateSecurity").doc("credentials").get());
  await assertFails(admDb.collection("users").doc(ALICE_UID).collection("privateSecurity").doc("credentials").get());

  // Bob cannot read Alice's PII profile or list all users
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());

  // Admin can read Alice's profile, list users, and write/read Admin-only notes
  await assertSucceeds(admDb.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(admDb.collection("users").get());
  await assertSucceeds(
    admDb.collection("adminUserNotes").doc(ALICE_UID).set({
      userId: ALICE_UID,
      note: "Top performer in creator outreach",
      updatedByUid: ADMIN_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Even Alice (owner) cannot read adminUserNotes about herself
  await assertFails(aliceDb.collection("adminUserNotes").doc(ALICE_UID).get());
});

test("Home social feed: posts, likes, comments, bookmarks, and blocked member check", async () => {
  await seedActiveMember(ALICE_UID, "YT0002", "Alice");
  await seedActiveMember(BOB_UID, "YT0003", "Bob");
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const admDb = adminContext().firestore();
  const now = new Date(Date.now() - 2000);

  // Alice creates a post (must not include @DocumentId `id`)
  await assertSucceeds(
    aliceDb.collection("posts").doc("post_1").set({
      authorUid: ALICE_UID,
      authorName: "Alice",
      authorMemberCode: "YT0002",
      text: "Completed 5 creator deals today!",
      imageUrls: [],
      pinned: false,
      likeCount: 0,
      commentCount: 0,
      reportCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob can read posts, like post_1, and comment
  await assertSucceeds(bobDb.collection("posts").get());
  await assertSucceeds(
    bobDb.collection("posts").doc("post_1").collection("likes").doc(BOB_UID).set({
      userId: BOB_UID,
      memberName: "Bob",
      createdAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    bobDb.collection("posts").doc("post_1").update({
      likeCount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob cannot edit Alice's post text or pin it
  await assertFails(
    bobDb.collection("posts").doc("post_1").update({
      text: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("posts").doc("post_1").update({
      pinned: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Admin can pin any post
  await assertSucceeds(
    admDb.collection("posts").doc("post_1").update({
      pinned: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Blocked member cannot create new post
  await admDb.collection("users").doc(BOB_UID).update({
    status: "BLOCKED",
    updatedAt: new Date(Date.now() - 500),
  });
  await assertFails(
    bobDb.collection("posts").doc("post_2").set({
      authorUid: BOB_UID,
      authorName: "Bob",
      authorMemberCode: "YT0003",
      text: "Blocked post attempt",
      imageUrls: [],
      pinned: false,
      likeCount: 0,
      commentCount: 0,
      reportCount: 0,
      createdAt: new Date(Date.now() - 400),
      updatedAt: new Date(Date.now() - 400),
    })
  );
});

test("Community private messaging: strict 1:1 Member <-> Admin isolation", async () => {
  await seedActiveMember(ALICE_UID, "YT0002", "Alice");
  await seedActiveMember(BOB_UID, "YT0003", "Bob");
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const admDb = adminContext().firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("conversations").doc(ALICE_UID).set({
      memberUid: ALICE_UID,
      memberCode: "YT0002",
      memberName: "Alice",
      lastMessage: "Hello Admin",
      lastSenderRole: "MEMBER",
      unreadByAdmin: 1,
      unreadByMember: 0,
      pinned: false,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("conversations").doc(ALICE_UID).collection("messages").doc("msg_1").set({
      memberUid: ALICE_UID,
      senderUid: ALICE_UID,
      senderName: "Alice",
      senderRole: "MEMBER",
      text: "Hello Admin, attached proof.",
      attachmentType: "NONE",
      seen: false,
      pinned: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot read or write Alice's private conversation or messages
  await assertFails(bobDb.collection("conversations").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("conversations").doc(ALICE_UID).collection("messages").get()
  );
  await assertFails(
    bobDb.collection("conversations").doc(ALICE_UID).collection("messages").doc("msg_2").set({
      memberUid: ALICE_UID,
      senderUid: BOB_UID,
      senderName: "Bob",
      senderRole: "MEMBER",
      text: "Intrusion",
      attachmentType: "NONE",
      seen: false,
      pinned: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin can read all conversations and reply to Alice
  await assertSucceeds(admDb.collection("conversations").get());
  await assertSucceeds(
    admDb.collection("conversations").doc(ALICE_UID).collection("messages").doc("msg_2").set({
      memberUid: ALICE_UID,
      senderUid: ADMIN_UID,
      senderName: "Admin",
      senderRole: "ADMIN",
      text: "Received, checking now.",
      attachmentType: "NONE",
      seen: false,
      pinned: false,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Work tasks: Admin creates, member updates status/submission, cannot self-approve", async () => {
  await seedActiveMember(ALICE_UID, "YT0002", "Alice");
  await seedActiveMember(BOB_UID, "YT0003", "Bob");
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const admDb = adminContext().firestore();
  const now = new Date(Date.now() - 3000);
  const deadline = new Date(Date.now() + 86400000);

  await assertSucceeds(
    admDb.collection("tasks").doc("task_1").set({
      taskCode: "WT0001",
      title: "Outreach to 10 Tech Creators",
      instructions: "Send DM and log replies",
      assignedByUid: ADMIN_UID,
      assignedByName: "Admin",
      assignedToUid: ALICE_UID,
      assignedToCode: "YT0002",
      assignedToName: "Alice",
      priority: "HIGH",
      status: "PENDING",
      deadlineAt: deadline,
      submissionProofs: [],
      isDraft: false,
      isSaved: false,
      isImportant: false,
      rewardAmount: 250,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Scoped query for Alice succeeds; Bob cannot read Alice's task
  await assertSucceeds(
    aliceDb.collection("tasks").where("assignedToUid", "==", ALICE_UID).get()
  );
  await assertFails(bobDb.collection("tasks").doc("task_1").get());
  await assertFails(aliceDb.collection("tasks").get());

  // Alice can submit work
  await assertSucceeds(
    aliceDb.collection("tasks").doc("task_1").update({
      status: "SUBMITTED",
      submissionText: "All 10 DMs sent",
      submittedAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Alice cannot approve her own task or inflate rewardAmount
  await assertFails(
    aliceDb.collection("tasks").doc("task_1").update({
      status: "APPROVED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("tasks").doc("task_1").update({
      rewardAmount: 50000,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Wallet & Withdrawal security: Member cannot inflate balance; Admin controls payouts", async () => {
  await seedActiveMember(ALICE_UID, "YT0002", "Alice");
  await seedActiveMember(BOB_UID, "YT0003", "Bob");
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const admDb = adminContext().firestore();

  // Bob cannot view Alice's wallet
  await assertFails(bobDb.collection("wallets").doc(ALICE_UID).get());

  // Alice cannot inflate her own balance or totalEarning
  await assertFails(
    aliceDb.collection("wallets").doc(ALICE_UID).update({
      availableBalance: 99999,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Alice can reserve 400 from availableBalance (1000 -> 600) into pendingWithdrawal (0 -> 400)
  await assertSucceeds(
    aliceDb.collection("wallets").doc(ALICE_UID).update({
      availableBalance: 600,
      pendingWithdrawal: 400,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Alice creates PENDING withdrawal request without UPI ID
  await assertSucceeds(
    aliceDb.collection("withdrawals").doc("wd_1").set({
      requestCode: "WD0001",
      memberUid: ALICE_UID,
      memberCode: "YT0002",
      memberName: "Alice",
      amount: 400,
      status: "PENDING",
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Alice cannot mark her own withdrawal as PAID
  await assertFails(
    aliceDb.collection("withdrawals").doc("wd_1").update({
      status: "PAID",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Admin can mark PAID and record immutable transaction
  await assertSucceeds(
    admDb.collection("withdrawals").doc("wd_1").update({
      status: "PAID",
      paymentRefId: "UTR123456789",
      paidAt: new Date(Date.now() - 200),
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertSucceeds(
    admDb.collection("transactions").doc("tx_1").set({
      txCode: "TX0001",
      memberUid: ALICE_UID,
      memberCode: "YT0002",
      amount: 400,
      direction: "DEBIT",
      reasonCategory: "WITHDRAWAL",
      reasonNote: "Payout Settled UTR123456789",
      previousBalance: 1000,
      newBalance: 600,
      adminUid: ADMIN_UID,
      status: "COMPLETED",
      createdAt: new Date(Date.now() - 200),
    })
  );

  // Transactions cannot be deleted even by Admin
  await assertFails(admDb.collection("transactions").doc("tx_1").delete());
});

test("Promoted admin can list team collections and reject tasks with non-empty notification", async () => {
  await seedActiveMember(ALICE_UID, "YT0002", "Alice");
  await seedActiveMember(BOB_UID, "YT0003", "Bob");
  const admDb = adminContext().firestore();
  const promotedDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Bootstrapped admin promotes Bob to ADMIN
  await assertSucceeds(
    admDb.collection("admins").doc(BOB_UID).set({
      uid: BOB_UID,
      email: "bob@example.com",
      createdAt: now,
    })
  );

  // Promoted admin can list all admin-managed collections without PERMISSION_DENIED
  await assertSucceeds(promotedDb.collection("users").get());
  await assertSucceeds(promotedDb.collection("wallets").get());
  await assertSucceeds(promotedDb.collection("tasks").get());
  await assertSucceeds(promotedDb.collection("conversations").get());
  await assertSucceeds(promotedDb.collection("withdrawals").get());
  await assertSucceeds(promotedDb.collection("postReports").get());
  await assertSucceeds(promotedDb.collection("supportTickets").get());
  await assertSucceeds(promotedDb.collection("auditLogs").get());

  // Blank notification body fails validation; fallback non-empty body succeeds
  await assertFails(
    promotedDb.collection("notifications").doc("n_bad").set({
      memberUid: ALICE_UID,
      type: "WORK_REJECTED",
      title: "Work Rejected: WT0001",
      body: "",
      read: false,
      createdAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    promotedDb.collection("notifications").doc("n_ok").set({
      memberUid: ALICE_UID,
      type: "WORK_REJECTED",
      title: "Work Rejected: WT0001",
      body: "Task requires revision. Check review remarks.",
      read: false,
      createdAt: new Date(Date.now() - 1000),
    })
  );
});

test("Separate Admin portal credentials: only Admin can set adminCredentials and others cannot read or write", async () => {
  await seedActiveMember(ALICE_UID, "YT0002", "Alice");
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const admDb = adminContext().firestore();
  const now = new Date(Date.now() - 1000);

  // Regular member cannot create adminCredentials under their own UID
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("privateSecurity").doc("adminCredentials").set({
      userId: ALICE_UID,
      adminIdentifier: "aliceadmin",
      passwordHash: "salt1234567890:hashedvalue1234567890",
      updatedAt: now,
    })
  );

  // Owner Admin (kharchukumar570@gmail.com) can seed and update their separate Admin username + salted hash
  await assertSucceeds(
    admDb.collection("users").doc(ADMIN_UID).collection("privateSecurity").doc("adminCredentials").set({
      userId: ADMIN_UID,
      adminIdentifier: "vivek",
      passwordHash: "0JybL3cPf1iC7wiriFcpig==:cTp7bQ80W+Xji/BZXvkAwvDTb8Ma9qE9aENAvlrtnuE=",
      updatedAt: now,
    })
  );

  // Non-owner cannot read Admin's adminCredentials
  await assertFails(
    aliceDb.collection("users").doc(ADMIN_UID).collection("privateSecurity").doc("adminCredentials").get()
  );
});


