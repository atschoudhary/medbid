package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class UserRole {
    CUSTOMER,
    PHARMACY,
    RIDER,
    ADMIN;

    companion object {
        fun fromRaw(raw: String?): UserRole =
            entries.firstOrNull { it.name == raw } ?: CUSTOMER
    }
}

enum class FulfillmentType(val label: String) {
    DELIVERY("Delivery"),
    PICKUP("Pickup");

    companion object {
        fun fromRaw(raw: String?): FulfillmentType =
            entries.firstOrNull { it.name == raw } ?: DELIVERY
    }
}

enum class RequestStatus(val label: String) {
    DRAFT("Saved"),
    SUBMITTED("Finding Pharmacies"),
    MATCHING("Notifying Stores"),
    OPEN_FOR_QUOTES("Receiving Quotes"),
    QUOTE_SELECTED("Quote Selected"),
    ORDER_CREATED("Order Placed"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled"),
    EXPIRED("Expired");

    companion object {
        fun fromRaw(raw: String?): RequestStatus =
            entries.firstOrNull { it.name == raw } ?: OPEN_FOR_QUOTES
    }
}

enum class QuoteStatus(val label: String) {
    DRAFT("Draft"),
    SUBMITTED("Submitted"),
    ACTIVE("Active"),
    ACCEPTED("Accepted"),
    NOT_SELECTED("Not Selected"),
    REJECTED("Rejected"),
    EXPIRED("Expired"),
    WITHDRAWN("Withdrawn");

