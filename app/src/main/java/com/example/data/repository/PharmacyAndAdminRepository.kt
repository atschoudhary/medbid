package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.config.AppConfig
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.AdminAuditLog
import com.example.data.model.City
import com.example.data.model.Dispute
import com.example.data.model.DisputeStatus
import com.example.data.model.KycStatus
import com.example.data.model.MedicineRecord
import com.example.data.model.MedicineRequest
import com.example.data.model.Order
import com.example.data.model.Pharmacy
import com.example.data.model.PharmacyDocument
import com.example.data.model.PharmacyKyc
import com.example.data.model.PlatformSettings
import com.example.data.model.Rider
import com.example.data.model.SubscriptionPlan
import com.example.data.model.SubscriptionRecord
import com.example.data.model.SubscriptionStatus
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

class PharmacyAndAdminRepository(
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

    // --- PHARMACY OWNER ---

    fun observeMyPharmacy(ownerUid: String): Flow<Pharmacy?> =
        db.collection("pharmacies")
            .whereEqualTo("ownerUid", ownerUid)
            .snapshots()
            .map { snap ->
                snap.toObjects(Pharmacy::class.java, ServerTimestampBehavior.ESTIMATE).firstOrNull()
            }
            .catch { error ->
                unwrapAndLog(error, OperationType.LIST, "pharmacies", ownerUid)
                throw error
            }

    fun observeMyPharmacyKyc(ownerUid: String): Flow<PharmacyKyc?> =
        db.collection("pharmacyKyc")
            .whereEqualTo("ownerUid", ownerUid)
            .snapshots()
            .map { snap ->
                snap.toObjects(PharmacyKyc::class.java, ServerTimestampBehavior.ESTIMATE).firstOrNull()
            }
            .catch { error ->
                unwrapAndLog(error, OperationType.LIST, "pharmacyKyc", ownerUid)
                throw error
            }

    fun observeMyPharmacyDocuments(ownerUid: String): Flow<List<PharmacyDocument>> =
        db.collection("pharmacyDocuments")
            .whereEqualTo("ownerUid", ownerUid)
            .snapshots()
            .map { snap ->
                snap.toObjects(PharmacyDocument::class.java, ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                unwrapAndLog(error, OperationType.LIST, "pharmacyDocuments", ownerUid)
                throw error
            }

    fun observePharmacyRiders(pharmacyOwnerUid: String): Flow<List<Rider>> =
        db.collection("riders")
            .whereEqualTo("pharmacyOwnerUid", pharmacyOwnerUid)
            .snapshots()
            .map { snap ->
                snap.toObjects(Rider::class.java, ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                unwrapAndLog(error, OperationType.LIST, "riders", pharmacyOwnerUid)
                throw error
            }

    fun observeMySubscriptions(pharmacyOwnerUid: String): Flow<List<SubscriptionRecord>> =
        db.collection("subscriptions")
            .whereEqualTo("pharmacyOwnerUid", pharmacyOwnerUid)
            .snapshots()
            .map { snap ->
                snap.toObjects(SubscriptionRecord::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                unwrapAndLog(error, OperationType.LIST, "subscriptions", pharmacyOwnerUid)
                throw error
            }

    suspend fun savePharmacyStoreAndKyc(
        existingPharmacyId: String?,
        storeName: String,
        storeAddress: String,
        cityId: String,
        cityName: String,
        area: String,
        latitude: Double,
        longitude: Double,
        phone: String,
        email: String,
        province: String,
        ownerName: String,
        ownerCnic: String,
        ownerAddress: String,
        licenseNumber: String,
        licenseType: String,
        licenseAuthority: String,
        licenseIssueDate: String,
        licenseExpiryDate: String,
        licenseExpiryMillis: Long,
        qualifiedPersonName: String,
        qualifiedPersonReg: String,
        submitForReview: Boolean
    ): Result<String> {
        return try {
            val uid = requireUserId()
            val targetStatus = if (submitForReview) KycStatus.SUBMITTED.name else KycStatus.DRAFT.name
            val pharmRef = if (existingPharmacyId.isNullOrBlank()) {
                db.collection("pharmacies").document(uid)
            } else {
                db.collection("pharmacies").document(existingPharmacyId)
            }
            val kycRef = db.collection("pharmacyKyc").document(pharmRef.id)
            val now = System.currentTimeMillis()
            val trialEnd = now + AppConfig.DEFAULT_TRIAL_DAYS * 24L * 60L * 60L * 1000L

            val batch = db.batch()
            if (existingPharmacyId.isNullOrBlank()) {
                batch.set(
                    pharmRef,
                    mapOf(
                        "ownerUid" to uid,
                        "storeName" to storeName.trim(),
                        "storeAddress" to storeAddress.trim(),
                        "cityId" to cityId,
                        "cityName" to cityName,
                        "area" to area.trim(),
                        "latitude" to latitude,
                        "longitude" to longitude,
                        "phone" to phone.trim(),
                        "email" to email.trim(),
                        "licenseNumber" to licenseNumber.trim(),
                        "licenseExpiryMillis" to licenseExpiryMillis,
                        "kycStatus" to targetStatus,
                        "subscriptionStatus" to SubscriptionStatus.TRIAL.name,
                        "subscriptionPlan" to SubscriptionPlan.BASIC.name,
                        "subscriptionPricePkr" to AppConfig.BASIC_MONTHLY_SUBSCRIPTION_PKR.toLong(),
                        "subscriptionExpiresAtMillis" to trialEnd,
                        "sellingEnabled" to false,
                        "verified" to false,
                        "hidden" to false,
                        "deliveryAvailable" to true,
                        "deliveryRadiusKm" to 10.0,
                        "deliveryFeePkr" to 100L,
                        "minimumOrderPkr" to 0L,
                        "operatingHours" to "09:00 AM - 11:00 PM",
                        "ratingAvg" to 0.0,
                        "ratingCount" to 0L,
                        "completedOrderCount" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                // Create initial 30-day free trial subscription record
                val subRef = db.collection("subscriptions").document()
                batch.set(
                    subRef,
                    mapOf(
                        "pharmacyId" to pharmRef.id,
                        "pharmacyOwnerUid" to uid,
                        "planId" to SubscriptionPlan.BASIC.name,
                        "planName" to SubscriptionPlan.BASIC.label,
                        "amountPkr" to AppConfig.BASIC_MONTHLY_SUBSCRIPTION_PKR.toLong(),
                        "status" to SubscriptionStatus.TRIAL.name,
                        "periodStartMillis" to now,
                        "periodEndMillis" to trialEnd,
                        "paymentMethod" to "FREE_TRIAL",
                        "notes" to "30-day free marketplace access trial",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.update(
                    pharmRef,
                    mapOf(
                        "storeName" to storeName.trim(),
                        "storeAddress" to storeAddress.trim(),
                        "cityId" to cityId,
                        "cityName" to cityName,
                        "area" to area.trim(),
                        "latitude" to latitude,
                        "longitude" to longitude,
                        "phone" to phone.trim(),
                        "email" to email.trim(),
                        "licenseNumber" to licenseNumber.trim(),
                        "licenseExpiryMillis" to licenseExpiryMillis,
                        "kycStatus" to targetStatus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val existingKyc = kycRef.get().await()
            if (existingKyc.exists()) {
                batch.update(
                    kycRef,
                    mapOf(
                        "province" to province,
                        "ownerName" to ownerName.trim(),
                        "ownerCnic" to ownerCnic.trim(),
                        "ownerPhone" to phone.trim(),
                        "ownerEmail" to email.trim(),
                        "ownerAddress" to ownerAddress.trim(),
                        "licenseNumber" to licenseNumber.trim(),
                        "licenseType" to licenseType.trim(),
                        "licenseAuthority" to licenseAuthority.trim(),
                        "licenseIssueDate" to licenseIssueDate.trim(),
                        "licenseExpiryDate" to licenseExpiryDate.trim(),
                        "qualifiedPersonName" to qualifiedPersonName.trim(),
                        "qualifiedPersonReg" to qualifiedPersonReg.trim(),
                        "kycStatus" to targetStatus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    kycRef,
                    mapOf(
                        "pharmacyId" to pharmRef.id,
                        "ownerUid" to uid,
                        "province" to province,
                        "ownerName" to ownerName.trim(),
                        "ownerCnic" to ownerCnic.trim(),
                        "ownerPhone" to phone.trim(),
                        "ownerEmail" to email.trim(),
                        "ownerAddress" to ownerAddress.trim(),
                        "licenseNumber" to licenseNumber.trim(),
                        "licenseType" to licenseType.trim(),
                        "licenseAuthority" to licenseAuthority.trim(),
                        "licenseIssueDate" to licenseIssueDate.trim(),
                        "licenseExpiryDate" to licenseExpiryDate.trim(),
                        "qualifiedPersonName" to qualifiedPersonName.trim(),
                        "qualifiedPersonReg" to qualifiedPersonReg.trim(),
                        "kycStatus" to targetStatus,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().await()
            Result.success(pharmRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "pharmacies")
            Result.failure(e)
        }
    }

    suspend fun uploadPharmacyDocument(
        pharmacyId: String,
        docType: String,
        attachment: ValidatedAttachment
    ): Result<Unit> {
        val docId = "${pharmacyId}_${docType}"
        val path = "pharmacyDocuments/$docId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("pharmacyDocuments").document(docId)
            val existing = ref.get().await()
            if (existing.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "fileName" to attachment.fileName,
                    "mimeType" to attachment.mimeType,
                    "sizeBytes" to attachment.sizeBytes,
                    "storagePath" to "kyc/$pharmacyId/$uid/${attachment.fileName}",
                    "status" to "PENDING",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!attachment.previewBase64.isNullOrBlank()) {
                    updates["previewBase64"] = attachment.previewBase64
                }
                ref.update(updates).await()
            } else {
                val payload = mutableMapOf<String, Any>(
                    "pharmacyId" to pharmacyId,
                    "ownerUid" to uid,
                    "docType" to docType,
                    "fileName" to attachment.fileName,
                    "mimeType" to attachment.mimeType,
                    "sizeBytes" to attachment.sizeBytes,
                    "storagePath" to "kyc/$pharmacyId/$uid/${attachment.fileName}",
                    "status" to "PENDING",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!attachment.previewBase64.isNullOrBlank()) {
                    payload["previewBase64"] = attachment.previewBase64
                }
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePharmacyServiceArea(
        pharmacyId: String,
        city: City,
        area: String,
        latitude: Double = city.latitude,
        longitude: Double = city.longitude,
        deliveryAvailable: Boolean,
        deliveryRadiusKm: Double,
        deliveryFeePkr: Long,
        minimumOrderPkr: Long,
        operatingHours: String
    ): Result<Unit> {
        return try {
            requireUserId()
            val cleanCityId = city.id.ifBlank {
                com.example.data.model.MarketplaceRules.normalizeCityId(city.name)
            }
            val cleanCity = city.copy(id = cleanCityId, name = city.name.trim())
            ensureCityExists(cleanCity)
            db.collection("pharmacies").document(pharmacyId).update(
                mapOf(
                    "cityId" to cleanCity.id,
                    "cityName" to cleanCity.name,
                    "area" to area.trim().ifBlank { cleanCity.name },
                    "latitude" to latitude,
                    "longitude" to longitude,
                    "deliveryAvailable" to deliveryAvailable,
                    "deliveryRadiusKm" to deliveryRadiusKm.coerceIn(1.0, 100.0),
                    "deliveryFeePkr" to deliveryFeePkr.coerceAtLeast(0L),
                    "minimumOrderPkr" to minimumOrderPkr.coerceAtLeast(0L),
                    "operatingHours" to operatingHours.trim(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "pharmacies/$pharmacyId")
            Result.failure(e)
        }
    }

    suspend fun ensureCityExists(city: City) {
        val cleanName = city.name.trim()
        if (cleanName.length < 2) return
        val cityId = city.id.ifBlank {
            com.example.data.model.MarketplaceRules.normalizeCityId(cleanName)
        }
        if (auth.currentUser == null) return
        runCatching {
            val ref = db.collection("cities").document(cityId)
            if (!ref.get().await().exists()) {
                ref.set(
                    mapOf(
                        "name" to cleanName,
                        "province" to city.province.trim().ifBlank { "Punjab" },
                        "active" to true,
                        "supported" to true,
                        "latitude" to city.latitude,
                        "longitude" to city.longitude,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }
    }

    suspend fun upsertRider(
        riderId: String?,
        pharmacy: Pharmacy,
        name: String,
        phone: String,
        email: String,
        vehicleType: String,
        vehicleNumber: String,
        active: Boolean
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            require(pharmacy.ownerUid == uid) { "Only the pharmacy owner can manage riders." }
            val col = db.collection("riders")
            val ref = if (riderId.isNullOrBlank()) col.document() else col.document(riderId)
            if (riderId.isNullOrBlank()) {
                ref.set(
                    mapOf(
                        "pharmacyId" to pharmacy.id,
                        "pharmacyOwnerUid" to uid,
                        "name" to name.trim(),
                        "phone" to phone.trim(),
                        "email" to email.trim().lowercase(),
                        "vehicleType" to vehicleType.trim(),
                        "vehicleNumber" to vehicleNumber.trim(),
                        "active" to active,
                        "online" to false,
                        "currentLat" to pharmacy.latitude,
                        "currentLng" to pharmacy.longitude,
                        "lastLocationUpdatedMillis" to System.currentTimeMillis(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "name" to name.trim(),
                        "phone" to phone.trim(),
                        "email" to email.trim().lowercase(),
                        "vehicleType" to vehicleType.trim(),
                        "vehicleNumber" to vehicleNumber.trim(),
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "riders")
            Result.failure(e)
        }
    }

    // --- RIDER ROLE ---

    fun observeRiderProfile(riderUid: String, riderEmail: String): Flow<Rider?> =
        db.collection("riders")
            .whereEqualTo("riderUid", riderUid)
            .snapshots()
            .map { snap ->
                snap.toObjects(Rider::class.java, ServerTimestampBehavior.ESTIMATE).firstOrNull()
            }
            .catch { error ->
                unwrapAndLog(error, OperationType.LIST, "riders", riderUid)
                throw error
            }

    suspend fun claimInvitedRiderByEmail(email: String): Result<Rider?> {
        return try {
            val uid = requireUserId()
            val normalized = email.trim().lowercase()
            val snap = db.collection("riders")
                .whereEqualTo("email", normalized)
                .get()
                .await()
            val rider = snap.toObjects(Rider::class.java).firstOrNull() ?: return Result.success(null)
            if (rider.riderUid.isNullOrBlank()) {
                db.collection("riders").document(rider.id).update(
                    mapOf(
                        "riderUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(rider.copy(riderUid = uid))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "riders")
            Result.failure(e)
        }
    }

    suspend fun updateRiderOnlineAndLocation(
        riderId: String,
        online: Boolean,
        latitude: Double,
        longitude: Double
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            db.collection("riders").document(riderId).update(
                mapOf(
                    "riderUid" to uid,
                    "online" to online,
                    "currentLat" to latitude,
                    "currentLng" to longitude,
                    "lastLocationUpdatedMillis" to System.currentTimeMillis(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "riders/$riderId")
            Result.failure(e)
        }
    }

    // --- ADMIN ---

    fun observeAllPharmacies(): Flow<List<Pharmacy>> =
        db.collection("pharmacies").snapshots()
            .map { it.toObjects(Pharmacy::class.java, ServerTimestampBehavior.ESTIMATE) }
            .catch { error -> unwrapAndLog(error, OperationType.LIST, "pharmacies", null); throw error }

    fun observeAllPharmacyKyc(): Flow<List<PharmacyKyc>> =
        db.collection("pharmacyKyc").snapshots()
            .map { it.toObjects(PharmacyKyc::class.java, ServerTimestampBehavior.ESTIMATE) }
            .catch { error -> unwrapAndLog(error, OperationType.LIST, "pharmacyKyc", null); throw error }

    fun observePharmacyDocumentsForAdmin(pharmacyId: String): Flow<List<PharmacyDocument>> =
        db.collection("pharmacyDocuments")
            .whereEqualTo("pharmacyId", pharmacyId)
            .snapshots()
            .map { it.toObjects(PharmacyDocument::class.java, ServerTimestampBehavior.ESTIMATE) }
            .catch { _ -> emit(emptyList()) }

    fun observeAllRequests(): Flow<List<MedicineRequest>> =
        db.collection("medicineRequests").snapshots()
            .map {
                it.toObjects(MedicineRequest::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { r -> r.createdAt?.seconds ?: 0L }
            }
            .catch { error -> unwrapAndLog(error, OperationType.LIST, "medicineRequests", null); throw error }

    fun observeAllOrders(): Flow<List<Order>> =
        db.collection("orders").snapshots()
            .map {
                it.toObjects(Order::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { o -> o.createdAt?.seconds ?: 0L }
            }
            .catch { error -> unwrapAndLog(error, OperationType.LIST, "orders", null); throw error }

    fun observeAllDisputes(): Flow<List<Dispute>> =
        db.collection("disputes").snapshots()
            .map {
                it.toObjects(Dispute::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { d -> d.createdAt?.seconds ?: 0L }
            }
            .catch { error -> unwrapAndLog(error, OperationType.LIST, "disputes", null); throw error }

    fun observeAllUsers(): Flow<List<UserProfile>> =
        db.collection("users").snapshots()
            .map { it.toObjects(UserProfile::class.java, ServerTimestampBehavior.ESTIMATE) }
            .catch { error -> unwrapAndLog(error, OperationType.LIST, "users", null); throw error }

    fun observeAllSubscriptions(): Flow<List<SubscriptionRecord>> =
        db.collection("subscriptions").snapshots()
            .map {
                it.toObjects(SubscriptionRecord::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { s -> s.createdAt?.seconds ?: 0L }
            }
            .catch { error -> unwrapAndLog(error, OperationType.LIST, "subscriptions", null); throw error }

    fun observeAuditLogs(): Flow<List<AdminAuditLog>> =
        db.collection("adminAuditLogs").snapshots()
            .map {
                it.toObjects(AdminAuditLog::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { l -> l.createdAt?.seconds ?: 0L }
            }
            .catch { error -> unwrapAndLog(error, OperationType.LIST, "adminAuditLogs", null); throw error }

    suspend fun reviewPharmacyKyc(
        pharmacy: Pharmacy,
        targetKycStatus: KycStatus,
        reason: String,
        correctionFields: List<String> = emptyList()
    ): Result<Unit> {
        return try {
            val adminUid = requireUserId()
            val adminEmail = auth.currentUser?.email ?: "admin"
            require(reason.isNotBlank() || targetKycStatus == KycStatus.APPROVED) {
                "A reason is required when rejecting, suspending, or requesting corrections."
            }

            val approved = targetKycStatus == KycStatus.APPROVED
            val batch = db.batch()
            val pharmRef = db.collection("pharmacies").document(pharmacy.id)
            val pharmUpdates = mutableMapOf<String, Any>(
                "kycStatus" to targetKycStatus.name,
                "verified" to approved,
                "sellingEnabled" to (approved && pharmacy.subscriptionStatus in setOf("TRIAL", "ACTIVE")),
                "correctionFields" to correctionFields.take(15),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (reason.isNotBlank()) pharmUpdates["kycNotes"] = reason.trim()
            batch.update(pharmRef, pharmUpdates)

            val kycRef = db.collection("pharmacyKyc").document(pharmacy.id)
            if (kycRef.get().await().exists()) {
                val kycUpdates = mutableMapOf<String, Any>(
                    "kycStatus" to targetKycStatus.name,
                    "correctionItems" to correctionFields.take(15),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (reason.isNotBlank()) kycUpdates["reviewerNotes"] = reason.trim()
                batch.update(kycRef, kycUpdates)
            }

            val logRef = db.collection("adminAuditLogs").document()
            batch.set(
                logRef,
                mapOf(
                    "adminUid" to adminUid,
                    "adminEmail" to adminEmail,
                    "action" to "KYC_${targetKycStatus.name}",
                    "targetType" to "PHARMACY",
                    "targetId" to pharmacy.id,
                    "reason" to reason.ifBlank { "All regulatory documents verified" },
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            batch.commit().await()

            val msg = when (targetKycStatus) {
                KycStatus.APPROVED -> "Your pharmacy ${pharmacy.storeName} is now Verified and can receive requests."
                KycStatus.NEEDS_CORRECTION -> "Your KYC requires additional information: $reason"
                KycStatus.REJECTED -> "Your KYC application was rejected: $reason"
                KycStatus.SUSPENDED -> "Your pharmacy selling access was suspended: $reason"
                else -> "Your KYC status changed to ${targetKycStatus.label}."
            }
            db.collection("notifications").document().set(
                mapOf(
                    "userId" to pharmacy.ownerUid,
                    "title" to "KYC Update: ${targetKycStatus.label}",
                    "body" to msg,
                    "type" to "KYC_UPDATE",
                    "entityId" to pharmacy.id,
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "pharmacies/${pharmacy.id}")
            Result.failure(e)
        }
    }

    suspend fun manageSubscription(
        pharmacy: Pharmacy,
        newStatus: SubscriptionStatus,
        plan: SubscriptionPlan,
        extendDays: Int,
        reason: String
    ): Result<Unit> {
        return try {
            val adminUid = requireUserId()
            val adminEmail = auth.currentUser?.email ?: "admin"
            val now = System.currentTimeMillis()
            val baseEnd = maxOf(now, pharmacy.subscriptionExpiresAtMillis)
            val newEnd = if (extendDays > 0) {
                baseEnd + extendDays * 24L * 60L * 60L * 1000L
            } else {
                pharmacy.subscriptionExpiresAtMillis
            }
            val sellingAllowed = pharmacy.verified &&
                pharmacy.kycStatus == KycStatus.APPROVED.name &&
                newStatus in setOf(SubscriptionStatus.TRIAL, SubscriptionStatus.ACTIVE)

            val batch = db.batch()
            batch.update(
                db.collection("pharmacies").document(pharmacy.id),
                mapOf(
                    "subscriptionStatus" to newStatus.name,
                    "subscriptionPlan" to plan.name,
                    "subscriptionPricePkr" to plan.monthlyPkr.toLong(),
                    "subscriptionExpiresAtMillis" to newEnd,
                    "sellingEnabled" to sellingAllowed,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("subscriptions").document(),
                mapOf(
                    "pharmacyId" to pharmacy.id,
                    "pharmacyOwnerUid" to pharmacy.ownerUid,
                    "planId" to plan.name,
                    "planName" to plan.label,
                    "amountPkr" to plan.monthlyPkr.toLong(),
                    "status" to newStatus.name,
                    "periodStartMillis" to now,
                    "periodEndMillis" to newEnd,
                    "paymentMethod" to "ADMIN_MANAGED",
                    "notes" to reason.ifBlank { "Updated by Admin" },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("adminAuditLogs").document(),
                mapOf(
                    "adminUid" to adminUid,
                    "adminEmail" to adminEmail,
                    "action" to "SUBSCRIPTION_${newStatus.name}",
                    "targetType" to "PHARMACY",
                    "targetId" to pharmacy.id,
                    "reason" to reason.ifBlank { "${plan.label} (${newStatus.name})" },
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "subscriptions")
            Result.failure(e)
        }
    }

    suspend fun togglePharmacyHidden(pharmacy: Pharmacy, hidden: Boolean, reason: String): Result<Unit> {
        return try {
            val adminUid = requireUserId()
            val adminEmail = auth.currentUser?.email ?: "admin"
            val batch = db.batch()
            batch.update(
                db.collection("pharmacies").document(pharmacy.id),
                mapOf(
                    "hidden" to hidden,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("adminAuditLogs").document(),
                mapOf(
                    "adminUid" to adminUid,
                    "adminEmail" to adminEmail,
                    "action" to if (hidden) "PHARMACY_HIDDEN" else "PHARMACY_RESTORED",
                    "targetType" to "PHARMACY",
                    "targetId" to pharmacy.id,
                    "reason" to reason.ifBlank { "Visibility updated by admin" },
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "pharmacies/${pharmacy.id}")
            Result.failure(e)
        }
    }

    suspend fun saveCity(
        cityId: String?,
        name: String,
        province: String,
        active: Boolean,
        latitude: Double,
        longitude: Double
    ): Result<Unit> {
        return try {
            requireUserId()
            val id = cityId?.takeIf { it.isNotBlank() } ?: name.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_")
            val ref = db.collection("cities").document(id)
            if (ref.get().await().exists()) {
                ref.update(
                    mapOf(
                        "name" to name.trim(),
                        "province" to province.trim(),
                        "active" to active,
                        "supported" to active,
                        "latitude" to latitude,
                        "longitude" to longitude,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "name" to name.trim(),
                        "province" to province.trim(),
                        "active" to active,
                        "supported" to active,
                        "latitude" to latitude,
                        "longitude" to longitude,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "cities")
            Result.failure(e)
        }
    }

    suspend fun saveMedicine(
        name: String,
        genericName: String,
        brand: String,
        strength: String,
        dosageForm: String,
        category: String,
        commonUnits: List<String>
    ): Result<Unit> {
        return try {
            requireUserId()
            db.collection("medicines").document().set(
                mapOf(
                    "name" to name.trim(),
                    "genericName" to genericName.trim(),
                    "brand" to brand.trim(),
                    "strength" to strength.trim(),
                    "dosageForm" to dosageForm.trim(),
                    "category" to category.trim(),
                    "commonUnits" to commonUnits.take(10),
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "medicines")
            Result.failure(e)
        }
    }

    suspend fun resolveDispute(
        dispute: Dispute,
        status: DisputeStatus,
        adminNotes: String,
        resolution: String
    ): Result<Unit> {
        return try {
            val adminUid = requireUserId()
            val adminEmail = auth.currentUser?.email ?: "admin"
            val batch = db.batch()
            batch.update(
                db.collection("disputes").document(dispute.id),
                mapOf(
                    "status" to status.name,
                    "adminNotes" to adminNotes.trim(),
                    "resolution" to resolution.trim(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("adminAuditLogs").document(),
                mapOf(
                    "adminUid" to adminUid,
                    "adminEmail" to adminEmail,
                    "action" to "DISPUTE_${status.name}",
                    "targetType" to "DISPUTE",
                    "targetId" to dispute.id,
                    "reason" to resolution.ifBlank { adminNotes },
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "disputes/${dispute.id}")
            Result.failure(e)
        }
    }

    suspend fun savePlatformSettings(settings: PlatformSettings): Result<Unit> {
        return try {
            requireUserId()
            val ref = db.collection("platformSettings").document("global")
            val payload = mapOf(
                "appName" to settings.appName.trim(),
                "supportEmail" to settings.supportEmail.trim(),
                "supportPhone" to settings.supportPhone.trim(),
                "defaultQuoteExpiryMinutes" to settings.defaultQuoteExpiryMinutes.coerceIn(5L, 240L),
                "defaultTrialDays" to settings.defaultTrialDays.coerceIn(0L, 365L),
                "monthlySubscriptionPricePkr" to settings.monthlySubscriptionPricePkr.coerceAtLeast(0L),
                "commissionPercent" to settings.commissionPercent.coerceIn(0.0, 50.0),
                "maxPrescriptionSizeMb" to settings.maxPrescriptionSizeMb.coerceIn(1L, 25L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (ref.get().await().exists()) {
                ref.update(payload).await()
            } else {
                ref.set(payload + ("createdAt" to FieldValue.serverTimestamp())).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "platformSettings/global")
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
