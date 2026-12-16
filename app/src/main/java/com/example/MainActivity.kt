package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.auth.authStateFlow
import com.example.data.auth.signOutUser
import com.example.data.model.PublicProfile
import com.example.data.model.UiState
import com.example.data.repository.GameAndCallRepository
import com.example.data.repository.VoicePartyRepository
import com.example.ui.components.ReportDialog
import com.example.ui.components.UserProfileActionSheet
import com.example.ui.screens.AccountRestrictedScreen
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CreateRoomScreen
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.GamesHubScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.IncomingVoiceCallOverlay
import com.example.ui.screens.MessagesScreen
import com.example.ui.screens.ProfileOnboardingScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.VoiceCallScreen
import com.example.ui.screens.VoiceRoomScreen
import com.example.ui.theme.DangerCrimson
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.PurpleBlueGradientBrush
import com.example.ui.theme.TextMuted
import com.example.ui.theme.VoidBackground
import com.example.ui.theme.VoicePartyTheme
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.VoiceCallViewModel
import com.example.ui.viewmodel.VoiceRoomViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

const val ROUTE_HOME = "home"
const val ROUTE_DISCOVER = "discover"
const val ROUTE_CREATE = "create"
const val ROUTE_MESSAGES = "messages"
const val ROUTE_PROFILE = "profile"
const val ROUTE_ADMIN = "admin"
const val ROUTE_ROOM = "room/{roomId}"
const val ROUTE_GAMES = "games/{initialTab}"
const val ROUTE_CALL = "call/{callId}"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            VoicePartyTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent() {
    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            AuthenticatedVoicePartyApp(
                currentUserId = user.uid,
                defaultDisplayName = user.displayName ?: ""
            )
        }
    }
}

private data class BottomNavItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val isCreate: Boolean = false
)

