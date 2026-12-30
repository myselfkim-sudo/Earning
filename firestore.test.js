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

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validTripPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    userId: uid,
    appType: "PATHAO",
    tripRef: "K8D62L",
    paymentMethod: "CASH",
    fare: 337.61,
    pickupBonus: 68.26,
    insuranceFee: 2.0,
    commissionPct: 0.0,
    serviceVatPct: 0.0,
    govtTaxPct: 5.0,
    tdsPct: 1.0,
    fareVatInclusive: false,
    customerPays: 428.26,
    serviceFee: 0.0,
    serviceVat: 0.0,
    govtTax: 20.39,
    tds: 4.08,
    totalDeductions: 4.08,
    netEarning: 401.79,
    dueToApp: 26.47,
    occurredAtMillis: Date.now() - 5000,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validExpensePayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    userId: uid,
    category: "FUEL",
    amount: 500.0,
    appType: "ALL",
    note: "Petrol top-up",
    occurredAtMillis: Date.now() - 5000,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validRatesPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    userId: uid,
    nepaliHints: true,
    pathao: {
      commissionPct: 0.0,
      serviceVatPct: 0.0,
      govtTaxPct: 5.0,
      tdsPct: 1.0,
      insuranceFee: 2.0,
      fareVatInclusive: false,
    },
    indrive: {
      commissionPct: 7.96,
      serviceVatPct: 13.0,
      govtTaxPct: 5.0,
      tdsPct: 1.0,
      insuranceFee: 0.0,
      fareVatInclusive: true,
    },
    uber: {
      commissionPct: 20.0,
      serviceVatPct: 13.0,
      govtTaxPct: 5.0,
      tdsPct: 1.0,
      insuranceFee: 0.0,
      fareVatInclusive: true,
    },
    homuch: {
      commissionPct: 10.0,
      serviceVatPct: 0.0,
      govtTaxPct: 5.0,
      tdsPct: 1.0,
      insuranceFee: 0.0,
      fareVatInclusive: false,
    },
    createdAt: now,
    updatedAt: now,
    ...overrides,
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

test("Unauthenticated user cannot read or write trips, expenses, or settings", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/trips`).get());
  await assertFails(
    unauthDb
      .collection(`users/${ALICE_UID}/trips`)
      .doc("trip_1")
      .set(validTripPayload(ALICE_UID))
  );
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/expenses`).get());
  await assertFails(
    unauthDb
      .collection(`users/${ALICE_UID}/expenses`)
      .doc("exp_1")
      .set(validExpensePayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection(`users/${ALICE_UID}/settings`).doc("rates").get()
  );
});

