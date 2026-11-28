const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "shopkeeper_alice";
const BOB_UID = "shopkeeper_bob";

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

test("Unauthenticated access is denied across all shop collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/products`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/customers`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/bills`).get());
  await assertFails(
    unauthDb.collection(`users/${ALICE_UID}/products`).doc("prod_1").set({
      userId: ALICE_UID,
      name: "Basmati Rice",
      barcode: "8901234567890",
      categoryId: "cat_1",
      categoryName: "Grains",
      purchasePrice: 60,
      sellingPrice: 70,
      stockQty: 50,
      lowStockThreshold: 10,
      unit: "kg",
      imageUri: "",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Cross-user isolation blocks Bob from reading or writing Alice's shop", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/societies`).doc("soc_1").set({
      userId: ALICE_UID,
      name: "Shreeji Residency",
      area: "Satellite",
      wings: "A, B",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(bobDb.collection(`users/${ALICE_UID}/societies`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/societies`).doc("soc_1").get());
  await assertFails(
    bobDb.collection(`users/${ALICE_UID}/societies`).doc("soc_1").update({
      name: "Hijacked Society",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.collection(`users/${ALICE_UID}/societies`).doc("soc_1").delete());
});

test("ShopSettings create, update, and shadow-field rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/settings`).doc("shop").set({
      userId: ALICE_UID,
      shopName: "Patel Kirana Store",
      shopAddress: "Shop 4, Shreeji Complex",
      shopPhone: "9876543210",
      shopLogoUri: "",
      gstEnabled: true,
      defaultGstPercent: 5,
      invoicePrefix: "SKM",
      invoiceFormat: "STANDARD",
      currencySymbol: "₹",
      defaultLanguage: "English",
      supportPhonePrimary: "9876543210",
      supportPhoneSecondary: "",
      supportEmail: "help@patelkirana.in",
      allowNegativeStock: false,
      nextBillSeq: 1,
      nextReceiptSeq: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/settings`).doc("shop").update({
      shopName: "Shreeji Super Kirana",
      nextBillSeq: 2,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/settings`).doc("shop").update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Product, Customer, Bill, BillItem, Payment, InventoryTransaction lifecycle & immutability", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  // Reject @DocumentId 'id' leak in payload
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/products`).doc("prod_bad").set({
      id: "prod_bad",
      userId: ALICE_UID,
      name: "Bad Item",
      barcode: "",
      categoryId: "",
      categoryName: "General",
      purchasePrice: 10,
      sellingPrice: 15,
      stockQty: 5,
      lowStockThreshold: 2,
      unit: "pcs",
      imageUri: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid Product create & stock update
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/products`).doc("prod_1").set({
      userId: ALICE_UID,
      name: "Rice 5kg",
      barcode: "8901234567890",
      categoryId: "cat_grains",
      categoryName: "Grains",
      purchasePrice: 300,
      sellingPrice: 350,
      stockQty: 20,
      lowStockThreshold: 5,
      unit: "bag",
      imageUri: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/products`).doc("prod_1").update({
      stockQty: 18,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Valid Customer create & financial summary update
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/customers`).doc("cust_1").set({
      userId: ALICE_UID,
      customerType: "SOCIETY",
      name: "Rahul Patel",
      phone: "9898989898",
      societyId: "soc_1",
      societyName: "Shreeji Residency",
      buildingName: "A",
      roomNumber: "102",
      customerCode: "SOC-102",
      totalPurchases: 0,
      totalPaid: 0,
      pendingUdhaar: 0,
      billCount: 0,
      lastPurchaseMillis: 0,
      lastPaymentMillis: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/customers`).doc("cust_1").update({
      totalPurchases: 500,
      totalPaid: 200,
      pendingUdhaar: 300,
      billCount: 1,
      lastPurchaseMillis: Date.now(),
      lastPaymentMillis: Date.now(),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Valid Partial Bill -> Settled to PAID -> Terminal lock blocks further updates
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/bills`).doc("bill_1").set({
      userId: ALICE_UID,
      billNumber: "SKM-0001",
      customerId: "cust_1",
      customerName: "Rahul Patel",
      customerType: "SOCIETY",
      customerPhone: "9898989898",
      societyId: "soc_1",
      societyName: "Shreeji Residency",
      buildingName: "A",
      roomNumber: "102",
      itemCount: 2,
      subtotal: 500,
      discountAmount: 0,
      gstPercent: 0,
      gstAmount: 0,
      grandTotal: 500,
      paidAmount: 200,
      pendingAmount: 300,
      paymentMethod: "UPI",
      paymentStatus: "PARTIAL",
      billDateMillis: Date.now(),
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/bills`).doc("bill_1").update({
      paidAmount: 500,
      pendingAmount: 0,
      paymentStatus: "PAID",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Terminal state lock: cannot edit a PAID bill
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/bills`).doc("bill_1").update({
      paidAmount: 100,
      pendingAmount: 400,
      paymentStatus: "PARTIAL",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Ledger audit entries (BillItem, Payment, InventoryTransaction) allow create, forbid update/delete
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/billItems`).doc("bi_1").set({
      userId: ALICE_UID,
      billId: "bill_1",
      billNumber: "SKM-0001",
      customerId: "cust_1",
      productId: "prod_1",
      productName: "Rice 5kg",
      unit: "bag",
      quantity: 1,
      unitPrice: 350,
      lineTotal: 350,
      billDateMillis: Date.now(),
      createdAt: now,
    })
  );
  await assertFails(aliceDb.collection(`users/${ALICE_UID}/billItems`).doc("bi_1").delete());

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/payments`).doc("pay_1").set({
      userId: ALICE_UID,
      receiptNumber: "RCP-0001",
      customerId: "cust_1",
      customerName: "Rahul Patel",
      societyName: "Shreeji Residency",
      roomNumber: "102",
      billId: "bill_1",
      billNumber: "SKM-0001",
      amount: 300,
      paymentMethod: "CASH",
      paymentType: "UDHAAR_SETTLEMENT",
      note: "Paid remaining udhaar",
      paidAtMillis: Date.now(),
      createdAt: now,
    })
  );
  await assertFails(aliceDb.collection(`users/${ALICE_UID}/payments`).doc("pay_1").update({ amount: 1 }));

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/inventoryTransactions`).doc("tx_1").set({
      userId: ALICE_UID,
      productId: "prod_1",
      productName: "Rice 5kg",
      barcode: "8901234567890",
      changeType: "SALE",
      quantityDelta: -1,
      stockBefore: 20,
      stockAfter: 19,
      referenceId: "bill_1",
      note: "Sold on SKM-0001",
      createdAt: now,
    })
  );
  await assertFails(aliceDb.collection(`users/${ALICE_UID}/inventoryTransactions`).doc("tx_1").delete());
});
