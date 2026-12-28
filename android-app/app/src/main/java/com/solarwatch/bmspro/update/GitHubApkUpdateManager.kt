package com.solarwatch.bmspro.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.solarwatch.bmspro.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

data class ReleaseUpdateInfo(
    val versionName: String,
    val versionCode: Int,
    val tagName: String,
    val releaseTitle: String,
    val releaseNotes: String,
    val publishedAtIso: String,
    val apkDownloadUrl: String,
    val sha256AssetUrl: String?,
    val expectedSha256: String? = null
)

sealed class UpdateCheckResult {
    data class UpdateAvailable(val release: ReleaseUpdateInfo) : UpdateCheckResult()
    data class UpToDate(val installedVersionName: String, val installedVersionCode: Int) : UpdateCheckResult()
    data class Unavailable(val reason: String) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

sealed class UpdateDownloadResult {
    data class VerifiedReadyToInstall(val apkFile: File, val sha256Hex: String) : UpdateDownloadResult()
    data class Failed(val reason: String) : UpdateDownloadResult()
}

/**
 * Failure-isolated GitHub Release APK Update Manager.
 *
 * Security & reliability guarantees:
 * - Never bypasses Android package verification or unknown-source approval.
 * - Restricts downloads strictly to HTTPS GitHub release hosts.
 * - Verifies SHA-256 digest when sidecar checksum asset is published.
 * - Verifies downloaded APK package name matches `BuildConfig.APPLICATION_ID` (`com.solarwatch.bmspro`).
 * - Verifies downloaded APK signing certificate SHA-256 matches the currently installed app.
 * - Confines temporary APK writes strictly inside `cacheDir/apk_updates/`.
 * - Any network, GitHub, or parsing failure is returned cleanly without affecting BLE, gateway, Firebase, or alarms.
 */
class GitHubApkUpdateManager(private val context: Context) {

    companion object {
        private const val CONNECT_TIMEOUT_MS = 10_000
        private const val READ_TIMEOUT_MS = 20_000
        private const val MAX_APK_BYTES = 180L * 1024L * 1024L
        private const val UPDATES_SUBDIR = "apk_updates"
        private val ALLOWED_HOSTS = setOf(
            "api.github.com",
            "github.com",
            "objects.githubusercontent.com",
            "release-assets.githubusercontent.com"
        )
        private val VERSION_CODE_BODY_REGEX = Regex("""versionCode\s*=\s*(\d+)""")
        private val TAG_CODE_REGEX = Regex("""\+([0-9]+)$""")
        private val SHA256_HEX_REGEX = Regex("""\b([a-fA-F0-9]{64})\b""")
    }

    private fun isAllowedHttpsUrl(rawUrl: String): Boolean {
        return runCatching {
            val uri = URL(rawUrl)
            uri.protocol.equals("https", ignoreCase = true) &&
                ALLOWED_HOSTS.contains(uri.host.lowercase())
        }.getOrDefault(false)
    }

    private fun openSafeConnection(
        rawUrl: String,
        bearerToken: String? = null,
        accept: String = "application/vnd.github+json"
    ): HttpURLConnection {
        if (!isAllowedHttpsUrl(rawUrl)) {
            throw SecurityException("Blocked non-GitHub or insecure update URL.")
        }
        val conn = URL(rawUrl).openConnection() as HttpURLConnection
        conn.instanceFollowRedirects = false
        conn.connectTimeout = CONNECT_TIMEOUT_MS
        conn.readTimeout = READ_TIMEOUT_MS
        conn.setRequestProperty("Accept", accept)
        conn.setRequestProperty("User-Agent", "GIGAPOWERBMS-Android/${BuildConfig.VERSION_NAME}")
        if (!bearerToken.isNullOrBlank()) {
            conn.setRequestProperty("Authorization", "Bearer $bearerToken")
        }
        return conn
    }

