const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_relyx_123";
const BOB_UID = "bob_relyx_456";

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

test("Unauthenticated user: cannot read or write profiles or sessions", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .set({
        userId: ALICE_UID,
        displayName: "Unauth",
        relyxHandle: "unauth.relyx",
        createdAt: new Date(Date.now() - 1000),
        updatedAt: new Date(Date.now() - 1000),
      })
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("sessions").get()
  );
});

test("Owner can create and update their Relyx UserProfile; invalid payloads fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Muster",
      email: "alice@example.com",
      relyxHandle: "alice.relyx",
      preferredLanguage: "DE",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update on mutable fields succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice M.",
      preferredLanguage: "EN",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Ghost field rejected (Shadow Update)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Immutable createdAt mutation rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Future Alice",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Cross-user isolation: Bob cannot read or modify Alice's profile or sessions", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    const now = new Date(Date.now() - 10000);
    await db.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      relyxHandle: "alice.relyx",
      createdAt: now,
      updatedAt: now,
    });
    await db
      .collection("users")
      .doc(ALICE_UID)
      .collection("sessions")
      .doc("sess_1")
      .set({
        userId: ALICE_UID,
        appName: "Partner App",
        loginToken: "tok_abc123",
        deviceName: "Pixel 9",
        status: "ACTIVE",
        createdAt: now,
        updatedAt: now,
      });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hijacked" })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("sessions").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("sessions")
      .doc("sess_1")
      .update({ status: "REVOKED", updatedAt: new Date(Date.now() - 1000) })
  );
});

test("Owner session lifecycle: create ACTIVE, list subcollection, revoke (terminal)", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const sessionsRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("sessions");

  // Empty list query succeeds
  await assertSucceeds(sessionsRef.get());

  // Creating a session with @DocumentId 'id' field fails
  await assertFails(
    sessionsRef.doc("sess_bad").set({
      id: "sess_bad",
      userId: ALICE_UID,
      appName: "Partner App",
      loginToken: "tok_123",
      deviceName: "Pixel 9",
      status: "ACTIVE",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Creating a session directly as REVOKED fails
  await assertFails(
    sessionsRef.doc("sess_rev").set({
      userId: ALICE_UID,
      appName: "Partner App",
      loginToken: "tok_123",
      deviceName: "Pixel 9",
      status: "REVOKED",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid create succeeds
  await assertSucceeds(
    sessionsRef.doc("sess_ok").set({
      userId: ALICE_UID,
      appName: "Partner App",
      callerPackage: "com.partner.app",
      loginToken: "Beliebig_Token",
      deviceName: "Pixel 9",
      status: "ACTIVE",
      createdAt: created,
      updatedAt: created,
    })
  );

  // List query succeeds
  await assertSucceeds(sessionsRef.orderBy("createdAt", "desc").get());

  // Revoking session succeeds
  await assertSucceeds(
    sessionsRef.doc("sess_ok").update({
      status: "REVOKED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state locking: cannot reactivate a REVOKED session
  await assertFails(
    sessionsRef.doc("sess_ok").update({
      status: "ACTIVE",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
