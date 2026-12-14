package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.SeedDataManager
import com.example.data.firebase.friendlyErrorMessage
import com.example.data.model.City
import com.example.data.model.MedicineRecord
import com.example.data.model.NotificationItem
import com.example.data.model.PlatformSettings
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.repository.UserAndCatalogRepository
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

class SessionViewModel(
    private val userRepo: UserAndCatalogRepository,
    val currentUserId: String,
    val currentUserEmail: String
) : ViewModel() {

    val isBootstrappedAdmin: Boolean =
        currentUserEmail.equals("ats7531331@gmail.com", ignoreCase = true)

    val userProfile: StateFlow<UiState<UserProfile?>> = userRepo.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Failed to observe user profile", rootError)
            emit(UiState.Error(friendlyErrorMessage(rootError, "Unable to load profile.")))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val allCities: StateFlow<List<City>> = userRepo.observeActiveCities()
        .map { firestoreCities ->
            val merged = SeedDataManager.DEFAULT_PAKISTAN_CITIES.associateBy { it.id }.toMutableMap()
            firestoreCities.forEach { city ->
                if (city.id.isNotBlank()) merged[city.id] = city
            }
            merged.values.sortedBy { it.name }
        }
        .catch { emit(SeedDataManager.DEFAULT_PAKISTAN_CITIES.sortedBy { it.name }) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = SeedDataManager.DEFAULT_PAKISTAN_CITIES.sortedBy { it.name }
        )

    val cities: StateFlow<List<City>> = allCities
        .map { list -> list.filter { it.active } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = SeedDataManager.DEFAULT_PAKISTAN_CITIES.filter { it.active }.sortedBy { it.name }
        )

    val medicines: StateFlow<List<MedicineRecord>> = userRepo.observeActiveMedicines()
        .catch { emit(emptyList()) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val platformSettings: StateFlow<PlatformSettings> = userRepo.observePlatformSettings()
        .catch { emit(PlatformSettings()) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = PlatformSettings()
        )

    val notifications: StateFlow<UiState<List<NotificationItem>>> = userRepo.observeNotifications(currentUserId)
        .map<List<NotificationItem>, UiState<List<NotificationItem>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            emit(UiState.Error(friendlyErrorMessage(rootError, "Unable to load notifications.")))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val unreadCount: StateFlow<Int> = notifications
        .map { state ->
            when (state) {
                is UiState.Success -> state.data.count { !it.read }
                else -> 0
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

    private val _rolePreviewOverride = MutableStateFlow<UserRole?>(null)
    val rolePreviewOverride: StateFlow<UserRole?> = _rolePreviewOverride.asStateFlow()

    private val _isSavingProfile = MutableStateFlow(false)
    val isSavingProfile: StateFlow<Boolean> = _isSavingProfile.asStateFlow()

    private val _profileMessage = MutableStateFlow<String?>(null)
    val profileMessage: StateFlow<String?> = _profileMessage.asStateFlow()

    fun setRolePreview(role: UserRole?) {
        if (isBootstrappedAdmin) {
            _rolePreviewOverride.value = role
        }
    }

    fun clearMessage() {
        _profileMessage.value = null
    }

    fun ensureCityInCatalog(city: City) {
        viewModelScope.launch {
            userRepo.ensureCityExists(city)
        }
    }

    fun saveProfile(
        role: UserRole,
        fullName: String,
        phone: String,
        city: City,
        photoUrl: String? = null,
        initialAddressArea: String = "",
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSavingProfile.value = true
            val normalizedId = city.id.ifBlank {
                com.example.data.model.MarketplaceRules.normalizeCityId(city.name)
            }
            val cleanCity = city.copy(id = normalizedId, name = city.name.trim())
            userRepo.ensureCityExists(cleanCity)
            val res = userRepo.saveUserProfile(
                role = role,
                fullName = fullName,
                phone = phone,
                email = currentUserEmail,
                cityId = cleanCity.id,
                cityName = cleanCity.name,
                photoUrl = photoUrl
            )
            res.onSuccess {
                if (role == UserRole.CUSTOMER && initialAddressArea.isNotBlank()) {
                    val cleanArea = initialAddressArea.trim()
                    val fullAddr = if (cleanArea.length >= 3) cleanArea else "$cleanArea, ${cleanCity.name}"
                    userRepo.saveAddress(
                        addressId = null,
                        label = "Home",
                        address = fullAddr,
                        cityId = cleanCity.id,
                        cityName = cleanCity.name,
                        area = cleanArea,
                        latitude = cleanCity.latitude,
                        longitude = cleanCity.longitude,
                        notes = null,
                        defaultAddress = true
                    )
                }
                _profileMessage.value = "City & profile updated (${cleanCity.name})."
                onComplete()
            }.onFailure { err ->
                _profileMessage.value = friendlyErrorMessage(err)
            }
            _isSavingProfile.value = false
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            userRepo.markNotificationRead(notificationId)
        }
    }

    private companion object {
        const val TAG = "SessionVM"
    }
}
