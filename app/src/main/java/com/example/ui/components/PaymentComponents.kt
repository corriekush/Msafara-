package com.example.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.Booking
import com.example.data.PaymentMethod
import com.example.data.PaymentStatus
import com.example.data.Roadtrip
import com.example.data.formatKes
import java.util.Locale

@Composable
fun PaymentStatusBadge(
    status: PaymentStatus,
    modifier: Modifier = Modifier
) {
    val (bg, fg) = when (status) {
        PaymentStatus.PENDING -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        PaymentStatus.REFERENCE_SUBMITTED -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        PaymentStatus.PAID -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
    }
    PillBadge(
        text = status.label,
        containerColor = bg,
        contentColor = fg,
        modifier = modifier
    )
}

@Composable
fun HostPaymentSummaryCard(
    trip: Roadtrip,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.AccountBalanceWallet,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Payment Method",
                    style = MaterialTheme.typography.titleMedium
                )
            }

            if (trip.hasHostPaymentNumber) {
                Text(
                    text = "${trip.paymentMethod} · ${trip.paymentNumber}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (trip.paymentAccount.isNotBlank()) {
                    Text(
                        text = "Account / Name: ${trip.paymentAccount}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "After reserving your seat(s), you'll get one-tap dialer and SMS prompts to pay the host directly from your phone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    text = trip.paymentMethod,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Pay directly with the host upon meetup or after confirming your seat.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PaymentInstructionsCard(
    booking: Booking,
    isSubmitting: Boolean,
    onCopyText: (label: String, value: String) -> Unit,
    onMessage: (String) -> Unit,
    onSubmitRef: (payerPhone: String, paymentRef: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val method = booking.paymentMethodEnum
    val status = booking.paymentStatusEnum
    val hostNumber = booking.hostPaymentNumber.trim()
    val hasNumber = hostNumber.isNotEmpty()
    val digitsOnly = remember(hostNumber) { hostNumber.filter { it.isDigit() } }
    val isPhoneStyleMethod = method == PaymentMethod.MPESA_SEND_MONEY ||
        method == PaymentMethod.AIRTEL_MONEY ||
        method == PaymentMethod.CASH_ON_MEETUP
    val canCallOrSms = hasNumber && digitsOnly.length >= 9 && isPhoneStyleMethod

    var payerPhone by remember(booking.id, booking.payerPhone) { mutableStateOf(booking.payerPhone) }
    var paymentRef by remember(booking.id, booking.paymentRef) { mutableStateOf(booking.paymentRef) }
    var refError by remember { mutableStateOf<String?>(null) }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("payment_instructions_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Payments,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (status == PaymentStatus.PAID) "Payment Verified" else "Complete Payment",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
                PaymentStatusBadge(status = status)
            }

            // Key payment details box
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = method.label,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.secondary
                    )
                    if (hasNumber) {
                        Text(
                            text = hostNumber,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    } else {
                        Text(
                            text = "No payment number posted yet — coordinate with the host.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (booking.hostPaymentAccount.isNotBlank()) {
                        Text(
                            text = "Account / Name: ${booking.hostPaymentAccount}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "Amount due: ${formatKes(booking.totalPriceKes)} (${booking.seatsBooked} seat${if (booking.seatsBooked > 1L) "s" else ""})",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (status == PaymentStatus.PAID) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = "Payment verified",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Host confirmed your payment",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            val detail = buildString {
                                if (booking.paymentRef.isNotBlank()) append("Ref: ${booking.paymentRef}")
                                if (booking.payerPhone.isNotBlank()) {
                                    if (isNotEmpty()) append(" · ")
                                    append(booking.payerPhone)
                                }
                            }
                            if (detail.isNotEmpty()) {
                                Text(
                                    text = detail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }
                }
            } else {
                // Zero-permission phone handoff actions
                if (hasNumber || method.ussdCode != null) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (hasNumber) {
                            OutlinedButton(
                                onClick = { onCopyText("Payment number", hostNumber) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("copy_payment_number_button")
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Copy Number")
                            }
                        }

                        OutlinedButton(
                            onClick = { onCopyText("Amount", booking.totalPriceKes.toString()) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("copy_payment_amount_button")
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Copy Amount")
                        }

                        method.ussdCode?.let { ussd ->
                            Button(
                                onClick = {
                                    launchDialer(
                                        context = context,
                                        dialTarget = ussd,
                                        onError = {
                                            onCopyText("Dial code", ussd)
                                            onMessage("No dialer app found. Code $ussd copied.")
                                        }
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary,
                                    contentColor = MaterialTheme.colorScheme.onSecondary
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("open_ussd_dialer_button")
                            ) {
                                Icon(Icons.Rounded.Dialpad, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Dial $ussd")
                            }
                        }

                        if (canCallOrSms) {
                            OutlinedButton(
                                onClick = {
                                    launchDialer(
                                        context = context,
                                        dialTarget = hostNumber,
                                        onError = {
                                            onCopyText("Host number", hostNumber)
                                            onMessage("No dialer app found. Host number copied.")
                                        }
                                    )
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("call_host_button")
                            ) {
                                Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Call Host")
                            }

                            OutlinedButton(
                                onClick = {
                                    val smsBody = buildString {
                                        append("Hi! I booked ${booking.seatsBooked} seat(s) on ${booking.tripTitle} ")
                                        append("(${booking.confirmationCode}) for ${formatKes(booking.totalPriceKes)}.")
                                        val ref = paymentRef.trim().uppercase(Locale.US)
                                        if (ref.isNotEmpty()) append(" Payment ref: $ref.")
                                    }
                                    launchSms(
                                        context = context,
                                        phoneNumber = hostNumber,
                                        body = smsBody,
                                        onError = {
                                            onCopyText("Message", smsBody)
                                            onMessage("No SMS app found. Confirmation message copied.")
                                        }
                                    )
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("sms_host_button")
                            ) {
                                Icon(Icons.Rounded.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("SMS Host")
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Text(
                    text = if (status == PaymentStatus.REFERENCE_SUBMITTED) {
                        "Reference submitted — waiting for host verification. You can update it below if needed."
                    } else {
                        "Pay on your phone using the details above (never enter a PIN here), then submit your transaction reference code for the host to verify."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = payerPhone,
                    onValueChange = { if (it.length <= 24) payerPhone = it },
                    label = { Text("Your phone number (optional)") },
                    placeholder = { Text("e.g. 0712345678") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("payment_payer_phone_input")
                )

                OutlinedTextField(
                    value = paymentRef,
                    onValueChange = {
                        if (it.length <= 40) {
                            paymentRef = it.uppercase(Locale.US)
                            refError = null
                        }
                    },
                    label = { Text("Transaction reference code") },
                    placeholder = { Text("e.g. TK84XY92AB") },
                    singleLine = true,
                    isError = refError != null,
                    supportingText = refError?.let { err -> { Text(err) } },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("payment_ref_input")
                )

                Button(
                    onClick = {
                        val cleanRef = paymentRef.trim().uppercase(Locale.US)
                        if (cleanRef.length < 4) {
                            refError = "Enter at least 4 characters from your payment SMS."
                            return@Button
                        }
                        onSubmitRef(payerPhone.trim(), cleanRef)
                    },
                    enabled = !isSubmitting,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("submit_payment_ref_button")
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (status == PaymentStatus.REFERENCE_SUBMITTED) {
                                "Update Payment Reference"
                            } else {
                                "Submit Payment Reference"
                            },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }
    }
}

private fun launchDialer(
    context: Context,
    dialTarget: String,
    onError: () -> Unit
) {
    val encoded = Uri.encode(dialTarget)
    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$encoded"))
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        onError()
    }
}

private fun launchSms(
    context: Context,
    phoneNumber: String,
    body: String,
    onError: () -> Unit
) {
    val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(phoneNumber)}")).apply {
        putExtra("sms_body", body)
    }
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        onError()
    }
}
