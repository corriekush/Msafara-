package com.example.ui.components

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.Story
import com.example.data.StoryAuthorRole
import com.example.data.StoryMediaType
import com.example.data.formatClipDuration
import com.example.data.formatRelativeTimestamp
import com.example.util.LocalClipStore
import com.example.util.decodeBase64ToImageBitmap

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StoryCard(
    story: Story,
    isLiked: Boolean,
    isAuthor: Boolean,
    onLikeClick: () -> Unit,
    onCommentClick: () -> Unit,
    onHostClick: (String) -> Unit,
    onTripClick: (String) -> Unit,
    onDeleteClick: () -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val mediaBitmap = remember(story.mediaBase64) { decodeBase64ToImageBitmap(story.mediaBase64) }
    val clipsVersion by LocalClipStore.clipsVersion.collectAsStateWithLifecycle()
    val localClipFile = remember(story.id, clipsVersion) {
        LocalClipStore.getLocalClipFile(context, story.id)
    }
    val hasVideoLink = story.videoUrl.startsWith("https://")
    val isDirectStreamUrl = remember(story.videoUrl) {
        LocalClipStore.isDirectVideoUrl(story.videoUrl)
    }
    val isClip = story.mediaTypeEnum == StoryMediaType.CLIP
    val canPlayInApp = localClipFile != null || isDirectStreamUrl
    val hostTargetId = story.targetHostId
    val hostTargetName = story.targetHostName

    var activePlayerUri by remember(story.id) { mutableStateOf<Uri?>(null) }

    fun handleClipTap() {
        when {
            localClipFile != null -> {
                activePlayerUri = Uri.fromFile(localClipFile)
            }
            isDirectStreamUrl -> {
                activePlayerUri = Uri.parse(story.videoUrl)
            }
            hasVideoLink -> {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(story.videoUrl))
                try {
                    context.startActivity(intent)
                } catch (_: ActivityNotFoundException) {
                    onMessage("No browser or video app available to open this clip link.")
                }
            }
            else -> {
                onMessage("This clip was uploaded from another device without a shareable video link, so only its preview frame is available here.")
            }
        }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("story_card_${story.id}"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column {
            // Author Header (tappable to author/host page if host)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = hostTargetId.isNotBlank()) {
                            onHostClick(hostTargetId)
                        },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Base64PhotoAvatar(
                        base64 = story.authorAvatarBase64,
                        contentDescription = "${story.authorName} avatar",
                        sizeDp = 40
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = story.authorName,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            PillBadge(
                                text = if (story.authorRoleEnum == StoryAuthorRole.HOST) "Host" else "Traveler",
                                containerColor = if (story.authorRoleEnum == StoryAuthorRole.HOST) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                contentColor = if (story.authorRoleEnum == StoryAuthorRole.HOST) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = formatRelativeTimestamp(story.createdAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (story.location.isNotBlank()) {
                                Icon(
                                    imageVector = Icons.Rounded.LocationOn,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = story.location,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                if (isAuthor) {
                    IconButton(
                        onClick = onDeleteClick,
                        modifier = Modifier.testTag("story_delete_${story.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete post",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Media Poster (photo or playable clip)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable(enabled = isClip) { handleClipTap() }
                    .testTag(if (isClip) "story_play_${story.id}" else "story_photo_${story.id}")
            ) {
                if (mediaBitmap != null) {
                    Image(
                        bitmap = mediaBitmap,
                        contentDescription = story.caption,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                if (isClip) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Black.copy(alpha = 0.25f), Color.Black.copy(alpha = 0.45f))
                                )
                            )
                    )
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.65f),
                        modifier = Modifier
                            .size(62.dp)
                            .align(Alignment.Center)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = when {
                                    canPlayInApp -> "Play video clip"
                                    hasVideoLink -> "Watch video link"
                                    else -> "Clip preview"
                                },
                                tint = Color.White,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }
                    PillBadge(
                        text = formatClipDuration(story.durationSec),
                        containerColor = Color.Black.copy(alpha = 0.68f),
                        contentColor = Color.White,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp)
                    )
                    val badgeBg = when {
                        canPlayInApp -> MaterialTheme.colorScheme.secondary
                        hasVideoLink -> MaterialTheme.colorScheme.primary
                        else -> Color.Black.copy(alpha = 0.68f)
                    }
                    val badgeFg = when {
                        canPlayInApp -> MaterialTheme.colorScheme.onSecondary
                        hasVideoLink -> MaterialTheme.colorScheme.onPrimary
                        else -> Color.White
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = badgeBg,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (hasVideoLink && !canPlayInApp) Icons.Rounded.OpenInNew else Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = badgeFg,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = when {
                                    canPlayInApp -> "Play Clip"
                                    hasVideoLink -> "Watch Link"
                                    else -> "Preview Only"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = badgeFg
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = story.caption,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                // Direct links to Host Page and Linked Trip
                if (hostTargetId.isNotBlank() || story.linkedTripId.isNotBlank()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (hostTargetId.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onHostClick(hostTargetId) }
                                    .testTag("story_host_link_${story.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Storefront,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Host: ${hostTargetName.ifBlank { "View Page" }}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        if (story.linkedTripId.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onTripClick(story.linkedTripId) }
                                    .testTag("story_trip_link_${story.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DirectionsCar,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Book: ${story.linkedTripTitle.ifBlank { "View Trip" }}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // Interaction bar (Likes & Comments)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onLikeClick,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("story_like_${story.id}")
                    ) {
                        Icon(
                            imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = if (isLiked) "Unlike" else "Like",
                            tint = if (isLiked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "${story.likesCount}",
                            color = if (isLiked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    TextButton(
                        onClick = onCommentClick,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("story_comment_${story.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ChatBubbleOutline,
                            contentDescription = "Comments",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "${story.commentsCount}",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }

    activePlayerUri?.let { uri ->
        VideoPlayerDialog(
            videoUri = uri,
            title = story.caption.ifBlank { "${story.authorName}'s Clip" },
            externalFallbackUrl = if (hasVideoLink) story.videoUrl else null,
            onDismiss = { activePlayerUri = null }
        )
    }
}
