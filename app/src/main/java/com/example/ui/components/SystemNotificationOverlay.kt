package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.i18n.appStr
import com.example.ui.theme.LocalNearChatColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class SystemNoticeTone {
    INFO,
    REWARD,
    ALERT,
}

enum class SystemNoticeAction {
    NONE,
    OPEN_NEARBY,
    GRANT_PERMISSIONS,
    OPEN_SETTINGS,
    VIEW_BORDERS,
    LINK_ACCOUNT,
}

data class SystemNoticeRequest(
    val title: String = "",
    val message: String,
    val tone: SystemNoticeTone = SystemNoticeTone.INFO,
    val action: SystemNoticeAction = SystemNoticeAction.NONE,
)

data class SystemNotice(
    val id: Long = System.currentTimeMillis(),
    val title: String,
    val message: String,
    val tone: SystemNoticeTone = SystemNoticeTone.INFO,
    val timestampMs: Long = System.currentTimeMillis(),
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null,
)

@Composable
fun SystemNotificationOverlay(
    notice: SystemNotice,
    onDismiss: () -> Unit,
) {
    val extended = LocalNearChatColors.current
    val timeLabel = remember(notice.timestampMs) {
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(notice.timestampMs))
    }
    val (icon: ImageVector, accentColor: Color, badgeLabel: String) = when (notice.tone) {
        SystemNoticeTone.REWARD -> Triple(
            Icons.Filled.AutoAwesome,
            Color(0xFFF59E0B),
            appStr(R.string.sys_notify_quest_title),
        )
        SystemNoticeTone.ALERT -> Triple(
            Icons.Filled.ErrorOutline,
            MaterialTheme.colorScheme.error,
            appStr(R.string.sys_notify_error_title),
        )
        SystemNoticeTone.INFO -> Triple(
            Icons.Filled.NotificationsActive,
            MaterialTheme.colorScheme.primary,
            appStr(R.string.sys_notify_title),
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.background.copy(alpha = 0.94f),
                            accentColor.copy(alpha = if (extended.isGlassTheme) 0.18f else 0.08f),
                            MaterialTheme.colorScheme.background.copy(alpha = 0.97f),
                        ),
                    ),
                )
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 32.dp)
                .testTag("system_notification_fullscreen_overlay"),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(30.dp),
                color = if (extended.isGlassTheme) {
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
                } else {
                    MaterialTheme.colorScheme.surface
                },
                border = BorderStroke(
                    width = 1.dp,
                    color = if (extended.isGlassTheme) extended.glassBorder else MaterialTheme.colorScheme.outlineVariant,
                ),
                tonalElevation = if (extended.isGlassTheme) 0.dp else 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 28.dp, vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = accentColor.copy(alpha = 0.16f),
                        modifier = Modifier.size(80.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = icon,
                                contentDescription = badgeLabel,
                                tint = accentColor,
                                modifier = Modifier.size(40.dp),
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(100.dp),
                        color = accentColor.copy(alpha = 0.12f),
                    ) {
                        Text(
                            text = "$badgeLabel · $timeLabel",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = accentColor,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        )
                    }

                    Text(
                        text = notice.title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )

                    Text(
                        text = notice.message,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )

                    Spacer(Modifier.height(6.dp))

                    val actionLabel = notice.actionLabel
                    val onAction = notice.onAction
                    if (!actionLabel.isNullOrBlank() && onAction != null) {
                        Button(
                            onClick = {
                                onDismiss()
                                onAction()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("system_notification_action_button"),
                        ) {
                            Text(actionLabel, fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("system_notification_dismiss_button"),
                        ) {
                            Text(appStr(R.string.sys_notify_dismiss))
                        }
                    } else {
                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("system_notification_dismiss_button"),
                        ) {
                            Text(appStr(R.string.sys_notify_dismiss), fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}
