package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import com.example.data.crypto.E2eeCryptoManager
import com.example.data.local.ConversationEntity
import com.example.data.local.ConversationType
import com.example.data.local.EphemeralPreset
import com.example.data.local.MessageEntity
import com.example.data.local.MessageStatus
import com.example.data.local.MessageType
import com.example.data.local.NearChatDao
import com.example.data.local.PeerEntity
import com.example.data.local.StoryEntity
import com.example.data.local.TransportMode
import com.example.data.p2p.ConnectedPeerSession
import com.example.data.p2p.DiscoveredRoom
import com.example.data.p2p.HostedRoomInfo
import com.example.data.p2p.MeshEvent
import com.example.data.p2p.NearbyMeshCoordinator
import com.example.data.p2p.P2pPacket
import com.example.data.p2p.PacketType
import com.example.data.preferences.AnimatedBannerIds
import com.example.data.preferences.AvatarBordersCatalog
import com.example.data.preferences.BorderIds
import com.example.data.preferences.CustomStickerItem
import com.example.data.preferences.UserProfile
import com.example.data.preferences.UserProfileStore
import com.example.data.remote.BannedUserDoc
import com.example.data.remote.CallSessionDoc
import com.example.data.remote.DirectoryUser
import com.example.data.remote.EncryptedMessageContent
import com.example.data.remote.GroupMemberSnapshot
import com.example.data.remote.InternetRelayRepository
import com.example.data.remote.RelayConversationDoc
import com.example.data.remote.RelayMessageDoc
import com.example.data.remote.StoryFontStyle
import com.example.data.remote.StoryItem
import com.example.data.remote.StoryMediaType
import com.example.data.remote.StoryTextAlign
import com.example.data.remote.UserReportDoc
import com.example.data.remote.authStateFlow
import com.example.media.CallMediaEngine
import com.example.media.VoiceAudioController
import com.example.notifications.NearChatNotificationManager
import com.example.ui.components.SystemNoticeAction
import com.example.ui.components.SystemNoticeRequest
import com.example.ui.components.SystemNoticeTone
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.Collections
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.SecretKey

