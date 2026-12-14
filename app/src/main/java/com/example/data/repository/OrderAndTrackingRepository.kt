package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.DeliveryTracking
import com.example.data.model.Dispute
import com.example.data.model.DisputeStatus
import com.example.data.model.FulfillmentType
import com.example.data.model.MarketplaceRules
import com.example.data.model.Order
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentStatus
import com.example.data.model.Review
import com.example.data.model.Rider
import com.example.data.model.UserRole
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

class OrderAndTrackingRepository(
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

    fun observeCustomerOrders(customerUid: String): Flow<List<Order>> =
        db.collection("orders")
            .whereEqualTo("customerUid", customerUid)
            .snapshots()
            .map { snap ->
                snap.toObjects(Order::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                unwrapAndLog(error, OperationType.LIST, "orders", customerUid)
                throw error
            }

    fun observePharmacyOrders(pharmacyOwnerUid: String): Flow<List<Order>> =
        db.collection("orders")
            .whereEqualTo("pharmacyOwnerUid", pharmacyOwnerUid)
            .snapshots()
            .map { snap ->
                snap.toObjects(Order::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                unwrapAndLog(error, OperationType.LIST, "orders", pharmacyOwnerUid)
                throw error
            }

    fun observeRiderOrders(riderUid: String): Flow<List<Order>> =
        db.collection("orders")
            .whereEqualTo("riderUid", riderUid)
            .snapshots()
            .map { snap ->
                snap.toObjects(Order::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                unwrapAndLog(error, OperationType.LIST, "orders", riderUid)
                throw error
            }

    fun observeOrderById(orderId: String): Flow<Order?> =
        db.collection("orders").document(orderId)
            .snapshots()
            .map { it.toObject(Order::class.java, ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                unwrapAndLog(error, OperationType.GET, "orders/$orderId", auth.currentUser?.uid)
                throw error
            }

    suspend fun transitionOrderStatus(
        order: Order,
        targetStatus: OrderStatus,
        actorRole: UserRole,
        pickupInstructions: String? = null,
        proofOfDeliveryNote: String? = null
    ): Result<Unit> {
        val path = "orders/${order.id}"
        return try {
            requireUserId()
            val current = OrderStatus.fromRaw(order.status)
            val fulfillment = FulfillmentType.fromRaw(order.fulfillmentType)
            require(MarketplaceRules.isValidOrderTransition(current, targetStatus, fulfillment, actorRole)) {
                "Cannot transition order from ${current.label} to ${targetStatus.label}."
            }

            val updates = mutableMapOf<String, Any>(
                "status" to targetStatus.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (targetStatus == OrderStatus.DELIVERED || targetStatus == OrderStatus.PICKED_UP) {
                updates["paymentStatus"] = PaymentStatus.PAID.name
            }
            if (!pickupInstructions.isNullOrBlank()) {
                updates["pickupInstructions"] = pickupInstructions.trim()
            }
            if (!proofOfDeliveryNote.isNullOrBlank()) {
                updates["proofOfDeliveryNote"] = proofOfDeliveryNote.trim()
            }

            db.collection("orders").document(order.id).update(updates).await()

            // Stop active live tracking when order finishes
            if (targetStatus.terminal && !order.riderUid.isNullOrBlank()) {
                runCatching {
                    db.collection("deliveryTracking").document(order.id)
                        .update(
                            mapOf(
                                "trackingActive" to false,
                                "etaMinutes" to 0L,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                }
            }

            val targetNotifUid = when (actorRole) {
                UserRole.CUSTOMER -> order.pharmacyOwnerUid
                else -> order.customerUid
            }
            val title = "Order ${order.orderNumber}: ${targetStatus.label}"
            val body = when (targetStatus) {
                OrderStatus.CONFIRMED -> "${order.pharmacyName} confirmed your order."
                OrderStatus.PREPARING -> "${order.pharmacyName} is preparing your medicines."
                OrderStatus.READY_FOR_PICKUP -> "Your order is ready at ${order.pharmacyName}."
                OrderStatus.OUT_FOR_DELIVERY -> "Rider ${order.riderName ?: "assigned"} is on the way."
                OrderStatus.DELIVERED, OrderStatus.PICKED_UP -> "Order completed. Tap to rate your experience."
                OrderStatus.CANCELLED -> "Order ${order.orderNumber} was cancelled."
                OrderStatus.REJECTED -> "Order ${order.orderNumber} was declined by the pharmacy."
                else -> "Order status updated."
            }
            db.collection("notifications").document().set(
                mapOf(
                    "userId" to targetNotifUid,
                    "title" to title,
                    "body" to body,
                    "type" to "ORDER_UPDATE",
                    "entityId" to order.id,
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun assignRiderToOrder(order: Order, rider: Rider): Result<Unit> {
        val path = "orders/${order.id}"
        return try {
            val uid = requireUserId()
            require(order.pharmacyOwnerUid == uid) { "Only the fulfilling pharmacy can assign a rider." }
            val assignedUid = rider.riderUid?.takeIf { it.isNotBlank() }
                ?: error("This rider must sign in once to link their account before receiving live deliveries.")

            db.collection("orders").document(order.id).update(
                mapOf(
                    "riderId" to rider.id,
                    "riderUid" to assignedUid,
                    "riderName" to rider.name,
                    "riderPhone" to rider.phone,
                    "riderVehicle" to "${rider.vehicleType} (${rider.vehicleNumber})",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            db.collection("deliveryTracking").document(order.id).set(
                mapOf(
                    "orderId" to order.id,
                    "customerUid" to order.customerUid,
                    "pharmacyOwnerUid" to order.pharmacyOwnerUid,
                    "riderUid" to assignedUid,
                    "riderLat" to order.pharmacyLat,
                    "riderLng" to order.pharmacyLng,
                    "heading" to 0.0,
                    "etaMinutes" to 25L,
                    "trackingActive" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            db.collection("notifications").document().set(
                mapOf(
                    "userId" to assignedUid,
                    "title" to "New delivery assigned: ${order.orderNumber}",
                    "body" to "Pickup from ${order.pharmacyName} -> ${order.deliveryArea}",
                    "type" to "RIDER_ASSIGNED",
                    "entityId" to order.id,
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            db.collection("notifications").document().set(
                mapOf(
                    "userId" to order.customerUid,
                    "title" to "Rider assigned for ${order.orderNumber}",
                    "body" to "${rider.name} (${rider.vehicleType}) will deliver your medicines.",
                    "type" to "ORDER_UPDATE",
                    "entityId" to order.id,
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeDeliveryTracking(orderId: String): Flow<DeliveryTracking?> =
        db.collection("deliveryTracking").document(orderId)
            .snapshots()
            .map { it.toObject(DeliveryTracking::class.java, ServerTimestampBehavior.ESTIMATE) }
            .catch { _ -> emit(null) }

    suspend fun updateRiderLocationForOrder(
        order: Order,
        latitude: Double,
        longitude: Double,
        etaMinutes: Long
    ): Result<Unit> {
        val path = "deliveryTracking/${order.id}"
        return try {
            val uid = requireUserId()
            db.collection("deliveryTracking").document(order.id).set(
                mapOf(
                    "orderId" to order.id,
                    "customerUid" to order.customerUid,
                    "pharmacyOwnerUid" to order.pharmacyOwnerUid,
                    "riderUid" to uid,
                    "riderLat" to latitude,
                    "riderLng" to longitude,
                    "heading" to 0.0,
                    "etaMinutes" to etaMinutes.coerceAtLeast(1L),
                    "trackingActive" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observePharmacyReviews(pharmacyId: String): Flow<List<Review>> =
        db.collection("reviews")
            .whereEqualTo("pharmacyId", pharmacyId)
            .snapshots()
            .map { snap ->
                snap.toObjects(Review::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { _ -> emit(emptyList()) }

    suspend fun submitReview(
        order: Order,
        customerName: String,
        pharmacyRating: Int,
        deliveryRating: Int,
        comment: String?
    ): Result<Unit> {
        val path = "reviews/${order.id}"
        return try {
            val uid = requireUserId()
            require(!order.reviewed) { "You have already reviewed this order." }
            val reviewPayload = mutableMapOf<String, Any>(
                "orderId" to order.id,
                "customerUid" to uid,
                "customerName" to customerName.ifBlank { "Verified Customer" },
                "pharmacyId" to order.pharmacyId,
                "pharmacyRating" to pharmacyRating.coerceIn(1, 5).toLong(),
                "deliveryRating" to deliveryRating.coerceIn(1, 5).toLong(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!comment.isNullOrBlank()) reviewPayload["comment"] = comment.trim()

            val batch = db.batch()
            // Keyed by orderId so duplicate reviews for the same order are impossible
            batch.set(db.collection("reviews").document(order.id), reviewPayload)
            batch.update(
                db.collection("orders").document(order.id),
                mapOf(
                    "reviewed" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeDisputesForUser(uid: String, role: UserRole): Flow<List<Dispute>> {
        val field = if (role == UserRole.PHARMACY) "pharmacyOwnerUid" else "customerUid"
        return db.collection("disputes")
            .whereEqualTo(field, uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(Dispute::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                unwrapAndLog(error, OperationType.LIST, "disputes", uid)
                throw error
            }
    }

    suspend fun submitDispute(
        order: Order,
        reporterRole: UserRole,
        type: String,
        description: String
    ): Result<Unit> {
        val path = "disputes"
        return try {
            val uid = requireUserId()
            require(description.trim().length >= 5) { "Please provide at least 5 characters describing the issue." }
            db.collection("disputes").document().set(
                mapOf(
                    "orderId" to order.id,
                    "reporterUid" to uid,
                    "reporterRole" to if (reporterRole == UserRole.PHARMACY) "PHARMACY" else "CUSTOMER",
                    "customerUid" to order.customerUid,
                    "pharmacyOwnerUid" to order.pharmacyOwnerUid,
                    "type" to type,
                    "description" to description.trim(),
                    "status" to DisputeStatus.OPEN.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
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
