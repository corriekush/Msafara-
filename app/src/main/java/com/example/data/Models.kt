package com.example.data

import androidx.annotation.DrawableRes
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class TripRegion(val label: String) {
    KENYA("Kenya"),
    TANZANIA("Tanzania"),
    UGANDA("Uganda"),
    RWANDA("Rwanda"),
    CROSS_BORDER("Cross-Border");

    companion object {
        val filterOptions = listOf("All") + entries.map { it.label }
        fun fromRaw(raw: String): TripRegion =
            entries.firstOrNull { it.label.equals(raw, ignoreCase = true) } ?: KENYA
    }
}

enum class TripStyle(val label: String) {
    WEEKEND("Weekend"),
    OVERLAND_4X4("4x4 Overland"),
    COASTAL("Coastal"),
    WILDLIFE("Wildlife"),
    CROSS_BORDER("Cross-Border");

    companion object {
        val filterOptions = listOf("All") + entries.map { it.label }
        fun fromRaw(raw: String): TripStyle =
            entries.firstOrNull { it.label.equals(raw, ignoreCase = true) } ?: WEEKEND
    }
}

enum class CoverTheme(
    val key: String,
    val label: String,
    @DrawableRes val drawableRes: Int
) {
    RIFT_VALLEY("rift_valley", "Rift Valley", R.drawable.img_rift_valley_1797669669877),
    MAASAI_MARA("maasai_mara", "Maasai Mara", R.drawable.img_maasai_mara_1797669670083),
    DIANI_COAST("diani_coast", "Diani Coast", R.drawable.img_diani_coast_1797669670552),
    KILIMANJARO("kilimanjaro_amboseli", "Amboseli & Kili", R.drawable.img_kilimanjaro_amboseli_1797669670414);

    companion object {
        fun fromKey(key: String): CoverTheme =
            entries.firstOrNull { it.key == key } ?: RIFT_VALLEY
    }
}

enum class TripStatus(val raw: String, val label: String) {
    OPEN("OPEN", "Open"),
    FULL("FULL", "Full"),
    POSTPONED("POSTPONED", "Postponed"),
    COMPLETED("COMPLETED", "Completed"),
    CANCELLED("CANCELLED", "Called Off");

    companion object {
        fun fromRaw(raw: String): TripStatus =
            entries.firstOrNull { it.raw == raw } ?: OPEN
    }
}

