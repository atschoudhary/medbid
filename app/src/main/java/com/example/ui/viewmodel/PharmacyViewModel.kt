package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.config.AppConfig
import com.example.data.firebase.friendlyErrorMessage
import com.example.data.model.City
import com.example.data.model.MedicineRequest
import com.example.data.model.Order
import com.example.data.model.OrderStatus
import com.example.data.model.Pharmacy
import com.example.data.model.PharmacyDocument
import com.example.data.model.PharmacyKyc
import com.example.data.model.Quote
import com.example.data.model.QuoteItem
import com.example.data.model.RequestPrescription
import com.example.data.model.Rider
import com.example.data.model.SubscriptionRecord
import com.example.data.model.UiState
import com.example.data.model.UserRole
import com.example.data.repository.OrderAndTrackingRepository
import com.example.data.repository.PharmacyAndAdminRepository
import com.example.data.repository.RequestAndQuoteRepository
import com.example.util.ValidatedAttachment
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PharmacyViewModel(
    private val pharmRepo: PharmacyAndAdminRepository,
    private val requestRepo: RequestAndQuoteRepository,
    private val orderRepo: OrderAndTrackingRepository,
    val currentUserId: String
) : ViewModel() {

    val myPharmacy: StateFlow<UiState<Pharmacy?>> =
        pharmRepo.observeMyPharmacy(currentUserId)
            .map<Pharmacy?, UiState<Pharmacy?>> { UiState.Success(it) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                emit(UiState.Error(friendlyErrorMessage(fsErr ?: error, "Unable to load pharmacy store.")))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val myKyc: StateFlow<PharmacyKyc?> =
        pharmRepo.observeMyPharmacyKyc(currentUserId)
            .catch { emit(null) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val myDocuments: StateFlow<List<PharmacyDocument>> =
        pharmRepo.observeMyPharmacyDocuments(currentUserId)
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val incomingRequests: StateFlow<UiState<List<MedicineRequest>>> =
        requestRepo.observeMatchedPharmacyRequests(currentUserId)
            .toUiState("Unable to load incoming medicine requests.")

    val myQuotes: StateFlow<UiState<List<Quote>>> =
        requestRepo.observePharmacyQuotes(currentUserId)
            .toUiState("Unable to load submitted quotes.")

    val myOrders: StateFlow<UiState<List<Order>>> =
        orderRepo.observePharmacyOrders(currentUserId)
            .toUiState("Unable to load pharmacy orders.")

    val myRiders: StateFlow<UiState<List<Rider>>> =
        pharmRepo.observePharmacyRiders(currentUserId)
            .toUiState("Unable to load riders.")

    val mySubscriptions: StateFlow<List<SubscriptionRecord>> =
        pharmRepo.observeMySubscriptions(currentUserId)
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    fun clearFeedback() {
        _feedback.value = null
    }

    fun observeRequest(requestId: String): Flow<MedicineRequest?> =
        requestRepo.observeRequestById(requestId)

    fun observePrescription(requestId: String): Flow<RequestPrescription?> =
        requestRepo.observeRequestPrescription(requestId)

    fun saveKyc(
        existingPharmacyId: String?,
        storeName: String,
        storeAddress: String,
        city: City,
        area: String,
        latitude: Double = city.latitude,
        longitude: Double = city.longitude,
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
        submitForReview: Boolean,
        pendingDocuments: Map<String, ValidatedAttachment> = emptyMap(),
        onDone: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val normalizedCity = city.copy(
                id = city.id.ifBlank { com.example.data.model.MarketplaceRules.normalizeCityId(city.name) },
                name = city.name.trim()
            )
            pharmRepo.ensureCityExists(normalizedCity)
            val res = pharmRepo.savePharmacyStoreAndKyc(
                existingPharmacyId = existingPharmacyId,
                storeName = storeName,
                storeAddress = storeAddress,
                cityId = normalizedCity.id,
                cityName = normalizedCity.name,
                area = area,
                latitude = latitude,
                longitude = longitude,
                phone = phone,
                email = email,
                province = province,
                ownerName = ownerName,
                ownerCnic = ownerCnic,
                ownerAddress = ownerAddress,
                licenseNumber = licenseNumber,
                licenseType = licenseType,
                licenseAuthority = licenseAuthority,
                licenseIssueDate = licenseIssueDate,
                licenseExpiryDate = licenseExpiryDate,
                licenseExpiryMillis = licenseExpiryMillis,
                qualifiedPersonName = qualifiedPersonName,
                qualifiedPersonReg = qualifiedPersonReg,
                submitForReview = submitForReview
            )
            res.onSuccess { pharmId ->
                var docFailures = 0
                pendingDocuments.forEach { (docType, att) ->
                    pharmRepo.uploadPharmacyDocument(pharmId, docType, att)
                        .onFailure { docFailures++ }
                }
                _isBusy.value = false
                _feedback.value = when {
                    docFailures > 0 -> "Store saved, but $docFailures document upload(s) failed. Please retry."
                    submitForReview -> "Store verification submitted with ${pendingDocuments.size} document(s)."
                    else -> "Store details & documents saved."
                }
                onDone(pharmId)
            }.onFailure {
                _isBusy.value = false
                _feedback.value = friendlyErrorMessage(it)
            }
        }
    }

    fun uploadDocument(pharmacyId: String, docType: String, attachment: ValidatedAttachment) {
        viewModelScope.launch {
            _isBusy.value = true
            pharmRepo.uploadPharmacyDocument(pharmacyId, docType, attachment)
                .onSuccess { _feedback.value = "${attachment.fileName} uploaded securely." }
                .onFailure { _feedback.value = friendlyErrorMessage(it) }
            _isBusy.value = false
        }
    }

    fun updateServiceArea(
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
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            pharmRepo.updatePharmacyServiceArea(
                pharmacyId = pharmacyId,
                city = city,
                area = area,
                latitude = latitude,
                longitude = longitude,
                deliveryAvailable = deliveryAvailable,
                deliveryRadiusKm = deliveryRadiusKm,
                deliveryFeePkr = deliveryFeePkr,
                minimumOrderPkr = minimumOrderPkr,
                operatingHours = operatingHours
            ).onSuccess {
                _feedback.value = "Store city (${city.name}) & delivery settings updated."
            }.onFailure {
                _feedback.value = friendlyErrorMessage(it)
            }
            _isBusy.value = false
        }
    }

    fun submitQuote(
        request: MedicineRequest,
        pharmacy: Pharmacy,
        quoteItems: List<QuoteItem>,
        deliveryFeePkr: Long,
        etaMinutes: Long,
        notes: String?,
        expiryMinutes: Long = AppConfig.DEFAULT_QUOTE_EXPIRY_MINUTES.toLong(),
        onSubmitted: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            requestRepo.submitQuote(
                request = request,
                pharmacy = pharmacy,
                quoteItems = quoteItems,
                deliveryFeePkr = deliveryFeePkr,
                etaMinutes = etaMinutes,
                notes = notes,
                expiryMinutes = expiryMinutes
            ).onSuccess {
                _feedback.value = "Quote sent to customer!"
                onSubmitted()
            }.onFailure {
                _feedback.value = friendlyErrorMessage(it)
            }
            _isBusy.value = false
        }
    }

    fun transitionOrderStatus(order: Order, target: OrderStatus, pickupInstructions: String? = null) {
        viewModelScope.launch {
            _isBusy.value = true
            orderRepo.transitionOrderStatus(order, target, UserRole.PHARMACY, pickupInstructions = pickupInstructions)
                .onSuccess { _feedback.value = "Order updated to ${target.label}." }
                .onFailure { _feedback.value = friendlyErrorMessage(it) }
            _isBusy.value = false
        }
    }

    fun assignRider(order: Order, rider: Rider) {
        viewModelScope.launch {
            _isBusy.value = true
            orderRepo.assignRiderToOrder(order, rider)
                .onSuccess { _feedback.value = "Rider ${rider.name} assigned to ${order.orderNumber}." }
                .onFailure { _feedback.value = friendlyErrorMessage(it) }
            _isBusy.value = false
        }
    }

    fun saveRider(
        riderId: String?,
        pharmacy: Pharmacy,
        name: String,
        phone: String,
        email: String,
        vehicleType: String,
        vehicleNumber: String,
        active: Boolean,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            pharmRepo.upsertRider(riderId, pharmacy, name, phone, email, vehicleType, vehicleNumber, active)
                .onSuccess {
                    _feedback.value = "Rider saved."
                    onDone()
                }
                .onFailure { _feedback.value = friendlyErrorMessage(it) }
            _isBusy.value = false
        }
    }

    fun reportOrderIssue(order: Order, type: String, description: String) {
        viewModelScope.launch {
            _isBusy.value = true
            orderRepo.submitDispute(order, UserRole.PHARMACY, type, description)
                .onSuccess { _feedback.value = "Dispute logged for Admin review." }
                .onFailure { _feedback.value = friendlyErrorMessage(it) }
            _isBusy.value = false
        }
    }

    private fun <T> Flow<List<T>>.toUiState(errMsg: String): StateFlow<UiState<List<T>>> =
        this.map<List<T>, UiState<List<T>>> { UiState.Success(it) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                emit(UiState.Error(friendlyErrorMessage(fsErr ?: error, errMsg)))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
}
