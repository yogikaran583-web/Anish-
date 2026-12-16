package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class RoomCategory(val label: String) {
    ALL("All"),
    MUSIC("Music"),
    FRIENDS("Friends"),
    GAMING("Gaming"),
    FUN("Fun"),
    TALK("Talk")
}

@Keep
@IgnoreExtraProperties
data class PrivateUserAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String? = null,
    val allowPrivateMessages: Boolean = true,
    val showOnlineStatus: Boolean = true,
    val communityRulesAccepted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PublicProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val shortId: String = "",
    val username: String = "",
    val bio: String = "",
    val gender: String = "Prefer not to say",
    val avatarKey: String = "aurora",
    val avatarUrl: String? = null,
    val online: Boolean = true,
    val popularityPoints: Long = 0L,
    val receivedGiftsCount: Long = 0L,
    val followersCount: Long = 0L,
    val followingCount: Long = 0L,
    val accountStatus: String = "active",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminRole(
    @DocumentId val id: String = "",
    val userId: String = "",
    val grantedBy: String = "",
    val role: String = "moderator",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FollowEdge(
    @DocumentId val id: String = "",
    val targetUserId: String = "",
    val username: String = "",
    val avatarKey: String = "aurora",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VoiceRoom(
    @DocumentId val id: String = "",
    val shortRoomId: String = "",
    val title: String = "",
    val topic: String = "",
    val category: String = "Talk",
    val ownerId: String = "",
    val ownerName: String = "",
    val ownerAvatarKey: String = "aurora",
    val coverKey: String = "music",
    val visibility: String = "public",
    val roomPin: String? = null,
    val status: String = "live",
    val participantCount: Long = 0L,
    val speakerCount: Long = 0L,
    val maxSpeakers: Long = 8L,
    val moderatorIds: List<String> = emptyList(),
    val pinnedNotice: String = "",
    val trendingScore: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RoomParticipant(
    @DocumentId val id: String = "",
    val userId: String = "",
    val roomId: String = "",
    val username: String = "",
    val avatarKey: String = "aurora",
    val role: String = "listener",
    val seatIndex: Long = -1L,
    val muted: Boolean = true,
    val speaking: Boolean = false,
    val handRaised: Boolean = false,
    @ServerTimestamp val joinedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RoomMessage(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderAvatarKey: String = "aurora",
    val type: String = "text",
    val text: String = "",
    val giftId: String? = null,
    val giftName: String? = null,
    val giftValue: Long = 0L,
    val recipientId: String? = null,
    val recipientName: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WebRtcSignal(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val fromUid: String = "",
    val toUid: String = "",
    val type: String = "offer",
    val sdp: String? = null,
    val candidate: String? = null,
    val sdpMid: String? = null,
    val sdpMLineIndex: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val participantIds: List<String> = emptyList(),
    val participantNames: Map<String, String> = emptyMap(),
    val participantAvatars: Map<String, String> = emptyMap(),
    val lastMessage: String = "",
    val lastSenderId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DirectMessage(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val memberUids: List<String> = emptyList(),
    val senderId: String = "",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SafetyReport(
    @DocumentId val id: String = "",
    val reporterId: String = "",
    val reporterName: String = "",
    val targetUserId: String? = null,
    val targetRoomId: String? = null,
    val targetName: String = "",
    val reason: String = "Other",
    val details: String = "",
    val status: String = "pending",
    val adminNote: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GiftRecord(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val recipientId: String = "",
    val roomId: String = "",
    val giftId: String = "",
    val giftName: String = "",
    val giftEmoji: String = "",
    val points: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppDistributionConfig(
    @DocumentId val id: String = "",
    val apkDownloadUrl: String = "",
    val versionName: String = "1.0",
    val releaseNotes: String = "",
    val updatedBy: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GamesConfig(
    @DocumentId val id: String = "",
    val giridihEnabled: Boolean = true,
    val lucky77Enabled: Boolean = true,
    val giridihDailyBonus: Long = 200L,
    val lucky77DailyReward: Long = 500L,
    val updatedBy: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VoiceCallSession(
    @DocumentId val id: String = "",
    val callerId: String = "",
    val callerName: String = "",
    val callerAvatarKey: String = "aurora",
    val calleeId: String = "",
    val calleeName: String = "",
    val calleeAvatarKey: String = "aurora",
    val memberUids: List<String> = emptyList(),
    val status: String = "ringing",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GameProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val avatarKey: String = "aurora",
    val giridihPoints: Long = 200L,
    val giridihPlayed: Long = 0L,
    val giridihWins: Long = 0L,
    val lucky77Coins: Long = 500L,
    val lucky77Played: Long = 0L,
    val lucky77Wins: Long = 0L,
    val lastGiridihDailyAt: Timestamp? = null,
    val lastLucky77DailyAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GameRound(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val gameType: String = "giridih",
    val stake: Long = 10L,
    val pickLabel: String = "",
    val resultLabel: String = "",
    val payout: Long = 0L,
    val netDelta: Long = 0L,
    val won: Boolean = false,
    val fairSeed: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class GiridihSymbol(
    val index: Int,
    val name: String,
    val emoji: String
)

object GiridihSymbolCatalog {
    val symbols = listOf(
        GiridihSymbol(0, "Sun", "☀️"),
        GiridihSymbol(1, "Star", "⭐"),
        GiridihSymbol(2, "Crown", "👑"),
        GiridihSymbol(3, "Lotus", "🪷"),
        GiridihSymbol(4, "Drum", "🥁"),
        GiridihSymbol(5, "Flame", "🔥")
    )
}

data class VirtualGift(
    val id: String,
    val name: String,
    val emoji: String,
    val points: Long
)

object VirtualGiftCatalog {
    val gifts = listOf(
        VirtualGift("rose", "Neon Rose", "🌹", 10L),
        VirtualGift("heart", "Cyber Heart", "💜", 25L),
        VirtualGift("mic", "Galaxy Mic", "🎙️", 50L),
        VirtualGift("crown", "Royal Crown", "👑", 100L),
        VirtualGift("rocket", "Star Rocket", "🚀", 250L),
        VirtualGift("dragon", "Neon Dragon", "🐉", 500L)
    )
}

object AvatarCatalog {
    val keys = listOf("aurora", "cyber", "nebula", "pulse", "prism", "nova", "echo", "zenith")
}
