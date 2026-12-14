package com.example.data.firebase

import com.example.config.AppConfig
import com.example.data.model.City
import com.example.data.model.KycStatus
import com.example.data.model.SubscriptionPlan
import com.example.data.model.SubscriptionStatus
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

/**
 * Development seed data manager (Pakistan cities, common medicines, platform settings,
 * and clearly marked SEED_DEMO marketplace records). Invoked explicitly by Admin.
 */
object SeedDataManager {

    val DEFAULT_PAKISTAN_CITIES = listOf(
        City(id = "lahore", name = "Lahore", province = "Punjab", active = true, supported = true, latitude = 31.5204, longitude = 74.3587),
        City(id = "karachi", name = "Karachi", province = "Sindh", active = true, supported = true, latitude = 24.8607, longitude = 67.0011),
        City(id = "islamabad", name = "Islamabad", province = "Islamabad Capital Territory", active = true, supported = true, latitude = 33.6844, longitude = 73.0479),
        City(id = "rawalpindi", name = "Rawalpindi", province = "Punjab", active = true, supported = true, latitude = 33.5651, longitude = 73.0169),
        City(id = "faisalabad", name = "Faisalabad", province = "Punjab", active = true, supported = true, latitude = 31.4504, longitude = 73.1350),
        City(id = "multan", name = "Multan", province = "Punjab", active = true, supported = true, latitude = 30.1575, longitude = 71.5249),
        City(id = "peshawar", name = "Peshawar", province = "Khyber Pakhtunkhwa", active = true, supported = true, latitude = 34.0151, longitude = 71.5249),
        City(id = "quetta", name = "Quetta", province = "Balochistan", active = true, supported = true, latitude = 30.1798, longitude = 66.9750),
        City(id = "gujranwala", name = "Gujranwala", province = "Punjab", active = true, supported = true, latitude = 32.1877, longitude = 74.1945),
        City(id = "sialkot", name = "Sialkot", province = "Punjab", active = true, supported = true, latitude = 32.4945, longitude = 74.5229),
        City(id = "hyderabad", name = "Hyderabad", province = "Sindh", active = true, supported = true, latitude = 25.3960, longitude = 68.3578),
        City(id = "bahawalpur", name = "Bahawalpur", province = "Punjab", active = true, supported = true, latitude = 29.3544, longitude = 71.6911),
        City(id = "sargodha", name = "Sargodha", province = "Punjab", active = true, supported = true, latitude = 32.0740, longitude = 72.6861),
        City(id = "sukkur", name = "Sukkur", province = "Sindh", active = true, supported = true, latitude = 27.7052, longitude = 68.8574),
        City(id = "abbottabad", name = "Abbottabad", province = "Khyber Pakhtunkhwa", active = true, supported = true, latitude = 34.1688, longitude = 73.2215),
        City(id = "mardan", name = "Mardan", province = "Khyber Pakhtunkhwa", active = true, supported = true, latitude = 34.1986, longitude = 72.0404),
        City(id = "sahiwal", name = "Sahiwal", province = "Punjab", active = true, supported = true, latitude = 30.6682, longitude = 73.1114),
        City(id = "gujrat", name = "Gujrat", province = "Punjab", active = true, supported = true, latitude = 32.5731, longitude = 74.0750),
        City(id = "wah_cantt", name = "Wah Cantt", province = "Punjab", active = true, supported = true, latitude = 33.7715, longitude = 72.7511),
        City(id = "rahim_yar_khan", name = "Rahim Yar Khan", province = "Punjab", active = true, supported = true, latitude = 28.4212, longitude = 70.2989),
        City(id = "sheikhupura", name = "Sheikhupura", province = "Punjab", active = true, supported = true, latitude = 31.7167, longitude = 73.9850),
        City(id = "mirpur", name = "Mirpur", province = "Azad Jammu & Kashmir", active = true, supported = true, latitude = 33.1480, longitude = 73.7517),
        City(id = "muzaffarabad", name = "Muzaffarabad", province = "Azad Jammu & Kashmir", active = true, supported = true, latitude = 34.3700, longitude = 73.4711),
        City(id = "gilgit", name = "Gilgit", province = "Gilgit-Baltistan", active = true, supported = true, latitude = 35.9208, longitude = 74.3144)
    )

