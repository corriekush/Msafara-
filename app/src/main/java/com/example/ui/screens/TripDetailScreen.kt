package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.EventSeat
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.Booking
import com.example.data.PaymentStatus
import com.example.data.HostVerificationStatus
import com.example.data.Roadtrip
import com.example.data.TripStatus
import com.example.data.UiState
import com.example.data.computeTripCountdown
import com.example.data.formatFullDepartureDate
import com.example.data.formatKes
import com.example.ui.components.Base64PhotoAvatar
import com.example.ui.components.CallOffTripDialog
import com.example.ui.components.ConfirmationBanner
import com.example.ui.components.EditBookingNameDialog
import com.example.ui.components.HostPaymentSummaryCard
import com.example.ui.components.HostTrustBadge
import com.example.ui.components.PaymentInstructionsCard
import com.example.ui.components.PaymentStatusBadge
import com.example.ui.components.PillBadge
import com.example.ui.components.PostponeTripDialog
import com.example.ui.components.ReviewModalSheet
import com.example.ui.components.SeatStepper
import com.example.ui.components.TripCountdownBanner
import com.example.ui.components.TripReviewsSection
import com.example.ui.components.TripStatusNoticeBanner
import com.example.ui.viewmodel.MsafaraViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TripDetailScreen(
    tripId: String,
    viewModel: MsafaraViewModel,
    myBooking: Booking?,
    isProfileComplete: Boolean,
    defaultBookingName: String = "",
    onRequireSignIn: () -> Unit,
    onRequireProfile: () -> Unit,
    onBack: () -> Unit,
    onEditTrip: (Roadtrip) -> Unit,
    onHostClick: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tripState by remember(tripId) { viewModel.observeTrip(tripId) }
        .collectAsStateWithLifecycle()
    val reviewsState by remember(tripId) { viewModel.observeTripReviews(tripId) }
        .collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()

    var showBookSheet by remember { mutableStateOf(false) }
    var showEditNameDialog by remember { mutableStateOf(false) }
    var showReviewSheet by remember { mutableStateOf(false) }
    var showCancelBookingDialog by remember { mutableStateOf(false) }
    var showPostponeDialog by remember { mutableStateOf(false) }
    var showCancelTripDialog by remember { mutableStateOf(false) }
    var showCompleteTripDialog by remember { mutableStateOf(false) }
    var showDeleteTripDialog by remember { mutableStateOf(false) }

    when (val state = tripState) {
        is UiState.Loading -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        }

        is UiState.Error -> {
            Column(
                modifier = modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                OutlinedButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Back")
                }
                ErrorBannerCard(message = state.message)
            }
        }

        is UiState.Success -> {
            val trip = state.data
            if (trip == null) {
                Column(
                    modifier = modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("This roadtrip group is no longer available.", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = onBack) { Text("Back to Explore") }
                }
                return
            }

            val isHost = viewModel.isSignedIn && trip.hostId == viewModel.currentUserId
            val manifestFlow = remember(trip.id, isHost) {
                if (isHost) viewModel.observeHostTripBookings(trip.id) else null
            }
            val manifestState = manifestFlow?.collectAsStateWithLifecycle()?.value
            val hostProfileState by remember(trip.hostId) {
                viewModel.observePublicProfile(trip.hostId)
            }.collectAsStateWithLifecycle()
            val hostPublicProfile = (hostProfileState as? UiState.Success)?.data
            val reviewsList = (reviewsState as? UiState.Success)?.data ?: emptyList()
            val myReview = remember(reviewsList, viewModel.currentUserId) {
                if (viewModel.isSignedIn) reviewsList.firstOrNull { it.reviewerId == viewModel.currentUserId } else null
            }
            val countdown = remember(trip.departureDate, trip.durationDays, trip.tripStatus) {
                computeTripCountdown(trip.departureDate, trip.durationDays, trip.tripStatus)
            }
            val effectiveDefaultName = defaultBookingName.ifBlank { viewModel.currentUserName }
            val canWriteReview = viewModel.isSignedIn && !isHost && myBooking != null && countdown.isDone

            Box(modifier = modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 112.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(290.dp)
                    ) {
                        Image(
                            painter = painterResource(trip.coverTheme.drawableRes),
                            contentDescription = trip.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color.Black.copy(alpha = 0.42f),
                                            Color.Transparent,
                                            Color.Black.copy(alpha = 0.72f)
                                        )
                                    )
                                )
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .windowInsetsPadding(WindowInsets.statusBars)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onBack,
                                colors = IconButtonDefaults.iconButtonColors(
                                    containerColor = Color.Black.copy(alpha = 0.48f),
                                    contentColor = Color.White
                                ),
                                modifier = Modifier.testTag("detail_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = stringResource(R.string.cd_back)
                                )
                            }

                            IconButton(
                                onClick = {
                                    val shareText = buildString {
                                        append("${trip.title} (${trip.region})\n")
                                        append("Route: ${trip.origin} → ${trip.destination}\n")
                                        append("Departs: ${formatFullDepartureDate(trip.departureDate)} · ${trip.durationDays} day(s)\n")
                                        append("Vehicle: ${trip.vehicleType}\n")
                                        append("Price: ${formatKes(trip.priceKes)} / seat (${trip.seatsRemaining} left)")
                                    }
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        action = Intent.ACTION_SEND
                                        putExtra(Intent.EXTRA_TEXT, shareText)
                                        type = "text/plain"
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, "Share roadtrip"))
                                },
                                colors = IconButtonDefaults.iconButtonColors(
                                    containerColor = Color.Black.copy(alpha = 0.48f),
                                    contentColor = Color.White
                                ),
                                modifier = Modifier.testTag("detail_share_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = stringResource(R.string.cd_share_trip)
                                )
                            }
                        }

                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(horizontal = 18.dp, vertical = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PillBadge(
                                    text = trip.region,
                                    containerColor = MaterialTheme.colorScheme.secondary,
                                    contentColor = MaterialTheme.colorScheme.onSecondary
                                )
                                PillBadge(
                                    text = trip.style,
                                    containerColor = Color.White.copy(alpha = 0.22f),
                                    contentColor = Color.White
                                )
                                PillBadge(
                                    text = when (trip.tripStatus) {
                                        TripStatus.CANCELLED -> "Called Off"
                                        TripStatus.POSTPONED -> "Postponed"
                                        TripStatus.COMPLETED -> "Completed"
                                        TripStatus.FULL -> "Full"
                                        TripStatus.OPEN -> "${trip.seatsRemaining} left"
                                    },
                                    containerColor = when (trip.tripStatus) {
                                        TripStatus.CANCELLED -> MaterialTheme.colorScheme.errorContainer
                                        TripStatus.POSTPONED -> MaterialTheme.colorScheme.secondaryContainer
                                        TripStatus.COMPLETED -> MaterialTheme.colorScheme.tertiaryContainer
                                        TripStatus.FULL -> MaterialTheme.colorScheme.surfaceVariant
                                        TripStatus.OPEN -> MaterialTheme.colorScheme.primaryContainer
                                    },
                                    contentColor = when (trip.tripStatus) {
                                        TripStatus.CANCELLED -> MaterialTheme.colorScheme.onErrorContainer
                                        TripStatus.POSTPONED -> MaterialTheme.colorScheme.onSecondaryContainer
                                        TripStatus.COMPLETED -> MaterialTheme.colorScheme.onTertiaryContainer
                                        TripStatus.FULL -> MaterialTheme.colorScheme.onSurfaceVariant
                                        TripStatus.OPEN -> MaterialTheme.colorScheme.onPrimaryContainer
                                    }
                                )
                            }
                            Text(
                                text = trip.title,
                                style = MaterialTheme.typography.headlineLarge,
                                color = Color.White
                            )
                            Text(
                                text = "${trip.origin} → ${trip.destination}",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 760.dp)
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        TripStatusNoticeBanner(trip = trip)

                        if (trip.tripStatus != TripStatus.CANCELLED) {
                            TripCountdownBanner(countdown = countdown)
                        }

                        if (myBooking != null) {
                            ConfirmationBanner(
                                code = myBooking.confirmationCode,
                                seats = myBooking.seatsBooked,
                                pickupNote = myBooking.pickupNote,
                                travelerName = myBooking.travelerName,
                                onEditNameClick = { showEditNameDialog = true }
                            )
                            PaymentInstructionsCard(
                                booking = myBooking,
                                isSubmitting = isSubmitting,
                                onCopyText = { label, value ->
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    clipboard?.setPrimaryClip(ClipData.newPlainText(label, value))
                                    viewModel.showMessage("$label copied: $value")
                                },
                                onMessage = { msg -> viewModel.showMessage(msg) },
                                onSubmitRef = { phone, ref ->
                                    viewModel.submitPaymentReference(myBooking.id, phone, ref)
                                }
                            )
                        }

                        // Quick Specs Grid
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SpecTile(
                                icon = Icons.Rounded.CalendarToday,
                                label = "Departs",
                                value = formatFullDepartureDate(trip.departureDate),
                                modifier = Modifier.weight(1f)
                            )
                            SpecTile(
                                icon = Icons.Rounded.Schedule,
                                label = "Duration",
                                value = if (trip.durationDays == 1L) "1 day" else "${trip.durationDays} days",
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SpecTile(
                                icon = Icons.Rounded.DirectionsCar,
                                label = "Vehicle",
                                value = trip.vehicleType,
                                modifier = Modifier.weight(1f)
                            )
                            SpecTile(
                                icon = Icons.Rounded.EventSeat,
                                label = "Capacity",
                                value = "${trip.seatsBooked} / ${trip.totalSeats} booked",
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // Seat Progress Bar
                        val fillRatio = if (trip.totalSeats > 0L) {
                            (trip.seatsBooked.toFloat() / trip.totalSeats.toFloat()).coerceIn(0f, 1f)
                        } else 0f
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            LinearProgressIndicator(
                                progress = { fillRatio },
                                color = if (trip.seatsRemaining <= 2 && trip.tripStatus == TripStatus.OPEN) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(50))
                            )
                            Text(
                                text = when (trip.tripStatus) {
                                    TripStatus.CANCELLED -> "This trip was called off by the host."
                                    TripStatus.POSTPONED -> "This trip is postponed. Bookings are paused until resumed."
                                    TripStatus.COMPLETED -> "This roadtrip has ended."
                                    TripStatus.FULL -> "All ${trip.totalSeats} seats are filled."
                                    TripStatus.OPEN -> "${trip.seatsRemaining} of ${trip.totalSeats} seats available."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        // Route Card
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Route & Pickup",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                RouteStopRow(
                                    icon = Icons.Rounded.MyLocation,
                                    tint = MaterialTheme.colorScheme.primary,
                                    label = "Start",
                                    value = trip.origin
                                )
                                if (trip.pickupPoint.isNotBlank()) {
                                    RouteStopRow(
                                        icon = Icons.Rounded.Place,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        label = "Pickup Point",
                                        value = trip.pickupPoint
                                    )
                                }
                                RouteStopRow(
                                    icon = Icons.Rounded.Flag,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    label = "Destination",
                                    value = trip.destination
                                )
                            }
                        }

                        if (myBooking == null) {
                            HostPaymentSummaryCard(trip = trip)
                        }

                        // About & Itinerary
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Itinerary & Group Notes",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = trip.description,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        // Included chips
                        if (trip.included.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "What's Included",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    trip.included.forEach { item ->
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.CheckCircle,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    text = item,
                                                    style = MaterialTheme.typography.labelMedium
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Host Card (tappable to Host Profile page)
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .clickable(enabled = trip.hostId.isNotBlank()) {
                                    onHostClick(trip.hostId)
                                }
                                .testTag("trip_detail_host_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Base64PhotoAvatar(
                                        base64 = hostPublicProfile?.avatarBase64.orEmpty(),
                                        contentDescription = "${trip.hostName} photo",
                                        sizeDp = 50
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = hostPublicProfile?.displayName?.ifBlank { trip.hostName } ?: trip.hostName,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                        )
                                        Text(
                                            text = if (isHost) {
                                                "You are hosting this roadtrip"
                                            } else {
                                                "Trip Host${if (hostPublicProfile != null) " · ${hostPublicProfile.photoType}" else ""}"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = "View host page",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    HostTrustBadge(
                                        status = hostPublicProfile?.verificationStatus ?: HostVerificationStatus.NONE
                                    )
                                    Text(
                                        text = "View Host Page",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        // Verified Trip Reviews Section
                        TripReviewsSection(
                            reviews = reviewsList,
                            currentUserId = viewModel.currentUserId,
                            canWriteReview = canWriteReview,
                            tripIsDone = countdown.isDone,
                            myReview = myReview,
                            onWriteReviewClick = { showReviewSheet = true },
                            onDeleteMyReviewClick = { viewModel.deleteTripReview(trip.id) }
                        )

                        // Host Controls & Manifest
                        if (isHost) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text("Host Management", style = MaterialTheme.typography.titleMedium)

                                    if (trip.tripStatus in listOf(TripStatus.OPEN, TripStatus.FULL, TripStatus.POSTPONED)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = { onEditTrip(trip) },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                                    .testTag("edit_trip_button")
                                            ) {
                                                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(stringResource(R.string.action_edit_trip))
                                            }

                                            if (trip.seatsBooked == 0L) {
                                                OutlinedButton(
                                                    onClick = { showDeleteTripDialog = true },
                                                    colors = ButtonDefaults.outlinedButtonColors(
                                                        contentColor = MaterialTheme.colorScheme.error
                                                    ),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(48.dp)
                                                        .testTag("delete_trip_button")
                                                ) {
                                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text(stringResource(R.string.action_delete_trip))
                                                }
                                            }
                                        }

                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                                        // Dedicated Call Off or Postpone section
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("host_calloff_postpone_section")
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(12.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = "Call Off, Postpone, or Complete Trip",
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                                )
                                                Text(
                                                    text = "Need to move the date, pause, wrap up for reviews, or call off this convoy? Booked travelers are updated right away.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    OutlinedButton(
                                                        onClick = { showPostponeDialog = true },
                                                        enabled = !isSubmitting,
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .height(48.dp)
                                                            .testTag("postpone_trip_button")
                                                    ) {
                                                        Icon(Icons.Rounded.Update, contentDescription = null, modifier = Modifier.size(16.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text("Postpone")
                                                    }
                                                    OutlinedButton(
                                                        onClick = { showCancelTripDialog = true },
                                                        enabled = !isSubmitting,
                                                        colors = ButtonDefaults.outlinedButtonColors(
                                                            contentColor = MaterialTheme.colorScheme.error
                                                        ),
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .height(48.dp)
                                                            .testTag("cancel_trip_button")
                                                    ) {
                                                        Icon(Icons.Rounded.EventBusy, contentDescription = null, modifier = Modifier.size(16.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text("Call Off")
                                                    }
                                                }
                                                if (trip.tripStatus == TripStatus.POSTPONED) {
                                                    Button(
                                                        onClick = { viewModel.resumeTrip(trip) },
                                                        enabled = !isSubmitting,
                                                        shape = RoundedCornerShape(12.dp),
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(48.dp)
                                                            .testTag("resume_trip_button")
                                                    ) {
                                                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                                        Spacer(Modifier.width(6.dp))
                                                        Text("Resume Trip & Reopen Bookings")
                                                    }
                                                }
                                                TextButton(
                                                    onClick = { showCompleteTripDialog = true },
                                                    enabled = !isSubmitting,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(48.dp)
                                                        .testTag("complete_trip_button")
                                                ) {
                                                    Icon(Icons.Rounded.TaskAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("Mark Trip Completed (Unlock Reviews)")
                                                }
                                            }
                                        }
                                    }

                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    Text("Confirmed Travelers", style = MaterialTheme.typography.titleSmall)

                                    when (manifestState) {
                                        is UiState.Loading -> {
                                            CircularProgressIndicator(modifier = Modifier.size(24.dp))
                                        }

                                        is UiState.Error -> {
                                            Text(
                                                text = manifestState.message,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        }

                                        is UiState.Success -> {
                                            if (manifestState.data.isEmpty()) {
                                                Text(
                                                    text = "No seat bookings yet. Share this route to invite travelers.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            } else {
                                                manifestState.data.forEach { booking ->
                                                    val nextStatus = if (booking.paymentStatusEnum == PaymentStatus.PAID) {
                                                        PaymentStatus.PENDING
                                                    } else {
                                                        PaymentStatus.PAID
                                                    }
                                                    Surface(
                                                        shape = RoundedCornerShape(14.dp),
                                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                                        modifier = Modifier.fillMaxWidth()
                                                    ) {
                                                        Column(
                                                            modifier = Modifier.padding(12.dp),
                                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                                        ) {
                                                            Row(
                                                                modifier = Modifier.fillMaxWidth(),
                                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                                verticalAlignment = Alignment.CenterVertically
                                                            ) {
                                                                Column(modifier = Modifier.weight(1f)) {
                                                                    Text(
                                                                        text = booking.travelerName,
                                                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                                                                    )
                                                                    Text(
                                                                        text = "${booking.confirmationCode}${if (booking.pickupNote.isNotBlank()) " · ${booking.pickupNote}" else ""}",
                                                                        style = MaterialTheme.typography.bodySmall,
                                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                                    )
                                                                }
                                                                Spacer(Modifier.width(8.dp))
                                                                PillBadge(
                                                                    text = "${booking.seatsBooked} seat${if (booking.seatsBooked > 1L) "s" else ""}",
                                                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                                                )
                                                            }

                                                            val paymentDetail = buildString {
                                                                append(formatKes(booking.totalPriceKes))
                                                                if (booking.payerPhone.isNotBlank()) append(" · ${booking.payerPhone}")
                                                                if (booking.paymentRef.isNotBlank()) append(" · Ref: ${booking.paymentRef}")
                                                            }
                                                            Text(
                                                                text = paymentDetail,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                                            )

                                                            Row(
                                                                modifier = Modifier.fillMaxWidth(),
                                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                                verticalAlignment = Alignment.CenterVertically
                                                            ) {
                                                                PaymentStatusBadge(status = booking.paymentStatusEnum)
                                                                TextButton(
                                                                    onClick = {
                                                                        viewModel.updateBookingPaymentStatus(booking.id, nextStatus)
                                                                    },
                                                                    enabled = !isSubmitting,
                                                                    modifier = Modifier
                                                                        .height(48.dp)
                                                                        .testTag("toggle_paid_button_${booking.id}")
                                                                ) {
                                                                    Text(
                                                                        text = if (booking.paymentStatusEnum == PaymentStatus.PAID) {
                                                                            "Mark Pending"
                                                                        } else {
                                                                            "Mark Paid"
                                                                        },
                                                                        fontWeight = FontWeight.Bold
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        null -> Unit
                                    }
                                }
                            }
                        }
                    }
                }

                // Sticky bottom booking bar
                Surface(
                    tonalElevation = 8.dp,
                    shadowElevation = 8.dp,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = formatKes(trip.priceKes),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (myBooking != null) {
                                    "You booked ${myBooking.seatsBooked} seat(s)"
                                } else {
                                    "per seat · ${trip.seatsRemaining} available"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        when {
                            myBooking != null -> {
                                OutlinedButton(
                                    onClick = { showCancelBookingDialog = true },
                                    enabled = !isSubmitting,
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = MaterialTheme.colorScheme.error
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("detail_cancel_booking_button")
                                ) {
                                    Text(stringResource(R.string.action_cancel_booking))
                                }
                            }

                            trip.isBookable -> {
                                val ctaLabel = when {
                                    !viewModel.isSignedIn -> "Sign in to Book"
                                    !isProfileComplete -> "Add Photo to Book"
                                    else -> stringResource(R.string.action_book_seats)
                                }
                                Button(
                                    onClick = {
                                        when {
                                            !viewModel.isSignedIn -> onRequireSignIn()
                                            !isProfileComplete -> onRequireProfile()
                                            else -> showBookSheet = true
                                        }
                                    },
                                    enabled = !isSubmitting,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.secondary,
                                        contentColor = MaterialTheme.colorScheme.onSecondary
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    contentPadding = PaddingValues(horizontal = 24.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("detail_book_seats_button")
                                ) {
                                    Text(
                                        text = ctaLabel,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                            }

                            else -> {
                                Button(
                                    onClick = {},
                                    enabled = false,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text(
                                        when (trip.tripStatus) {
                                            TripStatus.CANCELLED -> "Called Off"
                                            TripStatus.POSTPONED -> "Postponed"
                                            TripStatus.COMPLETED -> "Completed"
                                            else -> "Sold Out"
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (showBookSheet) {
                BookingModalSheet(
                    trip = trip,
                    defaultBookingName = effectiveDefaultName,
                    isSubmitting = isSubmitting,
                    onDismiss = { showBookSheet = false },
                    onConfirm = { customName, seats, note, payerPhone ->
                        viewModel.bookSeats(trip.id, customName, seats, note, payerPhone) {
                            showBookSheet = false
                        }
                    }
                )
            }

            if (showEditNameDialog && myBooking != null) {
                EditBookingNameDialog(
                    currentName = myBooking.travelerName,
                    onDismiss = { showEditNameDialog = false },
                    onSave = { newName ->
                        showEditNameDialog = false
                        viewModel.updateBookingTravelerName(myBooking.id, newName)
                    }
                )
            }

            if (showReviewSheet) {
                ReviewModalSheet(
                    tripTitle = trip.title,
                    defaultReviewerName = myBooking?.travelerName?.ifBlank { effectiveDefaultName } ?: effectiveDefaultName,
                    existingReview = myReview,
                    isSubmitting = isSubmitting,
                    onDismiss = { showReviewSheet = false },
                    onSubmit = { reviewerName, rating, comment ->
                        viewModel.submitTripReview(
                            tripId = trip.id,
                            reviewerName = reviewerName,
                            rating = rating,
                            comment = comment,
                            isUpdate = myReview != null
                        ) {
                            showReviewSheet = false
                        }
                    }
                )
            }

            if (showCancelBookingDialog) {
                AlertDialog(
                    onDismissRequest = { showCancelBookingDialog = false },
                    title = { Text("Cancel your booking?") },
                    text = { Text("Your reserved seats on ${trip.title} will be released back to the group immediately.") },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                showCancelBookingDialog = false
                                viewModel.cancelBooking(trip.id)
                            }
                        ) { Text("Cancel Booking", color = MaterialTheme.colorScheme.error) }
                    },
                    dismissButton = {
                        TextButton(onClick = { showCancelBookingDialog = false }) { Text("Keep Seats") }
                    }
                )
            }

            if (showPostponeDialog) {
                PostponeTripDialog(
                    currentDateIso = trip.departureDate,
                    initialReason = trip.statusReason,
                    onDismiss = { showPostponeDialog = false },
                    onConfirm = { newDate, reason ->
                        showPostponeDialog = false
                        viewModel.postponeTrip(trip, newDate, reason)
                    }
                )
            }

            if (showCancelTripDialog) {
                CallOffTripDialog(
                    tripTitle = trip.title,
                    onDismiss = { showCancelTripDialog = false },
                    onConfirm = { reason ->
                        showCancelTripDialog = false
                        viewModel.cancelTrip(trip.id, reason)
                    }
                )
            }

            if (showCompleteTripDialog) {
                AlertDialog(
                    onDismissRequest = { showCompleteTripDialog = false },
                    title = { Text("Mark this trip completed?") },
                    text = { Text("Bookings will close and booked travelers will be invited to leave a star rating and review.") },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                showCompleteTripDialog = false
                                viewModel.completeTrip(trip)
                            }
                        ) { Text("Mark Completed", fontWeight = FontWeight.Bold) }
                    },
                    dismissButton = {
                        TextButton(onClick = { showCompleteTripDialog = false }) { Text("Not Yet") }
                    }
                )
            }

            if (showDeleteTripDialog) {
                AlertDialog(
                    onDismissRequest = { showDeleteTripDialog = false },
                    title = { Text("Delete roadtrip group?") },
                    text = { Text("No travelers have booked yet. This will permanently remove ${trip.title}.") },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                showDeleteTripDialog = false
                                viewModel.deleteTrip(trip.id) { onBack() }
                            }
                        ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                    },
                    dismissButton = {
                        TextButton(onClick = { showDeleteTripDialog = false }) { Text("Keep") }
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BookingModalSheet(
    trip: Roadtrip,
    defaultBookingName: String,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, Int, String, String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val maxBookable = trip.seatsRemaining.coerceIn(1, 12)
    var customName by remember { mutableStateOf(defaultBookingName) }
    var seats by remember { mutableIntStateOf(1) }
    var pickupNote by remember { mutableStateOf("") }
    var payerPhone by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Reserve Your Seats",
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = "${trip.title} · ${formatFullDepartureDate(trip.departureDate)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            OutlinedTextField(
                value = customName,
                onValueChange = { if (it.length <= 60) customName = it },
                label = { Text("Your custom name for this booking") },
                placeholder = { Text("Name shown on your pass & manifest") },
                supportingText = { Text("Displayed to the host and on your trip pass.") },
                leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("booking_custom_name_input")
            )

            SeatStepper(
                value = seats,
                minValue = 1,
                maxValue = maxBookable,
                onValueChange = { seats = it },
                label = "Number of seats"
            )

            OutlinedTextField(
                value = payerPhone,
                onValueChange = { if (it.length <= 24) payerPhone = it },
                label = { Text("Your mobile money phone number") },
                placeholder = { Text("e.g. 0712345678") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("booking_payer_phone_input")
            )

            OutlinedTextField(
                value = pickupNote,
                onValueChange = { if (it.length <= 200) pickupNote = it },
                label = { Text("Pickup note or gear (optional)") },
                placeholder = { Text("e.g. Joining at Westlands, 1 backpack") },
                maxLines = 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("booking_pickup_note_input")
            )

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "$seats × ${formatKes(trip.priceKes)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formatKes(trip.priceKes * seats.toLong()),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = buildString {
                            append("Pay to: ${trip.paymentMethod}")
                            if (trip.hasHostPaymentNumber) append(" · ${trip.paymentNumber}")
                            if (trip.paymentAccount.isNotBlank()) append(" (${trip.paymentAccount})")
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "After reserving, you'll get one-tap dialer and SMS prompts to pay on your phone. No PIN is ever requested here.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Button(
                onClick = { onConfirm(customName, seats, pickupNote, payerPhone) },
                enabled = !isSubmitting,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("confirm_booking_button")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = MaterialTheme.colorScheme.onSecondary,
                        strokeWidth = 2.5.dp
                    )
                } else {
                    Text(
                        text = stringResource(R.string.action_confirm_booking),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun SpecTile(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun RouteStopRow(
    icon: ImageVector,
    tint: Color,
    label: String,
    value: String
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
