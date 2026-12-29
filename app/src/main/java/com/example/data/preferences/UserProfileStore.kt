package com.example.data.preferences

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.net.Uri
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.SecureRandom
import java.util.UUID

private val Context.profileDataStore: DataStore<Preferences> by preferencesDataStore(name = "nearchat_profile")

data class CustomStickerItem(
    val id: String,
    val filePath: String,
    val label: String,
    val isCircle: Boolean,
    val createdAt: Long,
)

data class UserProfile(
    val peerUuid: String = "",
    val userNumber: String = "",
    val nearbyShortUid: String = "",
    val nickname: String = "",
    val bio: String = "",
    val socialLink: String = "",
    val gender: String = "Prefer not to say",
    val appTheme: String = "cobalt",
    val avatarEmoji: String = "",
    val avatarColorIndex: Int = 0,
    val avatarBorderId: String = BorderIds.CLASSIC,
    val unlockedBorderIds: Set<String> = setOf(BorderIds.CLASSIC),
    val earnedBadgeIds: Set<String> = setOf(BadgeIds.OG_PIONEER),
    val avatarPhotoPath: String? = null,
    val avatarThumbnailBase64: String? = null,
    val bannerPhotoPath: String? = null,
    val bannerThumbnailBase64: String? = null,
    val animatedBannerStyle: String = AnimatedBannerIds.NONE,
    val chatWallpaperPath: String? = null,
    val chatWallpaperPreset: String = "none",
    val chatWallpaperDim: Float = 0.35f,
    val isVipAdmin: Boolean = false,
    val questProgress: QuestProgress = QuestProgress(),
    val dynamicColor: Boolean = false,
    val autoAcceptKnownPeers: Boolean = false,
    val appLanguageTag: String = "",
    val notificationsEnabled: Boolean = true,
    val hasCompletedOnboarding: Boolean = false,
    val isLoaded: Boolean = false,
)

class UserProfileStore(private val context: Context) {

    private val secureRandom = SecureRandom()

    private object Keys {
        val PEER_UUID = stringPreferencesKey("peer_uuid")
        val USER_NUMBER = stringPreferencesKey("user_number")
        val NEARBY_SHORT_UID = stringPreferencesKey("nearby_short_uid")
        val NICKNAME = stringPreferencesKey("nickname")
        val BIO = stringPreferencesKey("user_bio")
        val SOCIAL_LINK = stringPreferencesKey("user_social_link")
        val GENDER = stringPreferencesKey("user_gender")
        val AVATAR_EMOJI = stringPreferencesKey("avatar_emoji")
        val AVATAR_COLOR_INDEX = intPreferencesKey("avatar_color_index")
        val AVATAR_BORDER_ID = stringPreferencesKey("avatar_border_id")
        val UNLOCKED_BORDERS = stringSetPreferencesKey("unlocked_borders")
        val UNLOCKED_BADGES = stringSetPreferencesKey("unlocked_badges")
        val USER_EMAIL_HINT = stringPreferencesKey("user_email_hint")
        val AVATAR_PHOTO_PATH = stringPreferencesKey("avatar_photo_path")
        val AVATAR_THUMB_B64 = stringPreferencesKey("avatar_thumb_b64")
        val BANNER_PHOTO_PATH = stringPreferencesKey("banner_photo_path")
        val BANNER_THUMB_B64 = stringPreferencesKey("banner_thumb_b64")
        val ANIMATED_BANNER_STYLE = stringPreferencesKey("animated_banner_style")
        val QUEST_VOICE_SENT = intPreferencesKey("quest_voice_sent")
        val QUEST_STICKERS_CREATED = intPreferencesKey("quest_stickers_created")
        val QUEST_DOCS_SENT = intPreferencesKey("quest_docs_sent")
        val QUEST_MSGS_SENT = intPreferencesKey("quest_msgs_sent")
        val QUEST_ROOMS = intPreferencesKey("quest_rooms")
        val QUEST_STORIES = intPreferencesKey("quest_stories")
        val QUEST_CALLS = intPreferencesKey("quest_calls")
        val VIP_DIAMOND_APPLIED = booleanPreferencesKey("vip_diamond_applied")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val AUTO_ACCEPT_KNOWN = booleanPreferencesKey("auto_accept_known")
        val APP_LANGUAGE_TAG = stringPreferencesKey("app_language_tag")
        val APP_THEME = stringPreferencesKey("app_theme")
        val CHAT_WALLPAPER_PATH = stringPreferencesKey("chat_wallpaper_path")
        val CHAT_WALLPAPER_PRESET = stringPreferencesKey("chat_wallpaper_preset")
        val CHAT_WALLPAPER_DIM = floatPreferencesKey("chat_wallpaper_dim")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
    }

