package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Booking
import com.example.data.HostVerificationStatus
import com.example.data.MemberProfile
import com.example.data.Roadtrip
import com.example.data.TripStatus
import com.example.data.UiState
import com.example.data.computeTripCountdown
import com.example.data.formatDepartureDate
import com.example.data.formatKes
import com.example.ui.components.Base64PhotoAvatar
import com.example.ui.components.BookingPassCard
import com.example.ui.components.HostTrustBadge
import com.example.ui.components.PillBadge
import com.example.ui.components.TripCountdownBanner

@Composable
fun BookingsScreen(
    isSignedIn: Boolean,
    userName: String,
    userEmail: String,
    memberProfile: MemberProfile?,
    hostVerificationStatus: HostVerificationStatus,
    bookingsState: UiState<List<Booking>>,
    hostedTripsState: UiState<List<Roadtrip>>,
    onTripClick: (String) -> Unit,
    onExploreClick: () -> Unit,
    onPostTripClick: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenHostVerification: () -> Unit,
    onSignInClick: () -> Unit,
    onSignOutClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showSignOutDialog by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp, ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "title") {
                Text(
                    text = stringResource(R.string.nav_my_trips),
                    style = MaterialTheme.typography.headlineLarge
                )
            }

            item(key = "profile") {
                if (!isSignedIn) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(40.dp)
                            )
                            Text(
                                text = "You're browsing as a Viewer",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "Create a simple traveler account with your photo to book seats, or verify your ID to host roadtrips.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = onSignInClick,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary,
                                    contentColor = MaterialTheme.colorScheme.onSecondary
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("bookings_sign_in_button")
                            ) {
                                Text("Create Account / Sign In", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Base64PhotoAvatar(
                                    base64 = memberProfile?.profilePhotoBase64.orEmpty(),
                                    contentDescription = "Your profile photo",
                                    sizeDp = 52
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = memberProfile?.fullName?.ifBlank { userName } ?: userName.ifBlank { "Traveler" },
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (userEmail.isNotBlank()) {
                                        Text(
                                            text = userEmail,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    HostTrustBadge(status = hostVerificationStatus)
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onOpenProfile,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("open_member_profile_button")
                                ) {
                                    Text(if (memberProfile?.isComplete == true) "Edit Profile" else "Add Photo")
                                }
                                OutlinedButton(
                                    onClick = onOpenHostVerification,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("open_host_verification_button")
                                ) {
                                    Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Host ID")
                                }
                                OutlinedButton(
                                    onClick = { showSignOutDialog = true },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("sign_out_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                                        contentDescription = stringResource(R.string.action_sign_out),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "segmented_tabs") {
                val bookedCount = (bookingsState as? UiState.Success)?.data?.size ?: 0
                val hostedCount = (hostedTripsState as? UiState.Success)?.data?.size ?: 0
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        modifier = Modifier.testTag("tab_booked")
                    ) {
                        Text("${stringResource(R.string.tab_booked)} ($bookedCount)")
                    }
                    SegmentedButton(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        modifier = Modifier.testTag("tab_hosting")
                    ) {
                        Text("${stringResource(R.string.tab_hosting)} ($hostedCount)")
                    }
                }
            }

            if (selectedTab == 0) {
                when (bookingsState) {
                    is UiState.Loading -> item(key = "b_load") {
                        Box(Modifier.fillMaxWidth().padding(48.dp), Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }

                    is UiState.Error -> item(key = "b_err") {
                        ErrorBannerCard(message = bookingsState.message)
                    }

                    is UiState.Success -> {
                        if (bookingsState.data.isEmpty()) {
                            item(key = "b_empty") {
                                EmptyTabCard(
                                    icon = Icons.Rounded.ConfirmationNumber,
                                    title = "No booked roadtrips yet",
                                    subtitle = "Explore upcoming groups across Kenya, Tanzania, Uganda, and Rwanda to reserve your seat.",
                                    ctaLabel = "Explore Trips",
                                    onCtaClick = onExploreClick
                                )
                            }
                        } else {
                            val nextUpcoming = bookingsState.data.firstOrNull { booking ->
                                !computeTripCountdown(booking.tripDepartureDate).isDone
                            }
                            if (nextUpcoming != null) {
                                item(key = "next_trip_countdown") {
                                    TripCountdownBanner(
                                        countdown = computeTripCountdown(nextUpcoming.tripDepartureDate),
                                        modifier = Modifier.clickable { onTripClick(nextUpcoming.tripId) }
                                    )
                                }
                            }
                            items(bookingsState.data, key = { it.id }) { booking ->
                                BookingPassCard(
                                    booking = booking,
                                    onClick = { onTripClick(booking.tripId) }
                                )
                            }
                        }
                    }
                }
            } else {
                when (hostedTripsState) {
                    is UiState.Loading -> item(key = "h_load") {
                        Box(Modifier.fillMaxWidth().padding(48.dp), Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }

                    is UiState.Error -> item(key = "h_err") {
                        ErrorBannerCard(message = hostedTripsState.message)
                    }

                    is UiState.Success -> {
                        if (hostedTripsState.data.isEmpty()) {
                            item(key = "h_empty") {
                                EmptyTabCard(
                                    icon = Icons.Rounded.DirectionsCar,
                                    title = "You haven't hosted a convoy yet",
                                    subtitle = "Post a weekend run or 4x4 overland expedition and manage seats and passengers right here.",
                                    ctaLabel = "Host a Roadtrip",
                                    onCtaClick = onPostTripClick
                                )
                            }
                        } else {
                            items(hostedTripsState.data, key = { it.id }) { trip ->
                                HostedTripSummaryCard(
                                    trip = trip,
                                    onClick = { onTripClick(trip.id) }
                                )
                            }
                        }
                    }
                }
            }

            item(key = "bottom_spacer") {
                Spacer(Modifier.height(84.dp))
            }
        }
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            title = { Text("Sign out of Msafara?") },
            text = { Text("Your roadtrip groups and bookings stay safely saved to your Google account.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSignOutDialog = false
                        onSignOutClick()
                    }
                ) { Text("Sign Out") }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun HostedTripSummaryCard(
    trip: Roadtrip,
    onClick: () -> Unit
) {
    val fillRatio = if (trip.totalSeats > 0L) {
        (trip.seatsBooked.toFloat() / trip.totalSeats.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val statusColor = when (trip.tripStatus) {
        TripStatus.CANCELLED -> MaterialTheme.colorScheme.errorContainer
        TripStatus.POSTPONED -> MaterialTheme.colorScheme.secondaryContainer
        TripStatus.COMPLETED -> MaterialTheme.colorScheme.tertiaryContainer
        TripStatus.FULL -> MaterialTheme.colorScheme.secondaryContainer
        TripStatus.OPEN -> MaterialTheme.colorScheme.primaryContainer
    }
    val statusTextColor = when (trip.tripStatus) {
        TripStatus.CANCELLED -> MaterialTheme.colorScheme.onErrorContainer
        TripStatus.POSTPONED -> MaterialTheme.colorScheme.onSecondaryContainer
        TripStatus.COMPLETED -> MaterialTheme.colorScheme.onTertiaryContainer
        TripStatus.FULL -> MaterialTheme.colorScheme.onSecondaryContainer
        TripStatus.OPEN -> MaterialTheme.colorScheme.onPrimaryContainer
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("hosted_trip_card_${trip.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = trip.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                PillBadge(
                    text = trip.tripStatus.label,
                    containerColor = statusColor,
                    contentColor = statusTextColor
                )
            }
            Text(
                text = "${trip.origin} → ${trip.destination} · ${formatDepartureDate(trip.departureDate)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LinearProgressIndicator(
                progress = { fillRatio },
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50))
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${trip.seatsBooked} / ${trip.totalSeats} seats booked",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Est. ${formatKes(trip.seatsBooked * trip.priceKes)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}

@Composable
private fun EmptyTabCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    ctaLabel: String,
    onCtaClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(38.dp)
            )
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            OutlinedButton(onClick = onCtaClick) {
                Text(ctaLabel)
            }
        }
    }
}
