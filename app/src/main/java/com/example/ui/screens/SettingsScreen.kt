package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.preferences.AvatarBordersCatalog
import com.example.data.preferences.UserProfile
import com.example.data.remote.DirectoryUser
import com.example.data.remote.UserReportDoc
import com.example.data.remote.onGoogleSignInClicked
import com.example.data.remote.signOutGoogle
import com.example.ui.components.ChatWallpaperBackground
import com.example.ui.components.ChatWallpaperPresets
import com.example.ui.components.ControlSectionDialog
import com.example.ui.components.GlassBackdrop
import com.example.ui.components.LanguagePickerDialog
import com.example.ui.components.PeerAvatar
import com.example.ui.components.WallpaperPickerDialog
import com.example.ui.components.glassCardBorder
import com.example.ui.components.glassCardColors
import com.example.ui.components.glassCardElevation
import com.example.ui.components.glassScaffoldContainerColor
import com.example.ui.i18n.SupportedLanguages
import com.example.ui.i18n.appStr
import com.example.ui.theme.AppThemeOptions
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    profile: UserProfile,
    currentUser: FirebaseUser?,
    isEmailVerified: Boolean,
    isCheckingVerification: Boolean,
    localKeyFingerprint: String,
    onOpenProfile: () -> Unit,
    onSelectAppTheme: (String) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    onChangeLanguage: (String) -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onToggleAutoAcceptKnownPeers: (Boolean) -> Unit,
    onSendVerificationEmail: ((Boolean, String?) -> Unit) -> Unit,
    onRefreshVerificationStatus: ((Boolean) -> Unit) -> Unit,
    onClearAllHistory: () -> Unit,
    onSignedOut: () -> Unit = {},
    onUnlinkedLogout: () -> Unit = {},
    onGrantBorder: (String, String) -> Unit = { _, _ -> },
    onGrantBadge: (String, String) -> Unit = { _, _ -> },
    onBanUser: (String, String, Long, String, String) -> Unit = { _, _, _, _, _ -> },
    onUnbanUser: (String) -> Unit = {},
    onSearchUsers: suspend (String) -> Result<List<DirectoryUser>> = { Result.success(emptyList()) },
    onPickWallpaperUri: (Uri) -> Unit = {},
    onSelectWallpaperPreset: (String) -> Unit = {},
    onChangeWallpaperDim: (Float) -> Unit = {},
    onClearWallpaper: () -> Unit = {},
    reportLogs: List<UserReportDoc> = emptyList(),
    bannedUsers: List<com.example.data.remote.BannedUserDoc> = emptyList(),
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var showClearConfirm by remember { mutableStateOf(false) }
    var showUnlinkedLogoutWarning by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showControlCenter by remember { mutableStateOf(false) }
    var showWallpaperDialog by remember { mutableStateOf(false) }

    val signedOutMsg = appStr(R.string.logout_linked_done)
    val unlinkedLoggedOutMsg = appStr(R.string.logout_unlinked_done)
    val clearedMsg = appStr(R.string.profile_cleared_snackbar)
    val notifEnabledMsg = appStr(R.string.profile_notif_enabled_msg)
    val notifDeniedMsg = appStr(R.string.profile_notif_denied_msg)
    val emailSentMsg = appStr(R.string.email_verify_sent_msg)
    val emailVerifiedToast = appStr(R.string.email_verify_confirmed_msg)
    val emailNotYetToast = appStr(R.string.email_verify_pending_msg)

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            onToggleNotifications(granted)
            scope.launch {
                snackbarHostState.showSnackbar(if (granted) notifEnabledMsg else notifDeniedMsg)
            }
        },
    )

    val currentLang = remember(profile.appLanguageTag) {
        SupportedLanguages.findByTag(profile.appLanguageTag.ifBlank { SupportedLanguages.systemDefaultOrFallback() })
    }
    val hasVipAccess = AvatarBordersCatalog.isDiamondVipEmail(currentUser?.email) ||
        AvatarBordersCatalog.isDiamondVipEmail(profile.nickname) ||
        profile.isVipAdmin

    val wallpaperLabel = when {
        profile.chatWallpaperPreset == "photo" && !profile.chatWallpaperPath.isNullOrBlank() ->
            appStr(R.string.settings_wallpaper_custom)
        else -> ChatWallpaperPresets.find(profile.chatWallpaperPreset)?.label
            ?: appStr(R.string.settings_wallpaper_default)
    }

    GlassBackdrop(modifier = modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = glassScaffoldContainerColor(),
            snackbarHost = { SnackbarHost(snackbarHostState) },
        ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 36.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = appStr(R.string.settings_title),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = appStr(R.string.settings_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    PeerAvatar(
                        displayName = profile.nickname.ifBlank { "You" },
                        colorIndex = profile.avatarColorIndex,
                        size = 44.dp,
                        borderId = profile.avatarBorderId,
                        photoPath = profile.avatarPhotoPath,
                        thumbnailBase64 = profile.avatarThumbnailBase64,
                        isOnline = true,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onOpenProfile)
                            .testTag("header_profile_button"),
                    )
                }
            }

            // Section 1: Appearance (Theme Swatches + Custom Chat Wallpaper + Dynamic Color)
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = glassCardColors(),
                    border = glassCardBorder(),
                    elevation = glassCardElevation(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("theme_color_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Palette,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = appStr(R.string.settings_section_appearance),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = appStr(R.string.settings_theme_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AppThemeOptions.forEach { option ->
                                val isSelected = profile.appTheme.equals(option.id, ignoreCase = true)
                                Surface(
                                    shape = RoundedCornerShape(100.dp),
                                    color = if (isSelected) {
                                        option.primaryColor.copy(alpha = 0.16f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                    },
                                    border = if (isSelected) {
                                        BorderStroke(1.75.dp, option.primaryColor)
                                    } else null,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(100.dp))
                                        .clickable { onSelectAppTheme(option.id) }
                                        .testTag("theme_option_${option.id}"),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .background(option.primaryColor),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (isSelected) {
                                                Icon(
                                                    imageVector = Icons.Filled.Check,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(13.dp),
                                                )
                                            }
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = option.name,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        // Chat Wallpaper Row
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { showWallpaperDialog = true }
                                .padding(vertical = 4.dp)
                                .testTag("settings_wallpaper_button"),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.size(42.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    ChatWallpaperBackground(
                                        wallpaperPath = profile.chatWallpaperPath,
                                        preset = profile.chatWallpaperPreset,
                                        dimAlpha = profile.chatWallpaperDim,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    Icon(
                                        imageVector = Icons.Filled.Wallpaper,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = appStr(R.string.settings_wallpaper_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = wallpaperLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(
                                imageVector = Icons.Filled.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = appStr(R.string.profile_dynamic_color_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = appStr(R.string.profile_dynamic_color_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = profile.dynamicColor,
                                    onCheckedChange = onToggleDynamicColor,
                                    modifier = Modifier.testTag("settings_dynamic_color_switch"),
                                )
                            }
                        }
                    }
                }
            }

            // Section 2: Grouped Chat & Preferences Card
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = glassCardColors(),
                    border = glassCardBorder(),
                    elevation = glassCardElevation(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = appStr(R.string.settings_section_preferences),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )

                        // Language Picker Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showLanguageDialog = true }
                                .padding(vertical = 4.dp)
                                .testTag("profile_language_card"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Translate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = appStr(R.string.lang_current_label),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = appStr(R.string.lang_change_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(100.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Text(
                                    text = "${currentLang.flagEmoji} ${currentLang.nativeName}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        // Notifications Toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = appStr(R.string.profile_notifications_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = appStr(R.string.profile_notifications_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = profile.notificationsEnabled,
                                onCheckedChange = { wantEnabled ->
                                    if (wantEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        val hasPerm = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.POST_NOTIFICATIONS,
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (!hasPerm) {
                                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            return@Switch
                                        }
                                    }
                                    onToggleNotifications(wantEnabled)
                                },
                                modifier = Modifier.testTag("profile_notifications_switch"),
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        // Auto-Accept Known Peers Toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Link,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = appStr(R.string.settings_auto_accept_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = appStr(R.string.settings_auto_accept_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = profile.autoAcceptKnownPeers,
                                onCheckedChange = onToggleAutoAcceptKnownPeers,
                                modifier = Modifier.testTag("settings_auto_accept_switch"),
                            )
                        }
                    }
                }
            }

            // Section 3: Relay Account, Worldwide Info & Crypto Security
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = glassCardColors(),
                    border = glassCardBorder(),
                    elevation = glassCardElevation(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Cloud,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = appStr(R.string.profile_account_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                            )
                            if (currentUser != null) {
                                Surface(
                                    shape = RoundedCornerShape(100.dp),
                                    color = if (isEmailVerified) {
                                        MaterialTheme.colorScheme.tertiaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.errorContainer
                                    },
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    ) {
                                        Icon(
                                            imageVector = if (isEmailVerified) Icons.Filled.CheckCircle else Icons.Filled.MarkEmailRead,
                                            contentDescription = null,
                                            tint = if (isEmailVerified) {
                                                MaterialTheme.colorScheme.onTertiaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onErrorContainer
                                            },
                                            modifier = Modifier.size(13.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = if (isEmailVerified) {
                                                appStr(R.string.email_verified_badge)
                                            } else {
                                                appStr(R.string.email_unverified_badge)
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isEmailVerified) {
                                                MaterialTheme.colorScheme.onTertiaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onErrorContainer
                                            },
                                        )
                                    }
                                }
                            }
                        }

                        if (currentUser != null) {
                            Text(
                                text = appStr(
                                    R.string.profile_signed_in_as,
                                    currentUser.displayName ?: "Google",
                                    currentUser.email ?: currentUser.uid.take(8),
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                if (!isEmailVerified) {
                                    FilledTonalButton(
                                        enabled = !isCheckingVerification,
                                        onClick = {
                                            onSendVerificationEmail { ok, err ->
                                                scope.launch {
                                                    snackbarHostState.showSnackbar(
                                                        if (ok) emailSentMsg else (err ?: emailNotYetToast)
                                                    )
                                                }
                                            }
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("profile_send_verification_email_button"),
                                    ) {
                                        Icon(Icons.Filled.MarkEmailRead, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(appStr(R.string.email_verify_send_btn))
                                    }
                                }
                                OutlinedButton(
                                    enabled = !isCheckingVerification,
                                    onClick = {
                                        onRefreshVerificationStatus { verified ->
                                            scope.launch {
                                                snackbarHostState.showSnackbar(
                                                    if (verified) emailVerifiedToast else emailNotYetToast
                                                )
                                            }
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("profile_refresh_verification_button"),
                                ) {
                                    if (isCheckingVerification) {
                                        CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp)
                                    } else {
                                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Text(appStr(R.string.email_verify_check_btn))
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    // Email is already linked — sign out immediately without any warning dialog
                                    signOutGoogle(
                                        credentialManager = credentialManager,
                                        scope = scope,
                                        onSignOutComplete = {
                                            onSignedOut()
                                            scope.launch { snackbarHostState.showSnackbar(signedOutMsg) }
                                        },
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("profile_google_signout_button"),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(appStr(R.string.logout_btn_label))
                            }
                        } else {
                            Text(
                                text = appStr(R.string.profile_not_signed_in_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedButton(
                                onClick = { showUnlinkedLogoutWarning = true },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("settings_logout_unlinked_button"),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(appStr(R.string.logout_btn_label))
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Public, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = appStr(R.string.profile_worldwide_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = appStr(R.string.profile_worldwide_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = appStr(R.string.profile_identity_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                if (currentUser != null && profile.userNumber.isNotBlank()) {
                                    Text(
                                        text = appStr(R.string.dual_uid_online_label, profile.userNumber),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.testTag("settings_online_uid_text"),
                                    )
                                }
                                if (currentUser != null && profile.nearbyShortUid.isNotBlank()) {
                                    Text(
                                        text = appStr(R.string.dual_uid_nearby_label, profile.nearbyShortUid),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.testTag("settings_nearby_uid_text"),
                                    )
                                }
                                Text(
                                    text = appStr(R.string.profile_peer_id, profile.peerUuid.take(18)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (localKeyFingerprint.isNotBlank()) {
                                    Text(
                                        text = appStr(R.string.profile_e2ee_key_id, localKeyFingerprint),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.testTag("profile_e2ee_fingerprint"),
                                    )
                                }
                            }
                            if (localKeyFingerprint.isNotBlank()) {
                                IconButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(localKeyFingerprint))
                                        scope.launch { snackbarHostState.showSnackbar("Safety key copied") }
                                    },
                                ) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = appStr(R.string.action_copy), modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = { showClearConfirm = true },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("clear_all_history_button"),
                        ) {
                            Icon(Icons.Filled.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(appStr(R.string.profile_clear_history_btn))
                        }
                    }
                }
            }

            // VIP Admin Control Center Card
            if (hasVipAccess) {
                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = glassCardColors(accent = true),
                        border = glassCardBorder(isSelected = true),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_control_center_card"),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(42.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Filled.AdminPanelSettings,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(24.dp),
                                        )
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "VIP Admin Control Center",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "Exclusive access · eyediamond89 & akujeramitambahjordan",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            Button(
                                onClick = { showControlCenter = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("open_admin_control_button"),
                            ) {
                                Icon(Icons.Filled.AdminPanelSettings, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Open Control Section & Logs")
                            }
                        }
                    }
                }
            }

            // Developer Credits Card
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = glassCardColors(isSelected = true),
                    border = glassCardBorder(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_credits_card"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(40.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Code,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = appStr(R.string.profile_credits_title),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            Text(
                                text = appStr(R.string.profile_credits_body),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }
        }
    }

    if (showLanguageDialog) {
        LanguagePickerDialog(
            currentLanguageTag = profile.appLanguageTag,
            onSelect = { tag ->
                showLanguageDialog = false
                onChangeLanguage(tag)
            },
            onDismiss = { showLanguageDialog = false },
        )
    }

    if (showWallpaperDialog) {
        WallpaperPickerDialog(
            currentPath = profile.chatWallpaperPath,
            currentPreset = profile.chatWallpaperPreset,
            currentDim = profile.chatWallpaperDim,
            onPickPhotoUri = onPickWallpaperUri,
            onSelectPreset = onSelectWallpaperPreset,
            onChangeDim = onChangeWallpaperDim,
            onClearWallpaper = onClearWallpaper,
            onDismiss = { showWallpaperDialog = false },
        )
    }

    if (showClearConfirm) {
        Dialog(
            onDismissRequest = { showClearConfirm = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("clear_history_fullscreen_dialog"),
                color = MaterialTheme.colorScheme.background,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        IconButton(onClick = { showClearConfirm = false }) {
                            Icon(Icons.Filled.Close, contentDescription = appStr(R.string.action_cancel))
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.size(72.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteForever,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(36.dp),
                                )
                            }
                        }
                        Text(
                            text = appStr(R.string.profile_clear_confirm_title),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = appStr(R.string.profile_clear_confirm_desc),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        OutlinedButton(
                            onClick = { showClearConfirm = false },
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp),
                        ) {
                            Text(appStr(R.string.action_cancel))
                        }
                        Button(
                            onClick = {
                                showClearConfirm = false
                                onClearAllHistory()
                                scope.launch { snackbarHostState.showSnackbar(clearedMsg) }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("confirm_clear_history_button"),
                        ) {
                            Text(appStr(R.string.profile_clear_confirm_btn))
                        }
                    }
                }
            }
        }
    }

    if (showUnlinkedLogoutWarning) {
        Dialog(
            onDismissRequest = { showUnlinkedLogoutWarning = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("unlinked_logout_warning_dialog"),
                color = MaterialTheme.colorScheme.background,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.size(64.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Logout,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(30.dp),
                                    )
                                }
                            }
                            Text(
                                text = appStr(R.string.logout_unlinked_title),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = appStr(R.string.logout_unlinked_warning),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(4.dp))
                            Button(
                                onClick = {
                                    showUnlinkedLogoutWarning = false
                                    onGoogleSignInClicked(
                                        context = context,
                                        credentialManager = credentialManager,
                                        onAuthSuccess = {
                                            scope.launch {
                                                snackbarHostState.showSnackbar("Email linked! Your profile is now backed up.")
                                            }
                                        },
                                        onAuthError = { err ->
                                            scope.launch { snackbarHostState.showSnackbar(err) }
                                        },
                                        scope = scope,
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("logout_link_email_button"),
                            ) {
                                Text(appStr(R.string.logout_link_email_btn))
                            }
                            Button(
                                onClick = {
                                    showUnlinkedLogoutWarning = false
                                    onUnlinkedLogout()
                                    scope.launch { snackbarHostState.showSnackbar(unlinkedLoggedOutMsg) }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("logout_confirm_clear_button"),
                            ) {
                                Text(appStr(R.string.logout_unlinked_confirm))
                            }
                            OutlinedButton(
                                onClick = { showUnlinkedLogoutWarning = false },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("logout_cancel_button"),
                            ) {
                                Text(appStr(R.string.action_cancel))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showControlCenter) {
        ControlSectionDialog(
            reportLogs = reportLogs,
            bannedUsers = bannedUsers,
            onGrantBorder = { targetNum, borderId ->
                onGrantBorder(targetNum, borderId)
                scope.launch {
                    snackbarHostState.showSnackbar("Border grant request sent for #$targetNum")
                }
            },
            onGrantBadge = { targetNum, badgeId ->
                onGrantBadge(targetNum, badgeId)
                scope.launch {
                    snackbarHostState.showSnackbar("Badge grant request sent for #$targetNum")
                }
            },
            onBanUser = { targetId, reason, durationMs, adminNotes, bannedUserNumber ->
                onBanUser(targetId, reason, durationMs, adminNotes, bannedUserNumber)
                scope.launch {
                    snackbarHostState.showSnackbar("Ban request sent for $targetId")
                }
            },
            onUnbanUser = { banId ->
                onUnbanUser(banId)
                scope.launch {
                    snackbarHostState.showSnackbar("User unbanned")
                }
            },
            onSearchUsers = onSearchUsers,
            onDismiss = { showControlCenter = false },
        )
    }
}
