package com.example.data.distribution

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

object ApkExportHelper {

    fun suggestedApkFileName(versionName: String = BuildConfig.VERSION_NAME): String {
        val safeVersion = versionName.trim().ifBlank { "1.0" }.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return "VoiceParty-v$safeVersion.apk"
    }

    fun getInstalledApkSizeLabel(context: Context): String {
        val sourcePath = context.applicationInfo?.sourceDir ?: return "APK"
        val file = File(sourcePath)
        if (!file.exists() || file.length() <= 0L) return "APK"
        val mb = file.length() / (1024.0 * 1024.0)
        return String.format(Locale.US, "%.1f MB", mb)
    }

    suspend fun exportInstalledApkToUri(context: Context, destinationUri: Uri): Result<Long> =
        withContext(Dispatchers.IO) {
            runCatching {
                val sourcePath = context.applicationInfo?.sourceDir
                    ?: error("Installed APK path is unavailable on this device.")
                val sourceFile = File(sourcePath)
                require(sourceFile.exists() && sourceFile.canRead()) {
                    "Unable to read installed APK file."
                }
                val outputStream = context.contentResolver.openOutputStream(destinationUri)
                    ?: error("Could not open destination file for writing.")
                var totalBytes = 0L
                sourceFile.inputStream().use { input ->
                    outputStream.use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            totalBytes += read
                        }
                        output.flush()
                    }
                }
                totalBytes
            }
        }

    suspend fun shareInstalledApk(
        context: Context,
        officialDownloadUrl: String = ""
    ): Result<Unit> = shareApkInternal(
        context = context,
        officialDownloadUrl = officialDownloadUrl,
        preferWhatsApp = false
    ).map { }

    suspend fun shareOnWhatsApp(
        context: Context,
        officialDownloadUrl: String = ""
    ): Result<Boolean> = shareApkInternal(
        context = context,
        officialDownloadUrl = officialDownloadUrl,
        preferWhatsApp = true
    )

    private suspend fun shareApkInternal(
        context: Context,
        officialDownloadUrl: String,
        preferWhatsApp: Boolean
    ): Result<Boolean> =
        withContext(Dispatchers.IO) {
            runCatching {
                val sourcePath = context.applicationInfo?.sourceDir
                    ?: error("Installed APK path is unavailable on this device.")
                val sourceFile = File(sourcePath)
                require(sourceFile.exists() && sourceFile.canRead()) {
                    "Unable to read installed APK file."
                }
                val shareDir = File(context.cacheDir, "shared_apk").apply { mkdirs() }
                val targetFile = File(shareDir, suggestedApkFileName())
                sourceFile.inputStream().use { input ->
                    targetFile.outputStream().use { output ->
                        input.copyTo(output, bufferSize = 16 * 1024)
                    }
                }
                val uri = FileProvider.getUriForFile(
                    context,
                    "${BuildConfig.APPLICATION_ID}.fileprovider",
                    targetFile
                )
                val cleanUrl = officialDownloadUrl.trim().takeIf { it.startsWith("https://") }
                val shareMessage = buildString {
                    append("Join me on Voice Party! Install the app to join live 12-seat voice chat rooms.")
                    if (cleanUrl != null) {
                        append("\nDownload link: ")
                        append(cleanUrl)
                    }
                }
                val baseIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/vnd.android.package-archive"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, "Voice Party APK (v${BuildConfig.VERSION_NAME})")
                    putExtra(Intent.EXTRA_TEXT, shareMessage)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }

                var openedWhatsAppDirectly = false
                val launchIntent: Intent = if (preferWhatsApp) {
                    val pm = context.packageManager
                    val whatsAppPkg = listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull { pkg ->
                        val probe = Intent(baseIntent).setPackage(pkg)
                        probe.resolveActivity(pm) != null
                    }
                    if (whatsAppPkg != null) {
                        openedWhatsAppDirectly = true
                        Intent(baseIntent).apply {
                            setPackage(whatsAppPkg)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    } else {
                        Intent.createChooser(baseIntent, "Share Voice Party on WhatsApp").apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    }
                } else {
                    Intent.createChooser(baseIntent, "Share Voice Party APK").apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                }

                withContext(Dispatchers.Main) {
                    context.startActivity(launchIntent)
                }
                openedWhatsAppDirectly
            }
        }

    fun openOfficialDownloadUrl(context: Context, url: String): Result<Unit> = runCatching {
        val trimmed = url.trim()
        require(trimmed.startsWith("https://")) {
            "Official download link must start with https://"
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(trimmed)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