    val profileFlow: Flow<UserProfile> = context.profileDataStore.data.map { prefs ->
        val progress = QuestProgress(
            voiceNotesSent = prefs[Keys.QUEST_VOICE_SENT] ?: 0,
            stickersCreated = prefs[Keys.QUEST_STICKERS_CREATED] ?: 0,
            documentsSent = prefs[Keys.QUEST_DOCS_SENT] ?: 0,
            encryptedMessagesSent = prefs[Keys.QUEST_MSGS_SENT] ?: 0,
            roomsJoinedOrCreated = prefs[Keys.QUEST_ROOMS] ?: 0,
            storiesShared = prefs[Keys.QUEST_STORIES] ?: 0,
            voiceCallsCompleted = prefs[Keys.QUEST_CALLS] ?: 0,
        )
        val emailHint = prefs[Keys.USER_EMAIL_HINT]
        val isVip = AvatarBordersCatalog.isDiamondVipEmail(emailHint)
        val storedUnlocked = prefs[Keys.UNLOCKED_BORDERS].orEmpty()
        val computedUnlocked = AvatarBordersCatalog.unlockedBordersFor(
            progress = progress,
            email = emailHint,
            storedGrants = storedUnlocked,
        )
        val storedBadges = prefs[Keys.UNLOCKED_BADGES].orEmpty()
        val computedBadges = AvatarBordersCatalog.earnedBadgesForProgress(
            progress = progress,
            email = emailHint,
            storedGrants = storedBadges,
        )
        val selectedBorder = BorderIds.sanitize(prefs[Keys.AVATAR_BORDER_ID])
        val effectiveBorder = if (selectedBorder in computedUnlocked) selectedBorder else BorderIds.CLASSIC

        val rawPeerUuid = prefs[Keys.PEER_UUID].orEmpty()
        val rawUserNumber = prefs[Keys.USER_NUMBER].orEmpty()
        val nearbyShortUid = prefs[Keys.NEARBY_SHORT_UID]
            ?.takeIf { it.matches(NEARBY_SHORT_UID_REGEX) }
            ?: if (rawPeerUuid.isNotBlank() || rawUserNumber.isNotBlank()) {
                deriveNearbyShortUid(rawPeerUuid.ifBlank { rawUserNumber })
            } else {
                ""
            }

        UserProfile(
            peerUuid = rawPeerUuid,
            userNumber = rawUserNumber,
            nearbyShortUid = nearbyShortUid,
            nickname = prefs[Keys.NICKNAME].orEmpty(),
            bio = prefs[Keys.BIO].orEmpty(),
            socialLink = prefs[Keys.SOCIAL_LINK].orEmpty(),
            gender = prefs[Keys.GENDER] ?: "Prefer not to say",
            appTheme = prefs[Keys.APP_THEME] ?: "cobalt",
            avatarEmoji = prefs[Keys.AVATAR_EMOJI].orEmpty(),
            avatarColorIndex = prefs[Keys.AVATAR_COLOR_INDEX] ?: 0,
            avatarBorderId = effectiveBorder,
            unlockedBorderIds = computedUnlocked,
            earnedBadgeIds = computedBadges,
            avatarPhotoPath = prefs[Keys.AVATAR_PHOTO_PATH],
            avatarThumbnailBase64 = prefs[Keys.AVATAR_THUMB_B64],
            bannerPhotoPath = prefs[Keys.BANNER_PHOTO_PATH],
            bannerThumbnailBase64 = prefs[Keys.BANNER_THUMB_B64],
            animatedBannerStyle = AnimatedBannerIds.sanitize(prefs[Keys.ANIMATED_BANNER_STYLE]),
            chatWallpaperPath = prefs[Keys.CHAT_WALLPAPER_PATH],
            chatWallpaperPreset = prefs[Keys.CHAT_WALLPAPER_PRESET] ?: "none",
            chatWallpaperDim = (prefs[Keys.CHAT_WALLPAPER_DIM] ?: 0.35f).coerceIn(0.10f, 0.80f),
            isVipAdmin = isVip,
            questProgress = progress,
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
            autoAcceptKnownPeers = prefs[Keys.AUTO_ACCEPT_KNOWN] ?: false,
            appLanguageTag = prefs[Keys.APP_LANGUAGE_TAG].orEmpty(),
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            hasCompletedOnboarding = prefs[Keys.ONBOARDING_DONE] ?: false,
            isLoaded = true,
        )
    }

