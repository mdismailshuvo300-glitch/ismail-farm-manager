const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_EMAIL = "mdisnailshuvo80@gmail.com";
const ADMIN_UID = "admin_ismail_uid";
const FARMER_A_UID = "farmer_a_uid";
const FARMER_B_UID = "farmer_b_uid";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastTime(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

function futureTime(offsetMs = 60000) {
  return new Date(Date.now() + offsetMs);
}

function validUserProfile(uid, role, email) {
  const ts = pastTime(10000);
  return {
    userId: uid,
    fullName: "Ismail Farmer",
    email,
    phone: "01711000000",
    farmName: "ইসমাইল পোল্ট্রি ফার্ম",
    role,
    active: true,
    summaryTotalChickens: 0,
    summaryTotalDucks: 0,
    summaryTotalSalesBdt: 0,
    createdAt: ts,
    updatedAt: ts,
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").get());
  await assertFails(unauthDb.collection("users").doc(FARMER_A_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(FARMER_A_UID).set(validUserProfile(FARMER_A_UID, "FARMER", "a@test.com"))
  );
  await assertFails(
    unauthDb.collection("users").doc(FARMER_A_UID).collection("poultryEvents").get()
  );
});

test("Exclusive Admin Lock: ONLY verified mdisnailshuvo80@gmail.com gets ADMIN role and list access", async () => {
  // 1. Verified admin succeeds
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  await assertSucceeds(
    adminDb.collection("users").doc(ADMIN_UID).set(validUserProfile(ADMIN_UID, "ADMIN", ADMIN_EMAIL))
  );
  await assertSucceeds(adminDb.collection("users").get());

  // 2. Email spoofing test (unverified admin email MUST fail ADMIN role and users list)
  const spoofedDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  await assertFails(
    spoofedDb.collection("users").doc("spoof_uid").set(validUserProfile("spoof_uid", "ADMIN", ADMIN_EMAIL))
  );
  await assertFails(spoofedDb.collection("users").get());

  // 3. Regular farmer cannot self-register as ADMIN or list other users
  const farmerDb = testEnv.authenticatedContext(FARMER_A_UID, {
    email: "farmer_a@gmail.com",
    email_verified: true,
  }).firestore();
  await assertFails(
    farmerDb.collection("users").doc(FARMER_A_UID).set(validUserProfile(FARMER_A_UID, "ADMIN", "farmer_a@gmail.com"))
  );
  await assertSucceeds(
    farmerDb.collection("users").doc(FARMER_A_UID).set(validUserProfile(FARMER_A_UID, "FARMER", "farmer_a@gmail.com"))
  );
  await assertFails(farmerDb.collection("users").get());

  // 4. Regular farmer cannot escalate own role or active flag via update
  await assertFails(
    farmerDb.collection("users").doc(FARMER_A_UID).update({
      role: "ADMIN",
      updatedAt: pastTime(1000),
    })
  );
  await assertFails(
    farmerDb.collection("users").doc(FARMER_A_UID).update({
      active: false,
      updatedAt: pastTime(1000),
    })
  );

  // 5. Farmer CAN update allowed profile & summary fields
  await assertSucceeds(
    farmerDb.collection("users").doc(FARMER_A_UID).update({
      farmName: "সবুজ খামার",
      summaryTotalChickens: 150,
      updatedAt: pastTime(1000),
    })
  );

  // 6. Admin CAN toggle active status on farmer, but CANNOT promote farmer to ADMIN or delete self
  await assertSucceeds(
    adminDb.collection("users").doc(FARMER_A_UID).update({
      active: false,
      updatedAt: pastTime(1000),
    })
  );
  await assertFails(
    adminDb.collection("users").doc(FARMER_A_UID).update({
      role: "ADMIN",
      updatedAt: pastTime(1000),
    })
  );
  await assertFails(adminDb.collection("users").doc(ADMIN_UID).delete());
});

test("Cross-user isolation: farmers cannot read or modify another farmer's profile or farm data", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(FARMER_B_UID).set(validUserProfile(FARMER_B_UID, "FARMER", "b@gmail.com"));
    await db.collection("users").doc(FARMER_B_UID).collection("eggRecords").doc("egg_1").set({
      userId: FARMER_B_UID,
      birdType: "CHICKEN",
      goodCount: 40,
      damagedCount: 2,
      notes: "Morning",
      eventTimestampMs: Date.now(),
      createdAt: pastTime(5000),
      updatedAt: pastTime(5000),
    });
  });

  const farmerADb = testEnv.authenticatedContext(FARMER_A_UID, {
    email: "a@gmail.com",
    email_verified: true,
  }).firestore();

  await assertFails(farmerADb.collection("users").doc(FARMER_B_UID).get());
  await assertFails(farmerADb.collection("users").doc(FARMER_B_UID).collection("eggRecords").get());
  await assertFails(farmerADb.collection("users").doc(FARMER_B_UID).collection("eggRecords").doc("egg_1").get());
  await assertFails(farmerADb.collection("users").doc(FARMER_B_UID).collection("eggRecords").doc("egg_1").delete());
});

