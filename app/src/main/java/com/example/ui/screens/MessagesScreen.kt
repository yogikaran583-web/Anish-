package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.Conversation
import com.example.data.model.DirectMessage
import com.example.data.model.PublicProfile
import com.example.data.model.UiState
import com.example.ui.components.NeonAvatar
import com.example.ui.theme.DangerCrimson
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.GlassStroke
import com.example.ui.theme.GoldSpark
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.flow.Flow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessagesScreen(
    myProfile: PublicProfile,
    conversationsState: UiState<List<Conversation>>,
    activeProfiles: List<PublicProfile>,
    blockedIds: Set<String>,
    selectedChatUser: PublicProfile?,
    observeDirectMessages: (String) -> Flow<List<DirectMessage>>,
    onSelectChatUser: (PublicProfile?) -> Unit,
    onSendDirectMessage: (PublicProfile, String) -> Unit,
    onVoiceCallUser: (PublicProfile) -> Unit,
    onBlockUser: (PublicProfile) -> Unit,
    onReportUser: (PublicProfile) -> Unit
) {
    var showNewChatPicker by remember { mutableStateOf(false) }

    if (selectedChatUser != null) {
        BackHandler { onSelectChatUser(null) }
        val conversationId = remember(myProfile.userId, selectedChatUser.userId) {
            listOf(myProfile.userId, selectedChatUser.userId).sorted().joinToString("_")
        }
        val messages by observeDirectMessages(conversationId).collectAsStateWithLifecycle(initialValue = emptyList())
        DirectChatView(
            myUserId = myProfile.userId,
            otherUser = selectedChatUser,
            messages = messages,
            onBack = { onSelectChatUser(null) },
            onSend = { text -> onSendDirectMessage(selectedChatUser, text) },
            onVoiceCall = { onVoiceCallUser(selectedChatUser) },
            onBlock = { onBlockUser(selectedChatUser); onSelectChatUser(null) },
            onReport = { onReportUser(selectedChatUser) }
        )
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Private Messages",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White
                )
                Text(
                    text = "1-on-1 encrypted friend chats",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
            IconButton(
                onClick = { showNewChatPicker = true },
                modifier = Modifier.testTag("new_dm_button")
            ) {
                Icon(
                    imageVector = Icons.Default.AddComment,
                    contentDescription = "New message",
                    tint = NeonCyan
                )
            }
        }

        when (conversationsState) {
            is UiState.Loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = NeonCyan)
                }
            }
            is UiState.Error -> {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(conversationsState.message, color = DangerCrimson)
                }
            }
            is UiState.Success -> {
                val visible = conversationsState.data.filter { conv ->
                    val otherId = conv.participantIds.firstOrNull { it != myProfile.userId }
                    otherId == null || otherId !in blockedIds
                }
                if (visible.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "No conversations yet",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Tap the message icon above to start chatting privately with online users or friends.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(visible, key = { it.id }) { conv ->
                            val otherId = conv.participantIds.firstOrNull { it != myProfile.userId } ?: ""
                            val otherName = conv.participantNames[otherId] ?: "Voice Party User"
                            val otherAvatar = conv.participantAvatars[otherId] ?: "aurora"
                            val matchedProfile = activeProfiles.firstOrNull { it.userId == otherId }
                                ?: PublicProfile(userId = otherId, username = otherName, avatarKey = otherAvatar)

                            Card(
                                onClick = { onSelectChatUser(matchedProfile) },
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, GlassStroke),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    NeonAvatar(
                                        username = matchedProfile.username,
                                        avatarKey = matchedProfile.avatarKey,
                                        avatarUrl = matchedProfile.avatarUrl,
                                        size = 48.dp,
                                        showOnlineDot = true,
                                        isOnline = matchedProfile.online
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = matchedProfile.username,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = Color.White
                                        )
                                        Text(
                                            text = conv.lastMessage,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewChatPicker) {
        ModalBottomSheet(
            onDismissRequest = { showNewChatPicker = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
                Text("Start Private Chat", style = MaterialTheme.typography.titleLarge, color = Color.White)
                Spacer(modifier = Modifier.height(12.dp))
                val peers = activeProfiles.filter { it.userId != myProfile.userId && it.userId !in blockedIds }
                if (peers.isEmpty()) {
                    Text("No other active users online yet.", color = TextMuted, modifier = Modifier.padding(vertical = 20.dp))
                } else {
                    LazyColumn(
                        modifier = Modifier.height(340.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(peers, key = { it.userId }) { peer ->
                            Surface(
                                onClick = {
                                    showNewChatPicker = false
                                    onSelectChatUser(peer)
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = ElevatedSurface
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    NeonAvatar(peer.username, peer.avatarKey, peer.avatarUrl, size = 40.dp, showOnlineDot = true, isOnline = peer.online)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(peer.username, style = MaterialTheme.typography.titleMedium, color = Color.White)
                                        Text(peer.shortId, style = MaterialTheme.typography.labelSmall, color = NeonCyan)
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun DirectChatView(
    myUserId: String,
    otherUser: PublicProfile,
    messages: List<DirectMessage>,
    onBack: () -> Unit,
    onSend: (String) -> Unit,
    onVoiceCall: () -> Unit,
    onBlock: () -> Unit,
    onReport: () -> Unit
) {
    var draft by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, GlassStroke)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("dm_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                NeonAvatar(otherUser.username, otherUser.avatarKey, otherUser.avatarUrl, size = 40.dp, showOnlineDot = true, isOnline = otherUser.online)
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(otherUser.username, style = MaterialTheme.typography.titleMedium, color = Color.White)
                    Text(if (otherUser.online) "Online" else "Offline", style = MaterialTheme.typography.labelSmall, color = NeonCyan)
                }
                IconButton(onClick = onVoiceCall, modifier = Modifier.testTag("dm_voice_call_button")) {
                    Icon(Icons.Default.Call, contentDescription = "1-to-1 Voice Call", tint = LiveEmerald)
                }
                IconButton(onClick = onReport) {
                    Icon(Icons.Default.Flag, contentDescription = "Report user", tint = GoldSpark)
                }
                IconButton(onClick = onBlock) {
                    Icon(Icons.Default.Block, contentDescription = "Block user", tint = DangerCrimson)
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                val isMine = msg.senderId == myUserId
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = if (isMine) Alignment.CenterEnd else Alignment.CenterStart
                ) {
                    Surface(
                        color = if (isMine) NeonPurple else ElevatedSurface,
                        shape = RoundedCornerShape(
                            topStart = 18.dp,
                            topEnd = 18.dp,
                            bottomStart = if (isMine) 18.dp else 4.dp,
                            bottomEnd = if (isMine) 4.dp else 18.dp
                        ),
                        modifier = Modifier.widthIn(max = 280.dp)
                    ) {
                        Text(
                            text = msg.text,
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { if (it.length <= 500) draft = it },
                placeholder = { Text("Send a private message...") },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.weight(1f).testTag("dm_message_input")
            )
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(
                onClick = {
                    val trimmed = draft.trim()
                    if (trimmed.isNotEmpty()) {
                        onSend(trimmed)
                        draft = ""
                    }
                },
                modifier = Modifier
                    .size(48.dp)
                    .background(ElectricBlue, RoundedCornerShape(50))
                    .testTag("dm_send_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send message", tint = Color.White)
            }
        }
    }
}
