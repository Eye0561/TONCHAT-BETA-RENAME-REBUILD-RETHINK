package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.data.remote.StoryFontStyle
import com.example.data.remote.StoryMediaType
import com.example.data.remote.StoryTextAlign
import com.example.ui.i18n.appStr

val StoryGradientPresets: List<List<Color>> = listOf(
    listOf(Color(0xFF1F3A6D), Color(0xFF3366CC)),
    listOf(Color(0xFF4C1D95), Color(0xFF9333EA)),
    listOf(Color(0xFF065F46), Color(0xFF10B981)),
    listOf(Color(0xFF9A3412), Color(0xFFEA580C)),
    listOf(Color(0xFF881337), Color(0xFFE11D48)),
    listOf(Color(0xFF0F172A), Color(0xFF334155)),
    listOf(Color(0xFF1E3A8A), Color(0xFF0F766E)),
    listOf(Color(0xFF111827), Color(0xFF4338CA)),
)

internal fun storyFontFamily(fontStyle: String): FontFamily = when (fontStyle) {
    StoryFontStyle.MONO -> FontFamily.Monospace
    StoryFontStyle.SERIF -> FontFamily.Serif
    else -> FontFamily.SansSerif
}

internal fun storyFontWeight(fontStyle: String): FontWeight = when (fontStyle) {
    StoryFontStyle.BOLD -> FontWeight.ExtraBold
    StoryFontStyle.MONO -> FontWeight.Medium
    StoryFontStyle.SERIF -> FontWeight.SemiBold
    else -> FontWeight.SemiBold
}

internal fun storyTextAlign(align: String): TextAlign = when (align) {
    StoryTextAlign.LEFT -> TextAlign.Start
    StoryTextAlign.RIGHT -> TextAlign.End
    else -> TextAlign.Center
}

