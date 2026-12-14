package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.config.AppConfig
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.FulfillmentType
import com.example.data.model.MarketplaceRules
import com.example.data.model.MedicineRequest
import com.example.data.model.Order
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.Pharmacy
import com.example.data.model.Quote
import com.example.data.model.QuoteItem
import com.example.data.model.QuoteStatus
import com.example.data.model.RequestPrescription
import com.example.data.model.RequestStatus
import com.example.data.model.RequestedMedicineItem
import com.example.data.model.UserProfile
import com.example.util.ValidatedAttachment
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class RequestAndQuoteRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Please sign in with Google first.")

    fun observeCustomerRequests(customerUid: String): Flow<List<MedicineRequest>> =
        db.collection("medicineRequests")
            .whereEqualTo("customerUid", customerUid)
            .snapshots()
            .map { snap ->
                snap.toObjects(MedicineRequest::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                unwrapAndLog(error, OperationType.LIST, "medicineRequests", customerUid)
                throw error
            }

    fun observeMatchedPharmacyRequests(pharmacyOwnerUid: String): Flow<List<MedicineRequest>> =
        db.collection("medicineRequests")
            .whereArrayContains("eligiblePharmacyUids", pharmacyOwnerUid)
            .snapshots()
            .map { snap ->
                snap.toObjects(MedicineRequest::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                unwrapAndLog(error, OperationType.LIST, "medicineRequests", pharmacyOwnerUid)
                throw error
            }

    fun observeRequestById(requestId: String): Flow<MedicineRequest?> =
        db.collection("medicineRequests").document(requestId)
            .snapshots()
            .map { it.toObject(MedicineRequest::class.java, ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                unwrapAndLog(error, OperationType.GET, "medicineRequests/$requestId", auth.currentUser?.uid)
                throw error
            }

    fun observeRequestPrescription(requestId: String): Flow<RequestPrescription?> =
        db.collection("medicineRequests").document(requestId)
            .collection("prescriptions").document("main")
            .snapshots()
            .map { it.toObject(RequestPrescription::class.java, ServerTimestampBehavior.ESTIMATE) }
            .catch { _ -> emit(null) }

    suspend fun createMedicineRequest(
        customerArea: String,
        cityId: String,
        cityName: String,
        fulfillmentType: FulfillmentType,
        deliveryLat: Double,
        deliveryLng: Double,
        preferredTime: String?,
        notes: String?,
        items: List<RequestedMedicineItem>,
        prescription: ValidatedAttachment?
    ): Result<String> {
        val path = "medicineRequests"
        return try {
            val uid = requireUserId()
            require(items.isNotEmpty() || prescription != null) {
                "Add at least one medicine or upload a prescription."
            }
            val now = System.currentTimeMillis()
            val candidatePharmacies = db.collection("pharmacies")
                .whereEqualTo("cityId", cityId)
                .whereEqualTo("verified", true)
                .whereEqualTo("sellingEnabled", true)
                .whereEqualTo("hidden", false)
                .get()
                .await()
                .toObjects(Pharmacy::class.java)
                .filter { MarketplaceRules.isPharmacyEligibleForMatching(it, cityId, fulfillmentType, now) }
                .take(50)

            val eligibleUids = candidatePharmacies.map { it.ownerUid }.distinct()
            val eligibleIds = candidatePharmacies.map { it.id }.distinct()

            val requestRef = db.collection("medicineRequests").document()
            val requestCode = "REQ-${Random.nextInt(1000, 9999)}"
            val expiresAtMillis = now + 2 * 60 * 60 * 1000L

            val itemMaps = items.take(20).map { item ->
                mapOf(
                    "itemId" to item.itemId.ifBlank { java.util.UUID.randomUUID().toString().take(8) },
                    "medicineName" to item.medicineName.trim(),
                    "strength" to item.strength.trim(),
                    "dosageForm" to item.dosageForm,
                    "quantity" to item.quantity.coerceAtLeast(1L),
                    "unit" to item.unit,
                    "notes" to item.notes.trim()
                )
            }

            val requestPayload = mutableMapOf<String, Any>(
                "requestCode" to requestCode,
                "customerUid" to uid,
                "customerArea" to customerArea.trim().ifBlank { cityName },
                "cityId" to cityId,
                "cityName" to cityName,
                "fulfillmentType" to fulfillmentType.name,
                "deliveryLat" to deliveryLat,
                "deliveryLng" to deliveryLng,
                "hasPrescription" to (prescription != null),
                "items" to itemMaps,
                "eligiblePharmacyUids" to eligibleUids,
                "eligiblePharmacyIds" to eligibleIds,
                "quoteCount" to 0L,
                "status" to RequestStatus.OPEN_FOR_QUOTES.name,
                "expiresAtMillis" to expiresAtMillis,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!preferredTime.isNullOrBlank()) requestPayload["preferredTime"] = preferredTime.trim()
            if (!notes.isNullOrBlank()) requestPayload["notes"] = notes.trim()
            if (prescription != null) {
                requestPayload["prescriptionFileName"] = prescription.fileName
                requestPayload["prescriptionMimeType"] = prescription.mimeType
            }

            val batch = db.batch()
            batch.set(requestRef, requestPayload)

            if (prescription != null) {
                val rxRef = requestRef.collection("prescriptions").document("main")
                val rxPayload = mutableMapOf<String, Any>(
                    "requestId" to requestRef.id,
                    "customerUid" to uid,
                    "eligiblePharmacyUids" to eligibleUids,
                    "fileName" to prescription.fileName,
                    "mimeType" to prescription.mimeType,
                    "sizeBytes" to prescription.sizeBytes,
                    "storagePath" to "prescriptions/${requestRef.id}/$uid/${prescription.fileName}",
                    "createdAt" to FieldValue.serverTimestamp()
                )
                if (!prescription.previewBase64.isNullOrBlank()) {
                    rxPayload["previewBase64"] = prescription.previewBase64
                }
                batch.set(rxRef, rxPayload)
            }

            batch.commit().await()

            // Notify matched pharmacies without exposing private customer details or prescription contents
            val summaryText = buildString {
                if (items.isNotEmpty()) append("${items.size} medicine(s)")
                if (items.isNotEmpty() && prescription != null) append(" + ")
                if (prescription != null) append("Prescription attached")
                append(" • ${fulfillmentType.label} • Area: ${customerArea.ifBlank { cityName }}")
            }
            eligibleUids.forEach { pharmUid ->
                val notifRef = db.collection("notifications").document()
                notifRef.set(
                    mapOf(
                        "userId" to pharmUid,
                        "title" to "New medicine request $requestCode",
                        "body" to summaryText,
                        "type" to "NEW_REQUEST",
                        "entityId" to requestRef.id,
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            Result.success(requestRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelMedicineRequest(requestId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("medicineRequests").document(requestId)
                .update(
                    mapOf(
                        "status" to RequestStatus.CANCELLED.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "medicineRequests/$requestId")
            Result.failure(e)
        }
    }

    fun observeQuotesForRequestCustomer(customerUid: String, requestId: String): Flow<List<Quote>> =
        db.collection("quotes")
            .whereEqualTo("customerUid", customerUid)
            .whereEqualTo("requestId", requestId)
            .snapshots()
            .map { snap ->
                snap.toObjects(Quote::class.java, ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                unwrapAndLog(error, OperationType.LIST, "quotes", customerUid)
                throw error
            }

    fun observePharmacyQuotes(pharmacyOwnerUid: String): Flow<List<Quote>> =
        db.collection("quotes")
            .whereEqualTo("pharmacyOwnerUid", pharmacyOwnerUid)
            .snapshots()
            .map { snap ->
                snap.toObjects(Quote::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                unwrapAndLog(error, OperationType.LIST, "quotes", pharmacyOwnerUid)
                throw error
            }

    suspend fun submitQuote(
        request: MedicineRequest,
        pharmacy: Pharmacy,
        quoteItems: List<QuoteItem>,
        deliveryFeePkr: Long,
        etaMinutes: Long,
        notes: String?,
        expiryMinutes: Long = AppConfig.DEFAULT_QUOTE_EXPIRY_MINUTES.toLong()
    ): Result<String> {
        val path = "quotes"
        return try {
            val uid = requireUserId()
            require(pharmacy.ownerUid == uid) { "Pharmacy ownership mismatch." }
            require(quoteItems.isNotEmpty()) { "Include at least one medicine quote item." }

            val fulfillmentType = FulfillmentType.fromRaw(request.fulfillmentType)
            val normalizedItems = quoteItems.map { item ->
                val avail = com.example.data.model.ItemAvailability.fromRaw(item.availability)
                val qty = if (avail == com.example.data.model.ItemAvailability.UNAVAILABLE) 0L else item.offeredQty.coerceAtLeast(1L)
                val price = if (avail == com.example.data.model.ItemAvailability.UNAVAILABLE) 0L else item.unitPricePkr.coerceAtLeast(0L)
                val sub = MarketplaceRules.calculateItemSubtotalPkr(avail, qty, price)
                item.copy(offeredQty = qty, unitPricePkr = price, subtotalPkr = sub)
            }

            val totals = MarketplaceRules.calculateQuoteTotals(
                items = normalizedItems,
                fulfillmentType = fulfillmentType,
                deliveryFeePkr = deliveryFeePkr,
                platformFeePkr = 0L
            )
            val distanceKm = MarketplaceRules.haversineDistanceKm(
                pharmacy.latitude, pharmacy.longitude,
                request.deliveryLat, request.deliveryLng
            )
            val expiresAtMillis = System.currentTimeMillis() + (expiryMinutes.coerceAtLeast(5L) * 60_000L)

            val itemMaps = normalizedItems.map { item ->
                mapOf(
                    "itemId" to item.itemId,
                    "medicineName" to item.medicineName,
                    "strength" to item.strength,
                    "requestedQty" to item.requestedQty,
                    "requestedUnit" to item.requestedUnit,
                    "availability" to item.availability,
                    "offeredQty" to item.offeredQty,
                    "offeredUnit" to item.offeredUnit,
                    "unitPricePkr" to item.unitPricePkr,
                    "subtotalPkr" to item.subtotalPkr,
                    "notes" to item.notes
                )
            }

            val quoteRef = db.collection("quotes").document()
            val quotePayload = mutableMapOf<String, Any>(
                "requestId" to request.id,
                "customerUid" to request.customerUid,
                "pharmacyId" to pharmacy.id,
                "pharmacyOwnerUid" to uid,
                "pharmacyName" to pharmacy.storeName,
                "pharmacyVerified" to pharmacy.verified,
                "pharmacyRating" to pharmacy.ratingAvg,
                "pharmacyCompletedOrders" to pharmacy.completedOrderCount,
                "pharmacyDistanceKm" to distanceKm,
                "cityId" to request.cityId,
                "fulfillmentType" to fulfillmentType.name,
                "items" to itemMaps,
                "medicineSubtotalPkr" to totals.medicineSubtotalPkr,
                "deliveryFeePkr" to totals.deliveryFeePkr,
                "platformFeePkr" to totals.platformFeePkr,
                "grandTotalPkr" to totals.grandTotalPkr,
                "etaMinutes" to etaMinutes.coerceIn(5L, 1440L),
                "availabilitySummary" to MarketplaceRules.summarizeAvailability(normalizedItems),
                "status" to QuoteStatus.ACTIVE.name,
                "expiresAtMillis" to expiresAtMillis,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!notes.isNullOrBlank()) quotePayload["notes"] = notes.trim()

            val requestRef = db.collection("medicineRequests").document(request.id)
            val batch = db.batch()
            batch.set(quoteRef, quotePayload)
            batch.update(
                requestRef,
                mapOf(
                    "quoteCount" to FieldValue.increment(1L),
                    "status" to RequestStatus.OPEN_FOR_QUOTES.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            // Notify customer
            db.collection("notifications").document().set(
                mapOf(
                    "userId" to request.customerUid,
                    "title" to "New quote from ${pharmacy.storeName}",
                    "body" to "Total Rs. ${totals.grandTotalPkr} • ETA ${etaMinutes} min for ${request.requestCode}",
                    "type" to "QUOTE_RECEIVED",
                    "entityId" to request.id,
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            Result.success(quoteRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun acceptQuoteAndCreateOrder(
        request: MedicineRequest,
        selectedQuote: Quote,
        allRequestQuotes: List<Quote>,
        customerProfile: UserProfile,
        deliveryAddress: String,
        deliveryArea: String
    ): Result<String> {
        val path = "orders"
        return try {
            val uid = requireUserId()
            require(request.customerUid == uid && selectedQuote.customerUid == uid) {
                "Only the request owner can accept this quote."
            }
            require(MarketplaceRules.isQuoteAcceptable(selectedQuote)) {
                "This quote has expired and can no longer be accepted."
            }

            val pharmacySnap = db.collection("pharmacies").document(selectedQuote.pharmacyId).get().await()
            val pharmacy = pharmacySnap.toObject(Pharmacy::class.java)
                ?: error("Pharmacy record not found.")

            val fulfillmentType = FulfillmentType.fromRaw(selectedQuote.fulfillmentType)
            val paymentMethod = if (fulfillmentType == FulfillmentType.PICKUP) {
                PaymentMethod.PAY_AT_PICKUP
            } else {
                PaymentMethod.CASH_ON_DELIVERY
            }

            // Recompute total defensively on acceptance
            val totals = MarketplaceRules.calculateQuoteTotals(
                items = selectedQuote.items,
                fulfillmentType = fulfillmentType,
                deliveryFeePkr = selectedQuote.deliveryFeePkr,
                platformFeePkr = selectedQuote.platformFeePkr
            )

            val orderRef = db.collection("orders").document()
            val orderNumber = "ORD-${Random.nextInt(1000, 9999)}"

            val itemMaps = selectedQuote.items.map { item ->
                mapOf(
                    "itemId" to item.itemId,
                    "medicineName" to item.medicineName,
                    "strength" to item.strength,
                    "requestedQty" to item.requestedQty,
                    "requestedUnit" to item.requestedUnit,
                    "availability" to item.availability,
                    "offeredQty" to item.offeredQty,
                    "offeredUnit" to item.offeredUnit,
                    "unitPricePkr" to item.unitPricePkr,
                    "subtotalPkr" to item.subtotalPkr,
                    "notes" to item.notes
                )
            }

            val orderPayload = mapOf<String, Any>(
                "orderNumber" to orderNumber,
                "requestId" to request.id,
                "quoteId" to selectedQuote.id,
                "customerUid" to uid,
                "customerName" to customerProfile.fullName.ifBlank { "Customer" },
                "customerPhone" to customerProfile.phone.ifBlank { "N/A" },
                "deliveryAddress" to deliveryAddress.ifBlank { pharmacy.storeAddress },
                "deliveryArea" to deliveryArea.ifBlank { request.customerArea },
                "deliveryLat" to request.deliveryLat,
                "deliveryLng" to request.deliveryLng,
                "cityId" to request.cityId,
                "cityName" to request.cityName,
                "pharmacyId" to pharmacy.id,
                "pharmacyOwnerUid" to pharmacy.ownerUid,
                "pharmacyName" to pharmacy.storeName,
                "pharmacyAddress" to pharmacy.storeAddress,
                "pharmacyPhone" to pharmacy.phone,
                "pharmacyLat" to pharmacy.latitude,
                "pharmacyLng" to pharmacy.longitude,
                "pharmacyHours" to pharmacy.operatingHours,
                "fulfillmentType" to fulfillmentType.name,
                "paymentMethod" to paymentMethod.name,
                "paymentStatus" to PaymentStatus.PENDING.name,
                "status" to OrderStatus.PENDING_PHARMACY_CONFIRMATION.name,
                "items" to itemMaps,
                "medicineSubtotalPkr" to totals.medicineSubtotalPkr,
                "deliveryFeePkr" to totals.deliveryFeePkr,
                "platformFeePkr" to totals.platformFeePkr,
                "grandTotalPkr" to totals.grandTotalPkr,
                "reviewed" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            // 1. Mark accepted quote
            batch.update(
                db.collection("quotes").document(selectedQuote.id),
                mapOf(
                    "status" to QuoteStatus.ACCEPTED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            // 2. Mark competing quotes NOT_SELECTED
            allRequestQuotes.filter {
                it.id != selectedQuote.id && it.status == QuoteStatus.ACTIVE.name
            }.forEach { other ->
                batch.update(
                    db.collection("quotes").document(other.id),
                    mapOf(
                        "status" to QuoteStatus.NOT_SELECTED.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            // 3. Update medicineRequest
            batch.update(
                db.collection("medicineRequests").document(request.id),
                mapOf(
                    "status" to RequestStatus.ORDER_CREATED.name,
                    "selectedQuoteId" to selectedQuote.id,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            // 4. Create Order
            batch.set(orderRef, orderPayload)

            batch.commit().await()

            // Notify selected pharmacy
            db.collection("notifications").document().set(
                mapOf(
                    "userId" to pharmacy.ownerUid,
                    "title" to "Your quote has been accepted",
                    "body" to "Order $orderNumber (Rs. ${totals.grandTotalPkr}) awaits your confirmation.",
                    "type" to "ORDER_CREATED",
                    "entityId" to orderRef.id,
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            Result.success(orderRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private fun unwrapAndLog(error: Throwable, op: OperationType, path: String, expectedUid: String?) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && (expectedUid == null || auth.currentUser?.uid == expectedUid)) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }
}
