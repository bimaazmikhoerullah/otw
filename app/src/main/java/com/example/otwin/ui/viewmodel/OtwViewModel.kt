package com.example.otwin.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.otwin.data.AuthRepository
import com.example.otwin.data.FirebaseClient
import com.example.otwin.data.FirestoreRepository
import com.example.otwin.model.AppNotification
import com.example.otwin.model.Promotion
import com.example.otwin.model.RentalBooking
import com.example.otwin.model.RentalPool
import com.example.otwin.model.UiState
import com.example.otwin.model.UserProfile
import com.example.otwin.model.Vehicle
import com.example.otwin.model.VehicleCategory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class OrderFilterTab(val label: String) {
    ALL("Semua"),
    ACTIVE("Aktif"),
    PENDING("Menunggu"),
    DONE("Selesai")
}

class OtwViewModel(
    private val authRepository: AuthRepository,
    private val repository: FirestoreRepository,
    val currentUserId: String
) : ViewModel() {

    val userProfileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId)
            .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
            .catch { err ->
                if (err is CancellationException) throw err
                emit(UiState.Error(FirebaseClient.mapErrorMessage(err, "Gagal memuat profil.")))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Loading)

    val vehiclesState: StateFlow<UiState<List<Vehicle>>> =
        repository.observeVehicles()
            .map<List<Vehicle>, UiState<List<Vehicle>>> { UiState.Success(it) }
            .catch { err ->
                if (err is CancellationException) throw err
                emit(UiState.Error(FirebaseClient.mapErrorMessage(err, "Gagal memuat katalog armada.")))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Loading)

    val bookingsState: StateFlow<UiState<List<RentalBooking>>> =
        repository.observeUserBookings(currentUserId)
            .map<List<RentalBooking>, UiState<List<RentalBooking>>> { UiState.Success(it) }
            .catch { err ->
                if (err is CancellationException) throw err
                emit(UiState.Error(FirebaseClient.mapErrorMessage(err, "Gagal memuat daftar pesanan.")))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Loading)

    val promotionsState: StateFlow<List<Promotion>> =
        repository.observePromotions()
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val poolsState: StateFlow<List<RentalPool>> =
        repository.observePools()
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notificationsState: StateFlow<List<AppNotification>> =
        repository.observeNotifications(currentUserId)
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _homeSearchQuery = MutableStateFlow("")
    val homeSearchQuery: StateFlow<String> = _homeSearchQuery.asStateFlow()

    private val _homeCategory = MutableStateFlow(VehicleCategory.ALL)
    val homeCategory: StateFlow<VehicleCategory> = _homeCategory.asStateFlow()

    private val _armadaSearchQuery = MutableStateFlow("")
    val armadaSearchQuery: StateFlow<String> = _armadaSearchQuery.asStateFlow()

    private val _armadaCategory = MutableStateFlow(VehicleCategory.ALL)
    val armadaCategory: StateFlow<VehicleCategory> = _armadaCategory.asStateFlow()

    private val _orderFilterTab = MutableStateFlow(OrderFilterTab.ALL)
    val orderFilterTab: StateFlow<OrderFilterTab> = _orderFilterTab.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private var ensuredProfile = false

    fun ensureProfileExists() {
        if (ensuredProfile) return
        val user = authRepository.currentUser() ?: return
        ensuredProfile = true
        viewModelScope.launch {
            val res = repository.ensureUserProfileExists(user)
            res.onFailure { _toastMessage.value = it.message }
        }
    }

    fun setHomeSearch(query: String) {
        _homeSearchQuery.value = query
    }

    fun setHomeCategory(category: VehicleCategory) {
        _homeCategory.value = category
    }

    fun setArmadaSearch(query: String) {
        _armadaSearchQuery.value = query
    }

    fun setArmadaCategory(category: VehicleCategory) {
        _armadaCategory.value = category
    }

    fun setOrderFilterTab(tab: OrderFilterTab) {
        _orderFilterTab.value = tab
    }

    fun updateCity(city: String) {
        viewModelScope.launch {
            val res = repository.updateSelectedCity(currentUserId, city)
            res.onSuccess {
                _toastMessage.value = "Lokasi penjemputan diubah ke $city."
            }.onFailure {
                _toastMessage.value = it.message
            }
        }
    }

    fun updatePersonalProfile(fullName: String, phone: String, city: String, nik: String = "", simNumber: String = "") {
        viewModelScope.launch {
            val res = repository.updatePersonalProfile(currentUserId, fullName, phone, city, nik, simNumber)
            res.onSuccess {
                _toastMessage.value = "Data diri berhasil diperbarui."
            }.onFailure {
                _toastMessage.value = it.message
            }
        }
    }

    fun updateNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val res = repository.updateNotificationsEnabled(currentUserId, enabled)
            res.onFailure { _toastMessage.value = it.message }
        }
    }

    fun uploadProfilePhoto(uri: android.net.Uri) {
        viewModelScope.launch {
            val res = repository.uploadProfilePhoto(currentUserId, uri)
            res.onSuccess {
                _toastMessage.value = "Foto profil berhasil diperbarui."
            }.onFailure {
                _toastMessage.value = it.message
            }
        }
    }

    fun signOut() {
        authRepository.signOut()
    }

    fun consumeToast() {
        _toastMessage.value = null
    }

    companion object {
        fun provideFactory(context: Context, userId: String): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    val appContext = context.applicationContext
                    OtwViewModel(
                        authRepository = AuthRepository(appContext),
                        repository = FirestoreRepository(appContext),
                        currentUserId = userId
                    )
                }
            }
    }
}