@Composable
fun CreateStoryDialog(
    onDismiss: () -> Unit,
    onCreateStory: (
        text: String,
        mediaType: String,
        gradientIndex: Int,
        photoUri: Uri?,
        fontStyle: String,
        textAlign: String,
    ) -> Unit,
) {
    var mediaType by remember { mutableStateOf(StoryMediaType.TEXT_GRADIENT) }
    var storyText by remember { mutableStateOf("") }
    var selectedGradient by remember { mutableIntStateOf(0) }
    var selectedFont by remember { mutableStateOf(StoryFontStyle.CLEAN) }
    var selectedAlign by remember { mutableStateOf(StoryTextAlign.CENTER) }
    var pickedPhotoUri by remember { mutableStateOf<Uri?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                pickedPhotoUri = uri
                mediaType = StoryMediaType.PHOTO
            }
        },
    )

    val canSubmit = if (mediaType == StoryMediaType.PHOTO) {
        pickedPhotoUri != null
    } else {
        storyText.isNotBlank()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .testTag("create_story_dialog"),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoStories,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = appStr(R.string.stories_add_btn),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(100.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Schedule,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "24h",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = appStr(R.string.action_cancel),
                            )
                        }
                    }
                }

                // Mode Switcher & Text Alignment Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = mediaType == StoryMediaType.TEXT_GRADIENT,
                            onClick = { mediaType = StoryMediaType.TEXT_GRADIENT },
                            leadingIcon = {
                                Icon(Icons.Filled.TextFields, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text(appStr(R.string.story_mode_text)) },
                            modifier = Modifier.testTag("story_mode_text_chip"),
                        )
                        FilterChip(
                            selected = mediaType == StoryMediaType.PHOTO,
                            onClick = {
                                mediaType = StoryMediaType.PHOTO
                                if (pickedPhotoUri == null) {
                                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                }
                            },
                            leadingIcon = {
                                Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text(appStr(R.string.story_mode_photo)) },
                            modifier = Modifier.testTag("story_mode_photo_chip"),
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        val alignOptions = listOf(
                            StoryTextAlign.LEFT to Icons.AutoMirrored.Filled.FormatAlignLeft,
                            StoryTextAlign.CENTER to Icons.Filled.FormatAlignCenter,
                            StoryTextAlign.RIGHT to Icons.AutoMirrored.Filled.FormatAlignRight,
                        )
                        alignOptions.forEach { (alignId, icon) ->
                            val selected = selectedAlign == alignId
                            IconButton(
                                onClick = { selectedAlign = alignId },
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primaryContainer
                                        else Color.Transparent
                                    )
                                    .testTag("story_align_$alignId"),
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = alignId,
                                    tint = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }

                // Live Preview Stage
                val gradientColors = StoryGradientPresets[selectedGradient.mod(StoryGradientPresets.size)]
                val resolvedFontFamily = remember(selectedFont) { storyFontFamily(selectedFont) }
                val resolvedFontWeight = remember(selectedFont) { storyFontWeight(selectedFont) }
                val resolvedAlign = remember(selectedAlign) { storyTextAlign(selectedAlign) }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            if (mediaType == StoryMediaType.PHOTO) {
                                Brush.linearGradient(listOf(Color(0xFF0F172A), Color(0xFF1E293B)))
                            } else {
                                Brush.linearGradient(gradientColors)
                            }
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (mediaType == StoryMediaType.PHOTO) {
                        val uri = pickedPhotoUri
                        if (uri != null) {
                            AsyncImage(
                                model = uri,
                                contentDescription = appStr(R.string.story_mode_photo),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            if (storyText.isNotBlank()) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .background(Color.Black.copy(alpha = 0.58f))
                                        .padding(16.dp),
                                ) {
                                    Text(
                                        text = storyText,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = resolvedFontFamily,
                                            fontWeight = resolvedFontWeight,
                                        ),
                                        color = Color.White,
                                        textAlign = resolvedAlign,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        } else {
                            OutlinedButton(
                                onClick = {
                                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                modifier = Modifier.testTag("story_pick_photo_button"),
                            ) {
                                Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(appStr(R.string.story_pick_photo), color = Color.White)
                            }
                        }
                    } else {
                        Text(
                            text = storyText.ifBlank { "Type your encrypted status below…" },
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = resolvedFontFamily,
                                fontWeight = resolvedFontWeight,
                            ),
                            color = Color.White.copy(alpha = if (storyText.isBlank()) 0.62f else 1f),
                            textAlign = resolvedAlign,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                        )
                    }
                }

                // Font Style Picker
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                ) {
                    val fonts = listOf(
                        StoryFontStyle.CLEAN to R.string.story_font_clean,
                        StoryFontStyle.BOLD to R.string.story_font_bold,
                        StoryFontStyle.MONO to R.string.story_font_mono,
                        StoryFontStyle.SERIF to R.string.story_font_serif,
                    )
                    fonts.forEach { (fontId, labelRes) ->
                        FilterChip(
                            selected = selectedFont == fontId,
                            onClick = { selectedFont = fontId },
                            label = {
                                Text(
                                    text = appStr(labelRes),
                                    fontFamily = storyFontFamily(fontId),
                                    fontWeight = storyFontWeight(fontId),
                                )
                            },
                            modifier = Modifier.testTag("story_font_$fontId"),
                        )
                    }
                }

                // Gradient or Photo Bar
                if (mediaType == StoryMediaType.TEXT_GRADIENT) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                    ) {
                        StoryGradientPresets.forEachIndexed { idx, colors ->
                            val selected = idx == selectedGradient
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(colors))
                                    .then(
                                        if (selected) {
                                            Modifier.border(3.dp, MaterialTheme.colorScheme.onBackground, CircleShape)
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .clickable { selectedGradient = idx }
                                    .testTag("story_gradient_$idx"),
                            )
                        }
                    }
                } else {
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (pickedPhotoUri == null) appStr(R.string.story_pick_photo)
                            else appStr(R.string.story_change_photo)
                        )
                    }
                }

                // Caption / Text Input
                OutlinedTextField(
                    value = storyText,
                    onValueChange = { storyText = it.take(280) },
                    label = {
                        Text(
                            if (mediaType == StoryMediaType.PHOTO) "Photo caption (optional)" else "Story message"
                        )
                    },
                    placeholder = { Text("What's on your secure feed today?") },
                    shape = RoundedCornerShape(16.dp),
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_story_text_input"),
                )

                Button(
                    onClick = {
                        if (canSubmit) {
                            onCreateStory(
                                storyText.trim(),
                                mediaType,
                                selectedGradient,
                                if (mediaType == StoryMediaType.PHOTO) pickedPhotoUri else null,
                                selectedFont,
                                selectedAlign,
                            )
                        }
                    },
                    enabled = canSubmit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("create_story_submit_button"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(appStr(R.string.action_send))
                }
            }
        }
    }
}
