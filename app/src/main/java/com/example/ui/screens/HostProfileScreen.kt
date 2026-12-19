package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.HostVerificationStatus
import com.example.data.Story
import com.example.data.UiState
import com.example.ui.components.Base64PhotoAvatar
import com.example.ui.components.CommentsModalSheet
import com.example.ui.components.HostTrustBadge
import com.example.ui.components.StoryCard
import com.example.ui.components.TripCard
import com.example.ui.viewmodel.MomentsViewModel
import com.example.ui.viewmodel.MsafaraViewModel
import com.example.util.LocalClipStore

@Composable
fun HostProfileScreen(
    hostId: String,
    msafaraViewModel: MsafaraViewModel,
    momentsViewModel: MomentsViewModel,
    bookedTripIds: Set<String>,
    onBack: () -> Unit,
    onTripClick: (String) -> Unit,
    onRequireSignIn: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val hostProfileState by remember(hostId) {
        msafaraViewModel.observePublicProfile(hostId)
    }.collectAsStateWithLifecycle()
    val hostTripsState by remember(hostId) {
        momentsViewModel.observePublicHostTrips(hostId)
    }.collectAsStateWithLifecycle()
    val hostStoriesState by remember(hostId) {
        momentsViewModel.observeHostStories(hostId)
    }.collectAsStateWithLifecycle()
    val isSubmitting by momentsViewModel.isSubmitting.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var activeCommentStoryId by remember { mutableStateOf<String?>(null) }
    var storyPendingDelete by remember { mutableStateOf<Story?>(null) }

    val publicProfile = (hostProfileState as? UiState.Success)?.data
    val hostTrips = (hostTripsState as? UiState.Success)?.data ?: emptyList()
    val hostStories = (hostStoriesState as? UiState.Success)?.data ?: emptyList()
    val totalLikes = remember(hostStories) { hostStories.sumOf { it.likesCount } }

    val resolvedHostName = publicProfile?.displayName?.takeIf { it.isNotBlank() }
        ?: hostTrips.firstOrNull()?.hostName?.takeIf { it.isNotBlank() }
        ?: hostStories.firstOrNull()?.targetHostName?.takeIf { it.isNotBlank() }
        ?: "Roadtrip Host"

    val activeCommentStory = activeCommentStoryId?.let { id ->
        hostStories.firstOrNull { it.id == id }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top App Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 760.dp)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("host_profile_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back)
                )
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text = resolvedHostName,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .widthIn(max = 760.dp)
                .windowInsetsPadding(WindowInsets.navigationBars),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Host hero card
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Base64PhotoAvatar(
                                base64 = publicProfile?.avatarBase64.orEmpty(),
                                contentDescription = "$resolvedHostName profile photo",
                                sizeDp = 72
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = resolvedHostName,
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                HostTrustBadge(
                                    status = publicProfile?.verificationStatus ?: HostVerificationStatus.NONE
                                )
                                if (publicProfile != null && publicProfile.photoType.isNotBlank()) {
                                    Text(
                                        text = "Profile photo: ${publicProfile.photoType}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HostStatChip(
                                label = "Active Trips",
                                value = "${hostTrips.size}",
                                modifier = Modifier.weight(1f)
                            )
                            HostStatChip(
                                label = "Moments",
                                value = "${hostStories.size}",
                                modifier = Modifier.weight(1f)
                            )
                            HostStatChip(
                                label = "Likes",
                                value = "$totalLikes",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Segmented Tabs
            item {
                val tabs = listOf("Upcoming Trips", "Moments & Clips")
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    tabs.forEachIndexed { index, label ->
                        SegmentedButton(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = tabs.size),
                            modifier = Modifier.testTag("host_tab_$index")
                        ) {
                            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            if (selectedTab == 0) {
                when (val state = hostTripsState) {
                    is UiState.Loading -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }
                    is UiState.Error -> {
                        item {
                            Text(
                                text = state.message,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                    is UiState.Success -> {
                        if (state.data.isEmpty()) {
                            item {
                                EmptyHostSectionCard(
                                    icon = Icons.Rounded.DirectionsCar,
                                    title = "No open trips right now",
                                    subtitle = "Check back soon for new East Africa roadtrips posted by $resolvedHostName."
                                )
                            }
                        } else {
                            items(state.data, key = { it.id }) { trip ->
                                TripCard(
                                    trip = trip,
                                    isHost = msafaraViewModel.isSignedIn && trip.hostId == msafaraViewModel.currentUserId,
                                    isBooked = trip.id in bookedTripIds,
                                    onClick = { onTripClick(trip.id) }
                                )
                            }
                        }
                    }
                }
            } else {
                when (val state = hostStoriesState) {
                    is UiState.Loading -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }
                    is UiState.Error -> {
                        item {
                            Text(
                                text = state.message,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                    is UiState.Success -> {
                        if (state.data.isEmpty()) {
                            item {
                                EmptyHostSectionCard(
                                    icon = Icons.Rounded.VideoLibrary,
                                    title = "No clips or photos yet",
                                    subtitle = "Highlights from $resolvedHostName's trips will appear here."
                                )
                            }
                        } else {
                            items(state.data, key = { it.id }) { story ->
                                val isLiked by remember(story.id, msafaraViewModel.currentUserId) {
                                    momentsViewModel.observeIsLiked(story.id)
                                }.collectAsStateWithLifecycle()

                                StoryCard(
                                    story = story,
                                    isLiked = isLiked,
                                    isAuthor = msafaraViewModel.isSignedIn && story.authorId == msafaraViewModel.currentUserId,
                                    onLikeClick = {
                                        if (!msafaraViewModel.isSignedIn) {
                                            momentsViewModel.showMessage("Sign in to like roadtrip moments.")
                                            onRequireSignIn()
                                        } else {
                                            momentsViewModel.toggleLike(story.id)
                                        }
                                    },
                                    onCommentClick = { activeCommentStoryId = story.id },
                                    onHostClick = { /* Already on this host page */ },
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

    activeCommentStory?.let { story ->
        CommentsModalSheet(
            story = story,
            momentsViewModel = momentsViewModel,
            isSignedIn = msafaraViewModel.isSignedIn,
            currentUserId = msafaraViewModel.currentUserId,
            currentUserName = msafaraViewModel.currentUserName,
            isSubmitting = isSubmitting,
            onRequireSignIn = onRequireSignIn,
            onDismiss = { activeCommentStoryId = null }
        )
    }

    storyPendingDelete?.let { story ->
        AlertDialog(
            onDismissRequest = { storyPendingDelete = null },
            title = { Text("Delete this post?") },
            text = { Text("This moment will be removed from the host page and feed.") },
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

@Composable
private fun HostStatChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun EmptyHostSectionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(34.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
