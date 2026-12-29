package com.example.ui.state

import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ai.GeminiAiRepository
import com.example.data.local.ConversationEntity
import com.example.data.local.MessageEntity
import com.example.data.local.PeerEntity
import com.example.data.p2p.ConnectedPeerSession
import com.example.data.p2p.DiscoveredPeer
import com.example.data.p2p.DiscoveredRoom
import com.example.data.p2p.NearbyMeshCoordinator
import com.example.data.p2p.PendingConnection
import com.example.data.p2p.RadioStatus
import com.example.data.preferences.CustomStickerItem
import com.example.data.preferences.UserProfile
import com.example.data.remote.DirectoryUser
import com.example.data.remote.StoryItem
import com.example.data.remote.StoryMediaType
import com.example.data.remote.UserReportDoc
import com.example.data.repository.ChatRepository
import com.example.media.VoiceAudioController
import com.example.media.VoicePlaybackState
import com.example.media.VoiceRecordingState
import com.example.ui.components.SystemNoticeAction
import com.example.ui.components.SystemNoticeRequest
import com.example.ui.components.SystemNoticeTone
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ConversationFilter {
    ALL,
    PEOPLE,
    ROOMS,
    NEARBY,
    INTERNET,
}

data class NearChatUiState(
    val profile: UserProfile = UserProfile(),
    val conversations: List<ConversationEntity> = emptyList(),
    val peers: List<PeerEntity> = emptyList(),
    val onlinePeerUuids: Set<String> = emptySet(),
    val discoveredPeers: List<DiscoveredPeer> = emptyList(),
    val pendingConnections: List<PendingConnection> = emptyList(),
    val connectedSessions: Map<String, ConnectedPeerSession> = emptyMap(),
    val discoveredRooms: List<DiscoveredRoom> = emptyList(),
    val isRadarActive: Boolean = false,
    val hasNearbyPermissions: Boolean = false,
    val radioStatus: RadioStatus = RadioStatus(),
    val statusMessage: String? = null,
    val relayStatusMessage: String? = null,
    val searchQuery: String = "",
    val conversationFilter: ConversationFilter = ConversationFilter.ALL,
    val currentUser: FirebaseUser? = null,
    val isEmailVerified: Boolean = false,
    val isCheckingVerification: Boolean = false,
    val internetSearchQuery: String = "",
    val internetSearchResults: List<DirectoryUser> = emptyList(),
    val isSearchingInternetUsers: Boolean = false,
    val internetSearchError: String? = null,
    val localKeyFingerprint: String = "",
    val customStickers: List<CustomStickerItem> = emptyList(),
    val stories: List<StoryItem> = emptyList(),
    val selectedStory: StoryItem? = null,
    val showCreateStoryDialog: Boolean = false,
    val reportLogs: List<UserReportDoc> = emptyList(),
    val bannedUsers: List<com.example.data.remote.BannedUserDoc> = emptyList(),
    val banReason: String? = null,
    val activeBanDoc: com.example.data.remote.BannedUserDoc? = null,
    val activeCallState: ChatRepository.ActiveCallState? = null,
)

data class SmartReplyUiState(
    val conversationId: String? = null,
    val suggestions: List<String> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
)

data class MessageTranslationState(
    val translatedText: String? = null,
    val targetLanguageLabel: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
)

