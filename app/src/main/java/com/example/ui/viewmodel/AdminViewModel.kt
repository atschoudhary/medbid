package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.SeedDataManager
import com.example.data.firebase.friendlyErrorMessage
import com.example.data.model.AdminAuditLog
import com.example.data.model.City
import com.example.data.model.Dispute
import com.example.data.model.DisputeStatus
import com.example.data.model.KycStatus
import com.example.data.model.MedicineRequest
import com.example.data.model.Order
import com.example.data.model.Pharmacy
import com.example.data.model.PharmacyDocument
import com.example.data.model.PharmacyKyc
import com.example.data.model.PlatformSettings
import com.example.data.model.SubscriptionPlan
import com.example.data.model.SubscriptionRecord
import com.example.data.model.SubscriptionStatus
import com.example.data.model.UserProfile
import com.example.data.repository.PharmacyAndAdminRepository
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AdminViewModel(
    private val adminRepo: PharmacyAndAdminRepository,
    private val db: FirebaseFirestore,
    val adminUid: String,
    val adminEmail: String
) : ViewModel() {

    val pharmacies: StateFlow<List<Pharmacy>> =
        adminRepo.observeAllPharmacies().catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val kycRecords: StateFlow<List<PharmacyKyc>> =
        adminRepo.observeAllPharmacyKyc().catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val requests: StateFlow<List<MedicineRequest>> =
        adminRepo.observeAllRequests().catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val orders: StateFlow<List<Order>> =
        adminRepo.observeAllOrders().catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val disputes: StateFlow<List<Dispute>> =
        adminRepo.observeAllDisputes().catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val users: StateFlow<List<UserProfile>> =
        adminRepo.observeAllUsers().catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val subscriptions: StateFlow<List<SubscriptionRecord>> =
        adminRepo.observeAllSubscriptions().catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val auditLogs: StateFlow<List<AdminAuditLog>> =
        adminRepo.observeAuditLogs().catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    fun clearFeedback() {
        _feedback.value = null
    }

    fun observeDocuments(pharmacyId: String): Flow<List<PharmacyDocument>> =
        adminRepo.observePharmacyDocumentsForAdmin(pharmacyId)

    fun reviewKyc(
        pharmacy: Pharmacy,
        status: KycStatus,
        reason: String,
        correctionFields: List<String> = emptyList()
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            adminRepo.reviewPharmacyKyc(pharmacy, status, reason, correctionFields)
                .onSuccess { _feedback.value = "${pharmacy.storeName} marked ${status.label}." }
                .onFailure { _feedback.value = friendlyErrorMessage(it) }
            _isBusy.value = false
        }
    }

    fun manageSubscription(
        pharmacy: Pharmacy,
        status: SubscriptionStatus,
        plan: SubscriptionPlan,
        extendDays: Int,
        reason: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            adminRepo.manageSubscription(pharmacy, status, plan, extendDays, reason)
                .onSuccess { _feedback.value = "Subscription updated for ${pharmacy.storeName}." }
                .onFailure { _feedback.value = friendlyErrorMessage(it) }
            _isBusy.value = false
        }
    }

    fun togglePharmacyHidden(pharmacy: Pharmacy, hidden: Boolean, reason: String) {
        viewModelScope.launch {
            _isBusy.value = true
            adminRepo.togglePharmacyHidden(pharmacy, hidden, reason)
                .onSuccess { _feedback.value = if (hidden) "Pharmacy hidden." else "Pharmacy restored." }
                .onFailure { _feedback.value = friendlyErrorMessage(it) }
            _isBusy.value = false
        }
    }

    fun saveCity(city: City) {
        viewModelScope.launch {
            _isBusy.value = true
            adminRepo.saveCity(city.id.ifBlank { null }, city.name, city.province, city.active, city.latitude, city.longitude)
                .onSuccess { _feedback.value = "City ${city.name} saved." }
                .onFailure { _feedback.value = friendlyErrorMessage(it) }
            _isBusy.value = false
        }
    }

    fun saveMedicine(
        name: String,
        genericName: String,
        brand: String,
        strength: String,
        dosageForm: String,
        category: String,
        units: List<String>
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            adminRepo.saveMedicine(name, genericName, brand, strength, dosageForm, category, units)
                .onSuccess { _feedback.value = "$name added to medicine catalog." }
                .onFailure { _feedback.value = friendlyErrorMessage(it) }
            _isBusy.value = false
        }
    }

    fun resolveDispute(dispute: Dispute, status: DisputeStatus, notes: String, resolution: String) {
        viewModelScope.launch {
            _isBusy.value = true
            adminRepo.resolveDispute(dispute, status, notes, resolution)
                .onSuccess { _feedback.value = "Dispute updated (${status.label})." }
                .onFailure { _feedback.value = friendlyErrorMessage(it) }
            _isBusy.value = false
        }
    }

    fun savePlatformSettings(settings: PlatformSettings) {
        viewModelScope.launch {
            _isBusy.value = true
            adminRepo.savePlatformSettings(settings)
                .onSuccess { _feedback.value = "Platform settings saved." }
                .onFailure { _feedback.value = friendlyErrorMessage(it) }
            _isBusy.value = false
        }
    }

    fun seedDevelopmentData() {
        viewModelScope.launch {
            _isBusy.value = true
            SeedDataManager.seedAllDevelopmentData(db, adminUid, adminEmail)
                .onSuccess { _feedback.value = it }
                .onFailure { _feedback.value = friendlyErrorMessage(it) }
            _isBusy.value = false
        }
    }
}