    suspend fun ensurePeerUuid(): String {
        val existing = context.profileDataStore.data.first()[Keys.PEER_UUID]
        if (!existing.isNullOrBlank()) return existing
        val generated = UUID.randomUUID().toString()
        context.profileDataStore.edit { prefs ->
            if (prefs[Keys.PEER_UUID].isNullOrBlank()) {
                prefs[Keys.PEER_UUID] = generated
            }
        }
        return generated
    }

    suspend fun ensureUserNumber(): String {
        val existing = context.profileDataStore.data.first()[Keys.USER_NUMBER]
        if (!existing.isNullOrBlank() && existing.matches(USER_NUMBER_REGEX)) {
            return existing
        }
        val generated = generateRandomSixDigitNumber()
        context.profileDataStore.edit { prefs ->
            val current = prefs[Keys.USER_NUMBER]
            if (current.isNullOrBlank() || !current.matches(USER_NUMBER_REGEX)) {
                prefs[Keys.USER_NUMBER] = generated
            }
        }
        return context.profileDataStore.data.first()[Keys.USER_NUMBER] ?: generated
    }

    suspend fun updateUserNumber(newNumber: String) {
        if (!newNumber.matches(USER_NUMBER_REGEX)) return
        context.profileDataStore.edit { prefs ->
            prefs[Keys.USER_NUMBER] = newNumber
        }
    }

    fun generateRandomSixDigitNumber(): String {
        return (100_000 + secureRandom.nextInt(900_000)).toString()
    }

    fun generateNearbyShortUid(): String {
        val letter = ('A' + secureRandom.nextInt(26))
        val digit = secureRandom.nextInt(10)
        return "$letter$digit"
    }

    suspend fun ensureNearbyShortUid(): String {
        val prefs = context.profileDataStore.data.first()
        val existing = prefs[Keys.NEARBY_SHORT_UID]
        if (!existing.isNullOrBlank() && existing.matches(NEARBY_SHORT_UID_REGEX)) {
            return existing
        }
        val seed = prefs[Keys.PEER_UUID].orEmpty().ifBlank { prefs[Keys.USER_NUMBER].orEmpty() }
        val generated = if (seed.isNotBlank()) deriveNearbyShortUid(seed) else generateNearbyShortUid()
        context.profileDataStore.edit { p ->
            val current = p[Keys.NEARBY_SHORT_UID]
            if (current.isNullOrBlank() || !current.matches(NEARBY_SHORT_UID_REGEX)) {
                p[Keys.NEARBY_SHORT_UID] = generated
            }
        }
        return context.profileDataStore.data.first()[Keys.NEARBY_SHORT_UID] ?: generated
    }

    suspend fun saveProfile(
        nickname: String,
        avatarBorderId: String,
        avatarColorIndex: Int,
        completeOnboarding: Boolean = true,
    ) {
        val uuid = ensurePeerUuid()
        val number = ensureUserNumber()
        val shortNearby = ensureNearbyShortUid()
        val cleanBorder = BorderIds.sanitize(avatarBorderId)
        context.profileDataStore.edit { prefs ->
            prefs[Keys.PEER_UUID] = uuid
            prefs[Keys.USER_NUMBER] = number
            prefs[Keys.NEARBY_SHORT_UID] = shortNearby
            prefs[Keys.NICKNAME] = nickname.trim().take(28)
            prefs[Keys.AVATAR_EMOJI] = ""
            prefs[Keys.AVATAR_COLOR_INDEX] = avatarColorIndex.coerceIn(0, 7)
            val isVip = AvatarBordersCatalog.isDiamondVipEmail(prefs[Keys.USER_EMAIL_HINT])
            val unlocked = prefs[Keys.UNLOCKED_BORDERS].orEmpty() + BorderIds.CLASSIC
            if (isVip || cleanBorder in unlocked) {
                prefs[Keys.AVATAR_BORDER_ID] = cleanBorder
            }
            if (completeOnboarding) {
                prefs[Keys.ONBOARDING_DONE] = true
            }
        }
    }

