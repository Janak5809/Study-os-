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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users are denied all access", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection(`users/${ALICE_UID}/subjects`).get());
  await assertFails(
    db.doc(`users/${ALICE_UID}/profile/main`).set({
      displayName: "Hacker",
      targetExams: ["JEE_MAIN"],
      examDates: {},
      dailyTargetHours: 4,
      breakMinutes: 10,
      onboardingDone: true,
      darkThemeEnabled: true,
      streakDays: 0,
      lastActiveDate: "2026-12-26",
      starterSeeded: false,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create/update profile, chapters, studyBlocks, and list empty collections", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/formulas`).get());
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/profile/main`).set({
      displayName: "Aarav",
      targetExams: ["JEE_MAIN", "HSC_BOARD"],
      examDates: { JEE_MAIN: "2027-01-24" },
      dailyTargetHours: 6.5,
      breakMinutes: 15,
      onboardingDone: true,
      darkThemeEnabled: true,
      streakDays: 1,
      lastActiveDate: "2026-12-26",
      starterSeeded: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/profile/main`).update({
      dailyTargetHours: 7,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt overwrite
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/profile/main`).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject shadow field
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/subjects/sub_1`).set({
      name: "Physics",
      code: "PHY",
      colorHex: "#38BDF8",
      sortOrder: 0,
      isAdmin: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid study block
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/studyBlocks/blk_1`).set({
      dateKey: "2026-12-26",
      startMinute: 480,
      durationMinutes: 60,
      blockType: "STUDY",
      subjectId: "phy",
      subjectName: "Physics",
      chapterId: "ch_1",
      title: "Electrostatics Revision",
      targetGoal: "Finish Gauss law derivations",
      completed: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/subjects/sub_future`).set({
      name: "Math",
      code: "MTH",
      colorHex: "#A78BFA",
      sortOrder: 1,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Cross-user access is strictly denied across subcollections", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const ts = new Date(Date.now() - 5000);
    await ctx.firestore().doc(`users/${BOB_UID}/mistakes/m_1`).set({
      subjectId: "phy",
      subjectName: "Physics",
      chapterName: "Electrostatics",
      category: "FORMULA",
      promptSummary: "Missed factor of 2",
      correctApproach: "Use E = kq / r^2",
      reflectionNote: "Double-check denominator",
      nextRevisionDate: "2026-12-27",
      resolved: false,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.doc(`users/${BOB_UID}/mistakes/m_1`).get());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/mistakes`).get());
  await assertFails(aliceDb.doc(`users/${BOB_UID}/mistakes/m_1`).update({ resolved: true }));
});
