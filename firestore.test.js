const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_retail_1";
const BOB_UID = "bob_wholesale_2";
const ADMIN_UID = "admin_vijay_1";
const ADMIN_EMAIL = "vijayswholesalepune@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

test("Unauthenticated user: denied access to all collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("products").where("active", "==", true).get());
  await assertFails(unauth.collection("customers").doc(ALICE_UID).get());
  await assertFails(unauth.collection("orders").where("userId", "==", ALICE_UID).get());
  await assertFails(unauth.collection("quotations").where("userId", "==", ALICE_UID).get());
  await assertFails(unauth.collection("invoices").where("userId", "==", ALICE_UID).get());
  await assertFails(unauth.collection("business_settings").doc("default").get());
});

test("Customer profile: self-registration enforces RETAIL tier & blocks privilege escalation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Privilege escalation attempt (trying to self-assign WHOLESALE or creditLimit) fails
  await assertFails(
    aliceDb.collection("customers").doc(ALICE_UID).set({
      userId: ALICE_UID,
      businessName: "Alice Mart",
      ownerName: "Alice",
      mobile: "9876543210",
      customerCategory: "WHOLESALE",
      creditLimit: 50000,
      outstandingBalance: 0,
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid RETAIL registration succeeds
  await assertSucceeds(
    aliceDb.collection("customers").doc(ALICE_UID).set({
      userId: ALICE_UID,
      businessName: "Alice Mart",
      ownerName: "Alice",
      mobile: "9876543210",
      email: "alice@example.com",
      gstin: "27ABCDE1234F1Z5",
      address: "Pune, MH",
      stateCode: "27",
      customerCategory: "RETAIL",
      creditLimit: 0,
      outstandingBalance: 0,
      paymentTermsDays: 0,
      customDiscountPercent: 0,
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Customer can update allowed profile fields
  await assertSucceeds(
    aliceDb.collection("customers").doc(ALICE_UID).update({
      businessName: "Alice Super Mart",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Customer CANNOT self-upgrade category or creditLimit
  await assertFails(
    aliceDb.collection("customers").doc(ALICE_UID).update({
      customerCategory: "DISTRIBUTOR",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user access denied
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("customers").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("customers").get());
});

test("Admin security: verified email admin succeeds; unverified spoof fails", async () => {
  const adminDb = adminContext().firestore();
  const spoofDb = spoofedAdminContext().firestore();
  const now = new Date(Date.now() - 2000);

  const productPayload = {
    name: "Parle-G Gold 100g",
    brand: "Parle",
    category: "Biscuits",
    sku: "PG-100",
    unit: "Packet",
    mrp: 10.0,
    retailPrice: 10.0,
    semiWholesalePrice: 9.5,
    wholesalePrice: 9.0,
    distributorPrice: 8.5,
    specialPrice: 8.2,
    gstPercent: 18.0,
    hsnCode: "1905",
    stockQty: 500,
    lowStockThreshold: 50,
    minOrderQty: 10,
    hasVerifiedPrice: true,
    active: true,
    createdAt: now,
    updatedAt: now,
  };

  // Spoofed unverified email rejected
  await assertFails(spoofDb.collection("products").doc("prod_1").set(productPayload));

  // Real admin succeeds
  await assertSucceeds(adminDb.collection("products").doc("prod_1").set(productPayload));

  // Ghost/shadow field rejected
  await assertFails(
    adminDb.collection("products").doc("prod_2").set({
      ...productPayload,
      id: "prod_2",
    })
  );

  // Product cost is admin-only
  await assertSucceeds(
    adminDb.collection("product_costs").doc("prod_1").set({
      productId: "prod_1",
      purchasePrice: 7.4,
      updatedAt: now,
    })
  );

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("product_costs").doc("prod_1").get());
  await assertSucceeds(aliceDb.collection("products").where("active", "==", true).get());
  await assertFails(aliceDb.collection("products").get());
});

test("Orders & OrderItems: scoped ownership, cross-verification lock, and query alignment", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = adminContext().firestore();
  const now = new Date(Date.now() - 3000);

  // Alice creates order in PENDING_VERIFICATION
  await assertSucceeds(
    aliceDb.collection("orders").doc("ord_1").set({
      orderNumber: "ORD-1001",
      userId: ALICE_UID,
      customerName: "Alice Mart",
      customerCategory: "RETAIL",
      status: "PENDING_VERIFICATION",
      priceVerificationStatus: "AVAILABLE",
      itemCount: 1,
      estimatedSubtotal: 100.0,
      estimatedGst: 18.0,
      estimatedTotal: 118.0,
      verifiedTotal: 0.0,
      hasMissingPrices: false,
      hasCrossVerificationChanges: false,
      deliveryAddress: "Pune",
      notes: "Urgent",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice adds order item
  await assertSucceeds(
    aliceDb.collection("orders").doc("ord_1").collection("items").doc("item_1").set({
      orderId: "ord_1",
      userId: ALICE_UID,
      originalProductId: "prod_1",
      originalProductName: "Parle-G Gold 100g",
      brand: "Parle",
      sku: "PG-100",
      originalQty: 10,
      originalUnit: "Packet",
      verifiedProductId: "prod_1",
      verifiedProductName: "Parle-G Gold 100g",
      verifiedQty: 10,
      verifiedUnit: "Packet",
      verifiedRate: 10.0,
      discountPercent: 0.0,
      gstPercent: 18.0,
      hsnCode: "1905",
      lineSubtotal: 100.0,
      lineGst: 18.0,
      lineTotal: 118.0,
      stockAvailable: 500,
      priceStatus: "AVAILABLE",
      approvedByAdmin: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice cannot approve her own order or item
  await assertFails(
    aliceDb.collection("orders").doc("ord_1").update({
      status: "APPROVED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("orders").doc("ord_1").collection("items").doc("item_1").update({
      approvedByAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Filtered query succeeds, unfiltered query fails for Alice
  await assertSucceeds(aliceDb.collection("orders").where("userId", "==", ALICE_UID).get());
  await assertFails(aliceDb.collection("orders").get());
  await assertFails(bobDb.collection("orders").doc("ord_1").get());

  // Admin can list all orders and approve
  await assertSucceeds(adminDb.collection("orders").get());
  await assertSucceeds(
    adminDb.collection("orders").doc("ord_1").update({
      status: "QUOTATION_SENT",
      priceVerificationStatus: "VERIFIED",
      verifiedTotal: 118.0,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Quotations, Invoices, Payments & Notifications: role isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = adminContext().firestore();
  const now = new Date(Date.now() - 3000);

  // Customer cannot create quotation or invoice
  await assertFails(
    aliceDb.collection("quotations").doc("q_1").set({
      quotationNumber: "QT-1001",
      orderId: "ord_1",
      userId: ALICE_UID,
      customerName: "Alice Mart",
      businessName: "Vijay Wholesale Pune",
      subtotal: 100.0,
      gstTotal: 18.0,
      grandTotal: 118.0,
      status: "SENT_TO_CUSTOMER",
      validUntilMillis: Date.now() + 86400000,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin creates quotation
  await assertSucceeds(
    adminDb.collection("quotations").doc("q_1").set({
      quotationNumber: "QT-1001",
      orderId: "ord_1",
      userId: ALICE_UID,
      customerName: "Alice Mart",
      businessName: "Vijay Wholesale Pune",
      subtotal: 100.0,
      gstTotal: 18.0,
      grandTotal: 118.0,
      status: "SENT_TO_CUSTOMER",
      validUntilMillis: Date.now() + 86400000,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice can accept quotation, cannot change grandTotal
  await assertFails(
    aliceDb.collection("quotations").doc("q_1").update({
      grandTotal: 1.0,
      status: "ACCEPTED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("quotations").doc("q_1").update({
      status: "ACCEPTED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Admin generates GST invoice
  await assertSucceeds(
    adminDb.collection("invoices").doc("inv_1").set({
      invoiceNumber: "INV-2026-001",
      invoiceType: "GST_INVOICE",
      orderId: "ord_1",
      quotationId: "q_1",
      userId: ALICE_UID,
      customerName: "Alice Mart",
      businessName: "Vijay Wholesale Pune",
      interState: false,
      taxableAmount: 100.0,
      cgstAmount: 9.0,
      sgstAmount: 9.0,
      igstAmount: 0.0,
      grandTotal: 118.0,
      paidAmount: 0.0,
      paymentStatus: "UNPAID",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice cannot mark her invoice PAID directly
  await assertFails(
    aliceDb.collection("invoices").doc("inv_1").update({
      paymentStatus: "PAID",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Alice can record a payment submission, Bob cannot
  await assertSucceeds(
    aliceDb.collection("payments").doc("pay_1").set({
      userId: ALICE_UID,
      invoiceId: "inv_1",
      invoiceNumber: "INV-2026-001",
      customerName: "Alice Mart",
      amount: 118.0,
      method: "UPI",
      referenceNumber: "UPI123456",
      status: "RECORDED",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bobDb.collection("payments").doc("pay_1").get());

  // Notifications subcollection under users/{uid}/notifications
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_1").set({
      title: "Quotation Sent",
      message: "QT-1001 is ready for your review.",
      type: "QUOTATION_RECEIVED",
      referenceId: "q_1",
      read: false,
      createdAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("notifications").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("notifications").get());
});
