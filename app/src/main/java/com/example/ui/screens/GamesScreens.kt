package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Redeem
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.GameProfile
import com.example.data.model.GameRound
import com.example.data.model.GamesConfig
import com.example.data.model.GiridihSymbolCatalog
import com.example.data.model.PublicProfile
import com.example.ui.components.NeonAvatar
import com.example.ui.components.NeonGradientButton
import com.example.ui.theme.CardGlowGradientBrush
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
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBackground

@Composable
fun GamesHubScreen(
    initialTab: Int,
    myProfile: PublicProfile,
    gameProfile: GameProfile?,
    gamesConfig: GamesConfig,
    leaderboard: List<GameProfile>,
    history: List<GameRound>,
    latestGiridihRound: GameRound?,
    latestLucky77Round: GameRound?,
    isBusy: Boolean,
    onBack: () -> Unit,
    onEnsureWallet: () -> Unit,
    onPlayGiridih: (Int, Long) -> Unit,
    onClaimGiridihBonus: () -> Unit,
    onPlayLucky77: (Long) -> Unit,
    onClaimLucky77Reward: () -> Unit,
    onClaimFreeRefill: (String) -> Unit
) {
    BackHandler { onBack() }

    LaunchedEffect(Unit) {
        onEnsureWallet()
    }

    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 3)) }
    val tabs = listOf("Giridih", "Lucky 77", "Leaders", "History")

    val giridihPoints = gameProfile?.giridihPoints ?: 200L
    val lucky77Coins = gameProfile?.lucky77Coins ?: 500L

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBackground)
    ) {
        // Header Bar
        Surface(color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, GlassStroke)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("games_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }
                Icon(
                    imageVector = Icons.Default.Casino,
                    contentDescription = "Games Arcade",
                    tint = GoldSpark
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Party Games Arcade",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                    Text(
                        text = "Free-Play · $giridihPoints Giridih Pts · $lucky77Coins Lucky Coins",
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = NeonCyan
        ) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(label, maxLines = 1) },
                    modifier = Modifier.testTag("games_tab_$idx")
                )
            }
        }

        when (selectedTab) {
            0 -> GiridihGameTab(
                points = giridihPoints,
                played = gameProfile?.giridihPlayed ?: 0L,
                wins = gameProfile?.giridihWins ?: 0L,
                gamesConfig = gamesConfig,
                latestRound = latestGiridihRound,
                isBusy = isBusy,
                onPlay = onPlayGiridih,
                onClaimDailyBonus = onClaimGiridihBonus,
                onClaimRefill = { onClaimFreeRefill("giridih") }
            )
            1 -> Lucky77GameTab(
                coins = lucky77Coins,
                played = gameProfile?.lucky77Played ?: 0L,
                wins = gameProfile?.lucky77Wins ?: 0L,
                gamesConfig = gamesConfig,
                latestRound = latestLucky77Round,
                isBusy = isBusy,
                onSpin = onPlayLucky77,
                onClaimDailyReward = onClaimLucky77Reward,
                onClaimRefill = { onClaimFreeRefill("lucky77") }
            )
            2 -> GamesLeaderboardTab(
                myUserId = myProfile.userId,
                leaderboard = leaderboard
            )
            3 -> GamesHistoryTab(history = history)
        }
    }
}

