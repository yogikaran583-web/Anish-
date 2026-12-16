package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.UiState
import com.example.data.model.VoiceCallSession
import com.example.ui.components.NeonAvatar
import com.example.ui.theme.DangerCrimson
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.GlassStroke
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBackground
import com.example.ui.viewmodel.VoiceCallViewModel
import kotlinx.coroutines.delay

@Composable
fun VoiceCallScreen(
    viewModel: VoiceCallViewModel,
    currentUserId: String,
    onFinished: () -> Unit
) {
    val context = LocalContext.current
    val callState by viewModel.callState.collectAsStateWithLifecycle()
    val webRtcStats by viewModel.webRtcStats.collectAsStateWithLifecycle()
    val isMuted by viewModel.isMuted.collectAsStateWithLifecycle()
    val elapsedSeconds by viewModel.elapsedSeconds.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            hasMicPermission = granted
            viewModel.onMicPermissionChanged(granted)
        }
    )

    LaunchedEffect(Unit) {
        if (!hasMicPermission) {
            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
        viewModel.initializeWebRtc(hasMicPermission)
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val call = (callState as? UiState.Success)?.data
    LaunchedEffect(call?.status) {
        if (call?.status == "ended" || call?.status == "declined") {
            delay(900L)
            onFinished()
        }
    }

    BackHandler {
        viewModel.endOrDeclineCall(onFinished)
    }

    Scaffold(
        containerColor = VoidBackground,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(NeonPurple.copy(alpha = 0.25f), VoidBackground, ElectricBlue.copy(alpha = 0.16f))
                    )
                )
                .padding(innerPadding)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            when (val state = callState) {
                is UiState.Loading -> CircularProgressIndicator(color = NeonCyan)
                is UiState.Error -> {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(state.message, color = DangerCrimson, textAlign = TextAlign.Center)
                        Button(onClick = onFinished) { Text("Close") }
                    }
                }
                is UiState.Success -> {
                    val session = state.data
                    if (session == null) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Call session closed", color = Color.White, style = MaterialTheme.typography.titleLarge)
                            Button(onClick = onFinished) { Text("Back") }
                        }
                    } else {
                        val amCaller = session.callerId == currentUserId
                        val peerName = if (amCaller) session.calleeName else session.callerName
                        val peerAvatar = if (amCaller) session.calleeAvatarKey else session.callerAvatarKey

                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Surface(
                                color = ElevatedSurface.copy(alpha = 0.85f),
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, GlassStroke)
                            ) {
                                Text(
                                    text = "1-to-1 Voice Call · ${webRtcStats.statusLabel}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = NeonCyan,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                )
                            }

                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                NeonAvatar(
                                    username = peerName,
                                    avatarKey = peerAvatar,
                                    size = 132.dp,
                                    isSpeaking = session.status == "active" && !isMuted
                                )
                                Spacer(modifier = Modifier.height(22.dp))
                                Text(
                                    text = peerName,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                val mins = elapsedSeconds / 60L
                                val secs = elapsedSeconds % 60L
                                val durationText = "%02d:%02d".format(mins, secs)
                                val statusText = when (session.status) {
                                    "ringing" -> if (amCaller) "Calling..." else "Incoming Voice Call"
                                    "active" -> "Connected · $durationText"
                                    "declined" -> "Call Declined"
                                    else -> "Call Ended"
                                }
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (session.status == "active") LiveEmerald else TextSecondary
                                )
                            }

                            // Call Controls
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 24.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    IconButton(
                                        onClick = {
                                            if (!hasMicPermission) micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                            else viewModel.toggleMute(true)
                                        },
                                        modifier = Modifier
                                            .size(58.dp)
                                            .clip(CircleShape)
                                            .background(if (isMuted) DangerCrimson.copy(alpha = 0.7f) else ElevatedSurface)
                                            .testTag("call_mute_button")
                                    ) {
                                        Icon(
                                            imageVector = if (isMuted) Icons.Default.MicOff else Icons.Default.Mic,
                                            contentDescription = if (isMuted) "Unmute" else "Mute",
                                            tint = Color.White
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(if (isMuted) "Muted" else "Mic On", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                }

                                if (!amCaller && session.status == "ringing") {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        IconButton(
                                            onClick = {
                                                if (!hasMicPermission) micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                                viewModel.acceptCall()
                                            },
                                            modifier = Modifier
                                                .size(68.dp)
                                                .clip(CircleShape)
                                                .background(LiveEmerald)
                                                .testTag("call_accept_button")
                                        ) {
                                            Icon(Icons.Default.Call, contentDescription = "Answer call", tint = Color.White, modifier = Modifier.size(30.dp))
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text("Answer", style = MaterialTheme.typography.labelSmall, color = LiveEmerald)
                                    }
                                }

                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    IconButton(
                                        onClick = { viewModel.endOrDeclineCall(onFinished) },
                                        modifier = Modifier
                                            .size(68.dp)
                                            .clip(CircleShape)
                                            .background(DangerCrimson)
                                            .testTag("call_end_button")
                                    ) {
                                        Icon(Icons.Default.CallEnd, contentDescription = "End call", tint = Color.White, modifier = Modifier.size(30.dp))
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text("End", style = MaterialTheme.typography.labelSmall, color = DangerCrimson)
                                }

                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    IconButton(
                                        onClick = { viewModel.toggleSpeakerphone() },
                                        modifier = Modifier
                                            .size(58.dp)
                                            .clip(CircleShape)
                                            .background(if (webRtcStats.speakerphoneOn) ElectricBlue else ElevatedSurface)
                                            .testTag("call_speaker_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.VolumeUp,
                                            contentDescription = "Toggle speakerphone",
                                            tint = if (webRtcStats.speakerphoneOn) Color.White else TextMuted
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text("Speaker", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun IncomingVoiceCallOverlay(
    call: VoiceCallSession,
    onAnswer: () -> Unit,
    onDecline: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDecline,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                NeonAvatar(call.callerName, call.callerAvatarKey, size = 48.dp, isSpeaking = true)
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(call.callerName, style = MaterialTheme.typography.titleLarge, color = Color.White)
                    Text("Incoming 1-to-1 Voice Call", style = MaterialTheme.typography.labelSmall, color = NeonCyan)
                }
            }
        },
        text = {
            Text(
                text = "${call.callerName} is calling you on Voice Party. Answer to join real-time audio.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        },
        confirmButton = {
            Button(
                onClick = onAnswer,
                colors = ButtonDefaults.buttonColors(containerColor = LiveEmerald),
                modifier = Modifier.height(48.dp).testTag("incoming_call_answer_button")
            ) {
                Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Answer")
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDecline,
                border = BorderStroke(1.dp, DangerCrimson),
                modifier = Modifier.height(48.dp).testTag("incoming_call_decline_button")
            ) {
                Icon(Icons.Default.CallEnd, contentDescription = null, tint = DangerCrimson, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Decline", color = DangerCrimson)
            }
        }
    )
}