test("Kotlin-aligned farm subcollection payloads, partial updates, and schema rejections", async () => {
  const db = testEnv.authenticatedContext(FARMER_A_UID, {
    email: "a@gmail.com",
    email_verified: true,
  }).firestore();
  const userRef = db.collection("users").doc(FARMER_A_UID);
  const ts = pastTime(8000);

  // Empty subcollection list queries must succeed cleanly
  await assertSucceeds(userRef.collection("poultryEvents").get());
  await assertSucceeds(userRef.collection("eggRecords").orderBy("eventTimestampMs", "desc").get());

  // Poultry event create & immutable guards
  await assertSucceeds(
    userRef.collection("poultryEvents").doc("evt_1").set({
      userId: FARMER_A_UID,
      birdType: "CHICKEN",
      eventType: "PURCHASE",
      quantity: 200,
      unitCost: 110.5,
      totalAmount: 22100.0,
      breedOrBatch: "Sonali",
      notes: "Batch 1",
      eventTimestampMs: Date.now(),
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject ghost "id" field (which breaks @DocumentId) or future timestamp
  await assertFails(
    userRef.collection("poultryEvents").doc("evt_bad").set({
      id: "evt_bad",
      userId: FARMER_A_UID,
      birdType: "CHICKEN",
      eventType: "PURCHASE",
      quantity: 10,
      unitCost: 100,
      totalAmount: 1000,
      breedOrBatch: "",
      notes: "",
      eventTimestampMs: Date.now(),
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    userRef.collection("poultryEvents").doc("evt_future").set({
      userId: FARMER_A_UID,
      birdType: "DUCK",
      eventType: "PURCHASE",
      quantity: 10,
      unitCost: 100,
      totalAmount: 1000,
      breedOrBatch: "",
      notes: "",
      eventTimestampMs: Date.now(),
      createdAt: futureTime(),
      updatedAt: futureTime(),
    })
  );

  // FeedStock & FeedLog create + update
  await assertSucceeds(
    userRef.collection("feedStocks").doc("stock_1").set({
      userId: FARMER_A_UID,
      feedName: "Layer Mash",
      remainingKg: 50.0,
      lastPricePerKg: 60.0,
      eventTimestampMs: Date.now(),
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    userRef.collection("feedStocks").doc("stock_1").update({
      remainingKg: 38.5,
      eventTimestampMs: Date.now(),
      updatedAt: pastTime(1000),
    })
  );

  // MedicineVaccine create (optional scheduledDateMs omitted) + partial toggle completed
  await assertSucceeds(
    userRef.collection("medicineVaccines").doc("med_1").set({
      userId: FARMER_A_UID,
      recordType: "VACCINATION",
      name: "BCRDV",
      targetBirdType: "CHICKEN",
      cost: 250.0,
      completed: false,
      dosageOrNotes: "Eye drop",
      eventTimestampMs: Date.now(),
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    userRef.collection("medicineVaccines").doc("med_1").update({
      completed: true,
      updatedAt: pastTime(1000),
    })
  );

  // SaleRecord create + partial due collection update
  await assertSucceeds(
    userRef.collection("salesRecords").doc("sale_1").set({
      userId: FARMER_A_UID,
      itemType: "CHICKEN_EGG",
      customerName: "Rahim",
      customerPhone: "01900000000",
      quantity: 100,
      unitPrice: 12.0,
      totalAmount: 1200.0,
      paidAmount: 700.0,
      dueAmount: 500.0,
      notes: "",
      eventTimestampMs: Date.now(),
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    userRef.collection("salesRecords").doc("sale_1").update({
      paidAmount: 1200.0,
      dueAmount: 0.0,
      updatedAt: pastTime(1000),
    })
  );
  // Reject paying more than totalAmount
  await assertFails(
    userRef.collection("salesRecords").doc("sale_1").update({
      paidAmount: 1500.0,
      dueAmount: 0.0,
      updatedAt: pastTime(1000),
    })
  );

  // FinanceRecord & FarmNotification
  await assertSucceeds(
    userRef.collection("financeRecords").doc("fin_1").set({
      userId: FARMER_A_UID,
      income: false,
      category: "SALARY",
      title: "Worker Salary",
      amount: 3000.0,
      notes: "",
      eventTimestampMs: Date.now(),
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    userRef.collection("farmNotifications").doc("notif_1").set({
      userId: FARMER_A_UID,
      type: "LOW_FEED",
      title: "Low Feed",
      message: "Layer Mash: 12 kg",
      read: false,
      eventTimestampMs: Date.now(),
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    userRef.collection("farmNotifications").doc("notif_1").update({
      read: true,
      updatedAt: pastTime(1000),
    })
  );
});
