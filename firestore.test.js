const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');

let testing;
try {
  testing = require('@firebase/rules-unit-testing');
} catch {
  testing = require('/usr/local/lib/node_modules/@firebase/rules-unit-testing');
}

const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds
} = testing;

const {
  doc,
  getDoc,
  setDoc,
  updateDoc,
  writeBatch,
  serverTimestamp
} = require('/usr/local/lib/node_modules/@firebase/rules-unit-testing/node_modules/firebase/firestore');

const PROJECT_ID = 'demo-no-project';
let testEnv;

test.before(async () => {
  const rules = fs.readFileSync(path.resolve(__dirname, 'firestore.rules'), 'utf8');
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: '127.0.0.1',
      port: 8085
    }
  });
});

test.after(async () => {
  if (testEnv) await testEnv.cleanup();
});

test.beforeEach(async () => {
  await testEnv.clearFirestore();
});

async function seedPharmacy(adminCtx, {
  id,
  ownerUid,
  kycStatus = 'APPROVED',
  verified = true,
  sellingEnabled = true,
  subscriptionStatus = 'TRIAL',
  hidden = false
}) {
  await setDoc(doc(adminCtx.firestore(), 'pharmacies', id), {
    ownerUid,
    storeName: `Store ${id}`,
    storeAddress: 'Main Blvd Gulberg, Lahore',
    cityId: 'lahore',
    cityName: 'Lahore',
    area: 'Gulberg',
    latitude: 31.5204,
    longitude: 74.3587,
    phone: '+923001112233',
    email: `${ownerUid}@example.com`,
    licenseNumber: 'LIC-001',
    licenseExpiryMillis: Date.now() + 86400000 * 180,
    kycStatus,
    subscriptionStatus,
    subscriptionPlan: 'BASIC',
    subscriptionPricePkr: 500,
    subscriptionExpiresAtMillis: Date.now() + 86400000 * 30,
    sellingEnabled,
    verified,
    hidden,
    deliveryAvailable: true,
    deliveryRadiusKm: 10,
    deliveryFeePkr: 100,
    minimumOrderPkr: 0,
    operatingHours: '09:00 AM - 11:00 PM',
    ratingAvg: 4.8,
    ratingCount: 10,
    completedOrderCount: 25,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp()
  });
}

test('unauthenticated users are denied reads and writes', async () => {
  const unauth = testEnv.unauthenticatedContext();
  await assertFails(getDoc(doc(unauth.firestore(), 'users', 'u1')));
  await assertFails(getDoc(doc(unauth.firestore(), 'cities', 'lahore')));
  await assertFails(
    setDoc(doc(unauth.firestore(), 'medicineRequests', 'req1'), { requestCode: 'REQ-1' })
  );
});

test('user profile isolation and role immutability enforced', async () => {
  const cust1 = testEnv.authenticatedContext('cust1', { email: 'c1@example.com', email_verified: true });
  const cust2 = testEnv.authenticatedContext('cust2', { email: 'c2@example.com', email_verified: true });

  await assertSucceeds(
    setDoc(doc(cust1.firestore(), 'users', 'cust1'), {
      userId: 'cust1',
      role: 'CUSTOMER',
      fullName: 'Ali Khan',
      phone: '+923001234567',
      email: 'c1@example.com',
      cityId: 'lahore',
      cityName: 'Lahore',
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    })
  );

  // Cross-user read denied
  await assertFails(getDoc(doc(cust2.firestore(), 'users', 'cust1')));

  // Escalating own role to ADMIN denied
  await assertFails(
    updateDoc(doc(cust1.firestore(), 'users', 'cust1'), {
      role: 'ADMIN',
      updatedAt: serverTimestamp()
    })
  );

  // Creating own profile directly as ADMIN denied for non-admin
  await assertFails(
    setDoc(doc(cust2.firestore(), 'users', 'cust2'), {
      userId: 'cust2',
      role: 'ADMIN',
      fullName: 'Fake Admin',
      phone: '+923001234568',
      email: 'c2@example.com',
      cityId: 'lahore',
      cityName: 'Lahore',
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    })
  );
});