test("Owner can create, list, update, and delete valid trips", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const tripsRef = aliceDb.collection(`users/${ALICE_UID}/trips`);

  await assertSucceeds(tripsRef.doc("trip_1").set(validTripPayload(ALICE_UID)));
  await assertSucceeds(tripsRef.get());
  await assertSucceeds(
    tripsRef.doc("trip_1").update({
      tripRef: "UPDATED-01",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field on create
  await assertFails(
    tripsRef.doc("trip_ghost").set(validTripPayload(ALICE_UID, { isAdmin: true }))
  );
  // Reject @DocumentId `id` field inside document body
  await assertFails(
    tripsRef.doc("trip_id").set(validTripPayload(ALICE_UID, { id: "trip_id" }))
  );
  // Reject immutable createdAt mutation
  await assertFails(
    tripsRef.doc("trip_1").update({
      createdAt: new Date(Date.now() - 200),
      updatedAt: new Date(Date.now() - 200),
    })
  );
  // Reject invalid appType
  await assertFails(
    tripsRef.doc("trip_bad_app").set(validTripPayload(ALICE_UID, { appType: "LYFT" }))
  );
  // Reject future timestamp
  await assertFails(
    tripsRef
      .doc("trip_future")
      .set(validTripPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  // Allow optional tip field
  await assertSucceeds(
    tripsRef.doc("trip_with_tip").set(validTripPayload(ALICE_UID, { tip: 50.0, netEarning: 451.79 }))
  );
  // Reject negative tip
  await assertFails(
    tripsRef.doc("trip_bad_tip").set(validTripPayload(ALICE_UID, { tip: -10.0 }))
  );

  // Allow optional discount and appOwesDriver fields (Pathao promo trip)
  await assertSucceeds(
    tripsRef.doc("trip_with_discount").set(
      validTripPayload(ALICE_UID, {
        discount: 93.75,
        customerPays: 281.25,
        dueToApp: 0.0,
        appOwesDriver: 70.32,
        netEarning: 351.57,
      })
    )
  );
  // Reject negative discount
  await assertFails(
    tripsRef.doc("trip_bad_discount").set(validTripPayload(ALICE_UID, { discount: -5.0 }))
  );

  await assertSucceeds(tripsRef.doc("trip_1").delete());
});

test("Cross-user access to trips, expenses, and settings is denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db
      .collection(`users/${BOB_UID}/trips`)
      .doc("bob_trip")
      .set(validTripPayload(BOB_UID));
    await db
      .collection(`users/${BOB_UID}/expenses`)
      .doc("bob_exp")
      .set(validExpensePayload(BOB_UID));
    await db
      .collection(`users/${BOB_UID}/settings`)
      .doc("rates")
      .set(validRatesPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection(`users/${BOB_UID}/trips`).get());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/trips`).doc("bob_trip").get());
  await assertFails(
    aliceDb
      .collection(`users/${BOB_UID}/trips`)
      .doc("bob_trip")
      .update({ tripRef: "Hijack", updatedAt: new Date(Date.now() - 500) })
  );
  await assertFails(aliceDb.collection(`users/${BOB_UID}/expenses`).get());
  await assertFails(
    aliceDb.collection(`users/${BOB_UID}/settings`).doc("rates").get()
  );
});

test("Owner can manage expenses with strict positive amount validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const expRef = aliceDb.collection(`users/${ALICE_UID}/expenses`);

  await assertSucceeds(expRef.doc("exp_1").set(validExpensePayload(ALICE_UID)));
  await assertSucceeds(expRef.get());
  await assertSucceeds(
    expRef.doc("exp_1").update({
      amount: 650.0,
      note: "Full tank",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject zero or negative expense amount
  await assertFails(
    expRef.doc("exp_zero").set(validExpensePayload(ALICE_UID, { amount: 0 }))
  );
  // Reject invalid category
  await assertFails(
    expRef.doc("exp_bad_cat").set(validExpensePayload(ALICE_UID, { category: "CRYPTO" }))
  );
  // Reject oversized note
  await assertFails(
    expRef
      .doc("exp_long")
      .set(validExpensePayload(ALICE_UID, { note: "x".repeat(201) }))
  );

  await assertSucceeds(expRef.doc("exp_1").delete());
});

test("Owner can save and update customizable rate settings under rates doc only", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const settingsRef = aliceDb.collection(`users/${ALICE_UID}/settings`);

  await assertSucceeds(settingsRef.doc("rates").set(validRatesPayload(ALICE_UID)));
  await assertSucceeds(settingsRef.doc("rates").get());
  await assertSucceeds(
    settingsRef.doc("rates").update({
      nepaliHints: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject wrong settings doc id
  await assertFails(settingsRef.doc("other").set(validRatesPayload(ALICE_UID)));
  // Reject out-of-range commission percentage
  await assertFails(
    settingsRef.doc("rates").set(
      validRatesPayload(ALICE_UID, {
        uber: {
          commissionPct: 120.0,
          serviceVatPct: 13.0,
          govtTaxPct: 5.0,
          tdsPct: 1.0,
          insuranceFee: 0.0,
          fareVatInclusive: true,
        },
      })
    )
  );
});
