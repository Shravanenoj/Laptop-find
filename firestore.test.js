const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";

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

test("Unauthenticated users cannot read or write profiles, saved dates, or pre-orders", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("saved_dates").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("pre_orders").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Anon",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("User profile: owner create & update succeed; cross-user PII read & ghost fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@gmail.com",
      displayName: "Alice",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update on allowed fields succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Updated",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Ghost field & role escalation rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user profile PII read & list rejected
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());
});

test("Saved dates: Kotlin-aligned create, list, update, delete & negative checks", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  // Minimal saved date without optional laptop fields
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("saved_dates").doc("date_1").set({
      userId: ALICE_UID,
      dateMillis: 1765000000000,
      dateLabel: "25 Dec 2026",
      note: "Year-End Sale check",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Saved date with optional laptop fields
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("saved_dates").doc("date_2").set({
      userId: ALICE_UID,
      dateMillis: 1767000000000,
      dateLabel: "26 Jan 2027",
      laptopId: "acer-aspire-3-budget",
      laptopName: "Acer Aspire 3 15 Essential",
      targetPriceInr: 29990,
      note: "Republic Day drop check",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject @DocumentId 'id' inside payload
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("saved_dates").doc("date_3").set({
      id: "date_3",
      userId: ALICE_UID,
      dateMillis: 1765000000000,
      dateLabel: "25 Dec 2026",
      note: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject tampered future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("saved_dates").doc("date_4").set({
      userId: ALICE_UID,
      dateMillis: 1765000000000,
      dateLabel: "25 Dec 2026",
      note: "",
      createdAt: new Date(Date.now() + 120000),
      updatedAt: new Date(Date.now() + 120000),
    })
  );

  // Owner list & delete succeed; cross-user read & write fail
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("saved_dates").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("saved_dates").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("saved_dates").doc("date_1").delete());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("saved_dates").doc("date_1").delete());
});

test("Pre-orders: Kotlin-aligned create, update, terminal CANCELLED lock & cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("pre_orders").doc("po_1").set({
      userId: ALICE_UID,
      laptopId: "acer-aspire-3-budget",
      laptopName: "Acer Aspire 3 15 Essential",
      companyName: "Acer Inc.",
      storeName: "Flipkart",
      priceInr: 29990,
      targetDateMillis: 1765000000000,
      targetDateLabel: "25 Dec 2026",
      status: "RESERVED",
      notes: "Alert me for Republic Day deal",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cannot create directly as CANCELLED
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("pre_orders").doc("po_bad").set({
      userId: ALICE_UID,
      laptopId: "acer-aspire-3-budget",
      laptopName: "Acer Aspire 3 15 Essential",
      companyName: "Acer Inc.",
      storeName: "Flipkart",
      priceInr: 29990,
      targetDateMillis: 1765000000000,
      targetDateLabel: "25 Dec 2026",
      status: "CANCELLED",
      notes: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid partial update while RESERVED
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("pre_orders").doc("po_1").update({
      notes: "Prefer Open-Box delivery",
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Cannot change immutable laptopId or createdAt
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("pre_orders").doc("po_1").update({
      laptopId: "another-laptop",
      updatedAt: new Date(Date.now() - 1500),
    })
  );

  // Cancel pre-order
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("pre_orders").doc("po_1").update({
      status: "CANCELLED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state lock: once CANCELLED, cannot reactivate or mutate
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("pre_orders").doc("po_1").update({
      status: "RESERVED",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user isolation
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("pre_orders").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("pre_orders").get());
});

test("Accessory orders: Kotlin-aligned direct purchase, terminal CANCELLED lock, validation & cross-user isolation", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("accessory_orders").get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("accessory_orders").doc("ord_1").set({
      userId: ALICE_UID,
      orderCode: "LS-482910",
      itemsSummary: "Logitech MX Master 3S ×1, Apple 70W USB-C Adapter ×1",
      primaryAccessoryId: "mouse-logitech-mx-master-3s",
      primaryAccessoryName: "Logitech MX Master 3S Wireless",
      primaryStoreName: "Amazon.in",
      storeSummary: "Amazon.in (4.7★) · Croma (4.8★)",
      itemCount: 2,
      totalPriceInr: 14485,
      paymentMethod: "UPI",
      shippingCity: "Bengaluru 560001",
      gstInvoiceRequested: true,
      buyerNote: "Deliver before 6 PM",
      status: "PLACED",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject unapproved payment method or invalid total
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("accessory_orders").doc("ord_bad_pay").set({
      userId: ALICE_UID,
      orderCode: "LS-111222",
      itemsSummary: "Test Mouse ×1",
      primaryAccessoryId: "mouse-logitech-mx-master-3s",
      primaryAccessoryName: "Logitech MX Master 3S",
      primaryStoreName: "Amazon.in",
      storeSummary: "Amazon.in",
      itemCount: 1,
      totalPriceInr: 50,
      paymentMethod: "CRYPTO",
      shippingCity: "Mumbai",
      gstInvoiceRequested: false,
      buyerNote: "",
      status: "PLACED",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject creating directly as CANCELLED
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("accessory_orders").doc("ord_bad_status").set({
      userId: ALICE_UID,
      orderCode: "LS-111333",
      itemsSummary: "Test Mouse ×1",
      primaryAccessoryId: "mouse-logitech-mx-master-3s",
      primaryAccessoryName: "Logitech MX Master 3S",
      primaryStoreName: "Amazon.in",
      storeSummary: "Amazon.in",
      itemCount: 1,
      totalPriceInr: 8995,
      paymentMethod: "UPI",
      shippingCity: "Delhi",
      gstInvoiceRequested: false,
      buyerNote: "",
      status: "CANCELLED",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Owner cannot mutate order price after placement
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("accessory_orders").doc("ord_1").update({
      totalPriceInr: 100,
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Owner can cancel PLACED order
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("accessory_orders").doc("ord_1").update({
      status: "CANCELLED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cannot reactivate CANCELLED order
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("accessory_orders").doc("ord_1").update({
      status: "PLACED",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user isolation and owner list/delete
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("accessory_orders").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("accessory_orders").doc("ord_1").delete());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("accessory_orders").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("accessory_orders").doc("ord_1").delete());
});

test("Submitted laptops: Kotlin-aligned create, addedToCatalog toggle, immutability & cross-user isolation", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("submitted_laptops").get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("submitted_laptops").doc("sub_1").set({
      userId: ALICE_UID,
      catalogLaptopId: "custom-thinkpad-e14-gen6",
      laptopName: "Lenovo ThinkPad E14 Gen 6",
      brand: "Lenovo",
      chipModel: "Intel Core Ultra 5 125U",
      ramGb: 16,
      storageGb: 512,
      estimatedPriceInr: 68990,
      singleCoreScore: 2380,
      multiCoreScore: 10400,
      gpuScore: 3200,
      aiReviewSummary: "Solid business laptop with upgradeable DDR5 RAM & dual SSD slots.",
      upgradeVerdictText: "No rush — keep for 5 to 7+ years",
      storeLinksSummary: "Lenovo India|https://www.lenovo.com/in/en/search?text=ThinkPad%20E14|68990",
      primaryStoreUrl: "https://www.lenovo.com/in/en/search?text=ThinkPad%20E14",
      addedToCatalog: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Mark addedToCatalog = true
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("submitted_laptops").doc("sub_1").update({
      addedToCatalog: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cannot mutate scores or catalogLaptopId after submission
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("submitted_laptops").doc("sub_1").update({
      singleCoreScore: 9999,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user isolation
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("submitted_laptops").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("submitted_laptops").doc("sub_1").delete());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("submitted_laptops").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("submitted_laptops").doc("sub_1").delete());

  // Vintage / below-Celeron submitted computer with 0 scores (Celeron floor = 1, below = 0 -> lose) succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("submitted_laptops").doc("sub_zero").set({
      userId: ALICE_UID,
      catalogLaptopId: "custom-dell-316lt-1989",
      laptopName: "Dell 316LT First Laptop 1989",
      brand: "Dell",
      chipModel: "Intel 80386SX",
      ramGb: 1,
      storageGb: 40,
      estimatedPriceInr: 15000,
      singleCoreScore: 0,
      multiCoreScore: 0,
      gpuScore: 0,
      aiReviewSummary: "Below Celeron floor (0): historical 1989 PC.",
      upgradeVerdictText: "Score 0 (Lower than Celeron = 1): You lose — upgrade",
      storeLinksSummary: "Dell Heritage Archive|https://www.dell.com/en-in|15000",
      primaryStoreUrl: "https://www.dell.com/en-in",
      addedToCatalog: false,
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("App upgrades (Next-Day Plan): owner create, status progression, validation & cross-user isolation", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("app_upgrades").get());

  // Valid READY_NEXT_DAY real computer upgrade plan
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("app_upgrades").doc("upg_1").set({
      userId: ALICE_UID,
      userIdea: "Add Dell OptiPlex 7020 Micro specs to LaptopScout",
      realComputerConfirmed: true,
      realComputerName: "Dell OptiPlex 7020 Micro",
      manufacturer: "Dell",
      verificationNote: "Confirmed real Dell commercial desktop; Intel Core i5-14500T sits well above Celeron = 1.",
      nextDayPlan: "Tomorrow's Upgrade: Add Dell OptiPlex 7020 Micro variant & trusted Indian store prices.",
      status: "READY_NEXT_DAY",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid NEEDS_REAL_COMPUTER plan when user typed a fake computer
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("app_upgrades").doc("upg_fake").set({
      userId: ALICE_UID,
      userIdea: "Add Quantum Turbo X9999 holographic PC",
      realComputerConfirmed: false,
      realComputerName: "Unverified Model",
      manufacturer: "Unknown",
      verificationNote: "Quantum Turbo X9999 is not a real computer.",
      nextDayPlan: "Tomorrow, please enter a real computer model like Dell OptiPlex 7020.",
      status: "NEEDS_REAL_COMPUTER",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject creating directly as APPLIED or with ghost fields
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("app_upgrades").doc("upg_bad").set({
      userId: ALICE_UID,
      userIdea: "Add Dell OptiPlex 7020",
      realComputerConfirmed: true,
      realComputerName: "Dell OptiPlex 7020",
      manufacturer: "Dell",
      verificationNote: "Confirmed",
      nextDayPlan: "Plan",
      status: "APPLIED",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Owner can mark READY_NEXT_DAY as APPLIED
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("app_upgrades").doc("upg_1").update({
      status: "APPLIED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Owner cannot tamper userIdea or createdAt on update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("app_upgrades").doc("upg_1").update({
      userIdea: "Tampered idea",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user isolation and owner list/delete
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("app_upgrades").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("app_upgrades").doc("upg_1").delete());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("app_upgrades").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("app_upgrades").doc("upg_1").delete());
});

test("Owner messages & private owner contact: sender create, verified owner inbox & PII protection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@gmail.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@gmail.com", email_verified: true }).firestore();
  const fakeOwnerDb = testEnv.authenticatedContext("fake_owner", { email: "shravanrenoj@gmail.com", email_verified: false }).firestore();
  const realOwnerDb = testEnv.authenticatedContext("real_owner", { email: "shravanrenoj@gmail.com", email_verified: true }).firestore();
  const created = new Date(Date.now() - 5000);

  // Unauthenticated access denied
  await assertFails(unauthDb.collection("owner_messages").get());
  await assertFails(unauthDb.collection("app_settings").doc("owner_contact").get());

  // User sends a message from photo report flow
  await assertSucceeds(
    aliceDb.collection("owner_messages").doc("msg_1").set({
      senderUserId: ALICE_UID,
      senderEmail: "alice@gmail.com",
      senderName: "Alice",
      subject: "Wrong Photo: Ultimus Lite",
      message: "Photo still looked like MacBook Neo after 3 tries. Please check!",
      itemId: "ultimus-lite-celeron",
      itemName: "Ultimus Lite Celeron",
      sourcePage: "PHOTO_REPORT",
      status: "OPEN",
      ownerReply: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Spoofed senderUserId or RESOLVED at creation fails
  await assertFails(
    aliceDb.collection("owner_messages").doc("msg_bad").set({
      senderUserId: BOB_UID,
      senderEmail: "alice@gmail.com",
      senderName: "Alice",
      subject: "Spoof",
      message: "Should fail",
      sourcePage: "ACCOUNT",
      status: "OPEN",
      ownerReply: "",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    aliceDb.collection("owner_messages").doc("msg_bad_status").set({
      senderUserId: ALICE_UID,
      senderEmail: "alice@gmail.com",
      senderName: "Alice",
      subject: "Bad status",
      message: "Should fail",
      sourcePage: "ACCOUNT",
      status: "RESOLVED",
      ownerReply: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Sender can query own messages; Bob & unverified fake owner CANNOT read Alice's message or list all
  await assertSucceeds(aliceDb.collection("owner_messages").where("senderUserId", "==", ALICE_UID).get());
  await assertFails(bobDb.collection("owner_messages").doc("msg_1").get());
  await assertFails(bobDb.collection("owner_messages").get());
  await assertFails(fakeOwnerDb.collection("owner_messages").get());

  // Verified app owner (shravanrenoj@gmail.com, email_verified: true) can list all & reply/resolve
  await assertSucceeds(realOwnerDb.collection("owner_messages").get());
  await assertSucceeds(
    realOwnerDb.collection("owner_messages").doc("msg_1").update({
      status: "RESOLVED",
      ownerReply: "Thanks! Replaced listing photo cleanly.",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Regular sender cannot forge ownerReply
  await assertFails(
    aliceDb.collection("owner_messages").doc("msg_1").update({
      ownerReply: "Forged reply",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Owner personal phone contact doc strictly locked to verified app owner
  await assertFails(aliceDb.collection("app_settings").doc("owner_contact").get());
  await assertFails(fakeOwnerDb.collection("app_settings").doc("owner_contact").get());
  await assertFails(
    aliceDb.collection("app_settings").doc("owner_contact").set({
      ownerEmail: "shravanrenoj@gmail.com",
      personalPhone: "+919999999999",
      smsForwardEnabled: true,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    realOwnerDb.collection("app_settings").doc("owner_contact").set({
      ownerEmail: "shravanrenoj@gmail.com",
      personalPhone: "+919876543210",
      smsForwardEnabled: true,
      updatedAt: created,
    })
  );
  await assertSucceeds(realOwnerDb.collection("app_settings").doc("owner_contact").get());
});