test('pharmacy atomic KYC + trial registration succeeds, self-approval blocked', async () => {
  const pharmUser = testEnv.authenticatedContext('pharmOwner1', { email: 'p1@example.com', email_verified: true });
  const db = pharmUser.firestore();

  const batch = writeBatch(db);
  batch.set(doc(db, 'pharmacies', 'pharmOwner1'), {
    ownerUid: 'pharmOwner1',
    storeName: 'Sehat Medicos',
    storeAddress: 'Model Town Link Road',
    cityId: 'lahore',
    cityName: 'Lahore',
    area: 'Model Town',
    latitude: 31.48,
    longitude: 74.32,
    phone: '+923009998877',
    email: 'p1@example.com',
    licenseNumber: 'PB-1234',
    licenseExpiryMillis: Date.now() + 86400000 * 365,
    kycStatus: 'SUBMITTED',
    subscriptionStatus: 'TRIAL',
    subscriptionPlan: 'BASIC',
    subscriptionPricePkr: 500,
    subscriptionExpiresAtMillis: Date.now() + 86400000 * 30,
    sellingEnabled: false,
    verified: false,
    hidden: false,
    deliveryAvailable: true,
    deliveryRadiusKm: 10,
    deliveryFeePkr: 100,
    minimumOrderPkr: 0,
    operatingHours: '09:00 AM - 11:00 PM',
    ratingAvg: 0,
    ratingCount: 0,
    completedOrderCount: 0,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp()
  });
  batch.set(doc(db, 'pharmacyKyc', 'pharmOwner1'), {
    pharmacyId: 'pharmOwner1',
    ownerUid: 'pharmOwner1',
    province: 'Punjab',
    ownerName: 'Usman Tariq',
    ownerCnic: '35202-1234567-1',
    ownerPhone: '+923009998877',
    ownerEmail: 'p1@example.com',
    ownerAddress: 'Model Town Lahore',
    licenseNumber: 'PB-1234',
    licenseType: 'Form-6',
    licenseAuthority: 'Punjab Drug Control',
    licenseIssueDate: '2024-01-01',
    licenseExpiryDate: '2027-01-01',
    qualifiedPersonName: 'Dr. Sara',
    qualifiedPersonReg: 'A-9921',
    kycStatus: 'SUBMITTED',
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp()
  });
  await assertSucceeds(batch.commit());

  // Pharmacy CANNOT self-approve KYC or enable selling
  await assertFails(
    updateDoc(doc(db, 'pharmacies', 'pharmOwner1'), {
      kycStatus: 'APPROVED',
      verified: true,
      sellingEnabled: true,
      updatedAt: serverTimestamp()
    })
  );
});

