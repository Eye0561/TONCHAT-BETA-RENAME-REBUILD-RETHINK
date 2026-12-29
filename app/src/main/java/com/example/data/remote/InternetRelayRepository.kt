package com.example.data.remote

import android.util.Base64
import com.example.data.crypto.E2eeCryptoManager
import com.example.data.local.ConversationType
import com.example.data.local.EphemeralPreset
import com.example.data.local.MessageType
import com.example.data.preferences.AnimatedBannerIds
import com.example.data.preferences.AvatarBordersCatalog
import com.example.data.preferences.BorderIds
import com.example.data.preferences.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID
import javax.crypto.SecretKey

class InternetRelayRepository(
    private val db: FirebaseFirestore,
    private val crypto: E2eeCryptoManager,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    companion object {
        const val MAX_RELAY_MEDIA_RAW_BYTES = 600_000
        const val CONVERSATIONS_PAGE_SIZE = 50L
        const val MESSAGES_PAGE_SIZE = 30L
        const val STORIES_PAGE_SIZE = 50L
        const val INCOMING_CALLS_PAGE_SIZE = 10L
        const val CALL_SIGNALS_PAGE_SIZE = 30L
        const val REPORTS_PAGE_SIZE = 50L
        const val BANS_PAGE_SIZE = 50L
        private const val BATCH_WRITE_LIMIT = 450
        private val USER_NUMBER_REGEX = Regex("^[0-9]{6}$")
        private val NON_ID_CHARS = Regex("[^a-zA-Z0-9_-]")

        fun banDocIdFor(targetId: String): String {
            val clean = targetId.trim().removePrefix("#")
            val normalized = if (clean.contains("@")) clean.lowercase() else clean
            return "ban_${normalized.replace(NON_ID_CHARS, "_")}".take(128)
        }
    }

    suspend fun publishSignedInIdentity(profile: UserProfile): Result<Pair<String, String>> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        val uid = user.uid
        val nickname = profile.nickname.trim().ifBlank { user.displayName ?: "NearChat User" }.take(40)
        val nicknameLower = nickname.lowercase()
        val emoji = ""
        val colorIdx = profile.avatarColorIndex.coerceIn(0, 7)
        val borderId = BorderIds.sanitize(profile.avatarBorderId)
        val pubKey = crypto.getOrCreateIdentityPublicKeyBase64()
        val email = user.email?.trim()?.lowercase().orEmpty().ifBlank { "$uid@nearchat.local" }
        val emailHash = crypto.sha256Hex(email)
        val isVerified = user.isEmailVerified
        val thumb = profile.avatarThumbnailBase64?.takeIf { it.isNotBlank() && it.length <= 25000 }
        val bannerThumb = profile.bannerThumbnailBase64?.takeIf { it.isNotBlank() && it.length <= 45000 }

        return try {
            val userRef = db.collection("users").document(uid)
            val userSnap = userRef.get().await()
            val remoteSavedNumber = userSnap.getString("userNumber")?.takeIf { it.matches(USER_NUMBER_REGEX) }
            val initialCandidate = remoteSavedNumber
                ?: profile.userNumber.takeIf { it.matches(USER_NUMBER_REGEX) }
                ?: generateRandomSixDigitNumber()

            var claimedNumber = initialCandidate
            var numberSnap = db.collection("number_lookup").document(claimedNumber).get().await()
            var attempts = 0
            while (numberSnap.exists() && numberSnap.getString("uid") != uid && attempts < 8) {
                claimedNumber = generateRandomSixDigitNumber()
                numberSnap = db.collection("number_lookup").document(claimedNumber).get().await()
                attempts++
            }

            if (isUserNumberBanned(claimedNumber)) {
                return Result.failure(
                    IllegalStateException("This user number is currently suspended and cannot register a new profile.")
                )
            }

            val cleanBio = profile.bio.trim().take(160)
            val cleanSocial = profile.socialLink.trim().take(120)
            val cleanGender = profile.gender.trim().take(32)
            val badgeList = profile.earnedBadgeIds.toList().take(15)

            val dirRef = db.collection("directory").document(uid)
            val lookupRef = db.collection("email_lookup").document(emailHash)
            val numberRef = db.collection("number_lookup").document(claimedNumber)

            val (dirSnap, lookupSnap) = coroutineScope {
                val dirDeferred = async { dirRef.get().await() }
                val lookupDeferred = async { lookupRef.get().await() }
                dirDeferred.await() to lookupDeferred.await()
            }

            val dirMap = buildMap<String, Any> {
                put("uid", uid)
                put("userNumber", claimedNumber)
                put("nickname", nickname)
                put("nicknameLower", nicknameLower)
                put("avatarEmoji", emoji)
                put("avatarColorIndex", colorIdx)
                put("avatarBorderId", borderId)
                put("animatedBannerStyle", AnimatedBannerIds.sanitize(profile.animatedBannerStyle))
                put("bio", cleanBio)
                put("socialLink", cleanSocial)
                put("gender", cleanGender)
                put("earnedBadgeIds", badgeList)
                put("emailVerified", isVerified)
                if (thumb != null) put("avatarThumbnailBase64", thumb)
                if (bannerThumb != null) put("bannerThumbnailBase64", bannerThumb)
                put("publicKeyBase64", pubKey)
                if (!dirSnap.exists()) put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }

            val lookupData = mapOf(
                "uid" to uid,
                "userNumber" to claimedNumber,
                "nickname" to nickname,
                "avatarEmoji" to emoji,
                "avatarColorIndex" to colorIdx,
                "avatarBorderId" to borderId,
                "emailVerified" to isVerified,
                "publicKeyBase64" to pubKey,
                "updatedAt" to FieldValue.serverTimestamp(),
            )

            val numberData = buildMap<String, Any> {
                put("uid", uid)
                put("userNumber", claimedNumber)
                put("nickname", nickname)
                put("avatarEmoji", emoji)
                put("avatarColorIndex", colorIdx)
                put("avatarBorderId", borderId)
                put("animatedBannerStyle", AnimatedBannerIds.sanitize(profile.animatedBannerStyle))
                put("bio", cleanBio)
                put("socialLink", cleanSocial)
                put("gender", cleanGender)
                put("earnedBadgeIds", badgeList)
                put("emailVerified", isVerified)
                if (thumb != null) put("avatarThumbnailBase64", thumb)
                if (bannerThumb != null) put("bannerThumbnailBase64", bannerThumb)
                put("publicKeyBase64", pubKey)
                put("updatedAt", FieldValue.serverTimestamp())
            }

            // Atomically commit account, directory, and lookup docs in one batch
            val batch = db.batch()
            if (userSnap.exists()) {
                batch.update(
                    userRef,
                    mapOf(
                        "emailHash" to emailHash,
                        "userNumber" to claimedNumber,
                        "nickname" to nickname,
                        "publicKeyBase64" to pubKey,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            } else {
                batch.set(
                    userRef,
                    mapOf(
                        "uid" to uid,
                        "emailHash" to emailHash,
                        "userNumber" to claimedNumber,
                        "nickname" to nickname,
                        "publicKeyBase64" to pubKey,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            if (dirSnap.exists()) {
                batch.update(dirRef, dirMap.filterKeys { it != "uid" && it != "createdAt" })
            } else {
                batch.set(dirRef, dirMap)
            }
            if (lookupSnap.exists()) {
                batch.update(lookupRef, lookupData.filterKeys { it != "uid" })
            } else {
                batch.set(lookupRef, lookupData)
            }
            if (numberSnap.exists() && numberSnap.getString("uid") == uid) {
                batch.update(numberRef, numberData.filterKeys { it != "uid" && it != "userNumber" })
            } else {
                batch.set(numberRef, numberData)
            }
            batch.commit().await()

            Result.success(pubKey to claimedNumber)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val op = OperationType.WRITE
            handleFirestoreError(e, op, "directory/$uid")
            Result.failure(e)
        }
    }

    suspend fun fetchDirectoryUser(uid: String): DirectoryUser? {
        return try {
            db.collection("directory").document(uid).get().await().toObject(DirectoryUser::class.java)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    suspend fun searchUsersByEmailOrNickname(rawQuery: String): Result<List<DirectoryUser>> {
        val currentUid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val query = rawQuery.trim()
        if (query.isBlank()) return Result.success(emptyList())

        return try {
            val results = linkedMapOf<String, DirectoryUser>()
            val cleanedNumber = query.removePrefix("#").replace("-", "").replace(" ", "")

            val isExactNumber = cleanedNumber.matches(USER_NUMBER_REGEX)
            val isExactEmail = query.contains("@")

            if (isExactNumber) {
                val numberSnap = db.collection("number_lookup").document(cleanedNumber).get().await()
                val numDoc = numberSnap.toObject(NumberLookupDoc::class.java)
                if (numDoc != null && numDoc.uid.isNotBlank() && numDoc.uid != currentUid) {
                    // NumberLookupDoc carries all profile fields, avoiding an extra directory read
                    val dirUser = DirectoryUser(
                        id = numDoc.uid,
                        uid = numDoc.uid,
                        userNumber = numDoc.userNumber,
                        nickname = numDoc.nickname,
                        nicknameLower = numDoc.nickname.lowercase(),
                        avatarEmoji = numDoc.avatarEmoji,
                        avatarColorIndex = numDoc.avatarColorIndex,
                        avatarBorderId = BorderIds.sanitize(numDoc.avatarBorderId),
                        avatarThumbnailBase64 = numDoc.avatarThumbnailBase64,
                        bannerThumbnailBase64 = numDoc.bannerThumbnailBase64,
                        animatedBannerStyle = AnimatedBannerIds.sanitize(numDoc.animatedBannerStyle),
                        bio = numDoc.bio,
                        socialLink = numDoc.socialLink,
                        gender = numDoc.gender,
                        earnedBadgeIds = numDoc.earnedBadgeIds,
                        emailVerified = numDoc.emailVerified,
                        publicKeyBase64 = numDoc.publicKeyBase64,
                        updatedAt = numDoc.updatedAt,
                    )
                    results[dirUser.uid] = dirUser
                }
            }

            if (isExactEmail) {
                val emailHash = crypto.sha256Hex(query)
                val lookupSnap = db.collection("email_lookup").document(emailHash).get().await()
                val lookup = lookupSnap.toObject(EmailLookupDoc::class.java)
                if (lookup != null && lookup.uid.isNotBlank() && lookup.uid != currentUid) {
                    val dirSnap = db.collection("directory").document(lookup.uid).get().await()
                    val dirUser = dirSnap.toObject(DirectoryUser::class.java) ?: DirectoryUser(
                        id = lookup.uid,
                        uid = lookup.uid,
                        userNumber = lookup.userNumber,
                        nickname = lookup.nickname,
                        nicknameLower = lookup.nickname.lowercase(),
                        avatarEmoji = lookup.avatarEmoji,
                        avatarColorIndex = lookup.avatarColorIndex,
                        avatarBorderId = BorderIds.sanitize(lookup.avatarBorderId),
                        emailVerified = lookup.emailVerified,
                        publicKeyBase64 = lookup.publicKeyBase64,
                    )
                    results[dirUser.uid] = dirUser
                }
            }

            if (!isExactNumber && !isExactEmail) {
                val lower = query.lowercase()
                val dirSnaps = db.collection("directory")
                    .whereGreaterThanOrEqualTo("nicknameLower", lower)
                    .whereLessThanOrEqualTo("nicknameLower", "$lower\uf8ff")
                    .limit(20)
                    .get()
                    .await()

                dirSnaps.documents.mapNotNull { it.toObject(DirectoryUser::class.java) }
                    .filter { it.uid.isNotBlank() && it.uid != currentUid }
                    .forEach { user -> results[user.uid] = user }
            }

            Result.success(results.values.toList())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "directory")
            Result.failure(e)
        }
    }

    private fun generateRandomSixDigitNumber(): String {
        return (100_000 + java.security.SecureRandom().nextInt(900_000)).toString()
    }

    fun observeConversations(uid: String): Flow<List<RelayConversationDoc>> {
        return db.collection("conversations")
            .whereArrayContains("memberUids", uid)
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(CONVERSATIONS_PAGE_SIZE)
            .snapshots(MetadataChanges.INCLUDE)
            .map { snapshot ->
                snapshot.documents.mapNotNull { it.toObject(RelayConversationDoc::class.java) }
            }
            .catch { e ->
                handleFirestoreError(e, OperationType.LIST, "conversations")
            }
    }

    fun observeMessages(uid: String, conversationId: String): Flow<List<RelayMessageDoc>> {
        val path = "conversations/$conversationId/messages"
        return db.collection("conversations")
            .document(conversationId)
            .collection("messages")
            .whereArrayContains("memberUids", uid)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(MESSAGES_PAGE_SIZE)
            .snapshots(MetadataChanges.INCLUDE)
            .map { snapshot ->
                snapshot.documents
                    .mapNotNull { it.toObject(RelayMessageDoc::class.java) }
                    .asReversed()
            }
            .catch { e ->
                handleFirestoreError(e, OperationType.LIST, path)
            }
    }

    suspend fun loadOlderMessages(
        uid: String,
        conversationId: String,
        beforeTimestamp: Timestamp,
    ): Result<List<RelayMessageDoc>> {
        val path = "conversations/$conversationId/messages"
        return try {
            val snapshot = db.collection("conversations")
                .document(conversationId)
                .collection("messages")
                .whereArrayContains("memberUids", uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .startAfter(beforeTimestamp)
                .limit(MESSAGES_PAGE_SIZE)
                .get()
                .await()
            val items = snapshot.documents
                .mapNotNull { it.toObject(RelayMessageDoc::class.java) }
                .asReversed()
            Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun openOrCreateDirectConversation(
        localProfile: UserProfile,
        peer: DirectoryUser,
    ): Result<RelayConversationDoc> {
        val myUid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val myPub = crypto.getOrCreateIdentityPublicKeyBase64()
        val myNick = localProfile.nickname.trim().ifBlank { auth.currentUser?.displayName ?: "NearChat User" }.take(40)
        val sortedPair = listOf(myUid, peer.uid).sorted()
        val convId = "inet_dm_${sortedPair[0]}_${sortedPair[1]}"
        val convRef = db.collection("conversations").document(convId)

        return try {
            val snap = convRef.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(RelayConversationDoc::class.java)!!
                val updatedPubKeys = existing.memberPublicKeys.toMutableMap().apply {
                    put(myUid, myPub)
                    if (peer.publicKeyBase64.isNotBlank()) put(peer.uid, peer.publicKeyBase64)
                }
                val updatedNicks = existing.memberNicknames.toMutableMap().apply {
                    put(myUid, myNick)
                    if (peer.nickname.isNotBlank()) put(peer.uid, peer.nickname)
                }
                val updatedEmojis = existing.memberEmojis.toMutableMap().apply {
                    put(myUid, localProfile.avatarEmoji.take(16))
                    put(peer.uid, peer.avatarEmoji.take(16))
                }
                val updatedColors = existing.memberColors.toMutableMap().apply {
                    put(myUid, localProfile.avatarColorIndex.coerceIn(0, 7))
                    put(peer.uid, peer.avatarColorIndex.coerceIn(0, 7))
                }
                val updatedBorders = existing.memberBorders.toMutableMap().apply {
                    put(myUid, BorderIds.sanitize(localProfile.avatarBorderId))
                    put(peer.uid, BorderIds.sanitize(peer.avatarBorderId))
                }
                convRef.update(
                    mapOf(
                        "memberPublicKeys" to updatedPubKeys,
                        "memberNicknames" to updatedNicks,
                        "memberEmojis" to updatedEmojis,
                        "memberColors" to updatedColors,
                        "memberBorders" to updatedBorders,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                val refreshed = existing.copy(
                    memberPublicKeys = updatedPubKeys,
                    memberNicknames = updatedNicks,
                    memberEmojis = updatedEmojis,
                    memberColors = updatedColors,
                    memberBorders = updatedBorders,
                    updatedAt = Timestamp.now(),
                )
                Result.success(refreshed)
            } else {
                val myBorder = BorderIds.sanitize(localProfile.avatarBorderId)
                val peerBorder = BorderIds.sanitize(peer.avatarBorderId)
                val cleanTitle = peer.nickname.take(60).ifBlank { "Direct Chat" }
                val memberNicks = mapOf(myUid to myNick, peer.uid to peer.nickname.take(40))
                val memberEmojis = mapOf(myUid to "", peer.uid to "")
                val memberColors = mapOf(
                    myUid to localProfile.avatarColorIndex.coerceIn(0, 7),
                    peer.uid to peer.avatarColorIndex.coerceIn(0, 7),
                )
                val memberBorders = mapOf(myUid to myBorder, peer.uid to peerBorder)
                val memberPubKeys = mapOf(myUid to myPub, peer.uid to peer.publicKeyBase64)
                val docData = mapOf(
                    "type" to ConversationType.DIRECT,
                    "title" to cleanTitle,
                    "creatorUid" to myUid,
                    "memberUids" to sortedPair,
                    "memberNicknames" to memberNicks,
                    "memberEmojis" to memberEmojis,
                    "memberColors" to memberColors,
                    "memberBorders" to memberBorders,
                    "memberPublicKeys" to memberPubKeys,
                    "wrappedRoomKeys" to emptyMap<String, String>(),
                    "ephemeralTtlSeconds" to EphemeralPreset.OFF,
                    "lastMessagePreview" to "Private chat",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                convRef.set(docData).await()
                val now = Timestamp.now()
                Result.success(
                    RelayConversationDoc(
                        id = convId,
                        type = ConversationType.DIRECT,
                        title = cleanTitle,
                        creatorUid = myUid,
                        memberUids = sortedPair,
                        memberNicknames = memberNicks,
                        memberEmojis = memberEmojis,
                        memberColors = memberColors,
                        memberBorders = memberBorders,
                        memberPublicKeys = memberPubKeys,
                        ephemeralTtlSeconds = EphemeralPreset.OFF,
                        lastMessagePreview = "Private chat",
                        createdAt = now,
                        updatedAt = now,
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "conversations/$convId")
            Result.failure(e)
        }
    }

    suspend fun createInternetGroupRoom(
        localProfile: UserProfile,
        title: String,
        ttlSeconds: Int,
        invitedPeers: List<DirectoryUser>,
    ): Result<Pair<RelayConversationDoc, String>> {
        val myUid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val myPub = crypto.getOrCreateIdentityPublicKeyBase64()
        val myNick = localProfile.nickname.trim().ifBlank { auth.currentUser?.displayName ?: "NearChat User" }.take(40)
        val cleanTitle = title.trim().ifBlank { "Encrypted Room" }.take(60)
        val validTtl = if (ttlSeconds in listOf(-1, 0, 10, 30, 300)) ttlSeconds else 0

        val roomCode = UUID.randomUUID().toString().replace("-", "").substring(0, 6).uppercase()
        val convId = "inet_room_$roomCode"

        val roomKey = crypto.generateRoomKey()
        val roomKeyB64 = crypto.roomKeyToBase64(roomKey)

        val allPeers = invitedPeers.distinctBy { it.uid }.filter { it.uid != myUid }.take(24)
        val memberUids = listOf(myUid) + allPeers.map { it.uid }

        val memberNicknames = mutableMapOf(myUid to myNick)
        val memberEmojis = mutableMapOf(myUid to "")
        val memberColors = mutableMapOf(myUid to localProfile.avatarColorIndex.coerceIn(0, 7))
        val memberBorders = mutableMapOf(myUid to BorderIds.sanitize(localProfile.avatarBorderId))
        val memberPublicKeys = mutableMapOf(myUid to myPub)
        val wrappedKeys = mutableMapOf<String, String>()

        return try {
            wrappedKeys[myUid] = crypto.wrapRoomKeyForPeer(roomKey, myPub, myUid, myUid)
            allPeers.forEach { peer ->
                memberNicknames[peer.uid] = peer.nickname.take(40)
                memberEmojis[peer.uid] = ""
                memberColors[peer.uid] = peer.avatarColorIndex.coerceIn(0, 7)
                memberBorders[peer.uid] = BorderIds.sanitize(peer.avatarBorderId)
                if (peer.publicKeyBase64.isNotBlank()) {
                    memberPublicKeys[peer.uid] = peer.publicKeyBase64
                    wrappedKeys[peer.uid] = crypto.wrapRoomKeyForPeer(roomKey, peer.publicKeyBase64, myUid, peer.uid)
                }
            }

            val convData = mapOf(
                "type" to ConversationType.GROUP_ROOM,
                "title" to cleanTitle,
                "roomCode" to roomCode,
                "creatorUid" to myUid,
                "memberUids" to memberUids,
                "memberNicknames" to memberNicknames,
                "memberEmojis" to memberEmojis,
                "memberColors" to memberColors,
                "memberBorders" to memberBorders,
                "memberPublicKeys" to memberPublicKeys,
                "wrappedRoomKeys" to wrappedKeys,
                "ephemeralTtlSeconds" to validTtl,
                "lastMessagePreview" to "Room created · Code $roomCode",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            val convRef = db.collection("conversations").document(convId)
            val inviteRef = db.collection("room_invites").document(roomCode)
            val batch = db.batch()
            batch.set(convRef, convData)
            batch.set(
                inviteRef,
                mapOf(
                    "roomCode" to roomCode,
                    "conversationId" to convId,
                    "title" to cleanTitle,
                    "creatorUid" to myUid,
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()

            val now = Timestamp.now()
            val createdDoc = RelayConversationDoc(
                id = convId,
                type = ConversationType.GROUP_ROOM,
                title = cleanTitle,
                roomCode = roomCode,
                creatorUid = myUid,
                memberUids = memberUids,
                memberNicknames = memberNicknames,
                memberEmojis = memberEmojis,
                memberColors = memberColors,
                memberBorders = memberBorders,
                memberPublicKeys = memberPublicKeys,
                wrappedRoomKeys = wrappedKeys,
                ephemeralTtlSeconds = validTtl,
                lastMessagePreview = "Room created · Code $roomCode",
                createdAt = now,
                updatedAt = now,
            )
            Result.success(createdDoc to roomKeyB64)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "conversations/$convId")
            Result.failure(e)
        }
    }

    suspend fun joinInternetGroupRoomByCode(
        localProfile: UserProfile,
        rawRoomCode: String,
    ): Result<RelayConversationDoc> {
        val myUid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val code = rawRoomCode.trim().uppercase()
        if (code.length < 4 || code.length > 12 || !code.matches(Regex("^[A-Z0-9]+$"))) {
            return Result.failure(IllegalArgumentException("Enter a valid 4–12 character room code."))
        }
        val myPub = crypto.getOrCreateIdentityPublicKeyBase64()
        val myNick = localProfile.nickname.trim().ifBlank { auth.currentUser?.displayName ?: "NearChat User" }.take(40)

        return try {
            val inviteSnap = db.collection("room_invites").document(code).get().await()
            val invite = inviteSnap.toObject(RoomInviteDoc::class.java)
                ?: return Result.failure(IllegalStateException("No Internet room found for code $code."))

            val convRef = db.collection("conversations").document(invite.conversationId)
            val convSnap = convRef.get().await()
            if (!convSnap.exists()) {
                return Result.failure(IllegalStateException("This Internet room is no longer available."))
            }
            val conv = convSnap.toObject(RelayConversationDoc::class.java)
                ?: return Result.failure(IllegalStateException("Unable to read room details."))

            val newMembers = (conv.memberUids + myUid).distinct().take(25)
            val newNicknames = conv.memberNicknames + (myUid to myNick)
            val newEmojis = conv.memberEmojis + (myUid to "")
            val newColors = conv.memberColors + (myUid to localProfile.avatarColorIndex.coerceIn(0, 7))
            val newBorders = conv.memberBorders + (myUid to BorderIds.sanitize(localProfile.avatarBorderId))
            val newPubKeys = conv.memberPublicKeys + (myUid to myPub)

            convRef.update(
                mapOf(
                    "memberUids" to newMembers,
                    "memberNicknames" to newNicknames,
                    "memberEmojis" to newEmojis,
                    "memberColors" to newColors,
                    "memberBorders" to newBorders,
                    "memberPublicKeys" to newPubKeys,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            val updated = conv.copy(
                memberUids = newMembers,
                memberNicknames = newNicknames,
                memberEmojis = newEmojis,
                memberColors = newColors,
                memberBorders = newBorders,
                memberPublicKeys = newPubKeys,
                updatedAt = Timestamp.now(),
            )
            Result.success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "room_invites/$code")
            Result.failure(e)
        }
    }

    suspend fun fulfillPendingRoomKeys(
        conv: RelayConversationDoc,
        localRoomKey: SecretKey,
    ): Result<Unit> {
        val myUid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val missingPeers = conv.memberUids.filter { memberUid ->
            !conv.wrappedRoomKeys.containsKey(memberUid) &&
                !conv.memberPublicKeys[memberUid].isNullOrBlank()
        }
        if (missingPeers.isEmpty()) return Result.success(Unit)

        return try {
            val updatedWrapped = conv.wrappedRoomKeys.toMutableMap()
            missingPeers.forEach { memberUid ->
                val peerPub = conv.memberPublicKeys[memberUid] ?: return@forEach
                updatedWrapped[memberUid] = crypto.wrapRoomKeyForPeer(
                    roomKey = localRoomKey,
                    peerPublicKeyBase64 = peerPub,
                    localId = myUid,
                    peerId = memberUid,
                )
            }
            db.collection("conversations").document(conv.id).update(
                mapOf(
                    "wrappedRoomKeys" to updatedWrapped,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "conversations/${conv.id}")
            Result.failure(e)
        }
    }

    suspend fun sendEncryptedMessage(
        conversationId: String,
        messageId: String,
        localProfile: UserProfile,
        memberUids: List<String>,
        aesKey: SecretKey,
        messageType: String,
        content: EncryptedMessageContent,
        ttlSeconds: Int,
        mediaBytes: ByteArray? = null,
    ): Result<Unit> {
        val myUid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (mediaBytes != null && mediaBytes.size > MAX_RELAY_MEDIA_RAW_BYTES) {
            return Result.failure(
                IllegalArgumentException("Attachments over Internet Relay must be under 600 KB. Use Nearby P2P for large files.")
            )
        }

        val myNick = localProfile.nickname.trim().ifBlank { auth.currentUser?.displayName ?: "NearChat User" }.take(40)
        val validTtl = if (ttlSeconds in listOf(-1, 0, 10, 30, 300)) ttlSeconds else 0
        val payloadJson = json.encodeToString(content)
        val encryptedBody = crypto.encryptText(aesKey, payloadJson, aad = "$conversationId|$messageId")
        val encryptedMedia = mediaBytes?.let { bytes ->
            crypto.encryptBytes(aesKey, bytes, aad = "$conversationId|$messageId|media")
        }

        val docMap = buildMap<String, Any> {
            put("memberUids", memberUids.distinct().take(25))
            put("senderUid", myUid)
            put("senderName", myNick)
            put("senderAvatarEmoji", "")
            put("senderAvatarColorIndex", localProfile.avatarColorIndex.coerceIn(0, 7))
            put("senderBorderId", BorderIds.sanitize(localProfile.avatarBorderId))
            put("type", messageType)
            put("ciphertextBase64", encryptedBody.ciphertextBase64)
            put("ivBase64", encryptedBody.ivBase64)
            if (encryptedMedia != null) {
                put("mediaCiphertextBase64", encryptedMedia.ciphertextBase64)
                put("mediaIvBase64", encryptedMedia.ivBase64)
            }
            put("readByUids", listOf(myUid))
            put("ttlSeconds", validTtl)
            put("createdAt", FieldValue.serverTimestamp())
        }

        val safePreview = when (messageType) {
            MessageType.IMAGE -> "Photo"
            MessageType.FILE -> "File"
            MessageType.VOICE -> "Voice note"
            MessageType.STICKER -> "Sticker"
            MessageType.SYSTEM -> content.body.take(80)
            else -> "New message"
        }

        return try {
            val convRef = db.collection("conversations").document(conversationId)
            val msgRef = convRef.collection("messages").document(messageId)
            val batch = db.batch()
            batch.set(msgRef, docMap)
            batch.update(
                convRef,
                mapOf(
                    "lastMessagePreview" to safePreview,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "conversations/$conversationId/messages/$messageId")
            Result.failure(e)
        }
    }

    suspend fun reactToMessage(
        conversationId: String,
        messageId: String,
        emoji: String?,
    ): Result<Unit> {
        val myUid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val msgRef = db.collection("conversations")
                .document(conversationId)
                .collection("messages")
                .document(messageId)
            val updateValue: Any = if (emoji.isNullOrBlank()) {
                FieldValue.delete()
            } else {
                emoji.trim().take(8)
            }
            msgRef.update("reactions.$myUid", updateValue).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "conversations/$conversationId/messages/$messageId")
            Result.failure(e)
        }
    }

    suspend fun editEncryptedMessage(
        conversationId: String,
        messageId: String,
        aesKey: SecretKey,
        newContent: EncryptedMessageContent,
        editedAtLong: Long,
    ): Result<Unit> {
        auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val payloadJson = json.encodeToString(newContent)
        val encryptedBody = crypto.encryptText(aesKey, payloadJson, aad = "$conversationId|$messageId")
        return try {
            val msgRef = db.collection("conversations")
                .document(conversationId)
                .collection("messages")
                .document(messageId)
            msgRef.update(
                mapOf(
                    "ciphertextBase64" to encryptedBody.ciphertextBase64,
                    "ivBase64" to encryptedBody.ivBase64,
                    "editedAtLong" to editedAtLong,
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "conversations/$conversationId/messages/$messageId")
            Result.failure(e)
        }
    }

    suspend fun markMessagesAsRead(conversationId: String, messageIds: List<String>) {
        val myUid = auth.currentUser?.uid ?: return
        val distinctIds = messageIds.distinct()
        if (distinctIds.isEmpty()) return
        val messagesCol = db.collection("conversations").document(conversationId).collection("messages")
        distinctIds.chunked(BATCH_WRITE_LIMIT).forEach { chunk ->
            runCatching {
                val batch = db.batch()
                chunk.forEach { msgId ->
                    batch.update(messagesCol.document(msgId), "readByUids", FieldValue.arrayUnion(myUid))
                }
                batch.commit().await()
            }
        }
    }

    suspend fun sendEmailVerificationLink(): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        return runCatching {
            user.sendEmailVerification().await()
            Unit
        }
    }

    suspend fun reloadAndCheckEmailVerified(): Result<Boolean> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        return runCatching {
            user.reload().await()
            auth.currentUser?.isEmailVerified == true
        }
    }

    suspend fun updateEphemeralSetting(
        conversationId: String,
        ttlSeconds: Int,
        localProfile: UserProfile,
        memberUids: List<String>,
        aesKey: SecretKey?,
    ): Result<Unit> {
        val myUid = auth.currentUser?.uid
        val validTtl = if (ttlSeconds in listOf(-1, 0, 10, 30, 300)) ttlSeconds else 0
        return try {
            val convRef = db.collection("conversations").document(conversationId)
            val batch = db.batch()
            if (aesKey != null && myUid != null) {
                val label = if (validTtl == EphemeralPreset.OFF) {
                    "Disappearing messages turned off."
                } else {
                    "Disappearing messages set to ${EphemeralPreset.label(validTtl)}."
                }
                val messageId = UUID.randomUUID().toString()
                val myNick = localProfile.nickname.trim().ifBlank { auth.currentUser?.displayName ?: "NearChat User" }.take(40)
                val payloadJson = json.encodeToString(EncryptedMessageContent(body = label))
                val encryptedBody = crypto.encryptText(aesKey, payloadJson, aad = "$conversationId|$messageId")
                val docMap = buildMap<String, Any> {
                    put("memberUids", memberUids.distinct().take(25))
                    put("senderUid", myUid)
                    put("senderName", myNick)
                    put("senderAvatarEmoji", "")
                    put("senderAvatarColorIndex", localProfile.avatarColorIndex.coerceIn(0, 7))
                    put("senderBorderId", BorderIds.sanitize(localProfile.avatarBorderId))
                    put("type", MessageType.SYSTEM)
                    put("ciphertextBase64", encryptedBody.ciphertextBase64)
                    put("ivBase64", encryptedBody.ivBase64)
                    put("readByUids", listOf(myUid))
                    put("ttlSeconds", validTtl)
                    put("createdAt", FieldValue.serverTimestamp())
                }
                batch.set(convRef.collection("messages").document(messageId), docMap)
                batch.update(
                    convRef,
                    mapOf(
                        "ephemeralTtlSeconds" to validTtl,
                        "lastMessagePreview" to label.take(80),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            } else {
                batch.update(
                    convRef,
                    mapOf(
                        "ephemeralTtlSeconds" to validTtl,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "conversations/$conversationId")
            Result.failure(e)
        }
    }

    suspend fun deleteRelayMessage(conversationId: String, messageId: String) {
        try {
            db.collection("conversations")
                .document(conversationId)
                .collection("messages")
                .document(messageId)
                .delete()
                .await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "conversations/$conversationId/messages/$messageId")
        }
    }

    fun decryptMessageContent(
        aesKey: SecretKey,
        conversationId: String,
        doc: RelayMessageDoc,
    ): EncryptedMessageContent? {
        val plaintext = crypto.decryptText(
            aesKey = aesKey,
            ciphertextBase64 = doc.ciphertextBase64,
            ivBase64 = doc.ivBase64,
            aad = "$conversationId|${doc.id}",
        ) ?: return null
        return runCatching { json.decodeFromString<EncryptedMessageContent>(plaintext) }.getOrNull()
    }

    fun decryptMessageMedia(
        aesKey: SecretKey,
        conversationId: String,
        doc: RelayMessageDoc,
    ): ByteArray? {
        val ct = doc.mediaCiphertextBase64 ?: return null
        val iv = doc.mediaIvBase64 ?: return null
        return crypto.decryptBytes(
            aesKey = aesKey,
            ciphertextBase64 = ct,
            ivBase64 = iv,
            aad = "$conversationId|${doc.id}|media",
        )
    }

    suspend fun updateGroupMetadata(
        conversationId: String,
        groupDescription: String,
        memberRoles: Map<String, String>,
        blockedUids: List<String>,
    ): Result<Unit> {
        auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            db.collection("conversations").document(conversationId).update(
                mapOf(
                    "groupDescription" to groupDescription.trim().take(240),
                    "memberRoles" to memberRoles,
                    "blockedUids" to blockedUids.distinct().take(25),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "conversations/$conversationId")
            Result.failure(e)
        }
    }

    suspend fun updateGroupAppearance(
        conversationId: String,
        avatarThumbnailBase64: String?,
        bannerThumbnailBase64: String?,
    ): Result<Unit> {
        auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            db.collection("conversations").document(conversationId).update(
                mapOf(
                    "groupAvatarThumbnailBase64" to avatarThumbnailBase64,
                    "groupBannerThumbnailBase64" to bannerThumbnailBase64,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "conversations/$conversationId")
            Result.failure(e)
        }
    }

    suspend fun publishStory(story: StoryItem): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val safeStory = story.copy(
            authorUid = uid,
            authorName = story.authorName.trim().ifBlank { "NearChat User" }.take(40),
            authorBorderId = BorderIds.sanitize(story.authorBorderId),
            authorBadges = story.authorBadges.take(15),
            text = story.text.trim().take(300),
            gradientIndex = story.gradientIndex.coerceIn(0, 7),
        )
        return try {
            val map = buildMap<String, Any> {
                put("id", safeStory.id)
                put("authorUid", safeStory.authorUid)
                put("authorName", safeStory.authorName)
                put("authorAvatarColorIndex", safeStory.authorAvatarColorIndex.coerceIn(0, 7))
                put("authorBorderId", safeStory.authorBorderId)
                put("authorBadges", safeStory.authorBadges)
                put("text", safeStory.text)
                put("mediaType", safeStory.mediaType)
                put("gradientIndex", safeStory.gradientIndex)
                put("fontStyle", safeStory.fontStyle.takeIf { it in StoryFontStyle.all } ?: StoryFontStyle.CLEAN)
                put("textAlign", safeStory.textAlign.takeIf { it in StoryTextAlign.all } ?: StoryTextAlign.CENTER)
                safeStory.mediaBase64?.let { put("mediaBase64", it) }
                put("viewersList", safeStory.viewersList.take(50))
                put("reactions", safeStory.reactions)
                put("viewerTimestamps", safeStory.viewerTimestamps)
                put("createdAtLong", safeStory.createdAtLong)
                put("expiresAtLong", safeStory.expiresAtLong)
            }
            db.collection("stories").document(safeStory.id).set(map).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "stories/${safeStory.id}")
            Result.failure(e)
        }
    }

    fun observeStories(): Flow<List<StoryItem>> {
        val nowAtStart = System.currentTimeMillis()
        return db.collection("stories")
            .whereGreaterThan("expiresAtLong", nowAtStart)
            .orderBy("expiresAtLong", Query.Direction.DESCENDING)
            .limit(STORIES_PAGE_SIZE)
            .snapshots(MetadataChanges.INCLUDE)
            .map { snapshot ->
                val now = System.currentTimeMillis()
                snapshot.documents
                    .mapNotNull { it.toObject(StoryItem::class.java) }
                    .filter { it.expiresAtLong > now }
                    .sortedByDescending { it.createdAtLong }
            }
            .catch { e ->
                handleFirestoreError(e, OperationType.LIST, "stories")
            }
    }

    suspend fun markStoryViewed(storyId: String) {
        val uid = auth.currentUser?.uid ?: return
        runCatching {
            db.collection("stories").document(storyId)
                .update(
                    mapOf(
                        "viewersList" to FieldValue.arrayUnion(uid),
                        "viewerTimestamps.$uid" to System.currentTimeMillis(),
                    )
                )
                .await()
        }
    }

    suspend fun reactToStory(storyId: String, emoji: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanEmoji = emoji.trim().take(8)
        return try {
            db.collection("stories").document(storyId)
                .update("reactions.$uid", cleanEmoji)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "stories/$storyId")
            Result.failure(e)
        }
    }

    suspend fun deleteStory(storyId: String): Result<Unit> {
        auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            db.collection("stories").document(storyId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "stories/$storyId")
            Result.failure(e)
        }
    }

    suspend fun createCallSession(session: CallSessionDoc): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val safeSession = session.copy(callerUid = uid)
        return try {
            db.collection("calls").document(safeSession.callId).set(safeSession).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "calls/${safeSession.callId}")
            Result.failure(e)
        }
    }

    fun observeIncomingCalls(uid: String): Flow<List<CallSessionDoc>> {
        val cutoffAtStart = System.currentTimeMillis() - 90_000L
        return db.collection("calls")
            .whereArrayContains("memberUids", uid)
            .whereEqualTo("calleeUid", uid)
            .whereEqualTo("status", "RINGING")
            .whereGreaterThanOrEqualTo("updatedAtLong", cutoffAtStart)
            .limit(INCOMING_CALLS_PAGE_SIZE)
            .snapshots()
            .map { snapshot ->
                val cutoff = System.currentTimeMillis() - 90_000L
                snapshot.documents
                    .mapNotNull { it.toObject(CallSessionDoc::class.java) }
                    .filter { it.updatedAtLong >= cutoff }
            }
            .catch { }
    }

    fun observeCallSession(callId: String): Flow<CallSessionDoc?> {
        return db.collection("calls").document(callId)
            .snapshots()
            .map { it.toObject(CallSessionDoc::class.java) }
            .catch { }
    }

    suspend fun updateCallStatus(callId: String, status: String) {
        runCatching {
            db.collection("calls").document(callId).update(
                mapOf(
                    "status" to status,
                    "updatedAtLong" to System.currentTimeMillis(),
                )
            ).await()
        }
    }

    suspend fun sendCallSignal(callId: String, memberUids: List<String>, signalType: String, payloadBase64: String) {
        val uid = auth.currentUser?.uid ?: return
        val sigId = "sig_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
        val map = mapOf(
            "memberUids" to memberUids.distinct().take(2),
            "senderUid" to uid,
            "signalType" to signalType,
            "payloadBase64" to payloadBase64,
            "timestampLong" to System.currentTimeMillis(),
        )
        runCatching {
            db.collection("calls").document(callId)
                .collection("signals").document(sigId)
                .set(map).await()
        }
    }

    fun observeCallSignals(uid: String, callId: String): Flow<List<CallSignalDoc>> {
        return db.collection("calls").document(callId)
            .collection("signals")
            .whereArrayContains("memberUids", uid)
            .orderBy("timestampLong", Query.Direction.DESCENDING)
            .limit(CALL_SIGNALS_PAGE_SIZE)
            .snapshots()
            .map { snapshot ->
                snapshot.documents
                    .mapNotNull { it.toObject(CallSignalDoc::class.java) }
                    .asReversed()
            }
            .catch { }
    }

    suspend fun submitReport(
        reporterName: String,
        targetUid: String,
        targetName: String,
        reason: String,
        messageSnippet: String? = null,
    ): Result<UserReportDoc> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val doc = UserReportDoc(
            id = "rep_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(5)}",
            reporterUid = uid,
            reporterName = reporterName.trim().ifBlank { "User" }.take(40),
            targetUid = targetUid.ifBlank { targetName }.take(128),
            targetName = targetName.ifBlank { "User" }.take(60),
            reason = reason.trim().take(400),
            messageSnippet = messageSnippet?.take(200),
            timestampLong = System.currentTimeMillis(),
        )
        return try {
            db.collection("reports").document(doc.id).set(doc).await()
            Result.success(doc)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "reports/${doc.id}")
            Result.failure(e)
        }
    }

    fun observeReports(): Flow<List<UserReportDoc>> {
        return db.collection("reports")
            .orderBy("timestampLong", Query.Direction.DESCENDING)
            .limit(REPORTS_PAGE_SIZE)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { it.toObject(UserReportDoc::class.java) }
            }
            .catch { }
    }

    suspend fun grantPrivilegeByNumber(
        targetUserNumber: String,
        grantType: String,
        grantValue: String,
    ): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanNumber = targetUserNumber.trim().removePrefix("#")
        if (!cleanNumber.matches(USER_NUMBER_REGEX)) {
            return Result.failure(IllegalArgumentException("Enter a valid 6-digit user number."))
        }
        val doc = NumberGrantDoc(
            id = "grant_${cleanNumber}_${grantType}_${grantValue}",
            targetUserNumber = cleanNumber,
            grantType = grantType,
            grantValue = grantValue,
            grantedByEmail = user.email.orEmpty(),
            createdAtLong = System.currentTimeMillis(),
        )
        return try {
            db.collection("number_grants").document(doc.id).set(doc).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "number_grants/${doc.id}")
            Result.failure(e)
        }
    }

    fun observeGrantsForNumber(userNumber: String): Flow<List<NumberGrantDoc>> {
        val clean = userNumber.trim()
        if (!clean.matches(USER_NUMBER_REGEX)) {
            return kotlinx.coroutines.flow.flowOf(emptyList())
        }
        return db.collection("number_grants")
            .whereEqualTo("targetUserNumber", clean)
            .limit(20)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { it.toObject(NumberGrantDoc::class.java) }
            }
            .catch { }
    }

    suspend fun banUser(
        targetId: String,
        reason: String,
        durationMs: Long = 0L,
        adminNotes: String = "",
        bannedUserNumber: String = "",
    ): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        if (!AvatarBordersCatalog.isDiamondVipEmail(user.email)) {
            return Result.failure(IllegalStateException("VIP admin privileges required"))
        }
        val cleanTarget = targetId.trim().removePrefix("#")
        val cleanReason = reason.trim().ifBlank { "Violation of community standards" }.take(300)
        val cleanNotes = adminNotes.trim().take(300)
        val cleanNumber = bannedUserNumber.trim().removePrefix("#")
            .takeIf { it.matches(USER_NUMBER_REGEX) }.orEmpty()
        val now = System.currentTimeMillis()
        val expiresAt = if (durationMs > 0L) now + durationMs else 0L
        val banId = banDocIdFor(cleanTarget)
        val doc = BannedUserDoc(
            id = banId,
            targetId = cleanTarget,
            reason = cleanReason,
            adminNotes = cleanNotes,
            bannedUserNumber = cleanNumber,
            appealContact = "eyediamond89@gmail.com",
            bannedByEmail = user.email.orEmpty(),
            bannedAtLong = now,
            expiresAtLong = expiresAt,
        )
        return try {
            val batch = db.batch()
            batch.set(db.collection("banned_users").document(doc.id), doc)
            if (cleanNumber.isNotBlank()) {
                val numberBanId = banDocIdFor(cleanNumber)
                if (numberBanId != doc.id) {
                    batch.set(
                        db.collection("banned_users").document(numberBanId),
                        doc.copy(id = numberBanId, targetId = cleanNumber),
                    )
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "banned_users/${doc.id}")
            Result.failure(e)
        }
    }

    suspend fun isUserNumberBanned(userNumber: String): Boolean {
        val clean = userNumber.trim().removePrefix("#")
        if (!clean.matches(USER_NUMBER_REGEX)) return false
        return try {
            val snap = db.collection("banned_users").document(banDocIdFor(clean)).get().await()
            val doc = snap.toObject(BannedUserDoc::class.java)
            doc != null && doc.isActive()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    suspend fun unbanUser(banId: String): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        if (!AvatarBordersCatalog.isDiamondVipEmail(user.email)) {
            return Result.failure(IllegalStateException("VIP admin privileges required"))
        }
        val cleanId = banId.trim()
        return try {
            db.collection("banned_users").document(cleanId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "banned_users/$cleanId")
            Result.failure(e)
        }
    }

    fun observeBannedUsers(): Flow<List<BannedUserDoc>> {
        return db.collection("banned_users")
            .orderBy("bannedAtLong", Query.Direction.DESCENDING)
            .limit(BANS_PAGE_SIZE)
            .snapshots()
            .map { snapshot ->
                val now = System.currentTimeMillis()
                snapshot.documents
                    .mapNotNull { it.toObject(BannedUserDoc::class.java) }
                    .filter { it.isActive(now) }
            }
            .catch { }
    }

    /**
     * Checks only the current user's deterministic ban document IDs (uid, email, userNumber)
     * so non-VIP clients never list the /banned_users collection.
     */
    fun observeSelfBanStatus(uid: String, email: String?, userNumber: String): Flow<BannedUserDoc?> {
        val candidateIds = buildList {
            if (uid.isNotBlank()) add(banDocIdFor(uid))
            if (!email.isNullOrBlank()) add(banDocIdFor(email))
            if (userNumber.matches(USER_NUMBER_REGEX)) add(banDocIdFor(userNumber))
        }.distinct()
        if (candidateIds.isEmpty()) return flowOf(null)
        val docFlows = candidateIds.map { banId ->
            db.collection("banned_users").document(banId)
                .snapshots()
                .map { snap -> snap.toObject(BannedUserDoc::class.java) }
                .catch { emit(null) }
        }
        return combine(docFlows) { docs ->
            val now = System.currentTimeMillis()
            docs.firstOrNull { it != null && it.isActive(now) }
        }
    }

    fun isSignedIn(): Boolean = auth.currentUser != null

    fun currentUserUid(): String? = auth.currentUser?.uid

    fun encodeBytesForSizeCheck(bytes: ByteArray): Int =
        Base64.encodeToString(bytes, Base64.NO_WRAP).length
}
