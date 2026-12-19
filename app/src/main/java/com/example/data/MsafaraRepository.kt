package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale
import kotlin.random.Random

class MsafaraRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private val tripsCollection get() = db.collection(TRIPS_COLLECTION)
    private val bookingsCollection get() = db.collection(BOOKINGS_COLLECTION)

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Please sign in with Google to continue.")
    }

    fun observeExploreTrips(): Flow<List<Roadtrip>> {
        return tripsCollection
            .whereIn("status", listOf(TripStatus.OPEN.raw, TripStatus.FULL.raw))
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    Roadtrip::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedBy { it.departureDate }
            }
            .catch { error ->
                logFlowError(error, OperationType.LIST, TRIPS_COLLECTION)
                throw error
            }
    }

    fun observeHostedTrips(hostId: String): Flow<List<Roadtrip>> {
        return tripsCollection
            .whereEqualTo("hostId", hostId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    Roadtrip::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                logFlowError(error, OperationType.LIST, TRIPS_COLLECTION, expectedUid = hostId)
                throw error
            }
    }

    fun observeMyBookings(travelerId: String): Flow<List<Booking>> {
        return bookingsCollection
            .whereEqualTo("travelerId", travelerId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    Booking::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedBy { it.tripDepartureDate }
            }
            .catch { error ->
                logFlowError(error, OperationType.LIST, BOOKINGS_COLLECTION, expectedUid = travelerId)
                throw error
            }
    }

    fun observeTrip(tripId: String): Flow<Roadtrip?> {
        val docRef = tripsCollection.document(tripId)
        return docRef.snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(
                        Roadtrip::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                } else {
                    null
                }
            }
            .catch { error ->
                logFlowError(error, OperationType.GET, docRef.path)
                throw error
            }
    }

    fun observeHostTripBookings(hostId: String, tripId: String): Flow<List<Booking>> {
        return bookingsCollection
            .whereEqualTo("hostId", hostId)
            .whereEqualTo("tripId", tripId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    Booking::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                logFlowError(error, OperationType.LIST, BOOKINGS_COLLECTION, expectedUid = hostId)
                throw error
            }
    }

    suspend fun createTrip(
        hostName: String,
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
        paymentAccount: String
    ): Result<String> {
        var docPath = TRIPS_COLLECTION
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim()
            val cleanOrigin = origin.trim()
            val cleanDestination = destination.trim()
            val cleanDescription = description.trim()
            val cleanPickup = pickupPoint.trim().take(100)
            val cleanHostName = hostName.trim().ifBlank { "Traveler" }.take(60)
            val cleanVehicle = vehicleType.trim().take(50)
            val cleanIncluded = included.map { it.trim() }.filter { it.isNotEmpty() }.take(10)
            val cleanPayMethod = PaymentMethod.fromRaw(paymentMethod).label
            val cleanPayNumber = paymentNumber.trim().take(24)
            val cleanPayAccount = paymentAccount.trim().take(60)

            require(cleanTitle.length in 3..80) { "Trip title must be between 3 and 80 characters." }
            require(cleanOrigin.length in 2..60) { "Origin must be between 2 and 60 characters." }
            require(cleanDestination.length in 2..60) { "Destination must be between 2 and 60 characters." }
            require(DATE_REGEX.matches(departureDate)) { "Pick a valid departure date." }
            require(durationDays in 1..30) { "Duration must be between 1 and 30 days." }
            require(cleanVehicle.length in 2..50) { "Vehicle type must be between 2 and 50 characters." }
            require(totalSeats in 2..50) { "Total seats must be between 2 and 50." }
            require(priceKes in 0..1_000_000) { "Price per seat must be between 0 and 1,000,000 KES." }
            require(cleanDescription.length in 10..1500) { "Description must be at least 10 characters." }
            if (cleanPayMethod != PaymentMethod.CASH_ON_MEETUP.label) {
                require(cleanPayNumber.length >= 4) { "Enter your payment number for $cleanPayMethod." }
            }

            val docRef = tripsCollection.document()
            docPath = docRef.path

            val payload = buildMap<String, Any> {
                put("hostId", uid)
                put("hostName", cleanHostName)
                put("title", cleanTitle)
                put("region", region)
                put("style", style)
                put("origin", cleanOrigin)
                put("destination", cleanDestination)
                if (cleanPickup.isNotEmpty()) put("pickupPoint", cleanPickup)
                put("departureDate", departureDate)
                put("durationDays", durationDays.toLong())
                put("vehicleType", cleanVehicle)
                put("totalSeats", totalSeats.toLong())
                put("seatsBooked", 0L)
                put("priceKes", priceKes.toLong())
                put("coverKey", coverKey)
                put("description", cleanDescription)
                put("included", cleanIncluded)
                put("status", TripStatus.OPEN.raw)
                put("paymentMethod", cleanPayMethod)
                if (cleanPayNumber.isNotEmpty()) put("paymentNumber", cleanPayNumber)
                if (cleanPayAccount.isNotEmpty()) put("paymentAccount", cleanPayAccount)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }

            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTrip(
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
        paymentAccount: String
    ): Result<Unit> {
        val docPath = "$TRIPS_COLLECTION/${trip.id}"
        return try {
            val uid = requireUserId()
            check(trip.hostId == uid) { "Only the host can edit this trip." }
            check(trip.tripStatus != TripStatus.CANCELLED) { "Cancelled trips cannot be edited." }

            val cleanTitle = title.trim()
            val cleanOrigin = origin.trim()
            val cleanDestination = destination.trim()
            val cleanDescription = description.trim()
            val cleanPickup = pickupPoint.trim().take(100)
            val cleanVehicle = vehicleType.trim().take(50)
            val cleanIncluded = included.map { it.trim() }.filter { it.isNotEmpty() }.take(10)
            val cleanPayMethod = PaymentMethod.fromRaw(paymentMethod).label
            val cleanPayNumber = paymentNumber.trim().take(24)
            val cleanPayAccount = paymentAccount.trim().take(60)

            require(cleanTitle.length in 3..80) { "Trip title must be between 3 and 80 characters." }
            require(cleanOrigin.length in 2..60) { "Origin must be between 2 and 60 characters." }
            require(cleanDestination.length in 2..60) { "Destination must be between 2 and 60 characters." }
            require(DATE_REGEX.matches(departureDate)) { "Pick a valid departure date." }
            require(durationDays in 1..30) { "Duration must be between 1 and 30 days." }
            require(cleanVehicle.length in 2..50) { "Vehicle type must be between 2 and 50 characters." }
            require(totalSeats >= trip.seatsBooked.toInt()) {
                "Total seats cannot be less than ${trip.seatsBooked} already booked."
            }
            require(totalSeats in 2..50) { "Total seats must be between 2 and 50." }
            require(priceKes in 0..1_000_000) { "Price per seat must be between 0 and 1,000,000 KES." }
            require(cleanDescription.length in 10..1500) { "Description must be at least 10 characters." }
            if (cleanPayMethod != PaymentMethod.CASH_ON_MEETUP.label) {
                require(cleanPayNumber.length >= 4) { "Enter your payment number for $cleanPayMethod." }
            }

            val nextStatus = if (trip.seatsBooked >= totalSeats.toLong()) {
                TripStatus.FULL.raw
            } else {
                TripStatus.OPEN.raw
            }

            val updates = mapOf<String, Any>(
                "title" to cleanTitle,
                "region" to region,
                "style" to style,
                "origin" to cleanOrigin,
                "destination" to cleanDestination,
                "pickupPoint" to cleanPickup,
                "departureDate" to departureDate,
                "durationDays" to durationDays.toLong(),
                "vehicleType" to cleanVehicle,
                "totalSeats" to totalSeats.toLong(),
                "priceKes" to priceKes.toLong(),
                "coverKey" to coverKey,
                "description" to cleanDescription,
                "included" to cleanIncluded,
                "status" to nextStatus,
                "paymentMethod" to cleanPayMethod,
                "paymentNumber" to cleanPayNumber,
                "paymentAccount" to cleanPayAccount,
                "updatedAt" to FieldValue.serverTimestamp()
            )

            tripsCollection.document(trip.id).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun cancelTrip(tripId: String, reason: String = ""): Result<Unit> {
        val docPath = "$TRIPS_COLLECTION/$tripId"
        return try {
            requireUserId()
            require(tripId.isNotBlank()) { "Trip ID is missing." }
            val cleanReason = reason.trim().take(240)
            val updates = buildMap<String, Any> {
                put("status", TripStatus.CANCELLED.raw)
                if (cleanReason.isNotEmpty()) put("statusReason", cleanReason)
                put("updatedAt", FieldValue.serverTimestamp())
            }
            tripsCollection.document(tripId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun postponeTrip(
        trip: Roadtrip,
        newDepartureDate: String,
        reason: String
    ): Result<Unit> {
        val docPath = "$TRIPS_COLLECTION/${trip.id}"
        return try {
            val uid = requireUserId()
            check(trip.hostId == uid) { "Only the host can postpone this trip." }
            check(trip.tripStatus != TripStatus.CANCELLED && trip.tripStatus != TripStatus.COMPLETED) {
                "Only active or postponed trips can be rescheduled."
            }
            require(DATE_REGEX.matches(newDepartureDate)) { "Choose a valid new departure date." }
            val cleanReason = reason.trim().take(240)
            val originalDate = trip.originalDepartureDate.ifBlank { trip.departureDate }
            tripsCollection.document(trip.id).update(
                mapOf(
                    "status" to TripStatus.POSTPONED.raw,
                    "departureDate" to newDepartureDate,
                    "originalDepartureDate" to originalDate,
                    "statusReason" to cleanReason,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun resumeTrip(trip: Roadtrip): Result<Unit> {
        val docPath = "$TRIPS_COLLECTION/${trip.id}"
        return try {
            val uid = requireUserId()
            check(trip.hostId == uid) { "Only the host can resume this trip." }
            val nextStatus = if (trip.seatsBooked >= trip.totalSeats) {
                TripStatus.FULL.raw
            } else {
                TripStatus.OPEN.raw
            }
            tripsCollection.document(trip.id).update(
                mapOf(
                    "status" to nextStatus,
                    "statusReason" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun completeTrip(trip: Roadtrip): Result<Unit> {
        val docPath = "$TRIPS_COLLECTION/${trip.id}"
        return try {
            val uid = requireUserId()
            check(trip.hostId == uid) { "Only the host can mark this trip completed." }
            tripsCollection.document(trip.id).update(
                mapOf(
                    "status" to TripStatus.COMPLETED.raw,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateBookingTravelerName(
        bookingId: String,
        newName: String
    ): Result<Unit> {
        val docPath = "$BOOKINGS_COLLECTION/$bookingId"
        return try {
            requireUserId()
            val cleanName = newName.trim().take(60)
            require(cleanName.length >= 2) { "Enter a booking name (at least 2 characters)." }
            bookingsCollection.document(bookingId).update(
                mapOf(
                    "travelerName" to cleanName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observeTripReviews(tripId: String): Flow<List<TripReview>> {
        return tripsCollection.document(tripId)
            .collection(REVIEWS_SUBCOLLECTION)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    TripReview::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                logFlowError(error, OperationType.LIST, "$TRIPS_COLLECTION/$tripId/$REVIEWS_SUBCOLLECTION")
                throw error
            }
    }

    suspend fun submitTripReview(
        tripId: String,
        reviewerName: String,
        rating: Int,
        comment: String,
        isUpdate: Boolean
    ): Result<Unit> {
        var docPath = "$TRIPS_COLLECTION/$tripId/$REVIEWS_SUBCOLLECTION"
        return try {
            val uid = requireUserId()
            require(rating in 1..5) { "Pick a rating from 1 to 5 stars." }
            val cleanComment = comment.trim().take(600)
            require(cleanComment.length >= 3) { "Write a short review (at least 3 characters)." }
            val cleanName = reviewerName.trim().ifBlank { "Traveler" }.take(60)
            val reviewRef = tripsCollection.document(tripId)
                .collection(REVIEWS_SUBCOLLECTION)
                .document(uid)
            docPath = reviewRef.path

            if (isUpdate) {
                reviewRef.update(
                    mapOf(
                        "reviewerName" to cleanName,
                        "rating" to rating.toLong(),
                        "comment" to cleanComment,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                reviewRef.set(
                    mapOf(
                        "tripId" to tripId,
                        "reviewerId" to uid,
                        "reviewerName" to cleanName,
                        "rating" to rating.toLong(),
                        "comment" to cleanComment,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTripReview(tripId: String): Result<Unit> {
        var docPath = "$TRIPS_COLLECTION/$tripId/$REVIEWS_SUBCOLLECTION"
        return try {
            val uid = requireUserId()
            val reviewRef = tripsCollection.document(tripId)
                .collection(REVIEWS_SUBCOLLECTION)
                .document(uid)
            docPath = reviewRef.path
            reviewRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTrip(tripId: String): Result<Unit> {
        val docPath = "$TRIPS_COLLECTION/$tripId"
        return try {
            requireUserId()
            require(tripId.isNotBlank()) { "Trip ID is missing." }
            tripsCollection.document(tripId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun bookSeats(
        tripId: String,
        travelerName: String,
        seats: Int,
        pickupNote: String,
        payerPhone: String
    ): Result<String> {
        val tripRef = tripsCollection.document(tripId)
        var logPath = "$BOOKINGS_COLLECTION/$tripId"
        return try {
            val uid = requireUserId()
            require(seats in 1..12) { "You can book between 1 and 12 seats." }
            val cleanNote = pickupNote.trim().take(200)
            val cleanPayerPhone = payerPhone.trim().take(24)
            val cleanTravelerName = travelerName.trim().ifBlank { "Traveler" }.take(60)
            val bookingId = "${tripId}_${uid}"
            logPath = "$BOOKINGS_COLLECTION/$bookingId"
            val bookingRef = bookingsCollection.document(bookingId)
            val code = generateConfirmationCode()

            db.runTransaction { transaction ->
                val tripSnap = transaction.get(tripRef)
                if (!tripSnap.exists()) {
                    throw IllegalStateException("This roadtrip is no longer available.")
                }
                val currentStatus = tripSnap.getString("status") ?: TripStatus.CANCELLED.raw
                if (currentStatus != TripStatus.OPEN.raw) {
                    throw IllegalStateException("This roadtrip is no longer open for booking.")
                }
                val existingBooking = transaction.get(bookingRef)
                if (existingBooking.exists()) {
                    throw IllegalStateException("You already have seats booked on this trip.")
                }

                val totalSeats = tripSnap.getLong("totalSeats") ?: 0L
                val bookedSeats = tripSnap.getLong("seatsBooked") ?: 0L
                val priceKes = tripSnap.getLong("priceKes") ?: 0L
                val nextBooked = bookedSeats + seats.toLong()
                if (nextBooked > totalSeats) {
                    val left = (totalSeats - bookedSeats).coerceAtLeast(0L)
                    throw IllegalStateException("Only $left seat(s) remain on this trip.")
                }

                val nextStatus = if (nextBooked >= totalSeats) {
                    TripStatus.FULL.raw
                } else {
                    TripStatus.OPEN.raw
                }

                val payMethod = tripSnap.getString("paymentMethod") ?: PaymentMethod.MPESA_SEND_MONEY.label
                val hostPayNum = tripSnap.getString("paymentNumber").orEmpty().trim().take(24)
                val hostPayAcc = tripSnap.getString("paymentAccount").orEmpty().trim().take(60)

                val bookingPayload = buildMap<String, Any> {
                    put("tripId", tripId)
                    put("tripTitle", tripSnap.getString("title") ?: "Roadtrip")
                    put("tripOrigin", tripSnap.getString("origin") ?: "")
                    put("tripDestination", tripSnap.getString("destination") ?: "")
                    put("tripDepartureDate", tripSnap.getString("departureDate") ?: "")
                    put("tripCoverKey", tripSnap.getString("coverKey") ?: CoverTheme.RIFT_VALLEY.key)
                    put("hostId", tripSnap.getString("hostId") ?: "")
                    put("travelerId", uid)
                    put("travelerName", cleanTravelerName)
                    put("seatsBooked", seats.toLong())
                    put("totalPriceKes", priceKes * seats.toLong())
                    if (cleanNote.isNotEmpty()) put("pickupNote", cleanNote)
                    put("paymentMethod", PaymentMethod.fromRaw(payMethod).label)
                    if (hostPayNum.isNotEmpty()) put("hostPaymentNumber", hostPayNum)
                    if (hostPayAcc.isNotEmpty()) put("hostPaymentAccount", hostPayAcc)
                    if (cleanPayerPhone.isNotEmpty()) put("payerPhone", cleanPayerPhone)
                    put("paymentStatus", PaymentStatus.PENDING.raw)
                    put("confirmationCode", code)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }

                transaction.set(bookingRef, bookingPayload)
                transaction.update(
                    tripRef,
                    mapOf(
                        "seatsBooked" to nextBooked,
                        "status" to nextStatus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, logPath)
            Result.failure(e)
        }
    }

    suspend fun submitPaymentReference(
        bookingId: String,
        payerPhone: String,
        paymentRef: String
    ): Result<Unit> {
        val docPath = "$BOOKINGS_COLLECTION/$bookingId"
        return try {
            requireUserId()
            val cleanRef = paymentRef.trim().uppercase(Locale.US).take(40)
            val cleanPhone = payerPhone.trim().take(24)
            require(cleanRef.length >= 4) { "Enter the transaction reference code (e.g. TK84XY92AB)." }
            val updates = mapOf<String, Any>(
                "payerPhone" to cleanPhone,
                "paymentRef" to cleanRef,
                "paymentStatus" to PaymentStatus.REFERENCE_SUBMITTED.raw,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            bookingsCollection.document(bookingId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateBookingPaymentStatus(
        bookingId: String,
        status: PaymentStatus
    ): Result<Unit> {
        val docPath = "$BOOKINGS_COLLECTION/$bookingId"
        return try {
            requireUserId()
            bookingsCollection.document(bookingId).update(
                mapOf(
                    "paymentStatus" to status.raw,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun cancelBooking(tripId: String): Result<Unit> {
        val tripRef = tripsCollection.document(tripId)
        return try {
            val uid = requireUserId()
            val bookingId = "${tripId}_${uid}"
            val bookingRef = bookingsCollection.document(bookingId)

            db.runTransaction { transaction ->
                val bookingSnap = transaction.get(bookingRef)
                if (!bookingSnap.exists()) {
                    throw IllegalStateException("Booking not found.")
                }
                val seatsToFree = bookingSnap.getLong("seatsBooked") ?: 0L
                val tripSnap = transaction.get(tripRef)
                if (tripSnap.exists()) {
                    val currentStatus = tripSnap.getString("status") ?: TripStatus.OPEN.raw
                    if (currentStatus in listOf(TripStatus.OPEN.raw, TripStatus.FULL.raw, TripStatus.POSTPONED.raw)) {
                        val bookedSeats = tripSnap.getLong("seatsBooked") ?: 0L
                        val totalSeats = tripSnap.getLong("totalSeats") ?: 0L
                        val nextBooked = (bookedSeats - seatsToFree).coerceAtLeast(0L)
                        val nextStatus = if (currentStatus == TripStatus.POSTPONED.raw) {
                            TripStatus.POSTPONED.raw
                        } else if (nextBooked >= totalSeats) {
                            TripStatus.FULL.raw
                        } else {
                            TripStatus.OPEN.raw
                        }
                        transaction.update(
                            tripRef,
                            mapOf(
                                "seatsBooked" to nextBooked,
                                "status" to nextStatus,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
                transaction.delete(bookingRef)
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "$BOOKINGS_COLLECTION/$tripId")
            Result.failure(e)
        }
    }

    private fun logFlowError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUid: String? = null
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception) ?: return
        val currentUid = auth.currentUser?.uid
        if (currentUid != null && (expectedUid == null || currentUid == expectedUid)) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }

    private fun generateConfirmationCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val suffix = (1..5).map { chars[Random.nextInt(chars.length)] }.joinToString("")
        return String.format(Locale.US, "MSF-%s", suffix)
    }

    companion object {
        const val TRIPS_COLLECTION = "trips"
        const val BOOKINGS_COLLECTION = "bookings"
        const val REVIEWS_SUBCOLLECTION = "reviews"
        private val DATE_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")
    }
}
