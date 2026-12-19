package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.Roadtrip
import com.example.data.Story
import com.example.data.StoryMediaType
import com.example.data.UiState
import com.example.ui.components.CommentsModalSheet
import com.example.ui.components.CreateStoryModalSheet
import com.example.ui.components.StoryCard
import com.example.ui.viewmodel.MomentsViewModel
import com.example.util.LocalClipStore
import kotlinx.coroutines.launch

private enum class MomentFilter(val label: String) {
    ALL("All"),
    CLIPS("Video Clips"),
    PHOTOS("Photos")
}

@Composable
fun MomentsScreen(
    momentsViewModel: MomentsViewModel,
    availableTrips: List<Roadtrip>,
    isSignedIn: Boolean,
    currentUserId: String,
    currentUserName: String,
    currentUserAvatarBase64: String,
    isVerifiedHost: Boolean,
    onHostClick: (String) -> Unit,
    onTripClick: (String) -> Unit,
    onRequireSignIn: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val storiesState by momentsViewModel.storiesState.collectAsStateWithLifecycle()
    val isSubmitting by momentsViewModel.isSubmitting.collectAsStateWithLifecycle()

    var selectedFilter by remember { mutableStateOf(MomentFilter.ALL) }
    var showCreateSheet by remember { mutableStateOf(false) }
    var activeCommentStoryId by remember { mutableStateOf<String?>(null) }
    var storyPendingDelete by remember { mutableStateOf<Story?>(null) }

    val allStories = (storiesState as? UiState.Success)?.data ?: emptyList()
    val activeCommentStory = activeCommentStoryId?.let { id ->
        allStories.firstOrNull { it.id == id }
    }

    val openComposer = {
        if (isSignedIn) {
            showCreateSheet = true
        } else {
            momentsViewModel.showMessage("Sign in to share your roadtrip clips & photos.")
            onRequireSignIn()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
            ) {
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Moments & Clips",
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Roadtrip stories, clips & direct host links",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MomentFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = selectedFilter == filter,
                            onClick = { selectedFilter = filter },
                            label = { Text(filter.label) },
                            leadingIcon = when (filter) {
                                MomentFilter.ALL -> null
                                MomentFilter.CLIPS -> {
                                    {
                                        Icon(
                                            imageVector = Icons.Rounded.VideoLibrary,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                MomentFilter.PHOTOS -> {
                                    {
                                        Icon(
                                            imageVector = Icons.Rounded.PhotoLibrary,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("moments_filter_${filter.name.lowercase()}")
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))

                when (val state = storiesState) {
                    is UiState.Loading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }
                    }

                    is UiState.Error -> {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp)
                        ) {
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }

                    is UiState.Success -> {
                        val filtered = remember(state.data, selectedFilter) {
                            when (selectedFilter) {
                                MomentFilter.ALL -> state.data
                                MomentFilter.CLIPS -> state.data.filter { it.mediaTypeEnum == StoryMediaType.CLIP }
                                MomentFilter.PHOTOS -> state.data.filter { it.mediaTypeEnum == StoryMediaType.PHOTO }
                            }
                        }

                        if (filtered.isEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 20.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VideoLibrary,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(44.dp)
                                    )
                                    Text(
                                        text = if (selectedFilter == MomentFilter.ALL) {
                                            "No roadtrip moments yet"
                                        } else {
                                            "No ${selectedFilter.label.lowercase()} shared yet"
                                        },
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = "Share clips and photos from your Kenya & East Africa trips, link the host page, and let travelers react.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Button(
                                        onClick = openComposer,
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.secondary,
                                            contentColor = MaterialTheme.colorScheme.onSecondary
                                        ),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("moments_empty_post_button")
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Post First Clip / Photo", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                items(filtered, key = { it.id }) { story ->
                                    val isLiked by remember(story.id, currentUserId) {
                                        momentsViewModel.observeIsLiked(story.id)
                                    }.collectAsStateWithLifecycle()

                                    StoryCard(
                                        story = story,
                                        isLiked = isLiked,
                                        isAuthor = isSignedIn && story.authorId == currentUserId,
                                        onLikeClick = {
                                            if (!isSignedIn) {
                                                momentsViewModel.showMessage("Sign in to like roadtrip moments.")
                                                onRequireSignIn()
                                            } else {
                                                momentsViewModel.toggleLike(story.id)
                                            }
                                        },
                                        onCommentClick = { activeCommentStoryId = story.id },
                                        onHostClick = onHostClick,
                                        onTripClick = onTripClick,
                                        onDeleteClick = { storyPendingDelete = story },
                                        onMessage = momentsViewModel::showMessage
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = openComposer,
            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
            text = { Text("Share") },
            containerColor = MaterialTheme.colorScheme.secondary,
            contentColor = MaterialTheme.colorScheme.onSecondary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(18.dp)
                .testTag("moments_share_fab")
        )
    }

    if (showCreateSheet) {
        CreateStoryModalSheet(
            currentUserId = currentUserId,
            defaultAuthorName = currentUserName,
            defaultAvatarBase64 = currentUserAvatarBase64,
            isVerifiedHost = isVerifiedHost,
            availableTrips = availableTrips,
            isSubmitting = isSubmitting,
            onDismiss = { showCreateSheet = false },
            onPublish = { authorName, avatar, role, hostId, hostName, tripId, tripTitle,
                          mediaType, mediaBase64, videoUrl, durationSec, caption, location, localVideoUri ->
                momentsViewModel.createStory(
                    authorName = authorName,
                    authorAvatarBase64 = avatar,
                    authorRole = role,
                    hostId = hostId,
                    hostName = hostName,
                    linkedTripId = tripId,
                    linkedTripTitle = tripTitle,
                    mediaType = mediaType,
                    mediaBase64 = mediaBase64,
                    videoUrl = videoUrl,
                    durationSec = durationSec,
                    caption = caption,
                    location = location
                ) { newStoryId ->
                    showCreateSheet = false
                    if (localVideoUri != null) {
                        scope.launch {
                            val saveResult = LocalClipStore.saveClipForStory(context, newStoryId, localVideoUri)
                            saveResult.onFailure { err ->
                                momentsViewModel.showMessage(
                                    err.message ?: "Clip preview posted, but the full video couldn't be saved on this device."
                                )
                            }
                        }
                    }
                }
            }
        )
    }

    activeCommentStory?.let { story ->
        CommentsModalSheet(
            story = story,
            momentsViewModel = momentsViewModel,
            isSignedIn = isSignedIn,
            currentUserId = currentUserId,
            currentUserName = currentUserName,
            isSubmitting = isSubmitting,
            onRequireSignIn = onRequireSignIn,
            onDismiss = { activeCommentStoryId = null }
        )
    }

    storyPendingDelete?.let { story ->
        AlertDialog(
            onDismissRequest = { storyPendingDelete = null },
            title = { Text("Delete this post?") },
            text = { Text("This moment and its likes/comments link will be removed from the feed.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        LocalClipStore.deleteLocalClip(context, story.id)
                        momentsViewModel.deleteStory(story.id)
                        storyPendingDelete = null
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { storyPendingDelete = null }) {
                    Text("Keep")
                }
            }
        )
    }
}
