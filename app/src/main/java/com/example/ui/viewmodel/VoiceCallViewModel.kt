package com.example.ui.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.UiState
import com.example.data.model.VoiceCallSession
import com.example.data.repository.GameAndCallRepository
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
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class VoiceCallViewModel(
    appContext: Context,
    private val repository: GameAndCallRepository,
    val callId: String,
    val currentUserId: String
) : ViewModel() {

    private val webRtcManager = WebRtcVoiceManager(
        context = appContext,
        localUserId = currentUserId,
        onSendSignal = { toUid, type, sdp, candidate, sdpMid, sdpMLineIndex ->
            repository.sendCallWebRtcSignal(callId, toUid, type, sdp, candidate, sdpMid, sdpMLineIndex)
        }
    )

    val webRtcStats: StateFlow<WebRtcStats> = webRtcManager.stats

    val callState: StateFlow<UiState<VoiceCallSession?>> = repository.observeVoiceCall(callId)
        .map<VoiceCallSession?, UiState<VoiceCallSession?>> { UiState.Success(it) }
        .catch { err ->
            val fs = generateSequence(err) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fs == null && err is CancellationException) throw err
            emit(UiState.Error((fs ?: err).localizedMessage ?: "Failed to load call"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    private val _elapsedSeconds = MutableStateFlow(0L)
    val elapsedSeconds: StateFlow<Long> = _elapsedSeconds.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    private var hasEnded = false

    init {
        viewModelScope.launch {
            callState.collect { state ->
                val call = (state as? UiState.Success)?.data ?: return@collect
                val peerUid = if (call.callerId == currentUserId) call.calleeId else call.callerId
                when (call.status) {
                    "active" -> {
                        webRtcManager.setSpeakerAndMuteState(speaker = true, muted = _isMuted.value)
                        webRtcManager.syncPeers(setOf(peerUid))
                    }
                    "ended", "declined" -> {
                        webRtcManager.syncPeers(emptySet())
                    }
                }
            }
        }

        viewModelScope.launch {
            repository.observeCallSignals(callId, currentUserId)
                .catch { err ->
                    val fs = generateSequence(err) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fs == null && err is CancellationException) throw err
                    Log.w(TAG, "Call signaling warning", fs ?: err)
                }
                .collect { signals ->
                    signals.forEach { signal ->
                        webRtcManager.handleIncomingSignal(signal)
                        repository.consumeCallWebRtcSignal(callId, signal.id)
                    }
                }
        }

        viewModelScope.launch {
            while (isActive) {
                delay(1000L)
                val status = (callState.value as? UiState.Success)?.data?.status
                if (status == "active") {
                    _elapsedSeconds.value += 1L
                }
            }
        }
    }

    fun initializeWebRtc(micGranted: Boolean) {
        webRtcManager.initializeEngine(micGranted)
    }

    fun onMicPermissionChanged(granted: Boolean) {
        webRtcManager.updateMicPermission(granted)
        if (!granted) {
            _isMuted.value = true
            webRtcManager.setSpeakerAndMuteState(speaker = true, muted = true)
        }
    }

    fun toggleMute(micGranted: Boolean) {
        if (!micGranted) {
            _events.tryEmit("Microphone permission is required for 1-to-1 calling")
            return
        }
        val next = !_isMuted.value
        _isMuted.value = next
        webRtcManager.setSpeakerAndMuteState(speaker = true, muted = next)
    }

    fun toggleSpeakerphone() {
        webRtcManager.toggleSpeakerphone()
    }

    fun acceptCall() {
        viewModelScope.launch {
            repository.updateVoiceCallStatus(callId, "active")
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to accept call") }
        }
    }

    fun endOrDeclineCall(onDone: () -> Unit) {
        if (hasEnded) {
            onDone()
            return
        }
        hasEnded = true
        val currentStatus = (callState.value as? UiState.Success)?.data?.status
        val targetStatus = if (currentStatus == "ringing" &&
            (callState.value as? UiState.Success)?.data?.calleeId == currentUserId
        ) "declined" else "ended"

        viewModelScope.launch {
            withContext(NonCancellable) {
                webRtcManager.release()
                if (currentStatus != "ended" && currentStatus != "declined") {
                    repository.updateVoiceCallStatus(callId, targetStatus)
                }
            }
            onDone()
        }
    }

    override fun onCleared() {
        super.onCleared()
        if (!hasEnded) {
            webRtcManager.release()
        }
    }

    private companion object {
        const val TAG = "VoiceCallVM"
    }
}
