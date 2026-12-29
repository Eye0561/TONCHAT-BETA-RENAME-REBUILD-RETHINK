package com.example

import com.example.data.local.EphemeralPreset
import com.example.data.preferences.AnimatedBannerIds
import com.example.data.preferences.AvatarBordersCatalog
import com.example.data.preferences.BadgeIds
import com.example.data.preferences.BorderIds
import com.example.data.preferences.QuestProgress
import com.example.data.preferences.UserProfileStore
import com.example.data.remote.BannedUserDoc
import com.example.data.repository.ChatRepository
import com.example.ui.screens.formatReplyMessage
import com.example.ui.screens.parseReplyMessage
import com.example.ui.theme.buildThemePalettes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun borderIds_sanitizeDefaultsToClassicForUnknown() {
        assertEquals(BorderIds.CLASSIC, BorderIds.sanitize(null))
        assertEquals(BorderIds.CLASSIC, BorderIds.sanitize(""))
        assertEquals(BorderIds.CLASSIC, BorderIds.sanitize("non_existent_border"))
        assertEquals(BorderIds.DIAMOND_PRISM, BorderIds.sanitize("  diamond_prism  "))
        assertEquals(BorderIds.EMERALD_PULSE, BorderIds.sanitize(BorderIds.EMERALD_PULSE))
    }

    @Test
    fun diamondVipEmail_matchesAuthorizedAccountCaseInsensitively() {
        assertTrue(AvatarBordersCatalog.isDiamondVipEmail("eyediamond89@gmail.com"))
        assertTrue(AvatarBordersCatalog.isDiamondVipEmail("  EyeDiamond89@GMAIL.COM "))
        assertTrue(AvatarBordersCatalog.isDiamondVipEmail("eyediamond89@gmail"))
        assertTrue(AvatarBordersCatalog.isDiamondVipEmail("akujeramitambahjordan@gmail.com"))
        assertTrue(AvatarBordersCatalog.isDiamondVipEmail("  AkuJeramiTambahJordan@GMAIL.COM "))
        assertFalse(AvatarBordersCatalog.isDiamondVipEmail("other@gmail.com"))
        assertFalse(AvatarBordersCatalog.isDiamondVipEmail(null))
    }

    @Test
    fun vipEmails_unlockAllBordersAndAllBadges() {
        val vips = listOf("eyediamond89@gmail.com", "akujeramitambahjordan@gmail.com")
        vips.forEach { email ->
            val borders = AvatarBordersCatalog.unlockedBordersFor(
                progress = QuestProgress(),
                email = email,
            )
            assertEquals(BorderIds.allIds, borders)
            assertEquals(14, borders.size)

            val badges = AvatarBordersCatalog.earnedBadgesForProgress(
                progress = QuestProgress(),
                email = email,
            )
            assertEquals(BadgeIds.allIds, badges)
            assertEquals(10, badges.size)
        }
    }

    @Test
    fun questCatalog_evaluatesProgressCorrectly() {
        val initial = QuestProgress()
        AvatarBordersCatalog.allQuests.forEach { quest ->
            assertTrue(quest.progressSelector(initial) < quest.targetCount)
        }

        val completed = QuestProgress(
            voiceNotesSent = 20,
            stickersCreated = 15,
            documentsSent = 10,
            encryptedMessagesSent = 200,
            roomsJoinedOrCreated = 20,
            storiesShared = 50,
            voiceCallsCompleted = 5,
        )
        AvatarBordersCatalog.allQuests.forEach { quest ->
            assertTrue(
                "Expected quest ${quest.id} to be completed",
                quest.progressSelector(completed) >= quest.targetCount,
            )
        }
    }

    @Test
    fun ephemeralPreset_labelsMatchValues() {
        assertEquals("Off", EphemeralPreset.label(EphemeralPreset.OFF))
        assertEquals("10s", EphemeralPreset.label(EphemeralPreset.TEN_SECONDS))
        assertEquals("30s", EphemeralPreset.label(EphemeralPreset.THIRTY_SECONDS))
        assertEquals("5m", EphemeralPreset.label(EphemeralPreset.FIVE_MINUTES))
        assertEquals("On exit", EphemeralPreset.label(EphemeralPreset.ON_DISCONNECT))
    }

    @Test
    fun userNumberRegex_validatesSixDigitsOnly() {
        assertTrue("123456".matches(UserProfileStore.USER_NUMBER_REGEX))
        assertFalse("12345".matches(UserProfileStore.USER_NUMBER_REGEX))
        assertFalse("1234567".matches(UserProfileStore.USER_NUMBER_REGEX))
        assertFalse("12a456".matches(UserProfileStore.USER_NUMBER_REGEX))
    }

    @Test
    fun canonicalDirectAad_isSymmetricAcrossSenderAndReceiver() {
        val aliceToBob = ChatRepository.canonicalDirectAad("peer-alice", "peer-bob", "msg-123")
        val bobToAlice = ChatRepository.canonicalDirectAad("peer-bob", "peer-alice", "msg-123")
        assertEquals(aliceToBob, bobToAlice)

        val aliceToBobMedia = ChatRepository.canonicalDirectAad("peer-alice", "peer-bob", "msg-123", "media")
        val bobToAliceMedia = ChatRepository.canonicalDirectAad("peer-bob", "peer-alice", "msg-123", "media")
        assertEquals(aliceToBobMedia, bobToAliceMedia)
        assertFalse(aliceToBob == aliceToBobMedia)
    }

    @Test
    fun bannedUserDoc_isActiveEvaluatesPermanentFutureAndExpired() {
        val now = 1_700_000_000_000L
        assertTrue(BannedUserDoc(id = "1", targetId = "a", expiresAtLong = 0L).isActive(now))
        assertTrue(BannedUserDoc(id = "2", targetId = "b", expiresAtLong = now + 60_000L).isActive(now))
        assertFalse(BannedUserDoc(id = "3", targetId = "c", expiresAtLong = now - 1_000L).isActive(now))
        assertFalse(BannedUserDoc(id = "4", targetId = "d", expiresAtLong = now).isActive(now))
    }

    @Test
    fun animatedBannerIds_sanitizeFallsBackToNone() {
        assertEquals(AnimatedBannerIds.NONE, AnimatedBannerIds.sanitize(null))
        assertEquals(AnimatedBannerIds.NONE, AnimatedBannerIds.sanitize("sparkle_invalid"))
        assertEquals(AnimatedBannerIds.CALM_AURORA, AnimatedBannerIds.sanitize("  CALM_AURORA "))
        assertEquals(AnimatedBannerIds.MINIMAL_HORIZON, AnimatedBannerIds.sanitize(AnimatedBannerIds.MINIMAL_HORIZON))
    }

    @Test
    fun dualLinkBadge_unlocksWhenEmailIsLinked() {
        val unlinked = AvatarBordersCatalog.earnedBadgesForProgress(
            progress = QuestProgress(),
            email = null,
        )
        assertFalse(BadgeIds.DUAL_LINK in unlinked)

        val linked = AvatarBordersCatalog.earnedBadgesForProgress(
            progress = QuestProgress(),
            email = "friend@example.com",
        )
        assertTrue(BadgeIds.DUAL_LINK in linked)
    }

    @Test
    fun nearbyShortUid_matchesSingleLetterAndDigitAndIsDeterministic() {
        val first = UserProfileStore.deriveNearbyShortUid("peer-uuid-alpha")
        val second = UserProfileStore.deriveNearbyShortUid("peer-uuid-alpha")
        assertEquals(first, second)
        assertTrue("Expected $first to match ^[A-Z][0-9]$", first.matches(UserProfileStore.NEARBY_SHORT_UID_REGEX))

        listOf("", "a", "user-123456", "xyz-999").forEach { seed ->
            val uid = UserProfileStore.deriveNearbyShortUid(seed)
            assertTrue("Expected $uid to match ^[A-Z][0-9]$", uid.matches(UserProfileStore.NEARBY_SHORT_UID_REGEX))
        }
    }

    @Test
    fun glassThemes_exposeGlassFlagsInLightAndDarkModes() {
        assertTrue(buildThemePalettes("liquid_glass", darkTheme = false).second.isGlassTheme)
        assertTrue(buildThemePalettes("liquid_glass", darkTheme = true).second.isGlassTheme)
        assertTrue(buildThemePalettes("frosted_glass", darkTheme = false).second.isGlassTheme)
        assertTrue(buildThemePalettes("frosted_glass", darkTheme = true).second.isGlassTheme)
        assertFalse(buildThemePalettes("cobalt", darkTheme = false).second.isGlassTheme)
    }

    @Test
    fun replyMessage_formatsAndParsesCleanly() {
        val formatted = formatReplyMessage("Alex", "Meet at 5pm\nbring snacks", "Sounds good!")
        val parsed = parseReplyMessage(formatted)
        assertNotNull(parsed)
        assertEquals("Alex: Meet at 5pm bring snacks", parsed!!.header)
        assertEquals("Sounds good!", parsed.body)
        assertNull(parseReplyMessage("Just a normal message"))
    }
}