    suspend fun selectAvatarBorder(borderId: String): Boolean {
        val clean = BorderIds.sanitize(borderId)
        var applied = false
        context.profileDataStore.edit { prefs ->
            val isVip = AvatarBordersCatalog.isDiamondVipEmail(prefs[Keys.USER_EMAIL_HINT])
            val currentUnlocked = prefs[Keys.UNLOCKED_BORDERS].orEmpty() + BorderIds.CLASSIC
            if (isVip || clean in currentUnlocked) {
                prefs[Keys.AVATAR_BORDER_ID] = clean
                applied = true
            }
        }
        return applied
    }

    suspend fun grantDiamondVipIfEligible(email: String?) {
        val normalizedEmail = email?.trim()?.lowercase().orEmpty()
        if (normalizedEmail.isNotBlank()) {
            context.profileDataStore.edit { prefs ->
                prefs[Keys.USER_EMAIL_HINT] = normalizedEmail
                prefs[Keys.UNLOCKED_BADGES] = prefs[Keys.UNLOCKED_BADGES].orEmpty() + BadgeIds.DUAL_LINK
            }
        }
        if (!AvatarBordersCatalog.isDiamondVipEmail(email)) return
        context.profileDataStore.edit { prefs ->
            email?.let { prefs[Keys.USER_EMAIL_HINT] = it.trim().lowercase() }
            val unlocked = prefs[Keys.UNLOCKED_BORDERS].orEmpty() + BorderIds.allIds
            prefs[Keys.UNLOCKED_BORDERS] = unlocked
            val badges = prefs[Keys.UNLOCKED_BADGES].orEmpty() + BadgeIds.allIds
            prefs[Keys.UNLOCKED_BADGES] = badges
            if (prefs[Keys.VIP_DIAMOND_APPLIED] != true) {
                prefs[Keys.AVATAR_BORDER_ID] = BorderIds.DIAMOND_PRISM
                prefs[Keys.VIP_DIAMOND_APPLIED] = true
            }
        }
    }

    suspend fun grantBorderLocally(borderId: String) {
        val clean = BorderIds.sanitize(borderId)
        context.profileDataStore.edit { prefs ->
            val current = prefs[Keys.UNLOCKED_BORDERS].orEmpty() + BorderIds.CLASSIC + clean
            prefs[Keys.UNLOCKED_BORDERS] = current
        }
    }

    suspend fun grantBadgeLocally(badgeId: String) {
        val clean = badgeId.trim()
        if (clean !in BadgeIds.allIds) return
        context.profileDataStore.edit { prefs ->
            val current = prefs[Keys.UNLOCKED_BADGES].orEmpty() + clean
            prefs[Keys.UNLOCKED_BADGES] = current
        }
    }

    suspend fun restoreRemoteProfile(
        remoteNickname: String?,
        remoteAvatarThumb: String?,
        remoteBannerThumb: String?,
        remoteBio: String?,
        remoteSocialLink: String?,
        remoteGender: String?,
        remoteBorderId: String?,
        remoteColorIndex: Int?,
        remoteUserNumber: String?,
        remoteBadges: Set<String>?,
        remoteAnimatedBannerStyle: String? = null,
    ) = withContext(Dispatchers.IO) {
        var localAvatarPath: String? = null
        if (!remoteAvatarThumb.isNullOrBlank()) {
            runCatching {
                val bytes = Base64.decode(remoteAvatarThumb, Base64.DEFAULT)
                val avatarDir = File(context.filesDir, "avatars").apply { mkdirs() }
                val targetFile = File(avatarDir, "my_avatar_remote.jpg")
                targetFile.writeBytes(bytes)
                localAvatarPath = targetFile.absolutePath
            }
        }
        var localBannerPath: String? = null
        if (!remoteBannerThumb.isNullOrBlank()) {
            runCatching {
                val bytes = Base64.decode(remoteBannerThumb, Base64.DEFAULT)
                val bannerDir = File(context.filesDir, "banners").apply { mkdirs() }
                val targetFile = File(bannerDir, "my_banner_remote.jpg")
                targetFile.writeBytes(bytes)
                localBannerPath = targetFile.absolutePath
            }
        }

        context.profileDataStore.edit { prefs ->
            if (!remoteNickname.isNullOrBlank()) prefs[Keys.NICKNAME] = remoteNickname.trim().take(28)
            if (!remoteAvatarThumb.isNullOrBlank()) {
                prefs[Keys.AVATAR_THUMB_B64] = remoteAvatarThumb
                localAvatarPath?.let { prefs[Keys.AVATAR_PHOTO_PATH] = it }
            }
            if (!remoteBannerThumb.isNullOrBlank()) {
                prefs[Keys.BANNER_THUMB_B64] = remoteBannerThumb
                localBannerPath?.let { prefs[Keys.BANNER_PHOTO_PATH] = it }
            }
            if (!remoteAnimatedBannerStyle.isNullOrBlank()) {
                prefs[Keys.ANIMATED_BANNER_STYLE] = AnimatedBannerIds.sanitize(remoteAnimatedBannerStyle)
            }
            if (!remoteBio.isNullOrBlank()) prefs[Keys.BIO] = remoteBio.trim().take(160)
            if (!remoteSocialLink.isNullOrBlank()) prefs[Keys.SOCIAL_LINK] = remoteSocialLink.trim().take(120)
            if (!remoteGender.isNullOrBlank()) prefs[Keys.GENDER] = remoteGender.trim().take(32)
            if (!remoteBorderId.isNullOrBlank()) {
                val cleanBorder = BorderIds.sanitize(remoteBorderId)
                prefs[Keys.AVATAR_BORDER_ID] = cleanBorder
                prefs[Keys.UNLOCKED_BORDERS] = prefs[Keys.UNLOCKED_BORDERS].orEmpty() + BorderIds.CLASSIC + cleanBorder
            }
            if (remoteColorIndex != null) prefs[Keys.AVATAR_COLOR_INDEX] = remoteColorIndex.coerceIn(0, 7)
            if (!remoteUserNumber.isNullOrBlank() && remoteUserNumber.matches(USER_NUMBER_REGEX)) {
                prefs[Keys.USER_NUMBER] = remoteUserNumber
            }
            if (!remoteBadges.isNullOrEmpty()) {
                val current = prefs[Keys.UNLOCKED_BADGES].orEmpty() + remoteBadges
                prefs[Keys.UNLOCKED_BADGES] = current
            }
        }
    }

