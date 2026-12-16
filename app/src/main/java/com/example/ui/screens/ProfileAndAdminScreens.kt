package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.R
import com.example.data.distribution.ApkExportHelper
import com.example.data.model.AdminRole
import com.example.data.model.AppDistributionConfig
import com.example.data.model.AvatarCatalog
import com.example.data.model.FollowEdge
import com.example.data.model.GameProfile
import com.example.data.model.GameRound
import com.example.data.model.GamesConfig
import com.example.data.model.GiftRecord
import com.example.data.model.PrivateUserAccount
import com.example.data.model.PublicProfile
import com.example.data.model.SafetyReport
import com.example.data.model.VoiceRoom
import com.example.data.repository.VoicePartyRepository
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
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBackground
import kotlinx.coroutines.launch

@Composable
fun ProfileScreen(
    myProfile: PublicProfile,
    privateAccount: PrivateUserAccount?,
    gameProfile: GameProfile?,
    receivedGifts: List<GiftRecord>,
    followers: List<FollowEdge>,
    following: List<FollowEdge>,
    blockedUsers: List<FollowEdge>,
    isAdmin: Boolean,
    distributionConfig: AppDistributionConfig?,
    onShowMessage: (String) -> Unit,
    onUpdateProfile: (username: String, bio: String, gender: String, avatarKey: String, avatarUrl: String?) -> Unit,
    onUpdatePrivacy: (allowDms: Boolean, showOnline: Boolean) -> Unit,
    onUnblockUser: (String) -> Unit,
    onOpenGames: (Int) -> Unit,
    onOpenAdminPanel: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var showEditDialog by remember { mutableStateOf(false) }
    var showSafetyDialog by remember { mutableStateOf(false) }
    var showFollowListDialog by remember { mutableStateOf<Pair<String, List<FollowEdge>>?>(null) }
    var copiedBanner by remember { mutableStateOf(false) }
    var isExportingApk by remember { mutableStateOf(false) }

    val apkSizeLabel = remember(context) { ApkExportHelper.getInstalledApkSizeLabel(context) }
    val saveApkLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.android.package-archive")
    ) { uri: Uri? ->
        if (uri != null) {
            isExportingApk = true
            scope.launch {
                ApkExportHelper.exportInstalledApkToUri(context, uri)
                    .onSuccess {
                        onShowMessage("APK saved to your device!")
                    }
                    .onFailure { err ->
                        onShowMessage(err.localizedMessage ?: "Unable to save APK")
                    }
                isExportingApk = false
            }
        }
    }

    var micGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { micGranted = it }
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Profile Header Card
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, GlassStroke),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CardGlowGradientBrush)
                        .padding(20.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NeonAvatar(
                            username = myProfile.username,
                            avatarKey = myProfile.avatarKey,
                            avatarUrl = myProfile.avatarUrl,
                            size = 76.dp,
                            showOnlineDot = true,
                            isOnline = myProfile.online
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = myProfile.username,
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.clickable {
                                    clipboard.setText(AnnotatedString(myProfile.shortId))
                                    copiedBanner = true
                                }
                            ) {
                                Text(
                                    text = "${myProfile.shortId} · ${myProfile.gender}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = NeonCyan
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = "Copy ID",
                                    tint = NeonCyan,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            if (copiedBanner) {
                                Text("ID copied!", style = MaterialTheme.typography.labelSmall, color = LiveEmerald)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Surface(
                                color = if (myProfile.online) LiveEmerald.copy(alpha = 0.2f) else ElevatedSurface,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = if (myProfile.online) "Online" else "Invisible",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (myProfile.online) LiveEmerald else TextMuted,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = { showEditDialog = true },
                            modifier = Modifier.testTag("edit_profile_button")
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit profile", tint = NeonCyan)
                        }
                    }

                    if (myProfile.bio.isNotBlank()) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = myProfile.bio,
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextSecondary
                        )
                    }
                }
            }
        }

        // Stats Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatCard(
                    value = "${followers.size}",
                    label = "Followers",
                    color = NeonCyan,
                    modifier = Modifier.weight(1f),
                    onClick = { showFollowListDialog = "Followers" to followers }
                )
                StatCard(
                    value = "${following.size}",
                    label = "Following",
                    color = ElectricBlue,
                    modifier = Modifier.weight(1f),
                    onClick = { showFollowListDialog = "Following" to following }
                )
                StatCard(
                    value = "${myProfile.popularityPoints}",
                    label = "Popularity",
                    color = GoldSpark,
                    modifier = Modifier.weight(1f),
                    onClick = {}
                )
            }
        }

        // Giridih & Lucky 77 Free-Play Wallet Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, GoldSpark.copy(alpha = 0.4f)),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.testTag("profile_games_wallet_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Casino, contentDescription = "Games Wallet", tint = GoldSpark)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Giridih & Lucky 77 Wallet", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { onOpenGames(0) },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.6f)),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("Giridih: ${gameProfile?.giridihPoints ?: 200L} pts", color = NeonCyan, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onOpenGames(1) },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, GoldSpark.copy(alpha = 0.7f)),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("Lucky 77: ${gameProfile?.lucky77Coins ?: 500L}", color = GoldSpark, maxLines = 1)
                        }
                    }
                }
            }
        }

        // Admin Panel Entry (if admin)
        if (isAdmin) {
            item {
                NeonGradientButton(
                    text = "Open Admin Panel",
                    onClick = onOpenAdminPanel,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "open_admin_panel_button"
                )
            }
        }

        // Download & Share App APK Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, GlassStroke),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.testTag("download_apk_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Download, contentDescription = "Download APK", tint = NeonCyan)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.apk_section_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                            Text(
                                text = "Voice Party v${BuildConfig.VERSION_NAME} · $apkSizeLabel",
                                style = MaterialTheme.typography.bodyMedium,
                                color = NeonCyan
                            )
                        }
                    }

                    val releaseNotes = distributionConfig?.releaseNotes.orEmpty()
                    if (releaseNotes.isNotBlank()) {
                        Text(
                            text = releaseNotes,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                saveApkLauncher.launch(ApkExportHelper.suggestedApkFileName())
                            },
                            enabled = !isExportingApk,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = NeonPurple),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("save_apk_button")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isExportingApk) "Saving..." else stringResource(R.string.apk_save_button))
                        }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    ApkExportHelper.shareInstalledApk(
                                        context = context,
                                        officialDownloadUrl = distributionConfig?.apkDownloadUrl.orEmpty()
                                    ).onFailure { err ->
                                        onShowMessage(err.localizedMessage ?: "Unable to share APK")
                                    }
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("share_apk_button")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.apk_share_button), color = NeonCyan)
                        }
                    }

                    val officialUrl = distributionConfig?.apkDownloadUrl.orEmpty()
                    Button(
                        onClick = {
                            scope.launch {
                                ApkExportHelper.shareOnWhatsApp(
                                    context = context,
                                    officialDownloadUrl = officialUrl
                                ).onSuccess { openedDirect ->
                                    if (!openedDirect) {
                                        onShowMessage("WhatsApp not found — opened share menu")
                                    }
                                }.onFailure { err ->
                                    onShowMessage(err.localizedMessage ?: "Unable to share on WhatsApp")
                                }
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = LiveEmerald),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("share_whatsapp_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.apk_whatsapp_share_button),
                            color = Color.Black,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    if (officialUrl.startsWith("https://")) {
                        OutlinedButton(
                            onClick = {
                                ApkExportHelper.openOfficialDownloadUrl(context, officialUrl)
                                    .onFailure { err ->
                                        onShowMessage(err.localizedMessage ?: "Unable to open download page")
                                    }
                            },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, GlassStroke),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("web_download_apk_button")
                        ) {
                            Icon(Icons.Default.OpenInBrowser, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${stringResource(R.string.apk_web_download_button)} (v${distributionConfig?.versionName ?: BuildConfig.VERSION_NAME})",
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }

        // Safety & Privacy Controls Card
        item {
            Card(
                onClick = { showSafetyDialog = true },
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, GlassStroke),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.testTag("safety_privacy_button")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Security, contentDescription = "Safety & Privacy", tint = LiveEmerald)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Safety, Privacy & Mic Controls", style = MaterialTheme.typography.titleMedium, color = Color.White)
                        Text(
                            text = "Blocked (${blockedUsers.size}) · Mic: ${if (micGranted) "Granted" else "Tap to allow"}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            }
        }

        // Received Gifts Showcase
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.CardGiftcard, contentDescription = "Received gifts", tint = HotMagenta)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Received Gifts (${myProfile.receivedGiftsCount})",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White
                )
            }
        }

        if (receivedGifts.isEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, GlassStroke),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Host or speak in rooms to receive Neon Roses, Crowns, and Star Rockets!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(receivedGifts.take(15), key = { it.id }) { gift ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, GlassStroke)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(gift.giftEmoji, fontSize = 28.sp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(gift.giftName, style = MaterialTheme.typography.titleMedium, color = Color.White)
                            Text("From ${gift.senderName}", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                        Text("+${gift.points} pts", style = MaterialTheme.typography.labelLarge, color = GoldSpark)
                    }
                }
            }
        }

        // Sign Out
        item {
            OutlinedButton(
                onClick = onSignOut,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, DangerCrimson.copy(alpha = 0.7f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Sign out", tint = DangerCrimson)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Sign Out", color = DangerCrimson)
            }
        }
    }

    if (showEditDialog) {
        EditProfileDialog(
            current = myProfile,
            onDismiss = { showEditDialog = false },
            onSave = { name, bio, gender, key, url ->
                onUpdateProfile(name, bio, gender, key, url)
                showEditDialog = false
            }
        )
    }

    if (showSafetyDialog) {
        var allowDms by remember(privateAccount) { mutableStateOf(privateAccount?.allowPrivateMessages ?: true) }
        var showOnline by remember(privateAccount) { mutableStateOf(privateAccount?.showOnlineStatus ?: true) }

        AlertDialog(
            onDismissRequest = { showSafetyDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Safety & Privacy Settings") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Allow Private Messages", style = MaterialTheme.typography.bodyLarge, color = Color.White)
                        Switch(checked = allowDms, onCheckedChange = { allowDms = it })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Show Online Status", style = MaterialTheme.typography.bodyLarge, color = Color.White)
                        Switch(checked = showOnline, onCheckedChange = { showOnline = it })
                    }
                    OutlinedButton(
                        onClick = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Mic, contentDescription = "Mic permission", tint = NeonCyan)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (micGranted) "Microphone Permission Granted" else "Grant Microphone Permission")
                    }
                    Text(stringResource(R.string.community_rules_title), style = MaterialTheme.typography.titleMedium, color = NeonCyan)
                    Text(stringResource(R.string.community_rules_summary), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)

                    if (blockedUsers.isNotEmpty()) {
                        Text("Blocked Users", style = MaterialTheme.typography.titleMedium, color = DangerCrimson)
                        blockedUsers.forEach { edge ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(edge.username, color = Color.White)
                                TextButton(onClick = { onUnblockUser(edge.targetUserId) }) {
                                    Text("Unblock", color = NeonCyan)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdatePrivacy(allowDms, showOnline)
                    showSafetyDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showSafetyDialog = false }) { Text("Close") }
            }
        )
    }

    showFollowListDialog?.let { (title, list) ->
        AlertDialog(
            onDismissRequest = { showFollowListDialog = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("$title (${list.size})") },
            text = {
                if (list.isEmpty()) {
                    Text("No users yet.", color = TextSecondary)
                } else {
                    LazyColumn(modifier = Modifier.height(260.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(list, key = { it.targetUserId }) { edge ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                NeonAvatar(edge.username, edge.avatarKey, size = 36.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(edge.username, color = Color.White)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFollowListDialog = null }) { Text("Done") }
            }
        )
    }
}

@Composable
private fun StatCard(
    value: String,
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, GlassStroke),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.titleLarge, color = color, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditProfileDialog(
    current: PublicProfile,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String?) -> Unit
) {
    var username by remember { mutableStateOf(current.username) }
    var bio by remember { mutableStateOf(current.bio) }
    var gender by remember { mutableStateOf(current.gender) }
    var avatarKey by remember { mutableStateOf(current.avatarKey) }
    var avatarUrl by remember { mutableStateOf(current.avatarUrl) }
    var expanded by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri: Uri? -> if (uri != null) avatarUrl = uri.toString() }
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Edit Profile") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    NeonAvatar(username, avatarKey, avatarUrl, size = 56.dp)
                    OutlinedButton(onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = "Choose photo", tint = NeonCyan)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Photo")
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AvatarCatalog.keys) { key ->
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .border(2.dp, if (key == avatarKey) NeonCyan else Color.Transparent, CircleShape)
                                .clickable {
                                    avatarKey = key
                                    avatarUrl = null
                                }
                                .padding(2.dp)
                        ) {
                            NeonAvatar(username, key, size = 40.dp)
                        }
                    }
                }
                OutlinedTextField(
                    value = username,
                    onValueChange = { if (it.length <= 30) username = it },
                    label = { Text("Username") },
                    singleLine = true
                )
                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
                    OutlinedTextField(
                        value = gender,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Gender") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        modifier = Modifier.fillMaxWidth().menuAnchor()
                    )
                    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        VoicePartyRepository.ALLOWED_GENDERS.forEach { g ->
                            DropdownMenuItem(text = { Text(g) }, onClick = { gender = g; expanded = false })
                        }
                    }
                }
                OutlinedTextField(
                    value = bio,
                    onValueChange = { if (it.length <= 200) bio = it },
                    label = { Text("Bio") },
                    minLines = 2
                )
            }
        },
        confirmButton = {
            Button(
                enabled = username.trim().length >= 2,
                onClick = { onSave(username, bio, gender, avatarKey, avatarUrl) }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun AdminPanelScreen(
    profiles: List<PublicProfile>,
    rooms: List<VoiceRoom>,
    reports: List<SafetyReport>,
    adminRoles: List<AdminRole>,
    distributionConfig: AppDistributionConfig?,
    gamesConfig: GamesConfig,
    gameLeaderboard: List<GameProfile>,
    adminGameRounds: List<GameRound>,
    onBack: () -> Unit,
    onSetUserStatus: (String, String) -> Unit,
    onToggleModRole: (String, Boolean) -> Unit,
    onEndRoom: (String) -> Unit,
    onCreateOfficialRoom: () -> Unit,
    onResolveReport: (String, String, String?) -> Unit,
    onUpdateDistributionConfig: (String, String, String) -> Unit,
    onUpdateGamesConfig: (Boolean, Boolean, Long, Long) -> Unit,
    onAdjustUserBalance: (PublicProfile, Long, Long) -> Unit
) {
    BackHandler { onBack() }
    var tabIndex by remember { mutableIntStateOf(0) }
    val tabs = listOf("Stats", "Reports", "Users", "Rooms", "Games", "Mods", "APK")
    val adminUids = remember(adminRoles) { adminRoles.map { it.userId }.toSet() }
    var balanceEditUser by remember { mutableStateOf<PublicProfile?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBackground)
    ) {
        Surface(color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, GlassStroke)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("admin_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Icon(Icons.Default.AdminPanelSettings, contentDescription = "Admin Dashboard", tint = NeonCyan)
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Admin Control Center", style = MaterialTheme.typography.titleLarge, color = Color.White)
                    Text(
                        text = "${profiles.size} users · ${rooms.count { it.status == "live" }} live rooms · ${reports.count { it.status == "pending" }} pending reports",
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonCyan
                    )
                }
            }
        }

        ScrollableTabRow(
            selectedTabIndex = tabIndex,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = NeonCyan,
            edgePadding = 12.dp
        ) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = tabIndex == idx,
                    onClick = { tabIndex = idx },
                    text = { Text(label) },
                    modifier = Modifier.testTag("admin_tab_${label.lowercase()}")
                )
            }
        }

        when (tabIndex) {
            0 -> {
                val liveRooms = rooms.filter { it.status == "live" }
                val totalParticipants = liveRooms.sumOf { it.participantCount }
                val bannedCount = profiles.count { it.accountStatus != "active" }
                val totalGiridihPts = gameLeaderboard.sumOf { it.giridihPoints }
                val totalLuckyCoins = gameLeaderboard.sumOf { it.lucky77Coins }

                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Text("Platform Overview", style = MaterialTheme.typography.titleLarge, color = Color.White)
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            StatCard("${profiles.size}", "Total Users", NeonCyan, Modifier.weight(1f)) { tabIndex = 2 }
                            StatCard("$bannedCount", "Restricted", DangerCrimson, Modifier.weight(1f)) { tabIndex = 2 }
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            StatCard("${liveRooms.size}", "Live Rooms", LiveEmerald, Modifier.weight(1f)) { tabIndex = 3 }
                            StatCard("$totalParticipants", "Active Listeners", ElectricBlue, Modifier.weight(1f)) { tabIndex = 3 }
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            StatCard("${reports.count { it.status == "pending" }}", "Pending Reports", GoldSpark, Modifier.weight(1f)) { tabIndex = 1 }
                            StatCard("${adminGameRounds.size}", "Recent Rounds", HotMagenta, Modifier.weight(1f)) { tabIndex = 4 }
                        }
                    }
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, GlassStroke),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Virtual Economy Circulation", style = MaterialTheme.typography.titleMedium, color = Color.White)
                                Text("Giridih Points Held: $totalGiridihPts pts", style = MaterialTheme.typography.bodyMedium, color = NeonCyan)
                                Text("Lucky 77 Free Coins Held: $totalLuckyCoins coins", style = MaterialTheme.typography.bodyMedium, color = GoldSpark)
                                Text("Games Status: Giridih (${if (gamesConfig.giridihEnabled) "ON" else "PAUSED"}) · Lucky 77 (${if (gamesConfig.lucky77Enabled) "ON" else "PAUSED"})", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                        }
                    }
                }
            }
            1 -> {
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (reports.isEmpty()) {
                        item { Text("No reports filed.", color = TextSecondary) }
                    } else {
                        items(reports, key = { it.id }) { report ->
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, GlassStroke),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("${report.reason}: ${report.targetName}", style = MaterialTheme.typography.titleMedium, color = Color.White)
                                        Text(report.status.uppercase(), style = MaterialTheme.typography.labelSmall, color = GoldSpark)
                                    }
                                    Text("By ${report.reporterName}: ${report.details}", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                                    if (report.status == "pending") {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(onClick = { onResolveReport(report.id, "resolved", "Action taken by admin") }) {
                                                Text("Resolve")
                                            }
                                            OutlinedButton(onClick = { onResolveReport(report.id, "dismissed", "No violation") }) {
                                                Text("Dismiss")
                                            }
                                            report.targetUserId?.let { targetUid ->
                                                Button(
                                                    onClick = {
                                                        onSetUserStatus(targetUid, "banned")
                                                        onResolveReport(report.id, "resolved", "User banned")
                                                    },
                                                    colors = ButtonDefaults.buttonColors(containerColor = DangerCrimson)
                                                ) { Text("Ban User") }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            2 -> {
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(profiles, key = { it.userId }) { user ->
                        val isMod = user.userId in adminUids
                        val wallet = gameLeaderboard.firstOrNull { it.userId == user.userId }
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, GlassStroke),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    NeonAvatar(user.username, user.avatarKey, user.avatarUrl, size = 40.dp)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(user.username, style = MaterialTheme.typography.titleMedium, color = Color.White)
                                        Text("${user.shortId} · ${user.accountStatus.uppercase()}", style = MaterialTheme.typography.labelSmall, color = NeonCyan)
                                        if (wallet != null) {
                                            Text(
                                                text = "Giridih: ${wallet.giridihPoints} pts · Lucky 77: ${wallet.lucky77Coins} coins",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = GoldSpark
                                            )
                                        }
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (user.accountStatus != "active") {
                                        Button(
                                            onClick = { onSetUserStatus(user.userId, "active") },
                                            colors = ButtonDefaults.buttonColors(containerColor = LiveEmerald)
                                        ) { Text("Unban") }
                                    } else {
                                        OutlinedButton(onClick = { onSetUserStatus(user.userId, "suspended") }) {
                                            Text("Suspend", color = GoldSpark)
                                        }
                                        Button(
                                            onClick = { onSetUserStatus(user.userId, "banned") },
                                            colors = ButtonDefaults.buttonColors(containerColor = DangerCrimson)
                                        ) { Text("Ban") }
                                    }
                                    OutlinedButton(onClick = { onToggleModRole(user.userId, !isMod) }) {
                                        Text(if (isMod) "Revoke Mod" else "Make Mod")
                                    }
                                }
                                OutlinedButton(
                                    onClick = { balanceEditUser = user },
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Text("Manage Virtual Coins & Giridih Points", color = GoldSpark)
                                }
                            }
                        }
                    }
                }
            }
            3 -> {
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        NeonGradientButton(
                            text = "Create Official Room",
                            onClick = onCreateOfficialRoom,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    items(rooms, key = { it.id }) { room ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, GlassStroke),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(room.title, style = MaterialTheme.typography.titleMedium, color = Color.White)
                                    Text(
                                        text = "ID ${room.shortRoomId} · ${room.visibility.uppercase()} · ${room.maxSpeakers} seats · ${room.status.uppercase()} · Host: ${room.ownerName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (room.status == "live") LiveEmerald else TextMuted
                                    )
                                }
                                if (room.status == "live") {
                                    Button(
                                        onClick = { onEndRoom(room.id) },
                                        colors = ButtonDefaults.buttonColors(containerColor = DangerCrimson)
                                    ) { Text("Close") }
                                }
                            }
                        }
                    }
                }
            }
            4 -> {
                var giridihEnabled by remember(gamesConfig) { mutableStateOf(gamesConfig.giridihEnabled) }
                var lucky77Enabled by remember(gamesConfig) { mutableStateOf(gamesConfig.lucky77Enabled) }
                var giridihBonusText by remember(gamesConfig) { mutableStateOf(gamesConfig.giridihDailyBonus.toString()) }
                var lucky77RewardText by remember(gamesConfig) { mutableStateOf(gamesConfig.lucky77DailyReward.toString()) }

                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, GlassStroke),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Giridih & Lucky 77 Controls", style = MaterialTheme.typography.titleLarge, color = Color.White)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Enable Giridih Game", color = Color.White)
                                    Switch(checked = giridihEnabled, onCheckedChange = { giridihEnabled = it })
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Enable Lucky 77 Game", color = Color.White)
                                    Switch(checked = lucky77Enabled, onCheckedChange = { lucky77Enabled = it })
                                }
                                OutlinedTextField(
                                    value = giridihBonusText,
                                    onValueChange = { if (it.all { ch -> ch.isDigit() } && it.length <= 4) giridihBonusText = it },
                                    label = { Text("Giridih Daily Login Bonus (pts)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = lucky77RewardText,
                                    onValueChange = { if (it.all { ch -> ch.isDigit() } && it.length <= 4) lucky77RewardText = it },
                                    label = { Text("Lucky 77 Daily Coin Reward") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                NeonGradientButton(
                                    text = "Save Game & Reward Settings",
                                    onClick = {
                                        onUpdateGamesConfig(
                                            giridihEnabled,
                                            lucky77Enabled,
                                            giridihBonusText.toLongOrNull() ?: 200L,
                                            lucky77RewardText.toLongOrNull() ?: 500L
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    testTag = "admin_save_games_button"
                                )
                            }
                        }
                    }
                    item {
                        Text("Recent Fair-Play Game Rounds (${adminGameRounds.size})", style = MaterialTheme.typography.titleMedium, color = NeonCyan)
                    }
                    items(adminGameRounds.take(30), key = { it.id }) { round ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, GlassStroke)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${round.username} · ${round.gameType.uppercase()} (${round.fairSeed})", style = MaterialTheme.typography.labelLarge, color = Color.White)
                                    Text("${round.pickLabel} -> ${round.resultLabel}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                }
                                Text(
                                    text = if (round.netDelta >= 0) "+${round.netDelta}" else "${round.netDelta}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (round.won) LiveEmerald else DangerCrimson
                                )
                            }
                        }
                    }
                }
            }
            5 -> {
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (adminRoles.isEmpty()) {
                        item { Text("No delegated moderators yet. Promote users from the Users tab.", color = TextSecondary) }
                    } else {
                        items(adminRoles, key = { it.userId }) { role ->
                            val profile = profiles.firstOrNull { it.userId == role.userId }
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, GlassStroke),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Shield, contentDescription = "Moderator", tint = NeonCyan)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(profile?.username ?: role.userId, style = MaterialTheme.typography.titleMedium, color = Color.White)
                                        Text("Role: ${role.role}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    }
                                    OutlinedButton(onClick = { onToggleModRole(role.userId, false) }) {
                                        Text("Revoke", color = DangerCrimson)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            6 -> {
                var apkUrl by remember(distributionConfig) { mutableStateOf(distributionConfig?.apkDownloadUrl.orEmpty()) }
                var versionName by remember(distributionConfig) { mutableStateOf(distributionConfig?.versionName ?: BuildConfig.VERSION_NAME) }
                var releaseNotes by remember(distributionConfig) { mutableStateOf(distributionConfig?.releaseNotes.orEmpty()) }
                val isUrlValid = apkUrl.isBlank() || apkUrl.trim().startsWith("https://")

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Official APK Download Link", style = MaterialTheme.typography.titleLarge, color = Color.White)
                    Text(
                        text = "Users can always save or share the installed APK locally from Profile. Optionally publish an HTTPS download page for newer builds.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    OutlinedTextField(
                        value = apkUrl,
                        onValueChange = { if (it.length <= 500) apkUrl = it },
                        label = { Text("HTTPS Download URL (optional)") },
                        placeholder = { Text("https://example.com/VoiceParty.apk") },
                        isError = !isUrlValid,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (!isUrlValid) {
                        Text("URL must begin with https://", style = MaterialTheme.typography.labelSmall, color = DangerCrimson)
                    }
                    OutlinedTextField(
                        value = versionName,
                        onValueChange = { if (it.length <= 30) versionName = it },
                        label = { Text("Version Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = releaseNotes,
                        onValueChange = { if (it.length <= 300) releaseNotes = it },
                        label = { Text("Release Notes") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    NeonGradientButton(
                        text = "Save APK Download Settings",
                        enabled = isUrlValid,
                        onClick = { onUpdateDistributionConfig(apkUrl, versionName, releaseNotes) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    balanceEditUser?.let { target ->
        var giridihDeltaText by remember { mutableStateOf("200") }
        var lucky77DeltaText by remember { mutableStateOf("500") }
        AlertDialog(
            onDismissRequest = { balanceEditUser = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Grant Virtual Rewards: ${target.username}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Adjust free virtual coins & Giridih points (use negative numbers to deduct).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    OutlinedTextField(
                        value = giridihDeltaText,
                        onValueChange = { if (it.length <= 6) giridihDeltaText = it },
                        label = { Text("Giridih Points +/-") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = lucky77DeltaText,
                        onValueChange = { if (it.length <= 6) lucky77DeltaText = it },
                        label = { Text("Lucky 77 Coins +/-") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val gDelta = giridihDeltaText.toLongOrNull() ?: 0L
                    val lDelta = lucky77DeltaText.toLongOrNull() ?: 0L
                    onAdjustUserBalance(target, gDelta, lDelta)
                    balanceEditUser = null
                }) {
                    Text("Apply")
                }
            },
            dismissButton = {
                TextButton(onClick = { balanceEditUser = null }) { Text("Cancel") }
            }
        )
    }
}