@Composable
fun AuthenticatedVoicePartyApp(
    currentUserId: String,
    defaultDisplayName: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val mainViewModel: MainViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                MainViewModel(VoicePartyRepository(db), GameAndCallRepository(db), currentUserId)
            }
        }
    )

    val myProfileState by mainViewModel.myProfileState.collectAsStateWithLifecycle()
    val myPrivateAccountState by mainViewModel.myPrivateAccountState.collectAsStateWithLifecycle()
    val isAdmin by mainViewModel.isAdmin.collectAsStateWithLifecycle()
    val filteredRoomsState by mainViewModel.filteredRoomsState.collectAsStateWithLifecycle()
    val activeProfilesState by mainViewModel.activeProfilesState.collectAsStateWithLifecycle()
    val searchQuery by mainViewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by mainViewModel.selectedCategory.collectAsStateWithLifecycle()
    val following by mainViewModel.followingState.collectAsStateWithLifecycle()
    val followers by mainViewModel.followersState.collectAsStateWithLifecycle()
    val blockedUsers by mainViewModel.blockedUsersState.collectAsStateWithLifecycle()
    val receivedGifts by mainViewModel.receivedGiftsState.collectAsStateWithLifecycle()
    val conversationsState by mainViewModel.conversationsState.collectAsStateWithLifecycle()

    val adminProfiles by mainViewModel.adminProfilesState.collectAsStateWithLifecycle()
    val adminRooms by mainViewModel.adminRoomsState.collectAsStateWithLifecycle()
    val adminReports by mainViewModel.adminReportsState.collectAsStateWithLifecycle()
    val adminRoles by mainViewModel.adminRolesState.collectAsStateWithLifecycle()
    val appDistributionConfig by mainViewModel.appDistributionConfig.collectAsStateWithLifecycle()

    val incomingCall by mainViewModel.incomingCallState.collectAsStateWithLifecycle()
    val gamesConfig by mainViewModel.gamesConfigState.collectAsStateWithLifecycle()
    val myGameProfile by mainViewModel.myGameProfileState.collectAsStateWithLifecycle()
    val gameLeaderboard by mainViewModel.gameLeaderboardState.collectAsStateWithLifecycle()
    val myGameHistory by mainViewModel.myGameHistoryState.collectAsStateWithLifecycle()
    val adminGameRounds by mainViewModel.adminGameRoundsState.collectAsStateWithLifecycle()
    val latestGiridihRound by mainViewModel.latestGiridihRound.collectAsStateWithLifecycle()
    val latestLucky77Round by mainViewModel.latestLucky77Round.collectAsStateWithLifecycle()
    val isGameBusy by mainViewModel.isGameBusy.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        mainViewModel.toastEvents.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    when (val pState = myProfileState) {
        is UiState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(VoidBackground),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = NeonCyan)
            }
        }
        is UiState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(VoidBackground)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Button(onClick = {
                    signOutUser(credentialManager, scope)
                }) {
                    Text("Sign Out (${pState.message})")
                }
            }
        }
        is UiState.Success -> {
            val myProfile = pState.data
            if (myProfile == null) {
                ProfileOnboardingScreen(
                    defaultDisplayName = defaultDisplayName,
                    onComplete = { name, gender, bio, avatarKey, avatarUrl, rules ->
                        mainViewModel.completeOnboarding(name, gender, bio, avatarKey, avatarUrl, rules)
                    }
                )
            } else if (myProfile.accountStatus != "active") {
                AccountRestrictedScreen(
                    status = myProfile.accountStatus,
                    onSignOut = {
                        signOutUser(credentialManager, scope, beforeSignOut = { mainViewModel.prepareSignOut() })
                    }
                )
            } else {
                val navController = rememberNavController()
                val backStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = backStackEntry?.destination?.route

                var inspectedUser by remember { mutableStateOf<PublicProfile?>(null) }
                var reportTargetUser by remember { mutableStateOf<PublicProfile?>(null) }
                var selectedChatUser by remember { mutableStateOf<PublicProfile?>(null) }

                val followingIds = remember(following) { following.map { it.targetUserId }.toSet() }
                val blockedIds = remember(blockedUsers) { blockedUsers.map { it.targetUserId }.toSet() }
                val activeProfiles = (activeProfilesState as? UiState.Success)?.data ?: emptyList()

                val navItems = listOf(
                    BottomNavItem(ROUTE_HOME, stringResource(R.string.nav_home), Icons.Filled.Home, Icons.Outlined.Home),
                    BottomNavItem(ROUTE_DISCOVER, stringResource(R.string.nav_discover), Icons.Filled.Explore, Icons.Outlined.Explore),
                    BottomNavItem(ROUTE_CREATE, stringResource(R.string.nav_create), Icons.Filled.AddCircle, Icons.Outlined.AddCircleOutline, isCreate = true),
                    BottomNavItem(ROUTE_MESSAGES, stringResource(R.string.nav_messages), Icons.Filled.ChatBubble, Icons.Outlined.ChatBubbleOutline),
                    BottomNavItem(ROUTE_PROFILE, stringResource(R.string.nav_profile), Icons.Filled.Person, Icons.Outlined.Person)
                )

                val showChrome = currentRoute in setOf(ROUTE_HOME, ROUTE_DISCOVER, ROUTE_CREATE, ROUTE_MESSAGES, ROUTE_PROFILE)

                BoxWithConstraints(modifier = Modifier.fillMaxSize().background(VoidBackground)) {
                    val useRail = maxWidth >= 700.dp

                    Row(modifier = Modifier.fillMaxSize()) {
                        if (useRail && showChrome) {
                            NavigationRail(
                                containerColor = MidnightSurface,
                                contentColor = NeonCyan
                            ) {
                                navItems.forEach { item ->
                                    val selected = currentRoute == item.route
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = {
                                            navController.navigate(item.route) {
                                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = item.label
                                            )
                                        },
                                        label = { Text(item.label) }
                                    )
                                }
                            }
                        }

                        Scaffold(
                            containerColor = VoidBackground,
                            snackbarHost = { SnackbarHost(snackbarHostState) },
                            contentWindowInsets = WindowInsets.navigationBars,
                            bottomBar = {
                                if (!useRail && showChrome) {
                                    NavigationBar(
                                        containerColor = MidnightSurface,
                                        windowInsets = WindowInsets.navigationBars
                                    ) {
                                        navItems.forEach { item ->
                                            val selected = currentRoute == item.route
                                            NavigationBarItem(
                                                selected = selected,
                                                onClick = {
                                                    navController.navigate(item.route) {
                                                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                                        launchSingleTop = true
                                                        restoreState = true
                                                    }
                                                },
                                                icon = {
                                                    if (item.isCreate) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(38.dp)
                                                                .clip(CircleShape)
                                                                .background(PurpleBlueGradientBrush),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Icon(
                                                                imageVector = item.selectedIcon,
                                                                contentDescription = item.label,
                                                                tint = Color.White,
                                                                modifier = Modifier.size(22.dp)
                                                            )
                                                        }
                                                    } else {
                                                        Icon(
                                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                            contentDescription = item.label
                                                        )
                                                    }
                                                },
                                                label = { Text(item.label, maxLines = 1) },
                                                colors = NavigationBarItemDefaults.colors(
                                                    selectedIconColor = NeonCyan,
                                                    selectedTextColor = NeonCyan,
                                                    indicatorColor = NeonPurple.copy(alpha = 0.24f),
                                                    unselectedIconColor = TextMuted,
                                                    unselectedTextColor = TextMuted
                                                ),
                                                modifier = Modifier.testTag("bottom_nav_${item.route}")
                                            )
                                        }
                                    }
                                }
                            }
                        ) { innerPadding ->
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                            ) {
                                NavHost(
                                    navController = navController,
                                    startDestination = ROUTE_HOME
                                ) {
                                    composable(ROUTE_HOME) {
                                        HomeScreen(
                                            myProfile = myProfile,
                                            gameProfile = myGameProfile,
                                            isAdmin = isAdmin,
                                            roomsState = filteredRoomsState,
                                            profilesState = activeProfilesState,
                                            searchQuery = searchQuery,
                                            selectedCategory = selectedCategory,
                                            followingIds = followingIds,
                                            blockedIds = blockedIds,
                                            onSearchChange = mainViewModel::setSearchQuery,
                                            onCategorySelected = mainViewModel::setSelectedCategory,
                                            onRoomClick = { roomId -> navController.navigate("room/$roomId") },
                                            onCreateRoomClick = { navController.navigate(ROUTE_CREATE) },
                                            onUserClick = { user -> inspectedUser = user },
                                            onOpenGames = { tab -> navController.navigate("games/$tab") }
                                        )
                                    }

                                    composable(ROUTE_DISCOVER) {
                                        DiscoverScreen(
                                            myProfile = myProfile,
                                            profilesState = activeProfilesState,
                                            following = following,
                                            followers = followers,
                                            blockedIds = blockedIds,
                                            onUserClick = { user -> inspectedUser = user },
                                            onToggleFollow = mainViewModel::toggleFollow,
                                            onMessageUser = { peer ->
                                                selectedChatUser = peer
                                                navController.navigate(ROUTE_MESSAGES)
                                            },
                                            onVoiceCallUser = { peer ->
                                                mainViewModel.startVoiceCall(peer) { callId ->
                                                    navController.navigate("call/$callId")
                                                }
                                            }
                                        )
                                    }

                                    composable(ROUTE_CREATE) {
                                        CreateRoomScreen(
                                            myProfile = myProfile,
                                            onCreateRoom = { title, topic, category, coverKey, visibility, roomPin, maxSpeakers ->
                                                mainViewModel.createRoom(
                                                    title = title,
                                                    topic = topic,
                                                    category = category,
                                                    coverKey = coverKey,
                                                    visibility = visibility,
                                                    roomPin = roomPin,
                                                    maxSpeakers = maxSpeakers
                                                ) { roomId ->
                                                    navController.navigate("room/$roomId") {
                                                        popUpTo(ROUTE_HOME)
                                                    }
                                                }
                                            }
                                        )
                                    }

                                    composable(ROUTE_MESSAGES) {
                                        MessagesScreen(
                                            myProfile = myProfile,
                                            conversationsState = conversationsState,
                                            activeProfiles = activeProfiles,
                                            blockedIds = blockedIds,
                                            selectedChatUser = selectedChatUser,
                                            observeDirectMessages = mainViewModel::observeDirectMessages,
                                            onSelectChatUser = { selectedChatUser = it },
                                            onSendDirectMessage = { peer, text ->
                                                mainViewModel.sendDirectMessage(peer, text)
                                            },
                                            onVoiceCallUser = { peer ->
                                                mainViewModel.startVoiceCall(peer) { callId ->
                                                    navController.navigate("call/$callId")
                                                }
                                            },
                                            onBlockUser = mainViewModel::blockUser,
                                            onReportUser = { reportTargetUser = it }
                                        )
                                    }

                                    composable(ROUTE_PROFILE) {
                                        val privateAccount = (myPrivateAccountState as? UiState.Success)?.data
                                        ProfileScreen(
                                            myProfile = myProfile,
                                            privateAccount = privateAccount,
                                            gameProfile = myGameProfile,
                                            receivedGifts = receivedGifts,
                                            followers = followers,
                                            following = following,
                                            blockedUsers = blockedUsers,
                                            isAdmin = isAdmin,
                                            distributionConfig = appDistributionConfig,
                                            onShowMessage = mainViewModel::showToast,
                                            onUpdateProfile = { name, bio, gender, key, url ->
                                                mainViewModel.updateProfile(name, bio, gender, key, url)
                                            },
                                            onUpdatePrivacy = mainViewModel::updatePrivacySettings,
                                            onUnblockUser = mainViewModel::unblockUser,
                                            onOpenGames = { tab -> navController.navigate("games/$tab") },
                                            onOpenAdminPanel = { navController.navigate(ROUTE_ADMIN) },
                                            onSignOut = {
                                                signOutUser(
                                                    credentialManager = credentialManager,
                                                    scope = scope,
                                                    beforeSignOut = { mainViewModel.prepareSignOut() }
                                                )
                                            }
                                        )
                                    }

                                    composable(ROUTE_ADMIN) {
                                        AdminPanelScreen(
                                            profiles = adminProfiles,
                                            rooms = adminRooms,
                                            reports = adminReports,
                                            adminRoles = adminRoles,
                                            distributionConfig = appDistributionConfig,
                                            gamesConfig = gamesConfig,
                                            gameLeaderboard = gameLeaderboard,
                                            adminGameRounds = adminGameRounds,
                                            onBack = { navController.popBackStack() },
                                            onSetUserStatus = mainViewModel::adminSetUserStatus,
                                            onToggleModRole = mainViewModel::adminToggleModeratorRole,
                                            onEndRoom = mainViewModel::adminEndRoom,
                                            onCreateOfficialRoom = { navController.navigate(ROUTE_CREATE) },
                                            onResolveReport = mainViewModel::adminResolveReport,
                                            onUpdateDistributionConfig = mainViewModel::adminUpdateDistributionConfig,
                                            onUpdateGamesConfig = mainViewModel::adminUpdateGamesConfig,
                                            onAdjustUserBalance = mainViewModel::adminAdjustUserGameBalance
                                        )
                                    }

                                    composable(
                                        route = ROUTE_GAMES,
                                        arguments = listOf(navArgument("initialTab") { type = NavType.IntType })
                                    ) { entry ->
                                        val initialTab = entry.arguments?.getInt("initialTab") ?: 0
                                        GamesHubScreen(
                                            initialTab = initialTab,
                                            myProfile = myProfile,
                                            gameProfile = myGameProfile,
                                            gamesConfig = gamesConfig,
                                            leaderboard = gameLeaderboard,
                                            history = myGameHistory,
                                            latestGiridihRound = latestGiridihRound,
                                            latestLucky77Round = latestLucky77Round,
                                            isBusy = isGameBusy,
                                            onBack = { navController.popBackStack() },
                                            onEnsureWallet = mainViewModel::ensureGameWalletReady,
                                            onPlayGiridih = mainViewModel::playGiridih,
                                            onClaimGiridihBonus = mainViewModel::claimGiridihDailyBonus,
                                            onPlayLucky77 = mainViewModel::playLucky77,
                                            onClaimLucky77Reward = mainViewModel::claimLucky77DailyReward,
                                            onClaimFreeRefill = mainViewModel::claimFreeRefill
                                        )
                                    }

                                    composable(
                                        route = ROUTE_CALL,
                                        arguments = listOf(navArgument("callId") { type = NavType.StringType })
                                    ) { entry ->
                                        val callId = entry.arguments?.getString("callId").orEmpty()
                                        val callViewModel: VoiceCallViewModel = viewModel(
                                            key = "call_${currentUserId}_$callId",
                                            factory = viewModelFactory {
                                                initializer {
                                                    val app = checkNotNull(this[APPLICATION_KEY])
                                                    val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                                                    VoiceCallViewModel(
                                                        appContext = app.applicationContext,
                                                        repository = GameAndCallRepository(db),
                                                        callId = callId,
                                                        currentUserId = currentUserId
                                                    )
                                                }
                                            }
                                        )
                                        VoiceCallScreen(
                                            viewModel = callViewModel,
                                            currentUserId = currentUserId,
                                            onFinished = { navController.popBackStack() }
                                        )
                                    }

                                    composable(
                                        route = ROUTE_ROOM,
                                        arguments = listOf(navArgument("roomId") { type = NavType.StringType })
                                    ) { entry ->
                                        val roomId = entry.arguments?.getString("roomId").orEmpty()
                                        val roomViewModel: VoiceRoomViewModel = viewModel(
                                            key = "${currentUserId}_$roomId",
                                            factory = viewModelFactory {
                                                initializer {
                                                    val app = checkNotNull(this[APPLICATION_KEY])
                                                    val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                                                    VoiceRoomViewModel(
                                                        appContext = app.applicationContext,
                                                        repository = VoicePartyRepository(db),
                                                        roomId = roomId,
                                                        currentUserId = currentUserId,
                                                        myProfile = myProfile
                                                    )
                                                }
                                            }
                                        )

                                        VoiceRoomScreen(
                                            viewModel = roomViewModel,
                                            myProfile = myProfile,
                                            allActiveProfiles = activeProfiles,
                                            followingIds = followingIds,
                                            blockedIds = blockedIds,
                                            isGlobalAdmin = isAdmin,
                                            onLeave = { navController.popBackStack() },
                                            onInviteFriend = { friend, room ->
                                                mainViewModel.sendDirectMessage(
                                                    friend,
                                                    "Join my Voice Party room \"${room.title}\" (Room ID: ${room.shortRoomId})!"
                                                )
                                            },
                                            onToggleFollow = mainViewModel::toggleFollow,
                                            onBlockUser = mainViewModel::blockUser,
                                            onReport = mainViewModel::submitReport
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                inspectedUser?.let { target ->
                    UserProfileActionSheet(
                        target = target,
                        isSelf = target.userId == myProfile.userId,
                        isFollowing = target.userId in followingIds,
                        onDismiss = { inspectedUser = null },
                        onToggleFollow = {
                            mainViewModel.toggleFollow(target, target.userId in followingIds)
                        },
                        onMessageClick = {
                            inspectedUser = null
                            selectedChatUser = target
                            navController.navigate(ROUTE_MESSAGES)
                        },
                        onVoiceCallClick = {
                            inspectedUser = null
                            mainViewModel.startVoiceCall(target) { callId ->
                                navController.navigate("call/$callId")
                            }
                        },
                        onBlockClick = {
                            mainViewModel.blockUser(target)
                            inspectedUser = null
                        },
                        onReportClick = {
                            inspectedUser = null
                            reportTargetUser = target
                        }
                    )
                }

                reportTargetUser?.let { target ->
                    ReportDialog(
                        targetName = target.username,
                        onDismiss = { reportTargetUser = null },
                        onSubmit = { reason, details ->
                            mainViewModel.submitReport(target.userId, null, target.username, reason, details)
                            reportTargetUser = null
                        }
                    )
                }

                incomingCall?.let { call ->
                    if (currentRoute != ROUTE_CALL) {
                        IncomingVoiceCallOverlay(
                            call = call,
                            onAnswer = {
                                mainViewModel.answerIncomingCall(call.id) { callId ->
                                    navController.navigate("call/$callId")
                                }
                            },
                            onDecline = {
                                mainViewModel.declineIncomingCall(call.id)
                            }
                        )
                    }
                }
            }
        }
    }
}