    companion object {
        fun fromRaw(raw: String?): QuoteStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

enum class ItemAvailability(val label: String) {
    AVAILABLE("Available"),
    PARTIALLY_AVAILABLE("Partially Available"),
    UNAVAILABLE("Unavailable");

    companion object {
        fun fromRaw(raw: String?): ItemAvailability =
            entries.firstOrNull { it.name == raw } ?: AVAILABLE
    }
}

enum class OrderStatus(val label: String) {
    PENDING_PHARMACY_CONFIRMATION("Pending Confirmation"),
    CONFIRMED("Confirmed"),
    PREPARING("Preparing"),
    READY_FOR_PICKUP("Ready for Pickup"),
    OUT_FOR_DELIVERY("Out for Delivery"),
    DELIVERED("Delivered"),
    PICKED_UP("Picked Up"),
    CANCELLED("Cancelled"),
    REJECTED("Rejected"),
    EXPIRED("Expired");

    val terminal: Boolean
        get() = this in setOf(DELIVERED, PICKED_UP, CANCELLED, REJECTED, EXPIRED)

    companion object {
        fun fromRaw(raw: String?): OrderStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING_PHARMACY_CONFIRMATION
    }
}

enum class KycStatus(val label: String) {
    DRAFT("Setup Incomplete"),
    SUBMITTED("Under Verification"),
    UNDER_REVIEW("Under Verification"),
    NEEDS_CORRECTION("Needs Correction"),
    APPROVED("Verified"),
    REJECTED("Declined"),
    SUSPENDED("Paused");

    companion object {
        fun fromRaw(raw: String?): KycStatus =
            entries.firstOrNull { it.name == raw } ?: DRAFT
    }
}

enum class SubscriptionStatus(val label: String) {
    TRIAL("30-Day Free Trial"),
    ACTIVE("Active"),
    PAST_DUE("Past Due"),
    EXPIRED("Expired"),
    CANCELLED("Cancelled"),
    SUSPENDED("Suspended");

    companion object {
        fun fromRaw(raw: String?): SubscriptionStatus =
            entries.firstOrNull { it.name == raw } ?: TRIAL
    }
}

enum class SubscriptionPlan(val label: String, val monthlyPkr: Int) {
    BASIC("Basic Marketplace Access", 500),
    PRO("Pro Pharmacy Growth", 1000),
    PREMIUM("Premium Multi-Branch", 2000);

    companion object {
        fun fromRaw(raw: String?): SubscriptionPlan =
            entries.firstOrNull { it.name == raw } ?: BASIC
    }
}

enum class PaymentMethod(val label: String) {
    CASH_ON_DELIVERY("Cash on Delivery"),
    PAY_AT_PICKUP("Pay at Pickup");

    companion object {
        fun fromRaw(raw: String?): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: CASH_ON_DELIVERY
    }
}

enum class PaymentStatus(val label: String) {
    PENDING("Pending"),
    PAID("Paid"),
    REFUNDED("Refunded");

    companion object {
        fun fromRaw(raw: String?): PaymentStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class DisputeStatus(val label: String) {
    OPEN("Open"),
    UNDER_REVIEW("Under Review"),
    RESOLVED("Resolved"),
    CLOSED("Closed");

    companion object {
        fun fromRaw(raw: String?): DisputeStatus =
            entries.firstOrNull { it.name == raw } ?: OPEN
    }
}

enum class QuoteSortOption(val label: String) {
    LOWEST_TOTAL("Lowest Total"),
    FASTEST_DELIVERY("Fastest ETA"),
    HIGHEST_RATING("Highest Rating"),
    NEAREST_PHARMACY("Nearest")
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = UserRole.CUSTOMER.name,
    val fullName: String = "",
    val phone: String = "",
    val email: String = "",
    val cityId: String = "",
    val cityName: String = "",
    val photoUrl: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CustomerAddress(
    @DocumentId val id: String = "",
    val userId: String = "",
    val label: String = "",
    val address: String = "",
    val cityId: String = "",
    val cityName: String = "",
    val area: String = "",
    val latitude: Double = 31.5204,
    val longitude: Double = 74.3587,
    val notes: String? = null,
    val defaultAddress: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class City(
    @DocumentId val id: String = "",
    val name: String = "",
    val province: String = "",
    val active: Boolean = true,
    val supported: Boolean = true,
    val latitude: Double = 31.5204,
    val longitude: Double = 74.3587,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MedicineRecord(
    @DocumentId val id: String = "",
    val name: String = "",
    val genericName: String = "",
    val brand: String = "",
    val strength: String = "",
    val dosageForm: String = "",
    val category: String = "",
    val commonUnits: List<String> = emptyList(),
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PlatformSettings(
    @DocumentId val id: String = "",
    val appName: String = "MedBid",
    val supportEmail: String = "support@medbid.pk",
    val supportPhone: String = "+92-300-0000000",
    val defaultQuoteExpiryMinutes: Long = 30L,
    val defaultTrialDays: Long = 30L,
    val monthlySubscriptionPricePkr: Long = 500L,
    val commissionPercent: Double = 0.0,
    val maxPrescriptionSizeMb: Long = 10L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Pharmacy(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val storeName: String = "",
    val storeAddress: String = "",
    val cityId: String = "",
    val cityName: String = "",
    val area: String = "",
    val latitude: Double = 31.5204,
    val longitude: Double = 74.3587,
    val phone: String = "",
    val email: String = "",
    val licenseNumber: String = "",
    val licenseExpiryMillis: Long = 0L,
    val kycStatus: String = KycStatus.DRAFT.name,
    val kycNotes: String? = null,
    val correctionFields: List<String> = emptyList(),
    val subscriptionStatus: String = SubscriptionStatus.TRIAL.name,
    val subscriptionPlan: String = SubscriptionPlan.BASIC.name,
    val subscriptionPricePkr: Long = 500L,
    val subscriptionExpiresAtMillis: Long = 0L,
    val sellingEnabled: Boolean = false,
    val verified: Boolean = false,
    val hidden: Boolean = false,
    val deliveryAvailable: Boolean = true,
    val deliveryRadiusKm: Double = 10.0,
    val deliveryFeePkr: Long = 100L,
    val minimumOrderPkr: Long = 0L,
    val operatingHours: String = "09:00 AM - 11:00 PM",
    val ratingAvg: Double = 0.0,
    val ratingCount: Long = 0L,
    val completedOrderCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PharmacyKyc(
    @DocumentId val id: String = "",
    val pharmacyId: String = "",
    val ownerUid: String = "",
    val province: String = "Punjab",
    val ownerName: String = "",
    val ownerCnic: String = "",
    val ownerPhone: String = "",
    val ownerEmail: String = "",
    val ownerAddress: String = "",
    val licenseNumber: String = "",
    val licenseType: String = "Retail Pharmacy (Form-6)",
    val licenseAuthority: String = "Provincial Drug Control Authority",
    val licenseIssueDate: String = "",
    val licenseExpiryDate: String = "",
    val qualifiedPersonName: String = "",
    val qualifiedPersonReg: String = "",
    val kycStatus: String = KycStatus.DRAFT.name,
    val reviewerNotes: String? = null,
    val correctionItems: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PharmacyDocument(
    @DocumentId val id: String = "",
    val pharmacyId: String = "",
    val ownerUid: String = "",
    val docType: String = "",
    val fileName: String = "",
    val mimeType: String = "image/jpeg",
    val sizeBytes: Long = 0L,
    val storagePath: String = "",
    val previewBase64: String? = null,
    val status: String = "PENDING",
    val adminComment: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Rider(
    @DocumentId val id: String = "",
    val pharmacyId: String = "",
    val pharmacyOwnerUid: String = "",
    val riderUid: String? = null,
    val name: String = "",
    val phone: String = "",
    val email: String = "",
    val vehicleType: String = "Motorcycle",
    val vehicleNumber: String = "",
    val active: Boolean = true,
    val online: Boolean = false,
    val currentLat: Double = 31.5204,
    val currentLng: Double = 74.3587,
    val lastLocationUpdatedMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RequestedMedicineItem(
    val itemId: String = "",
    val medicineName: String = "",
    val strength: String = "",
    val dosageForm: String = "Tablet",
    val quantity: Long = 1L,
    val unit: String = "tablet",
    val notes: String = ""
)

@Keep
@IgnoreExtraProperties
data class MedicineRequest(
    @DocumentId val id: String = "",
    val requestCode: String = "",
    val customerUid: String = "",
    val customerArea: String = "",
    val cityId: String = "",
    val cityName: String = "",
    val fulfillmentType: String = FulfillmentType.DELIVERY.name,
    val deliveryLat: Double = 31.5204,
    val deliveryLng: Double = 74.3587,
    val preferredTime: String? = null,
    val notes: String? = null,
    val hasPrescription: Boolean = false,
    val prescriptionFileName: String? = null,
    val prescriptionMimeType: String? = null,
    val items: List<RequestedMedicineItem> = emptyList(),
    val eligiblePharmacyUids: List<String> = emptyList(),
    val eligiblePharmacyIds: List<String> = emptyList(),
    val quoteCount: Long = 0L,
    val selectedQuoteId: String? = null,
    val status: String = RequestStatus.OPEN_FOR_QUOTES.name,
    val expiresAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RequestPrescription(
    @DocumentId val id: String = "",
    val requestId: String = "",
    val customerUid: String = "",
    val eligiblePharmacyUids: List<String> = emptyList(),
    val fileName: String = "",
    val mimeType: String = "image/jpeg",
    val sizeBytes: Long = 0L,
    val storagePath: String = "",
    val previewBase64: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class QuoteItem(
    val itemId: String = "",
    val medicineName: String = "",
    val strength: String = "",
    val requestedQty: Long = 1L,
    val requestedUnit: String = "tablet",
    val availability: String = ItemAvailability.AVAILABLE.name,
    val offeredQty: Long = 1L,
    val offeredUnit: String = "tablet",
    val unitPricePkr: Long = 0L,
    val subtotalPkr: Long = 0L,
    val notes: String = ""
)

@Keep
@IgnoreExtraProperties
data class Quote(
    @DocumentId val id: String = "",
    val requestId: String = "",
    val customerUid: String = "",
    val pharmacyId: String = "",
    val pharmacyOwnerUid: String = "",
    val pharmacyName: String = "",
    val pharmacyVerified: Boolean = false,
    val pharmacyRating: Double = 0.0,
    val pharmacyCompletedOrders: Long = 0L,
    val pharmacyDistanceKm: Double = 1.5,
    val cityId: String = "",
    val fulfillmentType: String = FulfillmentType.DELIVERY.name,
    val items: List<QuoteItem> = emptyList(),
    val medicineSubtotalPkr: Long = 0L,
    val deliveryFeePkr: Long = 0L,
    val platformFeePkr: Long = 0L,
    val grandTotalPkr: Long = 0L,
    val etaMinutes: Long = 35L,
    val availabilitySummary: String = "",
    val notes: String? = null,
    val status: String = QuoteStatus.ACTIVE.name,
    val expiresAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Order(
    @DocumentId val id: String = "",
    val orderNumber: String = "",
    val requestId: String = "",
    val quoteId: String = "",
    val customerUid: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val deliveryAddress: String = "",
    val deliveryArea: String = "",
    val deliveryLat: Double = 31.5204,
    val deliveryLng: Double = 74.3587,
    val cityId: String = "",
    val cityName: String = "",
    val pharmacyId: String = "",
    val pharmacyOwnerUid: String = "",
    val pharmacyName: String = "",
    val pharmacyAddress: String = "",
    val pharmacyPhone: String = "",
    val pharmacyLat: Double = 31.5204,
    val pharmacyLng: Double = 74.3587,
    val pharmacyHours: String = "",
    val fulfillmentType: String = FulfillmentType.DELIVERY.name,
    val paymentMethod: String = PaymentMethod.CASH_ON_DELIVERY.name,
    val paymentStatus: String = PaymentStatus.PENDING.name,
    val status: String = OrderStatus.PENDING_PHARMACY_CONFIRMATION.name,
    val items: List<QuoteItem> = emptyList(),
    val medicineSubtotalPkr: Long = 0L,
    val deliveryFeePkr: Long = 0L,
    val platformFeePkr: Long = 0L,
    val grandTotalPkr: Long = 0L,
    val riderId: String? = null,
    val riderUid: String? = null,
    val riderName: String? = null,
    val riderPhone: String? = null,
    val riderVehicle: String? = null,
    val pickupInstructions: String? = null,
    val proofOfDeliveryNote: String? = null,
    val reviewed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DeliveryTracking(
    @DocumentId val id: String = "",
    val orderId: String = "",
    val customerUid: String = "",
    val pharmacyOwnerUid: String = "",
    val riderUid: String = "",
    val riderLat: Double = 31.5204,
    val riderLng: Double = 74.3587,
    val heading: Double = 0.0,
    val etaMinutes: Long = 20L,
    val trackingActive: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NotificationItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val body: String = "",
    val type: String = "GENERAL",
    val entityId: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Review(
    @DocumentId val id: String = "",
    val orderId: String = "",
    val customerUid: String = "",
    val customerName: String = "",
    val pharmacyId: String = "",
    val pharmacyRating: Long = 5L,
    val deliveryRating: Long = 5L,
    val comment: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Dispute(
    @DocumentId val id: String = "",
    val orderId: String = "",
    val reporterUid: String = "",
    val reporterRole: String = UserRole.CUSTOMER.name,
    val customerUid: String = "",
    val pharmacyOwnerUid: String = "",
    val type: String = "",
    val description: String = "",
    val status: String = DisputeStatus.OPEN.name,
    val adminNotes: String? = null,
    val resolution: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SubscriptionRecord(
    @DocumentId val id: String = "",
    val pharmacyId: String = "",
    val pharmacyOwnerUid: String = "",
    val planId: String = SubscriptionPlan.BASIC.name,
    val planName: String = SubscriptionPlan.BASIC.label,
    val amountPkr: Long = 500L,
    val status: String = SubscriptionStatus.TRIAL.name,
    val periodStartMillis: Long = 0L,
    val periodEndMillis: Long = 0L,
    val paymentMethod: String = "FREE_TRIAL",
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminAuditLog(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val adminEmail: String = "",
    val action: String = "",
    val targetType: String = "",
    val targetId: String = "",
    val reason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
