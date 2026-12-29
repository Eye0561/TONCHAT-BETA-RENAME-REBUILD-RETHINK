package com.example.data.remote

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.serialization.Serializable

@Keep
@IgnoreExtraProperties
data class DirectoryUser(
    @DocumentId val id: String = "",
    val uid: String = "",
    val userNumber: String = "",
    val nickname: String = "",
    val nicknameLower: String = "",
    val avatarEmoji: String = "",
    val avatarColorIndex: Int = 0,
    val avatarBorderId: String = "classic",
    val avatarThumbnailBase64: String? = null,
    val bannerThumbnailBase64: String? = null,
    val animatedBannerStyle: String = "none",
    val bio: String = "",
    val socialLink: String = "",
    val gender: String = "",
    val earnedBadgeIds: List<String> = emptyList(),
    val emailVerified: Boolean = false,
    val publicKeyBase64: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class EmailLookupDoc(
    @DocumentId val id: String = "",
    val uid: String = "",
    val userNumber: String = "",
    val nickname: String = "",
    val avatarEmoji: String = "",
    val avatarColorIndex: Int = 0,
    val avatarBorderId: String = "classic",
    val emailVerified: Boolean = false,
    val publicKeyBase64: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class NumberLookupDoc(
    @DocumentId val id: String = "",
    val uid: String = "",
    val userNumber: String = "",
    val nickname: String = "",
    val avatarEmoji: String = "",
    val avatarColorIndex: Int = 0,
    val avatarBorderId: String = "classic",
    val avatarThumbnailBase64: String? = null,
    val bannerThumbnailBase64: String? = null,
    val animatedBannerStyle: String = "none",
    val bio: String = "",
    val socialLink: String = "",
    val gender: String = "",
    val earnedBadgeIds: List<String> = emptyList(),
    val emailVerified: Boolean = false,
    val publicKeyBase64: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class RoomInviteDoc(
    @DocumentId val id: String = "",
    val roomCode: String = "",
    val conversationId: String = "",
    val title: String = "",
    val creatorUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class RelayConversationDoc(
    @DocumentId val id: String = "",
    val type: String = "DIRECT",
    val title: String = "",
    val roomCode: String? = null,
    val creatorUid: String = "",
    val groupDescription: String = "",
    val groupAvatarThumbnailBase64: String? = null,
    val groupBannerThumbnailBase64: String? = null,
    val memberRoles: Map<String, String> = emptyMap(),
    val blockedUids: List<String> = emptyList(),
    val memberUids: List<String> = emptyList(),
    val memberNicknames: Map<String, String> = emptyMap(),
    val memberEmojis: Map<String, String> = emptyMap(),
    val memberColors: Map<String, Int> = emptyMap(),
    val memberBorders: Map<String, String> = emptyMap(),
    val memberPublicKeys: Map<String, String> = emptyMap(),
    val wrappedRoomKeys: Map<String, String> = emptyMap(),
    val ephemeralTtlSeconds: Int = 0,
    val lastMessagePreview: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class RelayMessageDoc(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val senderUid: String = "",
    val senderName: String = "",
    val senderAvatarEmoji: String = "",
    val senderAvatarColorIndex: Int = 0,
    val senderBorderId: String = "classic",
    val type: String = "TEXT",
    val ciphertextBase64: String = "",
    val ivBase64: String = "",
    val mediaCiphertextBase64: String? = null,
    val mediaIvBase64: String? = null,
    val readByUids: List<String> = emptyList(),
    val ttlSeconds: Int = 0,
    val editedAtLong: Long? = null,
    val reactions: Map<String, String> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CallSessionDoc(
    val callId: String = "",
    val callerUid: String = "",
    val calleeUid: String = "",
    val memberUids: List<String> = emptyList(),
    val callerName: String = "",
    val callerBorderId: String = "classic",
    val callerAvatarColorIndex: Int = 0,
    val callerAvatarThumbnailBase64: String? = null,
    val callType: String = "VOICE",
    val status: String = "RINGING",
    val createdAtLong: Long = 0L,
    val updatedAtLong: Long = 0L,
)

@Keep
@IgnoreExtraProperties
data class CallSignalDoc(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val senderUid: String = "",
    val signalType: String = "",
    val payloadBase64: String = "",
    val timestampLong: Long = 0L,
)

@Keep
@IgnoreExtraProperties
data class UserReportDoc(
    val id: String = "",
    val reporterUid: String = "",
    val reporterName: String = "",
    val targetUid: String = "",
    val targetName: String = "",
    val reason: String = "",
    val messageSnippet: String? = null,
    val timestampLong: Long = 0L,
)

@Keep
@IgnoreExtraProperties
data class NumberGrantDoc(
    val id: String = "",
    val targetUserNumber: String = "",
    val grantType: String = "BORDER",
    val grantValue: String = "",
    val grantedByEmail: String = "",
    val createdAtLong: Long = 0L,
)

@Keep
@IgnoreExtraProperties
data class BannedUserDoc(
    val id: String = "",
    val targetId: String = "",
    val reason: String = "",
    val adminNotes: String = "",
    val bannedUserNumber: String = "",
    val appealContact: String = "eyediamond89@gmail.com",
    val bannedByEmail: String = "",
    val bannedAtLong: Long = 0L,
    val expiresAtLong: Long = 0L, // 0L = permanent
) {
    fun isActive(nowMs: Long = System.currentTimeMillis()): Boolean {
        return expiresAtLong == 0L || expiresAtLong > nowMs
    }
}

@Serializable
data class GroupMemberSnapshot(
    val id: String,
    val name: String,
    val userNumber: String = "",
    val colorIndex: Int = 0,
    val borderId: String = "classic",
    val avatarThumbnailBase64: String? = null,
    val badges: List<String> = emptyList(),
)

@Serializable
data class EncryptedMessageContent(
    val body: String,
    val attachmentName: String? = null,
    val attachmentMimeType: String? = null,
    val attachmentSizeBytes: Long = 0L,
    val durationMs: Long = 0L,
    val stickerLabel: String? = null,
    val forwardedFromName: String? = null,
)
