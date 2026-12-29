package com.example.ui.screens

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.remote.StoryItem
import com.example.data.remote.StoryMediaType
import com.example.ui.components.CompactHeaderBadges
import com.example.ui.components.GlassBackdrop
import com.example.ui.components.PeerAvatar
import com.example.ui.components.StoryGradientPresets
import com.example.ui.components.glassCardBorder
import com.example.ui.components.glassCardColors
import com.example.ui.components.glassCardElevation
import com.example.ui.components.glassScaffoldContainerColor
import com.example.ui.i18n.appStr
import com.example.ui.state.NearChatUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun StoriesScreen(
    uiState: NearChatUiState,
    onAddStory: () -> Unit,
    onSelectStory: (StoryItem) -> Unit,
    onOpenProfile: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val myUid = uiState.currentUser?.uid ?: uiState.profile.peerUuid
    val myStories = uiState.stories.filter { it.authorUid == myUid || it.authorUid == "local_user" }
    val otherStories = uiState.stories.filterNot { it.authorUid == myUid || it.authorUid == "local_user" }

    GlassBackdrop(modifier = modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = glassScaffoldContainerColor(),
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddStory,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("stories_create_fab"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = appStr(R.string.stories_add_btn),
                )
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 92.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = appStr(R.string.stories_tab_title),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "24-hour status updates",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FilledTonalButton(
                            onClick = onAddStory,
                            modifier = Modifier.testTag("stories_add_fab"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(appStr(R.string.stories_add_btn))
                        }
                        PeerAvatar(
                            displayName = uiState.profile.nickname.ifBlank { "You" },
                            colorIndex = uiState.profile.avatarColorIndex,
                            size = 42.dp,
                            borderId = uiState.profile.avatarBorderId,
                            photoPath = uiState.profile.avatarPhotoPath,
                            thumbnailBase64 = uiState.profile.avatarThumbnailBase64,
                            isOnline = true,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(onClick = onOpenProfile)
                                .testTag("header_profile_button"),
                        )
                    }
                }
            }

            // WhatsApp-style My Story Entry Card
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = glassCardColors(),
                    border = glassCardBorder(),
                    elevation = glassCardElevation(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .clickable {
                            if (myStories.isNotEmpty()) {
                                onSelectStory(myStories.first())
                            } else {
                                onAddStory()
                            }
                        }
                        .testTag("stories_my_story_card"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(contentAlignment = Alignment.BottomEnd) {
                            PeerAvatar(
                                displayName = uiState.profile.nickname.ifBlank { "You" },
                                colorIndex = uiState.profile.avatarColorIndex,
                                size = 58.dp,
                                borderId = uiState.profile.avatarBorderId,
                                photoPath = uiState.profile.avatarPhotoPath,
                                thumbnailBase64 = uiState.profile.avatarThumbnailBase64,
                            )
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .size(22.dp)
                                    .clickable(onClick = onAddStory),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = appStr(R.string.stories_add_btn),
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = appStr(R.string.stories_my_story),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = if (myStories.isNotEmpty()) {
                                    "${myStories.size} active update · Tap to view"
                                } else {
                                    "Tap to share a gradient text card or photo story"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        FilledTonalButton(onClick = onAddStory) {
                            Text(appStr(R.string.stories_add_btn))
                        }
                    }
                }
            }

            if (uiState.stories.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = glassCardColors(),
                        border = glassCardBorder(),
                        elevation = glassCardElevation(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(64.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.AutoStories,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(30.dp),
                                    )
                                }
                            }
                            Text(
                                text = appStr(R.string.story_empty_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = appStr(R.string.story_empty_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(4.dp))
                            Button(onClick = onAddStory) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(appStr(R.string.stories_add_btn))
                            }
                        }
                    }
                }
            } else {
                if (myStories.isNotEmpty()) {
                    item {
                        Text(
                            text = "My Updates (${myStories.size})",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                    items(myStories, key = { "my_${it.id}" }) { story ->
                        StoryFeedCard(story = story, onClick = { onSelectStory(story) })
                    }
                }

                if (otherStories.isNotEmpty()) {
                    item {
                        Text(
                            text = "Recent Updates (${otherStories.size})",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                    items(otherStories, key = { "peer_${it.id}" }) { story ->
                        StoryFeedCard(story = story, onClick = { onSelectStory(story) })
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun StoryFeedCard(
    story: StoryItem,
    onClick: () -> Unit,
) {
    val decodedPhoto by produceState<ImageBitmap?>(initialValue = null, story.mediaBase64) {
        val b64 = story.mediaBase64
        value = if (b64.isNullOrBlank()) null else {
            withContext(Dispatchers.Default) {
                runCatching {
                    val bytes = Base64.decode(b64, Base64.DEFAULT)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                }.getOrNull()
            }
        }
    }

    val remainingMs = (story.expiresAtLong - System.currentTimeMillis()).coerceAtLeast(0L)
    val remainingHours = (remainingMs / 3_600_000L).toInt()
    val remainingLabel = if (remainingHours >= 1) "${remainingHours}h" else "${((remainingMs / 60_000L).toInt()).coerceAtLeast(1)}m"
    val gradientColors = StoryGradientPresets[story.gradientIndex.mod(StoryGradientPresets.size)]

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = glassCardColors(),
        border = glassCardBorder(),
        elevation = glassCardElevation(),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("story_card_${story.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PeerAvatar(
                displayName = story.authorName,
                colorIndex = story.authorAvatarColorIndex,
                size = 54.dp,
                borderId = story.authorBorderId,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = story.authorName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    CompactHeaderBadges(badgeIds = story.authorBadges)
                }
                if (story.text.isNotBlank()) {
                    Text(
                        text = story.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = appStr(R.string.story_expires_in, remainingLabel),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Visibility,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "${story.viewersList.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (story.reactions.isNotEmpty()) {
                        val previewEmoji = story.reactions.values.distinct().take(2).joinToString("")
                        Text(
                            text = "$previewEmoji ${story.reactions.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.linearGradient(gradientColors)),
                contentAlignment = Alignment.Center,
            ) {
                val photo = decodedPhoto
                if (story.mediaType == StoryMediaType.PHOTO && photo != null) {
                    Image(
                        bitmap = photo,
                        contentDescription = appStr(R.string.story_mode_photo),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(
                        text = story.text.take(12),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(4.dp),
                    )
                }
            }
        }
    }
}
