package com.example.data.webrtc

import android.content.Context
import android.media.AudioManager
import android.util.Log
import com.example.data.model.WebRtcSignal
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.DataChannel
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.RtpTransceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.audio.JavaAudioDeviceModule
import java.util.concurrent.ConcurrentHashMap

data class WebRtcStats(
    val initialized: Boolean = false,
    val connectedPeerCount: Int = 0,
    val micEnabled: Boolean = false,
    val speakerphoneOn: Boolean = true,
    val statusLabel: String = "Standby"
)

@OptIn(ExperimentalCoroutinesApi::class)
class WebRtcVoiceManager(
    context: Context,
    private val localUserId: String,
    private val onSendSignal: suspend (toUid: String, type: String, sdp: String?, candidate: String?, sdpMid: String?, sdpMLineIndex: Long?) -> Unit
) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val rtcDispatcher = Dispatchers.IO.limitedParallelism(1)
    private val rtcScope = CoroutineScope(SupervisorJob() + rtcDispatcher)
    private val signalScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var factory: PeerConnectionFactory? = null
    private var audioDeviceModule: JavaAudioDeviceModule? = null
    private var audioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null

    private val peerConnections = ConcurrentHashMap<String, PeerConnection>()
    private val pendingIceCandidates = ConcurrentHashMap<String, MutableList<IceCandidate>>()
    private val remoteDescSet = ConcurrentHashMap<String, Boolean>()
    private val offeredPeers = ConcurrentHashMap<String, Boolean>()
    private var pendingRemoteUserIds: Set<String> = emptySet()
    private val pendingSignalsBeforeInit = mutableListOf<WebRtcSignal>()

    private val _stats = MutableStateFlow(WebRtcStats())
    val stats: StateFlow<WebRtcStats> = _stats.asStateFlow()

    private var isSpeakerRole: Boolean = false
    private var isMuted: Boolean = true
    private var hasMicPermission: Boolean = false

    @Volatile
    private var released = false

    private val iceServers = listOf(
        PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
        PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer()
    )

    fun initializeEngine(micPermissionGranted: Boolean) {
        if (released) return
        rtcScope.launch {
            if (released) return@launch
            hasMicPermission = micPermissionGranted
            if (factory != null) {
                updateAudioTrackStateInternal()
                return@launch
            }
            try {
                PeerConnectionFactory.initialize(
                    PeerConnectionFactory.InitializationOptions.builder(appContext)
                        .setEnableInternalTracer(false)
                        .createInitializationOptions()
                )
                val hwAec = runCatching { JavaAudioDeviceModule.isBuiltInAcousticEchoCancelerSupported() }.getOrDefault(false)
                val hwNs = runCatching { JavaAudioDeviceModule.isBuiltInNoiseSuppressorSupported() }.getOrDefault(false)
                val adm = JavaAudioDeviceModule.builder(appContext)
                    .setUseHardwareAcousticEchoCanceler(hwAec)
                    .setUseHardwareNoiseSuppressor(hwNs)
                    .createAudioDeviceModule()
                audioDeviceModule = adm

                val pcf = PeerConnectionFactory.builder()
                    .setAudioDeviceModule(adm)
                    .createPeerConnectionFactory()
                factory = pcf

                if (micPermissionGranted) {
                    val source = pcf.createAudioSource(MediaConstraints())
                    audioSource = source
                    val track = pcf.createAudioTrack("ARDAMSa0", source)
                    track.setEnabled(false)
                    localAudioTrack = track
                }

                configureAudioMode(speakerphone = true)
                _stats.update {
                    it.copy(
                        initialized = true,
                        speakerphoneOn = true,
                        statusLabel = "WebRTC Ready"
                    )
                }

                if (pendingRemoteUserIds.isNotEmpty()) {
                    syncPeersInternal(pendingRemoteUserIds)
                }
                if (pendingSignalsBeforeInit.isNotEmpty()) {
                    val queued = pendingSignalsBeforeInit.toList()
                    pendingSignalsBeforeInit.clear()
                    queued.forEach { handleIncomingSignalInternal(it) }
                }
                updateAudioTrackStateInternal()
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to initialize WebRTC engine", t)
                _stats.update { it.copy(statusLabel = "Audio Init Error") }
            }
        }
    }

    fun updateMicPermission(granted: Boolean) {
        if (released) return
        rtcScope.launch {
            if (released) return@launch
            hasMicPermission = granted
            val pcf = factory ?: return@launch
            if (granted && localAudioTrack == null) {
                try {
                    val source = pcf.createAudioSource(MediaConstraints())
                    audioSource = source
                    val track = pcf.createAudioTrack("ARDAMSa0", source)
                    localAudioTrack = track
                    peerConnections.values.forEach { pc ->
                        pc.addTrack(track, listOf("ARDAMS"))
                    }
                } catch (t: Throwable) {
                    Log.e(TAG, "Error creating local audio track", t)
                }
            }
            updateAudioTrackStateInternal()
        }
    }

    fun setSpeakerAndMuteState(speaker: Boolean, muted: Boolean) {
        if (released) return
        rtcScope.launch {
            if (released) return@launch
            isSpeakerRole = speaker
            isMuted = muted
            updateAudioTrackStateInternal()
        }
    }

    private fun updateAudioTrackStateInternal() {
        val activeMic = hasMicPermission && isSpeakerRole && !isMuted
        try {
            localAudioTrack?.setEnabled(activeMic)
        } catch (t: Throwable) {
            Log.w(TAG, "Unable to toggle localAudioTrack", t)
        }
        _stats.update {
            it.copy(
                micEnabled = activeMic,
                statusLabel = when {
                    it.connectedPeerCount > 0 && activeMic -> "Live · Mic On"
                    it.connectedPeerCount > 0 -> "Live · Listening"
                    activeMic -> "Stage Ready · Mic On"
                    else -> "Listening Mode"
                }
            )
        }
    }

    fun toggleSpeakerphone() {
        if (released) return
        rtcScope.launch {
            if (released) return@launch
            val next = !_stats.value.speakerphoneOn
            configureAudioMode(speakerphone = next)
            _stats.update { it.copy(speakerphoneOn = next) }
        }
    }

    private fun configureAudioMode(speakerphone: Boolean) {
        try {
            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
            @Suppress("DEPRECATION")
            audioManager.isSpeakerphoneOn = speakerphone
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to configure AudioManager", t)
        }
    }

    fun syncPeers(remoteUserIds: Set<String>) {
        if (released) return
        rtcScope.launch {
            if (released) return@launch
            pendingRemoteUserIds = remoteUserIds
            if (factory == null) return@launch
            syncPeersInternal(remoteUserIds)
        }
    }

    private fun syncPeersInternal(remoteUserIds: Set<String>) {
        if (released || factory == null) return
        val targets = remoteUserIds.filter { it != localUserId }.toSet()

        // Remove stale peers
        val currentPeers = peerConnections.keys.toList()
        currentPeers.forEach { peerId ->
            if (peerId !in targets) {
                peerConnections.remove(peerId)?.close()
                remoteDescSet.remove(peerId)
                offeredPeers.remove(peerId)
                pendingIceCandidates.remove(peerId)
            }
        }

        // Connect to new peers (deterministic initiator: lexicographically smaller UID sends offer)
        targets.forEach { peerId ->
            val pc = getOrCreatePeerConnection(peerId) ?: return@forEach
            if (localUserId < peerId && offeredPeers.putIfAbsent(peerId, true) == null) {
                createAndSendOffer(peerId, pc)
            }
        }
        refreshConnectedCount()
    }

    fun handleIncomingSignal(signal: WebRtcSignal) {
        if (released) return
        rtcScope.launch {
            if (released) return@launch
            if (factory == null) {
                pendingSignalsBeforeInit.add(signal)
                return@launch
            }
            handleIncomingSignalInternal(signal)
        }
    }

    private fun handleIncomingSignalInternal(signal: WebRtcSignal) {
        if (released || factory == null) return
        val peerId = signal.fromUid
        if (peerId.isBlank() || peerId == localUserId) return

        val pc = getOrCreatePeerConnection(peerId) ?: return
        when (signal.type) {
            "offer" -> {
                val sdpText = signal.sdp ?: return
                val desc = SessionDescription(SessionDescription.Type.OFFER, sdpText)
                pc.setRemoteDescription(SimpleSdpObserver("setRemoteOffer($peerId)") {
                    rtcScope.launch {
                        if (released) return@launch
                        remoteDescSet[peerId] = true
                        flushPendingIce(peerId, pc)
                        createAndSendAnswer(peerId, pc)
                    }
                }, desc)
            }
            "answer" -> {
                val sdpText = signal.sdp ?: return
                val desc = SessionDescription(SessionDescription.Type.ANSWER, sdpText)
                pc.setRemoteDescription(SimpleSdpObserver("setRemoteAnswer($peerId)") {
                    rtcScope.launch {
                        if (released) return@launch
                        remoteDescSet[peerId] = true
                        flushPendingIce(peerId, pc)
                    }
                }, desc)
            }
            "ice" -> {
                val candStr = signal.candidate ?: return
                val sdpMid = signal.sdpMid ?: "0"
                val lineIdx = (signal.sdpMLineIndex ?: 0L).toInt()
                val candidate = IceCandidate(sdpMid, lineIdx, candStr)
                if (remoteDescSet[peerId] == true) {
                    pc.addIceCandidate(candidate)
                } else {
                    pendingIceCandidates.getOrPut(peerId) { mutableListOf() }.add(candidate)
                }
            }
        }
    }

    private fun flushPendingIce(peerId: String, pc: PeerConnection) {
        val list = pendingIceCandidates.remove(peerId) ?: return
        list.forEach { pc.addIceCandidate(it) }
    }

    private fun getOrCreatePeerConnection(peerId: String): PeerConnection? {
        peerConnections[peerId]?.let { return it }
        val pcf = factory ?: return null
        val config = PeerConnection.RTCConfiguration(iceServers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
        }
        val pc = pcf.createPeerConnection(config, object : PeerConnection.Observer {
            override fun onSignalingChange(state: PeerConnection.SignalingState?) {}
            override fun onIceConnectionChange(state: PeerConnection.IceConnectionState?) {
                refreshConnectedCount()
            }
            override fun onConnectionChange(newState: PeerConnection.PeerConnectionState?) {
                refreshConnectedCount()
            }
            override fun onIceConnectionReceivingChange(receiving: Boolean) {}
            override fun onIceGatheringChange(state: PeerConnection.IceGatheringState?) {}
            override fun onIceCandidate(candidate: IceCandidate?) {
                if (candidate == null || released) return
                signalScope.launch {
                    onSendSignal(
                        peerId,
                        "ice",
                        null,
                        candidate.sdp,
                        candidate.sdpMid,
                        candidate.sdpMLineIndex.toLong()
                    )
                }
            }
            override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) {}
            override fun onAddStream(stream: MediaStream?) {}
            override fun onRemoveStream(stream: MediaStream?) {}
            override fun onDataChannel(dc: DataChannel?) {}
            override fun onRenegotiationNeeded() {}
            override fun onAddTrack(receiver: RtpReceiver?, streams: Array<out MediaStream>?) {
                Log.d(TAG, "Remote audio track received from $peerId")
            }
            override fun onTrack(transceiver: RtpTransceiver?) {}
        }) ?: return null

        localAudioTrack?.let { track ->
            pc.addTrack(track, listOf("ARDAMS"))
        }
        peerConnections[peerId] = pc
        return pc
    }

    private fun createAndSendOffer(peerId: String, pc: PeerConnection) {
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "false"))
        }
        pc.createOffer(object : SdpObserver {
            override fun onCreateSuccess(desc: SessionDescription?) {
                if (desc == null || released) return
                pc.setLocalDescription(SimpleSdpObserver("setLocalOffer($peerId)") {
                    signalScope.launch {
                        onSendSignal(peerId, "offer", desc.description, null, null, null)
                    }
                }, desc)
            }
            override fun onSetSuccess() {}
            override fun onCreateFailure(err: String?) {
                Log.w(TAG, "createOffer failed for $peerId: $err")
            }
            override fun onSetFailure(err: String?) {}
        }, constraints)
    }

    private fun createAndSendAnswer(peerId: String, pc: PeerConnection) {
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "false"))
        }
        pc.createAnswer(object : SdpObserver {
            override fun onCreateSuccess(desc: SessionDescription?) {
                if (desc == null || released) return
                pc.setLocalDescription(SimpleSdpObserver("setLocalAnswer($peerId)") {
                    signalScope.launch {
                        onSendSignal(peerId, "answer", desc.description, null, null, null)
                    }
                }, desc)
            }
            override fun onSetSuccess() {}
            override fun onCreateFailure(err: String?) {
                Log.w(TAG, "createAnswer failed for $peerId: $err")
            }
            override fun onSetFailure(err: String?) {}
        }, constraints)
    }

    private fun refreshConnectedCount() {
        val connected = peerConnections.values.count { pc ->
            val ice = pc.iceConnectionState()
            ice == PeerConnection.IceConnectionState.CONNECTED ||
                ice == PeerConnection.IceConnectionState.COMPLETED ||
                pc.connectionState() == PeerConnection.PeerConnectionState.CONNECTED
        }
        _stats.update { current ->
            current.copy(
                connectedPeerCount = connected,
                statusLabel = when {
                    connected > 0 && current.micEnabled -> "Live · $connected peers"
                    connected > 0 -> "Listening · $connected peers"
                    current.micEnabled -> "Stage Ready · Mic On"
                    else -> "Audio Ready"
                }
            )
        }
    }

    fun release() {
        if (released) return
        released = true
        signalScope.cancel()
        rtcScope.launch {
            peerConnections.values.forEach { runCatching { it.close() } }
            peerConnections.clear()
            pendingIceCandidates.clear()
            remoteDescSet.clear()
            offeredPeers.clear()
            pendingSignalsBeforeInit.clear()
            runCatching { localAudioTrack?.dispose() }
            runCatching { audioSource?.dispose() }
            runCatching { audioDeviceModule?.release() }
            runCatching { factory?.dispose() }
            runCatching { audioManager.mode = AudioManager.MODE_NORMAL }
            localAudioTrack = null
            audioSource = null
            audioDeviceModule = null
            factory = null
            rtcScope.cancel()
        }
    }

    private class SimpleSdpObserver(
        private val tagName: String,
        private val onSuccess: () -> Unit
    ) : SdpObserver {
        override fun onCreateSuccess(desc: SessionDescription?) {}
        override fun onSetSuccess() = onSuccess()
        override fun onCreateFailure(err: String?) {
            Log.w(TAG, "$tagName createFailure: $err")
        }
        override fun onSetFailure(err: String?) {
            Log.w(TAG, "$tagName setFailure: $err")
        }
    }

    private companion object {
        const val TAG = "WebRtcVoiceManager"
    }
}
