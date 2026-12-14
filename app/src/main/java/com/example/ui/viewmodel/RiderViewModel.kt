package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.friendlyErrorMessage
import com.example.data.model.Order
import com.example.data.model.OrderStatus
import com.example.data.model.Rider
import com.example.data.model.UiState
import com.example.data.model.UserRole
import com.example.data.repository.OrderAndTrackingRepository
import com.example.data.repository.PharmacyAndAdminRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class RiderViewModel(
    private val pharmRepo: PharmacyAndAdminRepository,
    private val orderRepo: OrderAndTrackingRepository,
    val currentUserId: String,
    val currentUserEmail: String
) : ViewModel() {

    val riderProfile: StateFlow<UiState<Rider?>> =
        pharmRepo.observeRiderProfile(currentUserId, currentUserEmail)
            .map<Rider?, UiState<Rider?>> { UiState.Success(it) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                emit(UiState.Error(friendlyErrorMessage(fsErr ?: error, "Unable to load rider account.")))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val assignedOrders: StateFlow<UiState<List<Order>>> =
        orderRepo.observeRiderOrders(currentUserId)
            .map<List<Order>, UiState<List<Order>>> { UiState.Success(it) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                emit(UiState.Error(friendlyErrorMessage(fsErr ?: error, "Unable to load assigned deliveries.")))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    init {
        if (currentUserEmail.isNotBlank()) {
            viewModelScope.launch {
                pharmRepo.claimInvitedRiderByEmail(currentUserEmail)
            }
        }
    }

    fun clearFeedback() {
        _feedback.value = null
    }

    fun claimInvitation(emailOverride: String = currentUserEmail) {
        viewModelScope.launch {
            _isBusy.value = true
            pharmRepo.claimInvitedRiderByEmail(emailOverride)
                .onSuccess { found ->
                    _feedback.value = if (found != null) {
                        "Linked to pharmacy rider profile (${found.name})."
                    } else {
                        "No pending rider invitation found for $emailOverride. Ask your pharmacy owner to add your email."
                    }
                }
                .onFailure { _feedback.value = friendlyErrorMessage(it) }
            _isBusy.value = false
        }
    }

    fun toggleOnline(rider: Rider, online: Boolean, lat: Double, lng: Double) {
        viewModelScope.launch {
            _isBusy.value = true
            pharmRepo.updateRiderOnlineAndLocation(rider.id, online, lat, lng)
                .onFailure { _feedback.value = friendlyErrorMessage(it) }
            _isBusy.value = false
        }
    }

    fun pushLiveLocation(order: Order, rider: Rider, lat: Double, lng: Double, etaMinutes: Long) {
        viewModelScope.launch {
            pharmRepo.updateRiderOnlineAndLocation(rider.id, true, lat, lng)
            orderRepo.updateRiderLocationForOrder(order, lat, lng, etaMinutes)
                .onSuccess { _feedback.value = "Live GPS location broadcasted." }
                .onFailure { _feedback.value = friendlyErrorMessage(it) }
        }
    }

    fun transitionDeliveryStatus(
        order: Order,
        target: OrderStatus,
        proofNote: String? = null
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            orderRepo.transitionOrderStatus(order, target, UserRole.RIDER, proofOfDeliveryNote = proofNote)
                .onSuccess { _feedback.value = "Delivery updated: ${target.label}." }
                .onFailure { _feedback.value = friendlyErrorMessage(it) }
            _isBusy.value = false
        }
    }
}