test('competitor quote isolation, prescription privacy, and verified-only bidding enforced', async () => {
  await testEnv.withSecurityRulesDisabled(async (adminCtx) => {
    await seedPharmacy(adminCtx, { id: 'p1', ownerUid: 'owner1' });
    await seedPharmacy(adminCtx, { id: 'p2', ownerUid: 'owner2' });
    await seedPharmacy(adminCtx, {
      id: 'p_unapproved',
      ownerUid: 'owner3',
      kycStatus: 'SUBMITTED',
      verified: false,
      sellingEnabled: false
    });
    await seedPharmacy(adminCtx, {
      id: 'p_expired',
      ownerUid: 'owner4',
      subscriptionStatus: 'EXPIRED',
      sellingEnabled: false
    });
  });

  const cust = testEnv.authenticatedContext('cust1');
  const owner1 = testEnv.authenticatedContext('owner1');
  const owner2 = testEnv.authenticatedContext('owner2');
  const owner3 = testEnv.authenticatedContext('owner3');
  const owner4 = testEnv.authenticatedContext('owner4');
  const rider = testEnv.authenticatedContext('rider1');

  // Customer creates medicine request + private prescription in batch
  const reqBatch = writeBatch(cust.firestore());
  reqBatch.set(doc(cust.firestore(), 'medicineRequests', 'req1'), {
    requestCode: 'REQ-1001',
    customerUid: 'cust1',
    customerArea: 'Gulberg',
    cityId: 'lahore',
    cityName: 'Lahore',
    fulfillmentType: 'DELIVERY',
    deliveryLat: 31.5204,
    deliveryLng: 74.3587,
    hasPrescription: true,
    items: [{ itemId: 'i1', medicineName: 'Panadol', quantity: 2, unit: 'strip' }],
    eligiblePharmacyUids: ['owner1', 'owner2'],
    eligiblePharmacyIds: ['p1', 'p2'],
    quoteCount: 0,
    status: 'OPEN_FOR_QUOTES',
    expiresAtMillis: Date.now() + 7200000,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp()
  });
  reqBatch.set(doc(cust.firestore(), 'medicineRequests', 'req1', 'prescriptions', 'main'), {
    requestId: 'req1',
    customerUid: 'cust1',
    eligiblePharmacyUids: ['owner1', 'owner2'],
    fileName: 'rx.jpg',
    mimeType: 'image/jpeg',
    sizeBytes: 20480,
    storagePath: 'prescriptions/req1/cust1/rx.jpg',
    createdAt: serverTimestamp()
  });
  await assertSucceeds(reqBatch.commit());

  // Matched pharmacy can read prescription; non-matched & rider CANNOT
  await assertSucceeds(getDoc(doc(owner1.firestore(), 'medicineRequests', 'req1', 'prescriptions', 'main')));
  await assertFails(getDoc(doc(owner3.firestore(), 'medicineRequests', 'req1', 'prescriptions', 'main')));
  await assertFails(getDoc(doc(rider.firestore(), 'medicineRequests', 'req1', 'prescriptions', 'main')));

  // Verified active pharmacy owner1 submits quote
  await assertSucceeds(
    setDoc(doc(owner1.firestore(), 'quotes', 'q1'), {
      requestId: 'req1',
      customerUid: 'cust1',
      pharmacyId: 'p1',
      pharmacyOwnerUid: 'owner1',
      pharmacyName: 'Store p1',
      pharmacyVerified: true,
      pharmacyRating: 4.8,
      pharmacyCompletedOrders: 25,
      pharmacyDistanceKm: 1.4,
      cityId: 'lahore',
      fulfillmentType: 'DELIVERY',
      items: [],
      medicineSubtotalPkr: 200,
      deliveryFeePkr: 100,
      platformFeePkr: 0,
      grandTotalPkr: 300,
      etaMinutes: 30,
      availabilitySummary: '1/1 full',
      status: 'ACTIVE',
      expiresAtMillis: Date.now() + 1800000,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    })
  );

  // Competitor owner2 CANNOT read owner1's quote
  await assertFails(getDoc(doc(owner2.firestore(), 'quotes', 'q1')));
  // Customer CAN read owner1's quote
  await assertSucceeds(getDoc(doc(cust.firestore(), 'quotes', 'q1')));

  // Unapproved pharmacy owner3 and expired subscription pharmacy owner4 CANNOT submit quotes
  await assertFails(
    setDoc(doc(owner3.firestore(), 'quotes', 'q_bad1'), {
      requestId: 'req1',
      customerUid: 'cust1',
      pharmacyId: 'p_unapproved',
      pharmacyOwnerUid: 'owner3',
      pharmacyName: 'Store bad',
      pharmacyVerified: false,
      pharmacyRating: 0,
      pharmacyCompletedOrders: 0,
      pharmacyDistanceKm: 2,
      cityId: 'lahore',
      fulfillmentType: 'DELIVERY',
      items: [],
      medicineSubtotalPkr: 200,
      deliveryFeePkr: 100,
      platformFeePkr: 0,
      grandTotalPkr: 300,
      etaMinutes: 30,
      availabilitySummary: '1/1 full',
      status: 'ACTIVE',
      expiresAtMillis: Date.now() + 1800000,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    })
  );
  await assertFails(
    setDoc(doc(owner4.firestore(), 'quotes', 'q_bad2'), {
      requestId: 'req1',
      customerUid: 'cust1',
      pharmacyId: 'p_expired',
      pharmacyOwnerUid: 'owner4',
      pharmacyName: 'Store exp',
      pharmacyVerified: true,
      pharmacyRating: 4.5,
      pharmacyCompletedOrders: 10,
      pharmacyDistanceKm: 2,
      cityId: 'lahore',
      fulfillmentType: 'DELIVERY',
      items: [],
      medicineSubtotalPkr: 200,
      deliveryFeePkr: 100,
      platformFeePkr: 0,
      grandTotalPkr: 300,
      etaMinutes: 30,
      availabilitySummary: '1/1 full',
      status: 'ACTIVE',
      expiresAtMillis: Date.now() + 1800000,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    })
  );
});

