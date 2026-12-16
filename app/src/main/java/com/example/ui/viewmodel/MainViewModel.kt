package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AdminRole
import com.example.data.model.AppDistributionConfig
import com.example.data.model.Conversation
import com.example.data.model.DirectMessage
import com.example.data.model.FollowEdge
import com.example.data.model.GameProfile
import com.example.data.model.GameRound
import com.example.data.model.GamesConfig
import com.example.data.model.GiftRecord
import com.example.data.model.PrivateUserAccount
import com.example.data.model.PublicProfile
import com.example.data.model.RoomCategory
import com.example.data.model.SafetyReport
import com.example.data.model.UiState
import com.example.data.model.VoiceCallSession
import com.example.data.model.VoiceRoom
import com.example.data.repository.GameAndCallRepository
import com.example.data.repository.VoicePartyRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val repository: VoicePartyRepository,
    private val gameAndCallRepo: GameAndCallRepository,
    val currentUserId: String
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow(RoomCategory.ALL)
    val selectedCategory: StateFlow<RoomCategory> = _selectedCategory.asStateFlow()

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastEvents = _toastEvents.asSharedFlow()

    val myProfileState: StateFlow<UiState<PublicProfile?>> =
        repository.observeMyPublicProfile(currentUserId)
            .toUiStateFlow("observeMyPublicProfile")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val myPrivateAccountState: StateFlow<UiState<PrivateUserAccount?>> =
        repository.observeMyPrivateAccount(currentUserId)
            .toUiStateFlow("observeMyPrivateAccount")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val isAdmin: StateFlow<Boolean> =
        repository.observeMyAdminRole(currentUserId)
            .map { role -> role != null || repository.isBootstrappedAdminEmail() }
            .catch { error ->
                if (error is CancellationException && extractFirestoreError(error) == null) throw error
                emit(repository.isBootstrappedAdminEmail())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), repository.isBootstrappedAdminEmail())

    val liveRoomsState: StateFlow<UiState<List<VoiceRoom>>> =
        repository.observeLiveRooms()
            .toUiStateFlow("observeLiveRooms")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val filteredRoomsState: StateFlow<UiState<List<VoiceRoom>>> =
        combine(liveRoomsState, searchQuery, selectedCategory) { state, query, category ->
            when (state) {
                is UiState.Loading -> UiState.Loading
                is UiState.Error -> state
                is UiState.Success -> {
                    val q = query.trim().lowercase()
                    val filtered = state.data.filter { room ->
                        val catMatch = category == RoomCategory.ALL || room.category.equals(category.label, ignoreCase = true)
                        val queryMatch = q.isEmpty() ||
                            room.title.lowercase().contains(q) ||
                            room.shortRoomId.lowercase().contains(q) ||
                            room.ownerName.lowercase().contains(q) ||
                            room.topic.lowercase().contains(q)
                        catMatch && queryMatch
                    }
                    UiState.Success(filtered)
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val activeProfilesState: StateFlow<UiState<List<PublicProfile>>> =
        repository.observeActiveProfiles()
            .toUiStateFlow("observeActiveProfiles")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val followingState: StateFlow<List<FollowEdge>> =
        repository.observeFollowing(currentUserId)
            .safeListFlow()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val followersState: StateFlow<List<FollowEdge>> =
        repository.observeFollowers(currentUserId)
            .safeListFlow()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val blockedUsersState: StateFlow<List<FollowEdge>> =
        repository.observeBlockedUsers(currentUserId)
            .safeListFlow()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val receivedGiftsState: StateFlow<List<GiftRecord>> =
        repository.observeReceivedGifts(currentUserId)
            .safeListFlow()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val conversationsState: StateFlow<UiState<List<Conversation>>> =
        repository.observeConversations(currentUserId)
            .toUiStateFlow("observeConversations")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val myReportsState: StateFlow<List<SafetyReport>> =
        repository.observeMyReports(currentUserId)
            .safeListFlow()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val appDistributionConfig: StateFlow<AppDistributionConfig?> =
        repository.observeAppDistributionConfig()
            .catch { error ->
                val firestoreError = extractFirestoreError(error)
                if (firestoreError == null && error is CancellationException) throw error
                emit(null)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    // Admin-gated streams (only attach listeners when isAdmin == true)
    val adminProfilesState: StateFlow<List<PublicProfile>> =
        isAdmin.flatMapLatest { admin ->
            if (admin) repository.observeAllProfilesForAdmin().safeListFlow()
            else flowOf(emptyList())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val adminRoomsState: StateFlow<List<VoiceRoom>> =
        isAdmin.flatMapLatest { admin ->
            if (admin) repository.observeAllRoomsForAdmin().safeListFlow()
            else flowOf(emptyList())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val adminReportsState: StateFlow<List<SafetyReport>> =
        isAdmin.flatMapLatest { admin ->
            if (admin) repository.observeAllReportsForAdmin().safeListFlow()
            else flowOf(emptyList())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val adminRolesState: StateFlow<List<AdminRole>> =
        isAdmin.flatMapLatest { admin ->
            if (admin) repository.observeAdminRoles().safeListFlow()
            else flowOf(emptyList())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // 1-to-1 Voice Calling
    val incomingCallState: StateFlow<VoiceCallSession?> =
        gameAndCallRepo.observeIncomingRingingCalls(currentUserId)
            .safeListFlow()
            .map { it.firstOrNull() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    // Giridih & Lucky 77 Games
    val gamesConfigState: StateFlow<GamesConfig> =
        gameAndCallRepo.observeGamesConfig()
            .catch { error ->
                val firestoreError = extractFirestoreError(error)
                if (firestoreError == null && error is CancellationException) throw error
                emit(GamesConfig())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), GamesConfig())

    val myGameProfileState: StateFlow<GameProfile?> =
        gameAndCallRepo.observeMyGameProfile(currentUserId)
            .catch { error ->
                val firestoreError = extractFirestoreError(error)
                if (firestoreError == null && error is CancellationException) throw error
                emit(null)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val gameLeaderboardState: StateFlow<List<GameProfile>> =
        gameAndCallRepo.observeGameLeaderboard()
            .safeListFlow()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val myGameHistoryState: StateFlow<List<GameRound>> =
        gameAndCallRepo.observeMyGameHistory(currentUserId)
            .safeListFlow()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val adminGameRoundsState: StateFlow<List<GameRound>> =
        isAdmin.flatMapLatest { admin ->
            if (admin) gameAndCallRepo.observeAllGameRoundsForAdmin().safeListFlow()
            else flowOf(emptyList())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _latestGiridihRound = MutableStateFlow<GameRound?>(null)
    val latestGiridihRound: StateFlow<GameRound?> = _latestGiridihRound.asStateFlow()

    private val _latestLucky77Round = MutableStateFlow<GameRound?>(null)
    val latestLucky77Round: StateFlow<GameRound?> = _latestLucky77Round.asStateFlow()

    private val _isGameBusy = MutableStateFlow(false)
    val isGameBusy: StateFlow<Boolean> = _isGameBusy.asStateFlow()

    init {
        viewModelScope.launch {
            repository.updateOnlineStatus(true)
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSelectedCategory(category: RoomCategory) {
        _selectedCategory.value = category
    }

    fun completeOnboarding(
        username: String,
        gender: String,
        bio: String,
        avatarKey: String,
        avatarUrl: String?,
        rulesAccepted: Boolean,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.ensureOrCreateProfile(
                usernameInput = username,
                gender = gender,
                bio = bio,
                avatarKey = avatarKey,
                avatarUrl = avatarUrl,
                communityRulesAccepted = rulesAccepted
            )
            res.onSuccess {
                _toastEvents.tryEmit("Welcome to Voice Party!")
                onDone()
            }.onFailure { err ->
                _toastEvents.tryEmit(err.localizedMessage ?: "Failed to create profile")
            }
        }
    }

    fun updateProfile(
        username: String,
        bio: String,
        gender: String,
        avatarKey: String,
        avatarUrl: String?,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.updateProfile(username, bio, gender, avatarKey, avatarUrl)
                .onSuccess {
                    _toastEvents.tryEmit("Profile updated")
                    onSuccess()
                }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Update failed") }
        }
    }

    fun updatePrivacySettings(allowDms: Boolean, showOnline: Boolean) {
        viewModelScope.launch {
            repository.updatePrivacySettings(allowDms, showOnline)
                .onSuccess { _toastEvents.tryEmit("Privacy settings saved") }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Failed to update settings") }
        }
    }

    fun createRoom(
        title: String,
        topic: String,
        category: String,
        coverKey: String,
        visibility: String = "public",
        roomPin: String = "",
        maxSpeakers: Long = 8L,
        onRoomCreated: (String) -> Unit
    ) {
        val profile = (myProfileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repository.createRoom(
                title = title,
                topic = topic,
                category = category,
                coverKey = coverKey,
                hostProfile = profile,
                visibility = visibility,
                roomPin = roomPin,
                maxSpeakers = maxSpeakers
            )
                .onSuccess { roomId ->
                    _toastEvents.tryEmit("Room is live!")
                    onRoomCreated(roomId)
                }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Unable to create room") }
        }
    }

    fun toggleFollow(target: PublicProfile, isCurrentlyFollowing: Boolean) {
        val myProfile = (myProfileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repository.toggleFollow(myProfile, target, isCurrentlyFollowing)
                .onSuccess {
                    _toastEvents.tryEmit(if (isCurrentlyFollowing) "Unfollowed ${target.username}" else "Following ${target.username}")
                }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Action failed") }
        }
    }

    fun blockUser(target: PublicProfile) {
        viewModelScope.launch {
            repository.blockUser(target)
                .onSuccess { _toastEvents.tryEmit("Blocked ${target.username}") }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Block failed") }
        }
    }

    fun unblockUser(targetUserId: String) {
        viewModelScope.launch {
            repository.unblockUser(targetUserId)
                .onSuccess { _toastEvents.tryEmit("User unblocked") }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Unblock failed") }
        }
    }

    fun observeDirectMessages(conversationId: String): Flow<List<DirectMessage>> =
        repository.observeDirectMessages(conversationId, currentUserId).safeListFlow()

    fun sendDirectMessage(otherUser: PublicProfile, text: String, onSent: (String) -> Unit = {}) {
        val myProfile = (myProfileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repository.sendDirectMessage(myProfile, otherUser, text)
                .onSuccess { convId -> onSent(convId) }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Failed to send message") }
        }
    }

    fun submitReport(
        targetUserId: String?,
        targetRoomId: String?,
        targetName: String,
        reason: String,
        details: String
    ) {
        val myProfile = (myProfileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repository.submitReport(myProfile, targetUserId, targetRoomId, targetName, reason, details)
                .onSuccess { _toastEvents.tryEmit("Report submitted for safety review") }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Failed to submit report") }
        }
    }

    // Admin actions
    fun adminSetUserStatus(targetUserId: String, status: String) {
        viewModelScope.launch {
            repository.adminSetUserAccountStatus(targetUserId, status)
                .onSuccess { _toastEvents.tryEmit("Account status set to $status") }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Admin action failed") }
        }
    }

    fun adminToggleModeratorRole(targetUserId: String, grant: Boolean) {
        viewModelScope.launch {
            repository.adminGrantOrRevokeRole(targetUserId, grant)
                .onSuccess { _toastEvents.tryEmit(if (grant) "Moderator role granted" else "Moderator role revoked") }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Admin action failed") }
        }
    }

    fun adminEndRoom(roomId: String) {
        viewModelScope.launch {
            repository.endRoom(roomId)
                .onSuccess { _toastEvents.tryEmit("Room closed") }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Failed to close room") }
        }
    }

    fun adminResolveReport(reportId: String, status: String, note: String?) {
        viewModelScope.launch {
            repository.adminUpdateReportStatus(reportId, status, note)
                .onSuccess { _toastEvents.tryEmit("Report marked $status") }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Update failed") }
        }
    }

    fun adminUpdateDistributionConfig(apkDownloadUrl: String, versionName: String, releaseNotes: String) {
        viewModelScope.launch {
            repository.adminUpdateAppDistributionConfig(apkDownloadUrl, versionName, releaseNotes)
                .onSuccess { _toastEvents.tryEmit("App APK download settings saved") }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Failed to save APK settings") }
        }
    }

    // 1-to-1 Voice Calling
    fun startVoiceCall(callee: PublicProfile, onCallStarted: (String) -> Unit) {
        val caller = (myProfileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            gameAndCallRepo.startVoiceCall(caller, callee)
                .onSuccess { callId -> onCallStarted(callId) }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Unable to place call") }
        }
    }

    fun answerIncomingCall(callId: String, onAnswered: (String) -> Unit) {
        viewModelScope.launch {
            gameAndCallRepo.updateVoiceCallStatus(callId, "active")
                .onSuccess { onAnswered(callId) }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Failed to answer call") }
        }
    }

    fun declineIncomingCall(callId: String) {
        viewModelScope.launch {
            gameAndCallRepo.updateVoiceCallStatus(callId, "declined")
        }
    }

    // Giridih & Lucky 77 Actions
    fun ensureGameWalletReady() {
        val profile = (myProfileState.value as? UiState.Success)?.data ?: return
        if (myGameProfileState.value != null) return
        viewModelScope.launch {
            gameAndCallRepo.ensureGameProfile(profile)
        }
    }

    fun claimGiridihDailyBonus() {
        val profile = (myProfileState.value as? UiState.Success)?.data ?: return
        val bonus = gamesConfigState.value.giridihDailyBonus
        viewModelScope.launch {
            gameAndCallRepo.claimGiridihDailyBonus(profile, bonus)
                .onSuccess { amount -> _toastEvents.tryEmit("+$amount Giridih daily points claimed!") }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Daily bonus unavailable") }
        }
    }

    fun claimLucky77DailyReward() {
        val profile = (myProfileState.value as? UiState.Success)?.data ?: return
        val reward = gamesConfigState.value.lucky77DailyReward
        viewModelScope.launch {
            gameAndCallRepo.claimLucky77DailyReward(profile, reward)
                .onSuccess { amount -> _toastEvents.tryEmit("+$amount free Lucky 77 coins claimed!") }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Daily reward unavailable") }
        }
    }

    fun claimFreeRefill(gameType: String) {
        val profile = (myProfileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            gameAndCallRepo.claimFreeRefill(profile, gameType)
                .onSuccess { amount ->
                    val label = if (gameType == "giridih") "points" else "free coins"
                    _toastEvents.tryEmit("+$amount $label added!")
                }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Refill unavailable") }
        }
    }

    fun playGiridih(pickedIndex: Int, stake: Long) {
        val profile = (myProfileState.value as? UiState.Success)?.data ?: return
        if (!gamesConfigState.value.giridihEnabled) {
            _toastEvents.tryEmit("Giridih Game is currently paused by Admin")
            return
        }
        if (_isGameBusy.value) return
        _isGameBusy.value = true
        viewModelScope.launch {
            gameAndCallRepo.playGiridihRound(profile, pickedIndex, stake)
                .onSuccess { round -> _latestGiridihRound.value = round }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Round failed") }
            _isGameBusy.value = false
        }
    }

    fun playLucky77(stake: Long) {
        val profile = (myProfileState.value as? UiState.Success)?.data ?: return
        if (!gamesConfigState.value.lucky77Enabled) {
            _toastEvents.tryEmit("Lucky 77 Game is currently paused by Admin")
            return
        }
        if (_isGameBusy.value) return
        _isGameBusy.value = true
        viewModelScope.launch {
            gameAndCallRepo.playLucky77Round(profile, stake)
                .onSuccess { round -> _latestLucky77Round.value = round }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Spin failed") }
            _isGameBusy.value = false
        }
    }

    fun adminUpdateGamesConfig(
        giridihEnabled: Boolean,
        lucky77Enabled: Boolean,
        giridihDailyBonus: Long,
        lucky77DailyReward: Long
    ) {
        viewModelScope.launch {
            gameAndCallRepo.adminUpdateGamesConfig(
                giridihEnabled, lucky77Enabled, giridihDailyBonus, lucky77DailyReward
            )
                .onSuccess { _toastEvents.tryEmit("Game settings updated") }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Failed to update game settings") }
        }
    }

    fun adminAdjustUserGameBalance(target: PublicProfile, giridihDelta: Long, lucky77Delta: Long) {
        viewModelScope.launch {
            gameAndCallRepo.adminAdjustUserGameBalance(target, giridihDelta, lucky77Delta)
                .onSuccess { _toastEvents.tryEmit("Updated virtual coins & points for ${target.username}") }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Balance update failed") }
        }
    }

    fun showToast(message: String) {
        _toastEvents.tryEmit(message)
    }

    suspend fun prepareSignOut() {
        repository.updateOnlineStatus(false)
    }

    private fun <T> Flow<T>.toUiStateFlow(opName: String): Flow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = extractFirestoreError(error)
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Error in $opName", root)
                emit(UiState.Error(root.localizedMessage ?: "Unable to load data"))
            }

    private fun <T> Flow<List<T>>.safeListFlow(): Flow<List<T>> =
        catch { error ->
            val firestoreError = extractFirestoreError(error)
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Stream warning", firestoreError ?: error)
            emit(emptyList())
        }

    private fun extractFirestoreError(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    private companion object {
        const val TAG = "MainViewModel"
    }
}
