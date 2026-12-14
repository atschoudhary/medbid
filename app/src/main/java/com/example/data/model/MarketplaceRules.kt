package com.example.data.model

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure deterministic marketplace business rules, calculations, and validations.
 * Thoroughly unit-tested in JVM/Robolectric tests.
 */
object MarketplaceRules {

    fun calculateItemSubtotalPkr(
        availability: ItemAvailability,
        offeredQty: Long,
        unitPricePkr: Long
    ): Long {
        if (availability == ItemAvailability.UNAVAILABLE) return 0L
        if (offeredQty <= 0L || unitPricePkr < 0L) return 0L
        return offeredQty * unitPricePkr
    }

    data class QuoteTotals(
        val medicineSubtotalPkr: Long,
        val deliveryFeePkr: Long,
        val platformFeePkr: Long,
        val grandTotalPkr: Long
    )

    fun calculateQuoteTotals(
        items: List<QuoteItem>,
        fulfillmentType: FulfillmentType,
        deliveryFeePkr: Long,
        platformFeePkr: Long = 0L
    ): QuoteTotals {
        val medSubtotal = items.sumOf { item ->
            val avail = ItemAvailability.fromRaw(item.availability)
            calculateItemSubtotalPkr(avail, item.offeredQty, item.unitPricePkr)
        }
        val effectiveDelivery = if (fulfillmentType == FulfillmentType.PICKUP) 0L else deliveryFeePkr.coerceAtLeast(0L)
        val effectivePlatformFee = platformFeePkr.coerceAtLeast(0L)
        return QuoteTotals(
            medicineSubtotalPkr = medSubtotal,
            deliveryFeePkr = effectiveDelivery,
            platformFeePkr = effectivePlatformFee,
            grandTotalPkr = medSubtotal + effectiveDelivery + effectivePlatformFee
        )
    }

    fun summarizeAvailability(items: List<QuoteItem>): String {
        if (items.isEmpty()) return "Prescription quoted"
        val availableCount = items.count { it.availability == ItemAvailability.AVAILABLE.name }
        val partialCount = items.count { it.availability == ItemAvailability.PARTIALLY_AVAILABLE.name }
        val unavailableCount = items.count { it.availability == ItemAvailability.UNAVAILABLE.name }
        return buildString {
            append("$availableCount/${items.size} full")
            if (partialCount > 0) append(", $partialCount partial")
            if (unavailableCount > 0) append(", $unavailableCount unavailable")
        }
    }

    fun normalizeCityId(cityName: String): String =
        cityName.trim()
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .ifBlank { "lahore" }

    fun buildCustomCity(
        name: String,
        province: String = "Punjab",
        latitude: Double = 31.5204,
        longitude: Double = 74.3587
    ): City {
        val cleanName = name.trim()
        val cleanProvince = province.trim().ifBlank { "Punjab" }
        return City(
            id = normalizeCityId(cleanName),
            name = cleanName,
            province = cleanProvince,
            active = true,
            supported = true,
            latitude = latitude,
            longitude = longitude
        )
    }

    /**
     * Checks all mandatory eligibility criteria before routing customer requests to a pharmacy.
     */
    fun isPharmacyEligibleForMatching(
        pharmacy: Pharmacy,
        cityId: String,
        fulfillmentType: FulfillmentType,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (pharmacy.hidden) return false
        if (pharmacy.cityId.isBlank() || cityId.isBlank()) return false
        if (normalizeCityId(pharmacy.cityId) != normalizeCityId(cityId)) return false
        if (KycStatus.fromRaw(pharmacy.kycStatus) != KycStatus.APPROVED) return false
        if (!pharmacy.verified || !pharmacy.sellingEnabled) return false
        if (pharmacy.licenseExpiryMillis in 1..nowMillis) return false
        val subStatus = SubscriptionStatus.fromRaw(pharmacy.subscriptionStatus)
        if (subStatus !in setOf(SubscriptionStatus.TRIAL, SubscriptionStatus.ACTIVE)) return false
        if (pharmacy.subscriptionExpiresAtMillis in 1..nowMillis) return false
        if (fulfillmentType == FulfillmentType.DELIVERY && !pharmacy.deliveryAvailable) return false
        return true
    }

