package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Booking
import com.example.data.HostVerification
import com.example.data.IdDocumentType
import com.example.data.MemberPhotoType
import com.example.data.MemberProfile
import com.example.data.MsafaraRepository
import com.example.data.PaymentStatus
import com.example.data.PublicProfile
import com.example.data.Roadtrip
import com.example.data.RouteTemplate
import com.example.data.TripRegion
import com.example.data.TripReview
import com.example.data.TripStyle
import com.example.data.TrustRepository
import com.example.data.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ExplorerFilters(
    val query: String = "",
    val region: String = "All",
    val style: String = "All"
)

data class TripFormState(
    val editingTrip: Roadtrip? = null,
    val template: RouteTemplate? = null
)

class MsafaraViewModel(
    private val repository: MsafaraRepository,
    private val trustRepository: TrustRepository,
    val currentUserId: String,
    val currentUserName: String,
    val currentUserEmail: String
) : ViewModel() {

    val isSignedIn: Boolean
        get() = currentUserId.isNotBlank()

    private val _filters = MutableStateFlow(ExplorerFilters())
    val filters: StateFlow<ExplorerFilters> = _filters.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _formContext = MutableStateFlow(TripFormState())
    val formContext: StateFlow<TripFormState> = _formContext.asStateFlow()

    val exploreTripsState: StateFlow<UiState<List<Roadtrip>>> =
        repository.observeExploreTrips()
            .map<List<Roadtrip>, UiState<List<Roadtrip>>> { UiState.Success(it) }
            .catch { error -> handleFlowError(error, "explore trips") { emit(it) } }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val filteredExploreTrips: StateFlow<UiState<List<Roadtrip>>> =
        combine(exploreTripsState, _filters) { state, filter ->
            when (state) {
                is UiState.Loading -> UiState.Loading
                is UiState.Error -> state
                is UiState.Success -> {
                    val q = filter.query.trim().lowercase()
                    val filtered = state.data.filter { trip ->
                        val matchesRegion = filter.region == "All" ||
                            trip.region.equals(filter.region, ignoreCase = true)
                        val matchesStyle = filter.style == "All" ||
                            trip.style.equals(filter.style, ignoreCase = true)
                        val matchesQuery = q.isEmpty() ||
                            trip.title.lowercase().contains(q) ||
                            trip.origin.lowercase().contains(q) ||
                            trip.destination.lowercase().contains(q) ||
                            trip.region.lowercase().contains(q) ||
                            trip.hostName.lowercase().contains(q) ||
                            trip.vehicleType.lowercase().contains(q)
                        matchesRegion && matchesStyle && matchesQuery
                    }
                    UiState.Success(filtered)
                }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    val hostedTripsState: StateFlow<UiState<List<Roadtrip>>> =
        if (isSignedIn) {
            repository.observeHostedTrips(currentUserId)
                .map<List<Roadtrip>, UiState<List<Roadtrip>>> { UiState.Success(it) }
                .catch { error -> handleFlowError(error, "hosted trips") { emit(it) } }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                    initialValue = UiState.Loading
                )
        } else {
            flowOf(UiState.Success(emptyList<Roadtrip>()))
                .stateIn(viewModelScope, SharingStarted.Eagerly, UiState.Success(emptyList()))
        }

    val myBookingsState: StateFlow<UiState<List<Booking>>> =
        if (isSignedIn) {
            repository.observeMyBookings(currentUserId)
                .map<List<Booking>, UiState<List<Booking>>> { UiState.Success(it) }
                .catch { error -> handleFlowError(error, "my bookings") { emit(it) } }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                    initialValue = UiState.Loading
                )
        } else {
            flowOf(UiState.Success(emptyList<Booking>()))
                .stateIn(viewModelScope, SharingStarted.Eagerly, UiState.Success(emptyList()))
        }

    val myProfileState: StateFlow<UiState<MemberProfile?>> =
        if (isSignedIn) {
            trustRepository.observeMyProfile(currentUserId)
                .map<MemberProfile?, UiState<MemberProfile?>> { UiState.Success(it) }
                .catch { error -> handleFlowError(error, "member profile") { emit(it) } }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                    initialValue = UiState.Loading
                )
        } else {
            flowOf(UiState.Success<MemberProfile?>(null))
                .stateIn(viewModelScope, SharingStarted.Eagerly, UiState.Success(null))
        }

    val myHostVerificationState: StateFlow<UiState<HostVerification?>> =
        if (isSignedIn) {
            trustRepository.observeMyHostVerification(currentUserId)
                .map<HostVerification?, UiState<HostVerification?>> { UiState.Success(it) }
                .catch { error -> handleFlowError(error, "host verification") { emit(it) } }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                    initialValue = UiState.Loading
                )
        } else {
            flowOf(UiState.Success<HostVerification?>(null))
                .stateIn(viewModelScope, SharingStarted.Eagerly, UiState.Success(null))
        }

    fun observePublicProfile(uid: String): StateFlow<UiState<PublicProfile?>> =
        if (uid.isNotBlank()) {
            trustRepository.observePublicProfile(uid)
                .map<PublicProfile?, UiState<PublicProfile?>> { UiState.Success(it) }
                .catch { error -> handleFlowError(error, "public profile $uid") { emit(it) } }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                    initialValue = UiState.Loading
                )
        } else {
            flowOf(UiState.Success<PublicProfile?>(null))
                .stateIn(viewModelScope, SharingStarted.Eagerly, UiState.Success(null))
        }

    fun observeTrip(tripId: String): StateFlow<UiState<Roadtrip?>> =
        repository.observeTrip(tripId)
            .map<Roadtrip?, UiState<Roadtrip?>> { UiState.Success(it) }
            .catch { error -> handleFlowError(error, "trip $tripId") { emit(it) } }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    fun observeHostTripBookings(tripId: String): StateFlow<UiState<List<Booking>>> =
        if (isSignedIn) {
            repository.observeHostTripBookings(currentUserId, tripId)
                .map<List<Booking>, UiState<List<Booking>>> { UiState.Success(it) }
                .catch { error -> handleFlowError(error, "trip manifest") { emit(it) } }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                    initialValue = UiState.Loading
                )
        } else {
            flowOf(UiState.Success(emptyList<Booking>()))
                .stateIn(viewModelScope, SharingStarted.Eagerly, UiState.Success(emptyList()))
        }

    fun observeTripReviews(tripId: String): StateFlow<UiState<List<TripReview>>> =
        if (tripId.isNotBlank()) {
            repository.observeTripReviews(tripId)
                .map<List<TripReview>, UiState<List<TripReview>>> { UiState.Success(it) }
                .catch { error -> handleFlowError(error, "trip reviews") { emit(it) } }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                    initialValue = UiState.Loading
                )
        } else {
            flowOf(UiState.Success(emptyList<TripReview>()))
                .stateIn(viewModelScope, SharingStarted.Eagerly, UiState.Success(emptyList()))
        }

    fun updateSearchQuery(query: String) {
        _filters.value = _filters.value.copy(query = query)
    }

    fun selectRegion(region: String) {
        val valid = if (region in TripRegion.filterOptions) region else "All"
        _filters.value = _filters.value.copy(region = valid)
    }

    fun selectStyle(style: String) {
        val valid = if (style in TripStyle.filterOptions) style else "All"
        _filters.value = _filters.value.copy(style = valid)
    }

    fun clearFilters() {
        _filters.value = ExplorerFilters()
    }

    fun startCreateTrip(template: RouteTemplate? = null) {
        _formContext.value = TripFormState(editingTrip = null, template = template)
    }

    fun startEditTrip(trip: Roadtrip) {
        _formContext.value = TripFormState(editingTrip = trip, template = null)
    }

    fun clearFormContext() {
        _formContext.value = TripFormState()
    }

    fun consumeMessage() {
        _message.value = null
    }

    fun showMessage(text: String) {
        _message.value = text
    }

    fun createTrip(
        title: String,
        region: String,
        style: String,
        origin: String,
        destination: String,
        pickupPoint: String,
        departureDate: String,
        durationDays: Int,
        vehicleType: String,
        totalSeats: Int,
        priceKes: Int,
        coverKey: String,
        description: String,
        included: List<String>,
        paymentMethod: String,
        paymentNumber: String,
        paymentAccount: String,
        onSuccess: (String) -> Unit
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.createTrip(
                hostName = currentUserName,
                title = title,
                region = region,
                style = style,
                origin = origin,
                destination = destination,
                pickupPoint = pickupPoint,
                departureDate = departureDate,
                durationDays = durationDays,
                vehicleType = vehicleType,
                totalSeats = totalSeats,
                priceKes = priceKes,
                coverKey = coverKey,
                description = description,
                included = included,
                paymentMethod = paymentMethod,
                paymentNumber = paymentNumber,
                paymentAccount = paymentAccount
            )
            _isSubmitting.value = false
            result.onSuccess { tripId ->
                _formContext.value = TripFormState()
                _message.value = "Roadtrip group published!"
                onSuccess(tripId)
            }.onFailure { err ->
                _message.value = err.message ?: "Could not publish trip."
            }
        }
    }

    fun updateTrip(
        trip: Roadtrip,
        title: String,
        region: String,
        style: String,
        origin: String,
        destination: String,
        pickupPoint: String,
        departureDate: String,
        durationDays: Int,
        vehicleType: String,
        totalSeats: Int,
        priceKes: Int,
        coverKey: String,
        description: String,
        included: List<String>,
        paymentMethod: String,
        paymentNumber: String,
        paymentAccount: String,
        onSuccess: () -> Unit
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.updateTrip(
                trip = trip,
                title = title,
                region = region,
                style = style,
                origin = origin,
                destination = destination,
                pickupPoint = pickupPoint,
                departureDate = departureDate,
                durationDays = durationDays,
                vehicleType = vehicleType,
                totalSeats = totalSeats,
                priceKes = priceKes,
                coverKey = coverKey,
                description = description,
                included = included,
                paymentMethod = paymentMethod,
                paymentNumber = paymentNumber,
                paymentAccount = paymentAccount
            )
            _isSubmitting.value = false
            result.onSuccess {
                _formContext.value = TripFormState()
                _message.value = "Roadtrip updated."
                onSuccess()
            }.onFailure { err ->
                _message.value = err.message ?: "Could not update trip."
            }
        }
    }

    fun bookSeats(
        tripId: String,
        customTravelerName: String,
        seats: Int,
        pickupNote: String,
        payerPhone: String,
        onSuccess: (String) -> Unit
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            val effectiveName = customTravelerName.trim().ifBlank { currentUserName }
            val result = repository.bookSeats(
                tripId = tripId,
                travelerName = effectiveName,
                seats = seats,
                pickupNote = pickupNote,
                payerPhone = payerPhone
            )
            _isSubmitting.value = false
            result.onSuccess { code ->
                _message.value = "Booked as $effectiveName! Complete payment on your phone ($code)."
                onSuccess(code)
            }.onFailure { err ->
                _message.value = err.message ?: "Booking failed. Please try again."
            }
        }
    }

    fun updateBookingTravelerName(
        bookingId: String,
        newName: String,
        onSuccess: () -> Unit = {}
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.updateBookingTravelerName(bookingId, newName)
            _isSubmitting.value = false
            result.onSuccess {
                _message.value = "Booking name updated to ${newName.trim()}."
                onSuccess()
            }.onFailure { err ->
                _message.value = err.message ?: "Could not update booking name."
            }
        }
    }

    fun submitPaymentReference(
        bookingId: String,
        payerPhone: String,
        paymentRef: String,
        onSuccess: () -> Unit = {}
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.submitPaymentReference(bookingId, payerPhone, paymentRef)
            _isSubmitting.value = false
            result.onSuccess {
                _message.value = "Payment reference sent to host for verification."
                onSuccess()
            }.onFailure { err ->
                _message.value = err.message ?: "Could not submit payment reference."
            }
        }
    }

    fun updateBookingPaymentStatus(
        bookingId: String,
        status: PaymentStatus
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.updateBookingPaymentStatus(bookingId, status)
            _isSubmitting.value = false
            result.onSuccess {
                _message.value = "Payment status updated to ${status.label}."
            }.onFailure { err ->
                _message.value = err.message ?: "Could not update payment status."
            }
        }
    }

    fun cancelBooking(tripId: String, onSuccess: () -> Unit = {}) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.cancelBooking(tripId)
            _isSubmitting.value = false
            result.onSuccess {
                _message.value = "Booking cancelled and seats released."
                onSuccess()
            }.onFailure { err ->
                _message.value = err.message ?: "Could not cancel booking."
            }
        }
    }

    fun cancelTrip(tripId: String, reason: String = "", onSuccess: () -> Unit = {}) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.cancelTrip(tripId, reason)
            _isSubmitting.value = false
            result.onSuccess {
                _message.value = "Trip has been called off."
                onSuccess()
            }.onFailure { err ->
                _message.value = err.message ?: "Could not call off trip."
            }
        }
    }

    fun postponeTrip(
        trip: Roadtrip,
        newDepartureDate: String,
        reason: String,
        onSuccess: () -> Unit = {}
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.postponeTrip(trip, newDepartureDate, reason)
            _isSubmitting.value = false
            result.onSuccess {
                _message.value = "Trip postponed to $newDepartureDate."
                onSuccess()
            }.onFailure { err ->
                _message.value = err.message ?: "Could not postpone trip."
            }
        }
    }

    fun resumeTrip(trip: Roadtrip, onSuccess: () -> Unit = {}) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.resumeTrip(trip)
            _isSubmitting.value = false
            result.onSuccess {
                _message.value = "Trip resumed and open for travelers."
                onSuccess()
            }.onFailure { err ->
                _message.value = err.message ?: "Could not resume trip."
            }
        }
    }

    fun completeTrip(trip: Roadtrip, onSuccess: () -> Unit = {}) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.completeTrip(trip)
            _isSubmitting.value = false
            result.onSuccess {
                _message.value = "Trip marked completed! Travelers can now post reviews."
                onSuccess()
            }.onFailure { err ->
                _message.value = err.message ?: "Could not complete trip."
            }
        }
    }

    fun submitTripReview(
        tripId: String,
        reviewerName: String,
        rating: Int,
        comment: String,
        isUpdate: Boolean,
        onSuccess: () -> Unit = {}
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.submitTripReview(
                tripId = tripId,
                reviewerName = reviewerName,
                rating = rating,
                comment = comment,
                isUpdate = isUpdate
            )
            _isSubmitting.value = false
            result.onSuccess {
                _message.value = if (isUpdate) "Review updated." else "Thanks for reviewing this trip!"
                onSuccess()
            }.onFailure { err ->
                _message.value = err.message ?: "Could not save review."
            }
        }
    }

    fun deleteTripReview(tripId: String, onSuccess: () -> Unit = {}) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.deleteTripReview(tripId)
            _isSubmitting.value = false
            result.onSuccess {
                _message.value = "Review removed."
                onSuccess()
            }.onFailure { err ->
                _message.value = err.message ?: "Could not delete review."
            }
        }
    }

    fun deleteTrip(tripId: String, onSuccess: () -> Unit = {}) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.deleteTrip(tripId)
            _isSubmitting.value = false
            result.onSuccess {
                _message.value = "Trip deleted."
                onSuccess()
            }.onFailure { err ->
                _message.value = err.message ?: "Could not delete trip."
            }
        }
    }

    fun saveMemberProfile(
        fullName: String,
        phone: String,
        photoType: MemberPhotoType,
        profilePhotoBase64: String,
        onSuccess: () -> Unit = {}
    ) {
        if (_isSubmitting.value) return
        val existingProfile = (myProfileState.value as? UiState.Success)?.data
        val hasVerification = (myHostVerificationState.value as? UiState.Success)?.data != null
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = trustRepository.saveMemberProfile(
                fullName = fullName,
                phone = phone,
                photoType = photoType,
                profilePhotoBase64 = profilePhotoBase64,
                existingProfile = existingProfile,
                hasHostVerification = hasVerification
            )
            _isSubmitting.value = false
            result.onSuccess {
                _message.value = "Member profile saved."
                onSuccess()
            }.onFailure { err ->
                _message.value = err.message ?: "Could not save profile."
            }
        }
    }

    fun submitHostVerification(
        legalName: String,
        idType: IdDocumentType,
        idNumber: String,
        phone: String,
        emergencyContactName: String,
        emergencyContactPhone: String,
        vehiclePlate: String,
        idFrontBase64: String,
        idBackBase64: String,
        passportPhotoBase64: String,
        consentAccepted: Boolean,
        onSuccess: () -> Unit = {}
    ) {
        if (_isSubmitting.value) return
        val existingVerification = (myHostVerificationState.value as? UiState.Success)?.data
        val fallbackName = (myProfileState.value as? UiState.Success)?.data?.fullName
            ?: currentUserName
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = trustRepository.submitHostVerification(
                legalName = legalName,
                idType = idType,
                idNumber = idNumber,
                phone = phone,
                emergencyContactName = emergencyContactName,
                emergencyContactPhone = emergencyContactPhone,
                vehiclePlate = vehiclePlate,
                idFrontBase64 = idFrontBase64,
                idBackBase64 = idBackBase64,
                passportPhotoBase64 = passportPhotoBase64,
                consentAccepted = consentAccepted,
                existingVerification = existingVerification,
                fallbackDisplayName = fallbackName
            )
            _isSubmitting.value = false
            result.onSuccess {
                _message.value = "Identity documents submitted for host review."
                onSuccess()
            }.onFailure { err ->
                _message.value = err.message ?: "Could not submit verification."
            }
        }
    }

    fun deleteHostVerification(onSuccess: () -> Unit = {}) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = trustRepository.deleteHostVerification()
            _isSubmitting.value = false
            result.onSuccess {
                _message.value = "Verification documents withdrawn and deleted."
                onSuccess()
            }.onFailure { err ->
                _message.value = err.message ?: "Could not delete verification documents."
            }
        }
    }

    private suspend fun handleFlowError(
        error: Throwable,
        contextLabel: String,
        emitError: suspend (UiState.Error) -> Unit
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing $contextLabel", rootError)
        emitError(UiState.Error(rootError.message ?: "Unable to load $contextLabel."))
    }

    companion object {
        private const val TAG = "MsafaraVM"
        private const val STOP_TIMEOUT_MS = 5000L
    }
}
