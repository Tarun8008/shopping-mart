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

function validListPayload(uid, now = new Date(Date.now() - 2000)) {
  return {
    userId: uid,
    title: "Weekly Groceries",
    storeName: "Trader Joe's",
    colorTag: "FOREST",
    budgetCents: 12000,
    archived: false,
    createdAt: now,
    updatedAt: now,
  };
}

function validItemPayload(uid, listId, now = new Date(Date.now() - 2000)) {
  return {
    userId: uid,
    listId: listId,
    name: "Honeycrisp Apples",
    quantity: 4,
    unit: "pcs",
    category: "PRODUCE",
    priceCents: 150,
    note: "Firm and crisp",
    checked: false,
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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user: cannot read or write lists or items", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/lists`).get());
  await assertFails(
    unauthDb.collection(`users/${ALICE_UID}/lists`).doc("list_1").set(validListPayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection(`users/${ALICE_UID}/lists/list_1/items`).doc("item_1").set(validItemPayload(ALICE_UID, "list_1"))
  );
});

test("Cross-user isolation: Bob cannot read, create, update, or delete Alice's lists or items", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.doc(`users/${ALICE_UID}/lists/list_1`).set(validListPayload(ALICE_UID));
    await db.doc(`users/${ALICE_UID}/lists/list_1/items/item_1`).set(validItemPayload(ALICE_UID, "list_1"));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection(`users/${ALICE_UID}/lists`).get());
  await assertFails(bobDb.doc(`users/${ALICE_UID}/lists/list_1`).get());
  await assertFails(bobDb.doc(`users/${ALICE_UID}/lists/list_1`).update({ title: "Hijacked", updatedAt: new Date(Date.now() - 1000) }));
  await assertFails(bobDb.doc(`users/${ALICE_UID}/lists/list_1`).delete());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/lists/list_1/items`).get());
  await assertFails(bobDb.doc(`users/${ALICE_UID}/lists/list_1/items/item_1`).update({ checked: true, updatedAt: new Date(Date.now() - 1000) }));
  await assertFails(bobDb.doc(`users/${ALICE_UID}/lists/list_1/items/item_1`).delete());
});

test("Authenticated owner: valid Kotlin-aligned create, query, partial update, and delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const listRef = aliceDb.collection(`users/${ALICE_UID}/lists`).doc("list_1");
  const itemRef = listRef.collection("items").doc("item_1");

  // Empty list query succeeds
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/lists`).get());

  // Create list
  await assertSucceeds(listRef.set(validListPayload(ALICE_UID)));

  // Empty items query succeeds
  await assertSucceeds(listRef.collection("items").get());

  // Create item inside existing list
  await assertSucceeds(itemRef.set(validItemPayload(ALICE_UID, "list_1")));

  // Partial update: toggle checked
  await assertSucceeds(
    itemRef.update({
      checked: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Partial update: adjust quantity
  await assertSucceeds(
    itemRef.update({
      quantity: 6,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Partial update: edit list details
  await assertSucceeds(
    listRef.update({
      title: "Sunday Farmers Market",
      storeName: "Ferry Plaza",
      colorTag: "CITRUS",
      budgetCents: 15000,
      archived: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Query populated collections
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/lists`).get());
  await assertSucceeds(listRef.collection("items").get());

  // Delete item and list
  await assertSucceeds(itemRef.delete());
  await assertSucceeds(listRef.delete());
});

test("Security & validation bounds: reject ghost fields, @DocumentId id, orphaned items, invalid types, and future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const listRef = aliceDb.collection(`users/${ALICE_UID}/lists`).doc("list_1");

  // Orphaned item creation (parent list does not exist) must fail
  await assertFails(
    listRef.collection("items").doc("orphan_item").set(validItemPayload(ALICE_UID, "list_1"))
  );

  // Reject @DocumentId `id` field inside document payload
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/lists`).doc("list_with_id").set({
      id: "list_with_id",
      ...validListPayload(ALICE_UID),
    })
  );

  // Reject invalid colorTag enum
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/lists`).doc("bad_color").set({
      ...validListPayload(ALICE_UID),
      colorTag: "NEON_PINK",
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/lists`).doc("future_ts").set(
      validListPayload(ALICE_UID, new Date(Date.now() + 60000))
    )
  );

  // Create valid parent list
  await assertSucceeds(listRef.set(validListPayload(ALICE_UID)));

  // Reject immutable createdAt modification
  await assertFails(
    listRef.update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Reject shadow/ghost field on update
  await assertFails(
    listRef.update({
      title: "Valid Name",
      isAdmin: true,
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Reject invalid item quantity (0 or > 999) or blank name
  await assertFails(
    listRef.collection("items").doc("bad_qty").set({
      ...validItemPayload(ALICE_UID, "list_1"),
      quantity: 0,
    })
  );
  await assertFails(
    listRef.collection("items").doc("empty_name").set({
      ...validItemPayload(ALICE_UID, "list_1"),
      name: "",
    })
  );

  // Reject mismatched listId inside item payload
  await assertFails(
    listRef.collection("items").doc("wrong_list_id").set(
      validItemPayload(ALICE_UID, "different_list")
    )
  );
});
