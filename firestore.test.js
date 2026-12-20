const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_1";
const BOB_UID = "bob_uid_2";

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

function buildReview(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    authorName: "أحمد",
    productKey: "6281007040123",
    productName: "حليب طازج",
    brand: "المراعي",
    barcode: "6281007040123",
    rating: 5,
    verdict: "authentic",
    comment: "منتج أصلي والختم مطابق للمواصفات.",
    visibility: "public",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("Unauthenticated users cannot read or write reviews", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("reviews").where("visibility", "==", "public").get()
  );
  await assertFails(
    unauthDb.collection("reviews").doc("rev_1").set(buildReview(ALICE_UID))
  );
});

test("Authenticated owner can create, update, and delete own review", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const payload = buildReview(ALICE_UID);

  await assertSucceeds(aliceDb.collection("reviews").doc("rev_1").set(payload));

  await assertSucceeds(
    aliceDb.collection("reviews").doc("rev_1").update({
      rating: 4,
      verdict: "mixed",
      comment: "المنتج جيد ولكن بلد التصنيع مختلف عن المتوقع.",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject extra ghost field on create
  await assertFails(
    aliceDb
      .collection("reviews")
      .doc("rev_2")
      .set(buildReview(ALICE_UID, { isVerifiedAdmin: true }))
  );

  // Reject invalid @DocumentId field inside payload
  await assertFails(
    aliceDb
      .collection("reviews")
      .doc("rev_3")
      .set(buildReview(ALICE_UID, { id: "rev_3" }))
  );

  // Reject out-of-range rating
  await assertFails(
    aliceDb
      .collection("reviews")
      .doc("rev_4")
      .set(buildReview(ALICE_UID, { rating: 6 }))
  );

  // Reject future timestamp
  await assertFails(
    aliceDb
      .collection("reviews")
      .doc("rev_5")
      .set(buildReview(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.collection("reviews").doc("rev_1").update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  await assertSucceeds(aliceDb.collection("reviews").doc("rev_1").delete());
});

test("Cross-user protection: Bob can read public review, cannot edit or delete Alice review", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("reviews")
      .doc("alice_rev")
      .set(buildReview(ALICE_UID));
    await ctx
      .firestore()
      .collection("reviews")
      .doc("alice_priv")
      .set(buildReview(ALICE_UID, { visibility: "private" }));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertSucceeds(bobDb.collection("reviews").doc("alice_rev").get());
  await assertFails(bobDb.collection("reviews").doc("alice_priv").get());
  await assertFails(
    bobDb.collection("reviews").doc("alice_rev").update({
      rating: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobDb.collection("reviews").doc("alice_rev").delete());

  // Filtered public community queries succeed
  await assertSucceeds(
    bobDb.collection("reviews").where("visibility", "==", "public").get()
  );
  await assertSucceeds(
    bobDb
      .collection("reviews")
      .where("visibility", "==", "public")
      .where("productKey", "==", "6281007040123")
      .get()
  );

  // Unfiltered collection scan fails
  await assertFails(bobDb.collection("reviews").get());
});

test("Cannot spoof another userId on create", async () => {
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb.collection("reviews").doc("spoof_1").set(buildReview(ALICE_UID))
  );
});