    private data class SeedMed(
        val id: String,
        val name: String,
        val generic: String,
        val brand: String,
        val strength: String,
        val form: String,
        val category: String,
        val units: List<String>
    )

    private val SEED_MEDICINES = listOf(
        SeedMed("med_panadol_500", "Panadol", "Paracetamol", "GSK", "500mg", "Tablet", "Analgesic & Fever", listOf("tablet", "strip", "box")),
        SeedMed("med_augmentin_625", "Augmentin", "Amoxicillin + Clavulanic Acid", "GSK", "625mg", "Tablet", "Antibiotic", listOf("tablet", "strip", "box")),
        SeedMed("med_risek_20", "Risek", "Omeprazole", "Getz Pharma", "20mg", "Capsule", "Gastrointestinal", listOf("tablet", "strip", "box")),
        SeedMed("med_glucophage_500", "Glucophage", "Metformin", "Martin Dow", "500mg", "Tablet", "Diabetes", listOf("tablet", "strip", "box")),
        SeedMed("med_flagyl_400", "Flagyl", "Metronidazole", "Sanofi", "400mg", "Tablet", "Antibiotic", listOf("tablet", "strip", "box")),
        SeedMed("med_calpol_syrup", "Calpol Syrup", "Paracetamol", "GSK", "120mg/5ml", "Syrup", "Pediatric", listOf("bottle")),
        SeedMed("med_ventolin_inhaler", "Ventolin Inhaler", "Salbutamol", "GSK", "100mcg", "Inhaler", "Respiratory", listOf("piece", "box")),
        SeedMed("med_arinac_forte", "Arinac Forte", "Ibuprofen + Pseudoephedrine", "Abbott", "400mg/60mg", "Tablet", "Cold & Flu", listOf("tablet", "strip")),
        SeedMed("med_concor_5", "Concor", "Bisoprolol", "Merck", "5mg", "Tablet", "Cardiac", listOf("tablet", "strip", "box")),
        SeedMed("med_polyfax", "Polyfax Skin Ointment", "Polymyxin B + Bacitracin", "GSK", "20g", "Cream / Ointment", "Dermatology", listOf("tube"))
    )

