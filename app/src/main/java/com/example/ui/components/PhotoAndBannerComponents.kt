package com.example.ui.components

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.data.preferences.AnimatedBannerIds
import com.example.ui.i18n.appStr
import com.example.ui.theme.AvatarPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private fun avatarColorAt(index: Int): Color = AvatarPalette[index.mod(AvatarPalette.size)]

@Composable
fun PhotoViewerDialog(
    title: String,
    photoPath: String? = null,
    thumbnailBase64: String? = null,
    fallbackColorIndex: Int = 0,
    onDismiss: () -> Unit,
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        val nextScale = (scale * zoomChange).coerceIn(1f, 4f)
        scale = nextScale
        offset = if (nextScale > 1.02f) {
            offset + panChange
        } else {
            Offset.Zero
        }
    }

    val decodedBitmap by produceState<ImageBitmap?>(initialValue = null, thumbnailBase64) {
        val b64 = thumbnailBase64
        value = if (b64.isNullOrBlank()) null else {
            withContext(Dispatchers.Default) {
                runCatching {
                    val bytes = Base64.decode(b64, Base64.DEFAULT)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                }.getOrNull()
            }
        }
    }

    val localFile = remember(photoPath) {
        photoPath?.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .testTag("photo_viewer_dialog"),
            color = Color(0xFF0A0C10),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onDoubleTap = {
                                if (scale > 1.2f) {
                                    scale = 1f
                                    offset = Offset.Zero
                                } else {
                                    scale = 2.5f
                                }
                            }
                        )
                    },
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .transformable(state = transformState)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        },
                ) {
                    when {
                        localFile != null -> {
                            AsyncImage(
                                model = localFile,
                                contentDescription = title,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        decodedBitmap != null -> {
                            Image(
                                bitmap = decodedBitmap!!,
                                contentDescription = title,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        else -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = avatarColorAt(fallbackColorIndex),
                                    modifier = Modifier.size(168.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = title.trim().take(2).uppercase().ifBlank { "NC" },
                                            style = MaterialTheme.typography.displayMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                        )
                                    }
                                }
                                Text(
                                    text = appStr(R.string.photo_viewer_no_photo),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.72f),
                                )
                            }
                        }
                    }
                }

                // Top bar
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(Color.Black.copy(alpha = 0.45f))
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("photo_viewer_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = appStr(R.string.photo_viewer_close_cd),
                            tint = Color.White,
                        )
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp),
                    )
                    if (scale > 1.05f) {
                        IconButton(
                            onClick = {
                                scale = 1f
                                offset = Offset.Zero
                            },
                            modifier = Modifier.testTag("photo_viewer_reset_zoom_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Reset zoom",
                                tint = Color.White,
                            )
                        }
                    } else {
                        Spacer(Modifier.size(48.dp))
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 18.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Pinch or double-tap to zoom",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.65f),
                    )
                }
            }
        }
    }
}

