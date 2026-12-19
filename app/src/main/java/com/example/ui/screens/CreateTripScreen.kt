package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CoverTheme
import com.example.data.INCLUDED_OPTIONS
import com.example.data.PaymentMethod
import com.example.data.Roadtrip
import com.example.data.RouteTemplate
import com.example.data.TripRegion
import com.example.data.TripStyle
import com.example.data.VEHICLE_OPTIONS
import com.example.data.formatFullDepartureDate
import com.example.ui.components.SeatStepper
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CreateTripScreen(
    editingTrip: Roadtrip?,
    template: RouteTemplate?,
    isHostVerified: Boolean,
    isSubmitting: Boolean,
    onOpenHostVerification: () -> Unit,
    onPublish: (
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
    ) -> Unit,
    onCancelEdit: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val formKey = editingTrip?.id ?: template?.id ?: "new"
    val defaultDate = remember {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        cal.add(Calendar.DAY_OF_YEAR, 14)
        formatUtcIso(cal.timeInMillis)
    }

    var title by remember(formKey) {
        mutableStateOf(editingTrip?.title ?: template?.title ?: "")
    }
    var selectedRegion by remember(formKey) {
        mutableStateOf(editingTrip?.region ?: template?.region?.label ?: TripRegion.KENYA.label)
    }
    var selectedStyle by remember(formKey) {
        mutableStateOf(editingTrip?.style ?: template?.style?.label ?: TripStyle.WEEKEND.label)
    }
    var origin by remember(formKey) {
        mutableStateOf(editingTrip?.origin ?: template?.origin ?: "Nairobi")
    }
    var destination by remember(formKey) {
        mutableStateOf(editingTrip?.destination ?: template?.destination ?: "")
    }
    var pickupPoint by remember(formKey) {
        mutableStateOf(editingTrip?.pickupPoint ?: template?.pickupPoint ?: "")
    }
    var departureDate by remember(formKey) {
        mutableStateOf(editingTrip?.departureDate ?: defaultDate)
    }
    var durationDays by remember(formKey) {
        mutableIntStateOf(editingTrip?.durationDays?.toInt() ?: template?.durationDays ?: 2)
    }
    var vehicleType by remember(formKey) {
        mutableStateOf(editingTrip?.vehicleType ?: template?.vehicleType ?: VEHICLE_OPTIONS.first())
    }
    val minSeatsAllowed = editingTrip?.seatsBooked?.toInt()?.coerceAtLeast(2) ?: 2
    var totalSeats by remember(formKey) {
        mutableIntStateOf(
            (editingTrip?.totalSeats?.toInt() ?: template?.totalSeats ?: 6).coerceAtLeast(minSeatsAllowed)
        )
    }
    var priceKesText by remember(formKey) {
        mutableStateOf((editingTrip?.priceKes ?: template?.priceKes?.toLong() ?: 8500L).toString())
    }
    var coverKey by remember(formKey) {
        mutableStateOf(editingTrip?.coverKey ?: template?.cover?.key ?: CoverTheme.RIFT_VALLEY.key)
    }
    var description by remember(formKey) {
        mutableStateOf(editingTrip?.description ?: template?.description ?: "")
    }
    val includedSelection = remember(formKey) {
        mutableStateListOf<String>().apply {
            addAll(editingTrip?.included ?: template?.included ?: listOf("Fuel", "Guide"))
        }
    }
    var paymentMethod by remember(formKey) {
        mutableStateOf(editingTrip?.paymentMethod ?: PaymentMethod.MPESA_SEND_MONEY.label)
    }
    var paymentNumber by remember(formKey) {
        mutableStateOf(editingTrip?.paymentNumber ?: "")
    }
    var paymentAccount by remember(formKey) {
        mutableStateOf(editingTrip?.paymentAccount ?: "")
    }
    var validationError by remember(formKey) { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .padding(bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (editingTrip != null) "Edit Roadtrip" else "Host a Roadtrip Group",
                        style = MaterialTheme.typography.headlineLarge
                    )
                    Text(
                        text = if (editingTrip != null) {
                            "Update route details or pricing for your group."
                        } else {
                            "Publish your itinerary so travelers across East Africa can reserve seats."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (onCancelEdit != null) {
                    TextButton(onClick = onCancelEdit) { Text("Cancel") }
                }
            }

            if (editingTrip == null && !isHostVerified) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Host Identity Verification Required",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "To help new travelers trust who is leading the group, submit your ID front & back, passport photo, and emergency contact before publishing a roadtrip.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Button(
                            onClick = onOpenHostVerification,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("create_verify_host_button")
                        ) {
                            Text("Verify My Host Identity", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Cover photography selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Cover Scene", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CoverTheme.entries.forEach { theme ->
                        val selected = coverKey == theme.key
                        Box(
                            modifier = Modifier
                                .width(136.dp)
                                .height(88.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(
                                    width = if (selected) 3.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { coverKey = theme.key }
                                .testTag("cover_option_${theme.key}")
                        ) {
                            Image(
                                painter = painterResource(theme.drawableRes),
                                contentDescription = theme.label,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))
                                        )
                                    )
                            )
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Selected",
                                    tint = MaterialTheme.colorScheme.secondaryContainer,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                        .size(20.dp)
                                )
                            }
                            Text(
                                text = theme.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(8.dp)
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= 80) title = it },
                label = { Text("Roadtrip group title") },
                placeholder = { Text("e.g. Naivasha & Hell's Gate Weekend") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_title_input")
            )

            // Region selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Region", style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TripRegion.entries.forEach { region ->
                        FilterChip(
                            selected = selectedRegion == region.label,
                            onClick = { selectedRegion = region.label },
                            label = { Text(region.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }
            }

            // Style selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Trip Style", style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TripStyle.entries.forEach { style ->
                        FilterChip(
                            selected = selectedStyle == style.label,
                            onClick = { selectedStyle = style.label },
                            label = { Text(style.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = origin,
                    onValueChange = { if (it.length <= 60) origin = it },
                    label = { Text("From") },
                    placeholder = { Text("Nairobi") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("create_origin_input")
                )
                OutlinedTextField(
                    value = destination,
                    onValueChange = { if (it.length <= 60) destination = it },
                    label = { Text("To") },
                    placeholder = { Text("Maasai Mara") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("create_destination_input")
                )
            }

            OutlinedTextField(
                value = pickupPoint,
                onValueChange = { if (it.length <= 100) pickupPoint = it },
                label = { Text("Pickup / meeting point (optional)") },
                placeholder = { Text("e.g. Westlands Sarit Centre, 6:00 AM") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // Departure Date Picker button
            OutlinedButton(
                onClick = { showDatePicker = true },
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("create_date_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.CalendarToday,
                    contentDescription = stringResource(R.string.cd_pick_date),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Departure: ${formatFullDepartureDate(departureDate)}",
                    style = MaterialTheme.typography.titleSmall
                )
            }

            // Duration & Seats card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SeatStepper(
                        value = durationDays,
                        minValue = 1,
                        maxValue = 30,
                        onValueChange = { durationDays = it },
                        label = "Duration (days)"
                    )
                    SeatStepper(
                        value = totalSeats,
                        minValue = minSeatsAllowed,
                        maxValue = 50,
                        onValueChange = { totalSeats = it },
                        label = "Total seats"
                    )
                }
            }

            // Vehicle selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Vehicle / Convoy Format", style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VEHICLE_OPTIONS.forEach { option ->
                        FilterChip(
                            selected = vehicleType == option,
                            onClick = { vehicleType = option },
                            label = { Text(option) }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = priceKesText,
                onValueChange = { input ->
                    if (input.length <= 7 && input.all { it.isDigit() }) {
                        priceKesText = input
                    }
                },
                label = { Text("Price per seat (KES)") },
                placeholder = { Text("8500") },
                prefix = { Text("KES ") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_price_input")
            )

            OutlinedTextField(
                value = description,
                onValueChange = { if (it.length <= 1500) description = it },
                label = { Text("Itinerary & group notes") },
                placeholder = { Text("Share planned stops, pacing, camping or lodge info, and what to pack.") },
                minLines = 3,
                maxLines = 6,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_description_input")
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Included in Seat Price", style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    INCLUDED_OPTIONS.forEach { item ->
                        val selected = item in includedSelection
                        FilterChip(
                            selected = selected,
                            onClick = {
                                if (selected) {
                                    includedSelection.remove(item)
                                } else if (includedSelection.size < 10) {
                                    includedSelection.add(item)
                                }
                            },
                            label = { Text(item) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        )
                    }
                }
            }

            // Host Payment Details
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "How Travelers Pay You",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Travelers will see this number and get quick prompts to pay on their phone after reserving seats.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PaymentMethod.entries.forEach { method ->
                            FilterChip(
                                selected = paymentMethod == method.label,
                                onClick = { paymentMethod = method.label },
                                label = { Text(method.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.testTag(
                                    "payment_method_chip_${method.name.lowercase()}"
                                )
                            )
                        }
                    }
                    val selectedMethodEnum = PaymentMethod.fromRaw(paymentMethod)
                    OutlinedTextField(
                        value = paymentNumber,
                        onValueChange = { if (it.length <= 24) paymentNumber = it },
                        label = { Text(selectedMethodEnum.numberHint) },
                        placeholder = {
                            Text(
                                when (selectedMethodEnum) {
                                    PaymentMethod.MPESA_TILL -> "e.g. 5432109"
                                    PaymentMethod.MPESA_PAYBILL -> "e.g. 400200"
                                    else -> "e.g. 0712345678"
                                }
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("create_payment_number_input")
                    )
                    OutlinedTextField(
                        value = paymentAccount,
                        onValueChange = { if (it.length <= 60) paymentAccount = it },
                        label = {
                            Text(
                                if (selectedMethodEnum == PaymentMethod.MPESA_PAYBILL) {
                                    "Account number / reference (optional)"
                                } else {
                                    "Registered recipient name (optional)"
                                }
                            )
                        },
                        placeholder = {
                            Text(
                                if (selectedMethodEnum == PaymentMethod.MPESA_PAYBILL) {
                                    "e.g. MARA2027"
                                } else {
                                    "e.g. John Mwangi"
                                }
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("create_payment_account_input")
                    )
                }
            }

            if (validationError != null) {
                ErrorBannerCard(message = validationError.orEmpty())
            }

            Button(
                onClick = {
                    val priceVal = priceKesText.toIntOrNull()
                    val methodEnum = PaymentMethod.fromRaw(paymentMethod)
                    when {
                        title.trim().length < 3 -> validationError = "Enter a trip title (at least 3 characters)."
                        origin.trim().length < 2 -> validationError = "Enter a starting city or town."
                        destination.trim().length < 2 -> validationError = "Enter a destination."
                        priceVal == null || priceVal !in 0..1_000_000 -> validationError = "Enter a valid price per seat in KES."
                        description.trim().length < 10 -> validationError = "Add a short itinerary description (at least 10 characters)."
                        methodEnum != PaymentMethod.CASH_ON_MEETUP && paymentNumber.trim().length < 4 ->
                            validationError = "Enter your payment number for ${methodEnum.label}."
                        else -> {
                            validationError = null
                            onPublish(
                                title,
                                selectedRegion,
                                selectedStyle,
                                origin,
                                destination,
                                pickupPoint,
                                departureDate,
                                durationDays,
                                vehicleType,
                                totalSeats,
                                priceVal,
                                coverKey,
                                description,
                                includedSelection.toList(),
                                paymentMethod,
                                paymentNumber,
                                paymentAccount
                            )
                        }
                    }
                },
                enabled = !isSubmitting && (editingTrip != null || isHostVerified),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("publish_trip_button")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = MaterialTheme.colorScheme.onSecondary,
                        strokeWidth = 2.5.dp
                    )
                } else {
                    Text(
                        text = if (editingTrip != null) {
                            stringResource(R.string.action_save_changes)
                        } else {
                            stringResource(R.string.action_publish_trip)
                        },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            departureDate = formatUtcIso(millis)
                        }
                        showDatePicker = false
                    }
                ) { Text("Select") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

private fun formatUtcIso(millis: Long): String {
    val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    formatter.timeZone = TimeZone.getTimeZone("UTC")
    return formatter.format(Date(millis))
}