class ChatRepository(
    private val context: Context,
    private val dao: NearChatDao,
    val profileStore: UserProfileStore,
    val mesh: NearbyMeshCoordinator,
    val crypto: E2eeCryptoManager,
    val notificationManager: NearChatNotificationManager,
    relayLazy: Lazy<InternetRelayRepository>,
) {
    private val relay: InternetRelayRepository by relayLazy
    val audioController: VoiceAudioController = VoiceAudioController(context)
    val callMediaEngine: CallMediaEngine = CallMediaEngine(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val seenMessageIds = LinkedHashSet<String>()
    private val payloadToIncomingMedia = ConcurrentHashMap<Long, IncomingMediaMeta>()

    enum class CallSessionStatus { IDLE, RINGING_OUTGOING, RINGING_INCOMING, CONNECTED, ENDED }

    data class ActiveCallState(
        val callId: String = "",
        val conversationId: String = "",
        val peerUuid: String = "",
        val peerName: String = "",
        val peerBorderId: String = BorderIds.CLASSIC,
        val peerColorIndex: Int = 0,
        val peerAvatarBase64: String? = null,
        val callType: String = "VOICE",
        val status: CallSessionStatus = CallSessionStatus.IDLE,
        val transportMode: String = TransportMode.NEARBY,
        val isMuted: Boolean = false,
        val isSpeakerOn: Boolean = false,
        val isCameraEnabled: Boolean = true,
        val useFrontCamera: Boolean = true,
        val remoteVideoFrameBase64: String? = null,
        val connectedAtMs: Long = 0L,
    )

    private data class IncomingMediaMeta(
        val messageId: String,
        val conversationId: String,
        val encrypted: Boolean,
        val conversationType: String,
        val senderPeerUuid: String,
        val senderPublicKeyBase64: String?,
        val fileName: String,
    )

    private val _currentUser = MutableStateFlow<FirebaseUser?>(null)
    val currentUser: StateFlow<FirebaseUser?> = _currentUser.asStateFlow()

    private val _relayStatusMessage = MutableStateFlow<String?>(null)
    val relayStatusMessage: StateFlow<String?> = _relayStatusMessage.asStateFlow()

    private val _questUnlockedEvent = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val questUnlockedEvent: SharedFlow<String> = _questUnlockedEvent.asSharedFlow()

    private val _systemNoticeEvent = MutableSharedFlow<SystemNoticeRequest>(extraBufferCapacity = 8)
    val systemNoticeEvent: SharedFlow<SystemNoticeRequest> = _systemNoticeEvent.asSharedFlow()

    fun emitSystemNotice(
        title: String = "",
        message: String,
        tone: SystemNoticeTone = SystemNoticeTone.INFO,
        action: SystemNoticeAction = SystemNoticeAction.NONE,
    ) {
        _systemNoticeEvent.tryEmit(
            SystemNoticeRequest(
                title = title,
                message = message,
                tone = tone,
                action = action,
            )
        )
    }

    private val _activeCallState = MutableStateFlow<ActiveCallState?>(null)
    val activeCallState: StateFlow<ActiveCallState?> = _activeCallState.asStateFlow()

    private val _localReports = MutableStateFlow<List<UserReportDoc>>(emptyList())
    private val _remoteReports = MutableStateFlow<List<UserReportDoc>>(emptyList())
    val reportLogs: StateFlow<List<UserReportDoc>> = combine(_remoteReports, _localReports) { remote, local ->
        (remote + local).distinctBy { it.id }.sortedByDescending { it.timestampLong }
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    private val _bannedUsers = MutableStateFlow<List<BannedUserDoc>>(emptyList())
    val bannedUsers: StateFlow<List<BannedUserDoc>> = _bannedUsers.asStateFlow()

    private val _banReason = MutableStateFlow<String?>(null)
    val banReason: StateFlow<String?> = _banReason.asStateFlow()

    private val _activeBanDoc = MutableStateFlow<BannedUserDoc?>(null)
    val activeBanDoc: StateFlow<BannedUserDoc?> = _activeBanDoc.asStateFlow()

    private val relayConversationsById = ConcurrentHashMap<String, RelayConversationDoc>()
    private val messageListenerJobs = ConcurrentHashMap<String, Job>()
    private val oldestLoadedMessageTimestamp = ConcurrentHashMap<String, Timestamp>()
    private val hasMoreOlderMessagesById = ConcurrentHashMap<String, Boolean>()
    private val seenCallSignalIds = Collections.synchronizedSet(HashSet<String>())
    private var conversationsListenerJob: Job? = null
    private var storiesListenerJob: Job? = null
    private var incomingCallsJob: Job? = null
    private var outgoingCallTimeoutJob: Job? = null
    private var activeCallSessionJob: Job? = null
    private var activeCallSignalsJob: Job? = null
    private var reportsListenerJob: Job? = null
    private var grantsListenerJob: Job? = null
    private var bannedUsersListenerJob: Job? = null

    @Volatile
    private var lastVideoFrameSentAtMs: Long = 0L

    @Volatile
    private var isAppInForeground: Boolean = true

    @Volatile
    private var activeConversationId: String? = null

    val userProfile: StateFlow<UserProfile> = profileStore.profileFlow
        .stateIn(scope, SharingStarted.Eagerly, UserProfile())

    val conversations: Flow<List<ConversationEntity>> = dao.observeConversations()

    val peers: Flow<List<PeerEntity>> = dao.observePeers()

    val activeStories: Flow<List<StoryItem>> = dao.observeActiveStories(0L).map { list ->
        val now = System.currentTimeMillis()
        list.filter { it.expiresAt > now }.map { entity ->
            val reactionsMap = if (entity.reactionsJson.isNotBlank()) {
                runCatching { json.decodeFromString<Map<String, String>>(entity.reactionsJson) }
                    .getOrDefault(emptyMap())
            } else emptyMap()
            val timestampsMap = if (entity.viewerTimestampsJson.isNotBlank()) {
                runCatching { json.decodeFromString<Map<String, Long>>(entity.viewerTimestampsJson) }
                    .getOrDefault(emptyMap())
            } else emptyMap()
            StoryItem(
                id = entity.id,
                authorUid = entity.authorUid,
                authorName = entity.authorName,
                authorAvatarColorIndex = entity.authorAvatarColorIndex,
                authorBorderId = entity.authorBorderId,
                authorBadges = entity.authorBadgesCsv.split(",").filter { it.isNotBlank() },
                text = entity.text,
                mediaType = entity.mediaType,
                gradientIndex = entity.gradientIndex,
                fontStyle = entity.fontStyle.ifBlank { StoryFontStyle.CLEAN },
                textAlign = entity.textAlign.ifBlank { StoryTextAlign.CENTER },
                mediaBase64 = entity.mediaBase64,
                viewersList = entity.viewersCsv.split(",").filter { it.isNotBlank() },
                reactions = reactionsMap,
                viewerTimestamps = timestampsMap,
                createdAtLong = entity.createdAt,
                expiresAtLong = entity.expiresAt,
            )
        }
    }

    val onlinePeerUuids: StateFlow<Set<String>> = mesh.connectedSessions
        .map { sessions -> sessions.values.mapNotNull { it.peerUuid }.toSet() }
        .stateIn(scope, SharingStarted.Eagerly, emptySet())

    val discoveredRooms: StateFlow<List<DiscoveredRoom>> = combine(
        mesh.connectedSessions,
        dao.observeConversations(),
    ) { sessions, existingConversations ->
        val joinedCodes = existingConversations.mapNotNull { it.roomCode }.toSet()
        sessions.values
            .flatMap { session ->
                session.hostedRooms.map { room ->
                    DiscoveredRoom(
                        roomCode = room.roomCode,
                        title = room.title,
                        hostName = session.nickname,
                        hostEndpointId = session.endpointId,
                        ephemeralTtlSeconds = room.ephemeralTtlSeconds,
                    )
                }
            }
            .distinctBy { it.roomCode }
            .filterNot { it.roomCode in joinedCodes }
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    init {
        scope.launch {
            profileStore.ensurePeerUuid()
            profileStore.ensureUserNumber()
            crypto.getOrCreateIdentityPublicKeyBase64()
            val lang = profileStore.profileFlow.first().appLanguageTag
            notificationManager.ensureChannels(lang.ifBlank { "en" })
        }
        observeMeshEvents()
        observeAuthAndRelay()
        startEphemeralSweeper()
    }

    fun setAppForeground(inForeground: Boolean) {
        isAppInForeground = inForeground
    }

    fun setActiveConversation(conversationId: String?) {
        activeConversationId = conversationId
        if (!conversationId.isNullOrBlank()) {
            notificationManager.cancelConversationNotification(conversationId)
        }
    }

    fun clearRelayStatusMessage() {
        _relayStatusMessage.value = null
    }

    fun setRelayStatusMessage(message: String?) {
        _relayStatusMessage.value = message
    }

    fun observeConversation(conversationId: String): Flow<ConversationEntity?> =
        dao.observeConversation(conversationId)

    fun observeMessages(conversationId: String): Flow<List<MessageEntity>> =
        dao.observeMessages(conversationId)

    suspend fun markConversationRead(conversationId: String) = withContext(Dispatchers.IO) {
        dao.markConversationRead(conversationId)
        notificationManager.cancelConversationNotification(conversationId)
        val unreadIncoming = dao.getUnreadIncomingMessages(conversationId)
        if (unreadIncoming.isEmpty()) return@withContext
        val unreadIds = unreadIncoming.map { it.messageId }
        val now = System.currentTimeMillis()
        dao.markIncomingMessagesAcked(unreadIds, now)

        val conv = dao.getConversation(conversationId) ?: return@withContext
        if (conv.transportMode == TransportMode.INTERNET) {
            relay.markMessagesAsRead(conversationId, unreadIds)
        } else {
            val targets = resolveTargetEndpoints(conv)
            if (targets.isNotEmpty()) {
                val profile = profileStore.profileFlow.first()
                val packet = P2pPacket(
                    packetType = PacketType.READ_RECEIPT,
                    messageId = UUID.randomUUID().toString(),
                    senderPeerUuid = profile.peerUuid,
                    senderNickname = profile.nickname.ifBlank { "NearChat User" },
                    conversationType = conv.type,
                    roomCode = conv.roomCode,
                    body = unreadIds.joinToString(","),
                    createdAt = now,
                )
                mesh.sendPacketBytes(targets, packet)
            }
        }
    }

    suspend fun recordStickerCreatedQuest() = withContext(Dispatchers.IO) {
        recordQuest(stickersCreated = 1)
    }

    suspend fun recordStoriesSharedQuest() = withContext(Dispatchers.IO) {
        recordQuest(storiesShared = 1)
    }

    suspend fun sendEmailVerificationLink(): Result<Unit> = withContext(Dispatchers.IO) {
        relay.sendEmailVerificationLink()
    }

    suspend fun refreshEmailVerificationStatus(): Result<Boolean> = withContext(Dispatchers.IO) {
        val result = relay.reloadAndCheckEmailVerified()
        if (result.getOrDefault(false)) {
            val profile = profileStore.profileFlow.first()
            relay.publishSignedInIdentity(profile)
        }
        result
    }

    private suspend fun recordQuest(
        voiceSent: Int = 0,
        stickersCreated: Int = 0,
        documentsSent: Int = 0,
        encryptedMessagesSent: Int = 0,
        roomsJoinedOrCreated: Int = 0,
        storiesShared: Int = 0,
        voiceCallsCompleted: Int = 0,
    ) {
        val unlocked = profileStore.recordQuestEvent(
            voiceSent = voiceSent,
            stickersCreated = stickersCreated,
            documentsSent = documentsSent,
            encryptedMessagesSent = encryptedMessagesSent,
            roomsJoinedOrCreated = roomsJoinedOrCreated,
            storiesShared = storiesShared,
            voiceCallsCompleted = voiceCallsCompleted,
        )
        unlocked.forEach { borderId ->
            _questUnlockedEvent.tryEmit(borderId)
        }
    }

    suspend fun getLocalPublicKeyFingerprint(): String = withContext(Dispatchers.IO) {
        val pub = crypto.getOrCreateIdentityPublicKeyBase64()
        crypto.sha256Hex(pub).take(16).chunked(4).joinToString(" ")
    }

    suspend fun getSafetyFingerprint(conversationId: String): String? = withContext(Dispatchers.IO) {
        val conv = dao.getConversation(conversationId) ?: return@withContext null
        if (conv.type != ConversationType.DIRECT) return@withContext null
        val myPub = crypto.getOrCreateIdentityPublicKeyBase64()
        val peerPub = conv.peerPublicKeyBase64
            ?: conv.peerUuid?.let { dao.getPeer(it)?.publicKeyBase64 }
            ?: return@withContext null
        crypto.computeSafetyFingerprint(myPub, peerPub)
    }

    suspend fun startDiscoveryAndAdvertising() = withContext(Dispatchers.IO) {
        val profile = profileStore.profileFlow.first()
        mesh.startMesh(profile.nickname.ifBlank { "NearChat User" })
    }

    fun stopDiscoveryAndAdvertising() {
        scope.launch { mesh.stopMesh() }
    }

    suspend fun connectToPeer(endpointId: String) = withContext(Dispatchers.IO) {
        val profile = profileStore.profileFlow.first()
        mesh.requestConnection(endpointId, profile.nickname.ifBlank { "NearChat User" })
    }

    suspend fun createGroupRoom(title: String, ephemeralTtlSeconds: Int): String = withContext(Dispatchers.IO) {
        val cleanTitle = title.trim().ifBlank { "Local Room" }.take(32)
        val roomCode = UUID.randomUUID().toString().substring(0, 6).uppercase()
        val conversationId = "room_$roomCode"
        val now = System.currentTimeMillis()
        val roomKey = crypto.generateRoomKey()
        val roomKeyB64 = crypto.roomKeyToBase64(roomKey)
        val profile = profileStore.profileFlow.first()
        val initialRolesJson = json.encodeToString(mapOf(profile.peerUuid to "OWNER"))
        val initialMembersJson = json.encodeToString(
            listOf(
                GroupMemberSnapshot(
                    id = profile.peerUuid,
                    name = profile.nickname.ifBlank { "Me" },
                    userNumber = profile.userNumber,
                    colorIndex = profile.avatarColorIndex,
                    borderId = BorderIds.sanitize(profile.avatarBorderId),
                    avatarThumbnailBase64 = recompressBase64ForP2p(profile.avatarThumbnailBase64, maxDim = 96, maxRawBytes = 4_000),
                    badges = profile.earnedBadgeIds.toList(),
                )
            )
        )

        dao.upsertConversation(
            ConversationEntity(
                conversationId = conversationId,
                type = ConversationType.GROUP_ROOM,
                transportMode = TransportMode.NEARBY,
                title = cleanTitle,
                roomCode = roomCode,
                avatarEmoji = "🛰️",
                avatarColorIndex = (cleanTitle.hashCode().let { if (it < 0) -it else it }) % 8,
                roomKeyBase64 = roomKeyB64,
                ephemeralTtlSeconds = ephemeralTtlSeconds,
                lastMessagePreview = "Room created · Code $roomCode",
                lastMessageAt = now,
                memberRolesJson = initialRolesJson,
                memberDirectoryJson = initialMembersJson,
            )
        )
        dao.upsertMessage(
            MessageEntity(
                messageId = UUID.randomUUID().toString(),
                conversationId = conversationId,
                senderPeerUuid = profile.peerUuid,
                senderName = "System",
                isFromMe = false,
                type = MessageType.SYSTEM,
                body = "Private local room created. Nearby connected peers can join with code $roomCode.",
                encrypted = true,
                createdAt = now,
            )
        )
        broadcastRoomAnnouncement(roomCode, cleanTitle, ephemeralTtlSeconds)
        recordQuest(roomsJoinedOrCreated = 1)
        conversationId
    }

    suspend fun joinGroupRoom(room: DiscoveredRoom): String = withContext(Dispatchers.IO) {
        val conversationId = "room_${room.roomCode}"
        val now = System.currentTimeMillis()
        val existing = dao.getConversation(conversationId)
        val myPub = crypto.getOrCreateIdentityPublicKeyBase64()
        val profile = profileStore.profileFlow.first()
        val compactAvatar = recompressBase64ForP2p(profile.avatarThumbnailBase64, maxDim = 96, maxRawBytes = 4_000)
        if (existing == null) {
            val initialDir = json.encodeToString(
                listOf(
                    GroupMemberSnapshot(
                        id = profile.peerUuid,
                        name = profile.nickname.ifBlank { "Me" },
                        userNumber = profile.userNumber,
                        colorIndex = profile.avatarColorIndex,
                        borderId = BorderIds.sanitize(profile.avatarBorderId),
                        avatarThumbnailBase64 = compactAvatar,
                        badges = profile.earnedBadgeIds.toList(),
                    )
                )
            )
            dao.upsertConversation(
                ConversationEntity(
                    conversationId = conversationId,
                    type = ConversationType.GROUP_ROOM,
                    transportMode = TransportMode.NEARBY,
                    title = room.title,
                    roomCode = room.roomCode,
                    avatarEmoji = "🛰️",
                    avatarColorIndex = (room.title.hashCode().let { if (it < 0) -it else it }) % 8,
                    ephemeralTtlSeconds = room.ephemeralTtlSeconds,
                    lastMessagePreview = "Joined ${room.title}",
                    lastMessageAt = now,
                    memberDirectoryJson = initialDir,
                )
            )
            dao.upsertMessage(
                MessageEntity(
                    messageId = UUID.randomUUID().toString(),
                    conversationId = conversationId,
                    senderPeerUuid = profile.peerUuid,
                    senderName = "System",
                    isFromMe = false,
                    type = MessageType.SYSTEM,
                    body = "Joined local room \"${room.title}\" hosted nearby.",
                    createdAt = now,
                )
            )
        }
        val packet = P2pPacket(
            packetType = PacketType.ROOM_JOIN,
            messageId = UUID.randomUUID().toString(),
            senderPeerUuid = profile.peerUuid,
            senderUserNumber = profile.userNumber.ifBlank { null },
            senderNickname = profile.nickname.ifBlank { "NearChat User" },
            senderAvatarEmoji = "",
            senderAvatarColorIndex = profile.avatarColorIndex,
            senderBorderId = BorderIds.sanitize(profile.avatarBorderId),
            senderAvatarBase64 = compactAvatar,
            senderPublicKeyBase64 = myPub,
            senderBadges = profile.earnedBadgeIds.toList(),
            conversationType = ConversationType.GROUP_ROOM,
            roomCode = room.roomCode,
            roomTitle = room.title,
            ttlSeconds = room.ephemeralTtlSeconds,
            createdAt = now,
        )
        recordSeenMessage(packet.messageId)
        val sent = mesh.sendPacketBytes(mesh.connectedSessions.value.keys.toList(), packet)
        if (!sent) {
            mesh.sendPacketBytes(mesh.connectedSessions.value.keys.toList(), packet.copy(senderAvatarBase64 = null))
        }
        recordQuest(roomsJoinedOrCreated = 1)
        conversationId
    }

    suspend fun openOrCreateDirectChat(session: ConnectedPeerSession): String? = withContext(Dispatchers.IO) {
        val peerUuid = session.peerUuid ?: return@withContext null
        val conversationId = "dm_$peerUuid"
        val existing = dao.getConversation(conversationId)
        val borderId = BorderIds.sanitize(session.avatarBorderId)
        if (existing == null) {
            dao.upsertConversation(
                ConversationEntity(
                    conversationId = conversationId,
                    type = ConversationType.DIRECT,
                    transportMode = TransportMode.NEARBY,
                    title = session.nickname,
                    peerUuid = peerUuid,
                    peerUserNumber = session.userNumber,
                    avatarEmoji = "",
                    avatarColorIndex = session.avatarColorIndex,
                    avatarBorderId = borderId,
                    avatarThumbnailBase64 = session.avatarBase64,
                    bannerThumbnailBase64 = session.bannerBase64,
                    peerPublicKeyBase64 = session.publicKeyBase64,
                    lastMessagePreview = "E2EE Nearby chat ready",
                    lastMessageAt = System.currentTimeMillis(),
                )
            )
        } else {
            val updatedNum = session.userNumber ?: existing.peerUserNumber
            val updatedPub = session.publicKeyBase64 ?: existing.peerPublicKeyBase64
            val updatedBanner = session.bannerBase64 ?: existing.bannerThumbnailBase64
            if (updatedNum != existing.peerUserNumber ||
                updatedPub != existing.peerPublicKeyBase64 ||
                borderId != existing.avatarBorderId ||
                updatedBanner != existing.bannerThumbnailBase64
            ) {
                dao.upsertConversation(
                    existing.copy(
                        peerUserNumber = updatedNum,
                        peerPublicKeyBase64 = updatedPub,
                        avatarBorderId = borderId,
                        bannerThumbnailBase64 = updatedBanner,
                    )
                )
            }
        }
        conversationId
    }

    // --- Internet Relay Actions ---

    suspend fun searchInternetUsers(query: String): Result<List<DirectoryUser>> = withContext(Dispatchers.IO) {
        relay.searchUsersByEmailOrNickname(query)
    }

    suspend fun openOrCreateInternetDirectChat(peer: DirectoryUser): Result<String> = withContext(Dispatchers.IO) {
        val profile = profileStore.profileFlow.first()
        val result = relay.openOrCreateDirectConversation(profile, peer)
        result.map { doc ->
            syncRelayConversationToRoom(
                doc = doc,
                explicitPeerUserNumber = peer.userNumber.ifBlank { null },
            )
            doc.id
        }.onFailure { err ->
            _relayStatusMessage.value = err.localizedMessage ?: "Failed to open Internet chat."
        }
    }

    suspend fun createInternetGroupRoom(
        title: String,
        ttlSeconds: Int,
        invitedPeers: List<DirectoryUser>,
    ): Result<String> = withContext(Dispatchers.IO) {
        val profile = profileStore.profileFlow.first()
        val result = relay.createInternetGroupRoom(profile, title, ttlSeconds, invitedPeers)
        result.map { (doc, roomKeyB64) ->
            syncRelayConversationToRoom(doc, explicitRoomKeyB64 = roomKeyB64)
            recordQuest(roomsJoinedOrCreated = 1)
            doc.id
        }.onFailure { err ->
            _relayStatusMessage.value = err.localizedMessage ?: "Failed to create Internet room."
        }
    }

    suspend fun joinInternetGroupRoomByCode(roomCode: String): Result<String> = withContext(Dispatchers.IO) {
        val profile = profileStore.profileFlow.first()
        val result = relay.joinInternetGroupRoomByCode(profile, roomCode)
        result.map { doc ->
            syncRelayConversationToRoom(doc)
            recordQuest(roomsJoinedOrCreated = 1)
            doc.id
        }.onFailure { err ->
            _relayStatusMessage.value = err.localizedMessage ?: "Could not join room."
        }
    }

    suspend fun sendTextMessage(conversationId: String, text: String) = withContext(Dispatchers.IO) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return@withContext
        val conversation = dao.getConversation(conversationId) ?: return@withContext
        val profile = profileStore.profileFlow.first()

        if (conversation.transportMode == TransportMode.INTERNET) {
            sendInternetTextMessage(conversation, profile, trimmed)
            return@withContext
        }

        val now = System.currentTimeMillis()
        val msgId = UUID.randomUUID().toString()
        val ttl = conversation.ephemeralTtlSeconds
        val expiresAt = if (ttl > 0) now + ttl * 1000L else null
        val targets = resolveTargetEndpoints(conversation)
        val status = if (targets.isNotEmpty()) MessageStatus.SENT else MessageStatus.SENDING

        val aesKey = resolveNearbyAesKey(conversation, profile.peerUuid)
        val myPub = crypto.getOrCreateIdentityPublicKeyBase64()
        val aad = nearbyAadFor(conversation, profile.peerUuid, msgId)
        val encrypted = aesKey?.let { crypto.encryptText(it, trimmed, aad = aad) }

        val message = MessageEntity(
            messageId = msgId,
            conversationId = conversationId,
            senderPeerUuid = profile.peerUuid,
            senderName = profile.nickname.ifBlank { "Me" },
            senderAvatarEmoji = "",
            senderAvatarColorIndex = profile.avatarColorIndex,
            senderBorderId = BorderIds.sanitize(profile.avatarBorderId),
            isFromMe = true,
            type = MessageType.TEXT,
            body = trimmed,
            status = status,
            encrypted = encrypted != null,
            ttlSeconds = ttl,
            expiresAt = expiresAt,
            createdAt = now,
        )
        recordSeenMessage(msgId)
        dao.upsertMessage(message)
        dao.updateConversationPreview(conversationId, trimmed, now, incrementUnread = false)

        if (targets.isNotEmpty()) {
            val compactAvatar = recompressBase64ForP2p(profile.avatarThumbnailBase64, maxDim = 96, maxRawBytes = 4_000)
            val basePacket = P2pPacket(
                packetType = PacketType.CHAT_TEXT,
                messageId = msgId,
                senderPeerUuid = profile.peerUuid,
                senderUserNumber = profile.userNumber.ifBlank { null },
                senderNickname = profile.nickname.ifBlank { "NearChat User" },
                senderAvatarEmoji = "",
                senderAvatarColorIndex = profile.avatarColorIndex,
                senderBorderId = BorderIds.sanitize(profile.avatarBorderId),
                senderAvatarBase64 = compactAvatar,
                senderPublicKeyBase64 = myPub,
                senderBadges = profile.earnedBadgeIds.toList(),
                conversationType = conversation.type,
                roomCode = conversation.roomCode,
                roomTitle = if (conversation.type == ConversationType.GROUP_ROOM) conversation.title else null,
                body = encrypted?.ciphertextBase64 ?: trimmed,
                ivBase64 = encrypted?.ivBase64,
                encrypted = encrypted != null,
                ttlSeconds = ttl,
                createdAt = now,
            )
            val sent = mesh.sendPacketBytes(targets, basePacket) ||
                mesh.sendPacketBytes(targets, basePacket.copy(senderAvatarBase64 = null))
            if (!sent) {
                dao.updateTransferState(msgId, 0f, MessageStatus.SENDING)
            }
            recordQuest(encryptedMessagesSent = 1)
        } else {
            _relayStatusMessage.value = "Queued · will send automatically when connected."
        }
    }

    private suspend fun sendInternetTextMessage(
        conversation: ConversationEntity,
        profile: UserProfile,
        trimmed: String,
    ) {
        if (_banReason.value != null) {
            emitSystemNotice(message = "Account suspended: ${_banReason.value}", tone = SystemNoticeTone.ALERT)
            return
        }
        val myUid = relay.currentUserUid()
        val senderId = myUid ?: profile.peerUuid
        val relayDoc = relayConversationsById[conversation.conversationId]
        val memberUids = if (myUid != null) {
            relayDoc?.memberUids ?: listOfNotNull(myUid, conversation.peerUuid).distinct()
        } else {
            emptyList()
        }
        val aesKey = if (myUid != null) resolveInternetAesKey(conversation, relayDoc, myUid) else null

        val now = System.currentTimeMillis()
        val msgId = UUID.randomUUID().toString()
        val ttl = conversation.ephemeralTtlSeconds
        val expiresAt = if (ttl > 0) now + ttl * 1000L else null

        val localEntity = MessageEntity(
            messageId = msgId,
            conversationId = conversation.conversationId,
            senderPeerUuid = senderId,
            senderName = profile.nickname.ifBlank { "Me" },
            senderAvatarEmoji = "",
            senderAvatarColorIndex = profile.avatarColorIndex,
            senderBorderId = BorderIds.sanitize(profile.avatarBorderId),
            isFromMe = true,
            type = MessageType.TEXT,
            body = trimmed,
            status = MessageStatus.SENDING,
            encrypted = true,
            ttlSeconds = ttl,
            expiresAt = expiresAt,
            createdAt = now,
        )
        recordSeenMessage(msgId)
        dao.upsertMessage(localEntity)
        dao.updateConversationPreview(conversation.conversationId, trimmed, now, incrementUnread = false)

        if (myUid == null || aesKey == null) {
            _relayStatusMessage.value = "Queued · will send when connected."
            return
        }

        val result = relay.sendEncryptedMessage(
            conversationId = conversation.conversationId,
            messageId = msgId,
            localProfile = profile,
            memberUids = memberUids,
            aesKey = aesKey,
            messageType = MessageType.TEXT,
            content = EncryptedMessageContent(body = trimmed),
            ttlSeconds = ttl,
        )
        if (result.isSuccess) {
            dao.updateTransferState(msgId, 1f, MessageStatus.DELIVERED)
            recordQuest(encryptedMessagesSent = 1)
        } else {
            dao.updateTransferState(msgId, 0f, MessageStatus.SENDING)
            _relayStatusMessage.value = "Queued · will send when connected."
        }
    }

    suspend fun sendMediaAttachment(conversationId: String, sourceUri: Uri, isImage: Boolean) = withContext(Dispatchers.IO) {
        val conversation = dao.getConversation(conversationId) ?: return@withContext
        val profile = profileStore.profileFlow.first()
        val copied = copyUriToChatMedia(sourceUri, isImage) ?: return@withContext

        if (conversation.transportMode == TransportMode.INTERNET) {
            sendInternetMediaAttachment(conversation, profile, copied, isImage)
            return@withContext
        }

        val now = System.currentTimeMillis()
        val msgId = UUID.randomUUID().toString()
        val ttl = conversation.ephemeralTtlSeconds
        val expiresAt = if (ttl > 0) now + ttl * 1000L else null
        val targets = resolveTargetEndpoints(conversation)
        val aesKey = resolveNearbyAesKey(conversation, profile.peerUuid)
        val myPub = crypto.getOrCreateIdentityPublicKeyBase64()

        val messageType = if (isImage) MessageType.IMAGE else MessageType.FILE
        val preview = if (isImage) "📷 Photo" else "📎 ${copied.displayName}"

        val fileAad = nearbyAadFor(conversation, profile.peerUuid, msgId, "|file")
        val nameAad = nearbyAadFor(conversation, profile.peerUuid, msgId, "|name")
        val encryptedFile = if (aesKey != null) {
            val encTarget = File(context.cacheDir, "enc_tx_$msgId.bin")
            if (crypto.encryptFile(aesKey, copied.file, encTarget, aad = fileAad)) {
                encTarget
            } else {
                null
            }
        } else {
            null
        }
        val encryptedTitle = aesKey?.let {
            crypto.encryptText(it, copied.displayName, aad = nameAad)
        }

        val entity = MessageEntity(
            messageId = msgId,
            conversationId = conversationId,
            senderPeerUuid = profile.peerUuid,
            senderName = profile.nickname.ifBlank { "Me" },
            senderAvatarEmoji = "",
            senderAvatarColorIndex = profile.avatarColorIndex,
            senderBorderId = BorderIds.sanitize(profile.avatarBorderId),
            isFromMe = true,
            type = messageType,
            body = copied.displayName,
            attachmentLocalPath = copied.file.absolutePath,
            attachmentName = copied.displayName,
            attachmentMimeType = copied.mimeType,
            attachmentSizeBytes = copied.file.length(),
            transferProgress = if (targets.isNotEmpty()) 0.05f else 0f,
            status = MessageStatus.SENDING,
            encrypted = encryptedFile != null && encryptedTitle != null,
            ttlSeconds = ttl,
            expiresAt = expiresAt,
            createdAt = now,
        )
        recordSeenMessage(msgId)
        dao.upsertMessage(entity)
        dao.updateConversationPreview(conversationId, preview, now, incrementUnread = false)

        if (targets.isNotEmpty()) {
            val fileToSend = encryptedFile ?: copied.file
            val compactAvatar = recompressBase64ForP2p(profile.avatarThumbnailBase64, maxDim = 96, maxRawBytes = 4_000)
            val payloadId = mesh.sendFilePayload(targets, fileToSend) { pid ->
                P2pPacket(
                    packetType = PacketType.MEDIA_HEADER,
                    messageId = msgId,
                    senderPeerUuid = profile.peerUuid,
                    senderUserNumber = profile.userNumber.ifBlank { null },
                    senderNickname = profile.nickname.ifBlank { "NearChat User" },
                    senderAvatarEmoji = "",
                    senderAvatarColorIndex = profile.avatarColorIndex,
                    senderBorderId = BorderIds.sanitize(profile.avatarBorderId),
                    senderAvatarBase64 = compactAvatar,
                    senderPublicKeyBase64 = myPub,
                    senderBadges = profile.earnedBadgeIds.toList(),
                    conversationType = conversation.type,
                    roomCode = conversation.roomCode,
                    roomTitle = if (conversation.type == ConversationType.GROUP_ROOM) conversation.title else null,
                    body = encryptedTitle?.ciphertextBase64 ?: copied.displayName,
                    ivBase64 = encryptedTitle?.ivBase64,
                    encrypted = encryptedFile != null && encryptedTitle != null,
                    ttlSeconds = ttl,
                    payloadId = pid,
                    attachmentName = copied.displayName,
                    attachmentMimeType = copied.mimeType,
                    attachmentSizeBytes = copied.file.length(),
                    isImage = isImage,
                    createdAt = now,
                )
            }
            if (payloadId != null) {
                payloadToIncomingMedia[payloadId] = IncomingMediaMeta(
                    messageId = msgId,
                    conversationId = conversationId,
                    encrypted = false,
                    conversationType = conversation.type,
                    senderPeerUuid = profile.peerUuid,
                    senderPublicKeyBase64 = myPub,
                    fileName = copied.displayName,
                )
            }
            recordQuest(
                documentsSent = if (!isImage) 1 else 0,
                encryptedMessagesSent = 1,
            )
        } else {
            _relayStatusMessage.value = "Queued · will send when connected."
        }
    }

    private suspend fun sendInternetMediaAttachment(
        conversation: ConversationEntity,
        profile: UserProfile,
        copied: CopiedMedia,
        isImage: Boolean,
    ) {
        if (_banReason.value != null) {
            copied.file.delete()
            emitSystemNotice(message = "Account suspended: ${_banReason.value}", tone = SystemNoticeTone.ALERT)
            return
        }
        val mediaBytes = if (isImage) {
            compressImageForRelay(copied.file) ?: copied.file.readBytes()
        } else {
            copied.file.readBytes()
        }
        if (mediaBytes.size > InternetRelayRepository.MAX_RELAY_MEDIA_RAW_BYTES) {
            copied.file.delete()
            _relayStatusMessage.value = "Online relay supports attachments up to 600 KB. Use Nearby for large files."
            return
        }
        if (isImage) {
            runCatching { copied.file.writeBytes(mediaBytes) }
        }

        val myUid = relay.currentUserUid()
        val senderId = myUid ?: profile.peerUuid
        val relayDoc = relayConversationsById[conversation.conversationId]
        val memberUids = if (myUid != null) {
            relayDoc?.memberUids ?: listOfNotNull(myUid, conversation.peerUuid).distinct()
        } else emptyList()
        val aesKey = if (myUid != null) resolveInternetAesKey(conversation, relayDoc, myUid) else null

        val now = System.currentTimeMillis()
        val msgId = UUID.randomUUID().toString()
        val ttl = conversation.ephemeralTtlSeconds
        val expiresAt = if (ttl > 0) now + ttl * 1000L else null
        val messageType = if (isImage) MessageType.IMAGE else MessageType.FILE
        val preview = if (isImage) "📷 Photo" else "📎 ${copied.displayName}"

        val entity = MessageEntity(
            messageId = msgId,
            conversationId = conversation.conversationId,
            senderPeerUuid = senderId,
            senderName = profile.nickname.ifBlank { "Me" },
            senderAvatarEmoji = "",
            senderAvatarColorIndex = profile.avatarColorIndex,
            senderBorderId = BorderIds.sanitize(profile.avatarBorderId),
            isFromMe = true,
            type = messageType,
            body = copied.displayName,
            attachmentLocalPath = copied.file.absolutePath,
            attachmentName = copied.displayName,
            attachmentMimeType = copied.mimeType,
            attachmentSizeBytes = copied.file.length(),
            transferProgress = if (myUid != null && aesKey != null) 0.25f else 0f,
            status = MessageStatus.SENDING,
            encrypted = true,
            ttlSeconds = ttl,
            expiresAt = expiresAt,
            createdAt = now,
        )
        recordSeenMessage(msgId)
        dao.upsertMessage(entity)
        dao.updateConversationPreview(conversation.conversationId, preview, now, incrementUnread = false)

        if (myUid == null || aesKey == null) {
            _relayStatusMessage.value = "Queued · will send when connected."
            return
        }

        val result = relay.sendEncryptedMessage(
            conversationId = conversation.conversationId,
            messageId = msgId,
            localProfile = profile,
            memberUids = memberUids,
            aesKey = aesKey,
            messageType = messageType,
            content = EncryptedMessageContent(
                body = copied.displayName,
                attachmentName = copied.displayName,
                attachmentMimeType = copied.mimeType,
                attachmentSizeBytes = mediaBytes.size.toLong(),
            ),
            ttlSeconds = ttl,
            mediaBytes = mediaBytes,
        )
        if (result.isSuccess) {
            dao.updateTransferState(msgId, 1f, MessageStatus.DELIVERED)
            recordQuest(
                documentsSent = if (!isImage) 1 else 0,
                encryptedMessagesSent = 1,
            )
        } else {
            dao.updateTransferState(msgId, 0f, MessageStatus.SENDING)
            _relayStatusMessage.value = "Queued · will send when connected."
        }
    }

    suspend fun sendVoiceNote(conversationId: String, audioFile: File, durationMs: Long) = withContext(Dispatchers.IO) {
        if (!audioFile.exists()) return@withContext
        val conversation = dao.getConversation(conversationId) ?: return@withContext
        val profile = profileStore.profileFlow.first()

        val mediaDir = File(context.filesDir, "chat_media").apply { mkdirs() }
        val localFile = File(mediaDir, "voice_${System.currentTimeMillis()}.m4a")
        runCatching { audioFile.copyTo(localFile, overwrite = true) }
        runCatching { audioFile.delete() }

        val now = System.currentTimeMillis()
        val msgId = UUID.randomUUID().toString()
        val ttl = conversation.ephemeralTtlSeconds
        val expiresAt = if (ttl > 0) now + ttl * 1000L else null
        val preview = "🎤 Voice note"

        if (conversation.transportMode == TransportMode.INTERNET) {
            if (_banReason.value != null) {
                localFile.delete()
                emitSystemNotice(message = "Account suspended: ${_banReason.value}", tone = SystemNoticeTone.ALERT)
                return@withContext
            }
            val audioBytes = localFile.readBytes()
            if (audioBytes.size > InternetRelayRepository.MAX_RELAY_MEDIA_RAW_BYTES) {
                localFile.delete()
                _relayStatusMessage.value = "Voice note exceeds 600 KB relay limit."
                return@withContext
            }
            val myUid = relay.currentUserUid()
            val senderId = myUid ?: profile.peerUuid
            val relayDoc = relayConversationsById[conversationId]
            val memberUids = if (myUid != null) {
                relayDoc?.memberUids ?: listOfNotNull(myUid, conversation.peerUuid).distinct()
            } else emptyList()
            val aesKey = if (myUid != null) resolveInternetAesKey(conversation, relayDoc, myUid) else null

            val entity = MessageEntity(
                messageId = msgId,
                conversationId = conversationId,
                senderPeerUuid = senderId,
                senderName = profile.nickname.ifBlank { "Me" },
                senderAvatarColorIndex = profile.avatarColorIndex,
                senderBorderId = BorderIds.sanitize(profile.avatarBorderId),
                isFromMe = true,
                type = MessageType.VOICE,
                body = preview,
                attachmentLocalPath = localFile.absolutePath,
                attachmentName = localFile.name,
                attachmentMimeType = "audio/mp4",
                attachmentSizeBytes = localFile.length(),
                durationMs = durationMs,
                transferProgress = if (myUid != null && aesKey != null) 0.2f else 0f,
                status = MessageStatus.SENDING,
                encrypted = true,
                ttlSeconds = ttl,
                expiresAt = expiresAt,
                createdAt = now,
            )
            recordSeenMessage(msgId)
            dao.upsertMessage(entity)
            dao.updateConversationPreview(conversationId, preview, now, incrementUnread = false)

            if (myUid == null || aesKey == null) {
                _relayStatusMessage.value = "Queued · will send when connected."
                return@withContext
            }

            val res = relay.sendEncryptedMessage(
                conversationId = conversationId,
                messageId = msgId,
                localProfile = profile,
                memberUids = memberUids,
                aesKey = aesKey,
                messageType = MessageType.VOICE,
                content = EncryptedMessageContent(
                    body = preview,
                    attachmentName = localFile.name,
                    attachmentMimeType = "audio/mp4",
                    attachmentSizeBytes = localFile.length(),
                    durationMs = durationMs,
                ),
                ttlSeconds = ttl,
                mediaBytes = audioBytes,
            )
            if (res.isSuccess) {
                dao.updateTransferState(msgId, 1f, MessageStatus.DELIVERED)
                recordQuest(voiceSent = 1, encryptedMessagesSent = 1)
            } else {
                dao.updateTransferState(msgId, 0f, MessageStatus.SENDING)
                _relayStatusMessage.value = "Queued · will send when connected."
            }
            return@withContext
        }

        // Nearby P2P Voice Note
        val targets = resolveTargetEndpoints(conversation)
        val aesKey = resolveNearbyAesKey(conversation, profile.peerUuid)
        val myPub = crypto.getOrCreateIdentityPublicKeyBase64()
        val fileAad = nearbyAadFor(conversation, profile.peerUuid, msgId, "|file")
        val nameAad = nearbyAadFor(conversation, profile.peerUuid, msgId, "|name")
        val encryptedFile = aesKey?.let {
            val encTarget = File(context.cacheDir, "enc_voice_$msgId.bin")
            if (crypto.encryptFile(it, localFile, encTarget, aad = fileAad)) encTarget else null
        }
        val encryptedTitle = aesKey?.let {
            crypto.encryptText(it, localFile.name, aad = nameAad)
        }

        val entity = MessageEntity(
            messageId = msgId,
            conversationId = conversationId,
            senderPeerUuid = profile.peerUuid,
            senderName = profile.nickname.ifBlank { "Me" },
            senderAvatarColorIndex = profile.avatarColorIndex,
            senderBorderId = BorderIds.sanitize(profile.avatarBorderId),
            isFromMe = true,
            type = MessageType.VOICE,
            body = preview,
            attachmentLocalPath = localFile.absolutePath,
            attachmentName = localFile.name,
            attachmentMimeType = "audio/mp4",
            attachmentSizeBytes = localFile.length(),
            durationMs = durationMs,
            transferProgress = if (targets.isNotEmpty()) 0.05f else 0f,
            status = MessageStatus.SENDING,
            encrypted = encryptedFile != null && encryptedTitle != null,
            ttlSeconds = ttl,
            expiresAt = expiresAt,
            createdAt = now,
        )
        recordSeenMessage(msgId)
        dao.upsertMessage(entity)
        dao.updateConversationPreview(conversationId, preview, now, incrementUnread = false)

        if (targets.isNotEmpty()) {
            val fileToSend = encryptedFile ?: localFile
            val compactAvatar = recompressBase64ForP2p(profile.avatarThumbnailBase64, maxDim = 96, maxRawBytes = 4_000)
            val payloadId = mesh.sendFilePayload(targets, fileToSend) { pid ->
                P2pPacket(
                    packetType = PacketType.MEDIA_HEADER,
                    messageId = msgId,
                    senderPeerUuid = profile.peerUuid,
                    senderUserNumber = profile.userNumber.ifBlank { null },
                    senderNickname = profile.nickname.ifBlank { "NearChat User" },
                    senderAvatarColorIndex = profile.avatarColorIndex,
                    senderBorderId = BorderIds.sanitize(profile.avatarBorderId),
                    senderAvatarBase64 = compactAvatar,
                    senderPublicKeyBase64 = myPub,
                    senderBadges = profile.earnedBadgeIds.toList(),
                    conversationType = conversation.type,
                    roomCode = conversation.roomCode,
                    roomTitle = if (conversation.type == ConversationType.GROUP_ROOM) conversation.title else null,
                    body = encryptedTitle?.ciphertextBase64 ?: localFile.name,
                    ivBase64 = encryptedTitle?.ivBase64,
                    encrypted = encryptedFile != null && encryptedTitle != null,
                    ttlSeconds = ttl,
                    payloadId = pid,
                    attachmentName = localFile.name,
                    attachmentMimeType = "audio/mp4",
                    attachmentSizeBytes = localFile.length(),
                    isVoiceNote = true,
                    audioDurationMs = durationMs,
                    createdAt = now,
                )
            }
            if (payloadId != null) {
                payloadToIncomingMedia[payloadId] = IncomingMediaMeta(
                    messageId = msgId,
                    conversationId = conversationId,
                    encrypted = false,
                    conversationType = conversation.type,
                    senderPeerUuid = profile.peerUuid,
                    senderPublicKeyBase64 = myPub,
                    fileName = localFile.name,
                )
            }
            recordQuest(voiceSent = 1, encryptedMessagesSent = 1)
        } else {
            _relayStatusMessage.value = "Queued · will send when connected."
        }
    }

    suspend fun sendBuiltInSticker(conversationId: String, stickerId: String) = withContext(Dispatchers.IO) {
        val conversation = dao.getConversation(conversationId) ?: return@withContext
        val profile = profileStore.profileFlow.first()
        val now = System.currentTimeMillis()
        val msgId = UUID.randomUUID().toString()
        val ttl = conversation.ephemeralTtlSeconds
        val expiresAt = if (ttl > 0) now + ttl * 1000L else null
        val preview = "✨ Sticker"

        if (conversation.transportMode == TransportMode.INTERNET) {
            if (_banReason.value != null) return@withContext
            val myUid = relay.currentUserUid()
            val senderId = myUid ?: profile.peerUuid
            val relayDoc = relayConversationsById[conversationId]
            val memberUids = if (myUid != null) {
                relayDoc?.memberUids ?: listOfNotNull(myUid, conversation.peerUuid).distinct()
            } else emptyList()
            val aesKey = if (myUid != null) resolveInternetAesKey(conversation, relayDoc, myUid) else null

            dao.upsertMessage(
                MessageEntity(
                    messageId = msgId,
                    conversationId = conversationId,
                    senderPeerUuid = senderId,
                    senderName = profile.nickname.ifBlank { "Me" },
                    senderAvatarColorIndex = profile.avatarColorIndex,
                    senderBorderId = BorderIds.sanitize(profile.avatarBorderId),
                    isFromMe = true,
                    type = MessageType.STICKER,
                    body = stickerId,
                    status = MessageStatus.SENDING,
                    encrypted = true,
                    ttlSeconds = ttl,
                    expiresAt = expiresAt,
                    createdAt = now,
                )
            )
            recordSeenMessage(msgId)
            dao.updateConversationPreview(conversationId, preview, now, incrementUnread = false)

            if (myUid == null || aesKey == null) {
                _relayStatusMessage.value = "Queued · will send when connected."
                return@withContext
            }

            val res = relay.sendEncryptedMessage(
                conversationId = conversationId,
                messageId = msgId,
                localProfile = profile,
                memberUids = memberUids,
                aesKey = aesKey,
                messageType = MessageType.STICKER,
                content = EncryptedMessageContent(body = stickerId),
                ttlSeconds = ttl,
            )
            if (res.isSuccess) {
                dao.updateTransferState(msgId, 1f, MessageStatus.DELIVERED)
                recordQuest(encryptedMessagesSent = 1)
            } else {
                dao.updateTransferState(msgId, 0f, MessageStatus.SENDING)
            }
            return@withContext
        }

        val targets = resolveTargetEndpoints(conversation)
        val aesKey = resolveNearbyAesKey(conversation, profile.peerUuid)
        val myPub = crypto.getOrCreateIdentityPublicKeyBase64()
        val encrypted = aesKey?.let {
            crypto.encryptText(it, stickerId, aad = nearbyAadFor(conversation, profile.peerUuid, msgId))
        }

        dao.upsertMessage(
            MessageEntity(
                messageId = msgId,
                conversationId = conversationId,
                senderPeerUuid = profile.peerUuid,
                senderName = profile.nickname.ifBlank { "Me" },
                senderAvatarColorIndex = profile.avatarColorIndex,
                senderBorderId = BorderIds.sanitize(profile.avatarBorderId),
                isFromMe = true,
                type = MessageType.STICKER,
                body = stickerId,
                status = if (targets.isNotEmpty()) MessageStatus.SENT else MessageStatus.SENDING,
                encrypted = encrypted != null,
                ttlSeconds = ttl,
                expiresAt = expiresAt,
                createdAt = now,
            )
        )
        recordSeenMessage(msgId)
        dao.updateConversationPreview(conversationId, preview, now, incrementUnread = false)

        if (targets.isNotEmpty()) {
            val compactAvatar = recompressBase64ForP2p(profile.avatarThumbnailBase64, maxDim = 96, maxRawBytes = 4_000)
            val packet = P2pPacket(
                packetType = PacketType.CHAT_TEXT,
                messageId = msgId,
                senderPeerUuid = profile.peerUuid,
                senderUserNumber = profile.userNumber.ifBlank { null },
                senderNickname = profile.nickname.ifBlank { "NearChat User" },
                senderAvatarColorIndex = profile.avatarColorIndex,
                senderBorderId = BorderIds.sanitize(profile.avatarBorderId),
                senderAvatarBase64 = compactAvatar,
                senderPublicKeyBase64 = myPub,
                senderBadges = profile.earnedBadgeIds.toList(),
                conversationType = conversation.type,
                roomCode = conversation.roomCode,
                roomTitle = if (conversation.type == ConversationType.GROUP_ROOM) conversation.title else null,
                body = encrypted?.ciphertextBase64 ?: stickerId,
                ivBase64 = encrypted?.ivBase64,
                encrypted = encrypted != null,
                ttlSeconds = ttl,
                isSticker = true,
                createdAt = now,
            )
            val sent = mesh.sendPacketBytes(targets, packet) ||
                mesh.sendPacketBytes(targets, packet.copy(senderAvatarBase64 = null))
            if (!sent) {
                dao.updateTransferState(msgId, 0f, MessageStatus.SENDING)
            }
            recordQuest(encryptedMessagesSent = 1)
        } else {
            _relayStatusMessage.value = "Queued · will send when connected."
        }
    }

    suspend fun sendCustomSticker(conversationId: String, stickerItem: CustomStickerItem) = withContext(Dispatchers.IO) {
        val srcFile = File(stickerItem.filePath)
        if (!srcFile.exists()) return@withContext
        val conversation = dao.getConversation(conversationId) ?: return@withContext
        val profile = profileStore.profileFlow.first()

        val mediaDir = File(context.filesDir, "chat_media").apply { mkdirs() }
        val localFile = File(mediaDir, "stk_tx_${System.currentTimeMillis()}_${stickerItem.id}.png")
        runCatching { srcFile.copyTo(localFile, overwrite = true) }.getOrElse { return@withContext }

        val now = System.currentTimeMillis()
        val msgId = UUID.randomUUID().toString()
        val ttl = conversation.ephemeralTtlSeconds
        val expiresAt = if (ttl > 0) now + ttl * 1000L else null
        val preview = "✨ Sticker"

        if (conversation.transportMode == TransportMode.INTERNET) {
            if (_banReason.value != null) {
                localFile.delete()
                return@withContext
            }
            val pngBytes = localFile.readBytes()
            if (pngBytes.size > InternetRelayRepository.MAX_RELAY_MEDIA_RAW_BYTES) {
                localFile.delete()
                return@withContext
            }
            val myUid = relay.currentUserUid()
            val senderId = myUid ?: profile.peerUuid
            val relayDoc = relayConversationsById[conversationId]
            val memberUids = if (myUid != null) {
                relayDoc?.memberUids ?: listOfNotNull(myUid, conversation.peerUuid).distinct()
            } else emptyList()
            val aesKey = if (myUid != null) resolveInternetAesKey(conversation, relayDoc, myUid) else null

            dao.upsertMessage(
                MessageEntity(
                    messageId = msgId,
                    conversationId = conversationId,
                    senderPeerUuid = senderId,
                    senderName = profile.nickname.ifBlank { "Me" },
                    senderAvatarColorIndex = profile.avatarColorIndex,
                    senderBorderId = BorderIds.sanitize(profile.avatarBorderId),
                    isFromMe = true,
                    type = MessageType.STICKER,
                    body = "custom:${stickerItem.id}",
                    attachmentLocalPath = localFile.absolutePath,
                    attachmentName = localFile.name,
                    attachmentMimeType = "image/png",
                    attachmentSizeBytes = localFile.length(),
                    stickerLabel = stickerItem.label.ifBlank { null },
                    transferProgress = if (myUid != null && aesKey != null) 0.25f else 0f,
                    status = MessageStatus.SENDING,
                    encrypted = true,
                    ttlSeconds = ttl,
                    expiresAt = expiresAt,
                    createdAt = now,
                )
            )
            recordSeenMessage(msgId)
            dao.updateConversationPreview(conversationId, preview, now, incrementUnread = false)

            if (myUid == null || aesKey == null) {
                _relayStatusMessage.value = "Queued · will send when connected."
                return@withContext
            }

            val res = relay.sendEncryptedMessage(
                conversationId = conversationId,
                messageId = msgId,
                localProfile = profile,
                memberUids = memberUids,
                aesKey = aesKey,
                messageType = MessageType.STICKER,
                content = EncryptedMessageContent(
                    body = "custom:${stickerItem.id}",
                    attachmentName = localFile.name,
                    attachmentMimeType = "image/png",
                    attachmentSizeBytes = localFile.length(),
                    stickerLabel = stickerItem.label.ifBlank { null },
                ),
                ttlSeconds = ttl,
                mediaBytes = pngBytes,
            )
            if (res.isSuccess) {
                dao.updateTransferState(msgId, 1f, MessageStatus.DELIVERED)
                recordQuest(encryptedMessagesSent = 1)
            } else {
                dao.updateTransferState(msgId, 0f, MessageStatus.SENDING)
            }
            return@withContext
        }

        val targets = resolveTargetEndpoints(conversation)
        val aesKey = resolveNearbyAesKey(conversation, profile.peerUuid)
        val myPub = crypto.getOrCreateIdentityPublicKeyBase64()
        val fileAad = nearbyAadFor(conversation, profile.peerUuid, msgId, "|file")
        val nameAad = nearbyAadFor(conversation, profile.peerUuid, msgId, "|name")
        val encryptedFile = aesKey?.let {
            val encTarget = File(context.cacheDir, "enc_stk_$msgId.bin")
            if (crypto.encryptFile(it, localFile, encTarget, aad = fileAad)) encTarget else null
        }
        val encryptedTitle = aesKey?.let {
            crypto.encryptText(it, localFile.name, aad = nameAad)
        }

        dao.upsertMessage(
            MessageEntity(
                messageId = msgId,
                conversationId = conversationId,
                senderPeerUuid = profile.peerUuid,
                senderName = profile.nickname.ifBlank { "Me" },
                senderAvatarColorIndex = profile.avatarColorIndex,
                senderBorderId = BorderIds.sanitize(profile.avatarBorderId),
                isFromMe = true,
                type = MessageType.STICKER,
                body = "custom:${stickerItem.id}",
                attachmentLocalPath = localFile.absolutePath,
                attachmentName = localFile.name,
                attachmentMimeType = "image/png",
                attachmentSizeBytes = localFile.length(),
                stickerLabel = stickerItem.label.ifBlank { null },
                transferProgress = if (targets.isNotEmpty()) 0.05f else 0f,
                status = MessageStatus.SENDING,
                encrypted = encryptedFile != null && encryptedTitle != null,
                ttlSeconds = ttl,
                expiresAt = expiresAt,
                createdAt = now,
            )
        )
        recordSeenMessage(msgId)
        dao.updateConversationPreview(conversationId, preview, now, incrementUnread = false)

        if (targets.isNotEmpty()) {
            val fileToSend = encryptedFile ?: localFile
            val compactAvatar = recompressBase64ForP2p(profile.avatarThumbnailBase64, maxDim = 96, maxRawBytes = 4_000)
            val payloadId = mesh.sendFilePayload(targets, fileToSend) { pid ->
                P2pPacket(
                    packetType = PacketType.MEDIA_HEADER,
                    messageId = msgId,
                    senderPeerUuid = profile.peerUuid,
                    senderUserNumber = profile.userNumber.ifBlank { null },
                    senderNickname = profile.nickname.ifBlank { "NearChat User" },
                    senderAvatarColorIndex = profile.avatarColorIndex,
                    senderBorderId = BorderIds.sanitize(profile.avatarBorderId),
                    senderAvatarBase64 = compactAvatar,
                    senderPublicKeyBase64 = myPub,
                    senderBadges = profile.earnedBadgeIds.toList(),
                    conversationType = conversation.type,
                    roomCode = conversation.roomCode,
                    roomTitle = if (conversation.type == ConversationType.GROUP_ROOM) conversation.title else null,
                    body = encryptedTitle?.ciphertextBase64 ?: localFile.name,
                    ivBase64 = encryptedTitle?.ivBase64,
                    encrypted = encryptedFile != null && encryptedTitle != null,
                    ttlSeconds = ttl,
                    payloadId = pid,
                    attachmentName = localFile.name,
                    attachmentMimeType = "image/png",
                    attachmentSizeBytes = localFile.length(),
                    isSticker = true,
                    stickerLabel = stickerItem.label.ifBlank { null },
                    createdAt = now,
                )
            }
            if (payloadId != null) {
                payloadToIncomingMedia[payloadId] = IncomingMediaMeta(
                    messageId = msgId,
                    conversationId = conversationId,
                    encrypted = false,
                    conversationType = conversation.type,
                    senderPeerUuid = profile.peerUuid,
                    senderPublicKeyBase64 = myPub,
                    fileName = localFile.name,
                )
            }
            recordQuest(encryptedMessagesSent = 1)
        } else {
            _relayStatusMessage.value = "Queued · will send when connected."
        }
    }

    suspend fun toggleMessageReaction(messageId: String, emoji: String) = withContext(Dispatchers.IO) {
        val msg = dao.getMessageById(messageId) ?: return@withContext
        val conv = dao.getConversation(msg.conversationId) ?: return@withContext
        val profile = profileStore.profileFlow.first()
        val myKey = if (conv.transportMode == TransportMode.INTERNET) {
            relay.currentUserUid() ?: return@withContext
        } else {
            profile.peerUuid
        }
        val currentMap = if (msg.reactionsJson.isNotBlank()) {
            runCatching { json.decodeFromString<Map<String, String>>(msg.reactionsJson) }
                .getOrDefault(emptyMap())
                .toMutableMap()
        } else mutableMapOf()
        val cleanEmoji = emoji.trim().take(8)
        val nextEmoji: String?
        if (currentMap[myKey] == cleanEmoji) {
            currentMap.remove(myKey)
            nextEmoji = null
        } else {
            currentMap[myKey] = cleanEmoji
            nextEmoji = cleanEmoji
        }
        val nextJson = if (currentMap.isEmpty()) "" else json.encodeToString(currentMap)
        dao.updateMessageReactions(messageId, nextJson)

        if (conv.transportMode == TransportMode.INTERNET) {
            relay.reactToMessage(conv.conversationId, messageId, nextEmoji)
        } else {
            val targets = resolveTargetEndpoints(conv)
            if (targets.isNotEmpty()) {
                val pkt = P2pPacket(
                    packetType = PacketType.MESSAGE_REACT,
                    messageId = UUID.randomUUID().toString(),
                    senderPeerUuid = profile.peerUuid,
                    senderNickname = profile.nickname.ifBlank { "NearChat User" },
                    conversationType = conv.type,
                    roomCode = conv.roomCode,
                    targetMessageId = messageId,
                    reactionEmoji = nextEmoji ?: "",
                )
                recordSeenMessage(pkt.messageId)
                mesh.sendPacketBytes(targets, pkt)
            }
        }
    }

    suspend fun editTextMessage(messageId: String, newBody: String) = withContext(Dispatchers.IO) {
        val trimmed = newBody.trim()
        if (trimmed.isEmpty()) return@withContext
        val msg = dao.getMessageById(messageId) ?: return@withContext
        if (!msg.isFromMe || msg.type != MessageType.TEXT || msg.body == trimmed) return@withContext
        val conv = dao.getConversation(msg.conversationId) ?: return@withContext
        val profile = profileStore.profileFlow.first()
        val now = System.currentTimeMillis()

        dao.updateMessageBodyAndEditedAt(messageId, trimmed, now)
        val latest = dao.getLatestMessage(conv.conversationId)
        if (latest?.messageId == messageId) {
            dao.updateConversationPreview(conv.conversationId, trimmed, latest.createdAt, incrementUnread = false)
        }

        if (conv.transportMode == TransportMode.INTERNET) {
            val myUid = relay.currentUserUid() ?: return@withContext
            val relayDoc = relayConversationsById[conv.conversationId]
            val aesKey = resolveInternetAesKey(conv, relayDoc, myUid) ?: return@withContext
            relay.editEncryptedMessage(
                conversationId = conv.conversationId,
                messageId = messageId,
                aesKey = aesKey,
                newContent = EncryptedMessageContent(
                    body = trimmed,
                    forwardedFromName = msg.forwardedFromName,
                ),
                editedAtLong = now,
            )
        } else {
            val targets = resolveTargetEndpoints(conv)
            if (targets.isNotEmpty()) {
                val aesKey = resolveNearbyAesKey(conv, profile.peerUuid)
                val encrypted = aesKey?.let {
                    crypto.encryptText(it, trimmed, aad = nearbyAadFor(conv, profile.peerUuid, messageId))
                }
                val pkt = P2pPacket(
                    packetType = PacketType.MESSAGE_EDIT,
                    messageId = UUID.randomUUID().toString(),
                    senderPeerUuid = profile.peerUuid,
                    senderNickname = profile.nickname.ifBlank { "NearChat User" },
                    conversationType = conv.type,
                    roomCode = conv.roomCode,
                    targetMessageId = messageId,
                    body = encrypted?.ciphertextBase64 ?: trimmed,
                    ivBase64 = encrypted?.ivBase64,
                    encrypted = encrypted != null,
                    editedAt = now,
                )
                recordSeenMessage(pkt.messageId)
                mesh.sendPacketBytes(targets, pkt)
            }
        }
    }

    suspend fun forwardMessage(sourceMessageId: String, targetConversationId: String): Result<String> = withContext(Dispatchers.IO) {
        val src = dao.getMessageById(sourceMessageId) ?: return@withContext Result.failure(IllegalStateException("Message not found"))
        val targetConv = dao.getConversation(targetConversationId) ?: return@withContext Result.failure(IllegalStateException("Conversation not found"))
        val profile = profileStore.profileFlow.first()
        val forwardedFrom = src.forwardedFromName ?: src.senderName.ifBlank { "NearChat User" }
        val now = System.currentTimeMillis()
        val msgId = UUID.randomUUID().toString()
        val ttl = targetConv.ephemeralTtlSeconds
        val expiresAt = if (ttl > 0) now + ttl * 1000L else null

        val localCopyFile: File? = src.attachmentLocalPath?.let { File(it) }?.takeIf { it.exists() }?.let { orig ->
            val mediaDir = File(context.filesDir, "chat_media").apply { mkdirs() }
            val ext = orig.extension.ifBlank { "bin" }
            val dest = File(mediaDir, "fwd_${now}_${orig.nameWithoutExtension.take(12)}.$ext")
            runCatching { orig.copyTo(dest, overwrite = true); dest }.getOrNull()
        }

        if (targetConv.transportMode == TransportMode.INTERNET) {
            if (_banReason.value != null) {
                localCopyFile?.delete()
                return@withContext Result.failure(IllegalStateException("Account suspended"))
            }
            val mediaBytes = localCopyFile?.readBytes()
            if (mediaBytes != null && mediaBytes.size > InternetRelayRepository.MAX_RELAY_MEDIA_RAW_BYTES) {
                localCopyFile.delete()
                return@withContext Result.failure(IllegalArgumentException("Attachment exceeds 600 KB online relay limit."))
            }
            val myUid = relay.currentUserUid()
            val senderId = myUid ?: profile.peerUuid
            val relayDoc = relayConversationsById[targetConversationId]
            val memberUids = if (myUid != null) {
                relayDoc?.memberUids ?: listOfNotNull(myUid, targetConv.peerUuid).distinct()
            } else emptyList()
            val aesKey = if (myUid != null) resolveInternetAesKey(targetConv, relayDoc, myUid) else null

            val preview = when (src.type) {
                MessageType.IMAGE -> "📷 Photo"
                MessageType.FILE -> "📎 ${src.attachmentName ?: "File"}"
                MessageType.VOICE -> "🎤 Voice note"
                MessageType.STICKER -> "✨ Sticker"
                else -> src.body
            }
            dao.upsertMessage(
                MessageEntity(
                    messageId = msgId,
                    conversationId = targetConversationId,
                    senderPeerUuid = senderId,
                    senderName = profile.nickname.ifBlank { "Me" },
                    senderAvatarColorIndex = profile.avatarColorIndex,
                    senderBorderId = BorderIds.sanitize(profile.avatarBorderId),
                    isFromMe = true,
                    type = src.type,
                    body = src.body,
                    attachmentLocalPath = localCopyFile?.absolutePath,
                    attachmentName = src.attachmentName,
                    attachmentMimeType = src.attachmentMimeType,
                    attachmentSizeBytes = localCopyFile?.length() ?: src.attachmentSizeBytes,
                    durationMs = src.durationMs,
                    stickerLabel = src.stickerLabel,
                    transferProgress = if (myUid != null && aesKey != null) 0.2f else 0f,
                    status = MessageStatus.SENDING,
                    encrypted = true,
                    ttlSeconds = ttl,
                    expiresAt = expiresAt,
                    forwardedFromName = forwardedFrom,
                    createdAt = now,
                )
            )
            recordSeenMessage(msgId)
            dao.updateConversationPreview(targetConversationId, preview, now, incrementUnread = false)
            if (myUid != null && aesKey != null) {
                val res = relay.sendEncryptedMessage(
                    conversationId = targetConversationId,
                    messageId = msgId,
                    localProfile = profile,
                    memberUids = memberUids,
                    aesKey = aesKey,
                    messageType = src.type,
                    content = EncryptedMessageContent(
                        body = src.body,
                        attachmentName = src.attachmentName,
                        attachmentMimeType = src.attachmentMimeType,
                        attachmentSizeBytes = localCopyFile?.length() ?: src.attachmentSizeBytes,
                        durationMs = src.durationMs,
                        stickerLabel = src.stickerLabel,
                        forwardedFromName = forwardedFrom,
                    ),
                    ttlSeconds = ttl,
                    mediaBytes = mediaBytes,
                )
                if (res.isSuccess) {
                    dao.updateTransferState(msgId, 1f, MessageStatus.DELIVERED)
                } else {
                    dao.updateTransferState(msgId, 0f, MessageStatus.SENDING)
                }
            }
            return@withContext Result.success(targetConv.title)
        }

        // Nearby forward
        val targets = resolveTargetEndpoints(targetConv)
        val aesKey = resolveNearbyAesKey(targetConv, profile.peerUuid)
        val myPub = crypto.getOrCreateIdentityPublicKeyBase64()
        val preview = when (src.type) {
            MessageType.IMAGE -> "📷 Photo"
            MessageType.FILE -> "📎 ${src.attachmentName ?: "File"}"
            MessageType.VOICE -> "🎤 Voice note"
            MessageType.STICKER -> "✨ Sticker"
            else -> src.body
        }
        val isMediaPayload = localCopyFile != null &&
            (src.type == MessageType.IMAGE || src.type == MessageType.FILE || src.type == MessageType.VOICE || (src.type == MessageType.STICKER && src.body.startsWith("custom:")))

        dao.upsertMessage(
            MessageEntity(
                messageId = msgId,
                conversationId = targetConversationId,
                senderPeerUuid = profile.peerUuid,
                senderName = profile.nickname.ifBlank { "Me" },
                senderAvatarColorIndex = profile.avatarColorIndex,
                senderBorderId = BorderIds.sanitize(profile.avatarBorderId),
                isFromMe = true,
                type = src.type,
                body = src.body,
                attachmentLocalPath = localCopyFile?.absolutePath,
                attachmentName = src.attachmentName,
                attachmentMimeType = src.attachmentMimeType,
                attachmentSizeBytes = localCopyFile?.length() ?: src.attachmentSizeBytes,
                durationMs = src.durationMs,
                stickerLabel = src.stickerLabel,
                transferProgress = if (targets.isNotEmpty() && !isMediaPayload) 1f else 0f,
                status = if (!isMediaPayload && targets.isNotEmpty()) MessageStatus.SENT else MessageStatus.SENDING,
                encrypted = aesKey != null,
                ttlSeconds = ttl,
                expiresAt = expiresAt,
                forwardedFromName = forwardedFrom,
                createdAt = now,
            )
        )
        recordSeenMessage(msgId)
        dao.updateConversationPreview(targetConversationId, preview, now, incrementUnread = false)

        if (targets.isNotEmpty()) {
            val compactAvatar = recompressBase64ForP2p(profile.avatarThumbnailBase64, maxDim = 96, maxRawBytes = 4_000)
            if (isMediaPayload && localCopyFile != null) {
                val fileName = src.attachmentName ?: localCopyFile.name
                val encryptedFile = aesKey?.let {
                    val encTarget = File(context.cacheDir, "enc_fwd_$msgId.bin")
                    if (crypto.encryptFile(it, localCopyFile, encTarget, aad = nearbyAadFor(targetConv, profile.peerUuid, msgId, "|file"))) encTarget else null
                }
                val encryptedTitle = aesKey?.let {
                    crypto.encryptText(it, fileName, aad = nearbyAadFor(targetConv, profile.peerUuid, msgId, "|name"))
                }
                val pid = mesh.sendFilePayload(targets, encryptedFile ?: localCopyFile) { payloadId ->
                    P2pPacket(
                        packetType = PacketType.MEDIA_HEADER,
                        messageId = msgId,
                        senderPeerUuid = profile.peerUuid,
                        senderUserNumber = profile.userNumber.ifBlank { null },
                        senderNickname = profile.nickname.ifBlank { "NearChat User" },
                        senderAvatarColorIndex = profile.avatarColorIndex,
                        senderBorderId = BorderIds.sanitize(profile.avatarBorderId),
                        senderAvatarBase64 = compactAvatar,
                        senderPublicKeyBase64 = myPub,
                        senderBadges = profile.earnedBadgeIds.toList(),
                        conversationType = targetConv.type,
                        roomCode = targetConv.roomCode,
                        roomTitle = if (targetConv.type == ConversationType.GROUP_ROOM) targetConv.title else null,
                        body = encryptedTitle?.ciphertextBase64 ?: fileName,
                        ivBase64 = encryptedTitle?.ivBase64,
                        encrypted = encryptedFile != null && encryptedTitle != null,
                        ttlSeconds = ttl,
                        payloadId = payloadId,
                        attachmentName = fileName,
                        attachmentMimeType = src.attachmentMimeType,
                        attachmentSizeBytes = localCopyFile.length(),
                        isImage = src.type == MessageType.IMAGE,
                        isVoiceNote = src.type == MessageType.VOICE,
                        isSticker = src.type == MessageType.STICKER,
                        audioDurationMs = src.durationMs,
                        stickerLabel = src.stickerLabel,
                        forwardedFromName = forwardedFrom,
                        createdAt = now,
                    )
                }
                if (pid != null) {
                    payloadToIncomingMedia[pid] = IncomingMediaMeta(
                        messageId = msgId,
                        conversationId = targetConversationId,
                        encrypted = false,
                        conversationType = targetConv.type,
                        senderPeerUuid = profile.peerUuid,
                        senderPublicKeyBase64 = myPub,
                        fileName = fileName,
                    )
                }
            } else {
                val encrypted = aesKey?.let {
                    crypto.encryptText(it, src.body, aad = nearbyAadFor(targetConv, profile.peerUuid, msgId))
                }
                val pkt = P2pPacket(
                    packetType = PacketType.CHAT_TEXT,
                    messageId = msgId,
                    senderPeerUuid = profile.peerUuid,
                    senderUserNumber = profile.userNumber.ifBlank { null },
                    senderNickname = profile.nickname.ifBlank { "NearChat User" },
                    senderAvatarColorIndex = profile.avatarColorIndex,
                    senderBorderId = BorderIds.sanitize(profile.avatarBorderId),
                    senderAvatarBase64 = compactAvatar,
                    senderPublicKeyBase64 = myPub,
                    senderBadges = profile.earnedBadgeIds.toList(),
                    conversationType = targetConv.type,
                    roomCode = targetConv.roomCode,
                    roomTitle = if (targetConv.type == ConversationType.GROUP_ROOM) targetConv.title else null,
                    body = encrypted?.ciphertextBase64 ?: src.body,
                    ivBase64 = encrypted?.ivBase64,
                    encrypted = encrypted != null,
                    ttlSeconds = ttl,
                    isSticker = src.type == MessageType.STICKER,
                    forwardedFromName = forwardedFrom,
                    createdAt = now,
                )
                val sent = mesh.sendPacketBytes(targets, pkt) ||
                    mesh.sendPacketBytes(targets, pkt.copy(senderAvatarBase64 = null))
                if (!sent) dao.updateTransferState(msgId, 0f, MessageStatus.SENDING)
            }
        }
        Result.success(targetConv.title)
    }

    suspend fun updateEphemeralSetting(conversationId: String, ttlSeconds: Int) = withContext(Dispatchers.IO) {
        val conversation = dao.getConversation(conversationId) ?: return@withContext
        dao.updateEphemeralTtl(conversationId, ttlSeconds)
        val profile = profileStore.profileFlow.first()

        if (conversation.transportMode == TransportMode.INTERNET) {
            val myUid = relay.currentUserUid() ?: return@withContext
            val relayDoc = relayConversationsById[conversationId]
            val memberUids = relayDoc?.memberUids ?: listOfNotNull(myUid, conversation.peerUuid).distinct()
            val aesKey = resolveInternetAesKey(conversation, relayDoc, myUid)
            relay.updateEphemeralSetting(conversationId, ttlSeconds, profile, memberUids, aesKey)
            return@withContext
        }

        val now = System.currentTimeMillis()
        val label = if (ttlSeconds == EphemeralPreset.OFF) {
            "Disappearing messages turned off."
        } else {
            "Disappearing messages set to ${EphemeralPreset.label(ttlSeconds)}."
        }
        dao.upsertMessage(
            MessageEntity(
                messageId = UUID.randomUUID().toString(),
                conversationId = conversationId,
                senderPeerUuid = profile.peerUuid,
                senderName = "System",
                isFromMe = false,
                type = MessageType.SYSTEM,
                body = label,
                createdAt = now,
            )
        )
        val targets = resolveTargetEndpoints(conversation)
        if (targets.isNotEmpty()) {
            val packet = P2pPacket(
                packetType = PacketType.EPHEMERAL_SETTING,
                messageId = UUID.randomUUID().toString(),
                senderPeerUuid = profile.peerUuid,
                senderNickname = profile.nickname.ifBlank { "NearChat User" },
                conversationType = conversation.type,
                roomCode = conversation.roomCode,
                roomTitle = if (conversation.type == ConversationType.GROUP_ROOM) conversation.title else null,
                body = label,
                ttlSeconds = ttlSeconds,
                createdAt = now,
            )
            recordSeenMessage(packet.messageId)
            mesh.sendPacketBytes(targets, packet)
        }
    }

    suspend fun deleteConversation(conversationId: String) = withContext(Dispatchers.IO) {
        val messages = dao.observeMessages(conversationId).first()
        messages.forEach { deleteAttachmentFile(it.attachmentLocalPath) }
        dao.deleteMessagesForConversation(conversationId)
        dao.deleteConversation(conversationId)
    }

    suspend fun clearAllHistory() = withContext(Dispatchers.IO) {
        dao.deleteAllMessages()
        dao.deleteAllConversations()
        dao.deleteAllPeers()
        dao.deleteAllStories()
        File(context.filesDir, "chat_media").deleteRecursively()
    }

    suspend fun clearAllDataForUnlinkedLogout() = withContext(Dispatchers.IO) {
        stopInternetRelayListeners()
        clearAllHistory()
        profileStore.clearAllLocalData()
    }

    suspend fun updateAnimatedBannerStyle(styleId: String) = withContext(Dispatchers.IO) {
        profileStore.updateAnimatedBannerStyle(styleId)
        if (relay.isSignedIn()) {
            relay.publishSignedInIdentity(profileStore.profileFlow.first())
        }
    }

    suspend fun getPeer(peerUuid: String): PeerEntity? = withContext(Dispatchers.IO) {
        dao.getPeer(peerUuid)
    }

    suspend fun shareStory(
        text: String,
        mediaType: String = StoryMediaType.TEXT_GRADIENT,
        gradientIndex: Int = 0,
        photoUri: Uri? = null,
        fontStyle: String = StoryFontStyle.CLEAN,
        textAlign: String = StoryTextAlign.CENTER,
    ) = withContext(Dispatchers.IO) {
        val profile = profileStore.profileFlow.first()
        val now = System.currentTimeMillis()
        val expiresAt = now + 86_400_000L
        val uid = relay.currentUserUid() ?: profile.peerUuid.ifBlank { "local_user" }
        val photoBase64 = if (photoUri != null) encodeStoryPhotoBase64(photoUri) else null
        val effectiveMediaType = if (photoBase64 != null) StoryMediaType.PHOTO else mediaType
        val storyId = "st_${now}_${UUID.randomUUID().toString().take(6)}"
        val badges = profile.earnedBadgeIds.toList()
        val authorName = profile.nickname.ifBlank { "NearChat User" }.take(40)
        val borderId = BorderIds.sanitize(profile.avatarBorderId)
        val cleanFont = fontStyle.takeIf { it in StoryFontStyle.all } ?: StoryFontStyle.CLEAN
        val cleanAlign = textAlign.takeIf { it in StoryTextAlign.all } ?: StoryTextAlign.CENTER
        val initialTimestamps = mapOf(uid to now)

        val entity = StoryEntity(
            id = storyId,
            authorUid = uid,
            authorName = authorName,
            authorAvatarColorIndex = profile.avatarColorIndex,
            authorBorderId = borderId,
            authorBadgesCsv = badges.joinToString(","),
            text = text.trim().take(300),
            mediaType = effectiveMediaType,
            gradientIndex = gradientIndex.coerceIn(0, 7),
            fontStyle = cleanFont,
            textAlign = cleanAlign,
            mediaBase64 = photoBase64,
            viewersCsv = uid,
            viewerTimestampsJson = json.encodeToString(initialTimestamps),
            createdAt = now,
            expiresAt = expiresAt,
        )
        dao.upsertStory(entity)

        val storyDoc = StoryItem(
            id = storyId,
            authorUid = uid,
            authorName = authorName,
            authorAvatarColorIndex = profile.avatarColorIndex,
            authorBorderId = borderId,
            authorBadges = badges,
            text = text.trim().take(300),
            mediaType = effectiveMediaType,
            gradientIndex = gradientIndex.coerceIn(0, 7),
            fontStyle = cleanFont,
            textAlign = cleanAlign,
            mediaBase64 = photoBase64,
            viewersList = listOf(uid),
            viewerTimestamps = initialTimestamps,
            createdAtLong = now,
            expiresAtLong = expiresAt,
        )
        if (relay.isSignedIn()) {
            relay.publishStory(storyDoc)
        }
        val endpoints = mesh.connectedSessions.value.keys.toList()
        if (endpoints.isNotEmpty()) {
            mesh.sendPacketBytes(
                endpoints,
                P2pPacket(
                    packetType = PacketType.STORY_SHARE,
                    messageId = storyId,
                    senderPeerUuid = uid,
                    senderNickname = authorName,
                    senderAvatarColorIndex = profile.avatarColorIndex,
                    senderBorderId = borderId,
                    senderBadges = badges,
                    body = text.trim().take(300),
                    storyMediaType = effectiveMediaType,
                    storyGradientIndex = gradientIndex.coerceIn(0, 7),
                    storyMediaBase64 = photoBase64,
                    storyExpiresAt = expiresAt,
                    createdAt = now,
                )
            )
        }
        recordQuest(storiesShared = 1)
    }

    suspend fun markStoryViewed(story: StoryItem) = withContext(Dispatchers.IO) {
        val profile = profileStore.profileFlow.first()
        val myId = relay.currentUserUid() ?: profile.peerUuid.ifBlank { "local_user" }
        val now = System.currentTimeMillis()
        val updatedViewers = (story.viewersList + myId).distinct().take(50)
        val updatedTimestamps = story.viewerTimestamps.toMutableMap().apply {
            putIfAbsent(myId, now)
        }
        dao.upsertStory(
            StoryEntity(
                id = story.id,
                authorUid = story.authorUid,
                authorName = story.authorName,
                authorAvatarColorIndex = story.authorAvatarColorIndex,
                authorBorderId = story.authorBorderId,
                authorBadgesCsv = story.authorBadges.joinToString(","),
                text = story.text,
                mediaType = story.mediaType,
                gradientIndex = story.gradientIndex,
                fontStyle = story.fontStyle,
                textAlign = story.textAlign,
                mediaBase64 = story.mediaBase64,
                viewersCsv = updatedViewers.joinToString(","),
                reactionsJson = json.encodeToString(story.reactions),
                viewerTimestampsJson = json.encodeToString(updatedTimestamps),
                createdAt = story.createdAtLong,
                expiresAt = story.expiresAtLong,
            )
        )
        if (relay.isSignedIn()) {
            relay.markStoryViewed(story.id)
        }
    }

    suspend fun reactToStory(story: StoryItem, emoji: String) = withContext(Dispatchers.IO) {
        val profile = profileStore.profileFlow.first()
        val myId = relay.currentUserUid() ?: profile.peerUuid.ifBlank { "local_user" }
        val cleanEmoji = emoji.trim().take(8)
        val updatedReactions = story.reactions.toMutableMap().apply {
            put(myId, cleanEmoji)
        }
        val existing = dao.getStoryById(story.id)
        if (existing != null) {
            dao.upsertStory(existing.copy(reactionsJson = json.encodeToString(updatedReactions)))
        }
        if (relay.isSignedIn()) {
            relay.reactToStory(story.id, cleanEmoji)
        }
    }

    suspend fun deleteStory(story: StoryItem) = withContext(Dispatchers.IO) {
        dao.deleteStoryById(story.id)
        if (relay.isSignedIn()) {
            relay.deleteStory(story.id)
        }
    }

    suspend fun updateGroupMetadata(
        conversationId: String,
        description: String,
        memberRoles: Map<String, String>,
        blockedUids: List<String>,
    ) = withContext(Dispatchers.IO) {
        val cleanDesc = description.trim().take(240)
        val rolesJson = json.encodeToString(memberRoles)
        val blockedJson = json.encodeToString(blockedUids.distinct().take(25))
        dao.updateGroupMetadata(conversationId, cleanDesc, rolesJson, blockedJson)
        val conv = dao.getConversation(conversationId) ?: return@withContext
        if (conv.transportMode == TransportMode.INTERNET) {
            relay.updateGroupMetadata(conversationId, cleanDesc, memberRoles, blockedUids)
        } else {
            val targets = resolveTargetEndpoints(conv)
            if (targets.isNotEmpty()) {
                val profile = profileStore.profileFlow.first()
                mesh.sendPacketBytes(
                    targets,
                    P2pPacket(
                        packetType = PacketType.GROUP_META_UPDATE,
                        messageId = UUID.randomUUID().toString(),
                        senderPeerUuid = profile.peerUuid,
                        senderNickname = profile.nickname.ifBlank { "NearChat User" },
                        conversationType = ConversationType.GROUP_ROOM,
                        roomCode = conv.roomCode,
                        roomTitle = conv.title,
                        groupDescription = cleanDesc,
                        memberRolesJson = rolesJson,
                        blockedPeerIdsJson = blockedJson,
                    )
                )
            }
        }
    }

    suspend fun updateGroupAppearance(
        conversationId: String,
        avatarBitmap: Bitmap? = null,
        clearAvatar: Boolean = false,
        bannerBitmap: Bitmap? = null,
        clearBanner: Boolean = false,
    ) = withContext(Dispatchers.IO) {
        val conv = dao.getConversation(conversationId) ?: return@withContext
        val nextAvatar = when {
            clearAvatar -> null
            avatarBitmap != null -> encodeCompactGroupImage(avatarBitmap, 160, 160, 18_000)
            else -> conv.avatarThumbnailBase64
        }
        val nextBanner = when {
            clearBanner -> null
            bannerBitmap != null -> encodeCompactGroupImage(bannerBitmap, 360, 202, 32_000)
            else -> conv.bannerThumbnailBase64
        }
        dao.updateGroupAppearance(
            conversationId = conversationId,
            avatarThumbnailBase64 = nextAvatar,
            bannerThumbnailBase64 = nextBanner,
        )
        if (conv.transportMode == TransportMode.INTERNET) {
            relay.updateGroupAppearance(
                conversationId = conversationId,
                avatarThumbnailBase64 = nextAvatar,
                bannerThumbnailBase64 = nextBanner,
            )
        } else {
            val targets = resolveTargetEndpoints(conv)
            if (targets.isNotEmpty()) {
                val profile = profileStore.profileFlow.first()
                mesh.sendPacketBytes(
                    targets,
                    P2pPacket(
                        packetType = PacketType.GROUP_META_UPDATE,
                        messageId = UUID.randomUUID().toString(),
                        senderPeerUuid = profile.peerUuid,
                        senderNickname = profile.nickname.ifBlank { "NearChat User" },
                        conversationType = ConversationType.GROUP_ROOM,
                        roomCode = conv.roomCode,
                        roomTitle = conv.title,
                        groupDescription = conv.groupDescription,
                        memberRolesJson = conv.memberRolesJson,
                        blockedPeerIdsJson = conv.blockedPeerIdsJson,
                        groupAvatarBase64 = nextAvatar,
                        groupBannerBase64 = nextBanner,
                        clearGroupAvatar = clearAvatar,
                        clearGroupBanner = clearBanner,
                    )
                )
            }
        }
    }

    private fun encodeCompactGroupImage(
        bitmap: Bitmap,
        targetW: Int,
        targetH: Int,
        maxBytes: Int,
    ): String {
        val scaled = Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
        val baos = ByteArrayOutputStream()
        var quality = 78
        scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
        while (baos.size() > maxBytes && quality > 35) {
            baos.reset()
            quality -= 10
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
        }
        if (scaled !== bitmap) scaled.recycle()
        return Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
    }

    suspend fun submitReport(
        targetUid: String,
        targetName: String,
        reason: String,
        messageSnippet: String? = null,
    ) = withContext(Dispatchers.IO) {
        val profile = profileStore.profileFlow.first()
        val myUid = relay.currentUserUid() ?: profile.peerUuid.ifBlank { "anonymous" }
        val myName = profile.nickname.ifBlank { profile.userNumber.ifBlank { "User" } }
        if (relay.isSignedIn()) {
            relay.submitReport(myName, targetUid, targetName, reason, messageSnippet)
                .onSuccess { doc ->
                    _localReports.value = listOf(doc) + _localReports.value
                    _relayStatusMessage.value = "Report against $targetName submitted."
                }
                .onFailure {
                    val localDoc = UserReportDoc(
                        id = "rep_${System.currentTimeMillis()}",
                        reporterUid = myUid,
                        reporterName = myName,
                        targetUid = targetUid,
                        targetName = targetName,
                        reason = reason.trim().take(400),
                        messageSnippet = messageSnippet,
                        timestampLong = System.currentTimeMillis(),
                    )
                    _localReports.value = listOf(localDoc) + _localReports.value
                    _relayStatusMessage.value = "Report logged locally."
                }
        } else {
            val localDoc = UserReportDoc(
                id = "rep_${System.currentTimeMillis()}",
                reporterUid = myUid,
                reporterName = myName,
                targetUid = targetUid,
                targetName = targetName,
                reason = reason.trim().take(400),
                messageSnippet = messageSnippet,
                timestampLong = System.currentTimeMillis(),
            )
            _localReports.value = listOf(localDoc) + _localReports.value
            _relayStatusMessage.value = "Report against $targetName submitted."
        }
    }

    suspend fun grantBorderToUser(userNumber: String, borderId: String) = withContext(Dispatchers.IO) {
        val cleanNum = userNumber.trim().removePrefix("#")
        val cleanBorder = BorderIds.sanitize(borderId)
        val profile = profileStore.profileFlow.first()
        if (cleanNum == profile.userNumber) {
            profileStore.grantBorderLocally(cleanBorder)
            profileStore.selectAvatarBorder(cleanBorder)
            broadcastUpdatedProfile()
        }
        if (relay.isSignedIn()) {
            relay.grantPrivilegeByNumber(cleanNum, "BORDER", cleanBorder)
                .onSuccess { _relayStatusMessage.value = "Border '$cleanBorder' granted to #$cleanNum" }
                .onFailure { _relayStatusMessage.value = it.localizedMessage ?: "Failed to grant border." }
        } else {
            _relayStatusMessage.value = "Border '$cleanBorder' granted to #$cleanNum"
        }
    }

    suspend fun grantBadgeToUser(userNumber: String, badgeId: String) = withContext(Dispatchers.IO) {
        val cleanNum = userNumber.trim().removePrefix("#")
        val cleanBadge = badgeId.trim()
        val profile = profileStore.profileFlow.first()
        if (cleanNum == profile.userNumber) {
            profileStore.grantBadgeLocally(cleanBadge)
            broadcastUpdatedProfile()
        }
        if (relay.isSignedIn()) {
            relay.grantPrivilegeByNumber(cleanNum, "BADGE", cleanBadge)
                .onSuccess { _relayStatusMessage.value = "Badge '$cleanBadge' granted to #$cleanNum" }
                .onFailure { _relayStatusMessage.value = it.localizedMessage ?: "Failed to grant badge." }
        } else {
            _relayStatusMessage.value = "Badge '$cleanBadge' granted to #$cleanNum"
        }
    }

    // --- Real Voice & Video Calls ---

    suspend fun startCall(conversationId: String, callType: String) = withContext(Dispatchers.IO) {
        if (_activeCallState.value != null) return@withContext
        val conv = dao.getConversation(conversationId) ?: return@withContext
        val profile = profileStore.profileFlow.first()
        val isVideo = callType == "VIDEO"
        val callId = "call_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val peerId = conv.peerUuid ?: conv.roomCode ?: conversationId
        val peerAvatar = conv.avatarThumbnailBase64 ?: dao.getPeer(peerId)?.avatarThumbnailBase64

        val myUid = relay.currentUserUid()
        if (conv.transportMode == TransportMode.INTERNET) {
            if (_banReason.value != null) {
                emitSystemNotice(message = "Account suspended: ${_banReason.value}", tone = SystemNoticeTone.ALERT)
                return@withContext
            }
            if (myUid == null || conv.peerUuid == null) {
                emitSystemNotice(
                    message = "Sign in with Google to place online calls.",
                    tone = SystemNoticeTone.ALERT,
                    action = SystemNoticeAction.LINK_ACCOUNT,
                )
                return@withContext
            }
            _activeCallState.value = ActiveCallState(
                callId = callId,
                conversationId = conversationId,
                peerUuid = peerId,
                peerName = conv.title,
                peerBorderId = BorderIds.sanitize(conv.avatarBorderId),
                peerColorIndex = conv.avatarColorIndex,
                peerAvatarBase64 = peerAvatar,
                callType = callType,
                status = CallSessionStatus.RINGING_OUTGOING,
                transportMode = conv.transportMode,
                isMuted = false,
                isSpeakerOn = isVideo,
                isCameraEnabled = isVideo,
                useFrontCamera = true,
            )
            val now = System.currentTimeMillis()
            val memberUids = listOf(myUid, conv.peerUuid).distinct()
            val createRes = relay.createCallSession(
                CallSessionDoc(
                    callId = callId,
                    callerUid = myUid,
                    calleeUid = conv.peerUuid,
                    memberUids = memberUids,
                    callerName = profile.nickname.ifBlank { "NearChat User" },
                    callerBorderId = BorderIds.sanitize(profile.avatarBorderId),
                    callerAvatarColorIndex = profile.avatarColorIndex,
                    callerAvatarThumbnailBase64 = profile.avatarThumbnailBase64?.takeIf { it.length <= 25_000 },
                    callType = callType,
                    status = "RINGING",
                    createdAtLong = now,
                    updatedAtLong = now,
                )
            )
            if (createRes.isFailure) {
                _activeCallState.value = null
                emitSystemNotice(
                    message = createRes.exceptionOrNull()?.localizedMessage ?: "Could not start call.",
                    tone = SystemNoticeTone.ALERT,
                )
                return@withContext
            }
            attachInternetCallListeners(callId, myUid, isVideo)
            scheduleOutgoingCallTimeout(callId)
        } else {
            val targets = resolveTargetEndpoints(conv)
            if (targets.isEmpty()) {
                emitSystemNotice(
                    message = "Peer is currently offline. Connect on Nearby first.",
                    tone = SystemNoticeTone.ALERT,
                    action = SystemNoticeAction.OPEN_NEARBY,
                )
                return@withContext
            }
            val compactAvatar = recompressBase64ForP2p(profile.avatarThumbnailBase64, maxDim = 96, maxRawBytes = 4_000)
            _activeCallState.value = ActiveCallState(
                callId = callId,
                conversationId = conversationId,
                peerUuid = peerId,
                peerName = conv.title,
                peerBorderId = BorderIds.sanitize(conv.avatarBorderId),
                peerColorIndex = conv.avatarColorIndex,
                peerAvatarBase64 = peerAvatar,
                callType = callType,
                status = CallSessionStatus.RINGING_OUTGOING,
                transportMode = conv.transportMode,
                isMuted = false,
                isSpeakerOn = isVideo,
                isCameraEnabled = isVideo,
                useFrontCamera = true,
            )
            val invitePacket = P2pPacket(
                packetType = PacketType.CALL_INVITE,
                messageId = callId,
                senderPeerUuid = profile.peerUuid,
                senderNickname = profile.nickname.ifBlank { "NearChat User" },
                senderAvatarColorIndex = profile.avatarColorIndex,
                senderBorderId = BorderIds.sanitize(profile.avatarBorderId),
                senderAvatarBase64 = compactAvatar,
                conversationType = conv.type,
                roomCode = conv.roomCode,
                callId = callId,
                callType = callType,
            )
            val sent = mesh.sendPacketBytes(targets, invitePacket) ||
                mesh.sendPacketBytes(targets, invitePacket.copy(senderAvatarBase64 = null))
            if (!sent) {
                _activeCallState.value = null
                emitSystemNotice(message = "Could not send call invite.", tone = SystemNoticeTone.ALERT)
                return@withContext
            }
            scheduleOutgoingCallTimeout(callId)
        }
    }

    private fun scheduleOutgoingCallTimeout(callId: String) {
        outgoingCallTimeoutJob?.cancel()
        outgoingCallTimeoutJob = scope.launch {
            delay(45_000L)
            val cur = _activeCallState.value
            if (cur != null && cur.callId == callId && cur.status == CallSessionStatus.RINGING_OUTGOING) {
                _relayStatusMessage.value = "No answer."
                declineOrEndCall()
            }
        }
    }

    suspend fun acceptIncomingCall() = withContext(Dispatchers.IO) {
        val current = _activeCallState.value ?: return@withContext
        outgoingCallTimeoutJob?.cancel()
        outgoingCallTimeoutJob = null
        val isVideo = current.callType == "VIDEO"
        _activeCallState.value = current.copy(
            status = CallSessionStatus.CONNECTED,
            connectedAtMs = System.currentTimeMillis(),
            isCameraEnabled = isVideo,
        )
        val myUid = relay.currentUserUid()
        if (current.transportMode == TransportMode.INTERNET && myUid != null) {
            relay.updateCallStatus(current.callId, "ACTIVE")
            attachInternetCallListeners(current.callId, myUid, isVideo)
        } else {
            val profile = profileStore.profileFlow.first()
            val targets = resolveCallEndpoints(current)
            if (targets.isNotEmpty()) {
                mesh.sendPacketBytes(
                    targets,
                    P2pPacket(
                        packetType = PacketType.CALL_ANSWER,
                        messageId = UUID.randomUUID().toString(),
                        senderPeerUuid = profile.peerUuid,
                        senderNickname = profile.nickname.ifBlank { "NearChat User" },
                        callId = current.callId,
                        callType = current.callType,
                    )
                )
            }
        }
        startCallMediaStreaming(isVideo)
    }

    suspend fun declineOrEndCall() = withContext(Dispatchers.IO) {
        val current = _activeCallState.value ?: return@withContext
        val wasConnected = current.status == CallSessionStatus.CONNECTED
        outgoingCallTimeoutJob?.cancel()
        outgoingCallTimeoutJob = null
        callMediaEngine.stopAudioStream()
        activeCallSessionJob?.cancel()
        activeCallSessionJob = null
        activeCallSignalsJob?.cancel()
        activeCallSignalsJob = null
        seenCallSignalIds.clear()

        if (current.transportMode == TransportMode.INTERNET && relay.isSignedIn()) {
            val nextStatus = if (current.status == CallSessionStatus.RINGING_INCOMING) "DECLINED" else "ENDED"
            relay.updateCallStatus(current.callId, nextStatus)
        } else {
            val profile = profileStore.profileFlow.first()
            val targets = resolveCallEndpoints(current)
            if (targets.isNotEmpty()) {
                mesh.sendPacketBytes(
                    targets,
                    P2pPacket(
                        packetType = PacketType.CALL_END,
                        messageId = UUID.randomUUID().toString(),
                        senderPeerUuid = profile.peerUuid,
                        senderNickname = profile.nickname.ifBlank { "NearChat User" },
                        callId = current.callId,
                    )
                )
            }
        }
        _activeCallState.value = null
        if (wasConnected) {
            recordQuest(voiceCallsCompleted = 1)
        }
    }

    fun toggleCallMute() {
        val cur = _activeCallState.value ?: return
        val next = !cur.isMuted
        callMediaEngine.setMuted(next)
        _activeCallState.value = cur.copy(isMuted = next)
    }

    fun toggleCallSpeaker() {
        val cur = _activeCallState.value ?: return
        val next = !cur.isSpeakerOn
        callMediaEngine.setSpeakerphone(next)
        _activeCallState.value = cur.copy(isSpeakerOn = next)
    }

    fun toggleCallCamera() {
        val cur = _activeCallState.value ?: return
        _activeCallState.value = cur.copy(isCameraEnabled = !cur.isCameraEnabled)
    }

    fun flipCallCamera() {
        val cur = _activeCallState.value ?: return
        _activeCallState.value = cur.copy(useFrontCamera = !cur.useFrontCamera)
    }

    fun sendLocalVideoFrame(base64Frame: String) {
        val cur = _activeCallState.value ?: return
        if (cur.status != CallSessionStatus.CONNECTED || !cur.isCameraEnabled) return
        val now = System.currentTimeMillis()
        if (now - lastVideoFrameSentAtMs < 240L) return
        lastVideoFrameSentAtMs = now
        scope.launch {
            sendCallMediaSignal(cur, "VIDEO_FRAME", base64Frame)
        }
    }

    fun onCallPermissionsGranted() {
        val cur = _activeCallState.value ?: return
        if (cur.status == CallSessionStatus.CONNECTED) {
            startCallMediaStreaming(cur.callType == "VIDEO")
        }
    }

    private fun startCallMediaStreaming(isVideo: Boolean) {
        val initial = _activeCallState.value
        val useSpeaker = initial?.isSpeakerOn ?: isVideo
        val startMuted = initial?.isMuted ?: false
        callMediaEngine.startAudioStream(speakerByDefault = useSpeaker) { audioChunkB64 ->
            val cur = _activeCallState.value ?: return@startAudioStream
            if (cur.status == CallSessionStatus.CONNECTED) {
                scope.launch { sendCallMediaSignal(cur, "AUDIO", audioChunkB64) }
            }
        }
        callMediaEngine.setMuted(startMuted)
        callMediaEngine.setSpeakerphone(useSpeaker)
    }

    private suspend fun sendCallMediaSignal(call: ActiveCallState, signalType: String, payloadBase64: String) {
        val myUid = relay.currentUserUid()
        if (call.transportMode == TransportMode.INTERNET && myUid != null) {
            val memberUids = listOf(myUid, call.peerUuid).distinct()
            relay.sendCallSignal(call.callId, memberUids, signalType, payloadBase64)
        } else {
            val profile = profileStore.profileFlow.first()
            val targets = resolveCallEndpoints(call)
            if (targets.isNotEmpty()) {
                mesh.sendPacketBytes(
                    targets,
                    P2pPacket(
                        packetType = PacketType.CALL_MEDIA_FRAME,
                        messageId = UUID.randomUUID().toString(),
                        senderPeerUuid = profile.peerUuid,
                        senderNickname = profile.nickname.ifBlank { "NearChat User" },
                        callId = call.callId,
                        callSignalType = signalType,
                        body = payloadBase64,
                    )
                )
            }
        }
    }

    private fun attachInternetCallListeners(callId: String, myUid: String, isVideo: Boolean) {
        activeCallSessionJob?.cancel()
        activeCallSignalsJob?.cancel()
        activeCallSessionJob = scope.launch {
            relay.observeCallSession(callId).collect { doc ->
                if (doc == null) return@collect
                val cur = _activeCallState.value ?: return@collect
                if (cur.callId != callId) return@collect
                when (doc.status) {
                    "ACTIVE" -> {
                        if (cur.status != CallSessionStatus.CONNECTED) {
                            outgoingCallTimeoutJob?.cancel()
                            outgoingCallTimeoutJob = null
                            _activeCallState.value = cur.copy(
                                status = CallSessionStatus.CONNECTED,
                                connectedAtMs = System.currentTimeMillis(),
                            )
                            startCallMediaStreaming(isVideo)
                        }
                    }
                    "ENDED", "DECLINED" -> {
                        outgoingCallTimeoutJob?.cancel()
                        outgoingCallTimeoutJob = null
                        callMediaEngine.stopAudioStream()
                        activeCallSessionJob?.cancel()
                        activeCallSignalsJob?.cancel()
                        _activeCallState.value = null
                    }
                }
            }
        }
        activeCallSignalsJob = scope.launch {
            relay.observeCallSignals(myUid, callId).collect { signals ->
                signals.forEach { sig ->
                    if (sig.senderUid != myUid && seenCallSignalIds.add(sig.id)) {
                        when (sig.signalType) {
                            "AUDIO" -> callMediaEngine.playRemoteAudioChunk(sig.payloadBase64)
                            "VIDEO_FRAME" -> {
                                val cur = _activeCallState.value
                                if (cur != null && cur.callId == callId) {
                                    _activeCallState.value = cur.copy(remoteVideoFrameBase64 = sig.payloadBase64)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun resolveCallEndpoints(call: ActiveCallState): List<String> {
        return mesh.connectedSessions.value.values
            .filter { it.peerUuid == call.peerUuid }
            .map { it.endpointId }
            .ifEmpty { mesh.connectedSessions.value.keys.toList() }
    }

    private fun encodeStoryPhotoBase64(uri: Uri): String? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / sample > 900 || bounds.outHeight / sample > 900) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        } ?: return null
        val baos = ByteArrayOutputStream()
        var quality = 76
        bmp.compress(Bitmap.CompressFormat.JPEG, quality, baos)
        while (baos.size() > 420_000 && quality > 30) {
            baos.reset()
            quality -= 10
            bmp.compress(Bitmap.CompressFormat.JPEG, quality, baos)
        }
        bmp.recycle()
        Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
    }.getOrNull()

    suspend fun broadcastUpdatedProfile() = withContext(Dispatchers.IO) {
        val profile = profileStore.profileFlow.first()
        val endpoints = mesh.connectedSessions.value.keys.toList()
        endpoints.forEach { sendHandshake(it) }
        if (relay.isSignedIn()) {
            relay.publishSignedInIdentity(profile).onSuccess { (_, claimedNumber) ->
                if (claimedNumber != profile.userNumber) {
                    profileStore.updateUserNumber(claimedNumber)
                }
            }
        }
    }

    suspend fun onConversationClosed(conversationId: String) = withContext(Dispatchers.IO) {
        val conv = dao.getConversation(conversationId) ?: return@withContext
        if (conv.transportMode == TransportMode.INTERNET) {
            val toDelete = dao.getOnDisconnectMessages(conversationId)
            if (toDelete.isNotEmpty()) {
                toDelete.forEach { msg ->
                    deleteAttachmentFile(msg.attachmentLocalPath)
                    relay.deleteRelayMessage(conversationId, msg.messageId)
                }
                dao.deleteOnDisconnectMessages(conversationId)
                refreshConversationPreview(conversationId)
            }
        }
    }

    // --- Auth & Internet Relay Sync ---

    private fun observeAuthAndRelay() {
        scope.launch {
            Firebase.auth.authStateFlow().collect { user ->
                _currentUser.value = user
                stopInternetRelayListeners()
                if (user != null) {
                    profileStore.ensureUserNumber()
                    profileStore.ensureNearbyShortUid()
                    profileStore.grantDiamondVipIfEligible(user.email)
                    val remote = relay.fetchDirectoryUser(user.uid)
                    if (remote != null) {
                        profileStore.restoreRemoteProfile(
                            remoteNickname = remote.nickname,
                            remoteAvatarThumb = remote.avatarThumbnailBase64,
                            remoteBannerThumb = remote.bannerThumbnailBase64,
                            remoteBio = remote.bio,
                            remoteSocialLink = remote.socialLink,
                            remoteGender = remote.gender,
                            remoteBorderId = remote.avatarBorderId,
                            remoteColorIndex = remote.avatarColorIndex,
                            remoteUserNumber = remote.userNumber,
                            remoteBadges = remote.earnedBadgeIds.toSet(),
                            remoteAnimatedBannerStyle = remote.animatedBannerStyle,
                        )
                    }
                    val profile = profileStore.profileFlow.first()
                    relay.publishSignedInIdentity(profile).onSuccess { (_, claimedNumber) ->
                        if (claimedNumber != profile.userNumber) {
                            profileStore.updateUserNumber(claimedNumber)
                        }
                    }
                    startInternetRelayListeners(user.uid)
                }
            }
        }
    }

    private fun startInternetRelayListeners(uid: String) {
        conversationsListenerJob = scope.launch {
            relay.observeConversations(uid).collect { remoteConvs ->
                val activeIds = remoteConvs.map { it.id }.toSet()
                remoteConvs.forEach { doc ->
                    relayConversationsById[doc.id] = doc
                    syncRelayConversationToRoom(doc)
                    ensureMessageListenerForConversation(uid, doc.id)
                }
                val staleIds = messageListenerJobs.keys.filterNot { it in activeIds }
                staleIds.forEach { id ->
                    messageListenerJobs.remove(id)?.cancel()
                    relayConversationsById.remove(id)
                    oldestLoadedMessageTimestamp.remove(id)
                    hasMoreOlderMessagesById.remove(id)
                }
            }
        }
        storiesListenerJob = scope.launch {
            relay.observeStories().collect { remoteStories ->
                val entities = remoteStories.map { s ->
                    StoryEntity(
                        id = s.id,
                        authorUid = s.authorUid,
                        authorName = s.authorName,
                        authorAvatarColorIndex = s.authorAvatarColorIndex,
                        authorBorderId = BorderIds.sanitize(s.authorBorderId),
                        authorBadgesCsv = s.authorBadges.joinToString(","),
                        text = s.text,
                        mediaType = s.mediaType,
                        gradientIndex = s.gradientIndex,
                        fontStyle = s.fontStyle.ifBlank { StoryFontStyle.CLEAN },
                        textAlign = s.textAlign.ifBlank { StoryTextAlign.CENTER },
                        mediaBase64 = s.mediaBase64,
                        viewersCsv = s.viewersList.joinToString(","),
                        reactionsJson = json.encodeToString(s.reactions),
                        viewerTimestampsJson = json.encodeToString(s.viewerTimestamps),
                        createdAt = s.createdAtLong,
                        expiresAt = s.expiresAtLong,
                    )
                }
                dao.upsertStories(entities)
            }
        }
        incomingCallsJob = scope.launch {
            relay.observeIncomingCalls(uid).collect { calls ->
                val active = _activeCallState.value
                val ringing = calls.firstOrNull()
                if (ringing == null) {
                    if (active != null &&
                        active.transportMode == TransportMode.INTERNET &&
                        active.status == CallSessionStatus.RINGING_INCOMING
                    ) {
                        callMediaEngine.stopAudioStream()
                        _activeCallState.value = null
                    }
                    return@collect
                }
                if (active != null &&
                    active.transportMode == TransportMode.INTERNET &&
                    active.status == CallSessionStatus.RINGING_INCOMING &&
                    calls.none { it.callId == active.callId }
                ) {
                    callMediaEngine.stopAudioStream()
                    _activeCallState.value = null
                }
                if (_activeCallState.value == null) {
                    val convId = "inet_dm_${listOf(uid, ringing.callerUid).sorted().joinToString("_")}"
                    val callerAvatar = ringing.callerAvatarThumbnailBase64
                        ?: dao.getPeer(ringing.callerUid)?.avatarThumbnailBase64
                        ?: dao.getConversation(convId)?.avatarThumbnailBase64
                    _activeCallState.value = ActiveCallState(
                        callId = ringing.callId,
                        conversationId = convId,
                        peerUuid = ringing.callerUid,
                        peerName = ringing.callerName,
                        peerBorderId = BorderIds.sanitize(ringing.callerBorderId),
                        peerColorIndex = ringing.callerAvatarColorIndex,
                        peerAvatarBase64 = callerAvatar,
                        callType = ringing.callType,
                        status = CallSessionStatus.RINGING_INCOMING,
                        transportMode = TransportMode.INTERNET,
                        isSpeakerOn = ringing.callType == "VIDEO",
                        isCameraEnabled = ringing.callType == "VIDEO",
                    )
                }
            }
        }
        val email = Firebase.auth.currentUser?.email
        val isVip = AvatarBordersCatalog.isDiamondVipEmail(email)
        if (isVip) {
            reportsListenerJob = scope.launch {
                relay.observeReports().collect { docs ->
                    _remoteReports.value = docs
                }
            }
        }
        bannedUsersListenerJob = scope.launch {
            if (isVip) {
                relay.observeBannedUsers().collect { bans ->
                    _bannedUsers.value = bans
                    _activeBanDoc.value = null
                    _banReason.value = null
                }
            } else {
                val number = profileStore.ensureUserNumber()
                relay.observeSelfBanStatus(uid, email, number).collect { match ->
                    _bannedUsers.value = emptyList()
                    _activeBanDoc.value = match
                    if (match != null) {
                        _banReason.value = match.reason.ifBlank { "Suspended by administrator." }
                        _relayStatusMessage.value = "Account suspended: ${_banReason.value}"
                    } else {
                        _banReason.value = null
                    }
                }
            }
        }
        grantsListenerJob = scope.launch {
            val number = profileStore.ensureUserNumber()
            relay.observeGrantsForNumber(number).collect { grants ->
                var changed = false
                grants.forEach { grant ->
                    when (grant.grantType) {
                        "BORDER" -> {
                            profileStore.grantBorderLocally(grant.grantValue)
                            changed = true
                        }
                        "BADGE" -> {
                            profileStore.grantBadgeLocally(grant.grantValue)
                            changed = true
                        }
                    }
                }
                if (changed) {
                    relay.publishSignedInIdentity(profileStore.profileFlow.first())
                }
            }
        }
    }

    suspend fun banUser(
        targetId: String,
        reason: String,
        durationMs: Long = 0L,
        adminNotes: String = "",
        bannedUserNumber: String = "",
    ) = withContext(Dispatchers.IO) {
        val cleanTarget = targetId.trim()
        if (cleanTarget.isEmpty()) return@withContext
        val result = relay.banUser(
            targetId = cleanTarget,
            reason = reason.trim(),
            durationMs = durationMs,
            adminNotes = adminNotes.trim(),
            bannedUserNumber = bannedUserNumber.trim(),
        )
        if (result.isSuccess) {
            _relayStatusMessage.value = "Banned $cleanTarget"
        } else {
            _relayStatusMessage.value = result.exceptionOrNull()?.localizedMessage ?: "Failed to ban user."
        }
    }

    suspend fun searchDirectoryUsersForAdmin(query: String): Result<List<DirectoryUser>> =
        withContext(Dispatchers.IO) {
            relay.searchUsersByEmailOrNickname(query)
        }

    suspend fun isUserNumberBanned(userNumber: String): Boolean = withContext(Dispatchers.IO) {
        relay.isUserNumberBanned(userNumber)
    }

    suspend fun unbanUser(banId: String) = withContext(Dispatchers.IO) {
        val result = relay.unbanUser(banId)
        if (result.isSuccess) {
            _relayStatusMessage.value = "User unbanned"
        } else {
            _relayStatusMessage.value = result.exceptionOrNull()?.localizedMessage ?: "Failed to unban user."
        }
    }

    private fun stopInternetRelayListeners() {
        conversationsListenerJob?.cancel()
        conversationsListenerJob = null
        storiesListenerJob?.cancel()
        storiesListenerJob = null
        incomingCallsJob?.cancel()
        incomingCallsJob = null
        reportsListenerJob?.cancel()
        reportsListenerJob = null
        grantsListenerJob?.cancel()
        grantsListenerJob = null
        bannedUsersListenerJob?.cancel()
        bannedUsersListenerJob = null
        _bannedUsers.value = emptyList()
        _activeBanDoc.value = null
        _banReason.value = null
        messageListenerJobs.values.forEach { it.cancel() }
        messageListenerJobs.clear()
        relayConversationsById.clear()
        oldestLoadedMessageTimestamp.clear()
        hasMoreOlderMessagesById.clear()
    }

    private suspend fun syncRelayConversationToRoom(
        doc: RelayConversationDoc,
        explicitRoomKeyB64: String? = null,
        explicitPeerUserNumber: String? = null,
    ) {
        val myUid = relay.currentUserUid() ?: return
        val existing = dao.getConversation(doc.id)
        val isRoom = doc.type == ConversationType.GROUP_ROOM
        val peerUid = if (isRoom) null else doc.memberUids.firstOrNull { it != myUid }
        val peerDirUser = peerUid?.let { uid -> relay.fetchDirectoryUser(uid) }
        val peerNick = peerUid?.let { doc.memberNicknames[it] } ?: peerDirUser?.nickname
        val peerColor = peerUid?.let { doc.memberColors[it] }
            ?: peerDirUser?.avatarColorIndex
            ?: ((doc.title.hashCode().let { if (it < 0) -it else it }) % 8)
        val peerBorder = BorderIds.sanitize(
            peerUid?.let { doc.memberBorders[it] } ?: peerDirUser?.avatarBorderId
        )
        val peerAvatarThumb = peerDirUser?.avatarThumbnailBase64 ?: existing?.avatarThumbnailBase64
        val peerBannerThumb = peerDirUser?.bannerThumbnailBase64 ?: existing?.bannerThumbnailBase64
        val peerPub = peerUid?.let { doc.memberPublicKeys[it] } ?: peerDirUser?.publicKeyBase64
        val resolvedPeerNumber = explicitPeerUserNumber
            ?: peerDirUser?.userNumber?.ifBlank { null }
            ?: existing?.peerUserNumber
            ?: peerUid?.let { dao.getPeer(it)?.userNumber }

        if (peerDirUser != null) {
            dao.upsertPeer(
                PeerEntity(
                    peerUuid = peerDirUser.uid,
                    nickname = peerDirUser.nickname,
                    avatarEmoji = "",
                    avatarColorIndex = peerDirUser.avatarColorIndex,
                    avatarThumbnailBase64 = peerDirUser.avatarThumbnailBase64,
                    avatarBorderId = BorderIds.sanitize(peerDirUser.avatarBorderId),
                    bannerThumbnailBase64 = peerDirUser.bannerThumbnailBase64,
                    publicKeyBase64 = peerDirUser.publicKeyBase64,
                    firebaseUid = peerDirUser.uid,
                    userNumber = peerDirUser.userNumber.ifBlank { null },
                    bio = peerDirUser.bio,
                    socialLink = peerDirUser.socialLink,
                    gender = peerDirUser.gender,
                    badgesCsv = peerDirUser.earnedBadgeIds.joinToString(","),
                    animatedBannerStyle = AnimatedBannerIds.sanitize(peerDirUser.animatedBannerStyle),
                    lastSeenAt = System.currentTimeMillis(),
                )
            )
        }

        var resolvedRoomKeyB64 = explicitRoomKeyB64 ?: existing?.roomKeyBase64
        if (isRoom && resolvedRoomKeyB64 == null) {
            val wrappedForMe = doc.wrappedRoomKeys[myUid]
            if (!wrappedForMe.isNullOrBlank()) {
                val creatorPub = doc.memberPublicKeys[doc.creatorUid]
                    ?: doc.memberPublicKeys.entries.firstOrNull { it.key != myUid }?.value
                val peerIdForUnwrap = if (doc.creatorUid in doc.memberPublicKeys) doc.creatorUid else myUid
                if (!creatorPub.isNullOrBlank()) {
                    val unwrapped = crypto.unwrapRoomKeyFromPeer(wrappedForMe, creatorPub, myUid, peerIdForUnwrap)
                    if (unwrapped != null) {
                        resolvedRoomKeyB64 = crypto.roomKeyToBase64(unwrapped)
                    }
                }
            }
        }

        if (isRoom && resolvedRoomKeyB64 != null) {
            val needsWrap = doc.memberUids.any { !doc.wrappedRoomKeys.containsKey(it) && !doc.memberPublicKeys[it].isNullOrBlank() }
            if (needsWrap) {
                relay.fulfillPendingRoomKeys(doc, crypto.roomKeyFromBase64(resolvedRoomKeyB64))
            }
        }

        val resolvedTitle = if (isRoom) {
            doc.title.ifBlank { "Room ${doc.roomCode.orEmpty()}" }
        } else {
            peerNick?.takeIf { it.isNotBlank() } ?: doc.title.ifBlank { "Internet Chat" }
        }
        val remoteUpdatedMs = doc.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
        val preservedPreview = existing?.lastMessagePreview?.takeIf {
            it.isNotBlank() && it != "End-to-end encrypted chat"
        } ?: doc.lastMessagePreview
        val rolesJson = if (doc.memberRoles.isNotEmpty()) json.encodeToString(doc.memberRoles) else existing?.memberRolesJson.orEmpty()
        val blockedJson = if (doc.blockedUids.isNotEmpty()) json.encodeToString(doc.blockedUids) else existing?.blockedPeerIdsJson.orEmpty()
        val groupDesc = doc.groupDescription.ifBlank { existing?.groupDescription.orEmpty() }

        val resolvedAvatarThumb = if (isRoom) {
            doc.groupAvatarThumbnailBase64 ?: existing?.avatarThumbnailBase64
        } else {
            peerAvatarThumb
        }
        val resolvedBannerThumb = if (isRoom) {
            doc.groupBannerThumbnailBase64 ?: existing?.bannerThumbnailBase64
        } else {
            peerBannerThumb
        }

        val memberDirJson = if (isRoom) {
            val snapshots = doc.memberUids.distinct().map { uid ->
                var cachedPeer = dao.getPeer(uid)
                if (cachedPeer == null || cachedPeer.userNumber.isNullOrBlank()) {
                    val fetched = if (uid == myUid) null else relay.fetchDirectoryUser(uid)
                    if (fetched != null) {
                        val upserted = PeerEntity(
                            peerUuid = fetched.uid,
                            nickname = fetched.nickname,
                            avatarEmoji = "",
                            avatarColorIndex = fetched.avatarColorIndex,
                            avatarThumbnailBase64 = fetched.avatarThumbnailBase64,
                            avatarBorderId = BorderIds.sanitize(fetched.avatarBorderId),
                            bannerThumbnailBase64 = fetched.bannerThumbnailBase64,
                            publicKeyBase64 = fetched.publicKeyBase64,
                            firebaseUid = fetched.uid,
                            userNumber = fetched.userNumber.ifBlank { null },
                            bio = fetched.bio,
                            socialLink = fetched.socialLink,
                            gender = fetched.gender,
                            badgesCsv = fetched.earnedBadgeIds.joinToString(","),
                            animatedBannerStyle = AnimatedBannerIds.sanitize(fetched.animatedBannerStyle),
                            lastSeenAt = System.currentTimeMillis(),
                        )
                        dao.upsertPeer(upserted)
                        cachedPeer = upserted
                    }
                }
                val isSelf = uid == myUid
                val selfProfile = if (isSelf) profileStore.profileFlow.first() else null
                GroupMemberSnapshot(
                    id = uid,
                    name = doc.memberNicknames[uid]?.takeIf { it.isNotBlank() }
                        ?: cachedPeer?.nickname?.takeIf { it.isNotBlank() }
                        ?: selfProfile?.nickname?.takeIf { it.isNotBlank() }
                        ?: "Member ${uid.take(6)}",
                    userNumber = cachedPeer?.userNumber.orEmpty().ifBlank { selfProfile?.userNumber.orEmpty() },
                    colorIndex = doc.memberColors[uid] ?: cachedPeer?.avatarColorIndex ?: selfProfile?.avatarColorIndex ?: 0,
                    borderId = BorderIds.sanitize(doc.memberBorders[uid] ?: cachedPeer?.avatarBorderId ?: selfProfile?.avatarBorderId),
                    avatarThumbnailBase64 = cachedPeer?.avatarThumbnailBase64 ?: selfProfile?.avatarThumbnailBase64,
                    badges = cachedPeer?.badgesCsv
                        ?.split(",")
                        ?.map { it.trim() }
                        ?.filter { it.isNotBlank() }
                        .orEmpty()
                        .ifEmpty { selfProfile?.earnedBadgeIds?.toList().orEmpty() },
                )
            }
            if (snapshots.isNotEmpty()) json.encodeToString(snapshots) else existing?.memberDirectoryJson.orEmpty()
        } else {
            existing?.memberDirectoryJson.orEmpty()
        }

        val updatedConv = ConversationEntity(
            conversationId = doc.id,
            type = doc.type,
            transportMode = TransportMode.INTERNET,
            title = resolvedTitle,
            peerUuid = peerUid,
            peerUserNumber = resolvedPeerNumber,
            roomCode = doc.roomCode,
            avatarEmoji = "",
            avatarColorIndex = peerColor,
            avatarThumbnailBase64 = resolvedAvatarThumb,
            avatarBorderId = peerBorder,
            bannerThumbnailBase64 = resolvedBannerThumb,
            peerPublicKeyBase64 = peerPub ?: existing?.peerPublicKeyBase64,
            roomKeyBase64 = resolvedRoomKeyB64,
            ephemeralTtlSeconds = doc.ephemeralTtlSeconds,
            unreadCount = existing?.unreadCount ?: 0,
            lastMessagePreview = preservedPreview,
            lastMessageAt = maxOf(existing?.lastMessageAt ?: 0L, remoteUpdatedMs),
            groupDescription = groupDesc,
            memberRolesJson = rolesJson,
            blockedPeerIdsJson = blockedJson,
            memberDirectoryJson = memberDirJson,
        )
        dao.upsertConversation(updatedConv)
        flushPendingInternetMessagesForConversation(updatedConv, myUid)
    }

    private fun ensureMessageListenerForConversation(uid: String, conversationId: String) {
        if (messageListenerJobs.containsKey(conversationId)) return
        val listenerAttachedAtMs = System.currentTimeMillis()
        messageListenerJobs[conversationId] = scope.launch {
            relay.observeMessages(uid, conversationId).collect { remoteMsgs ->
                val conv = dao.getConversation(conversationId) ?: return@collect
                val relayDoc = relayConversationsById[conversationId]
                val aesKey = resolveInternetAesKey(conv, relayDoc, uid) ?: return@collect

                var latestLocalPreview: String? = null
                var latestTimestamp = conv.lastMessageAt
                var addedIncoming = false
                var newestIncomingSender = ""
                var newestIncomingPreview = ""
                val autoReadAckIds = mutableListOf<String>()
                val isCurrentlyViewing = isAppInForeground && activeConversationId == conversationId

                val firstTs = remoteMsgs.firstNotNullOfOrNull { it.createdAt }
                if (firstTs != null) {
                    val prevOldest = oldestLoadedMessageTimestamp[conversationId]
                    if (prevOldest == null || firstTs.toDate().before(prevOldest.toDate())) {
                        oldestLoadedMessageTimestamp[conversationId] = firstTs
                    }
                }
                if (!hasMoreOlderMessagesById.containsKey(conversationId)) {
                    hasMoreOlderMessagesById[conversationId] =
                        remoteMsgs.size >= InternetRelayRepository.MESSAGES_PAGE_SIZE.toInt()
                }

                remoteMsgs.forEach { doc ->
                    val isReadByOther = doc.readByUids.any { it != doc.senderUid }
                    val existingMsg = dao.getMessageById(doc.id)
                    val remoteReactionsJson = if (doc.reactions.isEmpty()) "" else json.encodeToString(doc.reactions)
                    if (existingMsg != null) {
                        if (remoteReactionsJson != existingMsg.reactionsJson) {
                            dao.updateMessageReactions(doc.id, remoteReactionsJson)
                        }
                        val remoteEdited = doc.editedAtLong
                        if (remoteEdited != null && remoteEdited > (existingMsg.editedAt ?: 0L)) {
                            val editedDecrypted = relay.decryptMessageContent(aesKey, conversationId, doc)
                            if (editedDecrypted != null) {
                                dao.updateMessageBodyAndEditedAt(doc.id, editedDecrypted.body, remoteEdited)
                            }
                        }
                        if (doc.senderUid == uid) {
                            if (isReadByOther && existingMsg.status != MessageStatus.READ) {
                                dao.updateMessageStatusAndReadAt(
                                    doc.id,
                                    MessageStatus.READ,
                                    existingMsg.readAt ?: System.currentTimeMillis(),
                                )
                            } else if (existingMsg.status != MessageStatus.DELIVERED && existingMsg.status != MessageStatus.READ) {
                                dao.updateTransferState(doc.id, 1f, MessageStatus.DELIVERED)
                            }
                        } else if (isCurrentlyViewing && existingMsg.readAt == null && doc.type != MessageType.SYSTEM) {
                            autoReadAckIds.add(doc.id)
                        }
                        return@forEach
                    }

                    val decrypted = relay.decryptMessageContent(aesKey, conversationId, doc)
                    val createdMs = doc.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                    val expiresAt = if (doc.ttlSeconds > 0) createdMs + doc.ttlSeconds * 1000L else null
                    if (expiresAt != null && expiresAt <= System.currentTimeMillis()) {
                        relay.deleteRelayMessage(conversationId, doc.id)
                        return@forEach
                    }

                    var localAttachmentPath: String? = null
                    if (doc.mediaCiphertextBase64 != null) {
                        val plainMedia = relay.decryptMessageMedia(aesKey, conversationId, doc)
                        if (plainMedia != null) {
                            localAttachmentPath = saveDecryptedBytesToChatMedia(
                                bytes = plainMedia,
                                preferredName = decrypted?.attachmentName ?: "media_${doc.id}",
                            )
                        }
                    }

                    val isMe = doc.senderUid == uid
                    val bodyText = decrypted?.body ?: "Unable to decrypt message"
                    val msgStatus = when {
                        isMe && isReadByOther -> MessageStatus.READ
                        else -> MessageStatus.DELIVERED
                    }
                    val readTimestamp = when {
                        isMe && isReadByOther -> System.currentTimeMillis()
                        !isMe && isCurrentlyViewing && doc.type != MessageType.SYSTEM -> System.currentTimeMillis()
                        else -> null
                    }

                    val entity = MessageEntity(
                        messageId = doc.id,
                        conversationId = conversationId,
                        senderPeerUuid = doc.senderUid,
                        senderName = doc.senderName,
                        senderAvatarEmoji = "",
                        senderAvatarColorIndex = doc.senderAvatarColorIndex,
                        senderBorderId = BorderIds.sanitize(doc.senderBorderId),
                        isFromMe = isMe,
                        type = doc.type,
                        body = bodyText,
                        attachmentLocalPath = localAttachmentPath,
                        attachmentName = decrypted?.attachmentName,
                        attachmentMimeType = decrypted?.attachmentMimeType,
                        attachmentSizeBytes = decrypted?.attachmentSizeBytes ?: 0L,
                        durationMs = decrypted?.durationMs ?: 0L,
                        stickerLabel = decrypted?.stickerLabel,
                        transferProgress = 1f,
                        status = msgStatus,
                        readAt = readTimestamp,
                        encrypted = decrypted != null,
                        ttlSeconds = doc.ttlSeconds,
                        expiresAt = expiresAt,
                        reactionsJson = remoteReactionsJson,
                        editedAt = doc.editedAtLong,
                        forwardedFromName = decrypted?.forwardedFromName,
                        createdAt = createdMs,
                    )
                    dao.upsertMessage(entity)
                    val previewForMsg = when (doc.type) {
                        MessageType.IMAGE -> "📷 Photo"
                        MessageType.FILE -> "📎 ${decrypted?.attachmentName ?: "Document"}"
                        MessageType.VOICE -> "🎤 Voice note"
                        MessageType.STICKER -> "✨ Sticker"
                        else -> bodyText
                    }
                    if (!isMe) {
                        addedIncoming = true
                        if (isCurrentlyViewing && doc.type != MessageType.SYSTEM) {
                            autoReadAckIds.add(doc.id)
                        }
                        if (createdMs >= listenerAttachedAtMs - 15_000L) {
                            newestIncomingSender = doc.senderName
                            newestIncomingPreview = previewForMsg
                        }
                    }
                    if (createdMs >= latestTimestamp) {
                        latestTimestamp = createdMs
                        latestLocalPreview = previewForMsg
                    }
                }

                if (autoReadAckIds.isNotEmpty()) {
                    dao.markIncomingMessagesAcked(autoReadAckIds, System.currentTimeMillis())
                    relay.markMessagesAsRead(conversationId, autoReadAckIds)
                }

                latestLocalPreview?.let { preview ->
                    dao.updateConversationPreview(
                        conversationId = conversationId,
                        preview = preview,
                        timestamp = latestTimestamp,
                        incrementUnread = addedIncoming && !isCurrentlyViewing,
                    )
                }

                if (addedIncoming && newestIncomingPreview.isNotBlank()) {
                    maybeNotifyNewMessage(
                        conversationId = conversationId,
                        conversationTitle = conv.title,
                        senderName = newestIncomingSender,
                        bodyPreview = newestIncomingPreview,
                        isRoom = conv.type == ConversationType.GROUP_ROOM,
                    )
                }
            }
        }
    }

    /**
     * Loads the next older page of messages for an Internet conversation and caches them in Room.
     * Returns true if more older pages may still be available.
     */
    suspend fun loadOlderInternetMessages(conversationId: String): Boolean = withContext(Dispatchers.IO) {
        val uid = relay.currentUserUid() ?: return@withContext false
        if (hasMoreOlderMessagesById[conversationId] == false) return@withContext false
        val beforeTs = oldestLoadedMessageTimestamp[conversationId] ?: return@withContext false
        val conv = dao.getConversation(conversationId) ?: return@withContext false
        val relayDoc = relayConversationsById[conversationId]
        val aesKey = resolveInternetAesKey(conv, relayDoc, uid) ?: return@withContext false

        val older = relay.loadOlderMessages(uid, conversationId, beforeTs).getOrNull() ?: return@withContext false
        if (older.isEmpty()) {
            hasMoreOlderMessagesById[conversationId] = false
            return@withContext false
        }

        older.firstNotNullOfOrNull { it.createdAt }?.let { oldestLoadedMessageTimestamp[conversationId] = it }

        older.forEach { doc ->
            if (dao.getMessageById(doc.id) != null) return@forEach
            val decrypted = relay.decryptMessageContent(aesKey, conversationId, doc)
            val createdMs = doc.createdAt?.toDate()?.time ?: System.currentTimeMillis()
            val expiresAt = if (doc.ttlSeconds > 0) createdMs + doc.ttlSeconds * 1000L else null
            if (expiresAt != null && expiresAt <= System.currentTimeMillis()) {
                relay.deleteRelayMessage(conversationId, doc.id)
                return@forEach
            }
            var localAttachmentPath: String? = null
            if (doc.mediaCiphertextBase64 != null) {
                val plainMedia = relay.decryptMessageMedia(aesKey, conversationId, doc)
                if (plainMedia != null) {
                    localAttachmentPath = saveDecryptedBytesToChatMedia(
                        bytes = plainMedia,
                        preferredName = decrypted?.attachmentName ?: "media_${doc.id}",
                    )
                }
            }
            val isMe = doc.senderUid == uid
            val isReadByOther = doc.readByUids.any { it != doc.senderUid }
            dao.upsertMessage(
                MessageEntity(
                    messageId = doc.id,
                    conversationId = conversationId,
                    senderPeerUuid = doc.senderUid,
                    senderName = doc.senderName,
                    senderAvatarEmoji = "",
                    senderAvatarColorIndex = doc.senderAvatarColorIndex,
                    senderBorderId = BorderIds.sanitize(doc.senderBorderId),
                    isFromMe = isMe,
                    type = doc.type,
                    body = decrypted?.body ?: "Unable to decrypt message",
                    attachmentLocalPath = localAttachmentPath,
                    attachmentName = decrypted?.attachmentName,
                    attachmentMimeType = decrypted?.attachmentMimeType,
                    attachmentSizeBytes = decrypted?.attachmentSizeBytes ?: 0L,
                    durationMs = decrypted?.durationMs ?: 0L,
                    stickerLabel = decrypted?.stickerLabel,
                    transferProgress = 1f,
                    status = if (isMe && isReadByOther) MessageStatus.READ else MessageStatus.DELIVERED,
                    readAt = if (isMe && isReadByOther) System.currentTimeMillis() else null,
                    encrypted = decrypted != null,
                    ttlSeconds = doc.ttlSeconds,
                    expiresAt = expiresAt,
                    reactionsJson = if (doc.reactions.isEmpty()) "" else json.encodeToString(doc.reactions),
                    editedAt = doc.editedAtLong,
                    forwardedFromName = decrypted?.forwardedFromName,
                    createdAt = createdMs,
                )
            )
        }

        val hasMore = older.size >= InternetRelayRepository.MESSAGES_PAGE_SIZE.toInt()
        hasMoreOlderMessagesById[conversationId] = hasMore
        hasMore
    }

    // --- Nearby P2P Internal Helpers ---

    private suspend fun resolveNearbyAesKey(
        conversation: ConversationEntity,
        myPeerUuid: String,
    ): SecretKey? {
        return if (conversation.type == ConversationType.GROUP_ROOM) {
            conversation.roomKeyBase64?.let { crypto.roomKeyFromBase64(it) }
        } else {
            val peerUuid = conversation.peerUuid ?: return null
            val peerPub = conversation.peerPublicKeyBase64
                ?: dao.getPeer(peerUuid)?.publicKeyBase64
                ?: mesh.connectedSessions.value.values.firstOrNull { it.peerUuid == peerUuid }?.publicKeyBase64
                ?: return null
            crypto.deriveSharedAesKey(peerPub, myPeerUuid, peerUuid)
        }
    }

    private suspend fun resolveInternetAesKey(
        conversation: ConversationEntity,
        relayDoc: RelayConversationDoc?,
        myUid: String,
    ): SecretKey? {
        if (conversation.type == ConversationType.GROUP_ROOM) {
            conversation.roomKeyBase64?.let { return crypto.roomKeyFromBase64(it) }
            val wrapped = relayDoc?.wrappedRoomKeys?.get(myUid) ?: return null
            val creatorUid = relayDoc.creatorUid
            val creatorPub = relayDoc.memberPublicKeys[creatorUid] ?: return null
            val unwrapped = crypto.unwrapRoomKeyFromPeer(wrapped, creatorPub, myUid, creatorUid) ?: return null
            dao.upsertConversation(conversation.copy(roomKeyBase64 = crypto.roomKeyToBase64(unwrapped)))
            return unwrapped
        } else {
            val peerUid = conversation.peerUuid
                ?: relayDoc?.memberUids?.firstOrNull { it != myUid }
                ?: return null
            val peerPub = relayDoc?.memberPublicKeys?.get(peerUid)
                ?: conversation.peerPublicKeyBase64
                ?: return null
            return crypto.deriveSharedAesKey(peerPub, myUid, peerUid)
        }
    }

    private fun resolveTargetEndpoints(conversation: ConversationEntity): List<String> {
        val sessions = mesh.connectedSessions.value
        if (conversation.type != ConversationType.DIRECT) {
            return sessions.keys.toList()
        }
        val byUuid = sessions.values
            .filter { it.peerUuid != null && it.peerUuid == conversation.peerUuid }
            .map { it.endpointId }
        if (byUuid.isNotEmpty()) return byUuid

        val targetNumber = conversation.peerUserNumber
        if (!targetNumber.isNullOrBlank()) {
            val byNumber = sessions.values
                .filter { it.userNumber == targetNumber }
                .map { it.endpointId }
            if (byNumber.isNotEmpty()) return byNumber
        }

        // If exactly one connected peer is still awaiting handshake completion, deliver to it directly.
        val unhandshaked = sessions.values.filter { it.peerUuid == null }.map { it.endpointId }
        if (unhandshaked.size == 1 && sessions.size == 1) {
            return unhandshaked
        }
        return emptyList()
    }

    private suspend fun sendHandshake(endpointId: String) {
        val profile = profileStore.profileFlow.first()
        val myPub = crypto.getOrCreateIdentityPublicKeyBase64()
        val hostedRooms = dao.getGroupRooms().mapNotNull { room ->
            room.roomCode?.let { code ->
                HostedRoomInfo(
                    roomCode = code,
                    title = room.title,
                    ephemeralTtlSeconds = room.ephemeralTtlSeconds,
                )
            }
        }
        val compactAvatar = recompressBase64ForP2p(profile.avatarThumbnailBase64, maxDim = 128, maxRawBytes = 8_000)
        val compactBanner = recompressBase64ForP2p(profile.bannerThumbnailBase64, maxDim = 220, maxRawBytes = 10_000)
        val fullPacket = P2pPacket(
            packetType = PacketType.HANDSHAKE,
            messageId = UUID.randomUUID().toString(),
            senderPeerUuid = profile.peerUuid,
            senderUserNumber = profile.userNumber.ifBlank { null },
            senderNickname = profile.nickname.ifBlank { "NearChat User" },
            senderAvatarEmoji = "",
            senderAvatarColorIndex = profile.avatarColorIndex,
            senderBorderId = BorderIds.sanitize(profile.avatarBorderId),
            senderAvatarBase64 = compactAvatar,
            senderBannerBase64 = compactBanner,
            senderPublicKeyBase64 = myPub,
            senderBio = profile.bio,
            senderSocialLink = profile.socialLink,
            senderGender = profile.gender,
            senderBadges = profile.earnedBadgeIds.toList(),
            hostedRooms = hostedRooms,
        )
        // Nearby Connections hard-limits BYTES payloads to 32 KB: progressively strip images if needed so handshake never drops.
        if (!mesh.sendPacketBytes(listOf(endpointId), fullPacket)) {
            val avatarOnly = fullPacket.copy(senderBannerBase64 = null)
            if (!mesh.sendPacketBytes(listOf(endpointId), avatarOnly)) {
                mesh.sendPacketBytes(listOf(endpointId), avatarOnly.copy(senderAvatarBase64 = null))
            }
        }
    }

    private fun recompressBase64ForP2p(base64: String?, maxDim: Int, maxRawBytes: Int): String? {
        if (base64.isNullOrBlank()) return null
        return runCatching {
            val raw = Base64.decode(base64, Base64.DEFAULT)
            if (raw.size <= maxRawBytes) return Base64.encodeToString(raw, Base64.NO_WRAP)
            val bmp = BitmapFactory.decodeByteArray(raw, 0, raw.size) ?: return null
            val scale = (maxDim.toFloat() / maxOf(bmp.width, bmp.height).coerceAtLeast(1)).coerceAtMost(1f)
            val targetW = (bmp.width * scale).toInt().coerceAtLeast(1)
            val targetH = (bmp.height * scale).toInt().coerceAtLeast(1)
            val scaled = if (scale < 1f) Bitmap.createScaledBitmap(bmp, targetW, targetH, true) else bmp
            val out = ByteArrayOutputStream()
            var q = 64
            while (q >= 24) {
                out.reset()
                scaled.compress(Bitmap.CompressFormat.JPEG, q, out)
                if (out.size() <= maxRawBytes) break
                q -= 10
            }
            if (scaled !== bmp) scaled.recycle()
            bmp.recycle()
            if (out.size() <= maxRawBytes) Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP) else null
        }.getOrNull()
    }

    private suspend fun flushPendingNearbyMessages(peerUuid: String, endpointId: String) {
        dao.getConversation("dm_$peerUuid")?.let { conv ->
            flushPendingNearbyMessagesForConversation(conv, listOf(endpointId))
        }
        dao.getGroupRooms().forEach { roomConv ->
            flushPendingNearbyMessagesForConversation(roomConv, listOf(endpointId))
        }
    }

    private suspend fun flushPendingNearbyMessagesForConversation(
        conv: ConversationEntity,
        targets: List<String>,
    ) {
        if (targets.isEmpty()) return
        val pending = dao.getRetryableOutgoingMessages(conv.conversationId)
        if (pending.isEmpty()) return
        val profile = profileStore.profileFlow.first()
        val myPub = crypto.getOrCreateIdentityPublicKeyBase64()
        val aesKey = resolveNearbyAesKey(conv, profile.peerUuid)
        val compactAvatar = recompressBase64ForP2p(profile.avatarThumbnailBase64, maxDim = 96, maxRawBytes = 4_000)

        pending.forEach { msg ->
            val localFile = msg.attachmentLocalPath?.let { File(it) }?.takeIf { it.exists() }
            val isMediaFile = localFile != null &&
                (msg.type == MessageType.IMAGE ||
                    msg.type == MessageType.FILE ||
                    msg.type == MessageType.VOICE ||
                    (msg.type == MessageType.STICKER && msg.body.startsWith("custom:")))

            if (isMediaFile && localFile != null) {
                val fileName = msg.attachmentName ?: localFile.name
                val encryptedFile = aesKey?.let {
                    val encTarget = File(context.cacheDir, "enc_retry_${msg.messageId}.bin")
                    if (crypto.encryptFile(it, localFile, encTarget, aad = nearbyAadFor(conv, profile.peerUuid, msg.messageId, "|file"))) {
                        encTarget
                    } else null
                }
                val encryptedTitle = aesKey?.let {
                    crypto.encryptText(it, fileName, aad = nearbyAadFor(conv, profile.peerUuid, msg.messageId, "|name"))
                }
                val payloadId = mesh.sendFilePayload(targets, encryptedFile ?: localFile) { pid ->
                    P2pPacket(
                        packetType = PacketType.MEDIA_HEADER,
                        messageId = msg.messageId,
                        senderPeerUuid = profile.peerUuid,
                        senderUserNumber = profile.userNumber.ifBlank { null },
                        senderNickname = profile.nickname.ifBlank { "NearChat User" },
                        senderAvatarColorIndex = profile.avatarColorIndex,
                        senderBorderId = BorderIds.sanitize(profile.avatarBorderId),
                        senderAvatarBase64 = compactAvatar,
                        senderPublicKeyBase64 = myPub,
                        senderBadges = profile.earnedBadgeIds.toList(),
                        conversationType = conv.type,
                        roomCode = conv.roomCode,
                        roomTitle = if (conv.type == ConversationType.GROUP_ROOM) conv.title else null,
                        body = encryptedTitle?.ciphertextBase64 ?: fileName,
                        ivBase64 = encryptedTitle?.ivBase64,
                        encrypted = encryptedFile != null && encryptedTitle != null,
                        ttlSeconds = msg.ttlSeconds,
                        payloadId = pid,
                        attachmentName = fileName,
                        attachmentMimeType = msg.attachmentMimeType,
                        attachmentSizeBytes = localFile.length(),
                        isImage = msg.type == MessageType.IMAGE,
                        isVoiceNote = msg.type == MessageType.VOICE,
                        isSticker = msg.type == MessageType.STICKER,
                        audioDurationMs = msg.durationMs,
                        stickerLabel = msg.stickerLabel,
                        forwardedFromName = msg.forwardedFromName,
                        createdAt = msg.createdAt,
                    )
                }
                if (payloadId != null) {
                    payloadToIncomingMedia[payloadId] = IncomingMediaMeta(
                        messageId = msg.messageId,
                        conversationId = conv.conversationId,
                        encrypted = false,
                        conversationType = conv.type,
                        senderPeerUuid = profile.peerUuid,
                        senderPublicKeyBase64 = myPub,
                        fileName = fileName,
                    )
                    dao.updateTransferState(msg.messageId, 0.25f, MessageStatus.SENDING)
                }
            } else {
                val aad = nearbyAadFor(conv, profile.peerUuid, msg.messageId)
                val encrypted = aesKey?.let { crypto.encryptText(it, msg.body, aad = aad) }
                val packet = P2pPacket(
                    packetType = PacketType.CHAT_TEXT,
                    messageId = msg.messageId,
                    senderPeerUuid = profile.peerUuid,
                    senderUserNumber = profile.userNumber.ifBlank { null },
                    senderNickname = profile.nickname.ifBlank { "NearChat User" },
                    senderAvatarColorIndex = profile.avatarColorIndex,
                    senderBorderId = BorderIds.sanitize(profile.avatarBorderId),
                    senderAvatarBase64 = compactAvatar,
                    senderPublicKeyBase64 = myPub,
                    senderBadges = profile.earnedBadgeIds.toList(),
                    conversationType = conv.type,
                    roomCode = conv.roomCode,
                    roomTitle = if (conv.type == ConversationType.GROUP_ROOM) conv.title else null,
                    body = encrypted?.ciphertextBase64 ?: msg.body,
                    ivBase64 = encrypted?.ivBase64,
                    encrypted = encrypted != null,
                    ttlSeconds = msg.ttlSeconds,
                    isSticker = msg.type == MessageType.STICKER,
                    forwardedFromName = msg.forwardedFromName,
                    createdAt = msg.createdAt,
                )
                val sent = mesh.sendPacketBytes(targets, packet) ||
                    mesh.sendPacketBytes(targets, packet.copy(senderAvatarBase64 = null))
                if (sent) {
                    dao.updateTransferState(msg.messageId, 1f, MessageStatus.SENT)
                }
            }
        }
    }

    private suspend fun flushPendingInternetMessagesForConversation(
        conv: ConversationEntity,
        myUid: String,
    ) {
        if (_banReason.value != null) return
        val pending = dao.getRetryableOutgoingMessages(conv.conversationId)
        if (pending.isEmpty()) return
        val relayDoc = relayConversationsById[conv.conversationId] ?: return
        val aesKey = resolveInternetAesKey(conv, relayDoc, myUid) ?: return
        val profile = profileStore.profileFlow.first()

        pending.forEach { msg ->
            val mediaBytes = msg.attachmentLocalPath?.let { File(it) }?.takeIf { it.exists() }?.readBytes()
            if (mediaBytes != null && mediaBytes.size > InternetRelayRepository.MAX_RELAY_MEDIA_RAW_BYTES) {
                return@forEach
            }
            val res = relay.sendEncryptedMessage(
                conversationId = conv.conversationId,
                messageId = msg.messageId,
                localProfile = profile,
                memberUids = relayDoc.memberUids,
                aesKey = aesKey,
                messageType = msg.type,
                content = EncryptedMessageContent(
                    body = msg.body,
                    attachmentName = msg.attachmentName,
                    attachmentMimeType = msg.attachmentMimeType,
                    attachmentSizeBytes = mediaBytes?.size?.toLong() ?: msg.attachmentSizeBytes,
                    durationMs = msg.durationMs,
                    stickerLabel = msg.stickerLabel,
                    forwardedFromName = msg.forwardedFromName,
                ),
                ttlSeconds = msg.ttlSeconds,
                mediaBytes = mediaBytes,
            )
            if (res.isSuccess) {
                dao.updateTransferState(msg.messageId, 1f, MessageStatus.DELIVERED)
            }
        }
    }

    private suspend fun broadcastRoomAnnouncement(roomCode: String, title: String, ttlSeconds: Int) {
        val endpoints = mesh.connectedSessions.value.keys.toList()
        if (endpoints.isEmpty()) return
        val profile = profileStore.profileFlow.first()
        val hostedRooms = dao.getGroupRooms().mapNotNull { room ->
            room.roomCode?.let { code ->
                HostedRoomInfo(code, room.title, room.ephemeralTtlSeconds)
            }
        }
        val packet = P2pPacket(
            packetType = PacketType.ROOM_ANNOUNCE,
            messageId = UUID.randomUUID().toString(),
            senderPeerUuid = profile.peerUuid,
            senderUserNumber = profile.userNumber.ifBlank { null },
            senderNickname = profile.nickname.ifBlank { "NearChat User" },
            conversationType = ConversationType.GROUP_ROOM,
            roomCode = roomCode,
            roomTitle = title,
            ttlSeconds = ttlSeconds,
            hostedRooms = hostedRooms,
        )
        mesh.sendPacketBytes(endpoints, packet)
    }

    private fun observeMeshEvents() {
        scope.launch {
            mesh.events.collect { event ->
                when (event) {
                    is MeshEvent.PairingRequested -> {
                        val profile = profileStore.profileFlow.first()
                        val knownPeers = dao.observePeers().first()
                        val isKnown = knownPeers.any {
                            it.nickname.equals(event.pending.endpointName, ignoreCase = true)
                        }
                        if (profile.autoAcceptKnownPeers && isKnown) {
                            mesh.acceptConnection(event.pending.endpointId)
                        } else if (profile.notificationsEnabled && !isAppInForeground) {
                            notificationManager.notifyPairingRequest(
                                endpointId = event.pending.endpointId,
                                peerName = event.pending.endpointName,
                                authDigits = event.pending.authDigits,
                                languageTag = profile.appLanguageTag.ifBlank { "en" },
                            )
                        }
                    }
                    is MeshEvent.HandshakeReady -> {
                        notificationManager.cancelPairingNotification(event.endpointId)
                        sendHandshake(event.endpointId)
                    }
                    is MeshEvent.PacketReceived -> {
                        handleIncomingPacket(event.endpointId, event.packet)
                    }
                    is MeshEvent.FileTransferProgress -> {
                        val meta = payloadToIncomingMedia[event.payloadId] ?: return@collect
                        val progress = (event.bytesTransferred.toFloat() / event.totalBytes.coerceAtLeast(1L)).coerceIn(0f, 1f)
                        val status = if (progress >= 1f) MessageStatus.DELIVERED else MessageStatus.SENDING
                        dao.updateTransferState(meta.messageId, progress, status)
                    }
                    is MeshEvent.FileReceived -> {
                        val meta = payloadToIncomingMedia.remove(event.payloadId) ?: return@collect
                        val finalPath = decryptIncomingNearbyFileIfNeeded(meta, event.localFilePath)
                        dao.completeAttachment(meta.messageId, finalPath, MessageStatus.DELIVERED)
                    }
                    is MeshEvent.FileTransferFailed -> {
                        val meta = payloadToIncomingMedia.remove(event.payloadId) ?: return@collect
                        dao.updateTransferState(meta.messageId, 0f, MessageStatus.FAILED)
                    }
                    is MeshEvent.EndpointDisconnected -> {
                        notificationManager.cancelPairingNotification(event.endpointId)
                        val peerUuid = event.peerUuid ?: return@collect
                        val dmId = "dm_$peerUuid"
                        val toDelete = dao.getOnDisconnectMessages(dmId)
                        toDelete.forEach { msg -> deleteAttachmentFile(msg.attachmentLocalPath) }
                        dao.deleteOnDisconnectMessages(dmId)
                        refreshConversationPreview(dmId)
                    }
                }
            }
        }
    }

    private suspend fun decryptIncomingNearbyFileIfNeeded(
        meta: IncomingMediaMeta,
        rawSavedPath: String,
    ): String {
        if (!meta.encrypted) return rawSavedPath
        val conv = dao.getConversation(meta.conversationId) ?: return rawSavedPath
        val profile = profileStore.profileFlow.first()
        val aesKey = if (meta.conversationType == ConversationType.GROUP_ROOM) {
            conv.roomKeyBase64?.let { crypto.roomKeyFromBase64(it) }
        } else {
            val peerPub = meta.senderPublicKeyBase64
                ?: conv.peerPublicKeyBase64
                ?: dao.getPeer(meta.senderPeerUuid)?.publicKeyBase64
            peerPub?.let { crypto.deriveSharedAesKey(it, profile.peerUuid, meta.senderPeerUuid) }
        } ?: return rawSavedPath

        val rawFile = File(rawSavedPath)
        val safeName = meta.fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val decryptedFile = File(rawFile.parentFile, "dec_${meta.messageId}_$safeName")
        val canonicalAad = if (meta.conversationType == ConversationType.GROUP_ROOM) {
            "${meta.conversationId}|${meta.messageId}|file"
        } else {
            canonicalDirectAad(profile.peerUuid, meta.senderPeerUuid, meta.messageId, "|file")
        }
        val legacyAad = "${meta.conversationId}|${meta.messageId}|file"
        val ok = crypto.decryptFile(aesKey, rawFile, decryptedFile, aad = canonicalAad) ||
            (canonicalAad != legacyAad && crypto.decryptFile(aesKey, rawFile, decryptedFile, aad = legacyAad))
        return if (ok) {
            rawFile.delete()
            decryptedFile.absolutePath
        } else {
            rawSavedPath
        }
    }

    private suspend fun handleIncomingPacket(endpointId: String, packet: P2pPacket) {
        when (packet.packetType) {
            PacketType.HANDSHAKE -> {
                mesh.updateSessionFromHandshake(endpointId, packet)
                val peerBorder = BorderIds.sanitize(packet.senderBorderId)
                dao.upsertPeer(
                    PeerEntity(
                        peerUuid = packet.senderPeerUuid,
                        nickname = packet.senderNickname,
                        avatarEmoji = "",
                        avatarColorIndex = packet.senderAvatarColorIndex,
                        avatarThumbnailBase64 = packet.senderAvatarBase64,
                        avatarBorderId = peerBorder,
                        bannerThumbnailBase64 = packet.senderBannerBase64,
                        publicKeyBase64 = packet.senderPublicKeyBase64,
                        userNumber = packet.senderUserNumber,
                        bio = packet.senderBio,
                        socialLink = packet.senderSocialLink,
                        gender = packet.senderGender,
                        badgesCsv = packet.senderBadges.joinToString(","),
                        lastSeenAt = System.currentTimeMillis(),
                    )
                )
                val dmId = "dm_${packet.senderPeerUuid}"
                val existingDm = dao.getConversation(dmId)
                if (existingDm != null) {
                    dao.upsertConversation(
                        existingDm.copy(
                            title = packet.senderNickname,
                            peerUserNumber = packet.senderUserNumber ?: existingDm.peerUserNumber,
                            avatarEmoji = "",
                            avatarColorIndex = packet.senderAvatarColorIndex,
                            avatarThumbnailBase64 = packet.senderAvatarBase64 ?: existingDm.avatarThumbnailBase64,
                            avatarBorderId = peerBorder,
                            bannerThumbnailBase64 = packet.senderBannerBase64 ?: existingDm.bannerThumbnailBase64,
                            peerPublicKeyBase64 = packet.senderPublicKeyBase64 ?: existingDm.peerPublicKeyBase64,
                        )
                    )
                } else {
                    dao.upsertConversation(
                        ConversationEntity(
                            conversationId = dmId,
                            type = ConversationType.DIRECT,
                            transportMode = TransportMode.NEARBY,
                            title = packet.senderNickname,
                            peerUuid = packet.senderPeerUuid,
                            peerUserNumber = packet.senderUserNumber,
                            avatarEmoji = "",
                            avatarColorIndex = packet.senderAvatarColorIndex,
                            avatarThumbnailBase64 = packet.senderAvatarBase64,
                            avatarBorderId = peerBorder,
                            bannerThumbnailBase64 = packet.senderBannerBase64,
                            peerPublicKeyBase64 = packet.senderPublicKeyBase64,
                            lastMessagePreview = "E2EE Nearby chat ready",
                            lastMessageAt = System.currentTimeMillis(),
                        )
                    )
                }
                flushPendingNearbyMessages(packet.senderPeerUuid, endpointId)
            }

            PacketType.ROOM_ANNOUNCE -> {
                mesh.updateSessionRooms(endpointId, packet.hostedRooms)
            }

            PacketType.ROOM_JOIN -> {
                if (!recordSeenMessage(packet.messageId)) return
                val roomCode = packet.roomCode ?: return
                val convId = "room_$roomCode"
                val existing = dao.getConversation(convId)
                if (existing != null) {
                    val peerBorder = BorderIds.sanitize(packet.senderBorderId)
                    val existingPeer = dao.getPeer(packet.senderPeerUuid)
                    val cachedOrIncomingPeer = PeerEntity(
                        peerUuid = packet.senderPeerUuid,
                        nickname = packet.senderNickname.ifBlank { existingPeer?.nickname ?: "NearChat User" },
                        avatarEmoji = "",
                        avatarColorIndex = packet.senderAvatarColorIndex,
                        avatarThumbnailBase64 = packet.senderAvatarBase64 ?: existingPeer?.avatarThumbnailBase64,
                        avatarBorderId = peerBorder,
                        bannerThumbnailBase64 = packet.senderBannerBase64 ?: existingPeer?.bannerThumbnailBase64,
                        publicKeyBase64 = packet.senderPublicKeyBase64 ?: existingPeer?.publicKeyBase64,
                        userNumber = packet.senderUserNumber ?: existingPeer?.userNumber,
                        badgesCsv = if (packet.senderBadges.isNotEmpty()) packet.senderBadges.joinToString(",") else existingPeer?.badgesCsv.orEmpty(),
                        lastSeenAt = packet.createdAt,
                    )
                    dao.upsertPeer(cachedOrIncomingPeer)

                    val currentRoster = if (existing.memberDirectoryJson.isNotBlank()) {
                        runCatching { json.decodeFromString<List<GroupMemberSnapshot>>(existing.memberDirectoryJson) }
                            .getOrDefault(emptyList())
                            .toMutableList()
                    } else mutableListOf()

                    val profile = profileStore.profileFlow.first()
                    if (currentRoster.none { it.id == profile.peerUuid }) {
                        currentRoster.add(
                            GroupMemberSnapshot(
                                id = profile.peerUuid,
                                name = profile.nickname.ifBlank { "Me" },
                                userNumber = profile.userNumber,
                                colorIndex = profile.avatarColorIndex,
                                borderId = BorderIds.sanitize(profile.avatarBorderId),
                                avatarThumbnailBase64 = recompressBase64ForP2p(profile.avatarThumbnailBase64, maxDim = 96, maxRawBytes = 4_000),
                                badges = profile.earnedBadgeIds.toList(),
                            )
                        )
                    }
                    currentRoster.removeAll { it.id == packet.senderPeerUuid }
                    currentRoster.add(
                        GroupMemberSnapshot(
                            id = packet.senderPeerUuid,
                            name = cachedOrIncomingPeer.nickname,
                            userNumber = cachedOrIncomingPeer.userNumber.orEmpty(),
                            colorIndex = cachedOrIncomingPeer.avatarColorIndex,
                            borderId = peerBorder,
                            avatarThumbnailBase64 = cachedOrIncomingPeer.avatarThumbnailBase64,
                            badges = cachedOrIncomingPeer.badgesCsv.split(",").filter { it.isNotBlank() },
                        )
                    )
                    val updatedDirJson = json.encodeToString(currentRoster)
                    dao.updateMemberDirectory(convId, updatedDirJson)

                    dao.upsertMessage(
                        MessageEntity(
                            messageId = packet.messageId,
                            conversationId = convId,
                            senderPeerUuid = packet.senderPeerUuid,
                            senderName = "System",
                            isFromMe = false,
                            type = MessageType.SYSTEM,
                            body = "${packet.senderNickname} joined the room.",
                            createdAt = packet.createdAt,
                        )
                    )
                    val peerPub = packet.senderPublicKeyBase64 ?: cachedOrIncomingPeer.publicKeyBase64
                    val roomKeyB64 = existing.roomKeyBase64
                    if (peerPub != null && roomKeyB64 != null) {
                        val myPub = crypto.getOrCreateIdentityPublicKeyBase64()
                        val wrapped = crypto.wrapRoomKeyForPeer(
                            roomKey = crypto.roomKeyFromBase64(roomKeyB64),
                            peerPublicKeyBase64 = peerPub,
                            localId = profile.peerUuid,
                            peerId = packet.senderPeerUuid,
                        )
                        val sharePacket = P2pPacket(
                            packetType = PacketType.ROOM_KEY_SHARE,
                            messageId = UUID.randomUUID().toString(),
                            senderPeerUuid = profile.peerUuid,
                            senderNickname = profile.nickname.ifBlank { "NearChat User" },
                            senderPublicKeyBase64 = myPub,
                            conversationType = ConversationType.GROUP_ROOM,
                            roomCode = roomCode,
                            roomTitle = existing.title,
                            wrappedRoomKeyBase64 = wrapped,
                            encrypted = true,
                        )
                        mesh.sendPacketBytes(listOf(endpointId), sharePacket)

                        val metaSyncPacket = P2pPacket(
                            packetType = PacketType.GROUP_META_UPDATE,
                            messageId = UUID.randomUUID().toString(),
                            senderPeerUuid = profile.peerUuid,
                            senderNickname = profile.nickname.ifBlank { "NearChat User" },
                            conversationType = ConversationType.GROUP_ROOM,
                            roomCode = roomCode,
                            roomTitle = existing.title,
                            groupDescription = existing.groupDescription,
                            memberRolesJson = existing.memberRolesJson,
                            blockedPeerIdsJson = existing.blockedPeerIdsJson,
                            memberDirectoryJson = updatedDirJson,
                            groupAvatarBase64 = recompressBase64ForP2p(existing.avatarThumbnailBase64, maxDim = 96, maxRawBytes = 4_000),
                        )
                        val allEndpoints = mesh.connectedSessions.value.keys.toList()
                        if (allEndpoints.isNotEmpty()) {
                            mesh.sendPacketBytes(allEndpoints, metaSyncPacket) ||
                                mesh.sendPacketBytes(allEndpoints, metaSyncPacket.copy(groupAvatarBase64 = null))
                        }
                    }
                    forwardRoomPacketIfNeeded(endpointId, packet)
                }
            }

            PacketType.ROOM_KEY_SHARE -> {
                val roomCode = packet.roomCode ?: return
                val wrapped = packet.wrappedRoomKeyBase64 ?: return
                val convId = "room_$roomCode"
                val conv = dao.getConversation(convId) ?: return
                if (conv.roomKeyBase64 != null) return
                val senderPub = packet.senderPublicKeyBase64 ?: dao.getPeer(packet.senderPeerUuid)?.publicKeyBase64 ?: return
                val profile = profileStore.profileFlow.first()
                val unwrapped = crypto.unwrapRoomKeyFromPeer(wrapped, senderPub, profile.peerUuid, packet.senderPeerUuid)
                    ?: return
                dao.upsertConversation(conv.copy(roomKeyBase64 = crypto.roomKeyToBase64(unwrapped)))
            }

            PacketType.EPHEMERAL_SETTING -> {
                if (!recordSeenMessage(packet.messageId)) return
                val convId = resolveConversationId(packet) ?: return
                ensureConversationExists(convId, packet)
                dao.updateEphemeralTtl(convId, packet.ttlSeconds)
                dao.upsertMessage(
                    MessageEntity(
                        messageId = packet.messageId,
                        conversationId = convId,
                        senderPeerUuid = packet.senderPeerUuid,
                        senderName = "System",
                        isFromMe = false,
                        type = MessageType.SYSTEM,
                        body = "${packet.senderNickname}: ${packet.body}",
                        createdAt = packet.createdAt,
                    )
                )
                if (packet.conversationType == ConversationType.GROUP_ROOM) {
                    forwardRoomPacketIfNeeded(endpointId, packet)
                }
            }

            PacketType.READ_RECEIPT -> {
                val ids = packet.body.split(",").map { it.trim() }.filter { it.isNotBlank() }
                if (ids.isNotEmpty()) {
                    dao.markOutgoingMessagesRead(ids, packet.createdAt)
                }
            }

            PacketType.CHAT_TEXT -> {
                if (!recordSeenMessage(packet.messageId)) return
                val convId = resolveConversationId(packet) ?: return
                ensureConversationExists(convId, packet)
                val conv = dao.getConversation(convId) ?: return
                val profile = profileStore.profileFlow.first()
                val now = System.currentTimeMillis()
                val expiresAt = if (packet.ttlSeconds > 0) now + packet.ttlSeconds * 1000L else null

                val bodyText = if (packet.encrypted && packet.ivBase64 != null) {
                    val aesKey = if (packet.conversationType == ConversationType.GROUP_ROOM) {
                        conv.roomKeyBase64?.let { crypto.roomKeyFromBase64(it) }
                    } else {
                        val peerPub = packet.senderPublicKeyBase64
                            ?: conv.peerPublicKeyBase64
                            ?: dao.getPeer(packet.senderPeerUuid)?.publicKeyBase64
                        peerPub?.let { crypto.deriveSharedAesKey(it, profile.peerUuid, packet.senderPeerUuid) }
                    }
                    val canonicalAad = if (packet.conversationType == ConversationType.GROUP_ROOM) {
                        "$convId|${packet.messageId}"
                    } else {
                        canonicalDirectAad(profile.peerUuid, packet.senderPeerUuid, packet.messageId)
                    }
                    val legacyAad = "$convId|${packet.messageId}"
                    aesKey?.let {
                        crypto.decryptText(it, packet.body, packet.ivBase64, aad = canonicalAad)
                            ?: if (canonicalAad != legacyAad) {
                                crypto.decryptText(it, packet.body, packet.ivBase64, aad = legacyAad)
                            } else null
                    } ?: "Encrypted message (key pending)"
                } else {
                    packet.body
                }

                val isViewing = isAppInForeground && activeConversationId == convId
                val msgType = if (packet.isSticker) MessageType.STICKER else MessageType.TEXT
                val preview = if (packet.isSticker) "✨ Sticker" else bodyText

                dao.upsertMessage(
                    MessageEntity(
                        messageId = packet.messageId,
                        conversationId = convId,
                        senderPeerUuid = packet.senderPeerUuid,
                        senderName = packet.senderNickname,
                        senderAvatarEmoji = "",
                        senderAvatarColorIndex = packet.senderAvatarColorIndex,
                        senderBorderId = BorderIds.sanitize(packet.senderBorderId),
                        isFromMe = false,
                        type = msgType,
                        body = bodyText,
                        stickerLabel = packet.stickerLabel,
                        status = MessageStatus.DELIVERED,
                        readAt = if (isViewing) now else null,
                        encrypted = packet.encrypted,
                        ttlSeconds = packet.ttlSeconds,
                        expiresAt = expiresAt,
                        forwardedFromName = packet.forwardedFromName,
                        createdAt = packet.createdAt,
                    )
                )
                dao.updateConversationPreview(convId, preview, packet.createdAt, incrementUnread = !isViewing)
                if (isViewing) {
                    mesh.sendPacketBytes(
                        listOf(endpointId),
                        P2pPacket(
                            packetType = PacketType.READ_RECEIPT,
                            messageId = UUID.randomUUID().toString(),
                            senderPeerUuid = profile.peerUuid,
                            senderNickname = profile.nickname.ifBlank { "NearChat User" },
                            conversationType = conv.type,
                            roomCode = conv.roomCode,
                            body = packet.messageId,
                            createdAt = now,
                        )
                    )
                }
                maybeNotifyNewMessage(
                    conversationId = convId,
                    conversationTitle = conv.title,
                    senderName = packet.senderNickname,
                    bodyPreview = preview,
                    isRoom = packet.conversationType == ConversationType.GROUP_ROOM,
                )
                if (packet.conversationType == ConversationType.GROUP_ROOM) {
                    forwardRoomPacketIfNeeded(endpointId, packet)
                }
            }

            PacketType.MEDIA_HEADER -> {
                if (!recordSeenMessage(packet.messageId)) return
                val convId = resolveConversationId(packet) ?: return
                ensureConversationExists(convId, packet)
                val conv = dao.getConversation(convId) ?: return
                val profile = profileStore.profileFlow.first()
                val now = System.currentTimeMillis()
                val expiresAt = if (packet.ttlSeconds > 0) now + packet.ttlSeconds * 1000L else null

                val fileName = if (packet.encrypted && packet.ivBase64 != null) {
                    val aesKey = if (packet.conversationType == ConversationType.GROUP_ROOM) {
                        conv.roomKeyBase64?.let { crypto.roomKeyFromBase64(it) }
                    } else {
                        val peerPub = packet.senderPublicKeyBase64
                            ?: conv.peerPublicKeyBase64
                            ?: dao.getPeer(packet.senderPeerUuid)?.publicKeyBase64
                        peerPub?.let { crypto.deriveSharedAesKey(it, profile.peerUuid, packet.senderPeerUuid) }
                    }
                    val canonicalAad = if (packet.conversationType == ConversationType.GROUP_ROOM) {
                        "$convId|${packet.messageId}|name"
                    } else {
                        canonicalDirectAad(profile.peerUuid, packet.senderPeerUuid, packet.messageId, "|name")
                    }
                    val legacyAad = "$convId|${packet.messageId}|name"
                    aesKey?.let {
                        crypto.decryptText(it, packet.body, packet.ivBase64, aad = canonicalAad)
                            ?: if (canonicalAad != legacyAad) {
                                crypto.decryptText(it, packet.body, packet.ivBase64, aad = legacyAad)
                            } else null
                    } ?: packet.attachmentName ?: "Encrypted file"
                } else {
                    packet.attachmentName ?: packet.body
                }

                val payloadId = packet.payloadId
                if (payloadId != null) {
                    payloadToIncomingMedia[payloadId] = IncomingMediaMeta(
                        messageId = packet.messageId,
                        conversationId = convId,
                        encrypted = packet.encrypted,
                        conversationType = packet.conversationType,
                        senderPeerUuid = packet.senderPeerUuid,
                        senderPublicKeyBase64 = packet.senderPublicKeyBase64,
                        fileName = fileName,
                    )
                }
                val type = when {
                    packet.isVoiceNote -> MessageType.VOICE
                    packet.isSticker -> MessageType.STICKER
                    packet.isImage -> MessageType.IMAGE
                    else -> MessageType.FILE
                }
                val preview = when (type) {
                    MessageType.VOICE -> "🎤 Voice note"
                    MessageType.STICKER -> "✨ Sticker"
                    MessageType.IMAGE -> "📷 Photo"
                    else -> "📎 $fileName"
                }
                val isViewing = isAppInForeground && activeConversationId == convId
                dao.upsertMessage(
                    MessageEntity(
                        messageId = packet.messageId,
                        conversationId = convId,
                        senderPeerUuid = packet.senderPeerUuid,
                        senderName = packet.senderNickname,
                        senderAvatarEmoji = "",
                        senderAvatarColorIndex = packet.senderAvatarColorIndex,
                        senderBorderId = BorderIds.sanitize(packet.senderBorderId),
                        isFromMe = false,
                        type = type,
                        body = fileName,
                        attachmentName = fileName,
                        attachmentMimeType = packet.attachmentMimeType,
                        attachmentSizeBytes = packet.attachmentSizeBytes,
                        durationMs = packet.audioDurationMs,
                        stickerLabel = packet.stickerLabel,
                        transferProgress = 0.05f,
                        status = MessageStatus.SENDING,
                        readAt = if (isViewing) now else null,
                        encrypted = packet.encrypted,
                        ttlSeconds = packet.ttlSeconds,
                        expiresAt = expiresAt,
                        forwardedFromName = packet.forwardedFromName,
                        createdAt = packet.createdAt,
                    )
                )
                dao.updateConversationPreview(convId, preview, packet.createdAt, incrementUnread = !isViewing)
                if (isViewing) {
                    mesh.sendPacketBytes(
                        listOf(endpointId),
                        P2pPacket(
                            packetType = PacketType.READ_RECEIPT,
                            messageId = UUID.randomUUID().toString(),
                            senderPeerUuid = profile.peerUuid,
                            senderNickname = profile.nickname.ifBlank { "NearChat User" },
                            conversationType = conv.type,
                            roomCode = conv.roomCode,
                            body = packet.messageId,
                            createdAt = now,
                        )
                    )
                }
                maybeNotifyNewMessage(
                    conversationId = convId,
                    conversationTitle = conv.title,
                    senderName = packet.senderNickname,
                    bodyPreview = preview,
                    isRoom = packet.conversationType == ConversationType.GROUP_ROOM,
                )
            }

            PacketType.STORY_SHARE -> {
                if (!recordSeenMessage(packet.messageId)) return
                val exp = if (packet.storyExpiresAt > 0L) packet.storyExpiresAt else System.currentTimeMillis() + 86_400_000L
                dao.upsertStory(
                    StoryEntity(
                        id = packet.messageId,
                        authorUid = packet.senderPeerUuid,
                        authorName = packet.senderNickname,
                        authorAvatarColorIndex = packet.senderAvatarColorIndex,
                        authorBorderId = BorderIds.sanitize(packet.senderBorderId),
                        authorBadgesCsv = packet.senderBadges.joinToString(","),
                        text = packet.body,
                        mediaType = packet.storyMediaType,
                        gradientIndex = packet.storyGradientIndex,
                        mediaBase64 = packet.storyMediaBase64,
                        viewersCsv = packet.senderPeerUuid,
                        createdAt = packet.createdAt,
                        expiresAt = exp,
                    )
                )
            }

            PacketType.CALL_INVITE -> {
                val cId = packet.callId ?: return
                if (_activeCallState.value == null) {
                    val isVideo = packet.callType == "VIDEO"
                    val callerAvatar = packet.senderAvatarBase64
                        ?: dao.getPeer(packet.senderPeerUuid)?.avatarThumbnailBase64
                        ?: dao.getConversation("dm_${packet.senderPeerUuid}")?.avatarThumbnailBase64
                    _activeCallState.value = ActiveCallState(
                        callId = cId,
                        conversationId = "dm_${packet.senderPeerUuid}",
                        peerUuid = packet.senderPeerUuid,
                        peerName = packet.senderNickname,
                        peerBorderId = BorderIds.sanitize(packet.senderBorderId),
                        peerColorIndex = packet.senderAvatarColorIndex,
                        peerAvatarBase64 = callerAvatar,
                        callType = packet.callType ?: "VOICE",
                        status = CallSessionStatus.RINGING_INCOMING,
                        transportMode = TransportMode.NEARBY,
                        isSpeakerOn = isVideo,
                        isCameraEnabled = isVideo,
                    )
                }
            }

            PacketType.CALL_ANSWER -> {
                val cur = _activeCallState.value
                if (cur != null && cur.callId == packet.callId) {
                    outgoingCallTimeoutJob?.cancel()
                    outgoingCallTimeoutJob = null
                    val isVideo = cur.callType == "VIDEO"
                    _activeCallState.value = cur.copy(
                        status = CallSessionStatus.CONNECTED,
                        connectedAtMs = System.currentTimeMillis(),
                    )
                    startCallMediaStreaming(isVideo)
                }
            }

            PacketType.CALL_END -> {
                val cur = _activeCallState.value
                if (cur != null && cur.callId == packet.callId) {
                    outgoingCallTimeoutJob?.cancel()
                    outgoingCallTimeoutJob = null
                    callMediaEngine.stopAudioStream()
                    _activeCallState.value = null
                }
            }

            PacketType.CALL_MEDIA_FRAME -> {
                val cur = _activeCallState.value
                if (cur != null && cur.callId == packet.callId && cur.status == CallSessionStatus.CONNECTED) {
                    when (packet.callSignalType) {
                        "AUDIO" -> callMediaEngine.playRemoteAudioChunk(packet.body)
                        "VIDEO_FRAME" -> _activeCallState.value = cur.copy(remoteVideoFrameBase64 = packet.body)
                    }
                }
            }

            PacketType.GROUP_META_UPDATE -> {
                val code = packet.roomCode ?: return
                val convId = "room_$code"
                dao.updateGroupMetadata(
                    conversationId = convId,
                    description = packet.groupDescription.orEmpty(),
                    rolesJson = packet.memberRolesJson.orEmpty(),
                    blockedJson = packet.blockedPeerIdsJson.orEmpty(),
                )
                if (!packet.memberDirectoryJson.isNullOrBlank()) {
                    dao.updateMemberDirectory(convId, packet.memberDirectoryJson)
                }
                if (packet.groupAvatarBase64 != null || packet.groupBannerBase64 != null ||
                    packet.clearGroupAvatar || packet.clearGroupBanner
                ) {
                    val existing = dao.getConversation(convId)
                    val nextAvatar = if (packet.clearGroupAvatar) null else (packet.groupAvatarBase64 ?: existing?.avatarThumbnailBase64)
                    val nextBanner = if (packet.clearGroupBanner) null else (packet.groupBannerBase64 ?: existing?.bannerThumbnailBase64)
                    dao.updateGroupAppearance(
                        conversationId = convId,
                        avatarThumbnailBase64 = nextAvatar,
                        bannerThumbnailBase64 = nextBanner,
                    )
                }
            }

            PacketType.MESSAGE_REACT -> {
                if (!recordSeenMessage(packet.messageId)) return
                val targetId = packet.targetMessageId ?: return
                val msg = dao.getMessageById(targetId) ?: return
                val currentMap = if (msg.reactionsJson.isNotBlank()) {
                    runCatching { json.decodeFromString<Map<String, String>>(msg.reactionsJson) }
                        .getOrDefault(emptyMap())
                        .toMutableMap()
                } else mutableMapOf()
                val emoji = packet.reactionEmoji.orEmpty().trim().take(8)
                if (emoji.isBlank()) {
                    currentMap.remove(packet.senderPeerUuid)
                } else {
                    currentMap[packet.senderPeerUuid] = emoji
                }
                val nextJson = if (currentMap.isEmpty()) "" else json.encodeToString(currentMap)
                dao.updateMessageReactions(targetId, nextJson)
                if (packet.conversationType == ConversationType.GROUP_ROOM) {
                    forwardRoomPacketIfNeeded(endpointId, packet)
                }
            }

            PacketType.MESSAGE_EDIT -> {
                if (!recordSeenMessage(packet.messageId)) return
                val targetId = packet.targetMessageId ?: return
                val msg = dao.getMessageById(targetId) ?: return
                val conv = dao.getConversation(msg.conversationId) ?: return
                val profile = profileStore.profileFlow.first()
                val newBody = if (packet.encrypted && packet.ivBase64 != null) {
                    val aesKey = if (packet.conversationType == ConversationType.GROUP_ROOM) {
                        conv.roomKeyBase64?.let { crypto.roomKeyFromBase64(it) }
                    } else {
                        val peerPub = packet.senderPublicKeyBase64
                            ?: conv.peerPublicKeyBase64
                            ?: dao.getPeer(packet.senderPeerUuid)?.publicKeyBase64
                        peerPub?.let { crypto.deriveSharedAesKey(it, profile.peerUuid, packet.senderPeerUuid) }
                    }
                    val canonicalAad = if (packet.conversationType == ConversationType.GROUP_ROOM) {
                        "${msg.conversationId}|$targetId"
                    } else {
                        canonicalDirectAad(profile.peerUuid, packet.senderPeerUuid, targetId)
                    }
                    val legacyAad = "${msg.conversationId}|$targetId"
                    aesKey?.let {
                        crypto.decryptText(it, packet.body, packet.ivBase64, aad = canonicalAad)
                            ?: if (canonicalAad != legacyAad) {
                                crypto.decryptText(it, packet.body, packet.ivBase64, aad = legacyAad)
                            } else null
                    } ?: msg.body
                } else {
                    packet.body
                }
                val editedTs = packet.editedAt ?: packet.createdAt
                dao.updateMessageBodyAndEditedAt(targetId, newBody, editedTs)
                if (packet.conversationType == ConversationType.GROUP_ROOM) {
                    forwardRoomPacketIfNeeded(endpointId, packet)
                }
            }
        }
    }

    private suspend fun maybeNotifyNewMessage(
        conversationId: String,
        conversationTitle: String,
        senderName: String,
        bodyPreview: String,
        isRoom: Boolean,
    ) {
        val profile = profileStore.profileFlow.first()
        if (!profile.notificationsEnabled) return
        if (isAppInForeground && activeConversationId == conversationId) return
        notificationManager.notifyNewMessage(
            conversationId = conversationId,
            conversationTitle = conversationTitle,
            senderName = senderName,
            bodyPreview = bodyPreview,
            isRoom = isRoom,
            languageTag = profile.appLanguageTag.ifBlank { "en" },
        )
    }

    private fun forwardRoomPacketIfNeeded(sourceEndpointId: String, packet: P2pPacket) {
        val otherEndpoints = mesh.connectedSessions.value.keys.filter { it != sourceEndpointId }
        if (otherEndpoints.isNotEmpty()) {
            mesh.sendPacketBytes(otherEndpoints, packet)
        }
    }

    private fun resolveConversationId(packet: P2pPacket): String? {
        return if (packet.conversationType == ConversationType.GROUP_ROOM) {
            packet.roomCode?.let { "room_$it" }
        } else {
            "dm_${packet.senderPeerUuid}"
        }
    }

    private suspend fun ensureConversationExists(conversationId: String, packet: P2pPacket) {
        val peerBorder = BorderIds.sanitize(packet.senderBorderId)
        val existingPeer = dao.getPeer(packet.senderPeerUuid)
        if (existingPeer == null) {
            dao.upsertPeer(
                PeerEntity(
                    peerUuid = packet.senderPeerUuid,
                    nickname = packet.senderNickname,
                    avatarEmoji = "",
                    avatarColorIndex = packet.senderAvatarColorIndex,
                    avatarThumbnailBase64 = packet.senderAvatarBase64,
                    avatarBorderId = peerBorder,
                    bannerThumbnailBase64 = packet.senderBannerBase64,
                    publicKeyBase64 = packet.senderPublicKeyBase64,
                    userNumber = packet.senderUserNumber,
                    bio = packet.senderBio,
                    socialLink = packet.senderSocialLink,
                    gender = packet.senderGender,
                    badgesCsv = packet.senderBadges.joinToString(","),
                    lastSeenAt = packet.createdAt,
                )
            )
        } else {
            val mergedBadges = if (packet.senderBadges.isNotEmpty()) {
                packet.senderBadges.joinToString(",")
            } else {
                existingPeer.badgesCsv
            }
            dao.upsertPeer(
                existingPeer.copy(
                    nickname = packet.senderNickname.ifBlank { existingPeer.nickname },
                    avatarColorIndex = packet.senderAvatarColorIndex,
                    avatarThumbnailBase64 = packet.senderAvatarBase64 ?: existingPeer.avatarThumbnailBase64,
                    avatarBorderId = peerBorder,
                    bannerThumbnailBase64 = packet.senderBannerBase64 ?: existingPeer.bannerThumbnailBase64,
                    publicKeyBase64 = packet.senderPublicKeyBase64 ?: existingPeer.publicKeyBase64,
                    userNumber = packet.senderUserNumber ?: existingPeer.userNumber,
                    badgesCsv = mergedBadges,
                    lastSeenAt = packet.createdAt,
                )
            )
        }

        val existing = dao.getConversation(conversationId)
        if (existing != null) {
            if (existing.type == ConversationType.DIRECT) {
                dao.upsertConversation(
                    existing.copy(
                        peerUserNumber = packet.senderUserNumber ?: existing.peerUserNumber,
                        avatarThumbnailBase64 = packet.senderAvatarBase64 ?: existing.avatarThumbnailBase64,
                        avatarBorderId = peerBorder,
                        bannerThumbnailBase64 = packet.senderBannerBase64 ?: existing.bannerThumbnailBase64,
                        peerPublicKeyBase64 = packet.senderPublicKeyBase64 ?: existing.peerPublicKeyBase64,
                    )
                )
            }
            return
        }
        if (packet.conversationType == ConversationType.GROUP_ROOM) {
            dao.upsertConversation(
                ConversationEntity(
                    conversationId = conversationId,
                    type = ConversationType.GROUP_ROOM,
                    transportMode = TransportMode.NEARBY,
                    title = packet.roomTitle ?: "Room ${packet.roomCode.orEmpty()}",
                    roomCode = packet.roomCode,
                    avatarEmoji = "🛰️",
                    avatarColorIndex = ((packet.roomTitle ?: "R").hashCode().let { if (it < 0) -it else it }) % 8,
                    ephemeralTtlSeconds = packet.ttlSeconds,
                    lastMessageAt = packet.createdAt,
                )
            )
        } else {
            dao.upsertConversation(
                ConversationEntity(
                    conversationId = conversationId,
                    type = ConversationType.DIRECT,
                    transportMode = TransportMode.NEARBY,
                    title = packet.senderNickname,
                    peerUuid = packet.senderPeerUuid,
                    peerUserNumber = packet.senderUserNumber,
                    avatarEmoji = packet.senderAvatarEmoji,
                    avatarColorIndex = packet.senderAvatarColorIndex,
                    avatarThumbnailBase64 = packet.senderAvatarBase64,
                    avatarBorderId = peerBorder,
                    bannerThumbnailBase64 = packet.senderBannerBase64,
                    peerPublicKeyBase64 = packet.senderPublicKeyBase64,
                    ephemeralTtlSeconds = packet.ttlSeconds,
                    lastMessageAt = packet.createdAt,
                )
            )
        }
    }

    private fun startEphemeralSweeper() {
        scope.launch {
            while (isActive) {
                delay(1000L)
                val now = System.currentTimeMillis()
                val expired = dao.getExpiredMessages(now)
                if (expired.isNotEmpty()) {
                    val affectedConvs = expired.map { it.conversationId }.distinct()
                    expired.forEach { msg ->
                        deleteAttachmentFile(msg.attachmentLocalPath)
                        val conv = dao.getConversation(msg.conversationId)
                        if (conv?.transportMode == TransportMode.INTERNET) {
                            relay.deleteRelayMessage(msg.conversationId, msg.messageId)
                        }
                    }
                    dao.deleteExpiredMessages(now)
                    affectedConvs.forEach { refreshConversationPreview(it) }
                }
                dao.deleteExpiredStories(now)
            }
        }
    }

    private suspend fun refreshConversationPreview(conversationId: String) {
        val conv = dao.getConversation(conversationId) ?: return
        val latest = dao.getLatestMessage(conversationId)
        val preview = when {
            latest == null -> "Disappeared · No messages"
            latest.type == MessageType.IMAGE -> "📷 Photo"
            latest.type == MessageType.FILE -> "📎 ${latest.attachmentName ?: "File"}"
            latest.type == MessageType.VOICE -> "🎤 Voice note"
            latest.type == MessageType.STICKER -> "✨ Sticker"
            else -> latest.body
        }
        dao.updateConversationPreview(
            conversationId = conversationId,
            preview = preview,
            timestamp = latest?.createdAt ?: conv.lastMessageAt,
            incrementUnread = false,
        )
    }

    private fun deleteAttachmentFile(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching { File(path).delete() }
    }

    private fun saveDecryptedBytesToChatMedia(bytes: ByteArray, preferredName: String): String? {
        val mediaDir = File(context.filesDir, "chat_media").apply { mkdirs() }
        val safeName = preferredName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val destFile = File(mediaDir, "inet_${System.currentTimeMillis()}_$safeName")
        return runCatching {
            destFile.writeBytes(bytes)
            destFile.absolutePath
        }.getOrNull()
    }

    private fun compressImageForRelay(file: File): ByteArray? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        var sampleSize = 1
        while (bounds.outWidth / sampleSize > 1080 || bounds.outHeight / sampleSize > 1080) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val bitmap = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return null
        val baos = ByteArrayOutputStream()
        var quality = 82
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, baos)
        while (baos.size() > 540_000 && quality > 35) {
            baos.reset()
            quality -= 12
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, baos)
        }
        bitmap.recycle()
        baos.toByteArray()
    }.getOrNull()

    @Synchronized
    private fun recordSeenMessage(messageId: String): Boolean {
        if (seenMessageIds.contains(messageId)) return false
        seenMessageIds.add(messageId)
        if (seenMessageIds.size > 1000) {
            val iterator = seenMessageIds.iterator()
            if (iterator.hasNext()) {
                iterator.next()
                iterator.remove()
            }
        }
        return true
    }

    private data class CopiedMedia(
        val file: File,
        val displayName: String,
        val mimeType: String?,
    )

    private fun copyUriToChatMedia(uri: Uri, isImage: Boolean): CopiedMedia? {
        val cr = context.contentResolver
        var displayName = if (isImage) "photo_${System.currentTimeMillis()}.jpg" else "file_${System.currentTimeMillis()}"
        cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) {
                    cursor.getString(idx)?.takeIf { it.isNotBlank() }?.let { displayName = it }
                }
            }
        }
        val mimeType = cr.getType(uri)
        val mediaDir = File(context.filesDir, "chat_media").apply { mkdirs() }
        val safeName = displayName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val destFile = File(mediaDir, "tx_${System.currentTimeMillis()}_$safeName")
        return runCatching {
            cr.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output -> input.copyTo(output) }
            } ?: return null
            CopiedMedia(file = destFile, displayName = displayName, mimeType = mimeType)
        }.getOrNull()
    }

    private fun nearbyAadFor(
        conversation: ConversationEntity,
        localPeerUuid: String,
        messageId: String,
        suffix: String = "",
    ): String {
        return if (conversation.type == ConversationType.GROUP_ROOM) {
            "${conversation.conversationId}|$messageId$suffix"
        } else {
            val remoteId = conversation.peerUuid?.takeIf { it.isNotBlank() }
                ?: conversation.conversationId.removePrefix("dm_")
            canonicalDirectAad(localPeerUuid, remoteId, messageId, suffix)
        }
    }

    companion object {
        fun canonicalDirectAad(
            idA: String,
            idB: String,
            messageId: String,
            suffix: String = "",
        ): String {
            val pair = listOf(idA, idB).sorted()
            return "dm_${pair[0]}_${pair[1]}|$messageId$suffix"
        }
    }
}