    suspend fun recordQuestEvent(
        voiceSent: Int = 0,
        stickersCreated: Int = 0,
        documentsSent: Int = 0,
        encryptedMessagesSent: Int = 0,
        roomsJoinedOrCreated: Int = 0,
        storiesShared: Int = 0,
        voiceCallsCompleted: Int = 0,
    ): List<String> {
        val newlyUnlocked = mutableListOf<String>()
        context.profileDataStore.edit { prefs ->
            val prevVoice = prefs[Keys.QUEST_VOICE_SENT] ?: 0
            val prevStickers = prefs[Keys.QUEST_STICKERS_CREATED] ?: 0
            val prevDocs = prefs[Keys.QUEST_DOCS_SENT] ?: 0
            val prevMsgs = prefs[Keys.QUEST_MSGS_SENT] ?: 0
            val prevRooms = prefs[Keys.QUEST_ROOMS] ?: 0
            val prevStories = prefs[Keys.QUEST_STORIES] ?: 0
            val prevCalls = prefs[Keys.QUEST_CALLS] ?: 0

            val newProgress = QuestProgress(
                voiceNotesSent = prevVoice + voiceSent,
                stickersCreated = prevStickers + stickersCreated,
                documentsSent = prevDocs + documentsSent,
                encryptedMessagesSent = prevMsgs + encryptedMessagesSent,
                roomsJoinedOrCreated = prevRooms + roomsJoinedOrCreated,
                storiesShared = prevStories + storiesShared,
                voiceCallsCompleted = prevCalls + voiceCallsCompleted,
            )

            prefs[Keys.QUEST_VOICE_SENT] = newProgress.voiceNotesSent
            prefs[Keys.QUEST_STICKERS_CREATED] = newProgress.stickersCreated
            prefs[Keys.QUEST_DOCS_SENT] = newProgress.documentsSent
            prefs[Keys.QUEST_MSGS_SENT] = newProgress.encryptedMessagesSent
            prefs[Keys.QUEST_ROOMS] = newProgress.roomsJoinedOrCreated
            prefs[Keys.QUEST_STORIES] = newProgress.storiesShared
            prefs[Keys.QUEST_CALLS] = newProgress.voiceCallsCompleted

            val currentUnlocked = (prefs[Keys.UNLOCKED_BORDERS].orEmpty() + BorderIds.CLASSIC).toMutableSet()
            AvatarBordersCatalog.allQuests.forEach { quest ->
                if (quest.rewardBorderId !in currentUnlocked &&
                    quest.progressSelector(newProgress) >= quest.targetCount
                ) {
                    currentUnlocked.add(quest.rewardBorderId)
                    newlyUnlocked.add(quest.rewardBorderId)
                }
            }
            prefs[Keys.UNLOCKED_BORDERS] = currentUnlocked
        }
        return newlyUnlocked
    }

