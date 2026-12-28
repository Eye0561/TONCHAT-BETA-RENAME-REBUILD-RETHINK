package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.ConversationType
import com.example.data.local.EphemeralPreset
import com.example.data.local.MessageEntity
import com.example.data.local.MessageStatus
import com.example.data.local.MessageType
import com.example.data.local.TransportMode
import com.example.data.preferences.AvatarBordersCatalog
import com.example.data.preferences.BorderIds
import com.example.media.VoiceAudioController
import com.example.media.VoicePlaybackState
import com.example.ui.components.CompactHeaderBadges
import com.example.ui.components.GroupMemberItem
import com.example.ui.components.GroupProfileDialog
import com.example.ui.components.PeerAvatar
import com.example.ui.components.ProfileViewDialog
import com.example.ui.components.ProfileViewPayload
import com.example.ui.components.ReportDialog
import com.example.ui.components.SafetyFingerprintDialog
import com.example.ui.components.StickerDrawerPanel
import com.example.ui.components.StickerMakerDialog
import com.example.ui.components.StickerMessageContent
import com.example.ui.components.ChatWallpaperBackground
import com.example.ui.components.WallpaperPickerDialog
import com.example.ui.i18n.LocalAppResources
import com.example.ui.i18n.appStr
import com.example.ui.state.NearChatViewModel
import com.example.ui.theme.LocalNearChatColors
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatDetailScreen(
    conversationId: String,
    viewModel: NearChatViewModel,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onOpenRadar: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val appResources = LocalAppResources.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val conversation by viewModel.observeConversation(conversationId)
        .collectAsStateWithLifecycle(initialValue = null)
    val messages by viewModel.observeMessages(conversationId)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val nowMillis by viewModel.clockTicker.collectAsStateWithLifecycle()
    val voiceRecordingState by viewModel.voiceRecordingState.collectAsStateWithLifecycle()
    val voicePlaybackState by viewModel.voicePlaybackState.collectAsStateWithLifecycle()

    var draftText by remember(conversationId) { mutableStateOf("") }
    var showEphemeralSheet by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showSafetyDialog by remember { mutableStateOf(false) }
    var showPeerProfile by remember { mutableStateOf(false) }
    var safetyFingerprint by remember { mutableStateOf<String?>(null) }
    var previewImagePath by remember { mutableStateOf<String?>(null) }
    var showStickerDrawer by remember { mutableStateOf(false) }
    var showStickerMaker by remember { mutableStateOf(false) }
    var reportTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    var pendingCallType by remember { mutableStateOf<String?>(null) }
    var showWallpaperDialog by remember { mutableStateOf(false) }
    var isLoadingOlderMessages by remember(conversationId) { mutableStateOf(false) }
    var canLoadOlderMessages by remember(conversationId) { mutableStateOf(true) }

    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val listState = rememberLazyListState()

    val holdMicHintMsg = appStr(R.string.voice_hold_hint)
    val micPermissionDeniedMsg = appStr(R.string.voice_permission_denied)
    val micUnavailableMsg = appStr(R.string.voice_record_error)
    val callPermissionMsg = appStr(R.string.call_permission_needed)

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            hasAudioPermission = granted
            scope.launch {
                snackbarHostState.showSnackbar(if (granted) holdMicHintMsg else micPermissionDeniedMsg)
            }
        },
    )

    val callPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
        onResult = { results ->
            val audioGranted = results[Manifest.permission.RECORD_AUDIO]
                ?: (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
            hasAudioPermission = audioGranted
            val reqType = pendingCallType
            pendingCallType = null
            if (reqType != null) {
                val cameraGranted = reqType != "VIDEO" ||
                    (results[Manifest.permission.CAMERA]
                        ?: (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED))
                if (audioGranted && cameraGranted) {
                    viewModel.startCall(conversationId, reqType)
                } else {
                    scope.launch { snackbarHostState.showSnackbar(callPermissionMsg) }
                }
            }
        },
    )

    val initiateCall: (String) -> Unit = { callType ->
        val audioOk = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        val cameraOk = callType != "VIDEO" || ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA,
        ) == PackageManager.PERMISSION_GRANTED
        if (audioOk && cameraOk) {
            viewModel.startCall(conversationId, callType)
        } else {
            pendingCallType = callType
            val needed = if (callType == "VIDEO") {
                arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
            } else {
                arrayOf(Manifest.permission.RECORD_AUDIO)
            }
            callPermissionLauncher.launch(needed)
        }
    }

    LaunchedEffect(conversationId, messages.size) {
        viewModel.markConversationRead(conversationId)
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    LaunchedEffect(uiState.relayStatusMessage) {
        val msg = uiState.relayStatusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.dismissRelayStatusMessage()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.questUnlockedEvent.collect { borderId ->
            val spec = AvatarBordersCatalog.borderById(borderId)
            val borderName = appResources.getString(spec.nameRes)
            snackbarHostState.showSnackbar(
                appResources.getString(R.string.quest_unlocked_banner, borderName)
            )
        }
    }

    LaunchedEffect(showSafetyDialog || showPeerProfile, conversationId) {
        if (showSafetyDialog || showPeerProfile) {
            safetyFingerprint = viewModel.computeSafetyFingerprint(conversationId)
        }
    }

    DisposableEffect(conversationId) {
        viewModel.setActiveConversation(conversationId)
        onDispose {
            viewModel.setActiveConversation(null)
            viewModel.onConversationClosed(conversationId)
        }
    }

    if (showBackButton) {
        BackHandler(onBack = onBack)
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri: Uri? ->
            if (uri != null) {
                viewModel.sendMediaAttachment(conversationId, uri, isImage = true)
            }
        },
    )

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri: Uri? ->
            if (uri != null) {
                viewModel.sendMediaAttachment(conversationId, uri, isImage = false)
            }
        },
    )

    val conv = conversation
    val isRoom = conv?.type == ConversationType.GROUP_ROOM
    val isInternet = conv?.transportMode == TransportMode.INTERNET
    val isConnected = when {
        conv == null -> false
        isInternet -> uiState.currentUser != null
        isRoom -> uiState.connectedSessions.isNotEmpty()
        else -> conv.peerUuid in uiState.onlinePeerUuids
    }
    val peerEntity = remember(uiState.peers, conv?.peerUuid) {
        uiState.peers.firstOrNull { it.peerUuid == conv?.peerUuid }
    }
    val peerSession = remember(uiState.connectedSessions, conv?.peerUuid, conv?.peerUserNumber) {
        uiState.connectedSessions.values.firstOrNull { session ->
            (conv?.peerUuid != null && session.peerUuid == conv.peerUuid) ||
                (!conv?.peerUserNumber.isNullOrBlank() && session.userNumber == conv?.peerUserNumber)
        }
    }
    val peerAvatarThumb = remember(conv?.avatarThumbnailBase64, peerEntity?.avatarThumbnailBase64, peerSession?.avatarBase64) {
        conv?.avatarThumbnailBase64
            ?: peerEntity?.avatarThumbnailBase64
            ?: peerSession?.avatarBase64
    }
    val peerBadges = remember(peerEntity?.badgesCsv, peerSession?.badges) {
        val fromEntity = peerEntity?.badgesCsv
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotBlank() }
            .orEmpty()
        val fromSession = peerSession?.badges.orEmpty()
        (fromEntity + fromSession).toSet()
    }
    val myBadges = remember(uiState.profile.earnedBadgeIds) {
        uiState.profile.earnedBadgeIds
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
                navigationIcon = {
                    if (showBackButton) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("chat_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = appStr(R.string.chat_back_cd),
                            )
                        }
                    }
                },
                title = {
                    if (conv != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showPeerProfile = true }
                                .padding(vertical = 2.dp, horizontal = 2.dp)
                                .testTag("chat_header_profile_button"),
                        ) {
                            PeerAvatar(
                                displayName = conv.title,
                                colorIndex = conv.avatarColorIndex,
                                size = 40.dp,
                                borderId = conv.avatarBorderId,
                                thumbnailBase64 = peerAvatarThumb,
                                isOnline = isConnected,
                                isGroup = isRoom,
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f, fill = false)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = conv.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    if (!isRoom && peerBadges.isNotEmpty()) {
                                        CompactHeaderBadges(badgeIds = peerBadges)
                                    }
                                }
                                Text(
                                    text = when {
                                        isInternet && isRoom && isConnected -> appStr(R.string.chat_e2ee_internet_room, conv.roomCode.orEmpty())
                                        isInternet && isConnected -> appStr(R.string.chat_e2ee_internet)
                                        isInternet -> appStr(R.string.chat_signin_to_send)
                                        isRoom && isConnected -> appStr(R.string.chat_room_peers, conv.roomCode.orEmpty(), uiState.connectedSessions.size)
                                        isRoom -> appStr(R.string.chat_room_no_peers, conv.roomCode.orEmpty())
                                        isConnected -> appStr(R.string.chat_connected_p2p)
                                        else -> appStr(R.string.chat_offline_saved)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isConnected) {
                                        LocalNearChatColors.current.connectedSignal
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                        }
                    } else {
                        Text(appStr(R.string.chat_conversation_fallback))
                    }
                },
                actions = {
                    if (conv != null) {
                        val ttl = conv.ephemeralTtlSeconds
                        IconButton(
                            onClick = { initiateCall("VOICE") },
                            modifier = Modifier.testTag("chat_voice_call_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Call,
                                contentDescription = appStr(R.string.voice_call_btn),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        IconButton(
                            onClick = { initiateCall("VIDEO") },
                            modifier = Modifier.testTag("chat_video_call_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Videocam,
                                contentDescription = appStr(R.string.video_call_btn),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { showMenu = true },
                                modifier = Modifier.testTag("chat_more_menu_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.MoreVert,
                                    contentDescription = appStr(R.string.chat_options_cd),
                                )
                            }
                            DropdownMenu(
                                expanded = showMenu,
                                onDismissRequest = { showMenu = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text(appStr(R.string.profile_view_btn)) },
                                    leadingIcon = { Icon(Icons.Filled.VerifiedUser, contentDescription = null) },
                                    onClick = {
                                        showMenu = false
                                        showPeerProfile = true
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(appStr(R.string.chat_menu_wallpaper)) },
                                    leadingIcon = { Icon(Icons.Filled.Wallpaper, contentDescription = null) },
                                    onClick = {
                                        showMenu = false
                                        showWallpaperDialog = true
                                    },
                                )
                                DropdownMenuItem(
                                    text = {
                                        val ttlSuffix = if (ttl != EphemeralPreset.OFF) {
                                            " (${EphemeralPreset.label(ttl)})"
                                        } else {
                                            ""
                                        }
                                        Text("${appStr(R.string.chat_menu_timer)}$ttlSuffix")
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Filled.Timer,
                                            contentDescription = null,
                                            tint = if (ttl != EphemeralPreset.OFF) {
                                                LocalNearChatColors.current.ephemeralAccent
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                        )
                                    },
                                    onClick = {
                                        showMenu = false
                                        showEphemeralSheet = true
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(appStr(R.string.chat_menu_safety)) },
                                    leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                                    onClick = {
                                        showMenu = false
                                        showSafetyDialog = true
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(appStr(R.string.action_report)) },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Filled.Report,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                        )
                                    },
                                    onClick = {
                                        showMenu = false
                                        reportTarget = (conv.peerUuid ?: conv.conversationId) to conv.title
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(appStr(R.string.chat_menu_delete)) },
                                    leadingIcon = { Icon(Icons.Filled.DeleteOutline, contentDescription = null) },
                                    onClick = {
                                        showMenu = false
                                        showDeleteConfirm = true
                                    },
                                )
                            }
                        }
                    }
                },
            )
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .navigationBarsPadding()
                    .imePadding(),
            ) {
                if (conv != null && !isConnected) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (!isInternet) {
                                    Modifier.clickable { onOpenRadar() }
                                } else {
                                    Modifier
                                }
                            )
                            .testTag("chat_offline_banner"),
                    ) {
                        Text(
                            text = when {
                                isInternet -> appStr(R.string.chat_banner_internet_signin)
                                isRoom -> "${appStr(R.string.chat_banner_room_empty)} · Tap to open Radar"
                                else -> "${appStr(R.string.chat_banner_peer_offline, conv.title)} · Tap to open Radar"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (!isInternet) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                }

                AnimatedVisibility(visible = showStickerDrawer) {
                    StickerDrawerPanel(
                        customStickers = uiState.customStickers,
                        onSendBuiltInSticker = { stickerId ->
                            viewModel.sendBuiltInSticker(conversationId, stickerId)
                            showStickerDrawer = false
                        },
                        onSendCustomSticker = { custom ->
                            viewModel.sendCustomSticker(conversationId, custom)
                            showStickerDrawer = false
                        },
                        onDeleteCustomSticker = { custom ->
                            viewModel.deleteCustomSticker(custom)
                        },
                        onOpenStickerMaker = {
                            showStickerDrawer = false
                            showStickerMaker = true
                        },
                        onClose = { showStickerDrawer = false },
                    )
                }

                AnimatedVisibility(visible = voiceRecordingState.isRecording) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("voice_recording_bar"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.error)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = VoiceAudioController.formatDurationMs(voiceRecordingState.elapsedMs),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            Spacer(Modifier.width(10.dp))
                            LinearProgressIndicator(
                                progress = { voiceRecordingState.amplitudeNormalized },
                                color = MaterialTheme.colorScheme.error,
                                trackColor = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.2f),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(6.dp)
                                    .clip(CircleShape),
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = appStr(R.string.voice_slide_cancel_hint),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            Spacer(Modifier.width(6.dp))
                            IconButton(
                                onClick = { viewModel.cancelVoiceRecording() },
                                modifier = Modifier.size(34.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = appStr(R.string.action_cancel),
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    IconButton(
                        onClick = { showStickerDrawer = !showStickerDrawer },
                        modifier = Modifier.testTag("chat_stickers_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EmojiEmotions,
                            contentDescription = appStr(R.string.stickers_drawer_title),
                            tint = if (showStickerDrawer) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                        )
                    }
                    IconButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.testTag("chat_attach_photo_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PhotoLibrary,
                            contentDescription = appStr(R.string.chat_attach_photo_cd),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    IconButton(
                        onClick = { filePickerLauncher.launch(arrayOf("*/*")) },
                        modifier = Modifier.testTag("chat_attach_file_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AttachFile,
                            contentDescription = appStr(R.string.chat_attach_file_cd),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }

                    TextField(
                        value = draftText,
                        onValueChange = { draftText = it },
                        placeholder = {
                            Text(
                                if (isInternet) appStr(R.string.chat_placeholder_internet)
                                else appStr(R.string.chat_placeholder_nearby),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        maxLines = 4,
                        shape = RoundedCornerShape(24.dp),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_message_input"),
                    )

                    Spacer(Modifier.width(6.dp))

                    if (draftText.isNotBlank()) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(48.dp),
                        ) {
                            IconButton(
                                onClick = {
                                    val text = draftText
                                    draftText = ""
                                    viewModel.sendTextMessage(conversationId, text)
                                },
                                modifier = Modifier.testTag("chat_send_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = appStr(R.string.chat_send_cd),
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                )
                            }
                        }
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = if (voiceRecordingState.isRecording) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .pointerInput(conversationId, hasAudioPermission) {
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        if (!hasAudioPermission) {
                                            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                            return@awaitEachGesture
                                        }
                                        val started = viewModel.startVoiceRecording(conversationId)
                                        if (!started) {
                                            scope.launch { snackbarHostState.showSnackbar(micUnavailableMsg) }
                                            return@awaitEachGesture
                                        }
                                        var cancelledBySwipe = false
                                        val cancelThresholdPx = -84.dp.toPx()
                                        var totalDragX = 0f
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                            if (!change.pressed) {
                                                break
                                            }
                                            totalDragX += change.position.x - change.previousPosition.x
                                            if (totalDragX < cancelThresholdPx) {
                                                cancelledBySwipe = true
                                                viewModel.cancelVoiceRecording()
                                                break
                                            }
                                            change.consume()
                                        }
                                        if (!cancelledBySwipe) {
                                            val elapsed = viewModel.voiceRecordingState.value.elapsedMs
                                            if (elapsed < 400L) {
                                                viewModel.cancelVoiceRecording()
                                                scope.launch { snackbarHostState.showSnackbar(holdMicHintMsg) }
                                            } else {
                                                viewModel.stopAndSendVoiceRecording(conversationId)
                                            }
                                        }
                                    }
                                }
                                .testTag("mic_hold_button"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Mic,
                                    contentDescription = appStr(R.string.voice_mic_cd),
                                    tint = if (voiceRecordingState.isRecording) {
                                        MaterialTheme.colorScheme.onError
                                    } else {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    },
                                )
                            }
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            ChatWallpaperBackground(
                wallpaperPath = uiState.profile.chatWallpaperPath,
                preset = uiState.profile.chatWallpaperPreset,
                dimAlpha = uiState.profile.chatWallpaperDim,
                modifier = Modifier.fillMaxSize(),
            )
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 12.dp),
            ) {
                if (isInternet && canLoadOlderMessages && messages.size >= 30) {
                    item(key = "load_older_messages") {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            TextButton(
                                onClick = {
                                    if (!isLoadingOlderMessages) {
                                        isLoadingOlderMessages = true
                                        scope.launch {
                                            val hasMore = viewModel.loadOlderInternetMessages(conversationId)
                                            canLoadOlderMessages = hasMore
                                            isLoadingOlderMessages = false
                                        }
                                    }
                                },
                                enabled = !isLoadingOlderMessages,
                                modifier = Modifier.testTag("load_older_messages_button"),
                            ) {
                                Text(
                                    text = appStr(
                                        if (isLoadingOlderMessages) R.string.loading_older_messages
                                        else R.string.load_older_messages
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                    }
                }
                items(
                    items = messages,
                    key = { it.messageId },
                ) { msg ->
                    when (msg.type) {
                        MessageType.SYSTEM -> {
                            SystemMessagePill(text = msg.body)
                        }
                        else -> {
                            val senderPeer = if (msg.isFromMe) null else uiState.peers.firstOrNull { it.peerUuid == msg.senderPeerUuid }
                            val senderSession = if (msg.isFromMe) null else uiState.connectedSessions.values.firstOrNull { it.peerUuid == msg.senderPeerUuid }
                            val senderPhotoPath = if (msg.isFromMe) uiState.profile.avatarPhotoPath else null
                            val senderThumbB64 = if (msg.isFromMe) {
                                uiState.profile.avatarThumbnailBase64
                            } else {
                                senderPeer?.avatarThumbnailBase64
                                    ?: senderSession?.avatarBase64
                                    ?: if (!isRoom) peerAvatarThumb else null
                            }
                            val senderBadges = if (msg.isFromMe) {
                                myBadges
                            } else {
                                val fromPeer = senderPeer?.badgesCsv
                                    ?.split(",")
                                    ?.map { it.trim() }
                                    ?.filter { it.isNotBlank() }
                                    .orEmpty()
                                val fromSession = senderSession?.badges.orEmpty()
                                (fromPeer + fromSession + if (!isRoom) peerBadges else emptySet()).toSet()
                            }
                            val senderBorder = if (msg.isFromMe) uiState.profile.avatarBorderId else msg.senderBorderId

                            ChatMessageBubble(
                                message = msg,
                                showSenderName = isRoom && !msg.isFromMe,
                                senderPhotoPath = senderPhotoPath,
                                senderThumbnailBase64 = senderThumbB64,
                                senderBorderId = senderBorder,
                                senderBadges = senderBadges,
                                nowMillis = nowMillis,
                                playbackState = voicePlaybackState,
                                onToggleVoicePlay = { msgId, path ->
                                    viewModel.toggleVoicePlayback(msgId, path)
                                },
                                onSeekVoice = { msgId, fraction ->
                                    viewModel.seekVoicePlayback(msgId, fraction)
                                },
                                onImageClick = { path -> previewImagePath = path },
                                onFileClick = { fileMsg ->
                                    openReceivedFile(
                                        context = context,
                                        appResources = appResources,
                                        message = fileMsg,
                                        onError = { err ->
                                            scope.launch { snackbarHostState.showSnackbar(err) }
                                        },
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showStickerMaker) {
        StickerMakerDialog(
            onDismiss = { showStickerMaker = false },
            onCreateSticker = { croppedBitmap, label, isCircle ->
                showStickerMaker = false
                viewModel.createAndSendCustomSticker(
                    conversationId = conversationId,
                    croppedBitmap = croppedBitmap,
                    label = label,
                    isCircle = isCircle,
                )
            },
        )
    }

    if (showPeerProfile && conv != null) {
        if (isRoom) {
            val myUid = uiState.currentUser?.uid ?: uiState.profile.peerUuid
            val parsedRoles = remember(conv.memberRolesJson) {
                runCatching {
                    Json.decodeFromString<Map<String, String>>(conv.memberRolesJson)
                }.getOrDefault(emptyMap())
            }
            val parsedBlockedIds = remember(conv.blockedPeerIdsJson) {
                runCatching {
                    Json.decodeFromString<List<String>>(conv.blockedPeerIdsJson)
                }.getOrDefault(emptyList())
            }
            val parsedDirectory = remember(conv.memberDirectoryJson) {
                if (conv.memberDirectoryJson.isBlank()) {
                    emptyMap()
                } else {
                    runCatching {
                        Json.decodeFromString<List<com.example.data.remote.GroupMemberSnapshot>>(
                            conv.memberDirectoryJson
                        ).associateBy { it.id }
                    }.getOrDefault(emptyMap())
                }
            }
            val effectiveRoles = remember(parsedRoles, myUid, uiState.profile.peerUuid) {
                if (parsedRoles.isEmpty()) {
                    mapOf(myUid to "OWNER")
                } else {
                    parsedRoles
                }
            }
            val myRole = effectiveRoles[myUid] ?: effectiveRoles[uiState.profile.peerUuid] ?: "OWNER"
            val canManageGroup = myRole == "OWNER" || myRole == "ADMIN"
            val defaultMemberName = appStr(R.string.onboarding_default_name)

            fun resolveMemberItem(id: String, role: String): GroupMemberItem {
                if (id == myUid || id == uiState.profile.peerUuid) {
                    return GroupMemberItem(
                        id = id,
                        name = uiState.profile.nickname.ifBlank { defaultMemberName },
                        userNumber = uiState.profile.userNumber,
                        role = role,
                        colorIndex = uiState.profile.avatarColorIndex,
                        borderId = uiState.profile.avatarBorderId,
                        badges = uiState.profile.earnedBadgeIds.toList(),
                        avatarThumbnailBase64 = uiState.profile.avatarThumbnailBase64,
                        isMe = true,
                    )
                }
                val peer = uiState.peers.firstOrNull { it.peerUuid == id }
                val session = uiState.connectedSessions.values.firstOrNull { it.peerUuid == id }
                val snap = parsedDirectory[id]
                return GroupMemberItem(
                    id = id,
                    name = peer?.nickname?.takeIf { it.isNotBlank() }
                        ?: session?.nickname?.takeIf { it.isNotBlank() }
                        ?: snap?.name?.takeIf { it.isNotBlank() }
                        ?: "Member ${id.take(6)}",
                    userNumber = peer?.userNumber?.takeIf { it.isNotBlank() }
                        ?: session?.userNumber?.takeIf { it.isNotBlank() }
                        ?: snap?.userNumber.orEmpty(),
                    role = role,
                    colorIndex = peer?.avatarColorIndex
                        ?: session?.avatarColorIndex
                        ?: snap?.colorIndex
                        ?: 0,
                    borderId = peer?.avatarBorderId
                        ?: session?.avatarBorderId
                        ?: snap?.borderId
                        ?: BorderIds.CLASSIC,
                    badges = peer?.badgesCsv
                        ?.split(",")
                        ?.map { it.trim() }
                        ?.filter { it.isNotBlank() }
                        ?.takeIf { it.isNotEmpty() }
                        ?: snap?.badges.orEmpty(),
                    avatarThumbnailBase64 = peer?.avatarThumbnailBase64
                        ?: session?.avatarBase64
                        ?: snap?.avatarThumbnailBase64,
                    isMe = false,
                )
            }

            val allCandidateIds = remember(
                effectiveRoles,
                parsedDirectory,
                conv.peerUuid,
                myUid,
                uiState.connectedSessions,
                parsedBlockedIds,
            ) {
                buildSet {
                    add(myUid)
                    addAll(effectiveRoles.keys)
                    addAll(parsedDirectory.keys)
                    conv.peerUuid?.takeIf { it.isNotBlank() }?.let { add(it) }
                    uiState.connectedSessions.values.mapNotNull { it.peerUuid }.forEach { add(it) }
                }.filterNot { it in parsedBlockedIds }
            }

            val memberItems = remember(
                allCandidateIds,
                effectiveRoles,
                parsedDirectory,
                uiState.peers,
                uiState.connectedSessions,
                uiState.profile,
            ) {
                allCandidateIds.map { id ->
                    val role = effectiveRoles[id] ?: if (id == myUid && parsedRoles.isEmpty()) "OWNER" else "MEMBER"
                    resolveMemberItem(id, role)
                }
            }
            val blockedItems = remember(parsedBlockedIds, effectiveRoles, parsedDirectory, uiState.peers, uiState.connectedSessions) {
                parsedBlockedIds.map { id ->
                    resolveMemberItem(id, effectiveRoles[id] ?: "MEMBER")
                }
            }

            GroupProfileDialog(
                groupTitle = conv.title,
                roomCode = conv.roomCode,
                colorIndex = conv.avatarColorIndex,
                borderId = conv.avatarBorderId,
                avatarThumbnailBase64 = conv.avatarThumbnailBase64,
                bannerThumbnailBase64 = conv.bannerThumbnailBase64,
                currentDescription = conv.groupDescription,
                members = memberItems,
                blockedMembers = blockedItems,
                canManageGroup = canManageGroup,
                onSaveDescription = { newDesc ->
                    viewModel.updateGroupMetadata(
                        conversationId = conversationId,
                        description = newDesc,
                        memberRoles = effectiveRoles,
                        blockedUids = parsedBlockedIds,
                    )
                },
                onSaveGroupAvatar = { bitmap ->
                    viewModel.updateGroupAvatarBitmap(conversationId, bitmap)
                },
                onClearGroupAvatar = {
                    viewModel.clearGroupAvatar(conversationId)
                },
                onSaveGroupBanner = { bitmap ->
                    viewModel.updateGroupBannerBitmap(conversationId, bitmap)
                },
                onClearGroupBanner = {
                    viewModel.clearGroupBanner(conversationId)
                },
                onUpdateMemberRole = { memberId, newRole ->
                    val updatedRoles = effectiveRoles.toMutableMap().apply {
                        put(memberId, newRole)
                    }
                    viewModel.updateGroupMetadata(
                        conversationId = conversationId,
                        description = conv.groupDescription,
                        memberRoles = updatedRoles,
                        blockedUids = parsedBlockedIds,
                    )
                },
                onBlockMember = { memberId ->
                    val updatedBlocked = (parsedBlockedIds + memberId).distinct()
                    viewModel.updateGroupMetadata(
                        conversationId = conversationId,
                        description = conv.groupDescription,
                        memberRoles = effectiveRoles,
                        blockedUids = updatedBlocked,
                    )
                },
                onUnblockMember = { memberId ->
                    val updatedBlocked = parsedBlockedIds.filterNot { it == memberId }
                    viewModel.updateGroupMetadata(
                        conversationId = conversationId,
                        description = conv.groupDescription,
                        memberRoles = effectiveRoles,
                        blockedUids = updatedBlocked,
                    )
                },
                onReportMember = { memberId, memberName ->
                    reportTarget = memberId to memberName
                },
                onDismiss = { showPeerProfile = false },
            )
        } else {
            ProfileViewDialog(
                payload = ProfileViewPayload(
                    displayName = conv.title,
                    userNumber = conv.peerUserNumber ?: peerEntity?.userNumber.orEmpty(),
                    bio = peerEntity?.bio.orEmpty(),
                    socialLink = peerEntity?.socialLink.orEmpty(),
                    gender = peerEntity?.gender.orEmpty(),
                    colorIndex = conv.avatarColorIndex,
                    borderId = conv.avatarBorderId,
                    earnedBadgeIds = peerBadges,
                    avatarThumbnailBase64 = conv.avatarThumbnailBase64,
                    bannerThumbnailBase64 = conv.bannerThumbnailBase64,
                    animatedBannerStyle = peerEntity?.animatedBannerStyle ?: "none",
                    isOnline = isConnected,
                    isGroup = false,
                    isInternet = isInternet,
                    safetyFingerprint = safetyFingerprint,
                    roomCode = conv.roomCode,
                ),
                onVoiceCall = {
                    showPeerProfile = false
                    initiateCall("VOICE")
                },
                onVideoCall = {
                    showPeerProfile = false
                    initiateCall("VIDEO")
                },
                onReportUser = {
                    showPeerProfile = false
                    reportTarget = (conv.peerUuid ?: conv.conversationId) to conv.title
                },
                onDismiss = { showPeerProfile = false },
            )
        }
    }

    val currentReport = reportTarget
    if (currentReport != null) {
        ReportDialog(
            targetName = currentReport.second,
            onDismiss = { reportTarget = null },
            onSubmitReport = { reason ->
                viewModel.submitReport(currentReport.first, currentReport.second, reason)
                reportTarget = null
                scope.launch {
                    snackbarHostState.showSnackbar("Report submitted securely")
                }
            },
        )
    }

    if (showEphemeralSheet && conv != null) {
        EphemeralTimerBottomSheet(
            currentTtl = conv.ephemeralTtlSeconds,
            onDismiss = { showEphemeralSheet = false },
            onSelect = { ttl ->
                showEphemeralSheet = false
                viewModel.updateEphemeralSetting(conversationId, ttl)
            },
        )
    }

    if (showWallpaperDialog) {
        WallpaperPickerDialog(
            currentPath = uiState.profile.chatWallpaperPath,
            currentPreset = uiState.profile.chatWallpaperPreset,
            currentDim = uiState.profile.chatWallpaperDim,
            onPickPhotoUri = viewModel::setChatWallpaperUri,
            onSelectPreset = viewModel::selectChatWallpaperPreset,
            onChangeDim = viewModel::setChatWallpaperDim,
            onClearWallpaper = viewModel::clearChatWallpaper,
            onDismiss = { showWallpaperDialog = false },
        )
    }

    if (showDeleteConfirm) {
        Dialog(
            onDismissRequest = { showDeleteConfirm = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("delete_chat_fullscreen_dialog"),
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
                        IconButton(onClick = { showDeleteConfirm = false }) {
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
                            text = appStr(R.string.chat_delete_title),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = appStr(R.string.chat_delete_desc),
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
                            onClick = { showDeleteConfirm = false },
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp),
                        ) {
                            Text(appStr(R.string.action_cancel))
                        }
                        Button(
                            onClick = {
                                showDeleteConfirm = false
                                viewModel.deleteConversation(conversationId)
                                onBack()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("confirm_delete_chat_button"),
                        ) {
                            Text(appStr(R.string.action_delete))
                        }
                    }
                }
            }
        }
    }

    if (showSafetyDialog && conv != null) {
        SafetyFingerprintDialog(
            peerTitle = conv.title,
            isRoom = isRoom,
            roomCode = conv.roomCode,
            fingerprint = safetyFingerprint,
            transportLabel = if (isInternet) appStr(R.string.internet_title) else appStr(R.string.nav_radar),
            onDismiss = { showSafetyDialog = false },
        )
    }

    if (previewImagePath != null) {
        Dialog(
            onDismissRequest = { previewImagePath = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("photo_preview_fullscreen_dialog"),
                color = Color.Black,
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AsyncImage(
                        model = File(previewImagePath!!),
                        contentDescription = appStr(R.string.chat_full_photo_cd),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                    IconButton(
                        onClick = { previewImagePath = null },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .statusBarsPadding()
                            .padding(16.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.6f)),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = appStr(R.string.chat_close_photo_cd),
                            tint = Color.White,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SystemMessagePill(text: String) {
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(100.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            )
        }
    }
}

@Composable
private fun ChatMessageBubble(
    message: MessageEntity,
    showSenderName: Boolean,
    senderPhotoPath: String? = null,
    senderThumbnailBase64: String? = null,
    senderBorderId: String = message.senderBorderId,
    senderBadges: Set<String> = emptySet(),
    nowMillis: Long,
    playbackState: VoicePlaybackState,
    onToggleVoicePlay: (String, String) -> Unit,
    onSeekVoice: (String, Float) -> Unit,
    onImageClick: (String) -> Unit,
    onFileClick: (MessageEntity) -> Unit,
) {
    val context = LocalContext.current
    val extendedColors = LocalNearChatColors.current
    val isMe = message.isFromMe
    val isSticker = message.type == MessageType.STICKER

    val bubbleShape = if (isMe) {
        RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 4.dp)
    } else {
        RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 4.dp, bottomEnd = 18.dp)
    }
    val bubbleColor = when {
        isSticker -> Color.Transparent
        isMe -> extendedColors.outgoingBubble
        else -> extendedColors.incomingBubble
    }
    val textColor = when {
        isSticker -> MaterialTheme.colorScheme.onSurfaceVariant
        isMe -> extendedColors.onOutgoingBubble
        else -> extendedColors.onIncomingBubble
    }

    val remainingSeconds = message.expiresAt?.let { ((it - nowMillis) / 1000L).coerceAtLeast(0L) }
    val timeText = remember(message.createdAt) {
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(message.createdAt))
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMe) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom,
    ) {
        if (!isMe) {
            PeerAvatar(
                displayName = message.senderName,
                colorIndex = message.senderAvatarColorIndex,
                size = 30.dp,
                borderId = senderBorderId,
                photoPath = senderPhotoPath,
                thumbnailBase64 = senderThumbnailBase64,
            )
            Spacer(Modifier.width(8.dp))
        }

        Surface(
            shape = bubbleShape,
            color = bubbleColor,
            tonalElevation = if (isMe || isSticker) 0.dp else 1.dp,
            modifier = Modifier.widthIn(max = 264.dp),
        ) {
            Column(
                modifier = if (isSticker) {
                    Modifier.padding(4.dp)
                } else {
                    Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                },
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if ((showSenderName || (!isMe && senderBadges.isNotEmpty())) && !isSticker) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (showSenderName) {
                            Text(
                                text = message.senderName,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        if (senderBadges.isNotEmpty()) {
                            CompactHeaderBadges(badgeIds = senderBadges)
                        }
                    }
                }

                when (message.type) {
                    MessageType.IMAGE -> {
                        val path = message.attachmentLocalPath
                        if (!path.isNullOrBlank() && File(path).exists()) {
                            AsyncImage(
                                model = File(path),
                                contentDescription = appStr(R.string.chat_shared_photo_cd),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(190.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onImageClick(path) },
                            )
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.PhotoLibrary,
                                    contentDescription = null,
                                    tint = textColor,
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = appStr(R.string.chat_receiving_photo),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = textColor,
                                )
                            }
                        }
                        if (message.status == MessageStatus.SENDING) {
                            LinearProgressIndicator(
                                progress = { message.transferProgress },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    MessageType.FILE -> {
                        val ext = (message.attachmentName ?: "")
                            .substringAfterLast('.', "")
                            .uppercase()
                            .take(4)
                            .ifBlank { "DOC" }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = textColor.copy(alpha = 0.12f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onFileClick(message) },
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(10.dp),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isMe) Color.White.copy(alpha = 0.22f) else MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(42.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.InsertDriveFile,
                                                contentDescription = null,
                                                tint = if (isMe) textColor else MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Text(
                                                text = ext,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (isMe) textColor else MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = message.attachmentName ?: message.body,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = textColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${Formatter.formatShortFileSize(context, message.attachmentSizeBytes)} · ${appStr(R.string.chat_tap_open_doc)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = textColor.copy(alpha = 0.78f),
                                    )
                                }
                            }
                        }
                        if (message.status == MessageStatus.SENDING) {
                            LinearProgressIndicator(
                                progress = { message.transferProgress },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    MessageType.VOICE -> {
                        val isThisLoaded = playbackState.playingMessageId == message.messageId
                        val isThisPlaying = isThisLoaded && playbackState.isPlaying
                        val totalMs = if (isThisLoaded && playbackState.durationMs > 0L) {
                            playbackState.durationMs
                        } else {
                            message.durationMs
                        }
                        val progress = if (isThisLoaded) playbackState.progress else 0f
                        val path = message.attachmentLocalPath
                        val canPlay = !path.isNullOrBlank() && File(path).exists()

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (isMe) Color.White.copy(alpha = 0.22f) else MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = canPlay) {
                                        if (path != null) {
                                            onToggleVoicePlay(message.messageId, path)
                                        }
                                    }
                                    .testTag("voice_play_button_${message.messageId}"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isThisPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                        contentDescription = appStr(
                                            if (isThisPlaying) R.string.voice_pause_cd else R.string.voice_play_cd
                                        ),
                                        tint = if (isMe) textColor else MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                VoiceWaveformStrip(
                                    progress = progress,
                                    activeColor = if (isMe) textColor else MaterialTheme.colorScheme.primary,
                                    inactiveColor = textColor.copy(alpha = 0.3f),
                                    seed = message.messageId.hashCode(),
                                )
                                if (isThisLoaded) {
                                    Slider(
                                        value = progress,
                                        onValueChange = { onSeekVoice(message.messageId, it) },
                                        modifier = Modifier.height(22.dp),
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = if (isThisLoaded) {
                                            VoiceAudioController.formatDurationMs(playbackState.positionMs)
                                        } else {
                                            appStr(R.string.voice_note_label)
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = textColor.copy(alpha = 0.8f),
                                    )
                                    Text(
                                        text = VoiceAudioController.formatDurationMs(totalMs),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = textColor.copy(alpha = 0.85f),
                                    )
                                }
                            }
                        }
                        if (message.status == MessageStatus.SENDING) {
                            LinearProgressIndicator(
                                progress = { message.transferProgress },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    MessageType.STICKER -> {
                        StickerMessageContent(
                            stickerId = message.body,
                            localFilePath = message.attachmentLocalPath,
                            stickerLabel = message.stickerLabel,
                            size = 136.dp,
                        )
                    }

                    else -> {
                        Text(
                            text = message.body,
                            style = MaterialTheme.typography.bodyLarge,
                            color = textColor,
                        )
                    }
                }

                // Timestamp, E2EE Lock, TTL, & Read Receipt Checkmarks
                val metaContent: @Composable () -> Unit = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (message.encrypted) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = appStr(R.string.e2ee_badge_label),
                                tint = textColor.copy(alpha = 0.72f),
                                modifier = Modifier.size(11.dp),
                            )
                        }
                        Text(
                            text = timeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = textColor.copy(alpha = 0.72f),
                        )
                        if (remainingSeconds != null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.Timer,
                                    contentDescription = appStr(R.string.action_ephemeral_timer),
                                    tint = if (isMe && !isSticker) textColor else extendedColors.ephemeralAccent,
                                    modifier = Modifier.size(12.dp),
                                )
                                Spacer(Modifier.width(2.dp))
                                Text(
                                    text = "${remainingSeconds}s",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isMe && !isSticker) textColor else extendedColors.ephemeralAccent,
                                )
                            }
                        } else if (message.ttlSeconds == EphemeralPreset.ON_DISCONNECT) {
                            Text(
                                text = appStr(R.string.ephemeral_short_exit),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isMe && !isSticker) textColor.copy(alpha = 0.85f) else extendedColors.ephemeralAccent,
                            )
                        }
                        if (isMe) {
                            MessageStatusCheckIcon(
                                message = message,
                                mutedTint = textColor.copy(alpha = 0.72f),
                                readTint = Color(0xFF38BDF8),
                            )
                        }
                    }
                }

                if (isSticker) {
                    Surface(
                        shape = RoundedCornerShape(100.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.82f),
                        modifier = Modifier.align(if (isMe) Alignment.End else Alignment.Start),
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)) {
                            metaContent()
                        }
                    }
                } else {
                    metaContent()
                }
            }
        }

        if (isMe) {
            Spacer(Modifier.width(8.dp))
            PeerAvatar(
                displayName = message.senderName,
                colorIndex = message.senderAvatarColorIndex,
                size = 30.dp,
                borderId = senderBorderId,
                photoPath = senderPhotoPath,
                thumbnailBase64 = senderThumbnailBase64,
            )
        }
    }
}

@Composable
private fun VoiceWaveformStrip(
    progress: Float,
    activeColor: Color,
    inactiveColor: Color,
    seed: Int,
) {
    val heights = remember(seed) {
        List(24) { idx ->
            val v = abs((seed * 31 + idx * 17) % 100) / 100f
            0.28f + v * 0.72f
        }
    }
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(24.dp),
    ) {
        val count = heights.size
        val step = size.width / count.toFloat()
        val barWidth = (step * 0.56f).coerceAtLeast(3f)
        val activeThreshold = (progress * count).toInt()
        heights.forEachIndexed { idx, hRatio ->
            val barH = size.height * hRatio
            val top = (size.height - barH) / 2f
            drawRoundRect(
                color = if (idx <= activeThreshold && progress > 0f) activeColor else inactiveColor,
                topLeft = Offset(idx * step, top),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}

@Composable
private fun MessageStatusCheckIcon(
    message: MessageEntity,
    mutedTint: Color,
    readTint: Color,
) {
    when (message.status) {
        MessageStatus.SENDING -> {
            Icon(
                imageVector = Icons.Filled.Schedule,
                contentDescription = appStr(R.string.status_sending_cd),
                tint = mutedTint,
                modifier = Modifier.size(13.dp),
            )
        }
        MessageStatus.SENT -> {
            Icon(
                imageVector = Icons.Filled.Done,
                contentDescription = appStr(R.string.status_sent_cd),
                tint = mutedTint,
                modifier = Modifier.size(14.dp),
            )
        }
        MessageStatus.DELIVERED -> {
            Icon(
                imageVector = Icons.Filled.DoneAll,
                contentDescription = appStr(R.string.status_delivered_cd),
                tint = mutedTint,
                modifier = Modifier.size(15.dp),
            )
        }
        MessageStatus.READ -> {
            Icon(
                imageVector = Icons.Filled.DoneAll,
                contentDescription = appStr(R.string.status_read_cd),
                tint = readTint,
                modifier = Modifier
                    .size(15.dp)
                    .testTag("msg_status_read_${message.messageId}"),
            )
        }
        MessageStatus.FAILED -> {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.ErrorOutline,
                    contentDescription = appStr(R.string.chat_not_delivered),
                    tint = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.size(13.dp),
                )
                Spacer(Modifier.width(3.dp))
                Text(
                    text = appStr(R.string.chat_not_delivered),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.errorContainer,
                )
            }
        }
    }
}

@Composable
private fun EphemeralTimerBottomSheet(
    currentTtl: Int,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit,
) {
    val options = listOf(
        Triple(EphemeralPreset.OFF, appStr(R.string.ephemeral_off_title), appStr(R.string.ephemeral_off_desc)),
        Triple(EphemeralPreset.TEN_SECONDS, appStr(R.string.ephemeral_10s_title), appStr(R.string.ephemeral_10s_desc)),
        Triple(EphemeralPreset.THIRTY_SECONDS, appStr(R.string.ephemeral_30s_title), appStr(R.string.ephemeral_30s_desc)),
        Triple(EphemeralPreset.FIVE_MINUTES, appStr(R.string.ephemeral_5m_title), appStr(R.string.ephemeral_5m_desc)),
        Triple(EphemeralPreset.ON_DISCONNECT, appStr(R.string.ephemeral_exit_title), appStr(R.string.ephemeral_exit_desc)),
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .testTag("ephemeral_timer_fullscreen_dialog"),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = appStr(R.string.ephemeral_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = appStr(R.string.action_cancel))
                    }
                }
                Text(
                    text = appStr(R.string.ephemeral_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                options.forEach { (ttl, title, subtitle) ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (currentTtl == ttl) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onSelect(ttl) },
                    ) {
                        ListItem(
                            headlineContent = { Text(title, fontWeight = FontWeight.Medium) },
                            supportingContent = { Text(subtitle) },
                            leadingContent = {
                                RadioButton(
                                    selected = currentTtl == ttl,
                                    onClick = { onSelect(ttl) },
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}

private fun openReceivedFile(
    context: Context,
    appResources: android.content.res.Resources,
    message: MessageEntity,
    onError: (String) -> Unit,
) {
    val path = message.attachmentLocalPath
    if (path.isNullOrBlank()) {
        onError(appResources.getString(R.string.chat_file_transferring))
        return
    }
    val file = File(path)
    if (!file.exists()) {
        onError(appResources.getString(R.string.chat_file_missing))
        return
    }
    val authority = "${context.packageName}.fileprovider"
    val contentUri = runCatching { FileProvider.getUriForFile(context, authority, file) }.getOrNull()
    if (contentUri == null) {
        onError(appResources.getString(R.string.chat_file_open_error))
        return
    }
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(contentUri, message.attachmentMimeType ?: "*/*")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching {
        context.startActivity(
            Intent.createChooser(
                intent,
                appResources.getString(R.string.chat_file_open_chooser, message.attachmentName ?: "file"),
            )
        )
    }.onFailure {
        onError(appResources.getString(R.string.chat_file_no_app))
    }
}
