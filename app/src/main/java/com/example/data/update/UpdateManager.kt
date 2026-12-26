package com.example.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

data class AppReleaseInfo(
    val tagName: String,
    val releaseTitle: String,
    val releaseNotes: String,
    val publishedAt: String,
    val apkDownloadUrl: String,
    val apkFileName: String,
    val apkSizeBytes: Long
) {
    val formattedSize: String
        get() = when {
            apkSizeBytes <= 0L -> "3.2 MB"
            apkSizeBytes < 1024 * 1024 -> "%.1f KB".format(apkSizeBytes / 1024.0)
            else -> "%.1f MB".format(apkSizeBytes / (1024.0 * 1024.0))
        }

    val displayVersion: String
        get() = tagName.removePrefix("v").removePrefix("V")
}

sealed interface UpdateCheckResult {
    data object Idle : UpdateCheckResult
    data object Checking : UpdateCheckResult
    data class UpToDate(val currentVersion: String) : UpdateCheckResult
    data class UpdateAvailable(
        val currentVersion: String,
        val release: AppReleaseInfo
    ) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

sealed interface DownloadStatus {
    data object Idle : DownloadStatus
    data class Downloading(val bytesDownloaded: Long, val totalBytes: Long, val percent: Int) : DownloadStatus
    data class ReadyToInstall(val apkFile: File) : DownloadStatus
    data class Error(val message: String) : DownloadStatus
}

object VersionComparator {
    /**
     * Determines whether [remoteTag] is newer than the currently installed app version.
     * Supports standard semver (e.g. "v1.2" vs "1.0.1"), build suffixes ("v1.0.1-build12" vs "1.0.1"),
     * and single-version increment tags.
     */
    fun isNewer(remoteTag: String, currentVersionName: String, currentVersionCode: Int): Boolean {
        val cleanRemote = remoteTag.trim().removePrefix("v").removePrefix("V")
        val cleanCurrent = currentVersionName.trim().removePrefix("v").removePrefix("V")

        val remoteBuildNumber = extractBuildNumber(cleanRemote)
        val remoteVersionPart = cleanRemote.substringBefore("-").trim()
        val currentVersionPart = cleanCurrent.substringBefore("-").trim()

        val remoteSegments = remoteVersionPart.split(".").mapNotNull { it.toIntOrNull() }
        val currentSegments = currentVersionPart.split(".").mapNotNull { it.toIntOrNull() }

        val maxLen = maxOf(remoteSegments.size, currentSegments.size)
        for (i in 0 until maxLen) {
            val r = remoteSegments.getOrElse(i) { 0 }
            val c = currentSegments.getOrElse(i) { 0 }
            if (r > c) return true
            if (r < c) return false
        }

        // Major.Minor.Patch are equal; compare build numbers if remote specifies one
        if (remoteBuildNumber != null && remoteBuildNumber > currentVersionCode) {
            return true
        }

        // If versions are completely identical, it's not newer
        if (cleanRemote.equals(cleanCurrent, ignoreCase = true)) {
            return false
        }

        return false
    }

