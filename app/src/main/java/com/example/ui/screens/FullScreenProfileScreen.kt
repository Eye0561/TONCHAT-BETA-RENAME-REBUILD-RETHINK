package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Panorama
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.preferences.AnimatedBannerCatalog
import com.example.data.preferences.AvatarBordersCatalog
import com.example.data.preferences.UserProfile
import com.example.data.remote.DirectoryUser
import com.example.data.remote.UserReportDoc
import com.example.ui.components.AnimatedProfileBanner
import com.example.ui.components.AvatarColorPickerRow
import com.example.ui.components.BadgeChipsRow
import com.example.ui.components.BorderGalleryDialog
import com.example.ui.components.ControlSectionDialog
import com.example.ui.components.CropAspect
import com.example.ui.components.ImageCropperDialog
import com.example.ui.components.PeerAvatar
import com.example.ui.components.PhotoViewerDialog
import com.example.ui.components.ProfileViewDialog
import com.example.ui.components.ProfileViewPayload
import com.example.ui.i18n.appStr
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.launch

private val GenderOptions = listOf("Prefer not to say", "Male", "Female", "Non-binary")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FullScreenProfileScreen(
    profile: UserProfile,
    currentUser: FirebaseUser?,
    isEmailVerified: Boolean,
    localKeyFingerprint: String,
    reportLogs: List<UserReportDoc>,
    bannedUsers: List<com.example.data.remote.BannedUserDoc> = emptyList(),
    onSaveProfile: (nickname: String, borderId: String, colorIndex: Int) -> Unit,
    onSelectBorder: (String) -> Unit,
    onSaveCroppedAvatar: (Bitmap) -> Unit,
    onClearPhoto: () -> Unit,
    onSaveCroppedBanner: (Bitmap) -> Unit,
    onClearBanner: () -> Unit,
    onUpdateAnimatedBannerStyle: (String) -> Unit = {},
    onUpdateBio: (String) -> Unit,
    onUpdateSocialLink: (String) -> Unit,
    onUpdateGender: (String) -> Unit,
    onGrantBorder: (String, String) -> Unit,
    onGrantBadge: (String, String) -> Unit,
    onBanUser: (String, String, Long, String, String) -> Unit = { _, _, _, _, _ -> },
    onSearchUsersForAdmin: suspend (String) -> Result<List<DirectoryUser>> = { Result.success(emptyList()) },
    onUnbanUser: (String) -> Unit = {},
    onDismiss: () -> Unit,
) {
    BackHandler(onBack = onDismiss)

    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var nickname by remember(profile.nickname) { mutableStateOf(profile.nickname) }
    var bio by remember(profile.bio) { mutableStateOf(profile.bio) }
    var socialLink by remember(profile.socialLink) { mutableStateOf(profile.socialLink) }
    var gender by remember(profile.gender) { mutableStateOf(profile.gender) }
    var selectedBorder by remember(profile.avatarBorderId) { mutableStateOf(profile.avatarBorderId) }
    var selectedColor by remember(profile.avatarColorIndex) { mutableIntStateOf(profile.avatarColorIndex) }
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Edit Profile, 1 = Borders & Quests
    var showSelfProfileView by remember { mutableStateOf(false) }
    var showControlCenter by remember { mutableStateOf(false) }
    var showBorderGallery by remember { mutableStateOf(false) }
    var photoViewerTarget by remember { mutableStateOf<String?>(null) }

    var pendingAvatarCropUri by remember { mutableStateOf<Uri?>(null) }
    var pendingBannerCropUri by remember { mutableStateOf<Uri?>(null) }

    val defaultNickname = appStr(R.string.onboarding_default_name)
    val savedMsg = appStr(R.string.profile_saved_snackbar)
    val copiedMsg = appStr(R.string.copied_user_number)
    val displayName = nickname.ifBlank { defaultNickname }

    val avatarPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri -> if (uri != null) pendingAvatarCropUri = uri },
    )

    val bannerPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri -> if (uri != null) pendingBannerCropUri = uri },
    )

    val hasVipAccess = AvatarBordersCatalog.isDiamondVipEmail(currentUser?.email) ||
        AvatarBordersCatalog.isDiamondVipEmail(profile.nickname) ||
        profile.isVipAdmin

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("fullscreen_profile_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("fullscreen_profile_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = appStr(R.string.chat_back_cd),
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = appStr(R.string.profile_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = appStr(R.string.profile_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                actions = {
                    FilledTonalButton(
                        onClick = { showSelfProfileView = true },
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .testTag("profile_view_card_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Person,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(appStr(R.string.profile_view_btn))
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 36.dp),
        ) {
            // Compact Hero Header Card with Floating Avatar & Banner Controls
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(152.dp)
                                .clickable { photoViewerTarget = "banner" },
                        ) {
                            AnimatedProfileBanner(
                                styleId = profile.animatedBannerStyle,
                                colorIndex = selectedColor,
                                bannerPath = profile.bannerPhotoPath,
                                bannerThumbnailBase64 = profile.bannerThumbnailBase64,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(10.dp),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(100.dp),
                                    color = Color.Black.copy(alpha = 0.56f),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(100.dp))
                                        .clickable {
                                            bannerPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        }
                                        .testTag("profile_pick_banner_button"),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Panorama,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(15.dp),
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            text = appStr(R.string.profile_change_banner),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                        )
                                    }
                                }
                                if (!profile.bannerPhotoPath.isNullOrBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(100.dp),
                                        color = Color.Black.copy(alpha = 0.56f),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(100.dp))
                                            .clickable(onClick = onClearBanner)
                                            .testTag("profile_clear_banner_button"),
                                    ) {
                                        Text(
                                            text = appStr(R.string.profile_remove_banner),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                        ) {
                            Box(modifier = Modifier.offset(y = (-42).dp)) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surface)
                                        .padding(4.dp)
                                        .clickable {
                                            photoViewerTarget = "avatar"
                                        }
                                        .testTag("profile_avatar_view_fullscreen"),
                                ) {
                                    PeerAvatar(
                                        displayName = displayName,
                                        colorIndex = selectedColor,
                                        size = 88.dp,
                                        borderId = selectedBorder,
                                        photoPath = profile.avatarPhotoPath,
                                        isOnline = true,
                                    )
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            avatarPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        }
                                        .testTag("profile_pick_photo_button"),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Filled.AddAPhoto,
                                            contentDescription = appStr(R.string.profile_change_photo),
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(15.dp),
                                        )
                                    }
                                }
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.offset(y = (-24).dp),
                            ) {
                                if (!profile.avatarPhotoPath.isNullOrBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(100.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(100.dp))
                                            .clickable(onClick = onClearPhoto)
                                            .testTag("profile_clear_photo_button"),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.DeleteOutline,
                                                contentDescription = null,
                                                modifier = Modifier.size(14.dp),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = appStr(R.string.profile_remove_photo),
                                                style = MaterialTheme.typography.labelSmall,
                                            )
                                        }
                                    }
                                }
                                if (profile.userNumber.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(100.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(100.dp))
                                            .clickable {
                                                clipboard.setText(AnnotatedString(profile.userNumber))
                                                scope.launch { snackbarHostState.showSnackbar(copiedMsg) }
                                            }
                                            .testTag("profile_copy_user_number_button"),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                        ) {
                                            Text(
                                                text = if (currentUser != null) "Online #${profile.userNumber}" else "#${profile.userNumber}",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.testTag("profile_user_number_value"),
                                            )
                                            Spacer(Modifier.width(5.dp))
                                            Icon(
                                                imageVector = Icons.Filled.ContentCopy,
                                                contentDescription = appStr(R.string.action_copy),
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(14.dp),
                                            )
                                        }
                                    }
                                }
                                if (currentUser != null && profile.nearbyShortUid.isNotBlank()) {
                                    val copiedNearbyMsg = appStr(R.string.copied_nearby_uid)
                                    Surface(
                                        shape = RoundedCornerShape(100.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(100.dp))
                                            .clickable {
                                                clipboard.setText(AnnotatedString(profile.nearbyShortUid))
                                                scope.launch { snackbarHostState.showSnackbar(copiedNearbyMsg) }
                                            }
                                            .testTag("profile_copy_nearby_uid_button"),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        ) {
                                            Text(
                                                text = "Nearby ${profile.nearbyShortUid}",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.testTag("profile_nearby_uid_value"),
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Icon(
                                                imageVector = Icons.Filled.ContentCopy,
                                                contentDescription = appStr(R.string.action_copy),
                                                tint = MaterialTheme.colorScheme.secondary,
                                                modifier = Modifier.size(13.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .offset(y = (-24).dp)
                                .padding(horizontal = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = displayName,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (hasVipAccess) {
                                Surface(
                                    shape = RoundedCornerShape(100.dp),
                                    color = Color(0xFF0EA5E9).copy(alpha = 0.16f),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Diamond,
                                            contentDescription = null,
                                            tint = Color(0xFF0284C7),
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            text = appStr(R.string.vip_all_unlocked_badge),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF0284C7),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Segmented Tab Strip
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    FilterChip(
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        label = {
                            Text(
                                text = appStr(R.string.profile_tab_edit),
                                fontWeight = FontWeight.SemiBold,
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Filled.Person, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("profile_tab_identity"),
                    )
                    FilterChip(
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        label = {
                            Text(
                                text = "${appStr(R.string.profile_tab_borders)} (${profile.unlockedBorderIds.size}/${AvatarBordersCatalog.allBorders.size})",
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("profile_tab_borders"),
                    )
                }
            }

            if (activeTab == 0) {
                // Identity Editor Card
                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            OutlinedTextField(
                                value = nickname,
                                onValueChange = { nickname = it.take(28) },
                                label = { Text(appStr(R.string.profile_nickname_label)) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("profile_nickname_input"),
                            )

                            OutlinedTextField(
                                value = bio,
                                onValueChange = { bio = it.take(160) },
                                label = { Text("Bio / Status") },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("profile_bio_input"),
                                minLines = 2,
                            )

                            OutlinedTextField(
                                value = socialLink,
                                onValueChange = { socialLink = it.take(120) },
                                label = { Text("Social Media Link (Instagram, X, Website)") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("profile_social_input"),
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Gender",
                                    style = MaterialTheme.typography.labelLarge,
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    GenderOptions.forEach { option ->
                                        FilterChip(
                                            selected = gender.equals(option, ignoreCase = true),
                                            onClick = { gender = option },
                                            label = { Text(option) },
                                        )
                                    }
                                }
                                OutlinedTextField(
                                    value = gender,
                                    onValueChange = { gender = it.take(32) },
                                    label = { Text("Custom Gender") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("profile_gender_input"),
                                )
                            }

                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(appStr(R.string.onboarding_accent_color), style = MaterialTheme.typography.labelLarge)
                                AvatarColorPickerRow(
                                    selectedIndex = selectedColor,
                                    onSelect = { selectedColor = it },
                                )
                            }

                            Button(
                                onClick = {
                                    onSaveProfile(
                                        nickname.trim().ifBlank { defaultNickname },
                                        selectedBorder,
                                        selectedColor,
                                    )
                                    onUpdateBio(bio)
                                    onUpdateSocialLink(socialLink)
                                    onUpdateGender(gender)
                                    scope.launch { snackbarHostState.showSnackbar(savedMsg) }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("profile_save_button"),
                            ) {
                                Icon(Icons.Filled.Check, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(appStr(R.string.profile_save_btn))
                            }
                        }
                    }
                }

                // Earned Badges Card
                if (profile.earnedBadgeIds.isNotEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "Earned Badges (${profile.earnedBadgeIds.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                )
                                BadgeChipsRow(badgeIds = profile.earnedBadgeIds)
                            }
                        }
                    }
                }

                // VIP Admin Control Center Card
                if (hasVipAccess) {
                    item {
                        Card(
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            ),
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
            } else {
                // Tab 1: 12 Collectible Borders & Quests
                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_borders_quests_card"),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = appStr(R.string.borders_section_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = appStr(R.string.borders_section_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            // Compact Animated Background Picker
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = appStr(R.string.banner_anim_section_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = appStr(R.string.banner_anim_section_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    AnimatedBannerCatalog.allBanners.forEach { animSpec ->
                                        val isActive = profile.animatedBannerStyle == animSpec.id
                                        FilterChip(
                                            selected = isActive,
                                            onClick = { onUpdateAnimatedBannerStyle(animSpec.id) },
                                            label = { Text(appStr(animSpec.nameRes)) },
                                            modifier = Modifier.testTag("animated_banner_chip_${animSpec.id}"),
                                        )
                                    }
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "Featured Borders",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                FilledTonalButton(
                                    onClick = { showBorderGallery = true },
                                    modifier = Modifier.testTag("borders_more_button"),
                                ) {
                                    Text("${appStr(R.string.borders_more_btn)} (${AvatarBordersCatalog.allBorders.size})")
                                }
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                AvatarBordersCatalog.allBorders.take(6).forEach { spec ->
                                    val unlocked = spec.id in profile.unlockedBorderIds
                                    val isSelected = spec.id == selectedBorder
                                    val isVipUnlocked = spec.isExclusiveVip && unlocked

                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(
                                                when {
                                                    isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                                                    isVipUnlocked -> Color(0xFF0EA5E9).copy(alpha = 0.14f)
                                                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                                }
                                            )
                                            .then(
                                                if (isSelected) {
                                                    Modifier.border(
                                                        1.5.dp,
                                                        MaterialTheme.colorScheme.primary,
                                                        RoundedCornerShape(16.dp),
                                                    )
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .clickable {
                                                if (unlocked) {
                                                    selectedBorder = spec.id
                                                    onSelectBorder(spec.id)
                                                } else {
                                                    scope.launch {
                                                        snackbarHostState.showSnackbar(
                                                            context.getString(spec.unlockHintRes)
                                                        )
                                                    }
                                                }
                                            }
                                            .padding(horizontal = 10.dp, vertical = 10.dp)
                                            .testTag("border_option_${spec.id}"),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            PeerAvatar(
                                                displayName = displayName,
                                                colorIndex = selectedColor,
                                                size = 50.dp,
                                                borderId = spec.id,
                                                photoPath = profile.avatarPhotoPath,
                                            )
                                            if (!unlocked) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                                                    modifier = Modifier.align(Alignment.BottomEnd),
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Lock,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier
                                                            .padding(3.dp)
                                                            .size(12.dp),
                                                    )
                                                }
                                            }
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = appStr(spec.nameRes),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (isSelected || isVipUnlocked) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.EmojiEvents,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = appStr(R.string.quests_section_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                AvatarBordersCatalog.allQuests.forEach { quest ->
                                    val currentCount = quest.progressSelector(profile.questProgress)
                                    val completed = quest.rewardBorderId in profile.unlockedBorderIds ||
                                        currentCount >= quest.targetCount
                                    val progressFraction = (currentCount.toFloat() / quest.targetCount.toFloat()).coerceIn(0f, 1f)
                                    val rewardSpec = AvatarBordersCatalog.borderById(quest.rewardBorderId)

                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (completed) {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.38f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("quest_item_${quest.id}"),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = appStr(quest.titleRes),
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.SemiBold,
                                                    )
                                                    Text(
                                                        text = appStr(quest.descRes),
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                                Spacer(Modifier.width(8.dp))
                                                Surface(
                                                    shape = RoundedCornerShape(100.dp),
                                                    color = if (completed) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.surfaceVariant
                                                    },
                                                ) {
                                                    Text(
                                                        text = if (completed) {
                                                            appStr(R.string.quest_unlocked_chip, appStr(rewardSpec.nameRes))
                                                        } else {
                                                            "${currentCount.coerceAtMost(quest.targetCount)}/${quest.targetCount}"
                                                        },
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (completed) {
                                                            MaterialTheme.colorScheme.onPrimary
                                                        } else {
                                                            MaterialTheme.colorScheme.onSurfaceVariant
                                                        },
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                    )
                                                }
                                            }
                                            LinearProgressIndicator(
                                                progress = { if (completed) 1f else progressFraction },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(6.dp)
                                                    .clip(CircleShape),
                                            )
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

    val avatarUri = pendingAvatarCropUri
    if (avatarUri != null) {
        ImageCropperDialog(
            imageUri = avatarUri,
            aspect = CropAspect.AVATAR_1_1,
            title = appStr(R.string.crop_avatar_title),
            onDismiss = { pendingAvatarCropUri = null },
            onConfirmCropped = { bitmap ->
                pendingAvatarCropUri = null
                onSaveCroppedAvatar(bitmap)
                scope.launch { snackbarHostState.showSnackbar(savedMsg) }
            },
        )
    }

    val bannerUri = pendingBannerCropUri
    if (bannerUri != null) {
        ImageCropperDialog(
            imageUri = bannerUri,
            aspect = CropAspect.BANNER_16_9,
            title = appStr(R.string.crop_banner_title),
            onDismiss = { pendingBannerCropUri = null },
            onConfirmCropped = { bitmap ->
                pendingBannerCropUri = null
                onSaveCroppedBanner(bitmap)
                scope.launch { snackbarHostState.showSnackbar(savedMsg) }
            },
        )
    }

    if (showBorderGallery) {
        BorderGalleryDialog(
            profile = profile,
            displayName = displayName,
            selectedBorderId = selectedBorder,
            selectedColorIndex = selectedColor,
            onSelectBorder = { borderId ->
                selectedBorder = borderId
                onSelectBorder(borderId)
            },
            onLockedClick = { hintRes ->
                scope.launch {
                    snackbarHostState.showSnackbar(context.getString(hintRes))
                }
            },
            onDismiss = { showBorderGallery = false },
        )
    }

    if (photoViewerTarget != null) {
        val isBanner = photoViewerTarget == "banner"
        PhotoViewerDialog(
            title = if (isBanner) "$displayName · Banner" else displayName,
            photoPath = if (isBanner) profile.bannerPhotoPath else profile.avatarPhotoPath,
            thumbnailBase64 = if (isBanner) profile.bannerThumbnailBase64 else profile.avatarThumbnailBase64,
            fallbackColorIndex = selectedColor,
            onDismiss = { photoViewerTarget = null },
        )
    }

    if (showSelfProfileView) {
        ProfileViewDialog(
            payload = ProfileViewPayload(
                displayName = displayName,
                userNumber = profile.userNumber,
                email = currentUser?.email.orEmpty(),
                bio = bio,
                socialLink = socialLink,
                gender = gender,
                colorIndex = selectedColor,
                borderId = selectedBorder,
                earnedBadgeIds = profile.earnedBadgeIds,
                avatarPhotoPath = profile.avatarPhotoPath,
                bannerPhotoPath = profile.bannerPhotoPath,
                animatedBannerStyle = profile.animatedBannerStyle,
                isOnline = true,
                isInternet = currentUser != null,
                emailVerified = isEmailVerified,
                safetyFingerprint = localKeyFingerprint,
            ),
            onDismiss = { showSelfProfileView = false },
            onCopyNumber = {
                scope.launch { snackbarHostState.showSnackbar(copiedMsg) }
            },
        )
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
            onBanUser = { targetId, reason, durationMs, notes, userNum ->
                onBanUser(targetId, reason, durationMs, notes, userNum)
                scope.launch {
                    snackbarHostState.showSnackbar("Ban request sent for $targetId")
                }
            },
            onSearchUsers = onSearchUsersForAdmin,
            onUnbanUser = { banId ->
                onUnbanUser(banId)
                scope.launch {
                    snackbarHostState.showSnackbar("User unbanned")
                }
            },
            onDismiss = { showControlCenter = false },
        )
    }
}
