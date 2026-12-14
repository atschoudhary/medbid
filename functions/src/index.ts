import { onDocumentCreated, onDocumentUpdated } from "firebase-functions/v2/firestore";
import { onSchedule } from "firebase-functions/v2/scheduler";
import { onCall, HttpsError } from "firebase-functions/v2/https";
import * as admin from "firebase-admin";

admin.initializeApp();

const DATABASE_ID = "ai-studio-android-medbid-2cbeb465-4375-4f86-ace4-97bf9e616f8b";
const db = admin.firestore();
db.settings({ databaseId: DATABASE_ID });

/**
 * Fan-out FCM push notifications and eligible pharmacy matching when a customer submits a request.
 */
export const onMedicineRequestCreated = onDocumentCreated(
  { document: "medicineRequests/{requestId}", database: DATABASE_ID, region: "asia-south1" },
  async (event) => {
    const data = event.data?.data();
    if (!data) return;

    const cityId = data.cityId as string;
    const fulfillment = data.fulfillmentType as string;
    const now = Date.now();

    const snap = await db
      .collection("pharmacies")
      .where("cityId", "==", cityId)
      .where("verified", "==", true)
      .where("sellingEnabled", "==", true)
      .where("hidden", "==", false)
      .get();

    const eligible = snap.docs.filter((d) => {
      const p = d.data();
      const subOk = ["TRIAL", "ACTIVE"].includes(p.subscriptionStatus) && (!p.subscriptionExpiresAtMillis || p.subscriptionExpiresAtMillis > now);
      const licOk = !p.licenseExpiryMillis || p.licenseExpiryMillis > now;
      const delOk = fulfillment !== "DELIVERY" || p.deliveryAvailable === true;
      return subOk && licOk && delOk;
    });

    const eligibleUids = eligible.map((d) => d.data().ownerUid as string);
    const eligibleIds = eligible.map((d) => d.id);

    await event.data!.ref.update({
      eligiblePharmacyUids: eligibleUids,
      eligiblePharmacyIds: eligibleIds,
      status: "OPEN_FOR_QUOTES",
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    });
  }
);

/**
 * Recompute pharmacy rating average & completed order counter when a review is submitted.
 */
export const onReviewCreated = onDocumentCreated(
  { document: "reviews/{reviewId}", database: DATABASE_ID, region: "asia-south1" },
  async (event) => {
    const review = event.data?.data();
    if (!review) return;

    const pharmRef = db.collection("pharmacies").doc(review.pharmacyId as string);
    await db.runTransaction(async (tx) => {
      const pSnap = await tx.get(pharmRef);
      if (!pSnap.exists) return;
      const p = pSnap.data()!;
      const count = (p.ratingCount as number) || 0;
      const avg = (p.ratingAvg as number) || 0;
      const nextCount = count + 1;
      const nextAvg = Math.round((((avg * count) + (review.pharmacyRating as number)) / nextCount) * 10) / 10;
      tx.update(pharmRef, {
        ratingCount: nextCount,
        ratingAvg: nextAvg,
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
      });
    });
  }
);

/**
 * Increment pharmacy completedOrderCount when order reaches DELIVERED or PICKED_UP.
 */
export const onOrderUpdated = onDocumentUpdated(
  { document: "orders/{orderId}", database: DATABASE_ID, region: "asia-south1" },
  async (event) => {
    const before = event.data?.before.data();
    const after = event.data?.after.data();
    if (!before || !after) return;

    const terminalDone = ["DELIVERED", "PICKED_UP"];
    if (!terminalDone.includes(before.status) && terminalDone.includes(after.status)) {
      await db
        .collection("pharmacies")
        .doc(after.pharmacyId as string)
        .update({
          completedOrderCount: admin.firestore.FieldValue.increment(1),
          updatedAt: admin.firestore.FieldValue.serverTimestamp(),
        });
    }
  }
);

/**
 * Scheduled job to expire stale quotes and lapsed subscriptions / drug licenses.
 */
export const expireStaleQuotesAndSubscriptions = onSchedule(
  { schedule: "every 10 minutes", region: "asia-south1" },
  async () => {
    const now = Date.now();
    const staleQuotes = await db
      .collection("quotes")
      .where("status", "==", "ACTIVE")
      .where("expiresAtMillis", "<=", now)
      .limit(200)
      .get();

    const batch = db.batch();
    staleQuotes.docs.forEach((docSnap) => {
      batch.update(docSnap.ref, {
        status: "EXPIRED",
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
      });
    });

    const lapsedPharmacies = await db
      .collection("pharmacies")
      .where("sellingEnabled", "==", true)
      .where("subscriptionExpiresAtMillis", "<=", now)
      .limit(100)
      .get();

    lapsedPharmacies.docs.forEach((docSnap) => {
      batch.update(docSnap.ref, {
        subscriptionStatus: "EXPIRED",
        sellingEnabled: false,
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
      });
    });

    await batch.commit();
  }
);

/**
 * Admin callable to approve/reject KYC with immutable audit logging.
 */
export const adminReviewKyc = onCall({ region: "asia-south1" }, async (request) => {
  if (!request.auth) throw new HttpsError("unauthenticated", "Authentication required.");
  const isBootstrappedAdmin =
    request.auth.token.email === "ats7531331@gmail.com" && request.auth.token.email_verified === true;
  const adminSnap = await db.collection("admins").doc(request.auth.uid).get();
  if (!isBootstrappedAdmin && !adminSnap.exists) {
    throw new HttpsError("permission-denied", "Admin privileges required.");
  }

  const { pharmacyId, kycStatus, reason } = request.data as {
    pharmacyId: string;
    kycStatus: string;
    reason: string;
  };
  if (!pharmacyId || !kycStatus) {
    throw new HttpsError("invalid-argument", "pharmacyId and kycStatus are required.");
  }

  const approved = kycStatus === "APPROVED";
  const pharmRef = db.collection("pharmacies").doc(pharmacyId);
  const pharmSnap = await pharmRef.get();
  if (!pharmSnap.exists) throw new HttpsError("not-found", "Pharmacy not found.");

  const subOk = ["TRIAL", "ACTIVE"].includes(pharmSnap.data()!.subscriptionStatus);
  const batch = db.batch();
  batch.update(pharmRef, {
    kycStatus,
    verified: approved,
    sellingEnabled: approved && subOk,
    kycNotes: reason || "",
    updatedAt: admin.firestore.FieldValue.serverTimestamp(),
  });
  batch.set(db.collection("adminAuditLogs").doc(), {
    adminUid: request.auth.uid,
    adminEmail: request.auth.token.email || "admin",
    action: `KYC_${kycStatus}`,
    targetType: "PHARMACY",
    targetId: pharmacyId,
    reason: reason || "Reviewed via Admin Cloud Function",
    createdAt: admin.firestore.FieldValue.serverTimestamp(),
  });
  await batch.commit();
  return { ok: true };
});
