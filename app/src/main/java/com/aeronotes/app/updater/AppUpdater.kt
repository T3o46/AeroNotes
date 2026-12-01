package com.aeronotes.app.updater

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.aeronotes.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class ReleaseInfo(
    val tagName: String,
    val versionName: String,
    val releaseNotes: String,
    val apkDownloadUrl: String,
    val apkFileName: String,
    val apkSizeBytes: Long,
    val htmlUrl: String
)

sealed interface UpdateCheckResult {
    data class UpToDate(val currentVersion: String, val latestVersion: String) : UpdateCheckResult
    data class UpdateAvailable(val currentVersion: String, val release: ReleaseInfo) : UpdateCheckResult
    data class NoReleasesYet(val currentVersion: String) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

object VersionComparator {
    fun normalize(raw: String): String =
        raw.trim().removePrefix("v").removePrefix("V").trim()

    fun isNewer(latest: String, current: String): Boolean {
        val latestParts = numericParts(latest)
        val currentParts = numericParts(current)
        if (latestParts.isEmpty() || currentParts.isEmpty()) return false
        val maxLen = maxOf(latestParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val l = latestParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (l > c) return true
            if (l < c) return false
        }
        return false
    }

    private fun numericParts(raw: String): List<Int> {
        val core = normalize(raw).substringBefore('-').substringBefore('+')
        if (core.isBlank()) return emptyList()
        return core.split('.').map { seg -> seg.toIntOrNull() ?: 0 }
    }
}

object GitHubReleaseParser {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun parseLatestRelease(rawJson: String): Result<ReleaseInfo> {
        return try {
            val root = json.parseToJsonElement(rawJson).jsonObject
            val tagName = root["tag_name"]?.jsonPrimitive?.content?.trim().orEmpty()
            if (tagName.isEmpty()) {
                return Result.failure(IllegalStateException("Missing tag_name in release JSON."))
            }
            val versionName = VersionComparator.normalize(tagName)
            val releaseNotes = root["body"]?.jsonPrimitive?.content?.trim().orEmpty()
            val htmlUrl = root["html_url"]?.jsonPrimitive?.content?.trim().orEmpty()

            val assets = root["assets"] as? JsonArray
                ?: return Result.failure(IllegalStateException("No assets found on release $tagName."))

            var apkObj: JsonObject? = null
            for (el in assets) {
                val obj = el as? JsonObject ?: continue
                val name = obj["name"]?.jsonPrimitive?.content.orEmpty()
                if (name.endsWith(".apk", ignoreCase = true)) {
                    apkObj = obj
                    break
                }
            }

            if (apkObj == null) {
                return Result.failure(IllegalStateException("No .apk asset attached to release $tagName."))
            }

            val apkName = apkObj["name"]?.jsonPrimitive?.content ?: "AeroNotes-update.apk"
            val apkUrl = apkObj["browser_download_url"]?.jsonPrimitive?.content.orEmpty()
            val apkSize = apkObj["size"]?.jsonPrimitive?.longOrNull ?: -1L
            if (apkUrl.isBlank()) {
                return Result.failure(IllegalStateException("Missing download URL for $apkName."))
            }

            Result.success(
                ReleaseInfo(
                    tagName = tagName,
                    versionName = versionName,
                    releaseNotes = releaseNotes,
                    apkDownloadUrl = apkUrl,
                    apkFileName = apkName,
                    apkSizeBytes = apkSize,
                    htmlUrl = htmlUrl
                )
            )
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }
}

class AppUpdater(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    suspend fun checkForUpdate(
        owner: String = BuildConfig.GITHUB_OWNER,
        repo: String = BuildConfig.GITHUB_REPO,
        currentVersion: String = BuildConfig.VERSION_NAME
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val url = "https://api.github.com/repos/$owner/$repo/releases/latest"
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "AeroNotes-Android")
            .get()
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (response.code == 404) {
                    return@withContext UpdateCheckResult.NoReleasesYet(currentVersion)
                }
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext UpdateCheckResult.Error("GitHub API HTTP ${response.code}")
                }
                val parsed = GitHubReleaseParser.parseLatestRelease(body)
                parsed.fold(
                    onSuccess = { release ->
                        if (VersionComparator.isNewer(release.versionName, currentVersion)) {
                            UpdateCheckResult.UpdateAvailable(currentVersion, release)
                        } else {
                            UpdateCheckResult.UpToDate(currentVersion, release.versionName)
                        }
                    },
                    onFailure = { err ->
                        UpdateCheckResult.Error(err.message ?: "Failed to parse release info")
                    }
                )
            }
        } catch (t: Throwable) {
            UpdateCheckResult.Error(t.message ?: "Network error checking for updates")
        }
    }

    suspend fun downloadApk(
        release: ReleaseInfo,
        onProgress: (Long, Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        updatesDir.listFiles()?.forEach { file ->
            if (file.name.endsWith(".apk", ignoreCase = true)) {
                runCatching { file.delete() }
            }
        }

        val safeName = release.apkFileName.ifBlank { "AeroNotes-update.apk" }
        val outFile = File(updatesDir, safeName)

        val request = Request.Builder()
            .url(release.apkDownloadUrl)
            .header("Accept", "application/octet-stream")
            .header("User-Agent", "AeroNotes-Android")
            .get()
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Download failed: HTTP ${response.code}")
                    )
                }
                val body = response.body
                    ?: return@withContext Result.failure(IllegalStateException("Empty download response"))
                val totalBytes = body.contentLength().takeIf { it > 0 } ?: release.apkSizeBytes

                body.byteStream().use { input ->
                    FileOutputStream(outFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var downloaded = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            onProgress(downloaded, totalBytes)
                        }
                        output.flush()
                    }
                }
                Result.success(outFile)
            }
        } catch (t: Throwable) {
            runCatching { outFile.delete() }
            Result.failure(t)
        }
    }

    fun canInstallPackages(): Boolean = context.packageManager.canRequestPackageInstalls()

    fun createUnknownSourcesSettingsIntent(): Intent =
        Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun createInstallIntent(apkFile: File): Intent {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}
