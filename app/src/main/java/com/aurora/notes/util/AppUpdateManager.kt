package com.aurora.notes.util

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.aurora.notes.BuildConfig
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

sealed class UpdateScanResult {
    data class UpToDate(
        val currentVersion: String,
        val latestVersion: String,
        val releaseTitle: String
    ) : UpdateScanResult()

    data class UpdateAvailable(
        val currentVersion: String,
        val latestVersion: String,
        val releaseTitle: String,
        val releaseNotes: String,
        val apkDownloadUrl: String,
        val apkFileName: String,
        val apkSizeBytes: Long
    ) : UpdateScanResult()

    data class Error(
        val message: String
    ) : UpdateScanResult()
}

sealed class InstallLaunchResult {
    data object Launched : InstallLaunchResult()
    data object NeedsInstallPermission : InstallLaunchResult()
    data class Failed(val reason: String) : InstallLaunchResult()
}

object AppUpdateManager {

    private const val PREFS_NAME = "aurora_notes_preferences"
    private const val KEY_GITHUB_REPO_OVERRIDE = "key_github_repo_slug_v1"
    private const val UPDATE_APK_FILENAME = "aurora_notes_update.apk"
    private const val MIN_VALID_APK_BYTES = 100_000L
    private const val MAX_VALID_APK_BYTES = 150L * 1024L * 1024L
    private val REPO_SLUG_REGEX = Regex("^[A-Za-z0-9._-]+/[A-Za-z0-9._-]+$")
    private val ALLOWED_API_HOSTS = setOf(
        "api.github.com"
    )
    private val ALLOWED_DOWNLOAD_HOSTS = setOf(
        "github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com",
        "github-releases.githubusercontent.com"
    )

    private fun isAllowedApiUrl(rawUrl: String): Boolean {
        val parsed = runCatching { URL(rawUrl) }.getOrNull() ?: return false
        if (!parsed.protocol.equals("https", ignoreCase = true)) return false
        if (!parsed.userInfo.isNullOrEmpty() || parsed.port != -1) return false
        val host = parsed.host?.lowercase().orEmpty()
        return host in ALLOWED_API_HOSTS
    }

    private fun isAllowedDownloadUrl(rawUrl: String): Boolean {
        val parsed = runCatching { URL(rawUrl) }.getOrNull() ?: return false
        if (!parsed.protocol.equals("https", ignoreCase = true)) return false
        if (!parsed.userInfo.isNullOrEmpty() || parsed.port != -1) return false
        val host = parsed.host?.lowercase().orEmpty()
        return host in ALLOWED_DOWNLOAD_HOSTS
    }

