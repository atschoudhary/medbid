package com.example.config

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.R

/**
 * Centralized product and environment abstraction so branding, pricing,
 * regional configuration, and feature flags can be adjusted without hardcoding.
 */
object AppConfig {
    const val DEFAULT_CURRENCY_SYMBOL = "Rs."
    const val DEFAULT_QUOTE_EXPIRY_MINUTES = 30
    const val DEFAULT_TRIAL_DAYS = 30
    const val BASIC_MONTHLY_SUBSCRIPTION_PKR = 500
    const val PRO_MONTHLY_SUBSCRIPTION_PKR = 1000
    const val PREMIUM_MONTHLY_SUBSCRIPTION_PKR = 2000
    const val INITIAL_PLATFORM_COMMISSION_PERCENT = 0.0
    const val MAX_PRESCRIPTION_SIZE_MB = 10
    const val RIDER_LOCATION_INTERVAL_MS = 10_000L

    val SUPPORTED_MEDICINE_UNITS = listOf(
        "tablet",
        "strip",
        "box",
        "bottle",
        "sachet",
        "tube",
        "piece",
        "pack",
        "other"
    )

    val SUPPORTED_DOSAGE_FORMS = listOf(
        "Tablet",
        "Capsule",
        "Syrup",
        "Suspension",
        "Injection",
        "Drops",
        "Inhaler",
        "Cream / Ointment",
        "Sachet",
        "Other"
    )

    val PAKISTAN_PROVINCES = listOf(
        "Punjab",
        "Sindh",
        "Islamabad Capital Territory",
        "Khyber Pakhtunkhwa",
        "Balochistan",
        "Gilgit-Baltistan",
        "Azad Jammu & Kashmir"
    )

    /**
     * Provincial KYC document requirements so pharmacies submit accurate
     * regulatory records based on where their medical store operates.
     */
    fun requiredKycDocumentsForProvince(province: String): List<KycDocRequirement> {
        val base = listOf(
            KycDocRequirement("OWNER_CNIC_FRONT", "Owner CNIC (Front)", true),
            KycDocRequirement("OWNER_CNIC_BACK", "Owner CNIC (Back)", true),
            KycDocRequirement("DRUG_SALE_LICENSE", "Retail Drug Sale License", true),
            KycDocRequirement("QUALIFIED_PERSON_REG", "Qualified Person / Pharmacist Registration", true),
            KycDocRequirement("STORE_FRONT_PHOTO", "Store Front & Signboard Photo", true)
        )
        return when (province) {
            "Punjab" -> base + KycDocRequirement("PUNJAB_FORM_6_7", "Punjab Form-6 / Form-7 License Copy", true)
            "Sindh" -> base + KycDocRequirement("SINDH_DRUG_PERMIT", "Sindh Health Dept. Drug Permit", true)
            "Islamabad Capital Territory" -> base + KycDocRequirement("ICT_DRA_CLEARANCE", "ICT Drug Regulatory Clearance", false)
            else -> base
        }
    }

    fun appName(context: Context): String = context.getString(R.string.app_name)
    fun supportEmail(context: Context): String = context.getString(R.string.support_email)
    fun supportPhone(context: Context): String = context.getString(R.string.support_phone)

    /**
     * Opens native Google Maps navigation for pickup directions or rider delivery.
     */
    fun openMapsNavigation(context: Context, latitude: Double, longitude: Double, label: String) {
        val encodedLabel = Uri.encode(label)
        val geoUri = Uri.parse("geo:$latitude,$longitude?q=$latitude,$longitude($encodedLabel)")
        val intent = Intent(Intent.ACTION_VIEW, geoUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }.onFailure {
            val webUri = Uri.parse("https://www.google.com/maps/search/?api=1&query=$latitude,$longitude")
            context.startActivity(Intent(Intent.ACTION_VIEW, webUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        }
    }
}

data class KycDocRequirement(
    val docType: String,
    val label: String,
    val mandatory: Boolean
)
