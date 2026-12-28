package com.example.ui.components

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.remote.StoryItem
import com.example.data.remote.StoryMediaType
import com.example.ui.i18n.appStr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val StoryQuickReactions = listOf("❤️", "🔥", "👏", "😂", "😮")

@Composable
fun StoryViewerDialog(
    stories: List<StoryItem>,
    initialStoryId: String,
    currentUid: String,
    onDismiss: () -> Unit,
    onStoryViewed: (StoryItem) -> Unit = {},
    onReply: (story: StoryItem, replyText: String) -> Unit,
    onReact: (story: StoryItem, emoji: String) -> Unit = { _, _ -> },
    onDelete: (story: StoryItem) -> Unit = {},
) {
    val safeStories = remember(stories) { stories.ifEmpty { emptyList() } }
    if (safeStories.isEmpty()) {
        onDismiss()
        return
    }

    var currentIndex by remember(initialStoryId) {
        mutableIntStateOf(
            safeStories.indexOfFirst { it.id == initialStoryId }.coerceAtLeast(0)
        )
    }
    val boundedIndex = currentIndex.coerceIn(0, safeStories.lastIndex)
    val story = safeStories[boundedIndex]

    var progress by remember(story.id) { mutableFloatStateOf(0f) }
    var replyText by remember(story.id) { mutableStateOf("") }
    var isPaused by remember { mutableStateOf(false) }
    var showViewersList by remember { mutableStateOf(false) }
    var reactionFeedback by remember(story.id) { mutableStateOf<String?>(null) }

    val isAuthor = story.authorUid == currentUid || story.authorUid == "local_user"

    LaunchedEffect(story.id) {
        onStoryViewed(story)
    }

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

    LaunchedEffect(story.id, isPaused, showViewersList, replyText.isNotEmpty(), safeStories.size) {
        while (progress < 1f) {
            delay(50L)
            if (!isPaused && !showViewersList && replyText.isEmpty()) {
                progress += 0.0085f
            }
        }
        if (boundedIndex < safeStories.lastIndex) {
            currentIndex = boundedIndex + 1
        } else {
            onDismiss()
        }
    }

    LaunchedEffect(reactionFeedback) {
        if (reactionFeedback != null) {
            delay(1300L)
            reactionFeedback = null
        }
    }

    val remainingMs = (story.expiresAtLong - System.currentTimeMillis()).coerceAtLeast(0L)
    val remainingHours = (remainingMs / 3_600_000L).toInt()
    val remainingLabel = if (remainingHours >= 1) "${remainingHours}h" else "${((remainingMs / 60_000L).toInt()).coerceAtLeast(1)}m"
    val gradientColors = StoryGradientPresets[story.gradientIndex.mod(StoryGradientPresets.size)]
    val resolvedFontFamily = remember(story.fontStyle) { storyFontFamily(story.fontStyle) }
    val resolvedFontWeight = remember(story.fontStyle) { storyFontWeight(story.fontStyle) }
    val resolvedAlign = remember(story.textAlign) { storyTextAlign(story.textAlign) }
    val myReaction = story.reactions[currentUid]

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .testTag("story_viewer_dialog"),
            color = Color(0xFF0E1116),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        if (story.mediaType == StoryMediaType.PHOTO && decodedPhoto != null) {
                            Brush.verticalGradient(listOf(Color(0xFF0E1116), Color(0xFF161B22)))
                        } else {
                            Brush.linearGradient(gradientColors)
                        }
                    )
                    .pointerInput(story.id, safeStories.size) {
                        detectTapGestures(
                            onPress = {
                                isPaused = true
                                tryAwaitRelease()
                                isPaused = false
                            },
                            onTap = { offset ->
                                val width = size.width.toFloat().coerceAtLeast(1f)
                                if (offset.x < width * 0.30f) {
                                    if (boundedIndex > 0) {
                                        currentIndex = boundedIndex - 1
                                    } else {
                                        progress = 0f
                                    }
                                } else if (offset.x > width * 0.70f) {
                                    if (boundedIndex < safeStories.lastIndex) {
                                        currentIndex = boundedIndex + 1
                                    } else {
                                        onDismiss()
                                    }
                                }
                            },
                        )
                    },
            ) {
                val photo = decodedPhoto
                if (story.mediaType == StoryMediaType.PHOTO && photo != null) {
                    Image(
                        bitmap = photo,
                        contentDescription = appStr(R.string.story_mode_photo),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.56f),
                                        Color.Transparent,
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.74f),
                                    )
                                )
                            ),
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(16.dp),
                ) {
                    // Segmented multi-story progress bars
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        safeStories.forEachIndexed { idx, item ->
                            val segProgress = when {
                                idx < boundedIndex -> 1f
                                idx == boundedIndex -> progress.coerceIn(0f, 1f)
                                else -> 0f
                            }
                            LinearProgressIndicator(
                                progress = { segProgress },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(3.5.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .testTag("story_segment_${item.id}"),
                                color = Color.White,
                                trackColor = Color.White.copy(alpha = 0.28f),
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            PeerAvatar(
                                displayName = story.authorName,
                                colorIndex = story.authorAvatarColorIndex,
                                size = 44.dp,
                                borderId = story.authorBorderId,
                            )
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = story.authorName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                    )
                                    CompactHeaderBadges(badgeIds = story.authorBadges)
                                }
                                Text(
                                    text = "${appStr(R.string.story_expires_in, remainingLabel)} · ${appStr(R.string.story_hold_pause_hint)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.78f),
                                    maxLines = 1,
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (isAuthor) {
                                IconButton(
                                    onClick = { onDelete(story) },
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.35f))
                                        .testTag("story_delete_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Delete,
                                        contentDescription = appStr(R.string.story_delete_btn),
                                        tint = Color(0xFFFFB4AB),
                                    )
                                }
                            }
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.35f)),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = appStr(R.string.action_cancel),
                                    tint = Color.White,
                                )
                            }
                        }
                    }

                    Spacer(Modifier.weight(1f))

                    if (story.mediaType != StoryMediaType.PHOTO || decodedPhoto == null) {
                        Text(
                            text = story.text,
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = resolvedFontFamily,
                                fontWeight = resolvedFontWeight,
                            ),
                            color = Color.White,
                            textAlign = resolvedAlign,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp),
                        )
                    } else if (story.text.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.Black.copy(alpha = 0.56f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp),
                        ) {
                            Text(
                                text = story.text,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = resolvedFontFamily,
                                    fontWeight = resolvedFontWeight,
                                ),
                                color = Color.White,
                                textAlign = resolvedAlign,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                            )
                        }
                    }

                    val fb = reactionFeedback
                    if (fb != null) {
                        Spacer(Modifier.height(14.dp))
                        Surface(
                            shape = RoundedCornerShape(100.dp),
                            color = Color.Black.copy(alpha = 0.6f),
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                        ) {
                            Text(
                                text = appStr(R.string.story_reaction_sent, fb),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            )
                        }
                    }

                    Spacer(Modifier.weight(1f))

                    // Quick reaction bar + Viewers pill
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(100.dp),
                            color = Color.Black.copy(alpha = 0.44f),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(100.dp))
                                .clickable { showViewersList = true }
                                .testTag("story_viewers_button"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Visibility,
                                    contentDescription = appStr(R.string.story_viewers_title),
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "${story.viewersList.size}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            StoryQuickReactions.forEach { emoji ->
                                val selected = myReaction == emoji
                                Surface(
                                    shape = CircleShape,
                                    color = if (selected) Color.White.copy(alpha = 0.28f) else Color.Black.copy(alpha = 0.36f),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            onReact(story, emoji)
                                            reactionFeedback = emoji
                                        }
                                        .testTag("story_react_$emoji"),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(text = emoji, fontSize = 18.sp)
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        OutlinedTextField(
                            value = replyText,
                            onValueChange = { replyText = it.take(140) },
                            placeholder = {
                                Text(
                                    appStr(R.string.stories_reply_hint),
                                    color = Color.White.copy(alpha = 0.72f),
                                )
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = Color.White,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.45f),
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("story_reply_input"),
                            shape = RoundedCornerShape(24.dp),
                            singleLine = true,
                        )
                        IconButton(
                            onClick = {
                                if (replyText.isNotBlank()) {
                                    onReply(story, replyText.trim())
                                    onDismiss()
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .testTag("story_reply_send_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = appStr(R.string.action_send),
                                tint = MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showViewersList) {
        Dialog(
            onDismissRequest = { showViewersList = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("story_viewers_fullscreen_dialog"),
                color = MaterialTheme.colorScheme.background,
            ) {
                val timeFmt = remember { SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()) }
                val viewerRows = remember(story.viewersList, story.viewerTimestamps, story.reactions) {
                    val ids = (story.viewersList + story.viewerTimestamps.keys).distinct()
                    ids.map { uid ->
                        Triple(uid, story.viewerTimestamps[uid] ?: 0L, story.reactions[uid])
                    }.sortedByDescending { it.second }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(20.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = appStr(R.string.story_viewers_title),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = appStr(R.string.stories_viewers_label, viewerRows.size),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(
                            onClick = { showViewersList = false },
                            modifier = Modifier.testTag("story_viewers_close_button"),
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = appStr(R.string.action_cancel))
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(12.dp))

                    if (viewerRows.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = appStr(R.string.story_no_viewers),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(viewerRows, key = { it.first }) { (uid, ts, emoji) ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 1.dp,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(14.dp),
                                    ) {
                                        PeerAvatar(
                                            displayName = if (uid == currentUid) "You" else uid.take(2).uppercase(),
                                            colorIndex = kotlin.math.abs(uid.hashCode()) % 8,
                                            size = 42.dp,
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (uid == currentUid) "You" else "User ${uid.take(10)}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            Text(
                                                text = if (ts > 0L) "Viewed ${timeFmt.format(Date(ts))}" else "Viewed recently",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        if (!emoji.isNullOrBlank()) {
                                            Surface(
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.secondaryContainer,
                                                modifier = Modifier.size(36.dp),
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(text = emoji, fontSize = 18.sp)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
