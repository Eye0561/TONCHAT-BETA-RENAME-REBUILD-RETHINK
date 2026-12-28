package com.example.ui.components

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Panorama
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.preferences.BorderIds
import com.example.ui.i18n.appStr
import kotlinx.coroutines.launch

data class GroupMemberItem(
    val id: String,
    val name: String,
    val userNumber: String = "",
    val role: String = "MEMBER", // OWNER, ADMIN, VIP, MEMBER
    val colorIndex: Int = 0,
    val borderId: String = BorderIds.CLASSIC,
    val badges: List<String> = emptyList(),
    val avatarThumbnailBase64: String? = null,
    val isMe: Boolean = false,
)

@Composable
fun GroupProfileDialog(
    groupTitle: String,
    roomCode: String?,
    colorIndex: Int,
    borderId: String,
    avatarThumbnailBase64: String? = null,
    bannerThumbnailBase64: String? = null,
    currentDescription: String = "",
    members: List<GroupMemberItem> = emptyList(),
    blockedMembers: List<GroupMemberItem> = emptyList(),
    canManageGroup: Boolean = true,
    onSaveDescription: (String) -> Unit = {},
    onSaveGroupAvatar: (Bitmap) -> Unit = {},
    onClearGroupAvatar: () -> Unit = {},
    onSaveGroupBanner: (Bitmap) -> Unit = {},
    onClearGroupBanner: () -> Unit = {},
    onUpdateMemberRole: (memberId: String, newRole: String) -> Unit = { _, _ -> },
    onBlockMember: (memberId: String) -> Unit = {},
    onUnblockMember: (memberId: String) -> Unit = {},
    onReportMember: ((memberId: String, memberName: String) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var descriptionText by remember(currentDescription) { mutableStateOf(currentDescription) }
    var isEditingDescription by remember { mutableStateOf(false) }
    var selectedMemberForRole by remember { mutableStateOf<GroupMemberItem?>(null) }
    var pendingAvatarUri by remember { mutableStateOf<Uri?>(null) }
    var pendingBannerUri by remember { mutableStateOf<Uri?>(null) }
    var photoViewerTarget by remember { mutableStateOf<String?>(null) }

    val avatarPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri -> if (uri != null) pendingAvatarUri = uri },
    )
    val bannerPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri -> if (uri != null) pendingBannerUri = uri },
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .testTag("group_profile_dialog"),
            color = MaterialTheme.colorScheme.background,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                ) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clickable { photoViewerTarget = "banner" },
                        ) {
                            ProfileBannerImage(
                                colorIndex = colorIndex,
                                bannerThumbnailBase64 = bannerThumbnailBase64,
                                modifier = Modifier.fillMaxSize(),
                            )
                            if (canManageGroup) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .statusBarsPadding()
                                        .padding(16.dp),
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
                                            .testTag("group_pick_banner_button"),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Panorama,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(15.dp),
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = appStr(R.string.group_change_banner),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                            )
                                        }
                                    }
                                    if (!bannerThumbnailBase64.isNullOrBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(100.dp),
                                            color = Color.Black.copy(alpha = 0.56f),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(100.dp))
                                                .clickable(onClick = onClearGroupBanner)
                                                .testTag("group_clear_banner_button"),
                                        ) {
                                            Text(
                                                text = appStr(R.string.profile_remove_banner),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                            )
                                        }
                                    }
                                }
                            }
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .statusBarsPadding()
                                    .padding(16.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.52f))
                                    .testTag("group_profile_close_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = appStr(R.string.action_cancel),
                                    tint = Color.White,
                                )
                            }
                        }
                    }

                    item {
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp),
                        ) {
                            Box(
                                modifier = Modifier.offset(y = (-52).dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.background)
                                        .padding(4.dp)
                                        .clickable {
                                            photoViewerTarget = "avatar"
                                        },
                                ) {
                                    PeerAvatar(
                                        displayName = groupTitle,
                                        colorIndex = colorIndex,
                                        size = 108.dp,
                                        borderId = borderId,
                                        thumbnailBase64 = avatarThumbnailBase64,
                                        isGroup = true,
                                    )
                                }
                                if (canManageGroup) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primary,
                                        tonalElevation = 2.dp,
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                avatarPickerLauncher.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            }
                                            .testTag("group_pick_photo_button"),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Filled.AddAPhoto,
                                                contentDescription = appStr(R.string.group_change_photo),
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                }
                            }

                            if (canManageGroup && !avatarThumbnailBase64.isNullOrBlank()) {
                                OutlinedButton(
                                    onClick = onClearGroupAvatar,
                                    modifier = Modifier
                                        .offset(y = (-34).dp)
                                        .testTag("group_clear_photo_button"),
                                ) {
                                    Text(appStr(R.string.profile_remove_photo))
                                }
                            }
                        }
                    }

                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .offset(y = (-36).dp)
                                .padding(horizontal = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = groupTitle,
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Groups,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "Group Room",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                    }
                                }
                            }

                            if (!roomCode.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.clickable {
                                        clipboard.setText(AnnotatedString(roomCode))
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Room code #$roomCode copied!")
                                        }
                                    },
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Lock,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "Room Code: #$roomCode",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Icon(
                                            imageVector = Icons.Filled.ContentCopy,
                                            contentDescription = appStr(R.string.action_copy),
                                            modifier = Modifier.size(14.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }

                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "Group Description",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        if (canManageGroup) {
                                            IconButton(
                                                onClick = { isEditingDescription = !isEditingDescription },
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .testTag("group_edit_description_button"),
                                            ) {
                                                Icon(
                                                    imageVector = if (isEditingDescription) Icons.Filled.Close else Icons.Filled.Edit,
                                                    contentDescription = "Edit Description",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        }
                                    }

                                    if (isEditingDescription && canManageGroup) {
                                        OutlinedTextField(
                                            value = descriptionText,
                                            onValueChange = { descriptionText = it.take(240) },
                                            label = { Text("Describe this group") },
                                            placeholder = { Text("Welcome to our encrypted group room!") },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("group_description_input"),
                                            maxLines = 4,
                                        )
                                        Button(
                                            onClick = {
                                                isEditingDescription = false
                                                onSaveDescription(descriptionText.trim())
                                                scope.launch {
                                                    snackbarHostState.showSnackbar("Group description saved!")
                                                }
                                            },
                                            modifier = Modifier
                                                .align(Alignment.End)
                                                .testTag("group_save_description_button"),
                                        ) {
                                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Save")
                                        }
                                    } else {
                                        Text(
                                            text = if (descriptionText.isNotBlank()) {
                                                descriptionText
                                            } else {
                                                "No description set yet. Owners and Admins can edit room guidelines."
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (descriptionText.isNotBlank()) {
                                                MaterialTheme.colorScheme.onSurface
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Room Members (${members.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                if (canManageGroup) {
                                    Text(
                                        text = "Tap member to manage role",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    if (members.isEmpty()) {
                        item {
                            Text(
                                text = "No active members recorded yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                            )
                        }
                    } else {
                        items(members, key = { it.id }) { member ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 1.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 4.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable(enabled = !member.isMe && canManageGroup) {
                                        selectedMemberForRole = member
                                    }
                                    .testTag("group_member_${member.id}"),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    PeerAvatar(
                                        displayName = member.name,
                                        colorIndex = member.colorIndex,
                                        size = 46.dp,
                                        borderId = member.borderId,
                                        thumbnailBase64 = member.avatarThumbnailBase64,
                                    )

                                    Spacer(Modifier.width(14.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            Text(
                                                text = member.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false),
                                            )
                                            CompactHeaderBadges(badgeIds = member.badges)
                                            if (member.isMe) {
                                                Text(
                                                    text = "(You)",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                            }
                                        }
                                        if (member.userNumber.isNotBlank()) {
                                            Text(
                                                text = "#${member.userNumber}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }

                                    Spacer(Modifier.width(6.dp))

                                    val roleColor = when (member.role) {
                                        "OWNER" -> Color(0xFFF59E0B)
                                        "ADMIN" -> Color(0xFF3B82F6)
                                        "VIP" -> Color(0xFF8B5CF6)
                                        else -> MaterialTheme.colorScheme.outline
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = roleColor.copy(alpha = 0.14f),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        ) {
                                            when (member.role) {
                                                "OWNER" -> Icon(Icons.Filled.Star, contentDescription = null, tint = roleColor, modifier = Modifier.size(14.dp))
                                                "ADMIN" -> Icon(Icons.Filled.Security, contentDescription = null, tint = roleColor, modifier = Modifier.size(14.dp))
                                                "VIP" -> Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = roleColor, modifier = Modifier.size(14.dp))
                                                else -> Icon(Icons.Filled.Person, contentDescription = null, tint = roleColor, modifier = Modifier.size(14.dp))
                                            }
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = member.role,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = roleColor,
                                            )
                                        }
                                    }

                                    if (!member.isMe && onReportMember != null) {
                                        IconButton(
                                            onClick = { onReportMember(member.id, member.name) },
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Report,
                                                contentDescription = appStr(R.string.action_report),
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (blockedMembers.isNotEmpty() && canManageGroup) {
                        item {
                            Text(
                                text = "${appStr(R.string.blocked_users_title)} (${blockedMembers.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 8.dp),
                            )
                        }
                        items(blockedMembers, key = { "blocked_${it.id}" }) { blocked ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 4.dp),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Block,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = blocked.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        if (blocked.userNumber.isNotBlank()) {
                                            Text(
                                                text = "#${blocked.userNumber}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            onUnblockMember(blocked.id)
                                            scope.launch {
                                                snackbarHostState.showSnackbar("Unblocked ${blocked.name}")
                                            }
                                        },
                                    ) {
                                        Text(appStr(R.string.unblock_user_btn))
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Spacer(Modifier.height(48.dp))
                    }
                }

                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 16.dp),
                )
            }
        }
    }

    val selected = selectedMemberForRole
    if (selected != null) {
        RoleManagementDialog(
            memberName = selected.name,
            memberNumber = selected.userNumber,
            currentRole = selected.role,
            isBlocked = false,
            onDismiss = { selectedMemberForRole = null },
            onUpdateRole = { newRole ->
                onUpdateMemberRole(selected.id, newRole)
                selectedMemberForRole = null
                scope.launch {
                    snackbarHostState.showSnackbar("Updated ${selected.name}'s role to $newRole")
                }
            },
            onBlockUser = {
                onBlockMember(selected.id)
                selectedMemberForRole = null
                scope.launch {
                    snackbarHostState.showSnackbar("Blocked ${selected.name} from group room")
                }
            },
        )
    }

    val avatarUri = pendingAvatarUri
    if (avatarUri != null) {
        ImageCropperDialog(
            imageUri = avatarUri,
            aspect = CropAspect.AVATAR_1_1,
            title = appStr(R.string.crop_avatar_title),
            onDismiss = { pendingAvatarUri = null },
            onConfirmCropped = { bitmap ->
                pendingAvatarUri = null
                onSaveGroupAvatar(bitmap)
                scope.launch {
                    snackbarHostState.showSnackbar("Group photo updated!")
                }
            },
        )
    }

    val bannerUri = pendingBannerUri
    if (bannerUri != null) {
        ImageCropperDialog(
            imageUri = bannerUri,
            aspect = CropAspect.BANNER_16_9,
            title = appStr(R.string.crop_banner_title),
            onDismiss = { pendingBannerUri = null },
            onConfirmCropped = { bitmap ->
                pendingBannerUri = null
                onSaveGroupBanner(bitmap)
                scope.launch {
                    snackbarHostState.showSnackbar("Group banner updated!")
                }
            },
        )
    }

    if (photoViewerTarget != null) {
        val isBanner = photoViewerTarget == "banner"
        PhotoViewerDialog(
            title = if (isBanner) "$groupTitle · Banner" else groupTitle,
            thumbnailBase64 = if (isBanner) bannerThumbnailBase64 else avatarThumbnailBase64,
            fallbackColorIndex = colorIndex,
            onDismiss = { photoViewerTarget = null },
        )
    }
}
