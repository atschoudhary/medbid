package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.City
import com.example.data.model.CustomerAddress
import com.example.data.model.MedicineRecord
import com.example.data.model.NotificationItem
import com.example.data.model.Pharmacy
import com.example.data.model.PlatformSettings
import com.example.data.model.UserProfile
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

class UserAndCatalogRepository(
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

    fun observeUserProfile(uid: String): Flow<UserProfile?> =
        db.collection("users").document(uid)
            .snapshots()
            .map { it.toObject(UserProfile::class.java, ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                unwrapAndLog(error, OperationType.GET, "users/$uid", uid)
                throw error
            }

    suspend fun saveUserProfile(
        role: UserRole,
        fullName: String,
        phone: String,
        email: String,
        cityId: String,
        cityName: String,
        photoUrl: String? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauthenticated"}"
        return try {
            val activeUid = requireUserId()
            val docRef = db.collection("users").document(activeUid)
            val existing = docRef.get().await()
            if (existing.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "fullName" to fullName.trim(),
                    "phone" to phone.trim(),
                    "email" to email.trim(),
                    "cityId" to cityId,
                    "cityName" to cityName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!photoUrl.isNullOrBlank()) updates["photoUrl"] = photoUrl
                docRef.update(updates).await()
            } else {
                val payload = mutableMapOf<String, Any>(
                    "userId" to activeUid,
                    "role" to role.name,
                    "fullName" to fullName.trim(),
                    "phone" to phone.trim(),
                    "email" to email.trim(),
                    "cityId" to cityId,
                    "cityName" to cityName,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!photoUrl.isNullOrBlank()) payload["photoUrl"] = photoUrl
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeAddresses(uid: String): Flow<List<CustomerAddress>> =
        db.collection("users").document(uid).collection("addresses")
            .snapshots()
            .map { snap ->
                snap.toObjects(CustomerAddress::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.defaultAddress }
            }
            .catch { error ->
                unwrapAndLog(error, OperationType.LIST, "users/$uid/addresses", uid)
                throw error
            }

    suspend fun saveAddress(
        addressId: String?,
        label: String,
        address: String,
        cityId: String,
        cityName: String,
        area: String,
        latitude: Double,
        longitude: Double,
        notes: String?,
        defaultAddress: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauthenticated"}/addresses"
        return try {
            val activeUid = requireUserId()
            val col = db.collection("users").document(activeUid).collection("addresses")
            val docRef = if (addressId.isNullOrBlank()) col.document() else col.document(addressId)
            if (addressId.isNullOrBlank()) {
                val payload = mutableMapOf<String, Any>(
                    "userId" to activeUid,
                    "label" to label.trim(),
                    "address" to address.trim(),
                    "cityId" to cityId,
                    "cityName" to cityName,
                    "area" to area.trim(),
                    "latitude" to latitude,
                    "longitude" to longitude,
                    "defaultAddress" to defaultAddress,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!notes.isNullOrBlank()) payload["notes"] = notes.trim()
                docRef.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "label" to label.trim(),
                    "address" to address.trim(),
                    "cityId" to cityId,
                    "cityName" to cityName,
                    "area" to area.trim(),
                    "latitude" to latitude,
                    "longitude" to longitude,
                    "defaultAddress" to defaultAddress,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!notes.isNullOrBlank()) updates["notes"] = notes.trim()
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAddress(addressId: String): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauthenticated"}/addresses/$addressId"
        return try {
            val activeUid = requireUserId()
            db.collection("users").document(activeUid)
                .collection("addresses").document(addressId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeActiveCities(): Flow<List<City>> =
        db.collection("cities")
            .snapshots()
            .map { snap ->
                snap.toObjects(City::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.name }
            }
            .catch { error ->
                unwrapAndLog(error, OperationType.LIST, "cities", auth.currentUser?.uid)
                throw error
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
            val snap = ref.get().await()
            if (!snap.exists()) {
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

    fun observeActiveMedicines(): Flow<List<MedicineRecord>> =
        db.collection("medicines")
            .whereEqualTo("active", true)
            .snapshots()
            .map { snap ->
                snap.toObjects(MedicineRecord::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.name }
            }
            .catch { error ->
                unwrapAndLog(error, OperationType.LIST, "medicines", auth.currentUser?.uid)
                throw error
            }

    fun observePlatformSettings(): Flow<PlatformSettings> =
        db.collection("platformSettings").document("global")
            .snapshots()
            .map { snap ->
                snap.toObject(PlatformSettings::class.java, ServerTimestampBehavior.ESTIMATE)
                    ?: PlatformSettings()
            }
            .catch { _ ->
                emit(PlatformSettings())
            }

    fun observeVerifiedPharmaciesInCity(cityId: String): Flow<List<Pharmacy>> =
        db.collection("pharmacies")
            .whereEqualTo("cityId", cityId)
            .whereEqualTo("verified", true)
            .whereEqualTo("sellingEnabled", true)
            .whereEqualTo("hidden", false)
            .snapshots()
            .map { snap ->
                snap.toObjects(Pharmacy::class.java, ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                unwrapAndLog(error, OperationType.LIST, "pharmacies", auth.currentUser?.uid)
                throw error
            }

    fun observeNotifications(uid: String): Flow<List<NotificationItem>> =
        db.collection("notifications")
            .whereEqualTo("userId", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(NotificationItem::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                unwrapAndLog(error, OperationType.LIST, "notifications", uid)
                throw error
            }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("notifications").document(notificationId)
                .update(mapOf("read" to true))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "notifications/$notificationId")
            Result.failure(e)
        }
    }

    suspend fun sendNotification(
        userId: String,
        title: String,
        body: String,
        type: String,
        entityId: String
    ) {
        if (userId.isBlank()) return
        runCatching {
            val ref = db.collection("notifications").document()
            ref.set(
                mapOf(
                    "userId" to userId,
                    "title" to title.take(130),
                    "body" to body.take(380),
                    "type" to type.take(50),
                    "entityId" to entityId.take(120),
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }.onFailure { e ->
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.CREATE, "notifications")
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
