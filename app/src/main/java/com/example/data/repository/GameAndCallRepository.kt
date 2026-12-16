package com.example.data.repository

import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.example.data.model.GameProfile
import com.example.data.model.GameRound
import com.example.data.model.GamesConfig
import com.example.data.model.GiridihSymbolCatalog
import com.example.data.model.PublicProfile
import com.example.data.model.VoiceCallSession
import com.example.data.model.WebRtcSignal
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom

class GameAndCallRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private val secureRandom = SecureRandom()

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Authentication required")

    // --- 1-TO-1 VOICE CALLING ---

    fun observeIncomingRingingCalls(uid: String): Flow<List<VoiceCallSession>> =
        db.collection("voiceCalls")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(VoiceCallSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .filter { it.status == "ringing" && it.calleeId == uid }
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                handleStreamError(error, OperationType.LIST, "voiceCalls", uid)
            }

    fun observeVoiceCall(callId: String): Flow<VoiceCallSession?> =
        db.collection("voiceCalls").document(callId)
            .snapshots()
            .map { snap ->
                if (!snap.exists()) null
                else snap.toObject(VoiceCallSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                handleStreamError(error, OperationType.GET, "voiceCalls/$callId", auth.currentUser?.uid ?: "")
            }

    fun observeCallSignals(callId: String, uid: String): Flow<List<WebRtcSignal>> =
        db.collection("voiceCalls").document(callId).collection("signals")
            .whereEqualTo("toUid", uid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(WebRtcSignal::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                handleStreamError(error, OperationType.LIST, "voiceCalls/$callId/signals", uid)
            }

    suspend fun startVoiceCall(caller: PublicProfile, callee: PublicProfile): Result<String> {
        val uid = requireUserId()
        if (callee.userId == uid) return Result.failure(IllegalArgumentException("Cannot call yourself"))
        return try {
            val callRef = db.collection("voiceCalls").document()
            callRef.set(
                mapOf(
                    "callerId" to uid,
                    "callerName" to caller.username.take(30),
                    "callerAvatarKey" to caller.avatarKey.take(100),
                    "calleeId" to callee.userId,
                    "calleeName" to callee.username.take(30),
                    "calleeAvatarKey" to callee.avatarKey.take(100),
                    "memberUids" to listOf(uid, callee.userId),
                    "status" to "ringing",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(callRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "voiceCalls")
            Result.failure(e)
        }
    }

    suspend fun updateVoiceCallStatus(callId: String, status: String): Result<Unit> {
        requireUserId()
        return try {
            db.collection("voiceCalls").document(callId)
                .update(mapOf("status" to status, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "voiceCalls/$callId")
            Result.failure(e)
        }
    }

    suspend fun sendCallWebRtcSignal(
        callId: String,
        toUid: String,
        type: String,
        sdp: String?,
        candidate: String?,
        sdpMid: String?,
        sdpMLineIndex: Long?
    ) {
        val uid = auth.currentUser?.uid ?: return
        try {
            val payload = mutableMapOf<String, Any>(
                "roomId" to callId,
                "fromUid" to uid,
                "toUid" to toUid,
                "type" to type,
                "createdAt" to FieldValue.serverTimestamp()
            )
            sdp?.let { payload["sdp"] = it.take(25000) }
            candidate?.let { payload["candidate"] = it.take(2000) }
            sdpMid?.let { payload["sdpMid"] = it.take(100) }
            sdpMLineIndex?.let { payload["sdpMLineIndex"] = it }
            db.collection("voiceCalls").document(callId).collection("signals").document().set(payload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "voiceCalls/$callId/signals")
        }
    }

    suspend fun consumeCallWebRtcSignal(callId: String, signalId: String) {
        try {
            db.collection("voiceCalls").document(callId).collection("signals").document(signalId).delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    // --- GIRIDIH & LUCKY 77 GAMES ---

    fun observeGamesConfig(): Flow<GamesConfig> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("appConfig").document("games")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) snap.toObject(GamesConfig::class.java) ?: GamesConfig()
                    else GamesConfig()
                }
                .catch { error ->
                    handleStreamError(error, OperationType.GET, "appConfig/games", uid)
                }
        )
    }

    fun observeMyGameProfile(uid: String): Flow<GameProfile?> =
        db.collection("gameProfiles").document(uid)
            .snapshots()
            .map { snap ->
                if (!snap.exists()) null
                else snap.toObject(GameProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                handleStreamError(error, OperationType.GET, "gameProfiles/$uid", uid)
            }

    fun observeGameLeaderboard(): Flow<List<GameProfile>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("gameProfiles")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(GameProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    handleStreamError(error, OperationType.LIST, "gameProfiles", uid)
                }
        )
    }

    fun observeMyGameHistory(uid: String): Flow<List<GameRound>> =
        db.collection("gameRounds")
            .whereEqualTo("userId", uid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(GameRound::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    .take(40)
            }
            .catch { error ->
                handleStreamError(error, OperationType.LIST, "gameRounds", uid)
            }

    fun observeAllGameRoundsForAdmin(): Flow<List<GameRound>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("gameRounds")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(GameRound::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                        .take(80)
                }
                .catch { error ->
                    handleStreamError(error, OperationType.LIST, "gameRounds", uid)
                }
        )
    }

    suspend fun ensureGameProfile(profile: PublicProfile): Result<GameProfile> {
        val uid = requireUserId()
        return try {
            val ref = db.collection("gameProfiles").document(uid)
            val snap = ref.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(GameProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: GameProfile(userId = uid, username = profile.username, avatarKey = profile.avatarKey)
                Result.success(existing)
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "username" to profile.username.take(30),
                        "avatarKey" to profile.avatarKey.take(100),
                        "giridihPoints" to 200L,
                        "giridihPlayed" to 0L,
                        "giridihWins" to 0L,
                        "lucky77Coins" to 500L,
                        "lucky77Played" to 0L,
                        "lucky77Wins" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                val created = ref.get().await()
                    .toObject(GameProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: GameProfile(userId = uid, username = profile.username, avatarKey = profile.avatarKey)
                Result.success(created)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "gameProfiles/$uid")
            Result.failure(e)
        }
    }

    suspend fun claimGiridihDailyBonus(profile: PublicProfile, bonusAmount: Long): Result<Long> {
        val uid = requireUserId()
        val safeBonus = bonusAmount.coerceIn(50L, 2000L)
        return try {
            val current = ensureGameProfile(profile).getOrThrow()
            val lastMs = current.lastGiridihDailyAt?.toDate()?.time ?: 0L
            val nowMs = System.currentTimeMillis()
            if (lastMs > 0L && nowMs - lastMs < DAILY_COOLDOWN_MS) {
                val hoursLeft = ((DAILY_COOLDOWN_MS - (nowMs - lastMs)) / 3_600_000L).coerceAtLeast(1L)
                return Result.failure(IllegalStateException("Daily bonus ready in ~${hoursLeft}h"))
            }
            db.collection("gameProfiles").document(uid).update(
                mapOf(
                    "username" to profile.username.take(30),
                    "avatarKey" to profile.avatarKey.take(100),
                    "giridihPoints" to current.giridihPoints + safeBonus,
                    "lastGiridihDailyAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(safeBonus)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "gameProfiles/$uid")
            Result.failure(e)
        }
    }

    suspend fun claimLucky77DailyReward(profile: PublicProfile, rewardAmount: Long): Result<Long> {
        val uid = requireUserId()
        val safeReward = rewardAmount.coerceIn(50L, 5000L)
        return try {
            val current = ensureGameProfile(profile).getOrThrow()
            val lastMs = current.lastLucky77DailyAt?.toDate()?.time ?: 0L
            val nowMs = System.currentTimeMillis()
            if (lastMs > 0L && nowMs - lastMs < DAILY_COOLDOWN_MS) {
                val hoursLeft = ((DAILY_COOLDOWN_MS - (nowMs - lastMs)) / 3_600_000L).coerceAtLeast(1L)
                return Result.failure(IllegalStateException("Daily reward ready in ~${hoursLeft}h"))
            }
            db.collection("gameProfiles").document(uid).update(
                mapOf(
                    "username" to profile.username.take(30),
                    "avatarKey" to profile.avatarKey.take(100),
                    "lucky77Coins" to current.lucky77Coins + safeReward,
                    "lastLucky77DailyAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(safeReward)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "gameProfiles/$uid")
            Result.failure(e)
        }
    }

    suspend fun claimFreeRefill(profile: PublicProfile, gameType: String): Result<Long> {
        val uid = requireUserId()
        return try {
            val current = ensureGameProfile(profile).getOrThrow()
            val ref = db.collection("gameProfiles").document(uid)
            if (gameType == "giridih") {
                if (current.giridihPoints >= 50L) {
                    return Result.failure(IllegalStateException("Free refill available when below 50 points"))
                }
                ref.update(
                    mapOf(
                        "giridihPoints" to current.giridihPoints + 100L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(100L)
            } else {
                if (current.lucky77Coins >= 50L) {
                    return Result.failure(IllegalStateException("Free refill available when below 50 coins"))
                }
                ref.update(
                    mapOf(
                        "lucky77Coins" to current.lucky77Coins + 200L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(200L)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "gameProfiles/$uid")
            Result.failure(e)
        }
    }

    suspend fun playGiridihRound(
        profile: PublicProfile,
        pickedIndex: Int,
        stake: Long
    ): Result<GameRound> {
        val uid = requireUserId()
        val safeStake = stake.coerceIn(10L, 100L)
        val safePick = pickedIndex.coerceIn(0, 5)
        return try {
            val current = ensureGameProfile(profile).getOrThrow()
            if (current.giridihPoints < safeStake) {
                return Result.failure(IllegalStateException("Not enough Giridih points. Claim daily bonus or free refill!"))
            }
            val winningIndex = secureRandom.nextInt(6)
            val bonusIndex = (winningIndex + 1 + secureRandom.nextInt(5)) % 6
            val pickSymbol = GiridihSymbolCatalog.symbols[safePick]
            val winSymbol = GiridihSymbolCatalog.symbols[winningIndex]
            val bonusSymbol = GiridihSymbolCatalog.symbols[bonusIndex]

            val payout = when (safePick) {
                winningIndex -> safeStake * 5L
                bonusIndex -> safeStake * 2L
                else -> 0L
            }
            val won = payout > 0L
            val netDelta = payout - safeStake
            val nextPoints = (current.giridihPoints - safeStake + payout).coerceAtLeast(0L)
            val randomHex = Integer.toHexString(secureRandom.nextInt(0x10000)).uppercase().padStart(4, '0')
            val fairSeed = "GD-$randomHex-${winningIndex + 1}/${bonusIndex + 1}"
            val roundRef = db.collection("gameRounds").document()

            val batch = db.batch()
            batch.update(
                db.collection("gameProfiles").document(uid),
                mapOf(
                    "username" to profile.username.take(30),
                    "avatarKey" to profile.avatarKey.take(100),
                    "giridihPoints" to nextPoints,
                    "giridihPlayed" to current.giridihPlayed + 1L,
                    "giridihWins" to current.giridihWins + if (won) 1L else 0L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                roundRef,
                mapOf(
                    "userId" to uid,
                    "username" to profile.username.take(30),
                    "gameType" to "giridih",
                    "stake" to safeStake,
                    "pickLabel" to "${pickSymbol.emoji} ${pickSymbol.name}",
                    "resultLabel" to "${winSymbol.emoji} ${winSymbol.name} (Bonus ${bonusSymbol.emoji})",
                    "payout" to payout,
                    "netDelta" to netDelta,
                    "won" to won,
                    "fairSeed" to fairSeed,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            Result.success(
                GameRound(
                    id = roundRef.id,
                    userId = uid,
                    username = profile.username,
                    gameType = "giridih",
                    stake = safeStake,
                    pickLabel = "${pickSymbol.emoji} ${pickSymbol.name}",
                    resultLabel = "${winSymbol.emoji} ${winSymbol.name} (Bonus ${bonusSymbol.emoji})",
                    payout = payout,
                    netDelta = netDelta,
                    won = won,
                    fairSeed = fairSeed,
                    createdAt = Timestamp.now()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "gameRounds")
            Result.failure(e)
        }
    }

    suspend fun playLucky77Round(
        profile: PublicProfile,
        stake: Long
    ): Result<GameRound> {
        val uid = requireUserId()
        val safeStake = stake.coerceIn(10L, 100L)
        return try {
            val current = ensureGameProfile(profile).getOrThrow()
            if (current.lucky77Coins < safeStake) {
                return Result.failure(IllegalStateException("Not enough free coins. Claim daily reward or free refill!"))
            }
            val reelSymbols = LUCKY77_REELS
            val r1 = reelSymbols[secureRandom.nextInt(reelSymbols.size)]
            val r2 = reelSymbols[secureRandom.nextInt(reelSymbols.size)]
            val r3 = reelSymbols[secureRandom.nextInt(reelSymbols.size)]
            val sevensCount = listOf(r1, r2, r3).count { it == "7️⃣" }
            val allEqual = r1 == r2 && r2 == r3

            val payout = when {
                sevensCount == 3 -> safeStake * 10L
                allEqual || sevensCount == 2 -> safeStake * 3L
                sevensCount == 1 -> (safeStake * 3L) / 2L
                else -> 0L
            }
            val won = payout > 0L
            val netDelta = payout - safeStake
            val nextCoins = (current.lucky77Coins - safeStake + payout).coerceAtLeast(0L)
            val randomHex = Integer.toHexString(secureRandom.nextInt(0x10000)).uppercase().padStart(4, '0')
            val fairSeed = "L77-$randomHex"
            val resultLabel = "$r1 · $r2 · $r3"
            val roundRef = db.collection("gameRounds").document()

            val batch = db.batch()
            batch.update(
                db.collection("gameProfiles").document(uid),
                mapOf(
                    "username" to profile.username.take(30),
                    "avatarKey" to profile.avatarKey.take(100),
                    "lucky77Coins" to nextCoins,
                    "lucky77Played" to current.lucky77Played + 1L,
                    "lucky77Wins" to current.lucky77Wins + if (won) 1L else 0L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                roundRef,
                mapOf(
                    "userId" to uid,
                    "username" to profile.username.take(30),
                    "gameType" to "lucky77",
                    "stake" to safeStake,
                    "pickLabel" to "Spin 77",
                    "resultLabel" to resultLabel,
                    "payout" to payout,
                    "netDelta" to netDelta,
                    "won" to won,
                    "fairSeed" to fairSeed,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            Result.success(
                GameRound(
                    id = roundRef.id,
                    userId = uid,
                    username = profile.username,
                    gameType = "lucky77",
                    stake = safeStake,
                    pickLabel = "Spin 77",
                    resultLabel = resultLabel,
                    payout = payout,
                    netDelta = netDelta,
                    won = won,
                    fairSeed = fairSeed,
                    createdAt = Timestamp.now()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "gameRounds")
            Result.failure(e)
        }
    }

    suspend fun adminUpdateGamesConfig(
        giridihEnabled: Boolean,
        lucky77Enabled: Boolean,
        giridihDailyBonus: Long,
        lucky77DailyReward: Long
    ): Result<Unit> {
        val uid = requireUserId()
        return try {
            db.collection("appConfig").document("games").set(
                mapOf(
                    "giridihEnabled" to giridihEnabled,
                    "lucky77Enabled" to lucky77Enabled,
                    "giridihDailyBonus" to giridihDailyBonus.coerceIn(50L, 2000L),
                    "lucky77DailyReward" to lucky77DailyReward.coerceIn(50L, 5000L),
                    "updatedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "appConfig/games")
            Result.failure(e)
        }
    }

    suspend fun adminAdjustUserGameBalance(
        target: PublicProfile,
        giridihDelta: Long,
        lucky77Delta: Long
    ): Result<Unit> {
        requireUserId()
        return try {
            val ref = db.collection("gameProfiles").document(target.userId)
            val snap = ref.get().await()
            if (snap.exists()) {
                val curGiridih = snap.getLong("giridihPoints") ?: 0L
                val curLucky77 = snap.getLong("lucky77Coins") ?: 0L
                ref.update(
                    mapOf(
                        "giridihPoints" to (curGiridih + giridihDelta).coerceAtLeast(0L),
                        "lucky77Coins" to (curLucky77 + lucky77Delta).coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to target.userId,
                        "username" to target.username.take(30),
                        "avatarKey" to target.avatarKey.take(100),
                        "giridihPoints" to (200L + giridihDelta).coerceAtLeast(0L),
                        "giridihPlayed" to 0L,
                        "giridihWins" to 0L,
                        "lucky77Coins" to (500L + lucky77Delta).coerceAtLeast(0L),
                        "lucky77Played" to 0L,
                        "lucky77Wins" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "gameProfiles/${target.userId}")
            Result.failure(e)
        }
    }

    private suspend fun handleStreamError(
        error: Throwable,
        op: OperationType,
        path: String,
        uid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
        throw error
    }

    companion object {
        private const val DAILY_COOLDOWN_MS = 24L * 60L * 60L * 1000L
        val LUCKY77_REELS = listOf("7️⃣", "💎", "⭐", "🔔", "🍀", "⚡")
    }
}