class NearChatViewModel(
    private val repository: ChatRepository,
    private val aiRepository: GeminiAiRepository = GeminiAiRepository(),
) : ViewModel() {

    private val mesh: NearbyMeshCoordinator = repository.mesh
    private val audio: VoiceAudioController = repository.audioController

    private val searchQuery = MutableStateFlow("")
    private val conversationFilter = MutableStateFlow(ConversationFilter.ALL)
    private val hasNearbyPermissions = MutableStateFlow(false)
    private val radioStatus = MutableStateFlow(RadioStatus())

    private val internetSearchQuery = MutableStateFlow("")
    private val internetSearchResults = MutableStateFlow<List<DirectoryUser>>(emptyList())
    private val isSearchingInternetUsers = MutableStateFlow(false)
    private val internetSearchError = MutableStateFlow<String?>(null)
    private val localKeyFingerprint = MutableStateFlow("")
    private val customStickers = MutableStateFlow<List<CustomStickerItem>>(emptyList())
    private val isEmailVerifiedOverride = MutableStateFlow<Boolean?>(null)
    private val isCheckingVerification = MutableStateFlow(false)
    private val selectedStory = MutableStateFlow<StoryItem?>(null)
    private val showCreateStoryDialog = MutableStateFlow(false)

    private val _smartReplyState = MutableStateFlow(SmartReplyUiState())
    val smartReplyState: StateFlow<SmartReplyUiState> = _smartReplyState.asStateFlow()
    private var smartReplyJob: Job? = null

    private val _translationStates = MutableStateFlow<Map<String, MessageTranslationState>>(emptyMap())
    val translationStates: StateFlow<Map<String, MessageTranslationState>> = _translationStates.asStateFlow()

    val voiceRecordingState: StateFlow<VoiceRecordingState> = audio.recordingState
    val voicePlaybackState: StateFlow<VoicePlaybackState> = audio.playbackState
    val questUnlockedEvent: SharedFlow<String> = repository.questUnlockedEvent
    val systemNoticeEvent: SharedFlow<SystemNoticeRequest> = repository.systemNoticeEvent

    init {
        viewModelScope.launch {
            localKeyFingerprint.value = repository.getLocalPublicKeyFingerprint()
            customStickers.value = repository.profileStore.loadCustomStickers()
        }
        refreshPermissionsAndRadios()
    }

    override fun onCleared() {
        super.onCleared()
        audio.cancelRecording()
        audio.stopPlayback()
    }

    private val meshSnapshotFlow = combine(
        mesh.isAdvertising,
        mesh.isDiscovering,
        mesh.discoveredPeers,
        mesh.pendingConnections,
        mesh.connectedSessions,
    ) { adv, disc, peers, pending, sessions ->
        MeshSnapshot(adv || disc, peers, pending, sessions)
    }

    private val internetSnapshotFlow = combine(
        repository.currentUser,
        internetSearchQuery,
        internetSearchResults,
        isSearchingInternetUsers,
        internetSearchError,
    ) { user, query, results, searching, error ->
        InternetSnapshot(user, query, results, searching, error)
    }

    private val controlsSnapshotFlow = combine(
        searchQuery,
        conversationFilter,
        hasNearbyPermissions,
        radioStatus,
        mesh.statusMessage,
    ) { query, filter, perms, radio, status ->
        UiControlsSnapshot(query, filter, perms, radio, status)
    }

    private val extrasSnapshotFlow = combine(
        localKeyFingerprint,
        repository.relayStatusMessage,
        customStickers,
        isEmailVerifiedOverride,
        isCheckingVerification,
    ) { fp, relayMsg, stickers, verifiedOverride, checkingVerif ->
        ExtrasSnapshot(fp, relayMsg, stickers, verifiedOverride, checkingVerif)
    }

    private val storiesAndCallSnapshotFlow = combine(
        repository.activeStories,
        selectedStory,
        showCreateStoryDialog,
        repository.reportLogs,
        repository.activeCallState,
    ) { stList, selSt, showCreate, rLogs, callState ->
        StoriesAndCallSnapshot(stList, selSt, showCreate, rLogs, callState)
    }

    private val baseDataFlow = combine(
        repository.userProfile,
        repository.conversations,
        repository.peers,
        repository.onlinePeerUuids,
        repository.discoveredRooms,
    ) { profile, conversations, peers, onlineUuids, rooms ->
        BaseDataSnapshot(profile, conversations, peers, onlineUuids, rooms)
    }

    val uiState: StateFlow<NearChatUiState> = combine(
        baseDataFlow,
        meshSnapshotFlow,
        controlsSnapshotFlow,
        internetSnapshotFlow,
        extrasSnapshotFlow,
    ) { base, meshSnap, controls, inet, extras ->
        NearChatUiState(
            profile = base.profile,
            conversations = base.conversations,
            peers = base.peers,
            onlinePeerUuids = base.onlineUuids,
            discoveredPeers = meshSnap.discoveredPeers,
            pendingConnections = meshSnap.pendingConnections,
            connectedSessions = meshSnap.connectedSessions,
            discoveredRooms = base.rooms,
            isRadarActive = meshSnap.isRadarActive,
            searchQuery = controls.searchQuery,
            conversationFilter = controls.filter,
            hasNearbyPermissions = controls.hasPermissions,
            radioStatus = controls.radioStatus,
            statusMessage = controls.statusMessage,
            currentUser = inet.user,
            internetSearchQuery = inet.query,
            internetSearchResults = inet.results,
            isSearchingInternetUsers = inet.isSearching,
            internetSearchError = inet.error,
            localKeyFingerprint = extras.fingerprint,
            relayStatusMessage = extras.relayMessage,
            customStickers = extras.customStickers,
            isEmailVerified = extras.verifiedOverride ?: (inet.user?.isEmailVerified == true),
            isCheckingVerification = extras.checkingVerif,
        )
    }.combine(storiesAndCallSnapshotFlow) { state, sc ->
        state.copy(
            stories = sc.stories,
            selectedStory = sc.selectedStory,
            showCreateStoryDialog = sc.showCreate,
            reportLogs = sc.reportLogs,
            activeCallState = sc.callState,
        )
    }.combine(
        combine(
            repository.bannedUsers,
            repository.banReason,
            repository.activeBanDoc,
        ) { bans, reason, doc -> Triple(bans, reason, doc) }
    ) { state, (bans, reason, doc) ->
        state.copy(
            bannedUsers = bans,
            banReason = reason,
            activeBanDoc = doc,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = NearChatUiState(),
    )

    val clockTicker: StateFlow<Long> = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(1000L)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), System.currentTimeMillis())

    fun observeConversation(conversationId: String): Flow<ConversationEntity?> =
        repository.observeConversation(conversationId)

    fun observeMessages(conversationId: String): Flow<List<MessageEntity>> =
        repository.observeMessages(conversationId)

    suspend fun loadOlderInternetMessages(conversationId: String): Boolean =
        repository.loadOlderInternetMessages(conversationId)

    suspend fun computeSafetyFingerprint(conversationId: String): String? =
        repository.getSafetyFingerprint(conversationId)

    fun refreshPermissionsAndRadios() {
        viewModelScope.launch {
            val (perms, radio) = withContext(Dispatchers.IO) {
                mesh.hasRequiredPermissions() to mesh.checkRadioStatus()
            }
            hasNearbyPermissions.value = perms
            radioStatus.value = radio
        }
    }

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun onFilterChange(filter: ConversationFilter) {
        conversationFilter.value = filter
    }

    fun onInternetSearchQueryChange(query: String) {
        internetSearchQuery.value = query
        if (query.isBlank()) {
            internetSearchResults.value = emptyList()
            internetSearchError.value = null
        }
    }

    fun searchInternetUsers(overrideQuery: String? = null) {
        val query = (overrideQuery ?: internetSearchQuery.value).trim()
        if (query.isBlank()) {
            internetSearchResults.value = emptyList()
            internetSearchError.value = null
            return
        }
        viewModelScope.launch {
            isSearchingInternetUsers.value = true
            internetSearchError.value = null
            repository.searchInternetUsers(query)
                .onSuccess { results ->
                    internetSearchResults.value = results
                }
                .onFailure { err ->
                    internetSearchError.value = err.localizedMessage ?: "Search failed"
                }
            isSearchingInternetUsers.value = false
        }
    }

    fun clearInternetSearchState() {
        internetSearchQuery.value = ""
        internetSearchResults.value = emptyList()
        internetSearchError.value = null
        isSearchingInternetUsers.value = false
    }

    fun openInternetDirectChat(
        peer: DirectoryUser,
        onReady: (String) -> Unit,
        onError: (String) -> Unit = {},
    ) {
        viewModelScope.launch {
            repository.openOrCreateInternetDirectChat(peer)
                .onSuccess { convId -> onReady(convId) }
                .onFailure { err -> onError(err.localizedMessage ?: "Unable to start encrypted chat") }
        }
    }

    fun createInternetGroupRoom(
        title: String,
        ttlSeconds: Int,
        invitedPeers: List<DirectoryUser>,
        onCreated: (String) -> Unit,
        onError: (String) -> Unit = {},
    ) {
        viewModelScope.launch {
            repository.createInternetGroupRoom(title, ttlSeconds, invitedPeers)
                .onSuccess { convId -> onCreated(convId) }
                .onFailure { err -> onError(err.localizedMessage ?: "Unable to create Internet room") }
        }
    }

    fun joinInternetGroupRoomByCode(
        roomCode: String,
        onJoined: (String) -> Unit,
        onError: (String) -> Unit = {},
    ) {
        viewModelScope.launch {
            repository.joinInternetGroupRoomByCode(roomCode)
                .onSuccess { convId -> onJoined(convId) }
                .onFailure { err -> onError(err.localizedMessage ?: "Unable to join room") }
        }
    }

    fun saveProfile(
        nickname: String,
        avatarBorderId: String,
        colorIndex: Int,
        completeOnboarding: Boolean = true,
    ) {
        viewModelScope.launch {
            repository.profileStore.saveProfile(nickname, avatarBorderId, colorIndex, completeOnboarding)
            repository.broadcastUpdatedProfile()
        }
    }

    fun updateBio(bio: String) {
        viewModelScope.launch {
            repository.profileStore.updateBio(bio)
            repository.broadcastUpdatedProfile()
        }
    }

    fun updateSocialLink(link: String) {
        viewModelScope.launch {
            repository.profileStore.updateSocialLink(link)
            repository.broadcastUpdatedProfile()
        }
    }

    fun updateGender(gender: String) {
        viewModelScope.launch {
            repository.profileStore.updateGender(gender)
            repository.broadcastUpdatedProfile()
        }
    }

    fun updateAppTheme(theme: String) {
        viewModelScope.launch {
            repository.profileStore.updateAppTheme(theme)
        }
    }

    fun setAutoAcceptKnownPeers(enabled: Boolean) {
        viewModelScope.launch {
            repository.profileStore.setAutoAcceptKnownPeers(enabled)
        }
    }

    fun grantBorderToUser(userNumber: String, borderId: String) {
        viewModelScope.launch {
            repository.grantBorderToUser(userNumber, borderId)
        }
    }

    fun grantBadgeToUser(userNumber: String, badgeId: String) {
        viewModelScope.launch {
            repository.grantBadgeToUser(userNumber, badgeId)
        }
    }

    fun submitReport(
        targetUid: String,
        targetName: String,
        reason: String,
        messageSnippet: String? = null,
    ) {
        viewModelScope.launch {
            repository.submitReport(targetUid, targetName, reason, messageSnippet)
        }
    }

    fun updateGroupMetadata(
        conversationId: String,
        description: String,
        memberRoles: Map<String, String>,
        blockedUids: List<String>,
    ) {
        viewModelScope.launch {
            repository.updateGroupMetadata(conversationId, description, memberRoles, blockedUids)
        }
    }

    fun updateGroupAvatarBitmap(conversationId: String, bitmap: Bitmap) {
        viewModelScope.launch {
            repository.updateGroupAppearance(conversationId = conversationId, avatarBitmap = bitmap)
        }
    }

    fun clearGroupAvatar(conversationId: String) {
        viewModelScope.launch {
            repository.updateGroupAppearance(conversationId = conversationId, clearAvatar = true)
        }
    }

    fun updateGroupBannerBitmap(conversationId: String, bitmap: Bitmap) {
        viewModelScope.launch {
            repository.updateGroupAppearance(conversationId = conversationId, bannerBitmap = bitmap)
        }
    }

    fun clearGroupBanner(conversationId: String) {
        viewModelScope.launch {
            repository.updateGroupAppearance(conversationId = conversationId, clearBanner = true)
        }
    }

    fun setChatWallpaperUri(uri: Uri) {
        viewModelScope.launch {
            repository.profileStore.setChatWallpaperUri(uri)
        }
    }

    fun selectChatWallpaperPreset(presetId: String) {
        viewModelScope.launch {
            repository.profileStore.setChatWallpaperPreset(presetId)
        }
    }

    fun setChatWallpaperDim(dim: Float) {
        viewModelScope.launch {
            repository.profileStore.setChatWallpaperDim(dim)
        }
    }

    fun clearChatWallpaper() {
        viewModelScope.launch {
            repository.profileStore.clearChatWallpaper()
        }
    }

    fun selectAvatarBorder(borderId: String) {
        viewModelScope.launch {
            if (repository.profileStore.selectAvatarBorder(borderId)) {
                repository.broadcastUpdatedProfile()
            }
        }
    }

    fun saveCroppedAvatarBitmap(bitmap: Bitmap) {
        viewModelScope.launch {
            repository.profileStore.setCroppedAvatarBitmap(bitmap)
            repository.broadcastUpdatedProfile()
        }
    }

    fun setAvatarPhoto(uri: Uri) {
        viewModelScope.launch {
            repository.profileStore.setAvatarPhoto(uri)
            repository.broadcastUpdatedProfile()
        }
    }

    fun clearAvatarPhoto() {
        viewModelScope.launch {
            repository.profileStore.clearAvatarPhoto()
            repository.broadcastUpdatedProfile()
        }
    }

    fun saveCroppedBannerBitmap(bitmap: Bitmap) {
        viewModelScope.launch {
            repository.profileStore.setCroppedBannerBitmap(bitmap)
            repository.broadcastUpdatedProfile()
        }
    }

    fun clearBannerPhoto() {
        viewModelScope.launch {
            repository.profileStore.clearBannerPhoto()
            repository.broadcastUpdatedProfile()
        }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch {
            repository.profileStore.setDynamicColor(enabled)
        }
    }

    fun setAppLanguageTag(languageTag: String) {
        viewModelScope.launch {
            repository.profileStore.setAppLanguageTag(languageTag)
            repository.notificationManager.ensureChannels(languageTag)
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.profileStore.setNotificationsEnabled(enabled)
            if (enabled) {
                val lang = uiState.value.profile.appLanguageTag.ifBlank { "en" }
                repository.notificationManager.ensureChannels(lang)
            }
        }
    }

    fun sendVerificationEmail(onResult: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            isCheckingVerification.value = true
            repository.sendEmailVerificationLink()
                .onSuccess { onResult(true, null) }
                .onFailure { onResult(false, it.localizedMessage) }
            isCheckingVerification.value = false
        }
    }

    fun refreshEmailVerificationStatus(onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            isCheckingVerification.value = true
            val verified = repository.refreshEmailVerificationStatus().getOrDefault(false)
            isEmailVerifiedOverride.value = verified
            isCheckingVerification.value = false
            onResult(verified)
        }
    }

    fun setAppForeground(inForeground: Boolean) {
        repository.setAppForeground(inForeground)
    }

    fun setActiveConversation(conversationId: String?) {
        repository.setActiveConversation(conversationId)
    }

    fun toggleRadar() {
        viewModelScope.launch {
            val (perms, radio) = withContext(Dispatchers.IO) {
                mesh.hasRequiredPermissions() to mesh.checkRadioStatus()
            }
            hasNearbyPermissions.value = perms
            radioStatus.value = radio
            if (!perms) {
                repository.emitSystemNotice(
                    message = "Nearby permissions are needed to scan and connect with peers around you.",
                    tone = SystemNoticeTone.ALERT,
                    action = SystemNoticeAction.GRANT_PERMISSIONS,
                )
                return@launch
            }
            if (uiState.value.isRadarActive) {
                repository.stopDiscoveryAndAdvertising()
            } else {
                repository.startDiscoveryAndAdvertising()
            }
        }
    }

    fun startRadarIfPermitted() {
        viewModelScope.launch {
            val (perms, radio) = withContext(Dispatchers.IO) {
                mesh.hasRequiredPermissions() to mesh.checkRadioStatus()
            }
            hasNearbyPermissions.value = perms
            radioStatus.value = radio
            if (perms && !uiState.value.isRadarActive) {
                repository.startDiscoveryAndAdvertising()
            }
        }
    }

    fun connectToPeer(endpointId: String) {
        viewModelScope.launch {
            repository.connectToPeer(endpointId)
        }
    }

    fun acceptPendingConnection(endpointId: String) {
        repository.notificationManager.cancelPairingNotification(endpointId)
        mesh.acceptConnection(endpointId)
    }

    fun rejectPendingConnection(endpointId: String) {
        repository.notificationManager.cancelPairingNotification(endpointId)
        mesh.rejectConnection(endpointId)
    }

    fun disconnectEndpoint(endpointId: String) {
        mesh.disconnectEndpoint(endpointId)
    }

    fun openDirectChat(session: ConnectedPeerSession, onReady: (String) -> Unit) {
        viewModelScope.launch {
            val convId = repository.openOrCreateDirectChat(session)
            if (convId != null) {
                onReady(convId)
            }
        }
    }

    fun createGroupRoom(title: String, ttlSeconds: Int, onCreated: (String) -> Unit) {
        viewModelScope.launch {
            val convId = repository.createGroupRoom(title, ttlSeconds)
            onCreated(convId)
        }
    }

    fun joinGroupRoom(room: DiscoveredRoom, onJoined: (String) -> Unit) {
        viewModelScope.launch {
            val convId = repository.joinGroupRoom(room)
            onJoined(convId)
        }
    }

    fun markConversationRead(conversationId: String) {
        viewModelScope.launch {
            repository.markConversationRead(conversationId)
        }
    }

    fun updateEphemeralSetting(conversationId: String, ttlSeconds: Int) {
        viewModelScope.launch {
            repository.updateEphemeralSetting(conversationId, ttlSeconds)
        }
    }

    fun onConversationClosed(conversationId: String) {
        audio.cancelRecording()
        audio.stopPlayback()
        viewModelScope.launch {
            repository.onConversationClosed(conversationId)
        }
    }

    fun sendTextMessage(conversationId: String, text: String) {
        viewModelScope.launch {
            repository.sendTextMessage(conversationId, text)
        }
    }

    fun toggleMessageReaction(messageId: String, emoji: String) {
        viewModelScope.launch {
            repository.toggleMessageReaction(messageId, emoji)
        }
    }

    fun editTextMessage(messageId: String, newBody: String) {
        viewModelScope.launch {
            repository.editTextMessage(messageId, newBody)
        }
    }

    fun forwardMessage(
        sourceMessageId: String,
        targetConversationId: String,
        onDone: (Result<String>) -> Unit = {},
    ) {
        viewModelScope.launch {
            val result = repository.forwardMessage(sourceMessageId, targetConversationId)
            onDone(result)
        }
    }

    fun requestSmartReplies(conversationId: String, recentMessages: List<MessageEntity>) {
        smartReplyJob?.cancel()
        smartReplyJob = viewModelScope.launch {
            _smartReplyState.value = SmartReplyUiState(
                conversationId = conversationId,
                isLoading = true,
            )
            try {
                val langTag = uiState.value.profile.appLanguageTag
                val result = aiRepository.generateSmartReplies(recentMessages, langTag)
                result.onSuccess { suggestions ->
                    _smartReplyState.value = SmartReplyUiState(
                        conversationId = conversationId,
                        suggestions = suggestions,
                        isLoading = false,
                        error = null,
                    )
                }.onFailure { err ->
                    _smartReplyState.value = SmartReplyUiState(
                        conversationId = conversationId,
                        suggestions = emptyList(),
                        isLoading = false,
                        error = err.localizedMessage ?: "Unable to generate smart replies.",
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _smartReplyState.value = SmartReplyUiState(
                    conversationId = conversationId,
                    suggestions = emptyList(),
                    isLoading = false,
                    error = e.localizedMessage ?: "Unable to generate smart replies.",
                )
            }
        }
    }

    fun clearSmartReplies() {
        smartReplyJob?.cancel()
        _smartReplyState.value = SmartReplyUiState()
    }

    fun translateMessage(messageId: String, rawText: String) {
        val langTag = uiState.value.profile.appLanguageTag
        val langLabel = GeminiAiRepository.resolveLanguageDisplayName(langTag)
        viewModelScope.launch {
            _translationStates.update { current ->
                current + (messageId to MessageTranslationState(
                    targetLanguageLabel = langLabel,
                    isLoading = true,
                ))
            }
            try {
                val result = aiRepository.translateMessage(rawText, langTag)
                result.onSuccess { translated ->
                    _translationStates.update { current ->
                        current + (messageId to MessageTranslationState(
                            translatedText = translated,
                            targetLanguageLabel = langLabel,
                            isLoading = false,
                            error = null,
                        ))
                    }
                }.onFailure { err ->
                    _translationStates.update { current ->
                        current + (messageId to MessageTranslationState(
                            targetLanguageLabel = langLabel,
                            isLoading = false,
                            error = err.localizedMessage ?: "Translation failed.",
                        ))
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _translationStates.update { current ->
                    current + (messageId to MessageTranslationState(
                        targetLanguageLabel = langLabel,
                        isLoading = false,
                        error = e.localizedMessage ?: "Translation failed.",
                    ))
                }
            }
        }
    }

    fun clearMessageTranslation(messageId: String) {
        _translationStates.update { it - messageId }
    }

    fun sendMediaAttachment(conversationId: String, uri: Uri, isImage: Boolean) {
        viewModelScope.launch {
            repository.sendMediaAttachment(conversationId, uri, isImage)
        }
    }

    fun startVoiceRecording(conversationId: String): Boolean {
        return audio.startRecording { completed ->
            viewModelScope.launch {
                repository.sendVoiceNote(conversationId, completed.file, completed.durationMs)
            }
        }
    }

    fun stopAndSendVoiceRecording(conversationId: String) {
        val result = audio.stopAndSave() ?: return
        viewModelScope.launch {
            repository.sendVoiceNote(conversationId, result.file, result.durationMs)
        }
    }

    fun cancelVoiceRecording() {
        audio.cancelRecording()
    }

    fun toggleVoicePlayback(messageId: String, filePath: String) {
        audio.togglePlay(messageId, filePath)
    }

    fun seekVoicePlayback(messageId: String, fraction: Float) {
        audio.seekTo(messageId, fraction)
    }

    fun sendBuiltInSticker(conversationId: String, stickerId: String) {
        viewModelScope.launch {
            repository.sendBuiltInSticker(conversationId, stickerId)
        }
    }

    fun sendCustomSticker(conversationId: String, sticker: CustomStickerItem) {
        viewModelScope.launch {
            repository.sendCustomSticker(conversationId, sticker)
        }
    }

    fun createAndSendCustomSticker(
        conversationId: String,
        croppedBitmap: Bitmap,
        label: String,
        isCircle: Boolean,
    ) {
        viewModelScope.launch {
            val saved = repository.profileStore.saveCustomSticker(croppedBitmap, label, isCircle)
            customStickers.value = repository.profileStore.loadCustomStickers()
            repository.recordStickerCreatedQuest()
            repository.sendCustomSticker(conversationId, saved)
        }
    }

    fun deleteCustomSticker(sticker: CustomStickerItem) {
        viewModelScope.launch {
            repository.profileStore.deleteCustomSticker(sticker.filePath)
            customStickers.value = repository.profileStore.loadCustomStickers()
        }
    }

    fun shareStory(
        text: String,
        mediaType: String = StoryMediaType.TEXT_GRADIENT,
        gradientIndex: Int = 0,
        photoUri: Uri? = null,
        fontStyle: String = com.example.data.remote.StoryFontStyle.CLEAN,
        textAlign: String = com.example.data.remote.StoryTextAlign.CENTER,
    ) {
        viewModelScope.launch {
            showCreateStoryDialog.value = false
            repository.shareStory(text, mediaType, gradientIndex, photoUri, fontStyle, textAlign)
        }
    }

    fun markStoryViewed(story: StoryItem) {
        viewModelScope.launch {
            repository.markStoryViewed(story)
        }
    }

    fun reactToStory(story: StoryItem, emoji: String) {
        viewModelScope.launch {
            repository.reactToStory(story, emoji)
            selectedStory.value = uiState.value.stories.firstOrNull { it.id == story.id }
                ?: story.copy(
                    reactions = story.reactions.toMutableMap().apply {
                        val myId = uiState.value.currentUser?.uid ?: uiState.value.profile.peerUuid.ifBlank { "local_user" }
                        put(myId, emoji)
                    }
                )
        }
    }

    fun deleteStory(story: StoryItem) {
        viewModelScope.launch {
            if (selectedStory.value?.id == story.id) {
                selectedStory.value = null
            }
            repository.deleteStory(story)
        }
    }

    fun replyToStory(story: StoryItem, replyText: String) {
        viewModelScope.launch {
            val cleanReply = replyText.trim()
            if (cleanReply.isBlank()) return@launch
            val existingConv = uiState.value.conversations.firstOrNull {
                it.peerUuid == story.authorUid
            }
            if (existingConv != null) {
                repository.sendTextMessage(existingConv.conversationId, "Reply to story: $cleanReply")
                repository.setRelayStatusMessage("Reply sent to ${story.authorName}")
            } else {
                val peerSession = uiState.value.connectedSessions.values.firstOrNull {
                    it.peerUuid == story.authorUid
                }
                if (peerSession != null) {
                    val convId = repository.openOrCreateDirectChat(peerSession)
                    if (convId != null) {
                        repository.sendTextMessage(convId, "Reply to story: $cleanReply")
                        repository.setRelayStatusMessage("Reply sent to ${story.authorName}")
                    }
                } else {
                    repository.setRelayStatusMessage("Open a chat with ${story.authorName} to deliver story replies.")
                }
            }
        }
    }

    fun selectStory(story: StoryItem?) {
        selectedStory.value = story
    }

    fun setShowCreateStoryDialog(show: Boolean) {
        showCreateStoryDialog.value = show
    }

    fun updateAnimatedBannerStyle(styleId: String) {
        viewModelScope.launch {
            repository.updateAnimatedBannerStyle(styleId)
        }
    }

    fun startCall(conversationId: String, callType: String) {
        viewModelScope.launch {
            repository.startCall(conversationId, callType)
        }
    }

    fun acceptIncomingCall() {
        viewModelScope.launch {
            repository.acceptIncomingCall()
        }
    }

    fun onCallPermissionsGranted() {
        repository.onCallPermissionsGranted()
    }

    fun declineOrEndCall() {
        viewModelScope.launch {
            repository.declineOrEndCall()
        }
    }

    fun toggleCallMute() {
        repository.toggleCallMute()
    }

    fun toggleCallSpeaker() {
        repository.toggleCallSpeaker()
    }

    fun toggleCallCamera() {
        repository.toggleCallCamera()
    }

    fun flipCallCamera() {
        repository.flipCallCamera()
    }

    fun sendLocalVideoFrame(base64Frame: String) {
        repository.sendLocalVideoFrame(base64Frame)
    }

    fun banUser(
        targetId: String,
        reason: String,
        durationMs: Long = 0L,
        adminNotes: String = "",
        bannedUserNumber: String = "",
    ) {
        viewModelScope.launch {
            repository.banUser(targetId, reason, durationMs, adminNotes, bannedUserNumber)
        }
    }

    suspend fun searchDirectoryUsersForAdmin(query: String): Result<List<DirectoryUser>> =
        repository.searchDirectoryUsersForAdmin(query)

    fun unbanUser(banId: String) {
        viewModelScope.launch {
            repository.unbanUser(banId)
        }
    }

    fun deleteConversation(conversationId: String) {
        viewModelScope.launch {
            repository.deleteConversation(conversationId)
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            repository.clearAllHistory()
        }
    }

    fun clearAllDataForUnlinkedLogout(onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            repository.clearAllDataForUnlinkedLogout()
            clearInternetSearchState()
            onComplete()
        }
    }

    fun dismissStatusMessage() {
        mesh.clearStatusMessage()
        repository.clearRelayStatusMessage()
    }

    fun dismissRelayStatusMessage() {
        repository.clearRelayStatusMessage()
    }

    private data class BaseDataSnapshot(
        val profile: UserProfile,
        val conversations: List<ConversationEntity>,
        val peers: List<PeerEntity>,
        val onlineUuids: Set<String>,
        val rooms: List<DiscoveredRoom>,
    )

    private data class MeshSnapshot(
        val isRadarActive: Boolean,
        val discoveredPeers: List<DiscoveredPeer>,
        val pendingConnections: List<PendingConnection>,
        val connectedSessions: Map<String, ConnectedPeerSession>,
    )

    private data class InternetSnapshot(
        val user: FirebaseUser?,
        val query: String,
        val results: List<DirectoryUser>,
        val isSearching: Boolean,
        val error: String?,
    )

    private data class UiControlsSnapshot(
        val searchQuery: String,
        val filter: ConversationFilter,
        val hasPermissions: Boolean,
        val radioStatus: RadioStatus,
        val statusMessage: String?,
    )

    private data class ExtrasSnapshot(
        val fingerprint: String,
        val relayMessage: String?,
        val customStickers: List<CustomStickerItem>,
        val verifiedOverride: Boolean?,
        val checkingVerif: Boolean,
    )

    private data class StoriesAndCallSnapshot(
        val stories: List<StoryItem>,
        val selectedStory: StoryItem?,
        val showCreate: Boolean,
        val reportLogs: List<UserReportDoc>,
        val callState: ChatRepository.ActiveCallState?,
    )

    class Factory(
        private val repository: ChatRepository,
        private val aiRepository: GeminiAiRepository = GeminiAiRepository(),
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return NearChatViewModel(repository, aiRepository) as T
        }
    }
}
