package com.example.ui.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.PublicProfile
import com.example.data.model.RoomMessage
import com.example.data.model.RoomParticipant
import com.example.data.model.UiState
import com.example.data.model.VirtualGift
import com.example.data.model.VoiceRoom
import com.example.data.repository.VoicePartyRepository
import com.example.data.webrtc.WebRtcStats
import com.example.data.webrtc.WebRtcVoiceManager
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class GiftAnimationEvent(
    val id: String,
    val senderName: String,
    val recipientName: String,
    val giftName: String,
    val giftEmoji: String,
    val points: Long
)

data class FloatingReaction(
    val id: String,
    val emoji: String
)

class VoiceRoomViewModel(
    appContext: Context,
    private val repository: VoicePartyRepository,
    val roomId: String,
    val currentUserId: String,
    private val myProfile: PublicProfile
) : ViewModel() {

    private val webRtcManager = WebRtcVoiceManager(
        context = appContext,
        localUserId = currentUserId,
        onSendSignal = { toUid, type, sdp, candidate, sdpMid, sdpMLineIndex ->
            repository.sendWebRtcSignal(roomId, toUid, type, sdp, candidate, sdpMid, sdpMLineIndex)
        }
    )

    val webRtcStats: StateFlow<WebRtcStats> = webRtcManager.stats

    val roomState: StateFlow<UiState<VoiceRoom?>> = repository.observeRoom(roomId)
        .map<VoiceRoom?, UiState<VoiceRoom?>> { UiState.Success(it) }
        .catch { err ->
            val fs = generateSequence(err) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fs == null && err is CancellationException) throw err
            emit(UiState.Error((fs ?: err).localizedMessage ?: "Failed to load room"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val participantsState: StateFlow<List<RoomParticipant>> = repository.observeRoomParticipants(roomId)
        .catch { err ->
            val fs = generateSequence(err) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fs == null && err is CancellationException) throw err
            Log.w(TAG, "Participants stream error", fs ?: err)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val messagesState: StateFlow<List<RoomMessage>> = repository.observeRoomMessages(roomId)
        .catch { err ->
            val fs = generateSequence(err) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fs == null && err is CancellationException) throw err
            Log.w(TAG, "Messages stream error", fs ?: err)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _activeGift = MutableStateFlow<GiftAnimationEvent?>(null)
    val activeGift: StateFlow<GiftAnimationEvent?> = _activeGift.asStateFlow()

    private val _floatingReactions = MutableStateFlow<List<FloatingReaction>>(emptyList())
    val floatingReactions: StateFlow<List<FloatingReaction>> = _floatingReactions.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    private val seenGiftIds = mutableSetOf<String>()
    private val seenEmojiIds = mutableSetOf<String>()
    private var initialMessagesLoaded = false
    private var hasLeft = false

    init {
        viewModelScope.launch {
            val roomSnap = (roomState.value as? UiState.Success)?.data
            repository.joinRoomAsListener(
                roomId = roomId,
                profile = myProfile,
                isOwner = roomSnap?.ownerId == currentUserId
            )
        }

        // Sync WebRTC peers & role whenever participants update
        viewModelScope.launch {
            participantsState.collect { list ->
                val me = list.firstOrNull { it.userId == currentUserId }
                val amSpeaker = (me?.seatIndex ?: -1L) >= 0L
                val amMuted = me?.muted ?: true
                webRtcManager.setSpeakerAndMuteState(speaker = amSpeaker, muted = amMuted)
                val remoteIds = list.map { it.userId }.filter { it != currentUserId }.toSet()
                webRtcManager.syncPeers(remoteIds)
            }
        }

        // Listen for incoming WebRTC signaling offers/answers/ICE
        viewModelScope.launch {
            repository.observeIncomingSignals(roomId, currentUserId)
                .catch { err ->
                    val fs = generateSequence(err) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fs == null && err is CancellationException) throw err
                }
                .collect { signals ->
                    signals.forEach { signal ->
                        webRtcManager.handleIncomingSignal(signal)
                        repository.consumeWebRtcSignal(roomId, signal.id)
                    }
                }
        }

        // Trigger animated gift banners & floating emoji reactions from live messages
        viewModelScope.launch {
            messagesState.collect { messages ->
                if (!initialMessagesLoaded) {
                    messages.forEach {
                        seenGiftIds.add(it.id)
                        seenEmojiIds.add(it.id)
                    }
                    initialMessagesLoaded = true
                } else {
                    val newestGift = messages.lastOrNull { it.type == "gift" && it.id !in seenGiftIds }
                    if (newestGift != null) {
                        seenGiftIds.add(newestGift.id)
                        _activeGift.value = GiftAnimationEvent(
                            id = newestGift.id,
                            senderName = newestGift.senderName,
                            recipientName = newestGift.recipientName ?: "Host",
                            giftName = newestGift.giftName ?: "Gift",
                            giftEmoji = newestGift.text.substringAfter("sent ").substringBefore(" "),
                            points = newestGift.giftValue
                        )
                        launch {
                            delay(3400L)
                            if (_activeGift.value?.id == newestGift.id) {
                                _activeGift.value = null
                            }
                        }
                    }

                    val newEmojis = messages.filter { it.type == "emoji" && it.id !in seenEmojiIds }
                    newEmojis.forEach { msg ->
                        seenEmojiIds.add(msg.id)
                        val reaction = FloatingReaction(msg.id, msg.text)
                        _floatingReactions.value = (_floatingReactions.value + reaction).takeLast(12)
                        launch {
                            delay(2400L)
                            _floatingReactions.value = _floatingReactions.value.filterNot { it.id == reaction.id }
                        }
                    }
                }
            }
        }
    }

    fun initializeWebRtc(micGranted: Boolean) {
        webRtcManager.initializeEngine(micGranted)
    }

    fun onMicPermissionChanged(granted: Boolean) {
        webRtcManager.updateMicPermission(granted)
    }

    fun toggleSpeakerphone() {
        webRtcManager.toggleSpeakerphone()
    }

    fun toggleMyMute(micPermissionGranted: Boolean) {
        val me = participantsState.value.firstOrNull { it.userId == currentUserId } ?: return
        if (me.seatIndex < 0L) {
            _events.tryEmit("Take a speaker seat to use your microphone")
            return
        }
        if (me.muted && !micPermissionGranted) {
            _events.tryEmit("Microphone permission is required to unmute")
            return
        }
        viewModelScope.launch {
            repository.setParticipantMuted(roomId, currentUserId, !me.muted)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Mic toggle failed") }
        }
    }

    fun claimSeat(seatIndex: Long) {
        val me = participantsState.value.firstOrNull { it.userId == currentUserId } ?: return
        val room = (roomState.value as? UiState.Success)?.data ?: return
        val occupied = participantsState.value.any { it.seatIndex == seatIndex && it.userId != currentUserId }
        if (occupied) {
            _events.tryEmit("Seat ${seatIndex + 1} is already taken")
            return
        }
        val nextRole = when {
            room.ownerId == currentUserId -> "owner"
            currentUserId in room.moderatorIds -> "moderator"
            else -> "speaker"
        }
        viewModelScope.launch {
            repository.takeSeatOrStepDown(
                roomId = roomId,
                targetParticipant = me,
                newSeatIndex = seatIndex,
                newRole = nextRole,
                wasSpeaker = me.seatIndex >= 0L
            ).onFailure { _events.tryEmit(it.localizedMessage ?: "Could not take seat") }
        }
    }

    fun stepDownToListener() {
        val me = participantsState.value.firstOrNull { it.userId == currentUserId } ?: return
        val room = (roomState.value as? UiState.Success)?.data
        val nextRole = if (room?.ownerId == currentUserId) "owner" else "listener"
        viewModelScope.launch {
            repository.takeSeatOrStepDown(
                roomId = roomId,
                targetParticipant = me,
                newSeatIndex = -1L,
                newRole = nextRole,
                wasSpeaker = me.seatIndex >= 0L
            ).onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to move to audience") }
        }
    }

    fun toggleRaiseHand() {
        val me = participantsState.value.firstOrNull { it.userId == currentUserId } ?: return
        viewModelScope.launch {
            repository.setRaiseHand(roomId, !me.handRaised)
                .onSuccess {
                    if (!me.handRaised) _events.tryEmit("Hand raised! Host can invite you to a seat.")
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to raise hand") }
        }
    }

    fun approveSpeakerToSeat(target: RoomParticipant) {
        val room = (roomState.value as? UiState.Success)?.data
        val maxSeats = (room?.maxSpeakers ?: 8L).coerceIn(8L, 12L)
        val occupiedSeats = participantsState.value.mapNotNull { it.seatIndex.takeIf { idx -> idx >= 0L } }.toSet()
        val openSeat = (0L until maxSeats).firstOrNull { it !in occupiedSeats }
        if (openSeat == null) {
            _events.tryEmit("All $maxSeats speaker seats are occupied")
            return
        }
        viewModelScope.launch {
            repository.takeSeatOrStepDown(
                roomId = roomId,
                targetParticipant = target,
                newSeatIndex = openSeat,
                newRole = if (target.role == "moderator") "moderator" else "speaker",
                wasSpeaker = target.seatIndex >= 0L
            ).onSuccess {
                _events.tryEmit("${target.username} moved to Seat ${openSeat + 1}")
            }.onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to promote user") }
        }
    }

    fun demoteSpeakerToListener(target: RoomParticipant) {
        viewModelScope.launch {
            repository.takeSeatOrStepDown(
                roomId = roomId,
                targetParticipant = target,
                newSeatIndex = -1L,
                newRole = "listener",
                wasSpeaker = target.seatIndex >= 0L
            ).onSuccess { _events.tryEmit("${target.username} moved to listeners") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Action failed") }
        }
    }

    fun forceMuteParticipant(target: RoomParticipant, mute: Boolean) {
        viewModelScope.launch {
            repository.setParticipantMuted(roomId, target.userId, mute)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Mute action failed") }
        }
    }

    fun toggleModerator(target: RoomParticipant) {
        val room = (roomState.value as? UiState.Success)?.data ?: return
        val makeMod = target.userId !in room.moderatorIds
        viewModelScope.launch {
            repository.toggleModeratorInRoom(room, target.userId, makeMod)
                .onSuccess {
                    _events.tryEmit(if (makeMod) "${target.username} is now a moderator" else "Removed ${target.username} as moderator")
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to update moderator") }
        }
    }

    fun kickParticipant(target: RoomParticipant) {
        viewModelScope.launch {
            repository.kickParticipant(roomId, target)
                .onSuccess { _events.tryEmit("Removed ${target.username} from room") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Kick failed") }
        }
    }

    fun updateNotice(notice: String) {
        viewModelScope.launch {
            repository.updatePinnedNotice(roomId, notice)
                .onSuccess { _events.tryEmit("Pinned notice updated") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to update notice") }
        }
    }

    fun endRoom(onEnded: () -> Unit) {
        viewModelScope.launch {
            repository.endRoom(roomId)
                .onSuccess {
                    leaveRoomInternal()
                    onEnded()
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to end room") }
        }
    }

    fun sendTextMessage(text: String) {
        viewModelScope.launch {
            repository.sendRoomMessage(roomId, myProfile, text, "text")
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to send") }
        }
    }

    fun sendEmojiReaction(emoji: String) {
        viewModelScope.launch {
            repository.sendRoomMessage(roomId, myProfile, emoji, "emoji")
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Slow down") }
        }
    }

    fun deleteMessage(messageId: String) {
        viewModelScope.launch {
            repository.deleteRoomMessage(roomId, messageId)
                .onSuccess { _events.tryEmit("Message removed") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Delete failed") }
        }
    }

    fun sendGift(recipientId: String, recipientName: String, gift: VirtualGift) {
        viewModelScope.launch {
            repository.sendVirtualGift(roomId, myProfile, recipientId, recipientName, gift)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Gift failed") }
        }
    }

    fun leaveRoom(onDone: () -> Unit) {
        viewModelScope.launch {
            leaveRoomInternal()
            onDone()
        }
    }

    private suspend fun leaveRoomInternal() {
        if (hasLeft) return
        hasLeft = true
        val me = participantsState.value.firstOrNull { it.userId == currentUserId }
        withContext(NonCancellable) {
            webRtcManager.release()
            repository.leaveRoom(roomId, me)
        }
    }

    override fun onCleared() {
        super.onCleared()
        if (!hasLeft) {
            webRtcManager.release()
        }
    }

    private companion object {
        const val TAG = "VoiceRoomVM"
    }
}