    suspend fun setCroppedAvatarBitmap(croppedBitmap: Bitmap) = withContext(Dispatchers.IO) {
        val avatarDir = File(context.filesDir, "avatars").apply { mkdirs() }
        val targetFile = File(avatarDir, "my_avatar_${System.currentTimeMillis()}.jpg")
        // Clean old avatar files so Coil cache never shows stale image
        avatarDir.listFiles()?.forEach { old -> if (old.name.startsWith("my_avatar_")) old.delete() }

        val localBitmap = Bitmap.createScaledBitmap(croppedBitmap, 256, 256, true)
        targetFile.outputStream().use { out ->
            localBitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
        }

        val thumbBitmap = Bitmap.createScaledBitmap(croppedBitmap, 96, 96, true)
        val thumbBytes = ByteArrayOutputStream().use { baos ->
            thumbBitmap.compress(Bitmap.CompressFormat.JPEG, 70, baos)
            baos.toByteArray()
        }
        val b64 = Base64.encodeToString(thumbBytes, Base64.NO_WRAP)

        context.profileDataStore.edit { prefs ->
            prefs[Keys.AVATAR_PHOTO_PATH] = targetFile.absolutePath
            prefs[Keys.AVATAR_THUMB_B64] = b64
        }
    }

    suspend fun setAvatarPhoto(uri: Uri) = withContext(Dispatchers.IO) {
        val inputStream = context.contentResolver.openInputStream(uri) ?: return@withContext
        val original = inputStream.use { BitmapFactory.decodeStream(it) } ?: return@withContext
        val square = scaleSquareBitmap(original, 256)
        setCroppedAvatarBitmap(square)
    }

    suspend fun clearAvatarPhoto() = withContext(Dispatchers.IO) {
        val avatarDir = File(context.filesDir, "avatars")
        avatarDir.listFiles()?.forEach { old -> if (old.name.startsWith("my_avatar_")) old.delete() }
        context.profileDataStore.edit { prefs ->
            prefs.remove(Keys.AVATAR_PHOTO_PATH)
            prefs.remove(Keys.AVATAR_THUMB_B64)
        }
    }

    suspend fun setCroppedBannerBitmap(croppedBitmap: Bitmap) = withContext(Dispatchers.IO) {
        val bannerDir = File(context.filesDir, "banners").apply { mkdirs() }
        val targetFile = File(bannerDir, "my_banner_${System.currentTimeMillis()}.jpg")
        bannerDir.listFiles()?.forEach { old -> if (old.name.startsWith("my_banner_")) old.delete() }

        val localBitmap = Bitmap.createScaledBitmap(croppedBitmap, 960, 540, true)
        targetFile.outputStream().use { out ->
            localBitmap.compress(Bitmap.CompressFormat.JPEG, 86, out)
        }

        val thumbBitmap = Bitmap.createScaledBitmap(croppedBitmap, 320, 180, true)
        val baos = ByteArrayOutputStream()
        var quality = 72
        thumbBitmap.compress(Bitmap.CompressFormat.JPEG, quality, baos)
        while (baos.size() > 28_000 && quality > 35) {
            baos.reset()
            quality -= 10
            thumbBitmap.compress(Bitmap.CompressFormat.JPEG, quality, baos)
        }
        val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)

