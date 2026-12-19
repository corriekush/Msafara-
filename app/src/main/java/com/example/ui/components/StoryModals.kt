package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.Roadtrip
import com.example.data.Story
import com.example.data.StoryAuthorRole
import com.example.data.StoryComment
import com.example.data.StoryMediaType
import com.example.data.UiState
import com.example.data.formatClipDuration
import com.example.data.formatRelativeTimestamp
import com.example.ui.viewmodel.MomentsViewModel
import com.example.util.compressUriToBase64
import com.example.util.decodeBase64ToImageBitmap
import com.example.util.extractVideoThumbnailAndDuration
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateStoryModalSheet(
    currentUserId: String,
    defaultAuthorName: String,
    defaultAvatarBase64: String,
    isVerifiedHost: Boolean,
    availableTrips: List<Roadtrip>,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onPublish: (
        authorName: String,
        authorAvatarBase64: String,
        authorRole: StoryAuthorRole,
        hostId: String,
        hostName: String,
        linkedTripId: String,
        linkedTripTitle: String,
        mediaType: StoryMediaType,
        mediaBase64: String,
        videoUrl: String,
        durationSec: Int,
        caption: String,
        location: String,
        localVideoUri: Uri?
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var mediaType by remember { mutableStateOf(StoryMediaType.PHOTO) }
    var mediaBase64 by remember { mutableStateOf("") }
    var selectedVideoUri by remember { mutableStateOf<Uri?>(null) }
    var showVideoPreview by remember { mutableStateOf(false) }
    var durationSec by remember { mutableIntStateOf(0) }
    var videoUrl by remember { mutableStateOf("") }
    var showOptionalLink by remember { mutableStateOf(false) }
    var caption by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var selectedTrip by remember { mutableStateOf<Roadtrip?>(null) }
    var isProcessingMedia by remember { mutableStateOf(false) }
    var pickedFromDevice by remember { mutableStateOf(false) }
    var formError by remember { mutableStateOf<String?>(null) }

    val previewBitmap = remember(mediaBase64) { decodeBase64ToImageBitmap(mediaBase64) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isProcessingMedia = true
            formError = null
            val result = compressUriToBase64(
                context = context,
                uri = uri,
                maxDimension = 720,
                initialQuality = 72,
                maxBase64Chars = 220_000
            )
            isProcessingMedia = false
            result.onSuccess { encoded ->
                mediaBase64 = encoded
                pickedFromDevice = true
                if (mediaType == StoryMediaType.PHOTO) {
                    durationSec = 0
                    selectedVideoUri = null
                }
            }.onFailure { err ->
                formError = err.message ?: "Could not process selected photo."
            }
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isProcessingMedia = true
            formError = null
            val result = extractVideoThumbnailAndDuration(
                context = context,
                uri = uri,
                maxDimension = 640,
                initialQuality = 70,
                maxBase64Chars = 220_000
            )
            isProcessingMedia = false
            result.onSuccess { preview ->
                mediaType = StoryMediaType.CLIP
                mediaBase64 = preview.thumbnailBase64
                durationSec = preview.durationSec
                selectedVideoUri = uri
                pickedFromDevice = true
            }.onFailure { err ->
                formError = err.message ?: "Could not read video preview. You can pick a cover photo from your device instead."
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Share a Roadtrip Moment",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_story_sheet_button")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }

            // Media type selector
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                FilterChip(
                    selected = mediaType == StoryMediaType.PHOTO,
                    onClick = {
                        mediaType = StoryMediaType.PHOTO
                        durationSec = 0
                        selectedVideoUri = null
                        formError = null
                    },
                    label = { Text("Photo") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.AddPhotoAlternate,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("story_type_photo_chip")
                )
                FilterChip(
                    selected = mediaType == StoryMediaType.CLIP,
                    onClick = {
                        mediaType = StoryMediaType.CLIP
                        formError = null
                    },
                    label = { Text("Video Clip") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.VideoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("story_type_clip_chip")
                )
            }

            if (pickedFromDevice && mediaBase64.isNotBlank()) {
                PillBadge(
                    text = if (mediaType == StoryMediaType.CLIP) {
                        "Selected from device · ${formatClipDuration(durationSec.toLong())}"
                    } else {
                        "Photo selected from device"
                    },
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            // Preview box (tappable to play selected device video clip!)
            val canPreviewVideo = mediaType == StoryMediaType.CLIP && selectedVideoUri != null
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable(enabled = canPreviewVideo) { showVideoPreview = true }
                    .testTag("story_preview_box"),
                contentAlignment = Alignment.Center
            ) {
                if (isProcessingMedia) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp))
                        Text(
                            text = "Preparing preview…",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else if (previewBitmap != null) {
                    Image(
                        bitmap = previewBitmap,
                        contentDescription = "Selected preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (mediaType == StoryMediaType.CLIP) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.65f),
                            modifier = Modifier.size(56.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = if (canPreviewVideo) "Play selected video preview" else "Clip preview",
                                    tint = Color.White,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }
                        PillBadge(
                            text = formatClipDuration(durationSec.toLong()),
                            containerColor = Color.Black.copy(alpha = 0.68f),
                            contentColor = Color.White,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp)
                        )
                        if (canPreviewVideo) {
                            PillBadge(
                                text = "Tap to play preview",
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(10.dp)
                            )
                        }
                    }
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (mediaType == StoryMediaType.CLIP) {
                                Icons.Rounded.VideoLibrary
                            } else {
                                Icons.Rounded.AddPhotoAlternate
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = if (mediaType == StoryMediaType.CLIP) {
                                "Pick a video clip for its preview frame"
                            } else {
                                "Pick a photo from your roadtrip"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Picker buttons (zero-permission Android Media Picker from device)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (mediaType == StoryMediaType.CLIP) {
                    Button(
                        onClick = {
                            videoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        enabled = !isProcessingMedia && !isSubmitting,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("pick_story_video_button")
                    ) {
                        Icon(Icons.Rounded.VideoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Device Video")
                    }
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !isProcessingMedia && !isSubmitting,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("pick_story_cover_button")
                    ) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Cover Photo")
                    }
                } else {
                    Button(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !isProcessingMedia && !isSubmitting,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("pick_story_photo_button")
                    ) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (mediaBase64.isBlank()) "Choose Photo from Device" else "Change Photo from Device")
                    }
                }
            }

            if (mediaType == StoryMediaType.CLIP) {
                Text(
                    text = "Picked clips play in-app on your device. Add an optional https:// link so other travelers can watch the full video too.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(
                    onClick = { showOptionalLink = !showOptionalLink },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("toggle_optional_video_link")
                ) {
                    Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (showOptionalLink) "Hide external video link"
                        else "Add optional https:// link for full playback"
                    )
                }
                if (showOptionalLink) {
                    OutlinedTextField(
                        value = videoUrl,
                        onValueChange = {
                            videoUrl = it
                            formError = null
                        },
                        label = { Text("Shareable Video Link (optional)") },
                        placeholder = { Text("https://youtube.com/shorts/...") },
                        leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("story_video_url_input")
                    )
                }
            }

            OutlinedTextField(
                value = caption,
                onValueChange = {
                    if (it.length <= 600) caption = it
                    formError = null
                },
                label = { Text("Caption / Story (optional)") },
                placeholder = { Text("Tell fellow travelers about the view, road, or vibe…") },
                minLines = 2,
                maxLines = 4,
                supportingText = { Text("${caption.length}/600") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("story_caption_input")
            )

            OutlinedTextField(
                value = location,
                onValueChange = { if (it.length <= 80) location = it },
                label = { Text("Location (optional)") },
                placeholder = { Text("e.g. Maasai Mara, Hell's Gate, Diani") },
                leadingIcon = { Icon(Icons.Rounded.LocationOn, contentDescription = null) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("story_location_input")
            )

            // Tag a roadtrip & automatically link its Host Page
            if (availableTrips.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Link a Trip & Host Page (optional)",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedTrip == null,
                            onClick = { selectedTrip = null },
                            label = { Text("No trip") },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                        availableTrips.forEach { trip ->
                            FilterChip(
                                selected = selectedTrip?.id == trip.id,
                                onClick = { selectedTrip = trip },
                                label = {
                                    Text(
                                        text = trip.title,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.DirectionsCar,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("story_link_trip_${trip.id}")
                            )
                        }
                    }
                    selectedTrip?.let { trip ->
                        Text(
                            text = "Links directly to host page: ${trip.hostName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            formError?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = {
                    val trimmedCaption = caption.trim()
                    val finalCaption = trimmedCaption.ifBlank {
                        if (mediaType == StoryMediaType.CLIP) "Roadtrip clip" else "Roadtrip photo"
                    }
                    val trimmedUrl = videoUrl.trim()
                    when {
                        mediaBase64.isBlank() -> {
                            formError = if (mediaType == StoryMediaType.CLIP) {
                                "Please pick a video clip or cover photo first."
                            } else {
                                "Please choose a photo to post."
                            }
                        }
                        mediaType == StoryMediaType.CLIP && trimmedUrl.isNotEmpty() && !trimmedUrl.startsWith("https://") -> {
                            formError = "Video link must start with https://"
                        }
                        else -> {
                            val chosen = selectedTrip
                            val role = if (isVerifiedHost || chosen?.hostId == currentUserId) {
                                StoryAuthorRole.HOST
                            } else {
                                StoryAuthorRole.MEMBER
                            }
                            val targetHostId = chosen?.hostId?.ifBlank { "" }
                                ?: if (role == StoryAuthorRole.HOST) currentUserId else ""
                            val targetHostName = chosen?.hostName?.ifBlank { "" }
                                ?: if (role == StoryAuthorRole.HOST) defaultAuthorName else ""

                            onPublish(
                                defaultAuthorName.ifBlank { "Traveler" },
                                defaultAvatarBase64,
                                role,
                                targetHostId,
                                targetHostName,
                                chosen?.id.orEmpty(),
                                chosen?.title.orEmpty(),
                                mediaType,
                                mediaBase64,
                                if (mediaType == StoryMediaType.CLIP) trimmedUrl else "",
                                if (mediaType == StoryMediaType.CLIP) durationSec else 0,
                                finalCaption,
                                location.trim(),
                                if (mediaType == StoryMediaType.CLIP) selectedVideoUri else null
                            )
                        }
                    }
                },
                enabled = !isSubmitting && !isProcessingMedia,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("publish_story_button")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.onSecondary,
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = if (mediaType == StoryMediaType.CLIP) "Post Clip" else "Post Photo",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
            }
            Spacer(Modifier.height(8.dp))
        }
    }

    if (showVideoPreview) {
        selectedVideoUri?.let { uri ->
            VideoPlayerDialog(
                videoUri = uri,
                title = caption.trim().ifBlank { "Clip Preview" },
                onDismiss = { showVideoPreview = false }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommentsModalSheet(
    story: Story,
    momentsViewModel: MomentsViewModel,
    isSignedIn: Boolean,
    currentUserId: String,
    currentUserName: String,
    isSubmitting: Boolean,
    onRequireSignIn: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val commentsState by remember(story.id) { momentsViewModel.observeComments(story.id) }
        .collectAsStateWithLifecycle()
    var commentText by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .imePadding()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 18.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Comments (${story.commentsCount})",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close comments")
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(8.dp))

            when (val state = commentsState) {
                is UiState.Loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> {
                    Text(
                        text = state.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                }
                is UiState.Success -> {
                    if (state.data.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(120.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No comments yet. Start the conversation!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(state.data, key = { it.id }) { comment ->
                                CommentRow(
                                    comment = comment,
                                    canDelete = isSignedIn && (
                                        comment.authorId == currentUserId ||
                                            story.authorId == currentUserId
                                        ),
                                    onDelete = {
                                        momentsViewModel.deleteComment(story.id, comment.id)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(10.dp))

            if (isSignedIn) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = commentText,
                        onValueChange = { if (it.length <= 400) commentText = it },
                        placeholder = { Text("Add a comment…") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("comment_input")
                    )
                    IconButton(
                        onClick = {
                            val trimmed = commentText.trim()
                            if (trimmed.isNotEmpty()) {
                                momentsViewModel.addComment(
                                    storyId = story.id,
                                    authorName = currentUserName.ifBlank { "Traveler" },
                                    text = trimmed
                                ) {
                                    commentText = ""
                                }
                            }
                        },
                        enabled = commentText.isNotBlank() && !isSubmitting,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("comment_send_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Post comment",
                            tint = if (commentText.isNotBlank()) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Sign in to like & comment on clips.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(
                        onClick = {
                            onDismiss()
                            onRequireSignIn()
                        },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Sign In", fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun CommentRow(
    comment: StoryComment,
    canDelete: Boolean,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = comment.authorName.ifBlank { "Traveler" },
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = formatRelativeTimestamp(comment.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = comment.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            if (canDelete) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_comment_${comment.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete comment",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
