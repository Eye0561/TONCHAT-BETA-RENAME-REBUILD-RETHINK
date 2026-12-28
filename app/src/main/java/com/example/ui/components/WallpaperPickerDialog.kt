package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.i18n.appStr
import com.example.ui.theme.LocalNearChatColors
import java.io.File
import kotlin.math.roundToInt

data class WallpaperPresetSpec(
    val id: String,
    val label: String,
    val colors: List<Color>,
    val hasGridDots: Boolean = false,
)

object ChatWallpaperPresets {
    val all: List<WallpaperPresetSpec> = listOf(
        WallpaperPresetSpec(
            id = "none",
            label = "Default",
            colors = listOf(Color(0xFF0F172A), Color(0xFF1E293B)),
        ),
        WallpaperPresetSpec(
            id = "aurora",
            label = "Aurora Glow",
            colors = listOf(Color(0xFF311042), Color(0xFF1E3A8A), Color(0xFF0F766E)),
        ),
        WallpaperPresetSpec(
            id = "midnight_grid",
            label = "Midnight Grid",
            colors = listOf(Color(0xFF090D16), Color(0xFF111827), Color(0xFF1E1B4B)),
            hasGridDots = true,
        ),
        WallpaperPresetSpec(
            id = "ocean_mist",
            label = "Ocean Mist",
            colors = listOf(Color(0xFF082F49), Color(0xFF0E7490), Color(0xFF155E75)),
        ),
        WallpaperPresetSpec(
            id = "sunset_glow",
            label = "Sunset Pulse",
            colors = listOf(Color(0xFF4C0519), Color(0xFF9D174D), Color(0xFFD97706)),
        ),
        WallpaperPresetSpec(
            id = "emerald_mesh",
            label = "Emerald Mesh",
            colors = listOf(Color(0xFF022C22), Color(0xFF065F46), Color(0xFF047857)),
            hasGridDots = true,
        ),
    )

    fun find(id: String): WallpaperPresetSpec? = all.firstOrNull { it.id == id.lowercase().trim() }
}

@Composable
fun ChatWallpaperBackground(
    wallpaperPath: String?,
    preset: String,
    dimAlpha: Float,
    modifier: Modifier = Modifier,
) {
    val hasCustomFile = preset == "photo" && !wallpaperPath.isNullOrBlank() && File(wallpaperPath).exists()
    val presetSpec = ChatWallpaperPresets.find(preset)

    Box(modifier = modifier) {
        when {
            hasCustomFile -> {
                AsyncImage(
                    model = File(wallpaperPath!!),
                    contentDescription = appStr(R.string.cd_chat_wallpaper),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background.copy(alpha = dimAlpha.coerceIn(0.10f, 0.85f)))
                )
            }
            presetSpec != null && presetSpec.id != "none" -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.linearGradient(presetSpec.colors)),
                )
                if (presetSpec.hasGridDots) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val step = 28.dp.toPx()
                        var x = step / 2f
                        while (x < size.width) {
                            var y = step / 2f
                            while (y < size.height) {
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.08f),
                                    radius = 1.6.dp.toPx(),
                                    center = Offset(x, y),
                                )
                                y += step
                            }
                            x += step
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background.copy(alpha = (dimAlpha * 0.55f).coerceIn(0.05f, 0.65f)))
                )
            }
            else -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WallpaperPickerDialog(
    currentPath: String?,
    currentPreset: String,
    currentDim: Float,
    onPickPhotoUri: (Uri) -> Unit,
    onSelectPreset: (String) -> Unit,
    onChangeDim: (Float) -> Unit,
    onClearWallpaper: () -> Unit,
    onDismiss: () -> Unit,
) {
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri -> if (uri != null) onPickPhotoUri(uri) },
    )
    val extendedColors = LocalNearChatColors.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .testTag("wallpaper_picker_dialog"),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
            ) {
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
                        Icon(
                            imageVector = Icons.Filled.Wallpaper,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(26.dp),
                        )
                        Column {
                            Text(
                                text = appStr(R.string.wallpaper_title),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = appStr(R.string.wallpaper_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("wallpaper_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = appStr(R.string.action_cancel),
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                Column(
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                ) {
                    // Live Chat Preview
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp),
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            ChatWallpaperBackground(
                                wallpaperPath = currentPath,
                                preset = currentPreset,
                                dimAlpha = currentDim,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Column(
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp),
                                    color = extendedColors.incomingBubble,
                                    tonalElevation = 1.dp,
                                ) {
                                    Text(
                                        text = appStr(R.string.wallpaper_preview_incoming),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = extendedColors.onIncomingBubble,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                Surface(
                                    shape = RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp),
                                    color = extendedColors.outgoingBubble,
                                    modifier = Modifier.align(Alignment.End),
                                ) {
                                    Text(
                                        text = appStr(R.string.wallpaper_preview_outgoing),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = extendedColors.onOutgoingBubble,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                    )
                                }
                            }
                        }
                    }

                    // Custom Gallery Photo Button & Reset
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Button(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("wallpaper_pick_photo_button"),
                        ) {
                            Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(appStr(R.string.wallpaper_pick_photo))
                        }
                        if (currentPreset != "none" || !currentPath.isNullOrBlank()) {
                            OutlinedButton(
                                onClick = onClearWallpaper,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("wallpaper_clear_button"),
                            ) {
                                Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(appStr(R.string.wallpaper_reset))
                            }
                        }
                    }

                    // Dimming Slider for Bubble Contrast
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = appStr(R.string.wallpaper_dim_label),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "${(currentDim * 100f).roundToInt()}%",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Slider(
                                value = currentDim,
                                onValueChange = onChangeDim,
                                valueRange = 0.10f..0.80f,
                                modifier = Modifier.testTag("wallpaper_dim_slider"),
                            )
                        }
                    }

                    // Built-In Gradient & Grid Presets
                    Text(
                        text = appStr(R.string.wallpaper_presets_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        ChatWallpaperPresets.all.forEach { preset ->
                            val isSelected = currentPreset.equals(preset.id, ignoreCase = true)
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                border = BorderStroke(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onSelectPreset(preset.id) }
                                    .testTag("wallpaper_preset_${preset.id}"),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (preset.id == "none") {
                                                    Brush.linearGradient(
                                                        listOf(
                                                            MaterialTheme.colorScheme.surfaceVariant,
                                                            MaterialTheme.colorScheme.background,
                                                        )
                                                    )
                                                } else {
                                                    Brush.linearGradient(preset.colors)
                                                }
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Filled.Check,
                                                contentDescription = null,
                                                tint = if (preset.id == "none") MaterialTheme.colorScheme.primary else Color.White,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = preset.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    }
}
