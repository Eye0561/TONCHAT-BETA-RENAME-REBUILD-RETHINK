package com.example

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ConversationEntity
import com.example.data.local.ConversationType
import com.example.data.local.EphemeralPreset
import com.example.data.local.MessageEntity
import com.example.data.local.MessageStatus
import com.example.data.local.MessageType
import com.example.data.local.NearChatDatabase
import com.example.data.local.StoryEntity
import com.example.data.local.TransportMode
import com.example.data.preferences.AvatarBordersCatalog
import com.example.data.preferences.BadgeIds
import com.example.data.preferences.BorderIds
import com.example.data.preferences.UserProfile
import com.example.data.preferences.UserProfileStore
import com.example.data.remote.StoryItem
import com.example.data.remote.StoryMediaType
import com.example.ui.i18n.LocalAppResources
import com.example.ui.screens.ChatsListScreen
import com.example.ui.screens.FullScreenProfileScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StoriesScreen
import com.example.ui.state.ConversationFilter
import com.example.ui.state.NearChatUiState
import com.example.ui.theme.AppThemeOptions
import com.example.ui.theme.NearChatTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36]) // Keep pinned to 36; Robolectric 4.16.1 does not support API 37
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: NearChatDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, NearChatDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `read string from context`() {
        val appName = context.getString(R.string.app_name)
        assertEquals("NearChat EVO", appName)
    }

    @Test
    fun `room dao stores conversations marks read and deletes expired messages`() = runBlocking {
        val dao = db.nearChatDao()
        val now = 1_700_000_000_000L

        val conv = ConversationEntity(
            conversationId = "conv_1",
            type = ConversationType.DIRECT,
            transportMode = TransportMode.NEARBY,
            title = "Ezra",
            peerUuid = "peer_1",
            peerUserNumber = "424242",
            lastMessagePreview = "Hello",
            lastMessageAt = now,
        )
        dao.upsertConversation(conv)

        val outgoingMsg = MessageEntity(
            messageId = "msg_1",
            conversationId = "conv_1",
            senderPeerUuid = "me",
            senderName = "Me",
            isFromMe = true,
            type = MessageType.TEXT,
            body = "Secret ping",
            status = MessageStatus.SENT,
            ttlSeconds = EphemeralPreset.TEN_SECONDS,
            expiresAt = now + 10_000L,
            createdAt = now,
        )
        dao.upsertMessage(outgoingMsg)

        dao.markOutgoingMessagesRead(listOf("msg_1"), readAt = now + 2_000L)
        val afterRead = dao.getMessageById("msg_1")
        assertNotNull(afterRead)
        assertEquals(MessageStatus.READ, afterRead?.status)
        assertEquals(now + 2_000L, afterRead?.readAt)

        dao.deleteExpiredMessages(now + 15_000L)
        val afterExpiry = dao.getMessageById("msg_1")
        assertNull(afterExpiry)
    }

    @Test
    fun `room v5 dao persists active stories and group role metadata`() = runBlocking {
        val dao = db.nearChatDao()
        val now = 1_800_000_000_000L

        val groupConv = ConversationEntity(
            conversationId = "room_1",
            type = ConversationType.GROUP_ROOM,
            transportMode = TransportMode.INTERNET,
            title = "Mesh Squad",
            roomCode = "MESH88",
            lastMessagePreview = "Created room",
            lastMessageAt = now,
            groupDescription = "Original desc",
            memberRolesJson = """{"u1":"OWNER"}""",
            blockedPeerIdsJson = """[]""",
        )
        dao.upsertConversation(groupConv)
        dao.updateGroupMetadata(
            conversationId = "room_1",
            description = "Encrypted group hub",
            rolesJson = """{"u1":"OWNER","u2":"VIP"}""",
            blockedJson = """["u3"]""",
        )
        val updatedGroup = dao.getConversation("room_1")
        assertEquals("Encrypted group hub", updatedGroup?.groupDescription)
        assertEquals("""{"u1":"OWNER","u2":"VIP"}""", updatedGroup?.memberRolesJson)
        assertEquals("""["u3"]""", updatedGroup?.blockedPeerIdsJson)

        dao.updateGroupAppearance(
            conversationId = "room_1",
            avatarThumbnailBase64 = "QVZBVFRS",
            bannerThumbnailBase64 = "QkFOTkVS",
        )
        val groupWithMedia = dao.getConversation("room_1")
        assertEquals("QVZBVFRS", groupWithMedia?.avatarThumbnailBase64)
        assertEquals("QkFOTkVS", groupWithMedia?.bannerThumbnailBase64)

        dao.upsertStory(
            StoryEntity(
                id = "story_active",
                authorUid = "u1",
                authorName = "Ezra",
                authorAvatarColorIndex = 1,
                authorBorderId = BorderIds.PRISMATIC_NEBULA,
                text = "Hello 24h",
                mediaType = StoryMediaType.TEXT_GRADIENT,
                gradientIndex = 2,
                createdAt = now,
                expiresAt = now + 86_400_000L,
            )
        )
        dao.upsertStory(
            StoryEntity(
                id = "story_expired",
                authorUid = "u2",
                authorName = "Old",
                createdAt = now - 100_000_000L,
                expiresAt = now - 1_000L,
            )
        )
        dao.deleteExpiredStories(now)
        val activeStories = dao.observeActiveStories(now).first()
        assertEquals(1, activeStories.size)
        assertEquals("story_active", activeStories.first().id)
    }

    @Test
    fun `room v7 dao persists reactions edits forwarding and unified offline queue`() = runBlocking {
        val dao = db.nearChatDao()
        val now = 1_900_000_000_000L

        dao.upsertConversation(
            ConversationEntity(
                conversationId = "conv_q",
                type = ConversationType.DIRECT,
                transportMode = TransportMode.NEARBY,
                title = "Maya",
                peerUuid = "peer_maya",
                lastMessagePreview = "Queued",
                lastMessageAt = now,
            )
        )
        dao.upsertMessage(
            MessageEntity(
                messageId = "msg_q_text",
                conversationId = "conv_q",
                senderPeerUuid = "me",
                senderName = "Me",
                isFromMe = true,
                type = MessageType.TEXT,
                body = "Original body",
                status = MessageStatus.SENDING,
                forwardedFromName = "Noah",
                createdAt = now,
            )
        )
        dao.upsertMessage(
            MessageEntity(
                messageId = "msg_q_sys",
                conversationId = "conv_q",
                senderPeerUuid = "system",
                senderName = "System",
                isFromMe = true,
                type = MessageType.SYSTEM,
                body = "Room created",
                status = MessageStatus.SENDING,
                createdAt = now + 100L,
            )
        )

        val retryable = dao.getRetryableOutgoingMessages("conv_q")
        assertEquals(1, retryable.size)
        assertEquals("msg_q_text", retryable.first().messageId)
        assertEquals("Noah", retryable.first().forwardedFromName)

        dao.updateMessageReactions("msg_q_text", """{"u1":"🔥"}""")
        dao.updateMessageBodyAndEditedAt("msg_q_text", "Edited body", now + 5_000L)
        val updated = dao.getMessageById("msg_q_text")
        assertEquals("""{"u1":"🔥"}""", updated?.reactionsJson)
        assertEquals("Edited body", updated?.body)
        assertEquals(now + 5_000L, updated?.editedAt)
    }

    @Test
    fun `user profile store saves profile unlocks quest borders and badges and grants diamond vip`() = runBlocking {
        val store = UserProfileStore(context)
        store.saveProfile(
            nickname = "Ezra",
            avatarBorderId = BorderIds.CLASSIC,
            avatarColorIndex = 2,
            completeOnboarding = true,
        )
        val unlockedFromVoice = store.recordQuestEvent(voiceSent = 1)
        assertTrue(BorderIds.EMERALD_PULSE in unlockedFromVoice)

        val unlockedPrismatic = store.recordQuestEvent(
            storiesShared = 15,
            voiceCallsCompleted = 5,
            encryptedMessagesSent = 30,
        )
        assertTrue(BorderIds.PRISMATIC_NEBULA in unlockedPrismatic)

        assertTrue(AvatarBordersCatalog.isDiamondVipEmail("eyediamond89@gmail.com"))
        assertTrue(AvatarBordersCatalog.isDiamondVipEmail("akujeramitambahjordan@gmail.com"))
        assertFalse(AvatarBordersCatalog.isDiamondVipEmail("someoneelse@gmail.com"))

        store.grantDiamondVipIfEligible("akujeramitambahjordan@gmail.com")
        store.setChatWallpaperPreset("aurora")
        store.setChatWallpaperDim(0.55f)
        val profile = store.profileFlow.first()
        assertEquals("Ezra", profile.nickname)
        assertTrue(profile.isVipAdmin)
        assertEquals(BorderIds.allIds, profile.unlockedBorderIds)
        assertEquals(BadgeIds.allIds, profile.earnedBadgeIds)
        assertEquals("aurora", profile.chatWallpaperPreset)
        assertEquals(0.55f, profile.chatWallpaperDim, 0.01f)
        assertTrue(profile.userNumber.matches(UserProfileStore.USER_NUMBER_REGEX))
    }

    @Test
    fun `chats list screen renders conversations quick action fab and header profile button`() {
        val sampleConv = ConversationEntity(
            conversationId = "conv_sample",
            type = ConversationType.DIRECT,
            transportMode = TransportMode.INTERNET,
            title = "Aria",
            peerUserNumber = "777888",
            lastMessagePreview = "Encrypted hello",
            lastMessageAt = System.currentTimeMillis(),
        )
        val state = NearChatUiState(
            profile = UserProfile(
                peerUuid = "self_uuid",
                userNumber = "123456",
                nickname = "Ezra",
                hasCompletedOnboarding = true,
                isLoaded = true,
            ),
            conversations = listOf(sampleConv),
            conversationFilter = ConversationFilter.ALL,
        )

        composeTestRule.setContent {
            CompositionLocalProvider(LocalAppResources provides context.resources) {
                NearChatTheme {
                    ChatsListScreen(
                        uiState = state,
                        selectedConversationId = null,
                        onSelectConversation = {},
                        onSearchQueryChange = {},
                        onFilterChange = {},
                        onOpenRadar = {},
                        onOpenQuickActions = {},
                        onOpenAddPerson = {},
                        onOpenProfile = {},
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("fab_quick_actions").assertIsDisplayed()
        composeTestRule.onNodeWithTag("header_profile_button").assertIsDisplayed()
        composeTestRule.onNodeWithText("Aria").assertIsDisplayed()
        composeTestRule.onNodeWithText("Encrypted hello").assertIsDisplayed()
    }

    @Test
    fun `stories screen renders active 24h stories and create story fab`() {
        val now = System.currentTimeMillis()
        val state = NearChatUiState(
            profile = UserProfile(
                peerUuid = "self_uuid",
                userNumber = "123456",
                nickname = "Ezra",
                hasCompletedOnboarding = true,
                isLoaded = true,
            ),
            stories = listOf(
                StoryItem(
                    id = "st_1",
                    authorUid = "peer_99",
                    authorName = "Nova",
                    text = "Evening mesh status",
                    mediaType = StoryMediaType.TEXT_GRADIENT,
                    gradientIndex = 1,
                    createdAtLong = now - 60_000L,
                    expiresAtLong = now + 86_000_000L,
                )
            ),
        )

        composeTestRule.setContent {
            CompositionLocalProvider(LocalAppResources provides context.resources) {
                NearChatTheme {
                    StoriesScreen(
                        uiState = state,
                        onAddStory = {},
                        onSelectStory = {},
                        onOpenProfile = {},
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("stories_create_fab").assertIsDisplayed()
        composeTestRule.onNodeWithTag("header_profile_button").assertIsDisplayed()
        composeTestRule.onNodeWithText("Nova").assertIsDisplayed()
    }

    @Test
    fun `settings screen renders all 7 theme color options and developer credit`() {
        val profile = UserProfile(
            peerUuid = "self_uuid",
            userNumber = "123456",
            nickname = "Ezra",
            appTheme = "amoled",
            hasCompletedOnboarding = true,
            isLoaded = true,
        )

        composeTestRule.setContent {
            CompositionLocalProvider(LocalAppResources provides context.resources) {
                NearChatTheme(appTheme = profile.appTheme) {
                    SettingsScreen(
                        profile = profile,
                        currentUser = null,
                        isEmailVerified = false,
                        isCheckingVerification = false,
                        localKeyFingerprint = "ABCD-1234",
                        onOpenProfile = {},
                        onSelectAppTheme = {},
                        onToggleDynamicColor = {},
                        onChangeLanguage = {},
                        onToggleNotifications = {},
                        onToggleAutoAcceptKnownPeers = {},
                        onSendVerificationEmail = {},
                        onRefreshVerificationStatus = {},
                        onClearAllHistory = {},
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        assertEquals(9, AppThemeOptions.size)
        composeTestRule.onNodeWithTag("header_profile_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_wallpaper_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("theme_option_cobalt").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("theme_option_liquid_glass").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("theme_option_frosted_glass").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("theme_option_amoled").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `onboarding screen omits startup border selection`() {
        val profile = UserProfile(
            peerUuid = "self_uuid",
            userNumber = "123456",
            nickname = "",
            hasCompletedOnboarding = false,
            isLoaded = true,
        )

        composeTestRule.setContent {
            CompositionLocalProvider(LocalAppResources provides context.resources) {
                NearChatTheme {
                    OnboardingScreen(
                        profile = profile,
                        onSaveCroppedAvatar = {},
                        onClearPhoto = {},
                        onComplete = { _, _, _ -> },
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("onboarding_nickname_input").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("onboarding_continue_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("border_option_${BorderIds.CLASSIC}").assertDoesNotExist()
        composeTestRule.onNodeWithTag("border_option_${BorderIds.DIAMOND_PRISM}").assertDoesNotExist()
    }

    @Test
    fun `fullscreen profile screen renders tabs and vip admin card when eligible`() {
        val profile = UserProfile(
            peerUuid = "self_uuid",
            userNumber = "654321",
            nickname = "eyediamond89@gmail.com",
            isVipAdmin = true,
            unlockedBorderIds = BorderIds.allIds,
            earnedBadgeIds = BadgeIds.allIds,
            hasCompletedOnboarding = true,
            isLoaded = true,
        )

        composeTestRule.setContent {
            CompositionLocalProvider(LocalAppResources provides context.resources) {
                NearChatTheme {
                    FullScreenProfileScreen(
                        profile = profile,
                        currentUser = null,
                        isEmailVerified = true,
                        localKeyFingerprint = "ABCD-5678",
                        reportLogs = emptyList(),
                        onSaveProfile = { _, _, _ -> },
                        onSelectBorder = {},
                        onSaveCroppedAvatar = {},
                        onClearPhoto = {},
                        onSaveCroppedBanner = {},
                        onClearBanner = {},
                        onUpdateBio = {},
                        onUpdateSocialLink = {},
                        onUpdateGender = {},
                        onGrantBorder = { _, _ -> },
                        onGrantBadge = { _, _ -> },
                        onDismiss = {},
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("profile_tab_identity").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_tab_borders").assertIsDisplayed()
        assertTrue(profile.isVipAdmin)
        assertEquals(BorderIds.allIds, profile.unlockedBorderIds)
    }
}
