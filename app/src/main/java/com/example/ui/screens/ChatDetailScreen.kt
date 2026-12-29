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
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.ConversationEntity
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
import com.example.ui.components.ChatWallpaperBackground
import com.example.ui.components.CompactHeaderBadges
import com.example.ui.components.GlassBackdrop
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
import com.example.ui.components.WallpaperPickerDialog
import com.example.ui.components.glassBarContainerColor
import com.example.ui.components.glassCardBorder
import com.example.ui.components.glassCardColors
import com.example.ui.components.glassCardElevation
import com.example.ui.components.glassScaffoldContainerColor
import com.example.ui.i18n.LocalAppResources
import com.example.ui.i18n.appStr
import com.example.ui.state.MessageTranslationState
import com.example.ui.state.NearChatViewModel
import com.example.ui.theme.LocalNearChatColors
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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
    val smartReplyState by viewModel.smartReplyState.collectAsStateWithLifecycle()
    val translationStates by viewModel.translationStates.collectAsStateWithLifecycle()
    val clipboardManager = LocalClipboardManager.current

    var draftText by remember(conversationId) { mutableStateOf("") }
    var replyingToMessage by remember(conversationId) { mutableStateOf<MessageEntity?>(null) }
    var editingMessage by remember(conversationId) { mutableStateOf<MessageEntity?>(null) }
    var selectedActionMessage by remember(conversationId) { mutableStateOf<MessageEntity?>(null) }
    var forwardingMessage by remember(conversationId) { mutableStateOf<MessageEntity?>(null) }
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

    val isImeVisible = WindowInsets.isImeVisible

    LaunchedEffect(conversationId, messages.size) {
        viewModel.markConversationRead(conversationId)
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    LaunchedEffect(isImeVisible) {
        if (isImeVisible && messages.isNotEmpty()) {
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
            viewModel.clearSmartReplies()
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

    val extendedColors = LocalNearChatColors.current
    val myUid = uiState.currentUser?.uid ?: uiState.profile.peerUuid
    val queuedCount = remember(messages) {
        messages.count { it.isFromMe && it.status == MessageStatus.SENDING }
    }

    GlassBackdrop(modifier = modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = glassScaffoldContainerColor(),
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                Column {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = glassBarContainerColor(),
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
            if (extendedColors.isGlassTheme) {
                HorizontalDivider(color = extendedColors.glassBorder, thickness = 1.dp)
            }
        }
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(glassBarContainerColor())
                    .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
            ) {
                if (extendedColors.isGlassTheme) {
                    HorizontalDivider(color = extendedColors.glassBorder, thickness = 1.dp)
                }
                if (conv != null && !isConnected) {
                    val queueSuffix = if (queuedCount > 0) {
                        " · ${appStr(R.string.chat_queue_pending, queuedCount)}"
                    } else {
                        ""
                    }
                    Surface(
                        color = if (extendedColors.isGlassTheme) {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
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
                                isInternet -> "${appStr(R.string.chat_banner_internet_signin)}$queueSuffix"
                                isRoom -> "${appStr(R.string.chat_banner_room_empty)} · ${appStr(R.string.sys_action_open_nearby)}$queueSuffix"
                                else -> "${appStr(R.string.chat_banner_peer_offline, conv.title)} · ${appStr(R.string.sys_action_open_nearby)}$queueSuffix"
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

                AnimatedVisibility(visible = editingMessage != null) {
                    val editMsg = editingMessage
                    if (editMsg != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("edit_preview_bar"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = appStr(R.string.msg_editing_banner),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = editMsg.body.replace("\n", " ").take(80),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        editingMessage = null
                                        draftText = ""
                                    },
                                    modifier = Modifier.testTag("edit_cancel_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = appStr(R.string.action_cancel),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = replyingToMessage != null && editingMessage == null) {
                    val replyMsg = replyingToMessage
                    if (replyMsg != null) {
                        val previewText = when (replyMsg.type) {
                            MessageType.IMAGE -> "Photo"
                            MessageType.FILE -> replyMsg.attachmentName ?: "File"
                            MessageType.VOICE -> "Voice note"
                            MessageType.STICKER -> "Sticker"
                            else -> parseReplyMessage(replyMsg.body)?.body ?: replyMsg.body
                        }.replace("\n", " ").take(80)
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("reply_preview_bar"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(32.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(MaterialTheme.colorScheme.primary),
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = appStr(
                                            R.string.reply_to_label,
                                            if (replyMsg.isFromMe) "You" else replyMsg.senderName,
                                        ),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = previewText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(
                                    onClick = { replyingToMessage = null },
                                    modifier = Modifier.testTag("reply_cancel_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = appStr(R.string.reply_cancel_cd),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }

                // AI Smart Replies strip
                val hasChatContext = messages.any { it.type != MessageType.SYSTEM }
                if (hasChatContext && editingMessage == null && !voiceRecordingState.isRecording) {
                    val activeSmartState = smartReplyState.takeIf { it.conversationId == conversationId }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        when {
                            activeSmartState?.isLoading == true -> {
                                Surface(
                                    shape = RoundedCornerShape(100.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(14.dp),
                                            strokeWidth = 2.dp,
                                        )
                                        Text(
                                            text = appStr(R.string.ai_smart_replies_label),
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                    }
                                }
                            }
                            activeSmartState != null && !activeSmartState.error.isNullOrBlank() -> {
                                Text(
                                    text = activeSmartState.error,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 200.dp),
                                )
                                SuggestionChip(
                                    onClick = { viewModel.requestSmartReplies(conversationId, messages) },
                                    icon = { Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    label = { Text(appStr(R.string.ai_error_retry)) },
                                    modifier = Modifier.testTag("smart_reply_retry_chip"),
                                )
                                IconButton(
                                    onClick = { viewModel.clearSmartReplies() },
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = appStr(R.string.action_cancel),
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                            activeSmartState != null && activeSmartState.suggestions.isNotEmpty() -> {
                                activeSmartState.suggestions.forEachIndexed { idx, suggestion ->
                                    SuggestionChip(
                                        onClick = {
                                            draftText = suggestion
                                            viewModel.clearSmartReplies()
                                        },
                                        label = {
                                            Text(
                                                text = suggestion,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        },
                                        modifier = Modifier.testTag("smart_reply_chip_$idx"),
                                    )
                                }
                                IconButton(
                                    onClick = { viewModel.clearSmartReplies() },
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = appStr(R.string.action_cancel),
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                            else -> {
                                SuggestionChip(
                                    onClick = { viewModel.requestSmartReplies(conversationId, messages) },
                                    icon = {
                                        Icon(
                                            imageVector = Icons.Filled.AutoAwesome,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    },
                                    label = { Text(appStr(R.string.ai_smart_replies_label)) },
                                    modifier = Modifier.testTag("smart_reply_trigger_button"),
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
                        val isEditing = editingMessage != null
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(48.dp),
                        ) {
                            IconButton(
                                onClick = {
                                    val editTarget = editingMessage
                                    if (editTarget != null) {
                                        val clean = draftText.trim()
                                        if (clean.isNotBlank()) {
                                            viewModel.editTextMessage(editTarget.messageId, clean)
                                        }
                                        editingMessage = null
                                        draftText = ""
                                    } else {
                                        val rawText = draftText
                                        val replyTarget = replyingToMessage
                                        val textToSend = if (replyTarget != null) {
                                            val preview = when (replyTarget.type) {
                                                MessageType.IMAGE -> "Photo"
                                                MessageType.FILE -> replyTarget.attachmentName ?: "File"
                                                MessageType.VOICE -> "Voice note"
                                                MessageType.STICKER -> "Sticker"
                                                else -> parseReplyMessage(replyTarget.body)?.body ?: replyTarget.body
                                            }
                                            val label = if (replyTarget.isFromMe) "You" else replyTarget.senderName
                                            formatReplyMessage(label, preview, rawText)
                                        } else {
                                            rawText
                                        }
                                        draftText = ""
                                        replyingToMessage = null
                                        viewModel.sendTextMessage(conversationId, textToSend)
                                    }
                                },
                                modifier = Modifier.testTag("chat_send_button"),
                            ) {
                                Icon(
                                    imageVector = if (isEditing) Icons.Filled.Check else Icons.AutoMirrored.Filled.Send,
                                    contentDescription = appStr(
                                        if (isEditing) R.string.msg_edit_save_cd else R.string.chat_send_cd
                                    ),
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

                            SwipeToReplyContainer(
                                messageId = msg.messageId,
                                onSwipeReply = {
                                    editingMessage = null
                                    replyingToMessage = msg
                                },
                                modifier = Modifier.testTag("swipe_reply_${msg.messageId}"),
                            ) {
                                ChatMessageBubble(
                                    message = msg,
                                    myUid = myUid,
                                    showSenderName = isRoom && !msg.isFromMe,
                                    senderPhotoPath = senderPhotoPath,
                                    senderThumbnailBase64 = senderThumbB64,
                                    senderBorderId = senderBorder,
                                    senderBadges = senderBadges,
                                    nowMillis = nowMillis,
                                    playbackState = voicePlaybackState,
                                    translationState = translationStates[msg.messageId],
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
                                    onToggleReaction = { emoji ->
                                        viewModel.toggleMessageReaction(msg.messageId, emoji)
                                    },
                                    onOpenActions = {
                                        selectedActionMessage = msg
                                    },
                                    onRetryTranslation = {
                                        viewModel.translateMessage(msg.messageId, msg.body)
                                    },
                                    onHideTranslation = {
                                        viewModel.clearMessageTranslation(msg.messageId)
                                    },
                                )
                            }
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

    val actionMsg = selectedActionMessage
    if (actionMsg != null) {
        MessageActionDialog(
            message = actionMsg,
            myUid = myUid,
            onDismiss = { selectedActionMessage = null },
            onToggleReaction = { emoji ->
                selectedActionMessage = null
                viewModel.toggleMessageReaction(actionMsg.messageId, emoji)
            },
            onReply = {
                selectedActionMessage = null
                editingMessage = null
                replyingToMessage = actionMsg
            },
            onEdit = {
                selectedActionMessage = null
                replyingToMessage = null
                editingMessage = actionMsg
                draftText = parseReplyMessage(actionMsg.body)?.body ?: actionMsg.body
            },
            onForward = {
                selectedActionMessage = null
                forwardingMessage = actionMsg
            },
            onTranslate = {
                selectedActionMessage = null
                viewModel.translateMessage(actionMsg.messageId, actionMsg.body)
            },
            onCopy = {
                selectedActionMessage = null
                val cleanCopy = parseReplyMessage(actionMsg.body)?.body ?: actionMsg.body
                clipboardManager.setText(AnnotatedString(cleanCopy))
                scope.launch { snackbarHostState.showSnackbar(appResources.getString(R.string.msg_copied_snackbar)) }
            },
            onReport = {
                selectedActionMessage = null
                val targetUid = actionMsg.senderPeerUuid ?: conv?.peerUuid ?: conv?.conversationId.orEmpty()
                reportTarget = targetUid to actionMsg.senderName
            },
        )
    }

    val forwardMsg = forwardingMessage
    if (forwardMsg != null) {
        ForwardMessageDialog(
            conversations = uiState.conversations.filter { it.conversationId != conversationId },
            onSelectConversation = { target ->
                forwardingMessage = null
                viewModel.forwardMessage(forwardMsg.messageId, target.conversationId) { res ->
                    scope.launch {
                        res.onSuccess { targetTitle ->
                            snackbarHostState.showSnackbar(
                                appResources.getString(R.string.msg_forwarded_snackbar, targetTitle)
                            )
                        }.onFailure { err ->
                            snackbarHostState.showSnackbar(
                                err.localizedMessage ?: "Unable to forward message."
                            )
                        }
                    }
                }
            },
            onDismiss = { forwardingMessage = null },
        )
    }
    } // GlassBackdrop
}

internal const val REPLY_PREFIX = "↩ "

internal data class ParsedReply(
    val header: String,
    val body: String,
)

internal fun formatReplyMessage(senderName: String, rawPreview: String, replyBody: String): String {
    val cleanPreview = rawPreview.replace("\n", " ").trim().take(64).ifBlank { "Message" }
    val cleanSender = senderName.trim().ifBlank { "Peer" }
    return "$REPLY_PREFIX$cleanSender: $cleanPreview\n$replyBody"
}

internal fun parseReplyMessage(body: String): ParsedReply? {
    if (!body.startsWith(REPLY_PREFIX)) return null
    val newlineIdx = body.indexOf('\n')
    if (newlineIdx <= REPLY_PREFIX.length) return null
    val header = body.substring(REPLY_PREFIX.length, newlineIdx).trim()
    val actualBody = body.substring(newlineIdx + 1)
    if (header.isBlank() || actualBody.isBlank()) return null
    return ParsedReply(header = header, body = actualBody)
}

@Composable
private fun SwipeToReplyContainer(
    messageId: String,
    onSwipeReply: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val currentOnSwipeReply by rememberUpdatedState(onSwipeReply)
    val maxOffsetPx = remember(density) { with(density) { 74.dp.toPx() } }
    val triggerThresholdPx = remember(density) { with(density) { 50.dp.toPx() } }
    val offsetX = remember(messageId) { Animatable(0f) }
    var triggered by remember(messageId) { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(messageId) {
                detectHorizontalDragGestures(
                    onDragStart = { triggered = false },
                    onDragEnd = {
                        if (triggered) {
                            currentOnSwipeReply()
                        }
                        scope.launch {
                            offsetX.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            )
                        }
                        triggered = false
                    },
                    onDragCancel = {
                        triggered = false
                        scope.launch {
                            offsetX.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            )
                        }
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        val next = (offsetX.value + dragAmount * 0.65f).coerceIn(0f, maxOffsetPx)
                        if (next > 0f || offsetX.value > 0f) {
                            change.consume()
                            scope.launch { offsetX.snapTo(next) }
                            if (!triggered && next >= triggerThresholdPx) {
                                triggered = true
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            } else if (triggered && next < triggerThresholdPx * 0.85f) {
                                triggered = false
                            }
                        }
                    },
                )
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        val progress = (offsetX.value / triggerThresholdPx).coerceIn(0f, 1f)
        if (progress > 0.05f) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = progress.coerceAtLeast(0.25f)),
                modifier = Modifier
                    .padding(start = 6.dp)
                    .size(34.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Reply,
                        contentDescription = appStr(R.string.reply_swipe_cd),
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = progress),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.value.roundToInt(), 0) },
        ) {
            content()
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatMessageBubble(
    message: MessageEntity,
    myUid: String,
    showSenderName: Boolean,
    senderPhotoPath: String? = null,
    senderThumbnailBase64: String? = null,
    senderBorderId: String = message.senderBorderId,
    senderBadges: Set<String> = emptySet(),
    nowMillis: Long,
    playbackState: VoicePlaybackState,
    translationState: MessageTranslationState? = null,
    onToggleVoicePlay: (String, String) -> Unit,
    onSeekVoice: (String, Float) -> Unit,
    onImageClick: (String) -> Unit,
    onFileClick: (MessageEntity) -> Unit,
    onToggleReaction: (String) -> Unit,
    onOpenActions: () -> Unit,
    onRetryTranslation: () -> Unit,
    onHideTranslation: () -> Unit,
) {
    val context = LocalContext.current
    val extendedColors = LocalNearChatColors.current
    val isMe = message.isFromMe
    val isSticker = message.type == MessageType.STICKER

    val reactionsMap = remember(message.reactionsJson) {
        if (message.reactionsJson.isBlank()) {
            emptyMap()
        } else {
            runCatching { Json.decodeFromString<Map<String, String>>(message.reactionsJson) }
                .getOrDefault(emptyMap())
        }
    }
    val groupedReactions = remember(reactionsMap) {
        reactionsMap.entries.groupBy({ it.value }, { it.key })
    }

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

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isMe) Alignment.End else Alignment.Start,
    ) {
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
                border = if (!isSticker && extendedColors.isGlassTheme) {
                    BorderStroke(1.dp, extendedColors.glassBorder)
                } else {
                    null
                },
                tonalElevation = if (isMe || isSticker || extendedColors.isGlassTheme) 0.dp else 1.dp,
                modifier = Modifier
                    .widthIn(max = 274.dp)
                    .clip(bubbleShape)
                    .combinedClickable(
                        onClick = { onOpenActions() },
                        onLongClick = { onOpenActions() },
                    )
                    .testTag("message_bubble_${message.messageId}"),
            ) {
                Column(
                    modifier = if (isSticker) {
                        Modifier.padding(4.dp)
                    } else {
                        Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    },
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (!message.forwardedFromName.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = textColor.copy(alpha = 0.75f),
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = appStr(R.string.msg_forwarded_from, message.forwardedFromName),
                                style = MaterialTheme.typography.labelSmall,
                                fontStyle = FontStyle.Italic,
                                color = textColor.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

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
                                        .combinedClickable(
                                            onClick = { onImageClick(path) },
                                            onLongClick = { onOpenActions() },
                                        ),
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
                                    .combinedClickable(
                                        onClick = { onFileClick(message) },
                                        onLongClick = { onOpenActions() },
                                    ),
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
                                        .size(48.dp)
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
                            val parsedReply = remember(message.body) { parseReplyMessage(message.body) }
                            if (parsedReply != null) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = textColor.copy(alpha = if (isMe) 0.16f else 0.08f),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(2.5.dp)
                                                .height(18.dp)
                                                .clip(RoundedCornerShape(2.dp))
                                                .background(if (isMe) textColor.copy(alpha = 0.85f) else MaterialTheme.colorScheme.primary),
                                        )
                                        Spacer(Modifier.width(7.dp))
                                        Text(
                                            text = parsedReply.header,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = textColor.copy(alpha = 0.88f),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Text(
                                    text = parsedReply.body,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = textColor,
                                )
                            } else {
                                Text(
                                    text = message.body,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = textColor,
                                )
                            }
                        }
                    }

                    if (translationState != null && message.type == MessageType.TEXT) {
                        HorizontalDivider(color = textColor.copy(alpha = 0.18f), thickness = 1.dp)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = if (translationState.isLoading) {
                                        appStr(R.string.ai_translating)
                                    } else {
                                        appStr(R.string.ai_translated_prefix, translationState.targetLanguageLabel)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = textColor.copy(alpha = 0.8f),
                                )
                                TextButton(
                                    onClick = onHideTranslation,
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                ) {
                                    Text(
                                        text = appStr(R.string.ai_hide_translation),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = textColor.copy(alpha = 0.85f),
                                    )
                                }
                            }
                            when {
                                translationState.isLoading -> {
                                    LinearProgressIndicator(
                                        modifier = Modifier.fillMaxWidth(),
                                        color = if (isMe) textColor else MaterialTheme.colorScheme.primary,
                                    )
                                }
                                !translationState.translatedText.isNullOrBlank() -> {
                                    Text(
                                        text = translationState.translatedText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = textColor,
                                    )
                                }
                                !translationState.error.isNullOrBlank() -> {
                                    Text(
                                        text = translationState.error,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isMe) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.error,
                                    )
                                    TextButton(
                                        onClick = onRetryTranslation,
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                    ) {
                                        Text(
                                            text = appStr(R.string.ai_error_retry),
                                            color = textColor,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Timestamp, Edited label, TTL, & Read Receipt Checkmarks
                    val metaContent: @Composable () -> Unit = {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (message.editedAt != null) {
                                Text(
                                    text = appStr(R.string.msg_edited_label),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontStyle = FontStyle.Italic,
                                    color = textColor.copy(alpha = 0.72f),
                                )
                            }
                            Text(
                                text = timeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = textColor.copy(alpha = 0.72f),
                            )
                            if (message.status == MessageStatus.SENDING && message.type == MessageType.TEXT) {
                                Text(
                                    text = appStr(R.string.chat_msg_queued),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = textColor.copy(alpha = 0.72f),
                                )
                            }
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

        if (groupedReactions.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .padding(
                        start = if (isMe) 48.dp else 38.dp,
                        end = if (isMe) 38.dp else 48.dp,
                        top = 2.dp,
                    )
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                groupedReactions.forEach { (emoji, reactorIds) ->
                    val reactedByMe = myUid in reactorIds
                    Surface(
                        shape = RoundedCornerShape(100.dp),
                        color = if (reactedByMe) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else if (extendedColors.isGlassTheme) {
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        border = BorderStroke(
                            1.dp,
                            if (reactedByMe) MaterialTheme.colorScheme.primary else extendedColors.glassBorder,
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(100.dp))
                            .clickable { onToggleReaction(emoji) }
                            .testTag("msg_reaction_pill_${message.messageId}_$emoji"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(text = emoji, style = MaterialTheme.typography.bodySmall)
                            if (reactorIds.size > 1) {
                                Text(
                                    text = reactorIds.size.toString(),
                                    style = MaterialTheme.typography.labelSmall,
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
}

@Composable
private fun MessageActionDialog(
    message: MessageEntity,
    myUid: String,
    onDismiss: () -> Unit,
    onToggleReaction: (String) -> Unit,
    onReply: () -> Unit,
    onEdit: () -> Unit,
    onForward: () -> Unit,
    onTranslate: () -> Unit,
    onCopy: () -> Unit,
    onReport: () -> Unit,
) {
    val quickEmojis = listOf("👍", "❤️", "😂", "😮", "😢", "🔥")
    val myCurrentReaction = remember(message.reactionsJson, myUid) {
        if (message.reactionsJson.isBlank()) null
        else runCatching {
            Json.decodeFromString<Map<String, String>>(message.reactionsJson)[myUid]
        }.getOrNull()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .testTag("message_action_fullscreen_dialog"),
            color = MaterialTheme.colorScheme.background.copy(alpha = 0.96f),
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
                        text = message.senderName,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = appStr(R.string.action_cancel))
                    }
                }

                // Quick Reaction Strip
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        quickEmojis.forEach { emoji ->
                            val isSelected = myCurrentReaction == emoji
                            Surface(
                                shape = CircleShape,
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .clickable { onToggleReaction(emoji) }
                                    .testTag("action_react_$emoji"),
                            ) {
                                Box(
                                    modifier = Modifier.padding(10.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(text = emoji, style = MaterialTheme.typography.headlineSmall)
                                }
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onReply)
                        .testTag("msg_action_reply"),
                ) {
                    ListItem(
                        headlineContent = { Text(appStr(R.string.reply_swipe_cd)) },
                        leadingContent = { Icon(Icons.AutoMirrored.Filled.Reply, contentDescription = null) },
                    )
                }

                if (message.isFromMe && message.type == MessageType.TEXT) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(onClick = onEdit)
                            .testTag("msg_action_edit"),
                    ) {
                        ListItem(
                            headlineContent = { Text(appStr(R.string.msg_edit_action)) },
                            leadingContent = { Icon(Icons.Filled.Edit, contentDescription = null) },
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onForward)
                        .testTag("msg_action_forward"),
                ) {
                    ListItem(
                        headlineContent = { Text(appStr(R.string.msg_forward_action)) },
                        leadingContent = { Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null) },
                    )
                }

                if (!message.isFromMe && message.type == MessageType.TEXT) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(onClick = onTranslate)
                            .testTag("msg_action_translate"),
                    ) {
                        ListItem(
                            headlineContent = { Text(appStr(R.string.ai_translate_action)) },
                            leadingContent = { Icon(Icons.Filled.Translate, contentDescription = null) },
                        )
                    }
                }

                if (message.type == MessageType.TEXT) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(onClick = onCopy)
                            .testTag("msg_action_copy"),
                    ) {
                        ListItem(
                            headlineContent = { Text(appStr(R.string.msg_copy_action)) },
                            leadingContent = { Icon(Icons.Filled.ContentCopy, contentDescription = null) },
                        )
                    }
                }

                if (!message.isFromMe) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(onClick = onReport)
                            .testTag("msg_action_report"),
                    ) {
                        ListItem(
                            headlineContent = {
                                Text(appStr(R.string.action_report), color = MaterialTheme.colorScheme.error)
                            },
                            leadingContent = {
                                Icon(
                                    Icons.Filled.Report,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ForwardMessageDialog(
    conversations: List<ConversationEntity>,
    onSelectConversation: (ConversationEntity) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .testTag("forward_message_fullscreen_dialog"),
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = appStr(R.string.msg_forward_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = appStr(R.string.action_cancel))
                    }
                }

                if (conversations.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = appStr(R.string.chats_empty_title),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(conversations, key = { it.conversationId }) { target ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onSelectConversation(target) }
                                    .testTag("forward_target_${target.conversationId}"),
                            ) {
                                ListItem(
                                    leadingContent = {
                                        PeerAvatar(
                                            displayName = target.title,
                                            colorIndex = target.avatarColorIndex,
                                            size = 42.dp,
                                            borderId = target.avatarBorderId,
                                            thumbnailBase64 = target.avatarThumbnailBase64,
                                            isGroup = target.type == ConversationType.GROUP_ROOM,
                                        )
                                    },
                                    headlineContent = {
                                        Text(
                                            text = target.title,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    supportingContent = {
                                        Text(
                                            text = if (target.transportMode == TransportMode.INTERNET) {
                                                appStr(R.string.internet_title)
                                            } else {
                                                appStr(R.string.nav_radar)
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
