package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.friendlyErrorMessage
import com.example.data.model.City
import com.example.data.model.CustomerAddress
import com.example.data.model.DeliveryTracking
import com.example.data.model.Dispute
import com.example.data.model.FulfillmentType
import com.example.data.model.MedicineRequest
import com.example.data.model.Order
import com.example.data.model.OrderStatus
import com.example.data.model.Quote
import com.example.data.model.RequestPrescription
import com.example.data.model.RequestedMedicineItem
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.repository.OrderAndTrackingRepository
import com.example.data.repository.RequestAndQuoteRepository
import com.example.data.repository.UserAndCatalogRepository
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

class CustomerViewModel(
    private val userRepo: UserAndCatalogRepository,
    private val requestRepo: RequestAndQuoteRepository,
    private val orderRepo: OrderAndTrackingRepository,
    val currentUserId: String
) : ViewModel() {

    val addresses: StateFlow<UiState<List<CustomerAddress>>> =
        userRepo.observeAddresses(currentUserId)
            .toUiState("Unable to load addresses.")

    val requests: StateFlow<UiState<List<MedicineRequest>>> =
        requestRepo.observeCustomerRequests(currentUserId)
            .toUiState("Unable to load medicine requests.")

    val orders: StateFlow<UiState<List<Order>>> =
        orderRepo.observeCustomerOrders(currentUserId)
            .toUiState("Unable to load orders.")

    val disputes: StateFlow<UiState<List<Dispute>>> =
        orderRepo.observeDisputesForUser(currentUserId, UserRole.CUSTOMER)
            .toUiState("Unable to load disputes.")

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    fun clearFeedback() {
        _feedback.value = null
    }

    fun observeRequest(requestId: String): Flow<MedicineRequest?> =
        requestRepo.observeRequestById(requestId)

    fun observeQuotesForRequest(requestId: String): Flow<List<Quote>> =
        requestRepo.observeQuotesForRequestCustomer(currentUserId, requestId)

    fun observePrescription(requestId: String): Flow<RequestPrescription?> =
        requestRepo.observeRequestPrescription(requestId)

    fun observeOrder(orderId: String): Flow<Order?> =
        orderRepo.observeOrderById(orderId)

    fun observeTracking(orderId: String): Flow<DeliveryTracking?> =
        orderRepo.observeDeliveryTracking(orderId)

    fun observeVerifiedPharmaciesInCity(cityId: String): Flow<List<com.example.data.model.Pharmacy>> =
        userRepo.observeVerifiedPharmaciesInCity(
            com.example.data.model.MarketplaceRules.normalizeCityId(cityId)
        )

    fun saveAddress(
        addressId: String? = null,
        label: String,
        address: String,
        city: City,
        area: String,
        latitude: Double,
        longitude: Double,
        notes: String?,
        defaultAddress: Boolean,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            userRepo.ensureCityExists(city)
            val res = userRepo.saveAddress(
                addressId = addressId,
                label = label,
                address = address,
                cityId = city.id,
                cityName = city.name,
                area = area,
                latitude = latitude,
                longitude = longitude,
                notes = notes,
                defaultAddress = defaultAddress
            )
            _isBusy.value = false
            res.onSuccess {
                _feedback.value = "Address saved."
                onDone()
            }.onFailure { _feedback.value = friendlyErrorMessage(it) }
        }
    }

    fun deleteAddress(addressId: String) {
        viewModelScope.launch {
            userRepo.deleteAddress(addressId)
                .onFailure { _feedback.value = friendlyErrorMessage(it) }
        }
    }

    fun submitMedicineRequest(
        customerArea: String,
        city: City,
        fulfillmentType: FulfillmentType,
        deliveryLat: Double,
        deliveryLng: Double,
        preferredTime: String?,
        notes: String?,
        items: List<RequestedMedicineItem>,
        prescription: ValidatedAttachment?,
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            userRepo.ensureCityExists(city)
            val res = requestRepo.createMedicineRequest(
                customerArea = customerArea,
                cityId = city.id,
                cityName = city.name,
                fulfillmentType = fulfillmentType,
                deliveryLat = deliveryLat,
                deliveryLng = deliveryLng,
                preferredTime = preferredTime,
                notes = notes,
                items = items,
                prescription = prescription
            )
            _isBusy.value = false
            res.onSuccess { reqId ->
                _feedback.value = "Request sent to verified pharmacies in ${city.name}."
                onCreated(reqId)
            }.onFailure { _feedback.value = friendlyErrorMessage(it) }
        }
    }

    fun cancelRequest(requestId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            requestRepo.cancelMedicineRequest(requestId)
                .onSuccess { _feedback.value = "Request cancelled." }
                .onFailure { _feedback.value = friendlyErrorMessage(it) }
            _isBusy.value = false
        }
    }

    fun acceptQuote(
        request: MedicineRequest,
        quote: Quote,
        allQuotes: List<Quote>,
        profile: UserProfile,
        deliveryAddress: String,
        deliveryArea: String,
        onOrderCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = requestRepo.acceptQuoteAndCreateOrder(
                request = request,
                selectedQuote = quote,
                allRequestQuotes = allQuotes,
                customerProfile = profile,
                deliveryAddress = deliveryAddress,
                deliveryArea = deliveryArea
            )
            _isBusy.value = false
            res.onSuccess { orderId ->
                _feedback.value = "Quote accepted! Order placed with ${quote.pharmacyName}."
                onOrderCreated(orderId)
            }.onFailure { _feedback.value = friendlyErrorMessage(it) }
        }
    }

    fun cancelPendingOrder(order: Order) {
        viewModelScope.launch {
            _isBusy.value = true
            orderRepo.transitionOrderStatus(order, OrderStatus.CANCELLED, UserRole.CUSTOMER)
                .onSuccess { _feedback.value = "Order cancelled." }
                .onFailure { _feedback.value = friendlyErrorMessage(it) }
            _isBusy.value = false
        }
    }

    fun submitReview(
        order: Order,
        customerName: String,
        pharmacyRating: Int,
        deliveryRating: Int,
        comment: String?,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            orderRepo.submitReview(order, customerName, pharmacyRating, deliveryRating, comment)
                .onSuccess {
                    _feedback.value = "Thank you for reviewing ${order.pharmacyName}!"
                    onDone()
                }
                .onFailure { _feedback.value = friendlyErrorMessage(it) }
            _isBusy.value = false
        }
    }

    fun submitDispute(
        order: Order,
        type: String,
        description: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            orderRepo.submitDispute(order, UserRole.CUSTOMER, type, description)
                .onSuccess {
                    _feedback.value = "Issue reported. Our support team will investigate."
                    onDone()
                }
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
