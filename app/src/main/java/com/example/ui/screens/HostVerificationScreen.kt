package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.HostVerification
import com.example.data.HostVerificationStatus
import com.example.data.IdDocumentType
import com.example.ui.components.HostTrustBadge
import com.example.ui.components.PhotoUploadTile
import com.example.util.compressUriToBase64
import kotlinx.coroutines.launch
import java.util.Locale

private enum class VerificationPhotoSlot { ID_FRONT, ID_BACK, PASSPORT }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HostVerificationScreen(
    defaultName: String,
    defaultPhone: String,
    existingVerification: HostVerification?,
    isSubmitting: Boolean,
    onBack: () -> Unit,
    onSubmit: (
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
        consentAccepted: Boolean
    ) -> Unit,
    onDeleteVerification: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val formKey = existingVerification?.id?.ifBlank { "new" } ?: "new"

    var legalName by remember(formKey, defaultName) {
        mutableStateOf(existingVerification?.legalName?.ifBlank { defaultName } ?: defaultName)
    }
    var idType by remember(formKey) {
        mutableStateOf(existingVerification?.idTypeEnum ?: IdDocumentType.NATIONAL_ID)
    }
    var idNumber by remember(formKey) {
        mutableStateOf(existingVerification?.idNumber.orEmpty())
    }
    var phone by remember(formKey, defaultPhone) {
        mutableStateOf(existingVerification?.phone?.ifBlank { defaultPhone } ?: defaultPhone)
    }
    var emergencyContactName by remember(formKey) {
        mutableStateOf(existingVerification?.emergencyContactName.orEmpty())
    }
    var emergencyContactPhone by remember(formKey) {
        mutableStateOf(existingVerification?.emergencyContactPhone.orEmpty())
    }
    var vehiclePlate by remember(formKey) {
        mutableStateOf(existingVerification?.vehiclePlate.orEmpty())
    }
    var idFrontBase64 by remember(formKey) {
        mutableStateOf(existingVerification?.idFrontBase64.orEmpty())
    }
    var idBackBase64 by remember(formKey) {
        mutableStateOf(existingVerification?.idBackBase64.orEmpty())
    }
    var passportPhotoBase64 by remember(formKey) {
        mutableStateOf(existingVerification?.passportPhotoBase64.orEmpty())
    }
    var consentAccepted by remember(formKey) {
        mutableStateOf(existingVerification?.consentAccepted ?: false)
    }
    var processingSlot by remember { mutableStateOf<VerificationPhotoSlot?>(null) }
    var activePickSlot by remember { mutableStateOf<VerificationPhotoSlot?>(null) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val slot = activePickSlot
        if (uri != null && slot != null) {
            scope.launch {
                processingSlot = slot
                validationError = null
                val (maxDim, maxChars) = when (slot) {
                    VerificationPhotoSlot.PASSPORT -> 420 to 150_000
                    VerificationPhotoSlot.ID_FRONT, VerificationPhotoSlot.ID_BACK -> 640 to 200_000
                }
                val result = compressUriToBase64(
                    context = context,
                    uri = uri,
                    maxDimension = maxDim,
                    initialQuality = 66,
                    maxBase64Chars = maxChars
                )
                processingSlot = null
                result.onSuccess { encoded ->
                    when (slot) {
                        VerificationPhotoSlot.ID_FRONT -> idFrontBase64 = encoded
                        VerificationPhotoSlot.ID_BACK -> idBackBase64 = encoded
                        VerificationPhotoSlot.PASSPORT -> passportPhotoBase64 = encoded
                    }
                }.onFailure { err ->
                    validationError = err.message ?: "Could not process selected photo."
                }
            }
        }
    }

    fun launchSlotPicker(slot: VerificationPhotoSlot) {
        activePickSlot = slot
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("verification_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back)
                    )
                }
                Spacer(Modifier.width(4.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Host Identity Verification",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Build trust with travelers before hosting roadtrip groups.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (existingVerification != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Current Status",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(4.dp))
                            HostTrustBadge(status = existingVerification.verificationStatus)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = if (existingVerification.verificationStatus == HostVerificationStatus.VERIFIED) {
                                    "Your identity has been verified for hosting."
                                } else {
                                    "Your documents are saved privately and marked Pending Review. You can publish trips now while awaiting community verification."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Privacy & non-government notice
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PrivacyTip,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "Community Host Check (not a government service): your ID front, ID back, ID number, and emergency contact are stored strictly privately and are NEVER shown to other travelers or viewers. Only your display name, portrait photo, and verification badge appear publicly. You may delete your submitted documents anytime.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            OutlinedTextField(
                value = legalName,
                onValueChange = { if (it.length <= 80) legalName = it },
                label = { Text("Full legal name (as on ID)") },
                placeholder = { Text("e.g. Alice Wanjiku Mwangi") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("verify_legal_name_input")
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("ID Document Type", style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IdDocumentType.entries.forEach { option ->
                        FilterChip(
                            selected = idType == option,
                            onClick = { idType = option },
                            label = { Text(option.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("id_type_chip_${option.name.lowercase()}")
                        )
                    }
                }
            }

            OutlinedTextField(
                value = idNumber,
                onValueChange = { if (it.length <= 30) idNumber = it.uppercase(Locale.US) },
                label = { Text("${idType.label} number") },
                placeholder = { Text("e.g. 31245678") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("verify_id_number_input")
            )

            OutlinedTextField(
                value = phone,
                onValueChange = { if (it.length <= 24) phone = it },
                label = { Text("Host phone number") },
                placeholder = { Text("e.g. 0712345678") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("verify_phone_input")
            )

            OutlinedTextField(
                value = vehiclePlate,
                onValueChange = { if (it.length <= 20) vehiclePlate = it.uppercase(Locale.US) },
                label = { Text("Vehicle registration plate (optional)") },
                placeholder = { Text("e.g. KDA 123B") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("verify_vehicle_plate_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = emergencyContactName,
                    onValueChange = { if (it.length <= 60) emergencyContactName = it },
                    label = { Text("Emergency contact") },
                    placeholder = { Text("Full name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("verify_emergency_name_input")
                )
                OutlinedTextField(
                    value = emergencyContactPhone,
                    onValueChange = { if (it.length <= 24) emergencyContactPhone = it },
                    label = { Text("Contact phone") },
                    placeholder = { Text("0700...") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("verify_emergency_phone_input")
                )
            }

            Text(
                text = "Verification Photos (Private)",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )

            PhotoUploadTile(
                title = "ID Front Photo",
                subtitle = "Clear, well-lit photo of the front of your ${idType.label}.",
                base64 = idFrontBase64,
                isProcessing = processingSlot == VerificationPhotoSlot.ID_FRONT,
                onPickPhoto = { launchSlotPicker(VerificationPhotoSlot.ID_FRONT) },
                testTag = "verify_id_front_upload"
            )

            PhotoUploadTile(
                title = "ID Back Photo",
                subtitle = "Clear photo of the back of your ${idType.label}.",
                base64 = idBackBase64,
                isProcessing = processingSlot == VerificationPhotoSlot.ID_BACK,
                onPickPhoto = { launchSlotPicker(VerificationPhotoSlot.ID_BACK) },
                testTag = "verify_id_back_upload"
            )

            PhotoUploadTile(
                title = "Passport / Headshot Picture",
                subtitle = "Clear front-facing portrait matching the ID holder.",
                base64 = passportPhotoBase64,
                isProcessing = processingSlot == VerificationPhotoSlot.PASSPORT,
                onPickPhoto = { launchSlotPicker(VerificationPhotoSlot.PASSPORT) },
                testTag = "verify_passport_upload"
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = consentAccepted,
                    onCheckedChange = { consentAccepted = it },
                    modifier = Modifier.testTag("verify_consent_checkbox")
                )
                Text(
                    text = "I confirm these documents are accurate and consent to Msafara storing them privately for host trust review.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
            }

            if (validationError != null) {
                ErrorBannerCard(message = validationError.orEmpty())
            }

            Button(
                onClick = {
                    when {
                        legalName.trim().length < 3 -> validationError = "Enter your full legal name as shown on your ID."
                        idNumber.trim().length < 4 -> validationError = "Enter a valid ID or passport number."
                        phone.trim().length < 6 -> validationError = "Enter a valid host phone number."
                        emergencyContactName.trim().length < 2 -> validationError = "Enter an emergency contact name."
                        emergencyContactPhone.trim().length < 6 -> validationError = "Enter an emergency contact phone number."
                        idFrontBase64.length < 64 -> validationError = "Upload the front photo of your ID."
                        idBackBase64.length < 64 -> validationError = "Upload the back photo of your ID."
                        passportPhotoBase64.length < 64 -> validationError = "Upload a clear passport/headshot picture."
                        !consentAccepted -> validationError = "Accept the privacy consent checkbox to submit."
                        else -> {
                            validationError = null
                            onSubmit(
                                legalName,
                                idType,
                                idNumber,
                                phone,
                                emergencyContactName,
                                emergencyContactPhone,
                                vehiclePlate,
                                idFrontBase64,
                                idBackBase64,
                                passportPhotoBase64,
                                consentAccepted
                            )
                        }
                    }
                },
                enabled = !isSubmitting && processingSlot == null,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("submit_host_verification_button")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = MaterialTheme.colorScheme.onSecondary,
                        strokeWidth = 2.5.dp
                    )
                } else {
                    Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (existingVerification == null) "Submit Host Verification" else "Update Verification Docs",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }

            if (existingVerification != null) {
                OutlinedButton(
                    onClick = { showDeleteDialog = true },
                    enabled = !isSubmitting,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("delete_host_verification_button")
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Withdraw & Delete Submitted Docs")
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete verification documents?") },
            text = { Text("Your submitted ID photos and passport picture will be permanently deleted from Msafara, and your host verification status will reset.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        onDeleteVerification()
                    }
                ) { Text("Delete Docs", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Keep") }
            }
        )
    }
}