    private fun followGitHubRedirects(
        initialUrl: String,
        bearerToken: String?,
        accept: String,
        maxHops: Int = 4
    ): HttpURLConnection {
        var currentUrl = initialUrl
        var includeAuth = !bearerToken.isNullOrBlank()
        repeat(maxHops) {
            val conn = openSafeConnection(
                currentUrl,
                bearerToken = if (includeAuth) bearerToken else null,
                accept = accept
            )
            val code = conn.responseCode
            if (code in 301..308) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank() || !isAllowedHttpsUrl(location)) {
                    throw SecurityException("Update redirect rejected (unsupported host or scheme).")
                }
                // Drop GitHub auth header when redirected to signed asset storage hosts.
                includeAuth = URL(location).host.equals("api.github.com", ignoreCase = true) &&
                    !bearerToken.isNullOrBlank()
                currentUrl = location
            } else {
                return conn
            }
        }
        throw IllegalStateException("Too many redirects while contacting GitHub Releases.")
    }

    suspend fun checkLatestRelease(
        repoSlug: String = BuildConfig.GITHUB_REPO,
        privateRepoToken: String? = null
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val cleanSlug = repoSlug.trim()
        if (cleanSlug.isEmpty() || !cleanSlug.matches(Regex("""^[A-Za-z0-9._-]+/[A-Za-z0-9._-]+$"""))) {
            return@withContext UpdateCheckResult.Unavailable(
                "GitHub repository slug is not configured for this build."
            )
        }

        val apiUrl = "https://api.github.com/repos/$cleanSlug/releases/latest"
        var conn: HttpURLConnection? = null
        try {
            conn = followGitHubRedirects(
                initialUrl = apiUrl,
                bearerToken = privateRepoToken,
                accept = "application/vnd.github+json"
            )
            val status = conn.responseCode
            if (status == 404) {
                return@withContext UpdateCheckResult.Unavailable(
                    "No published GitHub Release found (or repository is private without token)."
                )
            }
            if (status !in 200..299) {
                return@withContext UpdateCheckResult.Error("GitHub returned HTTP $status.")
            }

            val bodyText = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val json = JSONObject(bodyText)
            val tagName = json.optString("tag_name", "").trim()
            val releaseTitle = json.optString("name", tagName).trim()
            val releaseNotes = json.optString("body", "").trim()
            val publishedAt = json.optString("published_at", "").trim()

            val assets = json.optJSONArray("assets")
            var apkUrl: String? = null
            var shaUrl: String? = null
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name", "")
                    val url = asset.optString("browser_download_url", "")
                    if (!isAllowedHttpsUrl(url)) continue
                    if (apkUrl == null && name.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = url
                    } else if (shaUrl == null && name.endsWith(".sha256", ignoreCase = true)) {
                        shaUrl = url
                    }
                }
            }

            if (apkUrl == null) {
                return@withContext UpdateCheckResult.Unavailable(
                    "Latest GitHub Release does not attach a downloadable APK asset."
                )
            }

            val remoteCode = VERSION_CODE_BODY_REGEX.find(releaseNotes)?.groupValues?.get(1)?.toIntOrNull()
                ?: TAG_CODE_REGEX.find(tagName)?.groupValues?.get(1)?.toIntOrNull()
            if (remoteCode == null || remoteCode <= 0) {
                return@withContext UpdateCheckResult.Unavailable(
                    "Release metadata is missing a valid versionCode."
                )
            }

            val versionName = tagName.removePrefix("v").substringBefore("+").ifBlank { releaseTitle }
            if (remoteCode <= BuildConfig.VERSION_CODE) {
                return@withContext UpdateCheckResult.UpToDate(
                    installedVersionName = BuildConfig.VERSION_NAME,
                    installedVersionCode = BuildConfig.VERSION_CODE
                )
            }

            UpdateCheckResult.UpdateAvailable(
                ReleaseUpdateInfo(
                    versionName = versionName,
                    versionCode = remoteCode,
                    tagName = tagName,
                    releaseTitle = releaseTitle,
                    releaseNotes = releaseNotes,
                    publishedAtIso = publishedAt,
                    apkDownloadUrl = apkUrl,
                    sha256AssetUrl = shaUrl
                )
            )
        } catch (t: Throwable) {
            UpdateCheckResult.Error(t.message ?: "Unable to check GitHub Releases.")
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun downloadAndVerifyApk(
        release: ReleaseUpdateInfo,
        privateRepoToken: String? = null,
        onProgressPercent: ((Int) -> Unit)? = null
    ): UpdateDownloadResult = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, UPDATES_SUBDIR).apply { mkdirs() }
        val canonicalBase = updatesDir.canonicalPath + File.separator
        val safeFileName = "GIGAPOWERBMS-v${release.versionName.replace(Regex("[^A-Za-z0-9._-]"), "_")}-${release.versionCode}.apk"
        val targetFile = File(updatesDir, safeFileName)
        if (!targetFile.canonicalPath.startsWith(canonicalBase)) {
            return@withContext UpdateDownloadResult.Failed("Invalid APK cache destination.")
        }

        val expectedSha = release.expectedSha256?.trim()?.lowercase()
            ?: release.sha256AssetUrl?.let { fetchExpectedSha256(it, privateRepoToken) }

        var conn: HttpURLConnection? = null
        try {
            if (targetFile.exists()) targetFile.delete()
            conn = followGitHubRedirects(
                initialUrl = release.apkDownloadUrl,
                bearerToken = privateRepoToken,
                accept = "application/octet-stream"
            )
            val status = conn.responseCode
            if (status !in 200..299) {
                return@withContext UpdateDownloadResult.Failed("APK download failed with HTTP $status.")
            }

            val totalBytes = conn.contentLengthLong
            if (totalBytes > MAX_APK_BYTES) {
                return@withContext UpdateDownloadResult.Failed("APK exceeds maximum permitted download size.")
            }

            val digest = MessageDigest.getInstance("SHA-256")
            var downloaded = 0L
            conn.inputStream.use { input ->
                FileOutputStream(targetFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        downloaded += read
                        if (downloaded > MAX_APK_BYTES) {
                            throw IllegalStateException("Downloaded APK exceeded safety size limit.")
                        }
                        digest.update(buffer, 0, read)
                        output.write(buffer, 0, read)
                        if (totalBytes > 0) {
                            val pct = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                            onProgressPercent?.invoke(pct)
                        }
                    }
                }
            }

            val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
            if (!expectedSha.isNullOrBlank() && !actualSha.equals(expectedSha, ignoreCase = true)) {
                targetFile.delete()
                return@withContext UpdateDownloadResult.Failed(
                    "APK SHA-256 integrity verification failed. Download discarded."
                )
            }

            val identityFailure = verifyApkIdentityAndSignature(targetFile)
            if (identityFailure != null) {
                targetFile.delete()
                return@withContext UpdateDownloadResult.Failed(identityFailure)
            }

            UpdateDownloadResult.VerifiedReadyToInstall(targetFile, actualSha)
        } catch (t: Throwable) {
            targetFile.delete()
            UpdateDownloadResult.Failed(t.message ?: "APK download or verification failed.")
        } finally {
            conn?.disconnect()
        }
    }

    private fun fetchExpectedSha256(url: String, bearerToken: String?): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = followGitHubRedirects(url, bearerToken, "text/plain")
            if (conn.responseCode !in 200..299) return null
            val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            SHA256_HEX_REGEX.find(text)?.groupValues?.get(1)?.lowercase()
        } catch (_: Throwable) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun verifyApkIdentityAndSignature(apkFile: File): String? {
        val pm = context.packageManager
        val archiveFlags = PackageManager.GET_SIGNING_CERTIFICATES
        val archiveInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.PackageInfoFlags.of(archiveFlags.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageArchiveInfo(apkFile.absolutePath, archiveFlags)
        } ?: return "Downloaded file is not a valid Android APK package."

        if (archiveInfo.packageName != context.packageName) {
            return "Package identity mismatch: expected ${context.packageName}, got ${archiveInfo.packageName}."
        }

        val installedInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(archiveFlags.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(context.packageName, archiveFlags)
        }

        val installedCertHashes = installedInfo.signingInfo?.apkContentsSigners
            ?.map { sha256Hex(it.toByteArray()) }
            ?.toSet()
            .orEmpty()
        val archiveCertHashes = archiveInfo.signingInfo?.apkContentsSigners
            ?.map { sha256Hex(it.toByteArray()) }
            ?.toSet()
            .orEmpty()

        if (installedCertHashes.isEmpty() || archiveCertHashes.isEmpty()) {
            return "Unable to verify APK signing certificate."
        }
        if (installedCertHashes.intersect(archiveCertHashes).isEmpty()) {
            return "Signing certificate mismatch: refusing incompatible APK that could break upgrade/data preservation."
        }
        return null
    }

    private fun sha256Hex(bytes: ByteArray): String {
        return MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    }

    fun canRequestPackageInstalls(): Boolean {
        return context.packageManager.canRequestPackageInstalls()
    }

    fun buildInstallUnknownAppsSettingsIntent(): Intent {
        return Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun buildInstallApkIntent(verifiedApkFile: File): Intent {
        val contentUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            verifiedApkFile
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