    suspend fun seedAllDevelopmentData(db: FirebaseFirestore, adminUid: String, adminEmail: String): Result<String> {
        return try {
            val now = System.currentTimeMillis()
            val batch = db.batch()

            // 1. Platform Settings
            batch.set(
                db.collection("platformSettings").document("global"),
                mapOf(
                    "appName" to "MedBid",
                    "supportEmail" to "support@medbid.pk",
                    "supportPhone" to "+92-300-0000000",
                    "defaultQuoteExpiryMinutes" to AppConfig.DEFAULT_QUOTE_EXPIRY_MINUTES.toLong(),
                    "defaultTrialDays" to AppConfig.DEFAULT_TRIAL_DAYS.toLong(),
                    "monthlySubscriptionPricePkr" to AppConfig.BASIC_MONTHLY_SUBSCRIPTION_PKR.toLong(),
                    "commissionPercent" to AppConfig.INITIAL_PLATFORM_COMMISSION_PERCENT,
                    "maxPrescriptionSizeMb" to AppConfig.MAX_PRESCRIPTION_SIZE_MB.toLong(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            // 2. Pakistani Cities
            DEFAULT_PAKISTAN_CITIES.forEach { city ->
                batch.set(
                    db.collection("cities").document(city.id),
                    mapOf(
                        "name" to city.name,
                        "province" to city.province,
                        "active" to true,
                        "supported" to true,
                        "latitude" to city.latitude,
                        "longitude" to city.longitude,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            // 3. Master Medicine Catalog
            SEED_MEDICINES.forEach { med ->
                batch.set(
                    db.collection("medicines").document(med.id),
                    mapOf(
                        "name" to med.name,
                        "genericName" to med.generic,
                        "brand" to med.brand,
                        "strength" to med.strength,
                        "dosageForm" to med.form,
                        "category" to med.category,
                        "commonUnits" to med.units,
                        "active" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            // 4. Sample Verified Pharmacies (SEED_DEMO)
            val oneYearMs = 365L * 24L * 60L * 60L * 1000L
            val thirtyDaysMs = 30L * 24L * 60L * 60L * 1000L

            batch.set(
                db.collection("pharmacies").document("seed_pharmacy_lahore_1"),
                mapOf(
                    "ownerUid" to adminUid,
                    "storeName" to "[SEED] Al-Shifa Medicos Johar Town",
                    "storeAddress" to "Plot 14, Block G1, Johar Town, Lahore",
                    "cityId" to "lahore",
                    "cityName" to "Lahore",
                    "area" to "Johar Town",
                    "latitude" to 31.4697,
                    "longitude" to 74.2728,
                    "phone" to "+92-300-1112233",
                    "email" to "alshifa.seed@medbid.pk",
                    "licenseNumber" to "PB-LHR-60421",
                    "licenseExpiryMillis" to (now + oneYearMs),
                    "kycStatus" to KycStatus.APPROVED.name,
                    "subscriptionStatus" to SubscriptionStatus.ACTIVE.name,
                    "subscriptionPlan" to SubscriptionPlan.BASIC.name,
                    "subscriptionPricePkr" to 500L,
                    "subscriptionExpiresAtMillis" to (now + thirtyDaysMs),
                    "sellingEnabled" to true,
                    "verified" to true,
                    "hidden" to false,
                    "deliveryAvailable" to true,
                    "deliveryRadiusKm" to 12.0,
                    "deliveryFeePkr" to 80L,
                    "minimumOrderPkr" to 0L,
                    "operatingHours" to "08:00 AM - 12:00 AM",
                    "ratingAvg" to 4.8,
                    "ratingCount" to 24L,
                    "completedOrderCount" to 42L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            batch.set(
                db.collection("pharmacies").document("seed_pharmacy_lahore_2"),
                mapOf(
                    "ownerUid" to "seed_owner_lahore_2",
                    "storeName" to "[SEED] Crescent Care Pharmacy Gulberg",
                    "storeAddress" to "Main Boulevard, Gulberg III, Lahore",
                    "cityId" to "lahore",
                    "cityName" to "Lahore",
                    "area" to "Gulberg III",
                    "latitude" to 31.5102,
                    "longitude" to 74.3441,
                    "phone" to "+92-321-4455667",
                    "email" to "crescent.seed@medbid.pk",
                    "licenseNumber" to "PB-LHR-77890",
                    "licenseExpiryMillis" to (now + oneYearMs),
                    "kycStatus" to KycStatus.SUBMITTED.name,
                    "subscriptionStatus" to SubscriptionStatus.TRIAL.name,
                    "subscriptionPlan" to SubscriptionPlan.BASIC.name,
                    "subscriptionPricePkr" to 500L,
                    "subscriptionExpiresAtMillis" to (now + thirtyDaysMs),
                    "sellingEnabled" to false,
                    "verified" to false,
                    "hidden" to false,
                    "deliveryAvailable" to true,
                    "deliveryRadiusKm" to 10.0,
                    "deliveryFeePkr" to 100L,
                    "minimumOrderPkr" to 200L,
                    "operatingHours" to "24 Hours",
                    "ratingAvg" to 0.0,
                    "ratingCount" to 0L,
                    "completedOrderCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            batch.set(
                db.collection("adminAuditLogs").document(),
                mapOf(
                    "adminUid" to adminUid,
                    "adminEmail" to adminEmail,
                    "action" to "SEED_DEVELOPMENT_DATA",
                    "targetType" to "PLATFORM",
                    "targetId" to "seed",
                    "reason" to "Initialized ${DEFAULT_PAKISTAN_CITIES.size} Pakistani cities, 10 medicines, settings, and sample pharmacies",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            batch.commit().await()
            Result.success("Seeded ${DEFAULT_PAKISTAN_CITIES.size} Pakistani cities, 10 medicines, platform settings, and sample pharmacies.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "seed")
            Result.failure(e)
        }
    }
}