@Composable
private fun GiridihGameTab(
    points: Long,
    played: Long,
    wins: Long,
    gamesConfig: GamesConfig,
    latestRound: GameRound?,
    isBusy: Boolean,
    onPlay: (Int, Long) -> Unit,
    onClaimDailyBonus: () -> Unit,
    onClaimRefill: () -> Unit
) {
    var selectedSymbolIdx by remember { mutableIntStateOf(0) }
    var selectedStake by remember { mutableLongStateOf(25L) }
    val stakes = listOf(10L, 25L, 50L, 100L)

    val pulseTransition = rememberInfiniteTransition(label = "giridihPulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isBusy) 1.07f else 1.02f,
        animationSpec = infiniteRepeatable(
            animation = tween(650, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Banner
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.45f)),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_game_giridih),
                        contentDescription = "Giridih Game Arena",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp),
                        contentScale = ContentScale.Crop
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Black.copy(alpha = 0.2f), VoidBackground.copy(alpha = 0.92f))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(16.dp)
                    ) {
                        Surface(
                            color = LiveEmerald.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, LiveEmerald.copy(alpha = 0.6f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Verified, contentDescription = null, tint = LiveEmerald, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "FREE-PLAY MODE · FAIR RANDOM",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LiveEmerald
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Giridih Symbol Arena", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                        Text(
                            text = "Pick a lucky emblem: Direct Hit = 5x · Bonus Emblem = 2x",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            }
        }

        // Balance & Daily Bonus Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, GlassStroke),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CardGlowGradientBrush)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Giridih Points", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            Text("$points pts", style = MaterialTheme.typography.headlineMedium, color = GoldSpark, fontWeight = FontWeight.Bold)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Played / Wins", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            val winRate = if (played > 0) ((wins * 100) / played) else 0L
                            Text("$played / $wins ($winRate%)", style = MaterialTheme.typography.titleMedium, color = NeonCyan)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = onClaimDailyBonus,
                            colors = ButtonDefaults.buttonColors(containerColor = NeonPurple),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("giridih_daily_bonus_button")
                        ) {
                            Icon(Icons.Default.Redeem, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Daily +${gamesConfig.giridihDailyBonus}", maxLines = 1)
                        }
                        if (points < 50L) {
                            OutlinedButton(
                                onClick = onClaimRefill,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, LiveEmerald),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("giridih_refill_button")
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, tint = LiveEmerald, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("+100 Free", color = LiveEmerald)
                            }
                        }
                    }
                }
            }
        }

        if (!gamesConfig.giridihEnabled) {
            item {
                Surface(
                    color = DangerCrimson.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, DangerCrimson.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = "Giridih Game is temporarily paused by Admin.",
                        color = Color.White,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        }

        // Latest Result Reveal
        latestRound?.let { round ->
            item {
                AnimatedVisibility(
                    visible = true,
                    enter = scaleIn(tween(240)) + fadeIn()
                ) {
                    Surface(
                        color = if (round.won) LiveEmerald.copy(alpha = 0.18f) else ElevatedSurface,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.5.dp, if (round.won) LiveEmerald else GlassStroke),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (round.won) "Winner! +${round.payout} pts" else "Result: ${round.resultLabel}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (round.won) LiveEmerald else Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Seed ${round.fairSeed}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NeonCyan
                                )
                            }
                            Text(
                                text = "Your Pick: ${round.pickLabel} · Outcome: ${round.resultLabel}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
        }

        // Symbol Board
        item {
            Text("Choose Your Giridih Emblem", style = MaterialTheme.typography.titleMedium, color = Color.White)
            Spacer(modifier = Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                GiridihSymbolCatalog.symbols.chunked(3).forEach { rowSymbols ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowSymbols.forEach { sym ->
                            val selected = selectedSymbolIdx == sym.index
                            Card(
                                onClick = { selectedSymbolIdx = sym.index },
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) NeonCyan else GlassStroke
                                ),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (selected) NeonPurple.copy(alpha = 0.28f) else ElevatedSurface
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .scale(if (selected) pulseScale else 1f)
                                    .testTag("giridih_symbol_${sym.index}")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 14.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(sym.emoji, fontSize = 30.sp)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = sym.name,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) NeonCyan else Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Stake Chips & Play Button
        item {
            Text("Select Free-Play Stake", style = MaterialTheme.typography.titleMedium, color = Color.White)
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                stakes.forEach { stake ->
                    val active = selectedStake == stake
                    FilterChip(
                        selected = active,
                        onClick = { selectedStake = stake },
                        label = { Text("$stake pts") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricBlue,
                            selectedLabelColor = Color.White,
                            containerColor = ElevatedSurface,
                            labelColor = TextSecondary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("giridih_stake_$stake")
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            val pickedSymbol = GiridihSymbolCatalog.symbols[selectedSymbolIdx]
            NeonGradientButton(
                text = if (isBusy) "Drawing..." else "Play ${pickedSymbol.emoji} ${pickedSymbol.name} ($selectedStake pts)",
                enabled = gamesConfig.giridihEnabled && !isBusy && points >= selectedStake,
                onClick = { onPlay(selectedSymbolIdx, selectedStake) },
                modifier = Modifier.fillMaxWidth(),
                testTag = "giridih_play_button"
            )
        }
    }
}

@Composable
private fun Lucky77GameTab(
    coins: Long,
    played: Long,
    wins: Long,
    gamesConfig: GamesConfig,
    latestRound: GameRound?,
    isBusy: Boolean,
    onSpin: (Long) -> Unit,
    onClaimDailyReward: () -> Unit,
    onClaimRefill: () -> Unit
) {
    var selectedStake by remember { mutableLongStateOf(25L) }
    val stakes = listOf(10L, 25L, 50L, 100L)

    val reels = remember(latestRound) {
        val parts = latestRound?.resultLabel?.split(" · ")
        if (parts != null && parts.size == 3) parts else listOf("7️⃣", "💎", "7️⃣")
    }

    val spinTransition = rememberInfiniteTransition(label = "lucky77Spin")
    val reelScale by spinTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isBusy) 1.1f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(320, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "reelScale"
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Banner
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, GoldSpark.copy(alpha = 0.55f)),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_game_lucky77),
                        contentDescription = "Lucky 77 Game",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp),
                        contentScale = ContentScale.Crop
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Black.copy(alpha = 0.22f), VoidBackground.copy(alpha = 0.94f))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(16.dp)
                    ) {
                        Surface(
                            color = GoldSpark.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, GoldSpark.copy(alpha = 0.7f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Shield, contentDescription = null, tint = GoldSpark, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "100% VIRTUAL COINS · NO REAL MONEY",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GoldSpark
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Lucky 77 Arena", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                        Text(
                            text = "Free virtual coins entertainment · Spin for 7-7-7 jackpots!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            }
        }

        // Virtual Coins & Daily Reward
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, GlassStroke),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CardGlowGradientBrush)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Free Virtual Coins", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            Text("$coins coins", style = MaterialTheme.typography.headlineMedium, color = GoldSpark, fontWeight = FontWeight.Bold)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Spins / Wins", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            val winRate = if (played > 0) ((wins * 100) / played) else 0L
                            Text("$played / $wins ($winRate%)", style = MaterialTheme.typography.titleMedium, color = HotMagenta)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = onClaimDailyReward,
                            colors = ButtonDefaults.buttonColors(containerColor = HotMagenta),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("lucky77_daily_reward_button")
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Daily +${gamesConfig.lucky77DailyReward}", maxLines = 1)
                        }
                        if (coins < 50L) {
                            OutlinedButton(
                                onClick = onClaimRefill,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, LiveEmerald),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("lucky77_refill_button")
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, tint = LiveEmerald, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("+200 Free", color = LiveEmerald)
                            }
                        }
                    }
                }
            }
        }

        if (!gamesConfig.lucky77Enabled) {
            item {
                Surface(
                    color = DangerCrimson.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, DangerCrimson.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = "Lucky 77 Game is temporarily paused by Admin.",
                        color = Color.White,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        }

        // 77 Reel Machine Display
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(2.dp, NeonGradientBrush),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        reels.forEachIndexed { idx, symbol ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(86.dp)
                                    .scale(reelScale)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(ElevatedSurface)
                                    .border(1.5.dp, if (symbol == "7️⃣") GoldSpark else GlassStroke, RoundedCornerShape(18.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (isBusy) listOf("7️⃣", "⚡", "💎")[(idx + 1) % 3] else symbol,
                                    fontSize = 38.sp
                                )
                            }
                        }
                    }

                    latestRound?.let { round ->
                        Surface(
                            color = if (round.won) GoldSpark.copy(alpha = 0.16f) else ElevatedSurface,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, if (round.won) GoldSpark else GlassStroke),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = if (round.won) "JACKPOT! +${round.payout} Free Coins" else "Try Again · ${round.resultLabel}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (round.won) GoldSpark else TextSecondary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Fair Seed: ${round.fairSeed}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NeonCyan
                                )
                            }
                        }
                    }

                    // Payout Table
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Text("7·7·7 = 10x", style = MaterialTheme.typography.labelSmall, color = GoldSpark)
                        Text("3 Match / Two 7s = 3x", style = MaterialTheme.typography.labelSmall, color = NeonCyan)
                        Text("One 7 = 1.5x", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                }
            }
        }

        // Stake Selector + Spin Button
        item {
            Text("Choose Free Coin Spin", style = MaterialTheme.typography.titleMedium, color = Color.White)
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                stakes.forEach { stake ->
                    val active = selectedStake == stake
                    FilterChip(
                        selected = active,
                        onClick = { selectedStake = stake },
                        label = { Text("$stake") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = HotMagenta,
                            selectedLabelColor = Color.White,
                            containerColor = ElevatedSurface,
                            labelColor = TextSecondary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("lucky77_stake_$stake")
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            NeonGradientButton(
                text = if (isBusy) "Spinning 77..." else "SPIN LUCKY 77 ($selectedStake Coins)",
                enabled = gamesConfig.lucky77Enabled && !isBusy && coins >= selectedStake,
                onClick = { onSpin(selectedStake) },
                modifier = Modifier.fillMaxWidth(),
                testTag = "lucky77_spin_button"
            )
        }
    }
}

@Composable
private fun GamesLeaderboardTab(
    myUserId: String,
    leaderboard: List<GameProfile>
) {
    var mode by remember { mutableIntStateOf(0) }
    val sorted = remember(leaderboard, mode) {
        if (mode == 0) leaderboard.sortedByDescending { it.giridihPoints }
        else leaderboard.sortedByDescending { it.lucky77Coins }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                FilterChip(
                    selected = mode == 0,
                    onClick = { mode = 0 },
                    label = { Text("Giridih Leaders") },
                    modifier = Modifier.weight(1f).height(48.dp)
                )
                FilterChip(
                    selected = mode == 1,
                    onClick = { mode = 1 },
                    label = { Text("Lucky 77 Kings") },
                    modifier = Modifier.weight(1f).height(48.dp)
                )
            }
        }
        if (sorted.isEmpty()) {
            item {
                Text(
                    text = "Play a round of Giridih or Lucky 77 to claim #1 on the leaderboard!",
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(24.dp)
                )
            }
        } else {
            itemsIndexed(sorted.take(30), key = { _, p -> p.userId }) { index, player ->
                val isMe = player.userId == myUserId
                val score = if (mode == 0) "${player.giridihPoints} pts" else "${player.lucky77Coins} coins"
                val wins = if (mode == 0) "${player.giridihWins}/${player.giridihPlayed} wins" else "${player.lucky77Wins}/${player.lucky77Played} wins"
                Card(
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, if (isMe) NeonCyan else GlassStroke),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(
                                    when (index) {
                                        0 -> GoldSpark.copy(alpha = 0.25f)
                                        1 -> NeonCyan.copy(alpha = 0.2f)
                                        else -> ElevatedSurface
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "#${index + 1}",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (index == 0) GoldSpark else Color.White
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        NeonAvatar(player.username, player.avatarKey, size = 42.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isMe) "${player.username} (You)" else player.username,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(wins, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (index == 0) {
                                Icon(Icons.Default.EmojiEvents, contentDescription = "Top rank", tint = GoldSpark, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                            Text(score, style = MaterialTheme.typography.titleMedium, color = GoldSpark, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GamesHistoryTab(history: List<GameRound>) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (history.isEmpty()) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Default.History, contentDescription = null, tint = TextMuted, modifier = Modifier.size(44.dp))
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("No game rounds yet", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    Text("All your Giridih and Lucky 77 results appear here with fair seeds.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary, textAlign = TextAlign.Center)
                }
            }
        } else {
            items(history, key = { it.id }) { round ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, GlassStroke),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    color = if (round.gameType == "giridih") NeonPurple.copy(alpha = 0.25f) else GoldSpark.copy(alpha = 0.22f),
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = if (round.gameType == "giridih") "GIRIDIH" else "LUCKY 77",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (round.gameType == "giridih") NeonCyan else GoldSpark,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Seed ${round.fairSeed}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            }
                            Text(
                                text = "${round.pickLabel} -> ${round.resultLabel}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Stake ${round.stake} · Payout ${round.payout}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        val deltaStr = if (round.netDelta >= 0) "+${round.netDelta}" else "${round.netDelta}"
                        Text(
                            text = deltaStr,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (round.won) LiveEmerald else DangerCrimson
                        )
                    }
                }
            }
        }
    }
}