test('admin bootstrap email controls KYC approval and immutable audit logs', async () => {
  await testEnv.withSecurityRulesDisabled(async (adminCtx) => {
    await seedPharmacy(adminCtx, {
      id: 'p_pending',
      ownerUid: 'owner9',
      kycStatus: 'SUBMITTED',
      verified: false,
      sellingEnabled: false
    });
  });

  const admin = testEnv.authenticatedContext('adminUid', {
    email: 'ats7531331@gmail.com',
    email_verified: true
  });

  await assertSucceeds(
    updateDoc(doc(admin.firestore(), 'pharmacies', 'p_pending'), {
      kycStatus: 'APPROVED',
      verified: true,
      sellingEnabled: true,
      updatedAt: serverTimestamp()
    })
  );

  await assertSucceeds(
    setDoc(doc(admin.firestore(), 'adminAuditLogs', 'log1'), {
      adminUid: 'adminUid',
      adminEmail: 'ats7531331@gmail.com',
      action: 'KYC_APPROVED',
      targetType: 'PHARMACY',
      targetId: 'p_pending',
      reason: 'Verified documents',
      createdAt: serverTimestamp()
    })
  );

  // Audit logs are strictly immutable
  await assertFails(
    updateDoc(doc(admin.firestore(), 'adminAuditLogs', 'log1'), { reason: 'tampered' })
  );
});