    private fun extractBuildNumber(versionString: String): Int? {
        val regex = Regex("""(?i)(?:build|b)[._-]?([0-9]+)""")
        val match = regex.find(versionString) ?: return null
        return match.groupValues.getOrNull(1)?.toIntOrNull()
    }
}

class UpdateManager(
    private val context: Context,
    private val repoOwner: String = BuildConfig.GITHUB_REPO_OWNER,
    private val repoName: String = BuildConfig.GITHUB_REPO_NAME,
    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()
) {

    suspend fun checkForUpdates(): UpdateCheckResult = withContext(Dispatchers.IO) {
        try {
            val url = "https://api.github.com/repos/$repoOwner/$repoName/releases/latest"
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/vnd.github.v3+json")
                .header("User-Agent", "DakBondhu-Android-App")
                .build()

            val response = okHttpClient.newCall(request).execute()
            if (!response.isSuccessful) {
                if (response.code == 404) {
                    return@withContext UpdateCheckResult.UpToDate(BuildConfig.VERSION_NAME)
                }
                return@withContext UpdateCheckResult.Error("HTTP ${response.code}: ${response.message}")
            }

            val bodyStr = response.body?.string().orEmpty()
            if (bodyStr.isBlank()) {
                return@withContext UpdateCheckResult.UpToDate(BuildConfig.VERSION_NAME)
            }

            val json = JSONObject(bodyStr)
            val tagName = json.optString("tag_name")
            val releaseName = json.optString("name").ifBlank { tagName }
            val body = json.optString("body")
            val publishedAt = json.optString("published_at")

            val assets = json.optJSONArray("assets")
            var apkUrl: String? = null
            var apkName: String? = null
            var apkSize = 0L

            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        apkName = name
                        apkUrl = asset.optString("browser_download_url")
                        apkSize = asset.optLong("size", 0L)
                        break
                    }
                }
            }

            if (apkUrl.isNullOrBlank()) {
                return@withContext UpdateCheckResult.UpToDate(BuildConfig.VERSION_NAME)
            }

            val isNewer = VersionComparator.isNewer(
                remoteTag = tagName,
                currentVersionName = BuildConfig.VERSION_NAME,
                currentVersionCode = BuildConfig.VERSION_CODE
            )

            val releaseInfo = AppReleaseInfo(
                tagName = tagName,
                releaseTitle = releaseName,
                releaseNotes = body,
                publishedAt = publishedAt,
                apkDownloadUrl = apkUrl,
                apkFileName = apkName ?: "DakBondhu-update.apk",
                apkSizeBytes = apkSize
            )

            if (isNewer) {
                UpdateCheckResult.UpdateAvailable(
                    currentVersion = BuildConfig.VERSION_NAME,
                    release = releaseInfo
                )
            } else {
                UpdateCheckResult.UpToDate(BuildConfig.VERSION_NAME)
            }
        } catch (e: Exception) {
            UpdateCheckResult.Error(e.localizedMessage ?: "Failed to check for updates")
        }
    }

    suspend fun downloadApk(
        downloadUrl: String,
        targetFileName: String,
        onProgress: (bytesDownloaded: Long, totalBytes: Long, percent: Int) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val updateDir = File(context.cacheDir, "apk_updates").apply { mkdirs() }
            val targetFile = File(updateDir, targetFileName)
            if (targetFile.exists()) {
                targetFile.delete()
            }

            val request = Request.Builder()
                .url(downloadUrl)
                .header("User-Agent", "DakBondhu-Android-App")
                .build()

            val response = okHttpClient.newCall(request).execute()
            if (!response.isSuccessful) {
                return@withContext Result.failure(IOException("Failed to download APK: HTTP ${response.code}"))
            }

            val body = response.body ?: return@withContext Result.failure(IOException("Empty response body"))
            val totalBytes = body.contentLength()
            var downloadedBytes = 0L

            body.byteStream().use { input ->
                targetFile.outputStream().use { output ->
                    val buffer = ByteArray(8192)
                    var bytesRead: Int
                    while (input.read(buffer).also { bytesRead = it } != -1) {
                        output.write(buffer, 0, bytesRead)
                        downloadedBytes += bytesRead
                        val percent = if (totalBytes > 0) {
                            ((downloadedBytes * 100) / totalBytes).toInt().coerceIn(0, 100)
                        } else {
                            0
                        }
                        onProgress(downloadedBytes, totalBytes, percent)
                    }
                    output.flush()
                }
            }

            Result.success(targetFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun launchInstaller(apkFile: File): Result<Unit> {
        return runCatching {
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )

            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
            }
            context.startActivity(installIntent)
        }
    }

    fun canRequestPackageInstalls(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openInstallPermissionSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.parse("package:${context.packageName}")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
        }
    }
}