    private fun openVerifiedGitHubApiConnection(initialUrl: String): HttpURLConnection? {
        var currentUrl = initialUrl
        var redirects = 0
        while (redirects < 4) {
            if (!isAllowedApiUrl(currentUrl)) return null
            val url = URL(currentUrl)
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                useCaches = false
                connectTimeout = 10000
                readTimeout = 10000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("Cache-Control", "no-cache")
                setRequestProperty("Pragma", "no-cache")
                setRequestProperty("User-Agent", "AuroraNotes-Android-Updater/${BuildConfig.VERSION_NAME}")
            }
            conn.connect()
            val code = conn.responseCode
            if (code in 301..308) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) return null
                val nextUrl = runCatching { URL(url, location).toString() }.getOrNull() ?: return null
                if (!isAllowedApiUrl(nextUrl)) return null
                currentUrl = nextUrl
                redirects++
            } else {
                return conn
            }
        }
        return null
    }

    val currentVersionName: String
        get() = BuildConfig.VERSION_NAME

    val currentVersionCode: Int
        get() = BuildConfig.VERSION_CODE

    fun findActivity(context: Context): Activity? {
        var current: Context? = context
        while (current is ContextWrapper) {
            if (current is Activity) {
                return current
            }
            current = current.baseContext
        }
        return null
    }

    fun getConfiguredRepoSlug(context: Context): String {
        val bakedRepo = BuildConfig.GITHUB_REPO.trim()
        if (bakedRepo.isNotBlank() && bakedRepo.contains("/")) {
            return bakedRepo
        }
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedOverride = prefs.getString(KEY_GITHUB_REPO_OVERRIDE, null)?.trim().orEmpty()
        if (savedOverride.isNotBlank() && savedOverride.contains("/")) {
            return savedOverride
        }
        return "DefinitelynotRylix/Aurora-Notes"
    }

    /**
     * Compares two semantic/numeric version strings (e.g. "v1.3.30" vs "1.3.29").
     * Returns > 0 if [remoteVersion] > [localVersion], 0 if equal, < 0 if [remoteVersion] < [localVersion].
     */
    fun compareVersions(
        remoteVersion: String,
        localVersion: String,
        remoteRunNumber: Int? = null,
        localVersionCode: Int? = null
    ): Int {
        if (remoteRunNumber != null && remoteRunNumber > 0 && localVersionCode != null && localVersionCode > 100) {
            val remoteCode = 100 + remoteRunNumber
            if (remoteCode != localVersionCode) {
                return remoteCode.compareTo(localVersionCode)
            }
        }

        val cleanRemote = remoteVersion.trim().removePrefix("v").removePrefix("V")
        val cleanLocal = localVersion.trim().removePrefix("v").removePrefix("V")

        val remoteParts = cleanRemote.split(Regex("[^0-9]+")).filter { it.isNotEmpty() }.mapNotNull { it.toIntOrNull() }
        val localParts = cleanLocal.split(Regex("[^0-9]+")).filter { it.isNotEmpty() }.mapNotNull { it.toIntOrNull() }

        if (remoteParts.isEmpty() && localParts.isEmpty()) {
            return cleanRemote.compareTo(cleanLocal, ignoreCase = true)
        }

        if (remoteParts.size >= 3 && localParts.size >= 3 &&
            remoteParts[0] == localParts[0] &&
            remoteParts[1] == localParts[1] &&
            remoteParts[2] > 0 && localParts[2] > 0 &&
            remoteParts[2] != localParts[2]
        ) {
            return remoteParts[2].compareTo(localParts[2])
        }

        val maxLen = maxOf(remoteParts.size, localParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val l = localParts.getOrElse(i) { 0 }
            if (r != l) {
                return r.compareTo(l)
            }
        }
        return 0
    }

    private fun extractCiRunNumber(tag: String, releaseBody: String): Int? {
        val bodyMatch = Regex("""\(#(\d+)\)""").find(releaseBody)
        if (bodyMatch != null) {
            val parsed = bodyMatch.groupValues.getOrNull(1)?.toIntOrNull()
            if (parsed != null && parsed > 0) return parsed
        }
        val cleanTag = tag.trim().removePrefix("v").removePrefix("V")
        val parts = cleanTag.split(Regex("[^0-9]+")).filter { it.isNotEmpty() }.mapNotNull { it.toIntOrNull() }
        if (parts.size >= 3 && parts[2] > 0) {
            return parts[2]
        }
        return null
    }

    suspend fun scanForUpdate(context: Context, repoSlugOverride: String? = null): UpdateScanResult =
        withContext(Dispatchers.IO) {
            val repoSlug = (repoSlugOverride ?: getConfiguredRepoSlug(context))
                .trim()
                .removePrefix("https://github.com/")
                .removePrefix("http://github.com/")
                .trim('/')

            if (!REPO_SLUG_REGEX.matches(repoSlug) || repoSlug.contains("..")) {
                return@withContext UpdateScanResult.Error(
                    "Release update source is not available right now."
                )
            }

            try {
                val releaseObj = fetchLatestReleaseJson(repoSlug)
                    ?: return@withContext UpdateScanResult.Error(
                        "No published releases found on GitHub Releases."
                    )

                val rawTag = releaseObj.get("tag_name")?.asString?.trim().orEmpty()
                val releaseTitle = releaseObj.get("name")?.asString?.trim().takeUnless { it.isNullOrBlank() } ?: rawTag
                val releaseBody = releaseObj.get("body")?.asString?.trim().orEmpty()

                val remoteRunNum = extractCiRunNumber(rawTag, releaseBody)
                val rawCleanVersion = rawTag.removePrefix("v").removePrefix("V").ifBlank { "0.0.0" }
                val latestCleanVersion = if (remoteRunNum != null && rawCleanVersion.startsWith("1.2.")) {
                    "1.3.$remoteRunNum"
                } else {
                    rawCleanVersion
                }

                val cmp = compareVersions(
                    remoteVersion = latestCleanVersion,
                    localVersion = currentVersionName,
                    remoteRunNumber = remoteRunNum,
                    localVersionCode = currentVersionCode
                )

                val assetsArray: JsonArray? = releaseObj.getAsJsonArray("assets")
                var apkUrl = ""
                var apkName = "Aurora Notes.apk"
                var apkSize = 0L

                if (assetsArray != null) {
                    for (element: JsonElement in assetsArray) {
                        val assetObj = element.asJsonObject
                        val assetName = assetObj.get("name")?.asString.orEmpty()
                        val downloadUrl = assetObj.get("browser_download_url")?.asString.orEmpty()
                        if (assetName.endsWith(".apk", ignoreCase = true) &&
                            downloadUrl.isNotBlank() &&
                            isAllowedDownloadUrl(downloadUrl)
                        ) {
                            apkUrl = downloadUrl
                            apkName = assetName
                            apkSize = assetObj.get("size")?.asLong ?: 0L
                            break
                        }
                    }
                }

                if (cmp <= 0) {
                    return@withContext UpdateScanResult.UpToDate(
                        currentVersion = currentVersionName,
                        latestVersion = latestCleanVersion,
                        releaseTitle = releaseTitle
                    )
                }

                if (apkUrl.isBlank()) {
                    return@withContext UpdateScanResult.Error(
                        "Release v$latestCleanVersion was found on GitHub, but no .apk file is attached to its Assets yet."
                    )
                }

                UpdateScanResult.UpdateAvailable(
                    currentVersion = currentVersionName,
                    latestVersion = latestCleanVersion,
                    releaseTitle = releaseTitle,
                    releaseNotes = releaseBody,
                    apkDownloadUrl = apkUrl,
                    apkFileName = apkName,
                    apkSizeBytes = apkSize
                )
            } catch (e: Exception) {
                UpdateScanResult.Error(
                    "Could not reach GitHub Releases: ${e.localizedMessage ?: "Network error"}"
                )
            }
        }

    private fun hasApkAsset(releaseObj: JsonObject): Boolean {
        val assets = releaseObj.getAsJsonArray("assets") ?: return false
        for (el in assets) {
            if (!el.isJsonObject) continue
            val obj = el.asJsonObject
            val name = obj.get("name")?.asString.orEmpty()
            val url = obj.get("browser_download_url")?.asString.orEmpty()
            if (name.endsWith(".apk", ignoreCase = true) && url.isNotBlank()) {
                return true
            }
        }
        return false
    }

    private fun fetchLatestReleaseJson(repoSlug: String): JsonObject? {
        val candidates = mutableListOf<JsonObject>()
        val seenTags = mutableSetOf<String>()
        var lastErrorStatus: Int? = null

        fun addCandidate(obj: JsonObject) {
            val isDraft = obj.get("draft")?.asBoolean ?: false
            if (isDraft) return
            val tagKey = obj.get("tag_name")?.asString?.trim().orEmpty()
            if (tagKey.isNotEmpty() && !seenTags.add(tagKey)) return
            candidates.add(obj)
        }

        val latestConn = openVerifiedGitHubApiConnection("https://api.github.com/repos/$repoSlug/releases/latest")
        if (latestConn != null) {
            try {
                val code = latestConn.responseCode
                if (code in 200..299) {
                    val body = latestConn.inputStream.bufferedReader().use { it.readText() }
                    val parsed = JsonParser.parseString(body)
                    if (parsed.isJsonObject) {
                        addCandidate(parsed.asJsonObject)
                    }
                } else {
                    lastErrorStatus = code
                }
            } catch (_: Exception) {
            } finally {
                latestConn.disconnect()
            }
        }

        val listConn = openVerifiedGitHubApiConnection("https://api.github.com/repos/$repoSlug/releases?per_page=10")
        if (listConn != null) {
            try {
                val code = listConn.responseCode
                if (code in 200..299) {
                    val body = listConn.inputStream.bufferedReader().use { it.readText() }
                    val parsed = JsonParser.parseString(body)
                    if (parsed.isJsonArray) {
                        for (item in parsed.asJsonArray) {
                            if (item.isJsonObject) {
                                addCandidate(item.asJsonObject)
                            }
                        }
                    }
                } else {
                    lastErrorStatus = code
                }
            } catch (_: Exception) {
            } finally {
                listConn.disconnect()
            }
        }

        if (candidates.isEmpty()) {
            if (lastErrorStatus == 403 || lastErrorStatus == 429) {
                throw IllegalStateException("GitHub API rate limit reached (HTTP $lastErrorStatus). Please try again in a few minutes.")
            }
            return null
        }

        val withApk = candidates.filter { hasApkAsset(it) }
        val pool = if (withApk.isNotEmpty()) withApk else candidates

        return pool.maxWithOrNull { a, b ->
            val tagA = a.get("tag_name")?.asString.orEmpty()
            val bodyA = a.get("body")?.asString.orEmpty()
            val runA = extractCiRunNumber(tagA, bodyA)

            val tagB = b.get("tag_name")?.asString.orEmpty()
            val bodyB = b.get("body")?.asString.orEmpty()
            val runB = extractCiRunNumber(tagB, bodyB)

            compareVersions(
                remoteVersion = tagA,
                localVersion = tagB,
                remoteRunNumber = runA,
                localVersionCode = if (runB != null) 100 + runB else null
            )
        }
    }

    suspend fun downloadUpdateApk(
        context: Context,
        downloadUrl: String,
        onProgress: (Int) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val updatesDir = File(context.cacheDir, "apk_updates").apply {
                if (!exists()) mkdirs()
            }
            // Clear stale previous downloads before fetching new APK
            updatesDir.listFiles()?.forEach { existing ->
                runCatching { existing.delete() }
            }

            val partFile = File(updatesDir, "$UPDATE_APK_FILENAME.part")
            val targetFile = File(updatesDir, UPDATE_APK_FILENAME)

            var currentUrl = downloadUrl
            var redirectCount = 0
            var connection: HttpURLConnection? = null

            while (redirectCount < 8) {
                if (!isAllowedDownloadUrl(currentUrl)) {
                    return@withContext Result.failure(
                        IllegalStateException("Blocked update download from untrusted or insecure URL.")
                    )
                }
                val url = URL(currentUrl)
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    instanceFollowRedirects = false
                    connectTimeout = 15000
                    readTimeout = 30000
                    setRequestProperty("Accept", "application/octet-stream")
                    setRequestProperty("User-Agent", "AuroraNotes-Android-Updater/${BuildConfig.VERSION_NAME}")
                }
                conn.connect()
                val code = conn.responseCode
                if (code in 301..308) {
                    val location = conn.getHeaderField("Location")
                    conn.disconnect()
                    if (location.isNullOrBlank()) {
                        return@withContext Result.failure(
                            IllegalStateException("Redirect missing Location header while downloading APK")
                        )
                    }
                    val nextUrl = URL(url, location).toString()
                    if (!isAllowedDownloadUrl(nextUrl)) {
                        return@withContext Result.failure(
                            IllegalStateException("Blocked insecure or untrusted redirect while downloading APK.")
                        )
                    }
                    currentUrl = nextUrl
                    redirectCount++
                } else {
                    connection = conn
                    break
                }
            }

            val activeConn = connection
                ?: return@withContext Result.failure(IllegalStateException("Too many redirects while downloading APK"))

            if (activeConn.responseCode !in 200..299) {
                val errCode = activeConn.responseCode
                activeConn.disconnect()
                return@withContext Result.failure(
                    IllegalStateException("HTTP $errCode while downloading APK")
                )
            }

            val totalBytes = activeConn.contentLengthLong
            BufferedInputStream(activeConn.inputStream).use { input ->
                FileOutputStream(partFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    var downloadedBytes = 0L
                    var bytesRead: Int
                    var lastReportedPercent = -1

                    while (input.read(buffer).also { bytesRead = it } != -1) {
                        downloadedBytes += bytesRead
                        if (downloadedBytes > MAX_VALID_APK_BYTES) {
                            partFile.delete()
                            activeConn.disconnect()
                            return@withContext Result.failure(
                                IllegalStateException("Update file exceeded maximum allowed size.")
                            )
                        }
                        output.write(buffer, 0, bytesRead)
                        if (totalBytes > 0) {
                            val percent = ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100)
                            if (percent != lastReportedPercent) {
                                lastReportedPercent = percent
                                onProgress(percent)
                            }
                        }
                    }
                    output.flush()
                }
            }
            activeConn.disconnect()

            if (!partFile.exists() || partFile.length() < MIN_VALID_APK_BYTES) {
                partFile.delete()
                return@withContext Result.failure(
                    IllegalStateException("Downloaded update file is incomplete or corrupted.")
                )
            }

            if (targetFile.exists()) {
                targetFile.delete()
            }
            if (!partFile.renameTo(targetFile)) {
                partFile.copyTo(targetFile, overwrite = true)
                partFile.delete()
            }

            val validationError = validateDownloadedApk(context, targetFile)
            if (validationError != null) {
                targetFile.delete()
                return@withContext Result.failure(IllegalStateException(validationError))
            }

            onProgress(100)
            Result.success(targetFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun isZipArchiveFile(file: File): Boolean {
        if (!file.exists() || file.length() < 4) return false
        return runCatching {
            FileInputStream(file).use { fis ->
                val header = ByteArray(4)
                val read = fis.read(header)
                read == 4 &&
                    header[0] == 0x50.toByte() &&
                    header[1] == 0x4B.toByte() &&
                    header[2] == 0x03.toByte() &&
                    header[3] == 0x04.toByte()
            }
        }.getOrDefault(false)
    }

    @Suppress("DEPRECATION")
    private fun getArchivePackageInfo(context: Context, apkFile: File, flags: Int): PackageInfo? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageArchiveInfo(
                    apkFile.absolutePath,
                    PackageManager.PackageInfoFlags.of(flags.toLong())
                )
            } else {
                context.packageManager.getPackageArchiveInfo(apkFile.absolutePath, flags)
            }
        }.getOrNull()
    }

    @Suppress("DEPRECATION")
    private fun getInstalledPackageInfo(context: Context, flags: Int): PackageInfo? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(flags.toLong())
                )
            } else {
                context.packageManager.getPackageInfo(context.packageName, flags)
            }
        }.getOrNull()
    }

    fun validateDownloadedApk(context: Context, apkFile: File): String? {
        if (!apkFile.exists() || apkFile.length() < MIN_VALID_APK_BYTES) {
            return "Downloaded update APK is missing or incomplete."
        }
        if (!isZipArchiveFile(apkFile)) {
            return "Downloaded file is not a valid APK package."
        }
        val archiveInfo = getArchivePackageInfo(context, apkFile, 0)
            ?: return "Android could not read the downloaded APK package."
        if (archiveInfo.packageName != context.packageName) {
            return "Downloaded APK package (${archiveInfo.packageName}) does not match Aurora Notes."
        }
        return null
    }

    /**
     * Checks whether the downloaded APK shares a signing certificate with the currently installed app.
     * Returns false when upgrading from an older differently-signed debug build to the persistent release key.
     */
    @Suppress("DEPRECATION")
    fun checkInstalledSignatureMatches(context: Context, apkFile: File): Boolean? {
        return runCatching {
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                PackageManager.GET_SIGNATURES
            }
            val installedInfo = getInstalledPackageInfo(context, flags) ?: return null
            val archiveInfo = getArchivePackageInfo(context, apkFile, flags) ?: return null

            val installedDigests = extractSignerSha256Digests(installedInfo)
            val archiveDigests = extractSignerSha256Digests(archiveInfo)
            if (installedDigests.isEmpty() || archiveDigests.isEmpty()) {
                null
            } else {
                installedDigests.any { it in archiveDigests }
            }
        }.getOrNull()
    }

    @Suppress("DEPRECATION")
    private fun extractSignerSha256Digests(pkgInfo: PackageInfo): Set<String> {
        val rawSigners = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = pkgInfo.signingInfo
            if (signingInfo != null) {
                if (signingInfo.hasMultipleSigners()) {
                    signingInfo.apkContentsSigners
                } else {
                    signingInfo.signingCertificateHistory
                }
            } else {
                pkgInfo.signatures
            }
        } else {
            pkgInfo.signatures
        } ?: return emptySet()

        val md = MessageDigest.getInstance("SHA-256")
        return rawSigners.mapNotNull { sig ->
            runCatching {
                val digest = md.digest(sig.toByteArray())
                digest.joinToString(":") { b -> "%02X".format(b) }
            }.getOrNull()
        }.toSet()
    }

    fun canRequestPackageInstalls(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openUnknownSourcesSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val hostActivity = findActivity(context)
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                if (hostActivity == null) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            (hostActivity ?: context).startActivity(intent)
        }
    }

    /**
     * Launches Android's native system Package Installer dialog directly from the foreground Activity
     * via FileProvider ACTION_VIEW, avoiding Android 14+ Background Activity Launch blocks.
     */
    fun launchApkInstaller(context: Context, apkFile: File): InstallLaunchResult {
        val validationError = validateDownloadedApk(context, apkFile)
        if (validationError != null) {
            return InstallLaunchResult.Failed(validationError)
        }

        if (!canRequestPackageInstalls(context)) {
            openUnknownSourcesSettings(context)
            return InstallLaunchResult.NeedsInstallPermission
        }

        return try {
            val apkUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val hostActivity = findActivity(context)
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (hostActivity == null) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            (hostActivity ?: context).startActivity(installIntent)
            InstallLaunchResult.Launched
        } catch (e: Exception) {
            InstallLaunchResult.Failed(
                e.localizedMessage ?: "Unable to open the Android package installer."
            )
        }
    }
}