@Composable
fun AnimatedProfileBanner(
    styleId: String,
    colorIndex: Int,
    bannerPath: String? = null,
    bannerThumbnailBase64: String? = null,
    modifier: Modifier = Modifier,
) {
    val cleanStyle = AnimatedBannerIds.sanitize(styleId)
    if (cleanStyle == AnimatedBannerIds.NONE) {
        ProfileBannerImage(
            colorIndex = colorIndex,
            bannerPath = bannerPath,
            bannerThumbnailBase64 = bannerThumbnailBase64,
            modifier = modifier,
        )
        return
    }

    val accent = avatarColorAt(colorIndex)
    val transition = rememberInfiniteTransition(label = "animated_banner")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 8000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "banner_phase",
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val baseDark = Color(0xFF11151E)

        when (cleanStyle) {
            AnimatedBannerIds.CALM_AURORA -> {
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFF0E1422), Color(0xFF162033))
                    )
                )
                val cx1 = w * (0.25f + 0.14f * cos(phase))
                val cy1 = h * (0.35f + 0.18f * sin(phase))
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF3366CC).copy(alpha = 0.55f), Color.Transparent),
                        center = Offset(cx1, cy1),
                        radius = w * 0.6f,
                    ),
                    center = Offset(cx1, cy1),
                    radius = w * 0.6f,
                )
                val cx2 = w * (0.78f + 0.12f * sin(phase * 0.8f))
                val cy2 = h * (0.68f + 0.16f * cos(phase))
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF2FA48F).copy(alpha = 0.42f), Color.Transparent),
                        center = Offset(cx2, cy2),
                        radius = w * 0.55f,
                    ),
                    center = Offset(cx2, cy2),
                    radius = w * 0.55f,
                )
            }

            AnimatedBannerIds.SIGNAL_DRIFT -> {
                drawRect(
                    brush = Brush.linearGradient(
                        listOf(Color(0xFF0F131A), Color(0xFF1A2230))
                    )
                )
                val waveCount = 3
                for (i in 0 until waveCount) {
                    val path = Path()
                    val amp = h * (0.08f + i * 0.03f)
                    val baseY = h * (0.38f + i * 0.18f)
                    val shift = phase + i * 1.4f
                    path.moveTo(0f, baseY)
                    val steps = 28
                    for (s in 1..steps) {
                        val x = w * (s.toFloat() / steps)
                        val y = baseY + sin((s * 0.45f) + shift) * amp
                        path.lineTo(x, y)
                    }
                    drawPath(
                        path = path,
                        color = (if (i == 0) accent else Color(0xFF5B8DEF)).copy(alpha = 0.48f - i * 0.12f),
                        style = Stroke(width = 3f + (waveCount - i) * 1.2f),
                    )
                }
            }

            AnimatedBannerIds.STARLIGHT_DUST -> {
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFF0B0E17), Color(0xFF181D2B))
                    )
                )
                for (i in 0 until 24) {
                    val seed = i * 1.618f
                    val px = ((seed * 97.3f + phase * (10f + (i % 5) * 3f)) % 100f) / 100f * w
                    val py = ((seed * 53.7f) % 100f) / 100f * h
                    val twinkle = 0.25f + 0.65f * ((sin(phase * 1.5f + seed) + 1f) / 2f)
                    drawCircle(
                        color = Color.White.copy(alpha = twinkle * 0.8f),
                        radius = (1.5f + (i % 3) * 1.2f),
                        center = Offset(px, py),
                    )
                }
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.26f), Color.Transparent),
                        center = Offset(w * 0.8f, h * 0.2f),
                        radius = w * 0.48f,
                    ),
                    center = Offset(w * 0.8f, h * 0.2f),
                    radius = w * 0.48f,
                )
            }

            AnimatedBannerIds.SOFT_PULSE -> {
                drawRect(color = baseDark)
                val origin = Offset(w * 0.22f, h * 0.82f)
                for (r in 0 until 4) {
                    val t = ((phase / (2f * PI.toFloat())) + r * 0.25f) % 1f
                    drawCircle(
                        color = accent.copy(alpha = (1f - t) * 0.42f),
                        radius = w * (0.15f + t * 0.85f),
                        center = origin,
                        style = Stroke(width = 3f),
                    )
                }
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.35f), Color.Transparent),
                        center = origin,
                        radius = w * 0.42f,
                    ),
                    center = origin,
                    radius = w * 0.42f,
                )
            }

            AnimatedBannerIds.MINIMAL_HORIZON -> {
                val shift = 0.5f + 0.14f * sin(phase)
                drawRect(
                    brush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color(0xFF141B29),
                            shift to accent.copy(alpha = 0.52f),
                            (shift + 0.08f).coerceAtMost(0.95f) to Color(0xFF1E2636),
                            1.0f to Color(0xFF0E1116),
                        )
                    )
                )
                drawLine(
                    color = Color.White.copy(alpha = 0.22f),
                    start = Offset(0f, h * shift),
                    end = Offset(w, h * shift),
                    strokeWidth = 2f,
                )
            }

            else -> {
                drawRect(
                    brush = Brush.linearGradient(listOf(Color(0xFF141923), accent.copy(alpha = 0.5f)))
                )
            }
        }
    }
}
