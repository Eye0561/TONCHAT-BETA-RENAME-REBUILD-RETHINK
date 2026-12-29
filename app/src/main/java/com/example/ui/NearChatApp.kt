package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.DeepLinkRequest
import com.example.R
import com.example.data.local.TransportMode
import com.example.data.remote.onGoogleSignInClicked
import com.example.data.remote.attemptAutoSignIn
import com.example.notifications.NearChatNotificationManager
import com.example.ui.components.AddPersonDialog
import com.example.ui.components.CallScreenDialog
import com.example.ui.components.CreateGroupRoomDialog
import com.example.ui.components.CreateInternetRoomDialog
import com.example.ui.components.CreateStoryDialog
import com.example.ui.components.JoinRoomByCodeDialog
import com.example.ui.components.QuickActionsBottomSheet
import com.example.ui.components.StoryViewerDialog
import com.example.ui.components.SystemNotice
import com.example.ui.components.SystemNoticeAction
import com.example.ui.components.SystemNoticeTone
import com.example.ui.components.SystemNotificationOverlay
import com.example.ui.components.VerificationPairingDialog
import com.example.ui.components.glassBarContainerColor
import com.example.ui.components.glassScaffoldContainerColor
import com.example.ui.i18n.LocalAppResources
import com.example.ui.i18n.SupportedLanguages
import com.example.ui.i18n.appStr
import com.example.ui.screens.ChatDetailScreen
import com.example.ui.screens.ChatsListScreen
import com.example.ui.screens.FullScreenProfileScreen
import com.example.ui.screens.InternetChatScreen
import com.example.ui.screens.LanguageSelectionScreen
import com.example.ui.screens.NearbyRadarScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StoriesScreen
import com.example.ui.state.NearChatViewModel
import com.example.ui.theme.LocalNearChatColors
import com.example.ui.theme.NearChatTheme
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
object LanguageSelectionRoute

@Serializable
object OnboardingRoute

@Serializable
object WorkspaceRoute

@Serializable
data class ChatDetailRoute(val conversationId: String)

enum class TopTab {
    CHATS,
    RADAR,
    INTERNET,
    STORIES,
    SETTINGS,
}