test('quote acceptance creates order atomically and blocks duplicate reviews', async () => {
  await testEnv.withSecurityRulesDisabled(async (adminCtx) => {
    await seedPharmacy(adminCtx, { id: 'p1', ownerUid: 'owner1' });
    await setDoc(doc(adminCtx.firestore(), 'medicineRequests', 'req1'), {
      requestCode: 'REQ-2001',
      customerUid: 'cust1',
      customerArea: 'DHA',
      cityId: 'lahore',
      cityName: 'Lahore',
      fulfillmentType: 'DELIVERY',
      deliveryLat: 31.47,
      deliveryLng: 74.38,
      hasPrescription: false,
      items: [],
      eligiblePharmacyUids: ['owner1'],
      eligiblePharmacyIds: ['p1'],
      quoteCount: 1,
      status: 'OPEN_FOR_QUOTES',
      expiresAtMillis: Date.now() + 3600000,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    });
    await setDoc(doc(adminCtx.firestore(), 'quotes', 'q1'), {
      requestId: 'req1',
      customerUid: 'cust1',
      pharmacyId: 'p1',
      pharmacyOwnerUid: 'owner1',
      pharmacyName: 'Store p1',
      pharmacyVerified: true,
      pharmacyRating: 4.9,
      pharmacyCompletedOrders: 50,
      pharmacyDistanceKm: 2.0,
      cityId: 'lahore',
      fulfillmentType: 'DELIVERY',
      items: [],
      medicineSubtotalPkr: 500,
      deliveryFeePkr: 100,
      platformFeePkr: 0,
      grandTotalPkr: 600,
      etaMinutes: 25,
      availabilitySummary: '1/1 full',
      status: 'ACTIVE',
      expiresAtMillis: Date.now() + 1800000,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    });
  });

  const cust = testEnv.authenticatedContext('cust1');
  const owner1 = testEnv.authenticatedContext('owner1');
  const batch = writeBatch(cust.firestore());

  batch.update(doc(cust.firestore(), 'quotes', 'q1'), {
    status: 'ACCEPTED',
    updatedAt: serverTimestamp()
  });
  batch.update(doc(cust.firestore(), 'medicineRequests', 'req1'), {
    status: 'ORDER_CREATED',
    selectedQuoteId: 'q1',
    updatedAt: serverTimestamp()
  });
  batch.set(doc(cust.firestore(), 'orders', 'ord1'), {
    orderNumber: 'ORD-5001',
    requestId: 'req1',
    quoteId: 'q1',
    customerUid: 'cust1',
    customerName: 'Bilal Ahmed',
    customerPhone: '+923001234567',
    deliveryAddress: 'House 12 DHA Phase 5',
    deliveryArea: 'DHA',
    deliveryLat: 31.47,
    deliveryLng: 74.38,
    cityId: 'lahore',
    cityName: 'Lahore',
    pharmacyId: 'p1',
    pharmacyOwnerUid: 'owner1',
    pharmacyName: 'Store p1',
    pharmacyAddress: 'Gulberg Lahore',
    pharmacyPhone: '+923001112233',
    pharmacyLat: 31.52,
    pharmacyLng: 74.35,
    pharmacyHours: '09:00 AM - 11:00 PM',
    fulfillmentType: 'DELIVERY',
    paymentMethod: 'CASH_ON_DELIVERY',
    paymentStatus: 'PENDING',
    status: 'PENDING_PHARMACY_CONFIRMATION',
    items: [],
    medicineSubtotalPkr: 500,
    deliveryFeePkr: 100,
    platformFeePkr: 0,
    grandTotalPkr: 600,
    reviewed: false,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp()
  });
  await assertSucceeds(batch.commit());

  // Pharmacy completes delivery
  await assertSucceeds(
    updateDoc(doc(owner1.firestore(), 'orders', 'ord1'), {
      status: 'DELIVERED',
      paymentStatus: 'PAID',
      updatedAt: serverTimestamp()
    })
  );

  // Review keyed by orderId succeeds once
  await assertSucceeds(
    setDoc(doc(cust.firestore(), 'reviews', 'ord1'), {
      orderId: 'ord1',
      customerUid: 'cust1',
      customerName: 'Bilal Ahmed',
      pharmacyId: 'p1',
      pharmacyRating: 5,
      deliveryRating: 5,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    })
  );

  // Duplicate/overwrite review by customer denied
  await assertFails(
    updateDoc(doc(cust.firestore(), 'reviews', 'ord1'), {
      pharmacyRating: 1,
      updatedAt: serverTimestamp()
    })
  );
});

test('shared cities allow signed-in custom active city creation, restrict updates to admin', async () => {
  const cust = testEnv.authenticatedContext('cust_city', { email: 'cust@example.com', email_verified: true });
  const pharm = testEnv.authenticatedContext('pharm_city', { email: 'pharm@example.com', email_verified: true });
  const admin = testEnv.authenticatedContext('adminUid', {
    email: 'ats7531331@gmail.com',
    email_verified: true
  });

  // Customer or pharmacy can create a new active custom city
  await assertSucceeds(
    setDoc(doc(cust.firestore(), 'cities', 'sialkot'), {
      name: 'Sialkot',
      province: 'Punjab',
      active: true,
      supported: true,
      latitude: 32.4945,
      longitude: 74.5229,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    })
  );

  // Pharmacy can read the shared city
  await assertSucceeds(getDoc(doc(pharm.firestore(), 'cities', 'sialkot')));

  // Non-admin CANNOT create an inactive city or update an existing city
  await assertFails(
    setDoc(doc(pharm.firestore(), 'cities', 'disabled_city'), {
      name: 'Disabled City',
      province: 'Punjab',
      active: false,
      supported: false,
      latitude: 31.0,
      longitude: 74.0,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    })
  );
  await assertFails(
    updateDoc(doc(pharm.firestore(), 'cities', 'sialkot'), {
      active: false,
      updatedAt: serverTimestamp()
    })
  );

  // Admin CAN update/deactivate city
  await assertSucceeds(
    updateDoc(doc(admin.firestore(), 'cities', 'sialkot'), {
      active: false,
      updatedAt: serverTimestamp()
    })
  );
});