@Keep
@IgnoreExtraProperties
data class TripReview(
    @DocumentId val id: String = "",
    val tripId: String = "",
    val reviewerId: String = "",
    val reviewerName: String = "",
    val rating: Long = 5L,
    val comment: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class TripCountdown(
    val daysRemaining: Long,
    val headline: String,
    val subtitle: String,
    val badgeLabel: String,
    val isUrgent: Boolean,
    val isOngoing: Boolean,
    val isDone: Boolean
)

fun computeTripCountdown(
    departureDateIso: String,
    durationDays: Long = 1L,
    tripStatus: TripStatus = TripStatus.OPEN
): TripCountdown {
    if (tripStatus == TripStatus.COMPLETED) {
        return TripCountdown(
            daysRemaining = 0L,
            headline = "Trip Completed",
            subtitle = "Share your rating and review to help future travelers.",
            badgeLabel = "Done · Review",
            isUrgent = false,
            isOngoing = false,
            isDone = true
        )
    }
    if (tripStatus == TripStatus.CANCELLED) {
        return TripCountdown(
            daysRemaining = 0L,
            headline = "Trip Called Off",
            subtitle = "This roadtrip is no longer departing.",
            badgeLabel = "Called Off",
            isUrgent = false,
            isOngoing = false,
            isDone = false
        )
    }

    val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
    val depDate = try {
        parser.parse(departureDateIso)
    } catch (_: Exception) {
        null
    } ?: return TripCountdown(
        daysRemaining = 0L,
        headline = "Departure TBD",
        subtitle = departureDateIso,
        badgeLabel = departureDateIso,
        isUrgent = false,
        isOngoing = false,
        isDone = false
    )

    val todayCal = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val depCal = Calendar.getInstance().apply {
        time = depDate
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    val diffMs = depCal.timeInMillis - todayCal.timeInMillis
    val days = TimeUnit.MILLISECONDS.toDays(diffMs)
    val safeDuration = durationDays.coerceAtLeast(1L)

    if (tripStatus == TripStatus.POSTPONED) {
        val label = when {
            days > 1L -> "Postponed · In ${days}d"
            days == 1L -> "Postponed · Tomorrow"
            days == 0L -> "Postponed · Today"
            else -> "Postponed"
        }
        return TripCountdown(
            daysRemaining = days,
            headline = "Trip Postponed",
            subtitle = if (days > 0L) "Rescheduled departure in $days day${if (days == 1L) "" else "s"}." else "Waiting for host's next date update.",
            badgeLabel = label,
            isUrgent = true,
            isOngoing = false,
            isDone = false
        )
    }

    return when {
        days > 1L -> TripCountdown(
            daysRemaining = days,
            headline = "$days days until departure",
            subtitle = "Reminder: Departing ${formatFullDepartureDate(departureDateIso)}.",
            badgeLabel = "${days}d left",
            isUrgent = days <= 3L,
            isOngoing = false,
            isDone = false
        )
        days == 1L -> TripCountdown(
            daysRemaining = 1L,
            headline = "1 day to go — Tomorrow!",
            subtitle = "Double-check your pickup point, ID, and luggage.",
            badgeLabel = "Tomorrow!",
            isUrgent = true,
            isOngoing = false,
            isDone = false
        )
        days == 0L -> TripCountdown(
            daysRemaining = 0L,
            headline = "Departure Day is Today!",
            subtitle = "Safe travels! Reach your pickup point early.",
            badgeLabel = "Today!",
            isUrgent = true,
            isOngoing = true,
            isDone = false
        )
        days > -safeDuration -> TripCountdown(
            daysRemaining = days,
            headline = "Roadtrip in Progress",
            subtitle = "Enjoy the convoy across East Africa!",
            badgeLabel = "Ongoing",
            isUrgent = false,
            isOngoing = true,
            isDone = false
        )
        else -> TripCountdown(
            daysRemaining = days,
            headline = "Trip Completed",
            subtitle = "Hope you had an amazing ride! Leave a review below.",
            badgeLabel = "Done · Review",
            isUrgent = false,
            isOngoing = false,
            isDone = true
        )
    }
}

enum class PaymentMethod(val label: String, val numberHint: String, val ussdCode: String?) {
    MPESA_SEND_MONEY("M-Pesa Send Money", "Host phone (e.g. 0712345678)", "*334#"),
    MPESA_TILL("M-Pesa Till", "Buy Goods Till number", "*334#"),
    MPESA_PAYBILL("M-Pesa Paybill", "Paybill business number", "*334#"),
    AIRTEL_MONEY("Airtel Money", "Airtel Money phone number", "*334#"),
    CASH_ON_MEETUP("Cash on Meetup", "Contact number (optional)", null);

    companion object {
        fun fromRaw(raw: String): PaymentMethod =
            entries.firstOrNull { it.label.equals(raw, ignoreCase = true) } ?: MPESA_SEND_MONEY
    }
}

enum class PaymentStatus(val raw: String, val label: String) {
    PENDING("PENDING", "Payment Pending"),
    REFERENCE_SUBMITTED("REFERENCE_SUBMITTED", "Ref Submitted"),
    PAID("PAID", "Paid");

    companion object {
        fun fromRaw(raw: String): PaymentStatus =
            entries.firstOrNull { it.raw == raw } ?: PENDING
    }
}

enum class MemberPhotoType(val label: String) {
    PASSPORT_HEADSHOT("Passport / Headshot"),
    FULL_BODY("Full Body");

    companion object {
        fun fromRaw(raw: String): MemberPhotoType =
            entries.firstOrNull { it.label.equals(raw, ignoreCase = true) } ?: PASSPORT_HEADSHOT
    }
}

enum class IdDocumentType(val label: String) {
    NATIONAL_ID("National ID"),
    PASSPORT("Passport"),
    DRIVERS_LICENSE("Driver's License");

    companion object {
        fun fromRaw(raw: String): IdDocumentType =
            entries.firstOrNull { it.label.equals(raw, ignoreCase = true) } ?: NATIONAL_ID
    }
}

enum class HostVerificationStatus(val raw: String, val label: String) {
    NONE("NONE", "Unverified Host"),
    PENDING_REVIEW("PENDING_REVIEW", "ID Submitted · Pending Review"),
    VERIFIED("VERIFIED", "Verified Host"),
    REJECTED("REJECTED", "Action Needed");

    companion object {
        fun fromRaw(raw: String): HostVerificationStatus =
            entries.firstOrNull { it.raw == raw } ?: NONE
    }
}

@Keep
@IgnoreExtraProperties
data class MemberProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val fullName: String = "",
    val phone: String = "",
    val photoType: String = MemberPhotoType.PASSPORT_HEADSHOT.label,
    val profilePhotoBase64: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val photoTypeEnum: MemberPhotoType
        get() = MemberPhotoType.fromRaw(photoType)

    val isComplete: Boolean
        get() = fullName.trim().length >= 2 &&
            phone.trim().length >= 6 &&
            profilePhotoBase64.length >= 64
}

@Keep
@IgnoreExtraProperties
data class PublicProfile(
    @DocumentId val id: String = "",
    val displayName: String = "",
    val photoType: String = MemberPhotoType.PASSPORT_HEADSHOT.label,
    val avatarBase64: String = "",
    val hostVerificationState: String = HostVerificationStatus.NONE.raw,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val verificationStatus: HostVerificationStatus
        get() = HostVerificationStatus.fromRaw(hostVerificationState)
}

@Keep
@IgnoreExtraProperties
data class HostVerification(
    @DocumentId val id: String = "",
    val uid: String = "",
    val legalName: String = "",
    val idType: String = IdDocumentType.NATIONAL_ID.label,
    val idNumber: String = "",
    val phone: String = "",
    val emergencyContactName: String = "",
    val emergencyContactPhone: String = "",
    val vehiclePlate: String = "",
    val idFrontBase64: String = "",
    val idBackBase64: String = "",
    val passportPhotoBase64: String = "",
    val status: String = HostVerificationStatus.PENDING_REVIEW.raw,
    val consentAccepted: Boolean = false,
    @ServerTimestamp val submittedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val idTypeEnum: IdDocumentType
        get() = IdDocumentType.fromRaw(idType)

    val verificationStatus: HostVerificationStatus
        get() = HostVerificationStatus.fromRaw(status)

    val isSubmitted: Boolean
        get() = idFrontBase64.length >= 64 &&
            idBackBase64.length >= 64 &&
            passportPhotoBase64.length >= 64 &&
            consentAccepted
}

enum class StoryMediaType(val raw: String, val label: String) {
    PHOTO("PHOTO", "Photo"),
    CLIP("CLIP", "Video Clip");

    companion object {
        fun fromRaw(raw: String): StoryMediaType =
            entries.firstOrNull { it.raw == raw } ?: PHOTO
    }
}

enum class StoryAuthorRole(val raw: String, val label: String) {
    MEMBER("MEMBER", "Traveler"),
    HOST("HOST", "Host");

    companion object {
        fun fromRaw(raw: String): StoryAuthorRole =
            entries.firstOrNull { it.raw == raw } ?: MEMBER
    }
}

@Keep
@IgnoreExtraProperties
data class Story(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorAvatarBase64: String = "",
    val authorRole: String = StoryAuthorRole.MEMBER.raw,
    val hostId: String = "",
    val hostName: String = "",
    val linkedTripId: String = "",
    val linkedTripTitle: String = "",
    val mediaType: String = StoryMediaType.PHOTO.raw,
    val mediaBase64: String = "",
    val videoUrl: String = "",
    val durationSec: Long = 0L,
    val caption: String = "",
    val location: String = "",
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val mediaTypeEnum: StoryMediaType
        get() = StoryMediaType.fromRaw(mediaType)

    val authorRoleEnum: StoryAuthorRole
        get() = StoryAuthorRole.fromRaw(authorRole)

    val targetHostId: String
        get() = hostId.ifBlank { if (authorRoleEnum == StoryAuthorRole.HOST) authorId else "" }

    val targetHostName: String
        get() = hostName.ifBlank { if (authorRoleEnum == StoryAuthorRole.HOST) authorName else "" }
}

@Keep
@IgnoreExtraProperties
data class StoryComment(
    @DocumentId val id: String = "",
    val storyId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

fun formatClipDuration(seconds: Long): String {
    if (seconds <= 0L) return "CLIP"
    val mins = seconds / 60L
    val secs = seconds % 60L
    return String.format(Locale.US, "%d:%02d", mins, secs)
}

fun formatRelativeTimestamp(timestamp: Timestamp?): String {
    if (timestamp == null) return "Just now"
    val diffSec = ((System.currentTimeMillis() - timestamp.toDate().time) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60L -> "Just now"
        diffSec < 3600L -> "${diffSec / 60L}m ago"
        diffSec < 86_400L -> "${diffSec / 3600L}h ago"
        diffSec < 604_800L -> "${diffSec / 86_400L}d ago"
        else -> SimpleDateFormat("MMM d", Locale.US).format(timestamp.toDate())
    }
}

@Keep
@IgnoreExtraProperties
data class Roadtrip(
    @DocumentId val id: String = "",
    val hostId: String = "",
    val hostName: String = "",
    val title: String = "",
    val region: String = TripRegion.KENYA.label,
    val style: String = TripStyle.WEEKEND.label,
    val origin: String = "",
    val destination: String = "",
    val pickupPoint: String = "",
    val departureDate: String = "",
    val durationDays: Long = 2L,
    val vehicleType: String = "",
    val totalSeats: Long = 6L,
    val seatsBooked: Long = 0L,
    val priceKes: Long = 0L,
    val coverKey: String = CoverTheme.RIFT_VALLEY.key,
    val description: String = "",
    val included: List<String> = emptyList(),
    val status: String = TripStatus.OPEN.raw,
    val statusReason: String = "",
    val originalDepartureDate: String = "",
    val paymentMethod: String = PaymentMethod.MPESA_SEND_MONEY.label,
    val paymentNumber: String = "",
    val paymentAccount: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val seatsRemaining: Int
        get() = (totalSeats - seatsBooked).coerceAtLeast(0L).toInt()

    val tripStatus: TripStatus
        get() = TripStatus.fromRaw(status)

    val coverTheme: CoverTheme
        get() = CoverTheme.fromKey(coverKey)

    val paymentMethodEnum: PaymentMethod
        get() = PaymentMethod.fromRaw(paymentMethod)

    val hasHostPaymentNumber: Boolean
        get() = paymentNumber.isNotBlank()

    val isBookable: Boolean
        get() = tripStatus == TripStatus.OPEN && seatsRemaining > 0
}

@Keep
@IgnoreExtraProperties
data class Booking(
    @DocumentId val id: String = "",
    val tripId: String = "",
    val tripTitle: String = "",
    val tripOrigin: String = "",
    val tripDestination: String = "",
    val tripDepartureDate: String = "",
    val tripCoverKey: String = CoverTheme.RIFT_VALLEY.key,
    val hostId: String = "",
    val travelerId: String = "",
    val travelerName: String = "",
    val seatsBooked: Long = 1L,
    val totalPriceKes: Long = 0L,
    val pickupNote: String = "",
    val paymentMethod: String = PaymentMethod.MPESA_SEND_MONEY.label,
    val hostPaymentNumber: String = "",
    val hostPaymentAccount: String = "",
    val payerPhone: String = "",
    val paymentRef: String = "",
    val paymentStatus: String = PaymentStatus.PENDING.raw,
    val confirmationCode: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val coverTheme: CoverTheme
        get() = CoverTheme.fromKey(tripCoverKey)

    val paymentMethodEnum: PaymentMethod
        get() = PaymentMethod.fromRaw(paymentMethod)

    val paymentStatusEnum: PaymentStatus
        get() = PaymentStatus.fromRaw(paymentStatus)
}

/**
 * Starter itinerary blueprints shown on the empty-state Explore screen so hosts
 * can quickly pre-fill a real roadtrip group without populating fake listings.
 */
data class RouteTemplate(
    val id: String,
    val title: String,
    val region: TripRegion,
    val style: TripStyle,
    val origin: String,
    val destination: String,
    val pickupPoint: String,
    val durationDays: Int,
    val vehicleType: String,
    val totalSeats: Int,
    val priceKes: Int,
    val cover: CoverTheme,
    val description: String,
    val included: List<String>
)

val EAST_AFRICA_ROUTE_TEMPLATES = listOf(
    RouteTemplate(
        id = "tpl_rift",
        title = "Rift Valley & Naivasha Weekend",
        region = TripRegion.KENYA,
        style = TripStyle.WEEKEND,
        origin = "Nairobi",
        destination = "Lake Naivasha",
        pickupPoint = "Viewpoint Escarpment Stop",
        durationDays = 2,
        vehicleType = "Tour Van",
        totalSeats = 8,
        priceKes = 6500,
        cover = CoverTheme.RIFT_VALLEY,
        description = "Scenic drive down the Great Rift Valley escarpment with stops at Mai Mahiu, Hell's Gate cycling, and sunset lakeside camp.",
        included = listOf("Fuel", "Guide", "Camping Gear")
    ),
    RouteTemplate(
        id = "tpl_mara",
        title = "Maasai Mara 4x4 Overland",
        region = TripRegion.KENYA,
        style = TripStyle.WILDLIFE,
        origin = "Nairobi",
        destination = "Maasai Mara",
        pickupPoint = "Westlands Sarit Centre",
        durationDays = 3,
        vehicleType = "4x4 Land Cruiser",
        totalSeats = 6,
        priceKes = 18500,
        cover = CoverTheme.MAASAI_MARA,
        description = "Small-group overland convoy through Narok into the Mara reserve with morning and dusk game drives plus group bush camp.",
        included = listOf("Fuel", "Park Fees", "Meals", "Guide")
    ),
    RouteTemplate(
        id = "tpl_diani",
        title = "Mombasa & Diani Coastal Escape",
        region = TripRegion.KENYA,
        style = TripStyle.COASTAL,
        origin = "Nairobi",
        destination = "Diani Beach",
        pickupPoint = "Nyayo Stadium Gate",
        durationDays = 4,
        vehicleType = "Private SUV",
        totalSeats = 5,
        priceKes = 14000,
        cover = CoverTheme.DIANI_COAST,
        description = "Highway roadtrip via Tsavo East viewpoint straight down to palm-lined Diani sands, dhow sailing, and Swahili coastal dinners.",
        included = listOf("Fuel", "Accommodation", "Guide")
    ),
    RouteTemplate(
        id = "tpl_kili",
        title = "Amboseli to Arusha Border Run",
        region = TripRegion.CROSS_BORDER,
        style = TripStyle.CROSS_BORDER,
        origin = "Nairobi",
        destination = "Arusha",
        pickupPoint = "Ole Sereni Junction",
        durationDays = 4,
        vehicleType = "4x4 Land Cruiser",
        totalSeats = 6,
        priceKes = 24000,
        cover = CoverTheme.KILIMANJARO,
        description = "Cross-border East Africa expedition beneath Mount Kilimanjaro via Namanga with Amboseli elephant plains and Arusha coffee stops.",
        included = listOf("Fuel", "Meals", "Guide", "Border Support")
    )
)

val INCLUDED_OPTIONS = listOf(
    "Fuel",
    "Park Fees",
    "Meals",
    "Camping Gear",
    "Accommodation",
    "Guide",
    "Border Support",
    "Drinking Water"
)

val VEHICLE_OPTIONS = listOf(
    "4x4 Land Cruiser",
    "Tour Van",
    "Overland Truck",
    "Private SUV",
    "Self-Drive Convoy"
)

fun formatKes(amount: Long): String {
    val formatter = NumberFormat.getIntegerInstance(Locale.US)
    return "KES ${formatter.format(amount)}"
}

fun formatDepartureDate(isoDate: String): String {
    return try {
        val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val parsed = parser.parse(isoDate) ?: return isoDate
        SimpleDateFormat("EEE, MMM d", Locale.US).format(parsed)
    } catch (_: Exception) {
        isoDate
    }
}

fun formatFullDepartureDate(isoDate: String): String {
    return try {
        val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val parsed = parser.parse(isoDate) ?: return isoDate
        SimpleDateFormat("MMM d, yyyy", Locale.US).format(parsed)
    } catch (_: Exception) {
        isoDate
    }
}
