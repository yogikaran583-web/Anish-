package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.FollowEdge
import com.example.data.model.GameProfile
import com.example.data.model.PublicProfile
import com.example.data.model.RoomCategory
import com.example.data.model.UiState
import com.example.data.model.VoiceRoom
import com.example.ui.components.NeonAvatar
import com.example.ui.components.NeonGradientButton
import com.example.ui.components.RoomCard
import com.example.ui.theme.DangerCrimson
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.GlassStroke
import com.example.ui.theme.GoldSpark
import com.example.ui.theme.HotMagenta
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.PurpleBlueGradientBrush
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary

@Composable
fun HomeScreen(
    myProfile: PublicProfile,
    gameProfile: GameProfile?,
    isAdmin: Boolean,
    roomsState: UiState<List<VoiceRoom>>,
    profilesState: UiState<List<PublicProfile>>,
    searchQuery: String,
    selectedCategory: RoomCategory,
    followingIds: Set<String>,
    blockedIds: Set<String>,
    onSearchChange: (String) -> Unit,
    onCategorySelected: (RoomCategory) -> Unit,
    onRoomClick: (String) -> Unit,
    onCreateRoomClick: () -> Unit,
    onUserClick: (PublicProfile) -> Unit,
    onOpenGames: (Int) -> Unit
) {
    val activeProfiles = (profilesState as? UiState.Success)?.data
        ?.filter { it.userId !in blockedIds }
        ?: emptyList()

    val trendingRooms = ((roomsState as? UiState.Success)?.data ?: emptyList())
        .sortedByDescending { it.trendingScore + it.participantCount * 3L }
        .take(5)

    var pinPromptRoom by remember { mutableStateOf<VoiceRoom?>(null) }
    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }

    val attemptRoomJoin: (VoiceRoom) -> Unit = { room ->
        val requiresPin = room.visibility == "private" &&
            !room.roomPin.isNullOrBlank() &&
            room.ownerId != myProfile.userId &&
            !isAdmin
        if (requiresPin) {
            pinInput = ""
            pinError = null
            pinPromptRoom = room
        } else {
            onRoomClick(room.id)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NeonAvatar(
                        username = myProfile.username,
                        avatarKey = myProfile.avatarKey,
                        avatarUrl = myProfile.avatarUrl,
                        size = 44.dp,
                        showOnlineDot = true,
                        isOnline = myProfile.online
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Voice Party",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White
                        )
                        Text(
                            text = "ID ${myProfile.shortId} · ${myProfile.popularityPoints} pts",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonCyan
                        )
                    }
                }

                Surface(
                    onClick = onCreateRoomClick,
                    shape = RoundedCornerShape(14.dp),
                    color = Color.Transparent,
                    modifier = Modifier.testTag("home_create_room_button")
                ) {
                    Box(
                        modifier = Modifier
                            .background(PurpleBlueGradientBrush)
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Create room",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Create Room",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }

        // Search Bar
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Search rooms by name, topic, or #ID...") },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = "Search rooms", tint = NeonCyan)
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear search", tint = TextSecondary)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NeonCyan,
                    unfocusedBorderColor = GlassStroke,
                    focusedContainerColor = ElevatedSurface,
                    unfocusedContainerColor = ElevatedSurface
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .testTag("home_search_input")
            )
        }

        // Category Chips
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(RoomCategory.entries) { category ->
                    val selected = category == selectedCategory
                    FilterChip(
                        selected = selected,
                        onClick = { onCategorySelected(category) },
                        label = {
                            Text(
                                text = category.label,
                                style = MaterialTheme.typography.labelLarge
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NeonPurple,
                            selectedLabelColor = Color.White,
                            containerColor = ElevatedSurface,
                            labelColor = TextSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = GlassStroke,
                            selectedBorderColor = NeonCyan
                        ),
                        modifier = Modifier.testTag("category_chip_${category.label.lowercase()}")
                    )
                }
            }
        }

        // Giridih Game & Lucky 77 Arcade Section
        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Casino,
                        contentDescription = "Party Games",
                        tint = GoldSpark,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Games Arcade (100% Free-Play)",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    GameShortcutBanner(
                        title = "Giridih Game",
                        subtitle = "${gameProfile?.giridihPoints ?: 200L} pts · Daily Bonus",
                        imageRes = R.drawable.img_game_giridih,
                        accent = NeonCyan,
                        onClick = { onOpenGames(0) },
                        modifier = Modifier.weight(1f).testTag("home_giridih_card")
                    )
                    GameShortcutBanner(
                        title = "Lucky 77",
                        subtitle = "${gameProfile?.lucky77Coins ?: 500L} Free Coins",
                        imageRes = R.drawable.img_game_lucky77,
                        accent = GoldSpark,
                        onClick = { onOpenGames(1) },
                        modifier = Modifier.weight(1f).testTag("home_lucky77_card")
                    )
                }
            }
        }

        // Trending Rooms Carousel
        if (trendingRooms.isNotEmpty() && searchQuery.isBlank() && selectedCategory == RoomCategory.ALL) {
            item {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocalFireDepartment,
                            contentDescription = "Trending",
                            tint = HotMagenta,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Trending Rooms",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(trendingRooms, key = { "trending_${it.id}" }) { room ->
                            Box(modifier = Modifier.width(290.dp)) {
                                RoomCard(room = room, onClick = { attemptRoomJoin(room) })
                            }
                        }
                    }
                }
            }
        }

        // Popular Users Strip
        if (activeProfiles.isNotEmpty()) {
            item {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = "Popular users",
                            tint = GoldSpark,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Popular Hosts & Creators",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(activeProfiles.take(12), key = { it.userId }) { user ->
                            Card(
                                onClick = { onUserClick(user) },
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, GlassStroke),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                                modifier = Modifier.width(126.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    NeonAvatar(
                                        username = user.username,
                                        avatarKey = user.avatarKey,
                                        avatarUrl = user.avatarUrl,
                                        size = 52.dp,
                                        showOnlineDot = true,
                                        isOnline = user.online
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = user.username,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${user.popularityPoints} pts",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = GoldSpark
                                    )
                                    if (user.userId != myProfile.userId && user.userId in followingIds) {
                                        Text(
                                            text = "Following",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = NeonCyan
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Live Rooms Section Header
        item {
            Text(
                text = if (selectedCategory == RoomCategory.ALL) "Live Voice Rooms" else "${selectedCategory.label} Rooms",
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }

        when (roomsState) {
            is UiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = NeonCyan)
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                    ) {
                        Text(
                            text = roomsState.message,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                }
            }
            is UiState.Success -> {
                if (roomsState.data.isEmpty()) {
                    item {
                        EmptyRoomsState(
                            hasFilter = searchQuery.isNotBlank() || selectedCategory != RoomCategory.ALL,
                            onCreateRoomClick = onCreateRoomClick
                        )
                    }
                } else {
                    items(roomsState.data, key = { it.id }) { room ->
                        Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                            RoomCard(
                                room = room,
                                onClick = { attemptRoomJoin(room) }
                            )
                        }
                    }
                }
            }
        }
    }

    pinPromptRoom?.let { lockedRoom ->
        AlertDialog(
            onDismissRequest = { pinPromptRoom = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = GoldSpark)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Private Room PIN")
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Enter the PIN shared by ${lockedRoom.ownerName} to enter \"${lockedRoom.title}\".",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { if (it.length <= 8) pinInput = it },
                        label = { Text("Room PIN") },
                        singleLine = true,
                        isError = pinError != null,
                        modifier = Modifier.fillMaxWidth().testTag("private_room_pin_input")
                    )
                    pinError?.let { err ->
                        Text(err, style = MaterialTheme.typography.labelSmall, color = DangerCrimson)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (pinInput.trim() == lockedRoom.roomPin?.trim()) {
                            pinPromptRoom = null
                            onRoomClick(lockedRoom.id)
                        } else {
                            pinError = "Incorrect PIN. Try again."
                        }
                    },
                    modifier = Modifier.testTag("private_room_join_button")
                ) {
                    Text("Join Room")
                }
            },
            dismissButton = {
                TextButton(onClick = { pinPromptRoom = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun GameShortcutBanner(
    title: String,
    subtitle: String,
    imageRes: Int,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = modifier
    ) {
        Box(modifier = Modifier.fillMaxWidth().height(110.dp)) {
            Image(
                painter = painterResource(id = imageRes),
                contentDescription = title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.15f), Color.Black.copy(alpha = 0.85f))
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(12.dp)
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun EmptyRoomsState(
    hasFilter: Boolean,
    onCreateRoomClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, GlassStroke),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_stage),
                contentDescription = "No live rooms",
                modifier = Modifier
                    .size(132.dp)
                    .clip(CircleShape),
                contentScale = ContentScale.Crop
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = if (hasFilter) "No matching rooms right now" else "Start the First Party!",
                style = MaterialTheme.typography.titleLarge,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (hasFilter) "Try a different category or search query, or launch your own stage."
                else "Open a 12-seat voice room and invite friends to talk, game, or play music together.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(16.dp))
            NeonGradientButton(
                text = "Launch Voice Room",
                onClick = onCreateRoomClick,
                modifier = Modifier.fillMaxWidth(),
                testTag = "empty_create_room_button"
            )
        }
    }
}

@Composable
fun DiscoverScreen(
    myProfile: PublicProfile,
    profilesState: UiState<List<PublicProfile>>,
    following: List<FollowEdge>,
    followers: List<FollowEdge>,
    blockedIds: Set<String>,
    onUserClick: (PublicProfile) -> Unit,
    onToggleFollow: (PublicProfile, Boolean) -> Unit,
    onMessageUser: (PublicProfile) -> Unit,
    onVoiceCallUser: (PublicProfile) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var search by remember { mutableStateOf("") }
    val tabs = listOf("Online", "Leaderboard", "Friends")

    val followingIds = remember(following) { following.map { it.targetUserId }.toSet() }
    val followerIds = remember(followers) { followers.map { it.targetUserId }.toSet() }

    val allProfiles = (profilesState as? UiState.Success)?.data
        ?.filter { it.userId !in blockedIds }
        ?: emptyList()

    val q = search.trim().lowercase()
    val displayed = remember(allProfiles, selectedTab, q, followingIds, followerIds) {
        val base = when (selectedTab) {
            0 -> allProfiles.sortedWith(compareByDescending<PublicProfile> { it.online }.thenByDescending { it.popularityPoints })
            1 -> allProfiles.sortedByDescending { it.popularityPoints }
            else -> allProfiles.filter { it.userId in followingIds || it.userId in followerIds }
        }
        if (q.isEmpty()) base
        else base.filter {
            it.username.lowercase().contains(q) || it.shortId.lowercase().contains(q)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
            Text(
                text = "Discover People",
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search users by name or VP-ID...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search users", tint = NeonCyan) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().testTag("discover_search_input")
            )
        }

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = NeonCyan
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = { Text(title, style = MaterialTheme.typography.labelLarge) }
                )
            }
        }

        if (profilesState is UiState.Loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = NeonCyan)
            }
        } else if (displayed.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = if (selectedTab == 2) "Follow people to build your Friends list!" else "No users found.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextSecondary
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(displayed, key = { it.userId }) { user ->
                    val isSelf = user.userId == myProfile.userId
                    val isFollowing = user.userId in followingIds
                    val isMutualFriend = isFollowing && user.userId in followerIds
                    Card(
                        onClick = { onUserClick(user) },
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
                                username = user.username,
                                avatarKey = user.avatarKey,
                                avatarUrl = user.avatarUrl,
                                size = 50.dp,
                                showOnlineDot = true,
                                isOnline = user.online
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = user.username,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (isMutualFriend) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(
                                            color = LiveEmerald.copy(alpha = 0.2f),
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Text(
                                                text = "Friend",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = LiveEmerald,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "${user.shortId} · ${user.popularityPoints} pts · ${if (user.online) "Online" else "Offline"}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (user.online) NeonCyan else TextMuted
                                )
                            }
                            if (!isSelf) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Surface(
                                        onClick = { onToggleFollow(user, isFollowing) },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (isFollowing) ElevatedSurface else ElectricBlue,
                                        border = BorderStroke(1.dp, if (isFollowing) GlassStroke else ElectricBlue),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(horizontal = 12.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = if (isFollowing) "Following" else "Follow",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White
                                            )
                                        }
                                    }
                                    Surface(
                                        onClick = { onMessageUser(user) },
                                        shape = RoundedCornerShape(12.dp),
                                        color = ElevatedSurface,
                                        border = BorderStroke(1.dp, GlassStroke),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(horizontal = 10.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text("Chat", style = MaterialTheme.typography.labelSmall, color = NeonCyan)
                                        }
                                    }
                                    IconButton(
                                        onClick = { onVoiceCallUser(user) },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(LiveEmerald.copy(alpha = 0.2f))
                                            .testTag("discover_call_${user.userId}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Call,
                                            contentDescription = "1-to-1 Voice Call",
                                            tint = LiveEmerald,
                                            modifier = Modifier.size(18.dp)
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
}