@Composable
fun NearChatApp(
    viewModel: NearChatViewModel,
    deepLinkRequest: DeepLinkRequest? = null,
    onConsumeDeepLink: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val rootSnackbarHostState = remember { SnackbarHostState() }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.setAppForeground(true)
                Lifecycle.Event.ON_STOP -> viewModel.setAppForeground(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val effectiveLanguageTag = uiState.profile.appLanguageTag.ifBlank {
        SupportedLanguages.systemDefaultOrFallback()
    }
    val localizedResources = remember(context, effectiveLanguageTag) {
        SupportedLanguages.localizedContext(context, effectiveLanguageTag).resources
    }
    val isRtl = remember(effectiveLanguageTag) {
        SupportedLanguages.findByTag(effectiveLanguageTag).isRtl
    }

    CompositionLocalProvider(
        LocalAppResources provides localizedResources,
        LocalLayoutDirection provides if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
    ) {
        NearChatTheme(
            dynamicColor = uiState.profile.dynamicColor,
            appTheme = uiState.profile.appTheme,
        ) {
            if (!uiState.profile.isLoaded) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                return@NearChatTheme
            }

            val navController = rememberNavController()
            var currentTab by rememberSaveable { mutableStateOf(TopTab.CHATS) }
            var selectedSplitConversationId by rememberSaveable { mutableStateOf<String?>(null) }
            var showFullScreenProfile by rememberSaveable { mutableStateOf(false) }

            var showQuickActionsSheet by remember { mutableStateOf(false) }
            var showAddPersonDialog by remember { mutableStateOf(false) }
            var showCreateRoomDialog by remember { mutableStateOf(false) }
            var showCreateInternetRoomDialog by remember { mutableStateOf(false) }
            var showJoinInternetRoomDialog by remember { mutableStateOf(false) }
            var activeSystemNotice by remember { mutableStateOf<SystemNotice?>(null) }

            val initialStartDestination: Any = remember {
                when {
                    uiState.profile.appLanguageTag.isBlank() -> LanguageSelectionRoute
                    uiState.profile.hasCompletedOnboarding -> WorkspaceRoute
                    else -> OnboardingRoute
                }
            }
            var openCreatedConversation by remember { mutableStateOf<((String) -> Unit)?>(null) }

            var hasRequestedNotifPermission by rememberSaveable { mutableStateOf(false) }
            val notifPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission(),
                onResult = { granted ->
                    if (!granted) {
                        viewModel.setNotificationsEnabled(false)
                    }
                },
            )

            LaunchedEffect(uiState.profile.hasCompletedOnboarding, uiState.profile.notificationsEnabled) {
                if (uiState.profile.hasCompletedOnboarding) {
                    if (uiState.profile.notificationsEnabled &&
                        !hasRequestedNotifPermission &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    ) {
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.POST_NOTIFICATIONS,
                        ) == PackageManager.PERMISSION_GRANTED
                        hasRequestedNotifPermission = true
                        if (!granted) {
                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                    kotlinx.coroutines.delay(350L)
                    viewModel.startRadarIfPermitted()
                    attemptAutoSignIn(
                        context = context,
                        credentialManager = credentialManager,
                        onAuthSuccess = {},
                        onUnauthenticated = {},
                        scope = scope,
                    )
                }
            }

            LaunchedEffect(Unit) {
                viewModel.questUnlockedEvent.collect { borderId ->
                    val spec = com.example.data.preferences.AvatarBordersCatalog.borderById(borderId)
                    val borderName = localizedResources.getString(spec.nameRes)
                    activeSystemNotice = SystemNotice(
                        title = localizedResources.getString(R.string.sys_notify_quest_title),
                        message = localizedResources.getString(R.string.quest_unlocked_banner, borderName),
                        tone = SystemNoticeTone.REWARD,
                        actionLabel = localizedResources.getString(R.string.sys_action_view_borders),
                        onAction = { showFullScreenProfile = true },
                    )
                }
            }

            LaunchedEffect(Unit) {
                viewModel.systemNoticeEvent.collect { req ->
                    val actionLabel = when (req.action) {
                        SystemNoticeAction.OPEN_NEARBY -> localizedResources.getString(R.string.sys_action_open_nearby)
                        SystemNoticeAction.GRANT_PERMISSIONS -> localizedResources.getString(R.string.sys_action_grant_perms)
                        SystemNoticeAction.OPEN_SETTINGS -> localizedResources.getString(R.string.sys_action_open_settings)
                        SystemNoticeAction.VIEW_BORDERS -> localizedResources.getString(R.string.sys_action_view_borders)
                        SystemNoticeAction.LINK_ACCOUNT -> localizedResources.getString(R.string.sys_action_link_account)
                        SystemNoticeAction.NONE -> null
                    }
                    val onAction: (() -> Unit)? = when (req.action) {
                        SystemNoticeAction.OPEN_NEARBY -> { { currentTab = TopTab.RADAR } }
                        SystemNoticeAction.GRANT_PERMISSIONS -> { { currentTab = TopTab.RADAR } }
                        SystemNoticeAction.OPEN_SETTINGS -> { { currentTab = TopTab.SETTINGS } }
                        SystemNoticeAction.VIEW_BORDERS -> { { showFullScreenProfile = true } }
                        SystemNoticeAction.LINK_ACCOUNT -> { { showAddPersonDialog = true } }
                        SystemNoticeAction.NONE -> null
                    }
                    val resolvedTitle = req.title.ifBlank {
                        when (req.tone) {
                            SystemNoticeTone.REWARD -> localizedResources.getString(R.string.sys_notify_quest_title)
                            SystemNoticeTone.ALERT -> localizedResources.getString(R.string.sys_notify_error_title)
                            SystemNoticeTone.INFO -> localizedResources.getString(R.string.sys_notify_title)
                        }
                    }
                    activeSystemNotice = SystemNotice(
                        title = resolvedTitle,
                        message = req.message,
                        tone = req.tone,
                        actionLabel = actionLabel,
                        onAction = onAction,
                    )
                }
            }

            LaunchedEffect(deepLinkRequest?.id, uiState.profile.isLoaded) {
                val req = deepLinkRequest ?: return@LaunchedEffect
                if (!uiState.profile.isLoaded) return@LaunchedEffect
                if (!req.conversationId.isNullOrBlank()) {
                    currentTab = TopTab.CHATS
                    val opener = openCreatedConversation
                    if (opener != null) {
                        opener(req.conversationId)
                    } else {
                        navController.navigate(ChatDetailRoute(req.conversationId))
                    }
                } else if (req.openTab == NearChatNotificationManager.TAB_RADAR) {
                    currentTab = TopTab.RADAR
                }
                onConsumeDeepLink()
            }

            Box(modifier = Modifier.fillMaxSize()) {
                NavHost(
                    navController = navController,
                    startDestination = initialStartDestination,
                ) {
                    composable<LanguageSelectionRoute> {
                        LanguageSelectionScreen(
                            initialLanguageTag = uiState.profile.appLanguageTag,
                            onContinue = { selectedTag ->
                                viewModel.setAppLanguageTag(selectedTag)
                                val next: Any = if (uiState.profile.hasCompletedOnboarding) {
                                    WorkspaceRoute
                                } else {
                                    OnboardingRoute
                                }
                                navController.navigate(next) {
                                    popUpTo<LanguageSelectionRoute> { inclusive = true }
                                }
                            },
                        )
                    }

                    composable<OnboardingRoute> {
                        OnboardingScreen(
                            profile = uiState.profile,
                            currentUser = uiState.currentUser,
                            onGoogleSignIn = {
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    onAuthSuccess = {
                                        activeSystemNotice = SystemNotice(
                                            title = localizedResources.getString(R.string.sys_notify_account_title),
                                            message = "Signed in successfully. Your profile is now linked with both Online & Nearby UIDs.",
                                            tone = SystemNoticeTone.INFO,
                                        )
                                    },
                                    onAuthError = { err ->
                                        activeSystemNotice = SystemNotice(
                                            title = localizedResources.getString(R.string.sys_notify_error_title),
                                            message = err,
                                            tone = SystemNoticeTone.ALERT,
                                        )
                                    },
                                    scope = scope,
                                )
                            },
                            onSaveCroppedAvatar = viewModel::saveCroppedAvatarBitmap,
                            onClearPhoto = viewModel::clearAvatarPhoto,
                            onComplete = { nickname, borderId, colorIndex ->
                                viewModel.saveProfile(nickname, borderId, colorIndex, completeOnboarding = true)
                                navController.navigate(WorkspaceRoute) {
                                    popUpTo<OnboardingRoute> { inclusive = true }
                                }
                            },
                        )
                    }

                    composable<WorkspaceRoute> {
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val isExpanded = maxWidth >= 600.dp
                            val totalUnread = uiState.conversations.sumOf { it.unreadCount }
                            val storiesCount = uiState.stories.size
                            val nearbyCount = uiState.discoveredPeers.size + uiState.connectedSessions.size
                            val internetUnread = uiState.conversations
                                .filter { it.transportMode == TransportMode.INTERNET }
                                .sumOf { it.unreadCount }

                            val openConversation: (String) -> Unit = { convId ->
                                if (isExpanded) {
                                    selectedSplitConversationId = convId
                                    currentTab = TopTab.CHATS
                                } else {
                                    navController.navigate(ChatDetailRoute(convId))
                                }
                            }
                            LaunchedEffect(isExpanded) {
                                openCreatedConversation = openConversation
                            }

                            val extendedColors = LocalNearChatColors.current
                            val navDividerColor = if (extendedColors.isGlassTheme) {
                                extendedColors.glassBorder
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            }

                            if (isExpanded) {
                                Row(modifier = Modifier.fillMaxSize()) {
                                    NavigationRail(
                                        containerColor = glassBarContainerColor(),
                                        windowInsets = WindowInsets(0, 0, 0, 0),
                                        modifier = Modifier.fillMaxHeight(),
                                    ) {
                                        Spacer(Modifier.size(16.dp))
                                        TopTab.entries.forEach { tab ->
                                            val selected = currentTab == tab
                                            NavigationRailItem(
                                                selected = selected,
                                                onClick = { currentTab = tab },
                                                icon = {
                                                    TabIcon(
                                                        tab = tab,
                                                        selected = selected,
                                                        totalUnread = totalUnread,
                                                        storiesCount = storiesCount,
                                                        nearbyCount = nearbyCount,
                                                        internetUnread = internetUnread,
                                                    )
                                                },
                                                label = {
                                                    Text(
                                                        text = tabLabel(tab),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                },
                                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}"),
                                            )
                                        }
                                    }
                                    VerticalDivider(thickness = 1.dp, color = navDividerColor)

                                    Box(modifier = Modifier.weight(1f)) {
                                        when (currentTab) {
                                            TopTab.CHATS -> {
                                                Row(modifier = Modifier.fillMaxSize()) {
                                                    ChatsListScreen(
                                                        uiState = uiState,
                                                        selectedConversationId = selectedSplitConversationId,
                                                        onSelectConversation = openConversation,
                                                        onSearchQueryChange = viewModel::onSearchQueryChange,
                                                        onFilterChange = viewModel::onFilterChange,
                                                        onOpenRadar = { currentTab = TopTab.RADAR },
                                                        onOpenQuickActions = { showQuickActionsSheet = true },
                                                        onOpenAddPerson = { showAddPersonDialog = true },
                                                        onOpenProfile = { showFullScreenProfile = true },
                                                        modifier = Modifier.width(360.dp),
                                                    )
                                                    VerticalDivider(thickness = 1.dp, color = navDividerColor)
                                                    val activeId = selectedSplitConversationId
                                                    if (activeId != null) {
                                                        ChatDetailScreen(
                                                            conversationId = activeId,
                                                            viewModel = viewModel,
                                                            showBackButton = false,
                                                            onBack = { selectedSplitConversationId = null },
                                                            onOpenRadar = { currentTab = TopTab.RADAR },
                                                            modifier = Modifier.weight(1f),
                                                        )
                                                    } else {
                                                        Box(
                                                            modifier = Modifier.weight(1f).fillMaxHeight(),
                                                            contentAlignment = Alignment.Center,
                                                        ) {
                                                            Text(
                                                                text = appStr(R.string.split_pane_empty),
                                                                style = MaterialTheme.typography.titleMedium,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                            TopTab.STORIES -> {
                                                StoriesScreen(
                                                    uiState = uiState,
                                                    onAddStory = { viewModel.setShowCreateStoryDialog(true) },
                                                    onSelectStory = { story -> viewModel.selectStory(story) },
                                                    onOpenProfile = { showFullScreenProfile = true },
                                                )
                                            }
                                            TopTab.RADAR -> {
                                                NearbyRadarScreen(
                                                    uiState = uiState,
                                                    onRefreshEnvironment = viewModel::refreshPermissionsAndRadios,
                                                    onToggleRadar = viewModel::toggleRadar,
                                                    onStartRadarIfPermitted = viewModel::startRadarIfPermitted,
                                                    onConnectToPeer = viewModel::connectToPeer,
                                                    onDisconnectEndpoint = viewModel::disconnectEndpoint,
                                                    onOpenDirectChat = { session ->
                                                        viewModel.openDirectChat(session, openConversation)
                                                    },
                                                    onJoinRoom = { room ->
                                                        viewModel.joinGroupRoom(room, openConversation)
                                                    },
                                                    onCreateRoomClick = { showCreateRoomDialog = true },
                                                    onDismissStatus = viewModel::dismissStatusMessage,
                                                    onOpenProfile = { showFullScreenProfile = true },
                                                    onReportPeer = { targetUid, targetName, reason ->
                                                        viewModel.submitReport(targetUid, targetName, reason)
                                                    },
                                                )
                                            }
                                            TopTab.INTERNET -> {
                                                InternetChatScreen(
                                                    uiState = uiState,
                                                    onSearchQueryChange = viewModel::onSearchQueryChange,
                                                    onOpenQuickActions = { showQuickActionsSheet = true },
                                                    onCreateInternetRoomClick = { showCreateInternetRoomDialog = true },
                                                    onJoinInternetRoomClick = { showJoinInternetRoomDialog = true },
                                                    onOpenConversation = openConversation,
                                                    onOpenProfile = { showFullScreenProfile = true },
                                                )
                                            }
                                            TopTab.SETTINGS -> {
                                                SettingsScreen(
                                                    profile = uiState.profile,
                                                    currentUser = uiState.currentUser,
                                                    isEmailVerified = uiState.isEmailVerified,
                                                    isCheckingVerification = uiState.isCheckingVerification,
                                                    localKeyFingerprint = uiState.localKeyFingerprint,
                                                    reportLogs = uiState.reportLogs,
                                                    bannedUsers = uiState.bannedUsers,
                                                    onOpenProfile = { showFullScreenProfile = true },
                                                    onSelectAppTheme = viewModel::updateAppTheme,
                                                    onToggleDynamicColor = viewModel::setDynamicColor,
                                                    onChangeLanguage = viewModel::setAppLanguageTag,
                                                    onToggleNotifications = viewModel::setNotificationsEnabled,
                                                    onToggleAutoAcceptKnownPeers = viewModel::setAutoAcceptKnownPeers,
                                                    onSendVerificationEmail = viewModel::sendVerificationEmail,
                                                    onRefreshVerificationStatus = viewModel::refreshEmailVerificationStatus,
                                                    onClearAllHistory = {
                                                        selectedSplitConversationId = null
                                                        viewModel.clearAllHistory()
                                                    },
                                                    onSignedOut = viewModel::clearInternetSearchState,
                                                    onUnlinkedLogout = {
                                                        selectedSplitConversationId = null
                                                        viewModel.clearAllDataForUnlinkedLogout {
                                                            navController.navigate(OnboardingRoute) {
                                                                popUpTo<WorkspaceRoute> { inclusive = true }
                                                            }
                                                        }
                                                    },
                                                    onGrantBorder = viewModel::grantBorderToUser,
                                                    onGrantBadge = viewModel::grantBadgeToUser,
                                                    onBanUser = viewModel::banUser,
                                                    onUnbanUser = viewModel::unbanUser,
                                                    onSearchUsers = viewModel::searchDirectoryUsersForAdmin,
                                                    onPickWallpaperUri = viewModel::setChatWallpaperUri,
                                                    onSelectWallpaperPreset = viewModel::selectChatWallpaperPreset,
                                                    onChangeWallpaperDim = viewModel::setChatWallpaperDim,
                                                    onClearWallpaper = viewModel::clearChatWallpaper,
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                Scaffold(
                                    containerColor = glassScaffoldContainerColor(),
                                    bottomBar = {
                                        Column {
                                            HorizontalDivider(thickness = 1.dp, color = navDividerColor)
                                            NavigationBar(
                                                containerColor = glassBarContainerColor(),
                                            ) {
                                                TopTab.entries.forEach { tab ->
                                                    val selected = currentTab == tab
                                                    NavigationBarItem(
                                                        selected = selected,
                                                        onClick = { currentTab = tab },
                                                        icon = {
                                                            TabIcon(
                                                                tab = tab,
                                                                selected = selected,
                                                                totalUnread = totalUnread,
                                                                storiesCount = storiesCount,
                                                                nearbyCount = nearbyCount,
                                                                internetUnread = internetUnread,
                                                            )
                                                        },
                                                        label = {
                                                            Text(
                                                                text = tabLabel(tab),
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                            )
                                                        },
                                                        modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}"),
                                                    )
                                                }
                                            }
                                        }
                                    },
                                ) { innerPadding ->
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(bottom = innerPadding.calculateBottomPadding())
                                    ) {
                                        when (currentTab) {
                                            TopTab.CHATS -> {
                                                ChatsListScreen(
                                                    uiState = uiState,
                                                    selectedConversationId = null,
                                                    onSelectConversation = openConversation,
                                                    onSearchQueryChange = viewModel::onSearchQueryChange,
                                                    onFilterChange = viewModel::onFilterChange,
                                                    onOpenRadar = { currentTab = TopTab.RADAR },
                                                    onOpenQuickActions = { showQuickActionsSheet = true },
                                                    onOpenAddPerson = { showAddPersonDialog = true },
                                                    onOpenProfile = { showFullScreenProfile = true },
                                                )
                                            }
                                            TopTab.STORIES -> {
                                                StoriesScreen(
                                                    uiState = uiState,
                                                    onAddStory = { viewModel.setShowCreateStoryDialog(true) },
                                                    onSelectStory = { story -> viewModel.selectStory(story) },
                                                    onOpenProfile = { showFullScreenProfile = true },
                                                )
                                            }
                                            TopTab.RADAR -> {
                                                NearbyRadarScreen(
                                                    uiState = uiState,
                                                    onRefreshEnvironment = viewModel::refreshPermissionsAndRadios,
                                                    onToggleRadar = viewModel::toggleRadar,
                                                    onStartRadarIfPermitted = viewModel::startRadarIfPermitted,
                                                    onConnectToPeer = viewModel::connectToPeer,
                                                    onDisconnectEndpoint = viewModel::disconnectEndpoint,
                                                    onOpenDirectChat = { session ->
                                                        viewModel.openDirectChat(session, openConversation)
                                                    },
                                                    onJoinRoom = { room ->
                                                        viewModel.joinGroupRoom(room, openConversation)
                                                    },
                                                    onCreateRoomClick = { showCreateRoomDialog = true },
                                                    onDismissStatus = viewModel::dismissStatusMessage,
                                                    onOpenProfile = { showFullScreenProfile = true },
                                                    onReportPeer = { targetUid, targetName, reason ->
                                                        viewModel.submitReport(targetUid, targetName, reason)
                                                    },
                                                )
                                            }
                                            TopTab.INTERNET -> {
                                                InternetChatScreen(
                                                    uiState = uiState,
                                                    onSearchQueryChange = viewModel::onSearchQueryChange,
                                                    onOpenQuickActions = { showQuickActionsSheet = true },
                                                    onCreateInternetRoomClick = { showCreateInternetRoomDialog = true },
                                                    onJoinInternetRoomClick = { showJoinInternetRoomDialog = true },
                                                    onOpenConversation = openConversation,
                                                    onOpenProfile = { showFullScreenProfile = true },
                                                )
                                            }
                                            TopTab.SETTINGS -> {
                                                SettingsScreen(
                                                    profile = uiState.profile,
                                                    currentUser = uiState.currentUser,
                                                    isEmailVerified = uiState.isEmailVerified,
                                                    isCheckingVerification = uiState.isCheckingVerification,
                                                    localKeyFingerprint = uiState.localKeyFingerprint,
                                                    reportLogs = uiState.reportLogs,
                                                    bannedUsers = uiState.bannedUsers,
                                                    onOpenProfile = { showFullScreenProfile = true },
                                                    onSelectAppTheme = viewModel::updateAppTheme,
                                                    onToggleDynamicColor = viewModel::setDynamicColor,
                                                    onChangeLanguage = viewModel::setAppLanguageTag,
                                                    onToggleNotifications = viewModel::setNotificationsEnabled,
                                                    onToggleAutoAcceptKnownPeers = viewModel::setAutoAcceptKnownPeers,
                                                    onSendVerificationEmail = viewModel::sendVerificationEmail,
                                                    onRefreshVerificationStatus = viewModel::refreshEmailVerificationStatus,
                                                    onClearAllHistory = viewModel::clearAllHistory,
                                                    onSignedOut = viewModel::clearInternetSearchState,
                                                    onUnlinkedLogout = {
                                                        viewModel.clearAllDataForUnlinkedLogout {
                                                            navController.navigate(OnboardingRoute) {
                                                                popUpTo<WorkspaceRoute> { inclusive = true }
                                                            }
                                                        }
                                                    },
                                                    onGrantBorder = viewModel::grantBorderToUser,
                                                    onGrantBadge = viewModel::grantBadgeToUser,
                                                    onBanUser = viewModel::banUser,
                                                    onUnbanUser = viewModel::unbanUser,
                                                    onSearchUsers = viewModel::searchDirectoryUsersForAdmin,
                                                    onPickWallpaperUri = viewModel::setChatWallpaperUri,
                                                    onSelectWallpaperPreset = viewModel::selectChatWallpaperPreset,
                                                    onChangeWallpaperDim = viewModel::setChatWallpaperDim,
                                                    onClearWallpaper = viewModel::clearChatWallpaper,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    composable<ChatDetailRoute> { backStackEntry ->
                        val route = backStackEntry.toRoute<ChatDetailRoute>()
                        ChatDetailScreen(
                            conversationId = route.conversationId,
                            viewModel = viewModel,
                            showBackButton = true,
                            onBack = { navController.popBackStack() },
                            onOpenRadar = {
                                currentTab = TopTab.RADAR
                                navController.popBackStack()
                            },
                        )
                    }
                }

                if (showFullScreenProfile) {
                    BackHandler { showFullScreenProfile = false }
                    FullScreenProfileScreen(
                        profile = uiState.profile,
                        currentUser = uiState.currentUser,
                        isEmailVerified = uiState.isEmailVerified,
                        localKeyFingerprint = uiState.localKeyFingerprint,
                        reportLogs = uiState.reportLogs,
                        bannedUsers = uiState.bannedUsers,
                        onSaveProfile = { name, borderId, color ->
                            viewModel.saveProfile(name, borderId, color, completeOnboarding = true)
                        },
                        onSelectBorder = viewModel::selectAvatarBorder,
                        onSaveCroppedAvatar = viewModel::saveCroppedAvatarBitmap,
                        onClearPhoto = viewModel::clearAvatarPhoto,
                        onSaveCroppedBanner = viewModel::saveCroppedBannerBitmap,
                        onClearBanner = viewModel::clearBannerPhoto,
                        onUpdateBio = viewModel::updateBio,
                        onUpdateSocialLink = viewModel::updateSocialLink,
                        onUpdateGender = viewModel::updateGender,
                        onUpdateAnimatedBannerStyle = viewModel::updateAnimatedBannerStyle,
                        onGrantBorder = viewModel::grantBorderToUser,
                        onGrantBadge = viewModel::grantBadgeToUser,
                        onBanUser = viewModel::banUser,
                        onUnbanUser = viewModel::unbanUser,
                        onSearchUsersForAdmin = viewModel::searchDirectoryUsersForAdmin,
                        onDismiss = { showFullScreenProfile = false },
                    )
                }

                SnackbarHost(
                    hostState = rootSnackbarHostState,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }

            val navigateToConversation: (String) -> Unit = { convId ->
                currentTab = TopTab.CHATS
                val opener = openCreatedConversation
                if (opener != null) {
                    opener(convId)
                } else {
                    navController.navigate(ChatDetailRoute(convId))
                }
            }

            val pending = uiState.pendingConnections.firstOrNull()
            if (pending != null) {
                VerificationPairingDialog(
                    pending = pending,
                    onAccept = { viewModel.acceptPendingConnection(pending.endpointId) },
                    onReject = { viewModel.rejectPendingConnection(pending.endpointId) },
                )
            }

            if (showQuickActionsSheet) {
                QuickActionsBottomSheet(
                    onDismiss = { showQuickActionsSheet = false },
                    onAddPersonClick = { showAddPersonDialog = true },
                    onFindNearbyClick = { currentTab = TopTab.RADAR },
                    onNewLocalRoomClick = { showCreateRoomDialog = true },
                    onNewInternetRoomClick = {
                        if (uiState.currentUser == null) {
                            showAddPersonDialog = true
                        } else {
                            showCreateInternetRoomDialog = true
                        }
                    },
                    onJoinRoomCodeClick = {
                        if (uiState.currentUser == null) {
                            showAddPersonDialog = true
                        } else {
                            showJoinInternetRoomDialog = true
                        }
                    },
                )
            }

            if (showAddPersonDialog) {
                AddPersonDialog(
                    userNumber = uiState.profile.userNumber,
                    isSignedIn = uiState.currentUser != null,
                    isEmailVerified = uiState.isEmailVerified,
                    isCheckingVerification = uiState.isCheckingVerification,
                    searchQuery = uiState.internetSearchQuery,
                    searchResults = uiState.internetSearchResults,
                    isSearching = uiState.isSearchingInternetUsers,
                    searchError = uiState.internetSearchError,
                    onSearchQueryChange = viewModel::onInternetSearchQueryChange,
                    onRunSearch = { viewModel.searchInternetUsers() },
                    onSendVerificationEmail = viewModel::sendVerificationEmail,
                    onRefreshVerificationStatus = viewModel::refreshEmailVerificationStatus,
                    onSelectPeer = { peer ->
                        viewModel.openInternetDirectChat(
                            peer = peer,
                            onReady = { convId ->
                                showAddPersonDialog = false
                                viewModel.clearInternetSearchState()
                                navigateToConversation(convId)
                            },
                            onError = { err ->
                                activeSystemNotice = SystemNotice(
                                    title = localizedResources.getString(R.string.sys_notify_error_title),
                                    message = err,
                                    tone = SystemNoticeTone.ALERT,
                                )
                            },
                        )
                    },
                    onDismiss = { showAddPersonDialog = false },
                )
            }

            if (showCreateRoomDialog) {
                CreateGroupRoomDialog(
                    onDismiss = { showCreateRoomDialog = false },
                    onCreate = { title, ttlSeconds ->
                        showCreateRoomDialog = false
                        viewModel.createGroupRoom(title, ttlSeconds, navigateToConversation)
                    },
                )
            }

            if (showCreateInternetRoomDialog) {
                CreateInternetRoomDialog(
                    suggestedPeers = uiState.internetSearchResults,
                    onDismiss = { showCreateInternetRoomDialog = false },
                    onCreate = { title, ttl, invited ->
                        showCreateInternetRoomDialog = false
                        viewModel.createInternetGroupRoom(
                            title = title,
                            ttlSeconds = ttl,
                            invitedPeers = invited,
                            onCreated = navigateToConversation,
                            onError = { err ->
                                activeSystemNotice = SystemNotice(
                                    title = localizedResources.getString(R.string.sys_notify_error_title),
                                    message = err,
                                    tone = SystemNoticeTone.ALERT,
                                )
                            },
                        )
                    },
                )
            }

            if (showJoinInternetRoomDialog) {
                JoinRoomByCodeDialog(
                    onDismiss = { showJoinInternetRoomDialog = false },
                    onJoin = { code ->
                        showJoinInternetRoomDialog = false
                        viewModel.joinInternetGroupRoomByCode(
                            roomCode = code,
                            onJoined = navigateToConversation,
                            onError = { err ->
                                activeSystemNotice = SystemNotice(
                                    title = localizedResources.getString(R.string.sys_notify_error_title),
                                    message = err,
                                    tone = SystemNoticeTone.ALERT,
                                )
                            },
                        )
                    },
                )
            }

            if (uiState.showCreateStoryDialog) {
                CreateStoryDialog(
                    onDismiss = { viewModel.setShowCreateStoryDialog(false) },
                    onCreateStory = { text, mediaType, gradientIndex, photoUri, fontStyle, textAlign ->
                        viewModel.shareStory(
                            text = text,
                            mediaType = mediaType,
                            gradientIndex = gradientIndex,
                            photoUri = photoUri,
                            fontStyle = fontStyle,
                            textAlign = textAlign,
                        )
                        scope.launch {
                            rootSnackbarHostState.showSnackbar("Story shared for 24 hours!")
                        }
                    },
                )
            }

            val viewingStory = uiState.selectedStory
            if (viewingStory != null) {
                val viewerStories = remember(uiState.stories, viewingStory) {
                    if (uiState.stories.any { it.id == viewingStory.id }) uiState.stories
                    else listOf(viewingStory)
                }
                val currentViewerUid = uiState.currentUser?.uid ?: uiState.profile.peerUuid.ifBlank { "local_user" }
                StoryViewerDialog(
                    stories = viewerStories,
                    initialStoryId = viewingStory.id,
                    currentUid = currentViewerUid,
                    onDismiss = { viewModel.selectStory(null) },
                    onStoryViewed = { s -> viewModel.markStoryViewed(s) },
                    onReply = { s, replyText ->
                        viewModel.replyToStory(s, replyText)
                        viewModel.selectStory(null)
                        scope.launch {
                            rootSnackbarHostState.showSnackbar("Reply sent to ${s.authorName}")
                        }
                    },
                    onReact = { s, emoji ->
                        viewModel.reactToStory(s, emoji)
                    },
                    onDelete = { s ->
                        viewModel.deleteStory(s)
                        scope.launch {
                            rootSnackbarHostState.showSnackbar("Story deleted")
                        }
                    },
                )
            }

            val activeCall = uiState.activeCallState
            if (activeCall != null) {
                CallScreenDialog(
                    callState = activeCall,
                    onAccept = viewModel::acceptIncomingCall,
                    onDeclineOrEnd = viewModel::declineOrEndCall,
                    onToggleMute = viewModel::toggleCallMute,
                    onToggleSpeaker = viewModel::toggleCallSpeaker,
                    onToggleCamera = viewModel::toggleCallCamera,
                    onFlipCamera = viewModel::flipCallCamera,
                    onLocalVideoFrame = viewModel::sendLocalVideoFrame,
                    onPermissionsGranted = viewModel::onCallPermissionsGranted,
                )
            }

            val banReason = uiState.banReason
            if (!banReason.isNullOrBlank()) {
                val banDoc = uiState.activeBanDoc
                val nowMs by viewModel.clockTicker.collectAsStateWithLifecycle()
                val remainingLabel = remember(banDoc?.expiresAtLong, nowMs) {
                    val exp = banDoc?.expiresAtLong ?: 0L
                    if (exp <= 0L) {
                        null
                    } else {
                        val rem = (exp - nowMs).coerceAtLeast(0L)
                        val days = rem / 86_400_000L
                        val hours = (rem % 86_400_000L) / 3_600_000L
                        val mins = (rem % 3_600_000L) / 60_000L
                        val secs = (rem % 60_000L) / 1_000L
                        when {
                            days > 0L -> "${days}d ${hours}h ${mins}m"
                            hours > 0L -> "${hours}h ${mins}m ${secs}s"
                            else -> "${mins}m ${secs}s"
                        }
                    }
                }
                val appealContact = banDoc?.appealContact?.ifBlank { "eyediamond89@gmail.com" } ?: "eyediamond89@gmail.com"
                val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current

                androidx.compose.ui.window.Dialog(
                    onDismissRequest = {},
                    properties = androidx.compose.ui.window.DialogProperties(
                        usePlatformDefaultWidth = false,
                        dismissOnBackPress = false,
                        dismissOnClickOutside = false,
                    ),
                ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("banned_account_fullscreen_dialog"),
                        color = MaterialTheme.colorScheme.background,
                    ) {
                        androidx.compose.foundation.layout.Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(28.dp),
                            verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "Account Suspended",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error,
                            )
                            Spacer(Modifier.size(12.dp))
                            Text(
                                text = banReason,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            )
                            Spacer(Modifier.size(16.dp))
                            Surface(
                                shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                            ) {
                                Text(
                                    text = if (remainingLabel != null) {
                                        appStr(R.string.ban_expires_in, remainingLabel)
                                    } else {
                                        appStr(R.string.ban_permanent_label)
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                )
                            }
                            Spacer(Modifier.size(12.dp))
                            androidx.compose.material3.OutlinedButton(
                                onClick = {
                                    clipboard.setText(androidx.compose.ui.text.AnnotatedString(appealContact))
                                    scope.launch {
                                        rootSnackbarHostState.showSnackbar("Appeal email copied: $appealContact")
                                    }
                                },
                                modifier = Modifier.testTag("banned_appeal_copy_button"),
                            ) {
                                Text(appStr(R.string.ban_appeal_label, appealContact))
                            }
                            Spacer(Modifier.size(24.dp))
                            androidx.compose.material3.Button(
                                onClick = {
                                    com.example.data.remote.signOutGoogle(
                                        credentialManager = credentialManager,
                                        scope = scope,
                                        onSignOutComplete = {
                                            viewModel.clearInternetSearchState()
                                        },
                                    )
                                },
                                modifier = Modifier.testTag("banned_sign_out_button"),
                            ) {
                                Text("Sign Out & Use Offline Nearby")
                            }
                        }
                    }
                }
            }

            val systemNotice = activeSystemNotice
            if (systemNotice != null && uiState.banReason.isNullOrBlank()) {
                SystemNotificationOverlay(
                    notice = systemNotice,
                    onDismiss = {
                        activeSystemNotice = null
                        if (!uiState.statusMessage.isNullOrBlank()) {
                            viewModel.dismissStatusMessage()
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun TabIcon(
    tab: TopTab,
    selected: Boolean,
    totalUnread: Int,
    storiesCount: Int,
    nearbyCount: Int,
    internetUnread: Int,
) {
    val icon = when (tab) {
        TopTab.CHATS -> if (selected) Icons.AutoMirrored.Filled.Chat else Icons.AutoMirrored.Outlined.Chat
        TopTab.STORIES -> if (selected) Icons.Filled.AutoStories else Icons.Outlined.AutoStories
        TopTab.RADAR -> if (selected) Icons.Filled.Radar else Icons.Outlined.Radar
        TopTab.INTERNET -> if (selected) Icons.Filled.Cloud else Icons.Outlined.Cloud
        TopTab.SETTINGS -> if (selected) Icons.Filled.Settings else Icons.Outlined.Settings
    }
    val badgeCount = when (tab) {
        TopTab.CHATS -> totalUnread
        TopTab.STORIES -> storiesCount
        TopTab.RADAR -> nearbyCount
        TopTab.INTERNET -> internetUnread
        TopTab.SETTINGS -> 0
    }

    if (badgeCount > 0) {
        BadgedBox(
            badge = {
                Badge {
                    Text(badgeCount.coerceAtMost(99).toString())
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = tabLabel(tab))
        }
    } else {
        Icon(imageVector = icon, contentDescription = tabLabel(tab))
    }
}

@Composable
private fun tabLabel(tab: TopTab): String = when (tab) {
    TopTab.CHATS -> appStr(R.string.nav_chats)
    TopTab.STORIES -> appStr(R.string.stories_tab_title)
    TopTab.RADAR -> appStr(R.string.nav_radar)
    TopTab.INTERNET -> appStr(R.string.nav_internet)
    TopTab.SETTINGS -> appStr(R.string.settings_title)
}