    fun isQuoteAcceptable(quote: Quote, nowMillis: Long = System.currentTimeMillis()): Boolean {
        return QuoteStatus.fromRaw(quote.status) == QuoteStatus.ACTIVE && quote.expiresAtMillis > nowMillis
    }

    fun isLicenseExpiringSoon(pharmacy: Pharmacy, nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (pharmacy.licenseExpiryMillis <= 0L) return false
        val thirtyDaysMs = 30L * 24L * 60L * 60L * 1000L
        return pharmacy.licenseExpiryMillis in (nowMillis + 1)..(nowMillis + thirtyDaysMs)
    }

    fun isValidOrderTransition(
        from: OrderStatus,
        to: OrderStatus,
        fulfillmentType: FulfillmentType,
        actorRole: UserRole
    ): Boolean {
        if (from.terminal) return false
        if (actorRole == UserRole.ADMIN) return true

        return when (actorRole) {
            UserRole.CUSTOMER -> {
                from == OrderStatus.PENDING_PHARMACY_CONFIRMATION && to == OrderStatus.CANCELLED
            }
            UserRole.PHARMACY -> when (from) {
                OrderStatus.PENDING_PHARMACY_CONFIRMATION -> to in setOf(OrderStatus.CONFIRMED, OrderStatus.REJECTED)
                OrderStatus.CONFIRMED -> to in setOf(OrderStatus.PREPARING, OrderStatus.REJECTED)
                OrderStatus.PREPARING -> {
                    if (fulfillmentType == FulfillmentType.PICKUP) {
                        to == OrderStatus.READY_FOR_PICKUP
                    } else {
                        to in setOf(OrderStatus.READY_FOR_PICKUP, OrderStatus.OUT_FOR_DELIVERY)
                    }
                }
                OrderStatus.READY_FOR_PICKUP -> {
                    if (fulfillmentType == FulfillmentType.PICKUP) {
                        to == OrderStatus.PICKED_UP
                    } else {
                        to in setOf(OrderStatus.OUT_FOR_DELIVERY, OrderStatus.DELIVERED)
                    }
                }
                OrderStatus.OUT_FOR_DELIVERY -> to == OrderStatus.DELIVERED
                else -> false
            }
            UserRole.RIDER -> when (from) {
                OrderStatus.CONFIRMED, OrderStatus.PREPARING, OrderStatus.READY_FOR_PICKUP -> to == OrderStatus.OUT_FOR_DELIVERY
                OrderStatus.OUT_FOR_DELIVERY -> to == OrderStatus.DELIVERED
                else -> false
            }
            UserRole.ADMIN -> true
        }
    }

    fun validatePakistaniPhone(phone: String): Boolean {
        val cleaned = phone.trim().replace(" ", "").replace("-", "")
        return cleaned.matches(Regex("^(\\+92|0)3[0-9]{9}$")) ||
            cleaned.matches(Regex("^\\+?[0-9]{10,15}$"))
    }

    fun validateCnic(cnic: String): Boolean {
        val cleaned = cnic.trim()
        return cleaned.matches(Regex("^[0-9]{5}-[0-9]{7}-[0-9]$")) ||
            cleaned.matches(Regex("^[0-9]{13}$"))
    }

    fun validateAttachment(mimeType: String, sizeBytes: Long, maxMb: Long): String? {
        val allowed = setOf("image/jpeg", "image/jpg", "image/png", "application/pdf")
        if (mimeType.lowercase() !in allowed) {
            return "Only JPG, JPEG, PNG, or PDF files are supported."
        }
        val maxBytes = maxMb * 1024L * 1024L
        if (sizeBytes <= 0L || sizeBytes > maxBytes) {
            return "File must be smaller than $maxMb MB."
        }
        return null
    }

    fun haversineDistanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        val km = r * c
        return (km * 10.0).roundToInt() / 10.0
    }

    fun formatCountdown(expiresAtMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        val diff = (expiresAtMillis - nowMillis).coerceAtLeast(0L)
        val totalSeconds = diff / 1000L
        val mins = totalSeconds / 60L
        val secs = totalSeconds % 60L
        return "%02d:%02d".format(mins, secs)
    }
}
