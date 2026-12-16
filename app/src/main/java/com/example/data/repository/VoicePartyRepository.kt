package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.example.data.model.AdminRole
import com.example.data.model.AppDistributionConfig
import com.example.data.model.AvatarCatalog
import com.example.data.model.Conversation
import com.example.data.model.DirectMessage
import com.example.data.model.FollowEdge
import com.example.data.model.GiftRecord
import com.example.data.model.PrivateUserAccount
import com.example.data.model.PublicProfile
import com.example.data.model.RoomMessage
import com.example.data.model.RoomParticipant
import com.example.data.model.SafetyReport
import com.example.data.model.VirtualGift
import com.example.data.model.VoiceRoom
import com.example.data.model.WebRtcSignal
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.abs

class VoicePartyRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private var lastMessageSentAtMs: Long = 0L
    private var lastGiftSentAtMs: Long = 0L

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun currentEmail(): String? = auth.currentUser?.email

    fun isBootstrappedAdminEmail(): Boolean {
        val user = auth.currentUser ?: return false
        return user.isEmailVerified && user.email == BOOTSTRAPPED_ADMIN_EMAIL
    }

    // --- USER PROFILE & ACCOUNT STREAMS ---

    fun observeMyPublicProfile(uid: String): Flow<PublicProfile?> =
        db.collection("publicProfiles").document(uid)
            .snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) null
                else snapshot.toObject(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                handleStreamError(error, OperationType.GET, "publicProfiles/$uid", uid)
            }

    fun observeMyPrivateAccount(uid: String): Flow<PrivateUserAccount?> =
        db.collection("users").document(uid)
            .snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) null
                else snapshot.toObject(PrivateUserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                handleStreamError(error, OperationType.GET, "users/$uid", uid)
            }

    fun observeMyAdminRole(uid: String): Flow<AdminRole?> =
        db.collection("admins").document(uid)
            .snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) null
                else snapshot.toObject(AdminRole::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                handleStreamError(error, OperationType.GET, "admins/$uid", uid)
            }

    fun observeActiveProfiles(): Flow<List<PublicProfile>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("publicProfiles")
                .whereEqualTo("accountStatus", "active")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.popularityPoints }
                }
                .catch { error ->
                    handleStreamError(error, OperationType.LIST, "publicProfiles", uid)
                }
        )
    }

    fun observeAllProfilesForAdmin(): Flow<List<PublicProfile>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("publicProfiles")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    handleStreamError(error, OperationType.LIST, "publicProfiles", uid)
                }
        )
    }

    fun observeFollowing(uid: String): Flow<List<FollowEdge>> =
        db.collection("users").document(uid).collection("following")
            .snapshots()
            .map { it.toObjects(FollowEdge::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                handleStreamError(error, OperationType.LIST, "users/$uid/following", uid)
            }

    fun observeFollowers(uid: String): Flow<List<FollowEdge>> =
        db.collection("users").document(uid).collection("followers")
            .snapshots()
            .map { it.toObjects(FollowEdge::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                handleStreamError(error, OperationType.LIST, "users/$uid/followers", uid)
            }

    fun observeBlockedUsers(uid: String): Flow<List<FollowEdge>> =
        db.collection("users").document(uid).collection("blocked")
            .snapshots()
            .map { it.toObjects(FollowEdge::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                handleStreamError(error, OperationType.LIST, "users/$uid/blocked", uid)
            }

    fun observeReceivedGifts(uid: String): Flow<List<GiftRecord>> =
        db.collection("users").document(uid).collection("receivedGifts")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(GiftRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                handleStreamError(error, OperationType.LIST, "users/$uid/receivedGifts", uid)
            }

    // --- PROFILE CREATION & UPDATES ---

    suspend fun ensureOrCreateProfile(
        usernameInput: String,
        gender: String,
        bio: String,
        avatarKey: String,
        avatarUrl: String?,
        communityRulesAccepted: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val cleanUsername = usernameInput.trim().take(30).ifBlank { "PartyGuest" }
                .let { if (it.length < 2) "${it}VP" else it }
            val cleanBio = bio.trim().take(200)
            val validGender = if (gender in ALLOWED_GENDERS) gender else "Prefer not to say"
            val validAvatar = avatarKey.ifBlank { AvatarCatalog.keys.first() }.take(100)
            val shortId = "VP-" + (100000 + abs(uid.hashCode()) % 899999).toString()

            val batch = db.batch()
            val publicRef = db.collection("publicProfiles").document(uid)
            val privateRef = db.collection("users").document(uid)

            val publicPayload = mutableMapOf<String, Any>(
                "userId" to uid,
                "shortId" to shortId,
                "username" to cleanUsername,
                "bio" to cleanBio,
                "gender" to validGender,
                "avatarKey" to validAvatar,
                "online" to true,
                "popularityPoints" to 0L,
                "receivedGiftsCount" to 0L,
                "followersCount" to 0L,
                "followingCount" to 0L,
                "accountStatus" to "active",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!avatarUrl.isNullOrBlank()) {
                publicPayload["avatarUrl"] = avatarUrl.take(500)
            }

            val privatePayload = mutableMapOf<String, Any>(
                "userId" to uid,
                "allowPrivateMessages" to true,
                "showOnlineStatus" to true,
                "communityRulesAccepted" to communityRulesAccepted,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            currentEmail()?.takeIf { it.isNotBlank() }?.let {
                privatePayload["email"] = it.take(200)
            }

            batch.set(publicRef, publicPayload)
            batch.set(privateRef, privatePayload)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "publicProfiles/$uid")
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        username: String,
        bio: String,
        gender: String,
        avatarKey: String,
        avatarUrl: String?
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val cleanUsername = username.trim().take(30)
            require(cleanUsername.length >= 2) { "Username must be at least 2 characters" }
            val cleanBio = bio.trim().take(200)
            val validGender = if (gender in ALLOWED_GENDERS) gender else "Prefer not to say"
            val updates = mutableMapOf<String, Any>(
                "username" to cleanUsername,
                "bio" to cleanBio,
                "gender" to validGender,
                "avatarKey" to avatarKey.ifBlank { "aurora" }.take(100),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!avatarUrl.isNullOrBlank()) {
                updates["avatarUrl"] = avatarUrl.take(500)
            }
            db.collection("publicProfiles").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "publicProfiles/$uid")
            Result.failure(e)
        }
    }

    suspend fun updateOnlineStatus(online: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        return try {
            val snap = db.collection("publicProfiles").document(uid).get().await()
            if (snap.exists()) {
                db.collection("publicProfiles").document(uid)
                    .update(mapOf("online" to online, "updatedAt" to FieldValue.serverTimestamp()))
                    .await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "publicProfiles/$uid")
            Result.failure(e)
        }
    }

    suspend fun updatePrivacySettings(allowDms: Boolean, showOnline: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val batch = db.batch()
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "allowPrivateMessages" to allowDms,
                    "showOnlineStatus" to showOnline,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("publicProfiles").document(uid),
                mapOf(
                    "online" to showOnline,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    // --- FOLLOW / UNFOLLOW / BLOCK ---

    suspend fun toggleFollow(myProfile: PublicProfile, target: PublicProfile, currentlyFollowing: Boolean): Result<Unit> {
        val uid = requireUserId()
        if (target.userId == uid) return Result.success(Unit)
        return try {
            val batch = db.batch()
            val myFollowingRef = db.collection("users").document(uid).collection("following").document(target.userId)
            val theirFollowerRef = db.collection("users").document(target.userId).collection("followers").document(uid)
            val myProfileRef = db.collection("publicProfiles").document(uid)
            val targetProfileRef = db.collection("publicProfiles").document(target.userId)

            if (currentlyFollowing) {
                batch.delete(myFollowingRef)
                batch.delete(theirFollowerRef)
                batch.update(myProfileRef, mapOf("followingCount" to FieldValue.increment(-1L), "updatedAt" to FieldValue.serverTimestamp()))
                batch.update(targetProfileRef, mapOf("followersCount" to FieldValue.increment(-1L), "updatedAt" to FieldValue.serverTimestamp()))
            } else {
                batch.set(
                    myFollowingRef,
                    mapOf(
                        "targetUserId" to target.userId,
                        "username" to target.username.take(30),
                        "avatarKey" to target.avatarKey.take(100),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    theirFollowerRef,
                    mapOf(
                        "targetUserId" to uid,
                        "username" to myProfile.username.take(30),
                        "avatarKey" to myProfile.avatarKey.take(100),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(myProfileRef, mapOf("followingCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp()))
                batch.update(targetProfileRef, mapOf("followersCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp()))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid/following/${target.userId}")
            Result.failure(e)
        }
    }

    suspend fun blockUser(target: PublicProfile): Result<Unit> {
        val uid = requireUserId()
        return try {
            db.collection("users").document(uid).collection("blocked").document(target.userId)
                .set(
                    mapOf(
                        "targetUserId" to target.userId,
                        "username" to target.username.take(30),
                        "avatarKey" to target.avatarKey.take(100),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/$uid/blocked/${target.userId}")
            Result.failure(e)
        }
    }

    suspend fun unblockUser(targetUserId: String): Result<Unit> {
        val uid = requireUserId()
        return try {
            db.collection("users").document(uid).collection("blocked").document(targetUserId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid/blocked/$targetUserId")
            Result.failure(e)
        }
    }

    // --- VOICE ROOMS ---

    fun observeLiveRooms(): Flow<List<VoiceRoom>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("rooms")
                .whereEqualTo("status", "live")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(VoiceRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.trendingScore }
                }
                .catch { error ->
                    handleStreamError(error, OperationType.LIST, "rooms", uid)
                }
        )
    }

    fun observeAllRoomsForAdmin(): Flow<List<VoiceRoom>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("rooms")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(VoiceRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    handleStreamError(error, OperationType.LIST, "rooms", uid)
                }
        )
    }

    fun observeRoom(roomId: String): Flow<VoiceRoom?> =
        db.collection("rooms").document(roomId)
            .snapshots()
            .map { snap ->
                if (!snap.exists()) null
                else snap.toObject(VoiceRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                handleStreamError(error, OperationType.GET, "rooms/$roomId", auth.currentUser?.uid ?: "")
            }

    fun observeRoomParticipants(roomId: String): Flow<List<RoomParticipant>> =
        db.collection("rooms").document(roomId).collection("participants")
            .whereEqualTo("roomId", roomId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(RoomParticipant::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(compareBy<RoomParticipant> { if (it.seatIndex >= 0) it.seatIndex else 999L }.thenBy { it.joinedAt ?: Timestamp(0, 0) })
            }
            .catch { error ->
                handleStreamError(error, OperationType.LIST, "rooms/$roomId/participants", auth.currentUser?.uid ?: "")
            }

    fun observeRoomMessages(roomId: String): Flow<List<RoomMessage>> =
        db.collection("rooms").document(roomId).collection("messages")
            .whereEqualTo("roomId", roomId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(RoomMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                handleStreamError(error, OperationType.LIST, "rooms/$roomId/messages", auth.currentUser?.uid ?: "")
            }

    fun observeIncomingSignals(roomId: String, uid: String): Flow<List<WebRtcSignal>> =
        db.collection("rooms").document(roomId).collection("signals")
            .whereEqualTo("toUid", uid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(WebRtcSignal::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                handleStreamError(error, OperationType.LIST, "rooms/$roomId/signals", uid)
            }

    suspend fun createRoom(
        title: String,
        topic: String,
        category: String,
        coverKey: String,
        hostProfile: PublicProfile,
        visibility: String = "public",
        roomPin: String = "",
        maxSpeakers: Long = 8L
    ): Result<String> {
        val uid = requireUserId()
        return try {
            val cleanTitle = title.trim().take(60)
            require(cleanTitle.length >= 2) { "Room title must be at least 2 characters" }
            val validCategory = if (category in ROOM_CATEGORIES) category else "Talk"
            val validVisibility = if (visibility == "private") "private" else "public"
            val cleanPin = if (validVisibility == "private") roomPin.trim().take(8) else ""
            val validMaxSpeakers = if (maxSpeakers == 12L) 12L else 8L
            val roomRef = db.collection("rooms").document()
            val roomId = roomRef.id
            val shortRoomId = (100000 + abs(roomId.hashCode()) % 899999).toString()

            val batch = db.batch()
            val roomPayload = mutableMapOf<String, Any>(
                "shortRoomId" to shortRoomId,
                "title" to cleanTitle,
                "topic" to topic.trim().take(120),
                "category" to validCategory,
                "ownerId" to uid,
                "ownerName" to hostProfile.username.take(30),
                "ownerAvatarKey" to hostProfile.avatarKey.take(100),
                "coverKey" to coverKey.ifBlank { "music" }.take(50),
                "visibility" to validVisibility,
                "roomPin" to cleanPin,
                "status" to "live",
                "participantCount" to 1L,
                "speakerCount" to 1L,
                "maxSpeakers" to validMaxSpeakers,
                "moderatorIds" to emptyList<String>(),
                "pinnedNotice" to "Welcome to $cleanTitle! Be respectful and enjoy the party.",
                "trendingScore" to 10L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            batch.set(roomRef, roomPayload)
            batch.set(
                roomRef.collection("participants").document(uid),
                mapOf(
                    "userId" to uid,
                    "roomId" to roomId,
                    "username" to hostProfile.username.take(30),
                    "avatarKey" to hostProfile.avatarKey.take(100),
                    "role" to "owner",
                    "seatIndex" to 0L,
                    "muted" to false,
                    "speaking" to false,
                    "handRaised" to false,
                    "joinedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                roomRef.collection("messages").document(),
                mapOf(
                    "roomId" to roomId,
                    "senderId" to uid,
                    "senderName" to hostProfile.username.take(30),
                    "senderAvatarKey" to hostProfile.avatarKey.take(100),
                    "type" to "system",
                    "text" to "${hostProfile.username} started the voice party!",
                    "giftValue" to 0L,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(roomId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "rooms")
            Result.failure(e)
        }
    }

    suspend fun joinRoomAsListener(roomId: String, profile: PublicProfile, isOwner: Boolean): Result<Unit> {
        val uid = requireUserId()
        return try {
            val roomRef = db.collection("rooms").document(roomId)
            val roomSnap = roomRef.get().await()
            if (!roomSnap.exists() || roomSnap.getString("status") == "ended") {
                return Result.failure(IllegalStateException("This voice room has ended"))
            }
            val actualOwner = isOwner || (roomSnap.getString("ownerId") == uid)
            val partRef = roomRef.collection("participants").document(uid)
            val existingSnap = partRef.get().await()
            if (!existingSnap.exists()) {
                val batch = db.batch()
                batch.set(
                    partRef,
                    mapOf(
                        "userId" to uid,
                        "roomId" to roomId,
                        "username" to profile.username.take(30),
                        "avatarKey" to profile.avatarKey.take(100),
                        "role" to if (actualOwner) "owner" else "listener",
                        "seatIndex" to if (actualOwner) 0L else -1L,
                        "muted" to !actualOwner,
                        "speaking" to false,
                        "handRaised" to false,
                        "joinedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    roomRef,
                    mapOf(
                        "participantCount" to FieldValue.increment(1L),
                        "speakerCount" to FieldValue.increment(if (actualOwner) 1L else 0L),
                        "trendingScore" to FieldValue.increment(2L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    roomRef.collection("messages").document(),
                    mapOf(
                        "roomId" to roomId,
                        "senderId" to uid,
                        "senderName" to profile.username.take(30),
                        "senderAvatarKey" to profile.avatarKey.take(100),
                        "type" to "system",
                        "text" to "${profile.username} joined the room",
                        "giftValue" to 0L,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "rooms/$roomId/participants/$uid")
            Result.failure(e)
        }
    }

    suspend fun leaveRoom(roomId: String, currentParticipant: RoomParticipant?): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        return try {
            val partRef = db.collection("rooms").document(roomId).collection("participants").document(uid)
            val snap = partRef.get().await()
            if (snap.exists()) {
                val wasSpeaker = (snap.getLong("seatIndex") ?: -1L) >= 0L
                val roomRef = db.collection("rooms").document(roomId)
                val roomSnap = roomRef.get().await()
                val roomIsLive = roomSnap.exists() && roomSnap.getString("status") == "live"
                if (roomIsLive) {
                    val curPart = (roomSnap.getLong("participantCount") ?: 1L).coerceAtLeast(1L)
                    val curSpk = (roomSnap.getLong("speakerCount") ?: 0L)
                    val batch = db.batch()
                    batch.delete(partRef)
                    batch.update(
                        roomRef,
                        mapOf(
                            "participantCount" to (curPart - 1L).coerceAtLeast(0L),
                            "speakerCount" to if (wasSpeaker) (curSpk - 1L).coerceAtLeast(0L) else curSpk,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    try {
                        batch.commit().await()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        // Room may have ended or user status changed concurrently; still clean up own participant doc
                        partRef.delete().await()
                    }
                } else {
                    partRef.delete().await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "rooms/$roomId/participants/$uid")
            Result.failure(e)
        }
    }

    suspend fun takeSeatOrStepDown(
        roomId: String,
        targetParticipant: RoomParticipant,
        newSeatIndex: Long,
        newRole: String,
        wasSpeaker: Boolean
    ): Result<Unit> {
        requireUserId()
        return try {
            val becomingSpeaker = newSeatIndex >= 0L
            val batch = db.batch()
            batch.update(
                db.collection("rooms").document(roomId).collection("participants").document(targetParticipant.userId),
                mapOf(
                    "seatIndex" to newSeatIndex,
                    "role" to newRole,
                    "muted" to !becomingSpeaker,
                    "handRaised" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val speakerDelta = when {
                !wasSpeaker && becomingSpeaker -> 1L
                wasSpeaker && !becomingSpeaker -> -1L
                else -> 0L
            }
            if (speakerDelta != 0L) {
                batch.update(
                    db.collection("rooms").document(roomId),
                    mapOf(
                        "speakerCount" to FieldValue.increment(speakerDelta),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "rooms/$roomId/participants/${targetParticipant.userId}")
            Result.failure(e)
        }
    }

    suspend fun setParticipantMuted(roomId: String, targetUserId: String, muted: Boolean): Result<Unit> {
        requireUserId()
        return try {
            db.collection("rooms").document(roomId).collection("participants").document(targetUserId)
                .update(mapOf("muted" to muted, "speaking" to !muted, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "rooms/$roomId/participants/$targetUserId")
            Result.failure(e)
        }
    }

    suspend fun setRaiseHand(roomId: String, raised: Boolean): Result<Unit> {
        val uid = requireUserId()
        return try {
            db.collection("rooms").document(roomId).collection("participants").document(uid)
                .update(mapOf("handRaised" to raised, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "rooms/$roomId/participants/$uid")
            Result.failure(e)
        }
    }

    suspend fun toggleModeratorInRoom(room: VoiceRoom, targetUserId: String, makeModerator: Boolean): Result<Unit> {
        requireUserId()
        return try {
            val updatedMods = if (makeModerator) {
                (room.moderatorIds + targetUserId).distinct().take(10)
            } else {
                room.moderatorIds.filterNot { it == targetUserId }
            }
            val batch = db.batch()
            batch.update(
                db.collection("rooms").document(room.id),
                mapOf("moderatorIds" to updatedMods, "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.update(
                db.collection("rooms").document(room.id).collection("participants").document(targetUserId),
                mapOf(
                    "role" to if (makeModerator) "moderator" else "speaker",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "rooms/${room.id}")
            Result.failure(e)
        }
    }

    suspend fun kickParticipant(roomId: String, target: RoomParticipant): Result<Unit> {
        requireUserId()
        return try {
            val batch = db.batch()
            batch.delete(db.collection("rooms").document(roomId).collection("participants").document(target.userId))
            batch.update(
                db.collection("rooms").document(roomId),
                mapOf(
                    "participantCount" to FieldValue.increment(-1L),
                    "speakerCount" to FieldValue.increment(if (target.seatIndex >= 0L) -1L else 0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "rooms/$roomId/participants/${target.userId}")
            Result.failure(e)
        }
    }

    suspend fun updatePinnedNotice(roomId: String, notice: String): Result<Unit> {
        requireUserId()
        return try {
            db.collection("rooms").document(roomId)
                .update(mapOf("pinnedNotice" to notice.trim().take(200), "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "rooms/$roomId")
            Result.failure(e)
        }
    }

    suspend fun endRoom(roomId: String): Result<Unit> {
        requireUserId()
        return try {
            db.collection("rooms").document(roomId)
                .update(
                    mapOf(
                        "status" to "ended",
                        "participantCount" to 0L,
                        "speakerCount" to 0L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "rooms/$roomId")
            Result.failure(e)
        }
    }

    // --- ROOM MESSAGES, REACTIONS & VIRTUAL GIFTS ---

    suspend fun sendRoomMessage(
        roomId: String,
        sender: PublicProfile,
        text: String,
        type: String = "text"
    ): Result<Unit> {
        val uid = requireUserId()
        val now = System.currentTimeMillis()
        if (now - lastMessageSentAtMs < 600L) {
            return Result.failure(IllegalStateException("Slow down — anti-spam cooldown active."))
        }
        lastMessageSentAtMs = now
        return try {
            val cleanText = text.trim().take(500)
            require(cleanText.isNotEmpty()) { "Message cannot be empty" }
            db.collection("rooms").document(roomId).collection("messages").document()
                .set(
                    mapOf(
                        "roomId" to roomId,
                        "senderId" to uid,
                        "senderName" to sender.username.take(30),
                        "senderAvatarKey" to sender.avatarKey.take(100),
                        "type" to type,
                        "text" to cleanText,
                        "giftValue" to 0L,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "rooms/$roomId/messages")
            Result.failure(e)
        }
    }

    suspend fun deleteRoomMessage(roomId: String, messageId: String): Result<Unit> {
        requireUserId()
        return try {
            db.collection("rooms").document(roomId).collection("messages").document(messageId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "rooms/$roomId/messages/$messageId")
            Result.failure(e)
        }
    }

    suspend fun sendVirtualGift(
        roomId: String,
        sender: PublicProfile,
        recipientId: String,
        recipientName: String,
        gift: VirtualGift
    ): Result<Unit> {
        val uid = requireUserId()
        val now = System.currentTimeMillis()
        if (now - lastGiftSentAtMs < 800L) {
            return Result.failure(IllegalStateException("Please wait a moment before sending another gift."))
        }
        lastGiftSentAtMs = now
        return try {
            val batch = db.batch()
            val msgRef = db.collection("rooms").document(roomId).collection("messages").document()
            batch.set(
                msgRef,
                mapOf(
                    "roomId" to roomId,
                    "senderId" to uid,
                    "senderName" to sender.username.take(30),
                    "senderAvatarKey" to sender.avatarKey.take(100),
                    "type" to "gift",
                    "text" to "sent ${gift.emoji} ${gift.name} (+${gift.points} pts) to $recipientName",
                    "giftId" to gift.id,
                    "giftName" to gift.name,
                    "giftValue" to gift.points,
                    "recipientId" to recipientId,
                    "recipientName" to recipientName.take(30),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            val giftRecordRef = db.collection("users").document(recipientId).collection("receivedGifts").document()
            batch.set(
                giftRecordRef,
                mapOf(
                    "senderId" to uid,
                    "senderName" to sender.username.take(30),
                    "recipientId" to recipientId,
                    "roomId" to roomId,
                    "giftId" to gift.id,
                    "giftName" to gift.name,
                    "giftEmoji" to gift.emoji,
                    "points" to gift.points,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("publicProfiles").document(recipientId),
                mapOf(
                    "popularityPoints" to FieldValue.increment(gift.points),
                    "receivedGiftsCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("rooms").document(roomId),
                mapOf(
                    "trendingScore" to FieldValue.increment(gift.points / 5L + 1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "rooms/$roomId/messages")
            Result.failure(e)
        }
    }

    // --- WEBRTC SIGNALING ---

    suspend fun sendWebRtcSignal(
        roomId: String,
        toUid: String,
        type: String,
        sdp: String?,
        candidate: String?,
        sdpMid: String?,
        sdpMLineIndex: Long?
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val payload = mutableMapOf<String, Any>(
                "roomId" to roomId,
                "fromUid" to uid,
                "toUid" to toUid,
                "type" to type,
                "createdAt" to FieldValue.serverTimestamp()
            )
            sdp?.let { payload["sdp"] = it.take(25000) }
            candidate?.let { payload["candidate"] = it.take(2000) }
            sdpMid?.let { payload["sdpMid"] = it.take(100) }
            sdpMLineIndex?.let { payload["sdpMLineIndex"] = it }

            db.collection("rooms").document(roomId).collection("signals").document().set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "rooms/$roomId/signals")
            Result.failure(e)
        }
    }

    suspend fun consumeWebRtcSignal(roomId: String, signalId: String) {
        try {
            db.collection("rooms").document(roomId).collection("signals").document(signalId).delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "rooms/$roomId/signals/$signalId")
        }
    }

    // --- DIRECT MESSAGING ---

    fun observeConversations(uid: String): Flow<List<Conversation>> =
        db.collection("conversations")
            .whereArrayContains("participantIds", uid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                handleStreamError(error, OperationType.LIST, "conversations", uid)
            }

    fun observeDirectMessages(conversationId: String, uid: String): Flow<List<DirectMessage>> =
        db.collection("conversations").document(conversationId).collection("messages")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(DirectMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                handleStreamError(error, OperationType.LIST, "conversations/$conversationId/messages", uid)
            }

    suspend fun sendDirectMessage(
        myProfile: PublicProfile,
        otherUser: PublicProfile,
        text: String
    ): Result<String> {
        val uid = requireUserId()
        return try {
            val cleanText = text.trim().take(500)
            require(cleanText.isNotEmpty()) { "Message cannot be empty" }
            val members = listOf(uid, otherUser.userId).sorted()
            val conversationId = "${members[0]}_${members[1]}"
            val convRef = db.collection("conversations").document(conversationId)
            val convSnap = convRef.get().await()

            val namesMap = mapOf(uid to myProfile.username, otherUser.userId to otherUser.username)
            val avatarsMap = mapOf(uid to myProfile.avatarKey, otherUser.userId to otherUser.avatarKey)

            val batch = db.batch()
            if (!convSnap.exists()) {
                batch.set(
                    convRef,
                    mapOf(
                        "participantIds" to members,
                        "participantNames" to namesMap,
                        "participantAvatars" to avatarsMap,
                        "lastMessage" to cleanText,
                        "lastSenderId" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.update(
                    convRef,
                    mapOf(
                        "participantNames" to namesMap,
                        "participantAvatars" to avatarsMap,
                        "lastMessage" to cleanText,
                        "lastSenderId" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.set(
                convRef.collection("messages").document(),
                mapOf(
                    "conversationId" to conversationId,
                    "memberUids" to members,
                    "senderId" to uid,
                    "text" to cleanText,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(conversationId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "conversations")
            Result.failure(e)
        }
    }

    // --- SAFETY REPORTS & ADMIN PANEL ---

    fun observeMyReports(uid: String): Flow<List<SafetyReport>> =
        db.collection("reports")
            .whereEqualTo("reporterId", uid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(SafetyReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                handleStreamError(error, OperationType.LIST, "reports", uid)
            }

    fun observeAllReportsForAdmin(): Flow<List<SafetyReport>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("reports")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(SafetyReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    handleStreamError(error, OperationType.LIST, "reports", uid)
                }
        )
    }

    fun observeAdminRoles(): Flow<List<AdminRole>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("admins")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(AdminRole::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    handleStreamError(error, OperationType.LIST, "admins", uid)
                }
        )
    }

    suspend fun submitReport(
        reporter: PublicProfile,
        targetUserId: String?,
        targetRoomId: String?,
        targetName: String,
        reason: String,
        details: String
    ): Result<Unit> {
        val uid = requireUserId()
        return try {
            val payload = mutableMapOf<String, Any>(
                "reporterId" to uid,
                "reporterName" to reporter.username.take(30),
                "targetName" to targetName.trim().take(60).ifBlank { "Reported Content" },
                "reason" to if (reason in REPORT_REASONS) reason else "Other",
                "details" to details.trim().take(500).ifBlank { "Flagged by user" },
                "status" to "pending",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            targetUserId?.takeIf { it.isNotBlank() }?.let { payload["targetUserId"] = it }
            targetRoomId?.takeIf { it.isNotBlank() }?.let { payload["targetRoomId"] = it }

            db.collection("reports").document().set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "reports")
            Result.failure(e)
        }
    }

    suspend fun adminSetUserAccountStatus(targetUserId: String, status: String): Result<Unit> {
        requireUserId()
        return try {
            db.collection("publicProfiles").document(targetUserId)
                .update(mapOf("accountStatus" to status, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "publicProfiles/$targetUserId")
            Result.failure(e)
        }
    }

    suspend fun adminGrantOrRevokeRole(targetUserId: String, grant: Boolean, role: String = "moderator"): Result<Unit> {
        val uid = requireUserId()
        return try {
            val ref = db.collection("admins").document(targetUserId)
            if (grant) {
                ref.set(
                    mapOf(
                        "userId" to targetUserId,
                        "grantedBy" to uid,
                        "role" to role,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "admins/$targetUserId")
            Result.failure(e)
        }
    }

    suspend fun adminUpdateReportStatus(reportId: String, status: String, note: String?): Result<Unit> {
        requireUserId()
        return try {
            val updates = mutableMapOf<String, Any>(
                "status" to status,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            note?.trim()?.take(300)?.takeIf { it.isNotEmpty() }?.let { updates["adminNote"] = it }
            db.collection("reports").document(reportId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "reports/$reportId")
            Result.failure(e)
        }
    }

    fun observeAppDistributionConfig(): Flow<AppDistributionConfig?> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("appConfig").document("distribution")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) snap.toObject(AppDistributionConfig::class.java)
                    else null
                }
                .catch { error ->
                    handleStreamError(error, OperationType.GET, "appConfig/distribution", uid)
                }
        )
    }

    suspend fun adminUpdateAppDistributionConfig(
        apkDownloadUrl: String,
        versionName: String,
        releaseNotes: String
    ): Result<Unit> {
        val uid = requireUserId()
        val cleanUrl = apkDownloadUrl.trim().take(500)
        if (cleanUrl.isNotEmpty() && !cleanUrl.startsWith("https://")) {
            return Result.failure(IllegalArgumentException("Download URL must start with https://"))
        }
        return try {
            db.collection("appConfig").document("distribution")
                .set(
                    mapOf(
                        "apkDownloadUrl" to cleanUrl,
                        "versionName" to versionName.trim().take(30).ifBlank { "1.0" },
                        "releaseNotes" to releaseNotes.trim().take(300),
                        "updatedBy" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "appConfig/distribution")
            Result.failure(e)
        }
    }

    private suspend fun handleStreamError(
        error: Throwable,
        op: OperationType,
        path: String,
        uid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
        throw error
    }

    companion object {
        const val BOOTSTRAPPED_ADMIN_EMAIL = "jaishreeraam982943@gmail.com"
        val ALLOWED_GENDERS = listOf("Male", "Female", "Non-binary", "Prefer not to say")
        val ROOM_CATEGORIES = listOf("Music", "Friends", "Gaming", "Fun", "Talk")
        val REPORT_REASONS = listOf("Harassment", "Spam", "Inappropriate Audio", "Underage Safety", "Other")
    }
}
