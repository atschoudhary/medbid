package com.example

import com.example.config.AppConfig
import com.example.data.firebase.SeedDataManager
import com.example.data.model.FulfillmentType
import com.example.data.model.ItemAvailability
import com.example.data.model.KycStatus
import com.example.data.model.MarketplaceRules
import com.example.data.model.OrderStatus
import com.example.data.model.Pharmacy
import com.example.data.model.Quote
import com.example.data.model.QuoteItem
import com.example.data.model.QuoteStatus
import com.example.data.model.SubscriptionStatus
import com.example.data.model.UserRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MarketplaceTests {

    @Test
    fun quoteCalculation_handlesUnitsPartialAndUnavailableItems() {
        val items = listOf(
            QuoteItem(
                itemId = "1",
                medicineName = "Panadol",
                availability = ItemAvailability.AVAILABLE.name,
                offeredQty = 2L,
                offeredUnit = "strip",
                unitPricePkr = 45L,
                subtotalPkr = 90L
            ),
            QuoteItem(
                itemId = "2",
                medicineName = "Augmentin",
                availability = ItemAvailability.PARTIALLY_AVAILABLE.name,
                offeredQty = 1L,
                offeredUnit = "strip",
                unitPricePkr = 320L,
                subtotalPkr = 320L
            ),
            QuoteItem(
                itemId = "3",
                medicineName = "Insulin",
                availability = ItemAvailability.UNAVAILABLE.name,
                offeredQty = 0L,
                offeredUnit = "box",
                unitPricePkr = 999L,
                subtotalPkr = 0L
            )
        )

        val deliveryTotals = MarketplaceRules.calculateQuoteTotals(
            items = items,
            fulfillmentType = FulfillmentType.DELIVERY,
            deliveryFeePkr = 120L,
            platformFeePkr = 0L
        )
        assertEquals(410L, deliveryTotals.medicineSubtotalPkr)
        assertEquals(120L, deliveryTotals.deliveryFeePkr)
        assertEquals(530L, deliveryTotals.grandTotalPkr)

        val pickupTotals = MarketplaceRules.calculateQuoteTotals(
            items = items,
            fulfillmentType = FulfillmentType.PICKUP,
            deliveryFeePkr = 120L,
            platformFeePkr = 0L
        )
        assertEquals(410L, pickupTotals.medicineSubtotalPkr)
        assertEquals(0L, pickupTotals.deliveryFeePkr)
        assertEquals(410L, pickupTotals.grandTotalPkr)

        assertEquals("1/3 full, 1 partial, 1 unavailable", MarketplaceRules.summarizeAvailability(items))
    }

    @Test
    fun pharmacyMatchingEligibility_enforcesKycSubscriptionAndCity() {
        val now = 1_700_000_000_000L
        val validPharmacy = Pharmacy(
            id = "pharm1",
            ownerUid = "owner1",
            storeName = "Lahore Care",
            cityId = "lahore",
            kycStatus = KycStatus.APPROVED.name,
            verified = true,
            sellingEnabled = true,
            hidden = false,
            deliveryAvailable = true,
            licenseExpiryMillis = now + 10_000_000L,
            subscriptionStatus = SubscriptionStatus.TRIAL.name,
            subscriptionExpiresAtMillis = now + 10_000_000L
        )

        assertTrue(MarketplaceRules.isPharmacyEligibleForMatching(validPharmacy, "lahore", FulfillmentType.DELIVERY, now))
        assertFalse(MarketplaceRules.isPharmacyEligibleForMatching(validPharmacy, "karachi", FulfillmentType.DELIVERY, now))
        assertFalse(
            MarketplaceRules.isPharmacyEligibleForMatching(
                validPharmacy.copy(kycStatus = KycStatus.SUBMITTED.name),
                "lahore",
                FulfillmentType.DELIVERY,
                now
            )
        )
        assertFalse(
            MarketplaceRules.isPharmacyEligibleForMatching(
                validPharmacy.copy(subscriptionStatus = SubscriptionStatus.EXPIRED.name),
                "lahore",
                FulfillmentType.DELIVERY,
                now
            )
        )
        assertFalse(
            MarketplaceRules.isPharmacyEligibleForMatching(
                validPharmacy.copy(hidden = true),
                "lahore",
                FulfillmentType.DELIVERY,
                now
            )
        )
        assertFalse(
            MarketplaceRules.isPharmacyEligibleForMatching(
                validPharmacy.copy(deliveryAvailable = false),
                "lahore",
                FulfillmentType.DELIVERY,
                now
            )
        )
        assertTrue(
            MarketplaceRules.isPharmacyEligibleForMatching(
                validPharmacy.copy(deliveryAvailable = false),
                "lahore",
                FulfillmentType.PICKUP,
                now
            )
        )
    }

    @Test
    fun orderStateMachine_preventsInvalidAndTerminalTransitions() {
        assertTrue(
            MarketplaceRules.isValidOrderTransition(
                OrderStatus.PENDING_PHARMACY_CONFIRMATION,
                OrderStatus.CONFIRMED,
                FulfillmentType.DELIVERY,
                UserRole.PHARMACY
            )
        )
        assertTrue(
            MarketplaceRules.isValidOrderTransition(
                OrderStatus.PENDING_PHARMACY_CONFIRMATION,
                OrderStatus.CANCELLED,
                FulfillmentType.DELIVERY,
                UserRole.CUSTOMER
            )
        )
        assertFalse(
            MarketplaceRules.isValidOrderTransition(
                OrderStatus.PREPARING,
                OrderStatus.CANCELLED,
                FulfillmentType.DELIVERY,
                UserRole.CUSTOMER
            )
        )
        assertFalse(
            MarketplaceRules.isValidOrderTransition(
                OrderStatus.DELIVERED,
                OrderStatus.CONFIRMED,
                FulfillmentType.DELIVERY,
                UserRole.PHARMACY
            )
        )
        assertTrue(
            MarketplaceRules.isValidOrderTransition(
                OrderStatus.READY_FOR_PICKUP,
                OrderStatus.OUT_FOR_DELIVERY,
                FulfillmentType.DELIVERY,
                UserRole.RIDER
            )
        )
    }

    @Test
    fun pakistaniValidationAttachmentsAndConfig_workCorrectly() {
        assertTrue(MarketplaceRules.validateCnic("35202-1234567-1"))
        assertTrue(MarketplaceRules.validateCnic("3520212345671"))
        assertFalse(MarketplaceRules.validateCnic("1234"))

        assertTrue(MarketplaceRules.validatePakistaniPhone("+923001234567"))
        assertTrue(MarketplaceRules.validatePakistaniPhone("03211234567"))
        assertFalse(MarketplaceRules.validatePakistaniPhone("123"))

        assertNull(MarketplaceRules.validateAttachment("image/jpeg", 500_000L, 10L))
        assertNull(MarketplaceRules.validateAttachment("application/pdf", 2_000_000L, 10L))
        assertNotNull(MarketplaceRules.validateAttachment("text/plain", 500L, 10L))
        assertNotNull(MarketplaceRules.validateAttachment("image/png", 15 * 1024L * 1024L, 10L))

        val now = 1_700_000_000_000L
        assertTrue(MarketplaceRules.isQuoteAcceptable(Quote(status = QuoteStatus.ACTIVE.name, expiresAtMillis = now + 60_000L), now))
        assertFalse(MarketplaceRules.isQuoteAcceptable(Quote(status = QuoteStatus.ACTIVE.name, expiresAtMillis = now - 1_000L), now))

        assertEquals("Rs.", AppConfig.DEFAULT_CURRENCY_SYMBOL)
        assertEquals(500, AppConfig.BASIC_MONTHLY_SUBSCRIPTION_PKR)
        assertEquals(30, AppConfig.DEFAULT_TRIAL_DAYS)
        assertTrue(AppConfig.requiredKycDocumentsForProvince("Punjab").any { it.docType == "PUNJAB_FORM_6_7" })
        assertTrue(AppConfig.requiredKycDocumentsForProvince("Sindh").any { it.docType == "SINDH_DRUG_PERMIT" })
    }

    @Test
    fun flexibleCityNormalizationAndSharedCatalog_workAcrossCustomersAndPharmacies() {
        assertEquals("sialkot", MarketplaceRules.normalizeCityId("Sialkot"))
        assertEquals("rahim_yar_khan", MarketplaceRules.normalizeCityId("  Rahim Yar Khan "))
        assertEquals("wah_cantt", MarketplaceRules.normalizeCityId("Wah-Cantt"))
        assertEquals("lahore", MarketplaceRules.normalizeCityId("   "))

        val customCity = MarketplaceRules.buildCustomCity("Dera Ghazi Khan", "Punjab")
        assertEquals("dera_ghazi_khan", customCity.id)
        assertEquals("Dera Ghazi Khan", customCity.name)
        assertEquals("Punjab", customCity.province)
        assertTrue(customCity.active)
        assertTrue(customCity.supported)

        val now = 1_700_000_000_000L
        val pharmacy = Pharmacy(
            id = "pharm_custom",
            ownerUid = "owner_custom",
            storeName = "DGK Care Pharmacy",
            cityId = customCity.id,
            cityName = customCity.name,
            kycStatus = KycStatus.APPROVED.name,
            verified = true,
            sellingEnabled = true,
            hidden = false,
            deliveryAvailable = true,
            licenseExpiryMillis = now + 10_000_000L,
            subscriptionStatus = SubscriptionStatus.TRIAL.name,
            subscriptionExpiresAtMillis = now + 10_000_000L
        )
        assertTrue(MarketplaceRules.isPharmacyEligibleForMatching(pharmacy, "Dera Ghazi Khan", FulfillmentType.DELIVERY, now))
        assertTrue(MarketplaceRules.isPharmacyEligibleForMatching(pharmacy, "dera_ghazi_khan", FulfillmentType.PICKUP, now))
        assertFalse(MarketplaceRules.isPharmacyEligibleForMatching(pharmacy, "Lahore", FulfillmentType.DELIVERY, now))

        val cities = SeedDataManager.DEFAULT_PAKISTAN_CITIES
        assertTrue(cities.size >= 20)
        assertEquals(cities.size, cities.map { it.id }.distinct().size)
        assertTrue(cities.all { it.active && it.supported && it.id == MarketplaceRules.normalizeCityId(it.name) })
    }
}
