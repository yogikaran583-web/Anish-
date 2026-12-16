package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.BackHand
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Headset
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.PublicProfile
import com.example.data.model.RoomMessage
import com.example.data.model.RoomParticipant
import com.example.data.model.UiState
import com.example.data.model.VirtualGift
import com.example.data.model.VirtualGiftCatalog
import com.example.data.model.VoiceRoom
import com.example.ui.components.NeonAvatar
import com.example.ui.components.ReportDialog
import com.example.ui.components.roomCoverRes
import com.example.ui.theme.DangerCrimson
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.GlassStroke
import com.example.ui.theme.GoldSpark
import com.example.ui.theme.HotMagenta
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonGradientBrush
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.PurpleBlueGradientBrush
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VividViolet
import com.example.ui.theme.VoidBackground
import com.example.ui.viewmodel.FloatingReaction
import com.example.ui.viewmodel.GiftAnimationEvent
import com.example.ui.viewmodel.VoiceRoomViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceRoomScreen(
    viewModel: VoiceRoomViewModel,
    myProfile: PublicProfile,
    allActiveProfiles: List<PublicProfile>,
    followingIds: Set<String>,
    blockedIds: Set<String>,
    isGlobalAdmin: Boolean,
    onLeave: () -> Unit,
    onInviteFriend: (PublicProfile, VoiceRoom) -> Unit,
    onToggleFollow: (PublicProfile, Boolean) -> Unit,
    onBlockUser: (PublicProfile) -> Unit,
    onReport: (targetUserId: String?, targetRoomId: String?, targetName: String, reason: String, details: String) -> Unit
) {
    val context = LocalContext.current
    val roomState by viewModel.roomState.collectAsStateWithLifecycle()
    val participants by viewModel.participantsState.collectAsStateWithLifecycle()
    val messages by viewModel.messagesState.collectAsStateWithLifecycle()
    val webRtcStats by viewModel.webRtcStats.collectAsStateWithLifecycle()
    val activeGift by viewModel.activeGift.collectAsStateWithLifecycle()
    val floatingReactions by viewModel.floatingReactions.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            hasMicPermission = granted
            viewModel.onMicPermissionChanged(granted)
        }
    )

    LaunchedEffect(Unit) {
        viewModel.initializeWebRtc(hasMicPermission)
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    BackHandler {
        viewModel.leaveRoom(onLeave)
    }

    var selectedParticipant by remember { mutableStateOf<RoomParticipant?>(null) }
    var showGiftSheet by remember { mutableStateOf(false) }
    var giftRecipient by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showInviteSheet by remember { mutableStateOf(false) }
    var showEditNoticeDialog by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf<Triple<String?, String?, String>?>(null) }
    var draftMessage by remember { mutableStateOf("") }

    val room = (roomState as? UiState.Success)?.data
    val me = participants.firstOrNull { it.userId == myProfile.userId }
    val isOwner = room?.ownerId == myProfile.userId
    val isModerator = isOwner || isGlobalAdmin || (room != null && myProfile.userId in room.moderatorIds)

    val chatListState = rememberLazyListState()
    val visibleMessages = remember(messages, blockedIds) {
        messages.filter { it.senderId !in blockedIds }
    }
    LaunchedEffect(visibleMessages.size) {
        if (visibleMessages.isNotEmpty()) {
            chatListState.animateScrollToItem(visibleMessages.size - 1)
        }
    }

    Scaffold(
        containerColor = VoidBackground,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (room != null) {
                Image(
                    painter = painterResource(id = roomCoverRes(room.coverKey)),
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .alpha(0.22f),
                    contentScale = ContentScale.Crop
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Transparent,
                                VoidBackground.copy(alpha = 0.94f),
                                VoidBackground
                            )
                        )
                    )
            )

            when (val state = roomState) {
                is UiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = NeonCyan)
                    }
                }
                is UiState.Error -> {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(state.message, color = DangerCrimson)
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(onClick = { viewModel.leaveRoom(onLeave) }) {
                                Text("Back to Home")
                            }
                        }
                    }
                }
                is UiState.Success -> {
                    val currentRoom = state.data
                    if (currentRoom == null || currentRoom.status == "ended") {
                        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("This Voice Party has ended.", style = MaterialTheme.typography.titleLarge, color = Color.White)
                                Spacer(modifier = Modifier.height(16.dp))
                                Button(onClick = { viewModel.leaveRoom(onLeave) }) {
                                    Text("Return Home")
                                }
                            }
                        }
                    } else {
                        Column(modifier = Modifier.fillMaxSize()) {
                            // Top Bar
                            RoomTopBar(
                                room = currentRoom,
                                participantCount = participants.size.coerceAtLeast(currentRoom.participantCount.toInt()),
                                webRtcStatus = webRtcStats.statusLabel,
                                speakerphoneOn = webRtcStats.speakerphoneOn,
                                isOwnerOrMod = isModerator,
                                canEndRoom = isOwner || isGlobalAdmin,
                                onToggleSpeakerphone = { viewModel.toggleSpeakerphone() },
                                onInviteClick = { showInviteSheet = true },
                                onEditNoticeClick = { showEditNoticeDialog = true },
                                onReportRoomClick = {
                                    showReportDialog = Triple(null, currentRoom.id, currentRoom.title)
                                },
                                onEndRoomClick = { viewModel.endRoom(onLeave) },
                                onLeaveClick = { viewModel.leaveRoom(onLeave) }
                            )

                            // Pinned Notice
                            if (currentRoom.pinnedNotice.isNotBlank()) {
                                Surface(
                                    color = NeonPurple.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, NeonPurple.copy(alpha = 0.4f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "📌 ${currentRoom.pinnedNotice}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }

                            // 8-Seat or 12-Seat Voice Stage Grid
                            val maxSeats = currentRoom.maxSpeakers.toInt().coerceIn(8, 12)
                            val seatMap = remember(participants, maxSeats) {
                                participants.filter { it.seatIndex in 0L until maxSeats.toLong() }.associateBy { it.seatIndex.toInt() }
                            }
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(4),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(if (maxSeats <= 8) 174.dp else 254.dp)
                            ) {
                                items((0 until maxSeats).toList()) { seatIdx ->
                                    val occupant = seatMap[seatIdx]
                                    SeatTile(
                                        seatNumber = seatIdx + 1,
                                        occupant = occupant,
                                        isMe = occupant?.userId == myProfile.userId,
                                        onClick = {
                                            if (occupant == null) {
                                                if (!hasMicPermission) {
                                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                                }
                                                viewModel.claimSeat(seatIdx.toLong())
                                            } else {
                                                selectedParticipant = occupant
                                            }
                                        }
                                    )
                                }
                            }

                            // Listeners & Raised Hands Tray
                            val listeners = remember(participants) {
                                participants.filter { it.seatIndex < 0L }
                                    .sortedByDescending { it.handRaised }
                            }
                            if (listeners.isNotEmpty()) {
                                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                                    Text(
                                        text = "Listeners (${listeners.size})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(listeners, key = { it.userId }) { listener ->
                                            Surface(
                                                onClick = { selectedParticipant = listener },
                                                shape = RoundedCornerShape(50),
                                                color = if (listener.handRaised) GoldSpark.copy(alpha = 0.2f) else ElevatedSurface,
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (listener.handRaised) GoldSpark else GlassStroke
                                                )
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    NeonAvatar(listener.username, listener.avatarKey, size = 24.dp)
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = listener.username,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = Color.White
                                                    )
                                                    if (listener.handRaised) {
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Icon(
                                                            imageVector = Icons.Default.BackHand,
                                                            contentDescription = "Hand raised",
                                                            tint = GoldSpark,
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Live Room Chat
                            LazyColumn(
                                state = chatListState,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                contentPadding = PaddingValues(vertical = 8.dp)
                            ) {
                                items(visibleMessages, key = { it.id }) { msg ->
                                    RoomChatBubble(
                                        msg = msg,
                                        canModerate = isModerator || msg.senderId == myProfile.userId,
                                        onDelete = { viewModel.deleteMessage(msg.id) }
                                    )
                                }
                            }

                            // Quick Reactions Row
                            val emojis = listOf("🔥", "💜", "👏", "😂", "🎵", "👑")
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(emojis) { emoji ->
                                    Surface(
                                        onClick = { viewModel.sendEmojiReaction(emoji) },
                                        shape = RoundedCornerShape(50),
                                        color = ElevatedSurface,
                                        border = BorderStroke(1.dp, GlassStroke),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(horizontal = 14.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(emoji, fontSize = 18.sp)
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            // Bottom Audio & Chat Bar
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surface)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val amSpeaker = (me?.seatIndex ?: -1L) >= 0L
                                val amMuted = me?.muted ?: true

                                // Mic Mute / Unmute Button
                                IconButton(
                                    onClick = {
                                        if (!hasMicPermission) {
                                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        } else {
                                            viewModel.toggleMyMute(true)
                                        }
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                !amSpeaker -> ElevatedSurface
                                                !amMuted && hasMicPermission -> LiveEmerald
                                                else -> DangerCrimson.copy(alpha = 0.8f)
                                            }
                                        )
                                        .testTag("room_mic_toggle_button")
                                ) {
                                    Icon(
                                        imageVector = if (!amMuted && amSpeaker && hasMicPermission) Icons.Default.Mic else Icons.Default.MicOff,
                                        contentDescription = if (amMuted) "Unmute microphone" else "Mute microphone",
                                        tint = Color.White
                                    )
                                }

                                // Raise Hand / Step Down Button
                                IconButton(
                                    onClick = {
                                        if (amSpeaker) viewModel.stepDownToListener()
                                        else viewModel.toggleRaiseHand()
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (!amSpeaker && me?.handRaised == true) GoldSpark else ElevatedSurface
                                        )
                                        .testTag("room_hand_or_stepdown_button")
                                ) {
                                    Icon(
                                        imageVector = if (amSpeaker) Icons.Default.Headset else Icons.Default.BackHand,
                                        contentDescription = if (amSpeaker) "Step down to listener" else "Raise hand",
                                        tint = Color.White
                                    )
                                }

                                // Gift Shop Button
                                IconButton(
                                    onClick = {
                                        val otherCandidates = participants.filter { it.userId != myProfile.userId }
                                        giftRecipient = when {
                                            currentRoom.ownerId != myProfile.userId -> currentRoom.ownerId to currentRoom.ownerName
                                            otherCandidates.isNotEmpty() -> otherCandidates.first().let { it.userId to it.username }
                                            else -> null
                                        }
                                        showGiftSheet = true
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(HotMagenta.copy(alpha = 0.25f))
                                        .border(1.dp, HotMagenta, CircleShape)
                                        .testTag("room_gift_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CardGiftcard,
                                        contentDescription = "Send gift",
                                        tint = GoldSpark
                                    )
                                }

                                // Text Message Input
                                OutlinedTextField(
                                    value = draftMessage,
                                    onValueChange = { if (it.length <= 500) draftMessage = it },
                                    placeholder = { Text("Say something...", maxLines = 1) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(24.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("room_chat_input")
                                )

                                IconButton(
                                    onClick = {
                                        val trimmed = draftMessage.trim()
                                        if (trimmed.isNotEmpty()) {
                                            viewModel.sendTextMessage(trimmed)
                                            draftMessage = ""
                                        }
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(ElectricBlue)
                                        .testTag("room_send_chat_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send chat", tint = Color.White)
                                }
                            }
                        }
                    }
                }
            }

            // Floating Emoji Reactions Overlay
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 24.dp, bottom = 120.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    floatingReactions.forEach { reaction ->
                        FloatingEmojiBadge(reaction)
                    }
                }
            }

            // Full-width Animated Virtual Gift Banner
            AnimatedVisibility(
                visible = activeGift != null,
                enter = scaleIn(tween(260)) + fadeIn(),
                exit = scaleOut(tween(260)) + fadeOut(),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp)
            ) {
                activeGift?.let { gift ->
                    GiftCelebrationBanner(gift)
                }
            }
        }
    }

    // Participant / Seat Control Sheet
    selectedParticipant?.let { target ->
        val roomObj = room
        val targetProfile = allActiveProfiles.firstOrNull { it.userId == target.userId }
            ?: PublicProfile(userId = target.userId, username = target.username, avatarKey = target.avatarKey)
        val isSelf = target.userId == myProfile.userId
        val targetIsMod = roomObj != null && target.userId in roomObj.moderatorIds
        val targetIsFollowing = target.userId in followingIds

        ModalBottomSheet(
            onDismissRequest = { selectedParticipant = null },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NeonAvatar(target.username, target.avatarKey, targetProfile.avatarUrl, size = 56.dp, isSpeaking = !target.muted && target.seatIndex >= 0L)
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(target.username, style = MaterialTheme.typography.titleLarge, color = Color.White)
                        Text(
                            text = "${target.role.uppercase()} · ${if (target.seatIndex >= 0) "Seat ${target.seatIndex + 1}" else "Listener"}",
                            style = MaterialTheme.typography.labelLarge,
                            color = NeonCyan
                        )
                    }
                    if (!isSelf) {
                        Button(
                            onClick = {
                                giftRecipient = target.userId to target.username
                                selectedParticipant = null
                                showGiftSheet = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = HotMagenta)
                        ) {
                            Icon(Icons.Default.CardGiftcard, contentDescription = "Send gift", modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Gift")
                        }
                    }
                }

                if (!isSelf) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { onToggleFollow(targetProfile, targetIsFollowing) },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text(if (targetIsFollowing) "Unfollow" else "Follow", color = Color.White)
                        }
                        OutlinedButton(
                            onClick = {
                                selectedParticipant = null
                                showReportDialog = Triple(target.userId, roomObj?.id, target.username)
                            },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("Report", color = GoldSpark)
                        }
                        OutlinedButton(
                            onClick = {
                                onBlockUser(targetProfile)
                                selectedParticipant = null
                            },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("Block", color = DangerCrimson)
                        }
                    }
                }

                // Host & Moderator Room Controls
                if (isModerator && !isSelf) {
                    Text("Host & Moderator Controls", style = MaterialTheme.typography.titleMedium, color = NeonCyan)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        if (target.seatIndex < 0L) {
                            Button(
                                onClick = {
                                    viewModel.approveSpeakerToSeat(target)
                                    selectedParticipant = null
                                },
                                modifier = Modifier.weight(1f).height(48.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = LiveEmerald)
                            ) {
                                Text("Invite to Stage")
                            }
                        } else {
                            Button(
                                onClick = {
                                    viewModel.forceMuteParticipant(target, !target.muted)
                                    selectedParticipant = null
                                },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Text(if (target.muted) "Unmute" else "Force Mute")
                            }
                            OutlinedButton(
                                onClick = {
                                    viewModel.demoteSpeakerToListener(target)
                                    selectedParticipant = null
                                },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Text("Move to Audience")
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        if (isOwner && target.userId != roomObj?.ownerId) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.toggleModerator(target)
                                    selectedParticipant = null
                                },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Text(if (targetIsMod) "Remove Mod" else "Make Mod")
                            }
                        }
                        if (target.userId != roomObj?.ownerId) {
                            Button(
                                onClick = {
                                    viewModel.kickParticipant(target)
                                    selectedParticipant = null
                                },
                                modifier = Modifier.weight(1f).height(48.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = DangerCrimson)
                            ) {
                                Text("Kick")
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
            }
        }
    }

    // Virtual Gift Picker Sheet
    if (showGiftSheet && room != null) {
        val candidateRecipients = remember(participants, room, myProfile.userId) {
            val others = participants
                .filter { it.userId != myProfile.userId }
                .map { it.userId to it.username }
            if (room.ownerId != myProfile.userId && others.none { it.first == room.ownerId }) {
                listOf(room.ownerId to room.ownerName) + others
            } else {
                others
            }
        }
        val selectedTarget = giftRecipient?.takeIf { it.first != myProfile.userId }
            ?: candidateRecipients.firstOrNull()

        ModalBottomSheet(
            onDismissRequest = { showGiftSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
                if (selectedTarget == null) {
                    Text(
                        text = "Send Virtual Gift",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Invite or wait for another speaker or guest to join the room before sending a gift.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                } else {
                    Text(
                        text = "Send Virtual Gift to ${selectedTarget.second}",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                    if (candidateRecipients.size > 1) {
                        Spacer(modifier = Modifier.height(10.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(candidateRecipients, key = { it.first }) { candidate ->
                                val isSelected = candidate.first == selectedTarget.first
                                Surface(
                                    onClick = { giftRecipient = candidate },
                                    shape = RoundedCornerShape(50),
                                    color = if (isSelected) HotMagenta.copy(alpha = 0.25f) else ElevatedSurface,
                                    border = BorderStroke(1.dp, if (isSelected) HotMagenta else GlassStroke)
                                ) {
                                    Text(
                                        text = candidate.second,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.height(250.dp)
                    ) {
                        items(VirtualGiftCatalog.gifts) { gift ->
                            Surface(
                                onClick = {
                                    viewModel.sendGift(selectedTarget.first, selectedTarget.second, gift)
                                    showGiftSheet = false
                                },
                                shape = RoundedCornerShape(16.dp),
                                color = ElevatedSurface,
                                border = BorderStroke(1.dp, GlassStroke)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(gift.emoji, fontSize = 32.sp)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(gift.name, style = MaterialTheme.typography.labelLarge, color = Color.White, maxLines = 1)
                                    Text("+${gift.points} pts", style = MaterialTheme.typography.labelSmall, color = GoldSpark)
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                }
            }
        }
    }

    // Invite Friends Sheet
    if (showInviteSheet && room != null) {
        ModalBottomSheet(
            onDismissRequest = { showInviteSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
                Text("Invite Friends to Room #${room.shortRoomId}", style = MaterialTheme.typography.titleLarge, color = Color.White)
                Spacer(modifier = Modifier.height(10.dp))
                val invitees = allActiveProfiles.filter { it.userId != myProfile.userId && it.userId !in blockedIds }
                LazyColumn(modifier = Modifier.height(300.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(invitees, key = { it.userId }) { friend ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ElevatedSurface
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                NeonAvatar(friend.username, friend.avatarKey, friend.avatarUrl, size = 40.dp, showOnlineDot = true, isOnline = friend.online)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(friend.username, style = MaterialTheme.typography.titleMedium, color = Color.White)
                                    Text(if (friend.online) "Online" else "Offline", style = MaterialTheme.typography.labelSmall, color = NeonCyan)
                                }
                                Button(
                                    onClick = {
                                        onInviteFriend(friend, room)
                                        showInviteSheet = false
                                    }
                                ) {
                                    Text("Invite")
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }

    // Edit Pinned Notice Dialog
    if (showEditNoticeDialog && room != null) {
        var noticeDraft by remember { mutableStateOf(room.pinnedNotice) }
        AlertDialog(
            onDismissRequest = { showEditNoticeDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Pinned Room Notice") },
            text = {
                OutlinedTextField(
                    value = noticeDraft,
                    onValueChange = { if (it.length <= 200) noticeDraft = it },
                    label = { Text("Notice") },
                    minLines = 2
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.updateNotice(noticeDraft)
                    showEditNoticeDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showEditNoticeDialog = false }) { Text("Cancel") }
            }
        )
    }

    showReportDialog?.let { (targetUid, targetRid, targetName) ->
        ReportDialog(
            targetName = targetName,
            onDismiss = { showReportDialog = null },
            onSubmit = { reason, details ->
                onReport(targetUid, targetRid, targetName, reason, details)
                showReportDialog = null
            }
        )
    }
}

@Composable
private fun RoomTopBar(
    room: VoiceRoom,
    participantCount: Int,
    webRtcStatus: String,
    speakerphoneOn: Boolean,
    isOwnerOrMod: Boolean,
    canEndRoom: Boolean,
    onToggleSpeakerphone: () -> Unit,
    onInviteClick: () -> Unit,
    onEditNoticeClick: () -> Unit,
    onReportRoomClick: () -> Unit,
    onEndRoomClick: () -> Unit,
    onLeaveClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = room.title,
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (room.visibility == "private") {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Private room",
                        tint = GoldSpark,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Text(
                    text = "ID ${room.shortRoomId} · $participantCount online",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    color = LiveEmerald.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = webRtcStatus,
                        style = MaterialTheme.typography.labelSmall,
                        color = LiveEmerald,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }

        IconButton(onClick = onToggleSpeakerphone) {
            Icon(
                imageVector = Icons.Default.VolumeUp,
                contentDescription = "Toggle speakerphone",
                tint = if (speakerphoneOn) NeonCyan else TextMuted
            )
        }
        IconButton(onClick = onInviteClick, modifier = Modifier.testTag("room_invite_button")) {
            Icon(Icons.Default.GroupAdd, contentDescription = "Invite friends", tint = NeonCyan)
        }
        if (isOwnerOrMod) {
            IconButton(onClick = onEditNoticeClick) {
                Icon(Icons.Default.Edit, contentDescription = "Edit room notice", tint = VividViolet)
            }
        } else {
            IconButton(onClick = onReportRoomClick) {
                Icon(Icons.Default.Flag, contentDescription = "Report room", tint = GoldSpark)
            }
        }
        if (canEndRoom) {
            IconButton(onClick = onEndRoomClick, modifier = Modifier.testTag("room_end_button")) {
                Icon(Icons.Default.Close, contentDescription = "End room", tint = DangerCrimson)
            }
        }
        IconButton(onClick = onLeaveClick, modifier = Modifier.testTag("room_leave_button")) {
            Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Leave room", tint = Color.White)
        }
    }
}

@Composable
private fun SeatTile(
    seatNumber: Int,
    occupant: RoomParticipant?,
    isMe: Boolean,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp)
            .testTag("seat_tile_$seatNumber")
    ) {
        if (occupant == null) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(ElevatedSurface.copy(alpha = 0.72f))
                    .border(1.dp, GlassStroke, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Take seat $seatNumber",
                    tint = TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Seat $seatNumber",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                maxLines = 1
            )
        } else {
            Box(contentAlignment = Alignment.BottomEnd) {
                NeonAvatar(
                    username = occupant.username,
                    avatarKey = occupant.avatarKey,
                    size = 54.dp,
                    isSpeaking = !occupant.muted
                )
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(if (occupant.muted) DangerCrimson else LiveEmerald)
                        .border(1.dp, VoidBackground, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (occupant.muted) Icons.Default.MicOff else Icons.Default.Mic,
                        contentDescription = if (occupant.muted) "Muted" else "Unmuted",
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (isMe) "${occupant.username} (You)" else occupant.username,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (occupant.role == "owner" || occupant.role == "moderator") FontWeight.Bold else FontWeight.Medium
                ),
                color = when (occupant.role) {
                    "owner" -> GoldSpark
                    "moderator" -> NeonCyan
                    else -> Color.White
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun RoomChatBubble(
    msg: RoomMessage,
    canModerate: Boolean,
    onDelete: () -> Unit
) {
    val bgColor = when (msg.type) {
        "gift" -> HotMagenta.copy(alpha = 0.2f)
        "system" -> ElectricBlue.copy(alpha = 0.16f)
        else -> ElevatedSurface.copy(alpha = 0.88f)
    }
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(14.dp),
        border = if (msg.type == "gift") BorderStroke(1.dp, GoldSpark.copy(alpha = 0.6f)) else null
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                if (msg.type != "system") {
                    Text(
                        text = msg.senderName,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (msg.type == "gift") GoldSpark else NeonCyan
                    )
                }
                Text(
                    text = msg.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White
                )
            }
            if (canModerate && msg.type != "system") {
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Remove message",
                        tint = TextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FloatingEmojiBadge(reaction: FloatingReaction) {
    val yOffset = remember(reaction.id) { Animatable(0f) }
    LaunchedEffect(reaction.id) {
        yOffset.animateTo(-42f, animationSpec = tween(1600))
    }
    Text(
        text = reaction.emoji,
        fontSize = 28.sp,
        modifier = Modifier.offset(y = yOffset.value.dp)
    )
}

@Composable
private fun GiftCelebrationBanner(gift: GiftAnimationEvent) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(2.dp, NeonGradientBrush),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 28.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(gift.giftEmoji, fontSize = 52.sp)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "${gift.senderName} sent ${gift.giftName}!",
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                textAlign = TextAlign.Center
            )
            Text(
                text = "To ${gift.recipientName} · +${gift.points} Popularity",
                style = MaterialTheme.typography.labelLarge,
                color = GoldSpark
            )
        }
    }
}