        context.profileDataStore.edit { prefs ->
            prefs[Keys.BANNER_PHOTO_PATH] = targetFile.absolutePath
            prefs[Keys.BANNER_THUMB_B64] = b64
        }
    }

    suspend fun clearBannerPhoto() = withContext(Dispatchers.IO) {
        val bannerDir = File(context.filesDir, "banners")
        bannerDir.listFiles()?.forEach { old -> if (old.name.startsWith("my_banner_")) old.delete() }
        context.profileDataStore.edit { prefs ->
            prefs.remove(Keys.BANNER_PHOTO_PATH)
            prefs.remove(Keys.BANNER_THUMB_B64)
        }
    }

    suspend fun saveCustomSticker(
        croppedBitmap: Bitmap,
        label: String,
        isCircle: Boolean,
    ): CustomStickerItem = withContext(Dispatchers.IO) {
        val stickerDir = File(context.filesDir, "custom_stickers").apply { mkdirs() }
        val id = UUID.randomUUID().toString().take(8)
        val cleanLabel = label.trim().take(16)
        val outSize = 320
        val outBitmap = Bitmap.createBitmap(outSize, outSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(outBitmap)

        val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rect = RectF(10f, 10f, outSize - 10f, outSize - 10f)
        if (isCircle) {
            canvas.drawOval(rect, maskPaint)
        } else {
            canvas.drawRoundRect(rect, 56f, 56f, maskPaint)
        }

        val imagePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        }
        val scaledSrc = Bitmap.createScaledBitmap(croppedBitmap, outSize, outSize, true)
        canvas.drawBitmap(scaledSrc, 0f, 0f, imagePaint)

        // Crisp white die-cut sticker border
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 14f
            color = android.graphics.Color.WHITE
        }
        if (isCircle) {
            canvas.drawOval(rect, borderPaint)
        } else {
            canvas.drawRoundRect(rect, 56f, 56f, borderPaint)
        }

        if (cleanLabel.isNotBlank()) {
            val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.argb(230, 17, 24, 39)
            }
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.WHITE
                textSize = 34f
                isFakeBoldText = true
                textAlign = Paint.Align.CENTER
            }
            val textW = textPaint.measureText(cleanLabel) + 42f
            val pillLeft = (outSize - textW) / 2f
            val pillRect = RectF(pillLeft.coerceAtLeast(24f), outSize - 70f, (pillLeft + textW).coerceAtMost(outSize - 24f), outSize - 16f)
            canvas.drawRoundRect(pillRect, 24f, 24f, pillPaint)
            canvas.drawText(cleanLabel, outSize / 2f, outSize - 31f, textPaint)
        }

        val file = File(stickerDir, "stk_${System.currentTimeMillis()}_$id.png")
        file.outputStream().use { out ->
            outBitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        if (scaledSrc !== croppedBitmap) scaledSrc.recycle()
        outBitmap.recycle()

        CustomStickerItem(
            id = id,
            filePath = file.absolutePath,
            label = cleanLabel,
            isCircle = isCircle,
            createdAt = file.lastModified(),
        )
    }

    suspend fun loadCustomStickers(): List<CustomStickerItem> = withContext(Dispatchers.IO) {
        val stickerDir = File(context.filesDir, "custom_stickers")
        if (!stickerDir.exists()) return@withContext emptyList()
        stickerDir.listFiles()
            ?.filter { it.isFile && it.extension.equals("png", ignoreCase = true) }
            ?.sortedByDescending { it.lastModified() }
            ?.map { f ->
                CustomStickerItem(
                    id = f.nameWithoutExtension,
                    filePath = f.absolutePath,
                    label = "",
                    isCircle = true,
                    createdAt = f.lastModified(),
                )
            }
            .orEmpty()
    }

    suspend fun deleteCustomSticker(filePath: String) = withContext(Dispatchers.IO) {
        runCatching { File(filePath).delete() }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.profileDataStore.edit { prefs ->
            prefs[Keys.DYNAMIC_COLOR] = enabled
        }
    }

    suspend fun setAutoAcceptKnownPeers(enabled: Boolean) {
        context.profileDataStore.edit { prefs ->
            prefs[Keys.AUTO_ACCEPT_KNOWN] = enabled
        }
    }

    suspend fun setAppLanguageTag(languageTag: String) {
        context.profileDataStore.edit { prefs ->
            prefs[Keys.APP_LANGUAGE_TAG] = languageTag
        }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.profileDataStore.edit { prefs ->
            prefs[Keys.NOTIFICATIONS_ENABLED] = enabled
        }
    }

    suspend fun updateBio(bio: String) {
        context.profileDataStore.edit { prefs ->
            prefs[Keys.BIO] = bio.trim().take(160)
        }
    }

    suspend fun updateSocialLink(link: String) {
        context.profileDataStore.edit { prefs ->
            prefs[Keys.SOCIAL_LINK] = link.trim().take(120)
        }
    }

    suspend fun updateGender(gender: String) {
        context.profileDataStore.edit { prefs ->
            prefs[Keys.GENDER] = gender.trim().take(32)
        }
    }

    suspend fun updateAppTheme(theme: String) {
        context.profileDataStore.edit { prefs ->
            prefs[Keys.APP_THEME] = theme.trim().lowercase()
        }
    }

    suspend fun setChatWallpaperUri(uri: Uri) = withContext(Dispatchers.IO) {
        val inputStream = context.contentResolver.openInputStream(uri) ?: return@withContext
        val original = inputStream.use { BitmapFactory.decodeStream(it) } ?: return@withContext
        val maxDim = 1280
        val ratio = minOf(maxDim.toFloat() / original.width.coerceAtLeast(1), maxDim.toFloat() / original.height.coerceAtLeast(1), 1f)
        val scaled = if (ratio < 1f) {
            Bitmap.createScaledBitmap(
                original,
                (original.width * ratio).toInt().coerceAtLeast(1),
                (original.height * ratio).toInt().coerceAtLeast(1),
                true,
            )
        } else {
            original
        }
        val wpDir = File(context.filesDir, "wallpapers").apply { mkdirs() }
        val targetFile = File(wpDir, "chat_wp_${System.currentTimeMillis()}.jpg")
        wpDir.listFiles()?.forEach { old -> if (old.name.startsWith("chat_wp_")) old.delete() }
        targetFile.outputStream().use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 88, out)
        }
        if (scaled !== original) scaled.recycle()

        context.profileDataStore.edit { prefs ->
            prefs[Keys.CHAT_WALLPAPER_PATH] = targetFile.absolutePath
            prefs[Keys.CHAT_WALLPAPER_PRESET] = "photo"
        }
    }

    suspend fun setChatWallpaperPreset(presetId: String) = withContext(Dispatchers.IO) {
        val clean = presetId.trim().lowercase().ifBlank { "none" }
        if (clean == "none") {
            val wpDir = File(context.filesDir, "wallpapers")
            wpDir.listFiles()?.forEach { old -> if (old.name.startsWith("chat_wp_")) old.delete() }
        }
        context.profileDataStore.edit { prefs ->
            if (clean != "photo") {
                prefs.remove(Keys.CHAT_WALLPAPER_PATH)
            }
            prefs[Keys.CHAT_WALLPAPER_PRESET] = clean
        }
    }

    suspend fun setChatWallpaperDim(dim: Float) {
        context.profileDataStore.edit { prefs ->
            prefs[Keys.CHAT_WALLPAPER_DIM] = dim.coerceIn(0.10f, 0.80f)
        }
    }

    suspend fun clearChatWallpaper() = withContext(Dispatchers.IO) {
        val wpDir = File(context.filesDir, "wallpapers")
        wpDir.listFiles()?.forEach { old -> if (old.name.startsWith("chat_wp_")) old.delete() }
        context.profileDataStore.edit { prefs ->
            prefs.remove(Keys.CHAT_WALLPAPER_PATH)
            prefs[Keys.CHAT_WALLPAPER_PRESET] = "none"
        }
    }

    suspend fun updateAnimatedBannerStyle(styleId: String) {
        val clean = AnimatedBannerIds.sanitize(styleId)
        context.profileDataStore.edit { prefs ->
            prefs[Keys.ANIMATED_BANNER_STYLE] = clean
        }
    }

    suspend fun clearAllLocalData() = withContext(Dispatchers.IO) {
        val keepLanguage = context.profileDataStore.data.first()[Keys.APP_LANGUAGE_TAG].orEmpty()
        listOf("avatars", "banners", "wallpapers", "custom_stickers").forEach { dirName ->
            runCatching { File(context.filesDir, dirName).deleteRecursively() }
        }
        context.profileDataStore.edit { prefs ->
            prefs.clear()
            if (keepLanguage.isNotBlank()) {
                prefs[Keys.APP_LANGUAGE_TAG] = keepLanguage
            }
        }
    }

    private fun scaleSquareBitmap(source: Bitmap, targetSize: Int): Bitmap {
        val minDim = minOf(source.width, source.height)
        val xOffset = (source.width - minDim) / 2
        val yOffset = (source.height - minDim) / 2
        val cropped = Bitmap.createBitmap(source, xOffset, yOffset, minDim, minDim)
        return Bitmap.createScaledBitmap(cropped, targetSize, targetSize, true)
    }

    companion object {
        val USER_NUMBER_REGEX = Regex("^[0-9]{6}$")
        val NEARBY_SHORT_UID_REGEX = Regex("^[A-Z][0-9]$")

        fun deriveNearbyShortUid(seed: String): String {
            val clean = seed.ifBlank { "near" }
            val rawHash = clean.hashCode()
            val nonNeg = if (rawHash == Int.MIN_VALUE) 0 else kotlin.math.abs(rawHash)
            val letter = 'A' + (nonNeg % 26)
            val digit = (nonNeg / 26) % 10
            return "$letter$digit"
        }
    }
}
