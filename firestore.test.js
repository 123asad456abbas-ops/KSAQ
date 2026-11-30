const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_123";
const ADMIN_EMAIL = "123asad456abbas@gmail.com";
const MEMBER_UID = "member_456";
const OTHER_UID = "other_789";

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

function adminContext() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  });
}

function spoofedAdminContext() {
  return testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  });
}

function memberContext(uid = MEMBER_UID) {
  return testEnv.authenticatedContext(uid, {
    email: `${uid}@example.com`,
    email_verified: true,
  });
}

test("Unauthenticated user: cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("nohas").where("status", "==", "published").get());
  await assertFails(unauthDb.collection("users").doc(MEMBER_UID).get());
  await assertFails(unauthDb.collection("noha_pages").doc("noha_1").get());
  await assertFails(
    unauthDb.collection("nohas").doc("noha_1").set({
      title: "Unauth Noha",
      kalamType: "Noha",
      storagePath: "noha_pages/noha_1",
      status: "published",
      createdBy: MEMBER_UID,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("User registration: member can create own profile as member, cannot self-assign admin", async () => {
  const memberDb = memberContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(
    memberDb.collection("users").doc(MEMBER_UID).set({
      userId: MEMBER_UID,
      displayName: "Escalator",
      email: "member@example.com",
      role: "admin",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    memberDb.collection("users").doc(MEMBER_UID).set({
      userId: MEMBER_UID,
      displayName: "Zain Ali",
      email: "member@example.com",
      role: "member",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Member can update displayName, cannot escalate role
  await assertSucceeds(
    memberDb.collection("users").doc(MEMBER_UID).update({
      displayName: "Zain Ali Updated",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    memberDb.collection("users").doc(MEMBER_UID).update({
      role: "admin",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("PII isolation & Email spoofing guard: non-admin cannot read others or list users; unverified bootstrap email rejected", async () => {
  const now = new Date(Date.now() - 2000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(MEMBER_UID).set({
      userId: MEMBER_UID,
      displayName: "Member One",
      email: "member1@example.com",
      role: "member",
      createdAt: now,
      updatedAt: now,
    });
  });

  const otherDb = memberContext(OTHER_UID).firestore();
  await assertFails(otherDb.collection("users").doc(MEMBER_UID).get());
  await assertFails(otherDb.collection("users").get());

  const spoofDb = spoofedAdminContext().firestore();
  await assertFails(spoofDb.collection("users").get());
  await assertFails(
    spoofDb.collection("nohas").doc("spoof_noha").set({
      title: "Spoofed",
      kalamType: "Noha",
      storagePath: "noha_pages/spoof_noha",
      status: "published",
      createdBy: "spoof_uid",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Admin role management: bootstrap admin can list users and promote/demote member", async () => {
  const now = new Date(Date.now() - 2000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(MEMBER_UID).set({
      userId: MEMBER_UID,
      displayName: "Member One",
      email: "member1@example.com",
      role: "member",
      createdAt: now,
      updatedAt: now,
    });
  });

  const adminDb = adminContext().firestore();
  await assertSucceeds(adminDb.collection("users").get());

  // Promote member
  await assertSucceeds(
    adminDb.collection("admins").doc(MEMBER_UID).set({
      userId: MEMBER_UID,
      grantedBy: ADMIN_UID,
      createdAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    adminDb.collection("users").doc(MEMBER_UID).update({
      role: "admin",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Promoted member can now create a Noha
  const promotedDb = memberContext(MEMBER_UID).firestore();
  await assertSucceeds(
    promotedDb.collection("nohas").doc("noha_by_promoted").set({
      title: "Ya Abbas Alamdar",
      kalamType: "Noha",
      occasion: "Muharram",
      year: "1447 AH",
      notes: "Recited on 8th Muharram",
      tags: ["abbas", "muharram"],
      storagePath: "noha_pages/noha_by_promoted",
      status: "published",
      createdBy: MEMBER_UID,
      createdByName: "Member One",
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Demote member
  await assertSucceeds(adminDb.collection("admins").doc(MEMBER_UID).delete());
  await assertSucceeds(
    adminDb.collection("users").doc(MEMBER_UID).update({
      role: "member",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Demoted member can no longer edit or delete Nohas
  await assertFails(promotedDb.collection("nohas").doc("noha_by_promoted").delete());
});

test("Noha & NohaPage CRUD + Member Query Alignment + Shadow Update rejection", async () => {
  const adminDb = adminContext().firestore();
  const memberDb = memberContext().firestore();
  const now = new Date(Date.now() - 2000);

  // Admin creates Noha + NohaPage
  await assertSucceeds(
    adminDb.collection("nohas").doc("noha_1").set({
      title: "Aao Akbar",
      kalamType: "Noha",
      occasion: "Muharram",
      year: "2025",
      notes: "Slow matmi tempo",
      tags: ["akbar", "karbala"],
      storagePath: "noha_pages/noha_1",
      thumbnailBase64: "dGVzdA==",
      imageWidth: 1200,
      imageHeight: 1600,
      compressedSizeBytes: 120000,
      status: "published",
      createdBy: ADMIN_UID,
      createdByName: "KAQ Admin",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    adminDb.collection("noha_pages").doc("noha_1").set({
      nohaId: "noha_1",
      imageBase64: "dGVzdA==",
      mimeType: "image/jpeg",
      width: 1200,
      height: 1600,
      sizeBytes: 120000,
      createdBy: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject ghost field / @DocumentId id injection
  await assertFails(
    adminDb.collection("nohas").doc("noha_ghost").set({
      id: "noha_ghost",
      title: "Ghost",
      kalamType: "Noha",
      storagePath: "noha_pages/noha_ghost",
      status: "published",
      createdBy: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Member query aligned with status == published succeeds
  await assertSucceeds(
    memberDb.collection("nohas").where("status", "==", "published").get()
  );

  // Member can fetch single NohaPage, cannot list noha_pages or write Nohas
  await assertSucceeds(memberDb.collection("noha_pages").doc("noha_1").get());
  await assertFails(memberDb.collection("noha_pages").get());
  await assertFails(
    memberDb.collection("nohas").doc("noha_1").update({
      title: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(memberDb.collection("nohas").doc("noha_1").delete());
});

test("Bookmarks: strictly owner-scoped", async () => {
  const memberDb = memberContext().firestore();
  const otherDb = memberContext(OTHER_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    memberDb.collection("users").doc(MEMBER_UID).collection("bookmarks").doc("noha_1").set({
      userId: MEMBER_UID,
      nohaId: "noha_1",
      createdAt: now,
    })
  );

  await assertSucceeds(
    memberDb.collection("users").doc(MEMBER_UID).collection("bookmarks").get()
  );

  await assertFails(
    otherDb.collection("users").doc(MEMBER_UID).collection("bookmarks").get()
  );
  await assertFails(
    otherDb.collection("users").doc(MEMBER_UID).collection("bookmarks").doc("noha_2").set({
      userId: OTHER_UID,
      nohaId: "noha_2",
      createdAt: now,
    })
  );

  await assertSucceeds(
    memberDb.collection("users").doc(MEMBER_UID).collection("bookmarks").doc("noha_1").delete()
  );
});
