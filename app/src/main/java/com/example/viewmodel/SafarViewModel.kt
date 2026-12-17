package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.TransitRepository
import com.example.location.BroadcastServiceState
import com.example.location.DriverLocationService
import com.example.location.LocationTracker
import com.example.model.BusTrip
import com.example.model.SavedRoute
import com.example.model.SeatStatus
import com.example.model.TransportCatalog
import com.example.model.TripStatus
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.UserRole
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

class SafarViewModel(
    private val repository: TransitRepository,
    val currentUserId: String,
    private val currentUserDisplayName: String
) : ViewModel() {

    val activeTripsState: StateFlow<UiState<List<BusTrip>>> =
        repository.observeAllActiveTrips()
            .map<List<BusTrip>, UiState<List<BusTrip>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing active trips", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load live buses"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val driverTripsState: StateFlow<UiState<List<BusTrip>>> =
        repository.observeDriverTrips(currentUserId)
            .map<List<BusTrip>, UiState<List<BusTrip>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing driver trips", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load driver history"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val userProfile: StateFlow<UserProfile?> =
        repository.observeUserProfile(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing user profile", firestoreError ?: error)
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = null
            )

    val savedRoutes: StateFlow<List<SavedRoute>> =
        repository.observeSavedRoutes(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing saved routes", firestoreError ?: error)
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = emptyList()
            )

    val broadcastServiceState: StateFlow<BroadcastServiceState> = DriverLocationService.serviceState

    private val _selectedTripId = MutableStateFlow<String?>(null)
    val selectedTripId: StateFlow<String?> = _selectedTripId.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(
                userId = currentUserId,
                displayName = currentUserDisplayName
            )
        }
    }

    fun selectTrip(tripId: String?) {
        _selectedTripId.value = tripId
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun setLanguage(isUrdu: Boolean) {
        viewModelScope.launch {
            val code = if (isUrdu) "ur" else "en"
            repository.updateUserPreferences(currentUserId, languageCode = code)
        }
    }

    fun setUserRole(role: UserRole) {
        viewModelScope.launch {
            repository.updateUserPreferences(currentUserId, role = role)
        }
    }

    fun startDriverTrip(
        appContext: Context,
        companyId: String,
        busNumber: String,
        routeName: String,
        originCity: String,
        destinationCity: String,
        nextStop: String,
        seatStatus: SeatStatus,
        driverDisplayName: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val tracker = LocationTracker(appContext)
                val fix = tracker.getCurrentOrLastLocation()
                val routePreset = TransportCatalog.findRoute(routeName)
                val fallbackOrigin = routePreset?.stops?.firstOrNull() ?: TransportCatalog.lahore

                val lat = fix?.latitude ?: fallbackOrigin.latitude
                val lon = fix?.longitude ?: fallbackOrigin.longitude
                val speedKmh = if (fix != null && fix.hasSpeed()) (fix.speed * 3.6).coerceIn(0.0, 200.0) else 0.0
                val bearing = if (fix != null && fix.hasBearing()) fix.bearing.toDouble() else 0.0
                val eta = LocationTracker.estimateEtaMinutes(
                    currentLat = lat,
                    currentLon = lon,
                    destination = routePreset?.stops?.lastOrNull(),
                    speedKmh = speedKmh
                )

                val trip = BusTrip(
                    driverId = currentUserId,
                    driverName = driverDisplayName.trim().ifBlank { currentUserDisplayName }.take(60),
                    companyId = companyId,
                    busNumber = busNumber.trim().uppercase(),
                    routeName = routeName.trim(),
                    originCity = originCity.trim(),
                    destinationCity = destinationCity.trim(),
                    nextStop = nextStop.trim(),
                    status = TripStatus.ACTIVE.wireValue,
                    latitude = lat,
                    longitude = lon,
                    speedKmh = speedKmh,
                    bearing = bearing,
                    etaMinutes = eta,
                    seatStatus = seatStatus.wireValue
                )

                val result = repository.startBusTrip(trip)
                result.onSuccess { tripId ->
                    repository.updateUserPreferences(
                        userId = currentUserId,
                        role = UserRole.DRIVER,
                        preferredCompanyId = companyId,
                        defaultBusNumber = busNumber.trim().uppercase(),
                        defaultRouteName = routeName.trim()
                    )
                    DriverLocationService.start(
                        context = appContext.applicationContext,
                        tripId = tripId,
                        busNumber = trip.busNumber,
                        routeName = trip.routeName,
                        nextStop = trip.nextStop
                    )
                    _statusBanner.value = if (fix != null) {
                        "Live GPS sharing started for ${trip.busNumber}"
                    } else {
                        "Trip started for ${trip.busNumber}. Waiting for GPS fix..."
                    }
                }.onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "Unable to start live broadcast"
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun sendManualGpsPing(appContext: Context, activeTrip: BusTrip) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val tracker = LocationTracker(appContext)
                val fix = tracker.getCurrentOrLastLocation()
                if (fix == null) {
                    _statusBanner.value = "GPS signal not available yet. Enable device location."
                    return@launch
                }
                val routePreset = TransportCatalog.findRoute(activeTrip.routeName)
                val speedKmh = (fix.speed * 3.6).coerceIn(0.0, 200.0)
                val bearing = if (fix.hasBearing()) fix.bearing.toDouble() else activeTrip.bearing
                val eta = LocationTracker.estimateEtaMinutes(
                    fix.latitude,
                    fix.longitude,
                    routePreset?.stops?.lastOrNull(),
                    speedKmh
                )
                repository.updateTripLocation(
                    tripId = activeTrip.id,
                    latitude = fix.latitude,
                    longitude = fix.longitude,
                    speedKmh = speedKmh,
                    bearing = bearing,
                    etaMinutes = eta,
                    nextStop = activeTrip.nextStop
                ).onSuccess {
                    _statusBanner.value = "GPS location updated (${"%.4f".format(fix.latitude)}, ${"%.4f".format(fix.longitude)})"
                }.onFailure {
                    _statusBanner.value = it.localizedMessage ?: "Failed to update location"
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun updateDriverTripDetails(
        tripId: String,
        status: TripStatus,
        nextStop: String,
        etaMinutes: Long,
        seatStatus: SeatStatus,
        appContext: Context
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.updateTripStatus(
                    tripId = tripId,
                    status = status,
                    nextStop = nextStop,
                    etaMinutes = etaMinutes,
                    seatStatus = seatStatus
                ).onSuccess {
                    if (status == TripStatus.ENDED) {
                        DriverLocationService.stop(appContext.applicationContext)
                        _statusBanner.value = "Trip ended and removed from live radar."
                    } else {
                        _statusBanner.value = "Bus status updated."
                    }
                }.onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "Failed to update bus status"
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveFavoriteRoute(companyId: String, routeName: String, boardingStop: String) {
        viewModelScope.launch {
            repository.saveRoute(currentUserId, companyId, routeName, boardingStop)
                .onSuccess { _statusBanner.value = "Route bookmarked for quick tracking." }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not save route" }
        }
    }

    fun removeFavoriteRoute(routeId: String) {
        viewModelScope.launch {
            repository.deleteSavedRoute(currentUserId, routeId)
        }
    }

    private companion object {
        const val TAG = "SafarViewModel"
    }
}
