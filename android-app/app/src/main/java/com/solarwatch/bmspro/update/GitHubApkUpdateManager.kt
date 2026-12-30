package com.solarwatch.bmspro.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.content.FileProvider
import com.solarwatch.bmspro.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import kotlin.coroutines.coroutineContext
import java.io.File
import java.io.FileOutputStream
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.security.MessageDigest
import java.util.Locale
import javax.net.ssl.SSLException

data class ReleaseUpdateInfo(
    val versionName: String,
    val versionCode: Int,
    val tagName: String,
    val releaseTitle: String,
    val releaseNotes: String,
    val publishedAtIso: String,
    val apkDownloadUrl: String,
    val apkSizeBytes: Long = -1L,
    val sha256AssetUrl: String?,
    val sidecarSha256AssetUrl: String? = null,
    val expectedSha256: String? = null
)

sealed class UpdateCheckResult {
    data class UpdateAvailable(val release: ReleaseUpdateInfo) : UpdateCheckResult()
    data class UpToDate(
        val installedVersionName: String,
        val installedVersionCode: Int,
        val latestVersionName: String? = null,
        val latestVersionCode: Int? = null,
        val publishedAtIso: String? = null,
        val releaseNotes: String? = null
    ) : UpdateCheckResult()
    data class Unavailable(val reason: String) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

data class DownloadProgress(
    val downloadedBytes: Long,
    val totalBytes: Long,
    val percent: Int
)

sealed class UpdateDownloadResult {
    data class VerifiedReadyToInstall(
        val apkFile: File,
        val sha256Hex: String,
        val sizeBytes: Long,
        val versionCode: Int,
        val versionName: String
    ) : UpdateDownloadResult()
    data class Failed(val reason: String) : UpdateDownloadResult()
}

data class ReleaseDiagnosticResult(
    val allPassed: Boolean,
    val tagName: String,
    val checksumOk: Boolean,
    val packageOk: Boolean,
    val versionOk: Boolean,
    val certReport: CertVerificationReport?,
    val summaryText: String
)

/**
 * Pure-Kotlin helper containing release metadata parsing, security validation, and formatting.
 * Zero Android dependencies so every rule is unit-testable directly on the JVM.
 */
object ReleaseMetadataParser {
    const val OFFICIAL_REPO_SLUG = "sameernasir36859-wq/GIGAPOWERBMS"
    const val OFFICIAL_APK_FILENAME = "GIGAPOWERBMS.apk"
    const val CHECKSUMS_FILENAME = "SHA256SUMS.txt"
    const val SIDECAR_SHA256_FILENAME = "GIGAPOWERBMS.apk.sha256"
    const val MAX_APK_BYTES = 180L * 1024L * 1024L
    const val STORAGE_BUFFER_BYTES = 16L * 1024L * 1024L

    val ALLOWED_HOSTS: Set<String> = setOf(
        "api.github.com",
        "github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com"
    )

    private val VERSION_CODE_BODY_REGEX = Regex("""versionCode\s*=\s*(\d+)""")
    private val TAG_CODE_REGEX = Regex("""\+([0-9]+)$""")
    private val SHA256_BODY_REGEX = Regex("""SHA-?256[`*\s:=]+([a-fA-F0-9]{64})\b""", RegexOption.IGNORE_CASE)
    private val SHA256_HEX_REGEX = Regex("""\b([a-fA-F0-9]{64})\b""")
    private val REPO_SLUG_REGEX = Regex("""^[A-Za-z0-9._-]+/[A-Za-z0-9._-]+$""")

    fun isOfficialRepoSlug(slug: String?): Boolean {
        val clean = slug?.trim().orEmpty()
        return REPO_SLUG_REGEX.matches(clean) && clean.equals(OFFICIAL_REPO_SLUG, ignoreCase = true)
    }

    fun isAllowedHttpsUrl(rawUrl: String?, requireOfficialRepoPathOnGitHub: Boolean = true): Boolean {
        if (rawUrl.isNullOrBlank()) return false
        return try {
            val uri = URL(rawUrl.trim())
            if (!uri.protocol.equals("https", ignoreCase = true)) return false
            val host = uri.host.lowercase(Locale.US)
            if (host !in ALLOWED_HOSTS) return false
            if (requireOfficialRepoPathOnGitHub) {
                val path = uri.path.lowercase(Locale.US)
                when (host) {
                    "api.github.com" -> {
                        if (!path.startsWith("/repos/${OFFICIAL_REPO_SLUG.lowercase(Locale.US)}/")) {
                            return false
                        }
                    }
                    "github.com" -> {
                        if (!path.startsWith("/${OFFICIAL_REPO_SLUG.lowercase(Locale.US)}/releases/")) {
                            return false
                        }
                    }
                }
            }
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun isProductionRelease(isDraft: Boolean, isPrerelease: Boolean): Boolean {
        return !isDraft && !isPrerelease
    }

    fun extractVersionCode(tagName: String, releaseNotes: String): Int? {
        val fromBody = VERSION_CODE_BODY_REGEX.find(releaseNotes)?.groupValues?.getOrNull(1)?.toIntOrNull()
        val fromTag = TAG_CODE_REGEX.find(tagName.trim())?.groupValues?.getOrNull(1)?.toIntOrNull()
        // Reject contradictory metadata when both body and tag specify different positive codes.
        if (fromBody != null && fromBody > 0 && fromTag != null && fromTag > 0 && fromBody != fromTag) {
            return null
        }
        if (fromBody != null && fromBody > 0) return fromBody
        if (fromTag != null && fromTag > 0) return fromTag
        return null
    }

    fun extractVersionName(tagName: String, releaseTitle: String): String {
        val fromTag = tagName.trim().removePrefix("v").substringBefore("+").trim()
        if (fromTag.isNotEmpty()) return fromTag
        return releaseTitle.trim().ifEmpty { "Unknown" }
    }

    fun isNewerVersionCode(remoteVersionCode: Int, installedVersionCode: Int): Boolean {
        return remoteVersionCode > 0 && installedVersionCode > 0 && remoteVersionCode > installedVersionCode
    }

    fun extractSha256ForAsset(checksumText: String?, assetFileName: String = OFFICIAL_APK_FILENAME): String? {
        if (checksumText.isNullOrBlank()) return null
        val targetLower = assetFileName.lowercase(Locale.US)
        val lines = checksumText.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        for (line in lines) {
            if (line.lowercase(Locale.US).contains(targetLower)) {
                val match = SHA256_HEX_REGEX.find(line)?.groupValues?.getOrNull(1)
                if (match != null) return match.lowercase(Locale.US)
            }
        }
        // Accept a bare single-hash sidecar file only when the entire line is a 64-hex SHA-256 digest.
        if (lines.size == 1 && lines.first().matches(Regex("^[a-fA-F0-9]{64}$"))) {
            return lines.first().lowercase(Locale.US)
        }
        return null
    }

    fun extractSha256FromReleaseBody(releaseNotes: String?): String? {
        if (releaseNotes.isNullOrBlank()) return null
        return SHA256_BODY_REGEX.find(releaseNotes)?.groupValues?.getOrNull(1)?.lowercase(Locale.US)
    }

    fun sanitizeApkFileName(versionName: String, versionCode: Int): String {
        val cleanName = versionName.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "release" }
        return "GIGAPOWERBMS-v$cleanName-$versionCode.apk"
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 0L) return "Unknown size"
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1.0) {
            String.format(Locale.US, "%.1f MB", mb)
        } else {
            val kb = bytes / 1024.0
            String.format(Locale.US, "%.0f KB", kb)
        }
    }

    fun mapNetworkError(error: Throwable, contextLabel: String): String {
        return when (error) {
            is UnknownHostException -> "No internet connection. Unable to reach GitHub Releases."
            is ConnectException -> "No internet connection or GitHub API is unreachable."
            is SocketTimeoutException -> "GitHub API timed out while $contextLabel. Please retry."
            is InterruptedIOException -> "Connection interrupted while $contextLabel. Please retry."
            is SSLException -> "Secure HTTPS connection failed while $contextLabel."
            is SecurityException -> error.message ?: "Update security check blocked this request."
            else -> error.message?.takeIf { it.isNotBlank() } ?: "Unable to complete update ($contextLabel)."
        }
    }

    fun mapHttpStatusError(status: Int): String {
        return when (status) {
            403 -> "GitHub API rate limit reached (HTTP 403). Please try again later."
            404 -> "No published GIGAPOWERBMS release found on GitHub (HTTP 404)."
            429 -> "Too many requests to GitHub API (HTTP 429). Please retry shortly."
            in 500..599 -> "GitHub API is temporarily unavailable (HTTP $status). Please retry later."
            else -> "GitHub API returned an unexpected status (HTTP $status)."
        }
    }
}

/**
 * Failure-isolated GitHub Release APK Update Manager.
 *
 * Security & reliability guarantees:
 * - Restricts API and release asset downloads strictly to HTTPS and the official GIGAPOWERBMS repository.
 * - Rejects draft releases, prereleases, and malformed metadata.
 * - Compares Android versionCode numerically (never compares version names alphabetically).
 * - Requires a valid published SHA-256 checksum (`SHA256SUMS.txt`, `GIGAPOWERBMS.apk.sha256`, or release notes)
 *   and verifies the full downloaded APK digest before installation.
 * - Verifies downloaded byte completeness, available storage, package name, higher versionCode (prevents
 *   downgrades), and signing-certificate compatibility with the installed app.
 * - Confines temporary APK writes strictly inside `cacheDir/apk_updates/`.
 * - Never embeds GitHub tokens or modifies Firebase, BLE, gateway, or alarm state.
 */
class GitHubApkUpdateManager(private val context: Context) {

    companion object {
        private const val TAG = "GitHubApkUpdate"
        private const val CONNECT_TIMEOUT_MS = 10_000
        private const val READ_TIMEOUT_MS = 25_000
        const val UPDATES_SUBDIR = "apk_updates"
    }

    fun hasActiveNetwork(): Boolean {
        return runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return@runCatching false
            val network = cm.activeNetwork ?: return@runCatching false
            val caps = cm.getNetworkCapabilities(network) ?: return@runCatching false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        }.getOrDefault(false)
    }

    private fun openSafeConnection(
        rawUrl: String,
        accept: String
    ): HttpURLConnection {
        if (!ReleaseMetadataParser.isAllowedHttpsUrl(rawUrl, requireOfficialRepoPathOnGitHub = true)) {
            throw SecurityException("Blocked untrusted or non-HTTPS update URL.")
        }
        val conn = URL(rawUrl).openConnection() as HttpURLConnection
        conn.instanceFollowRedirects = false
        conn.connectTimeout = CONNECT_TIMEOUT_MS
        conn.readTimeout = READ_TIMEOUT_MS
        conn.setRequestProperty("Accept", accept)
        conn.setRequestProperty("User-Agent", "GIGAPOWERBMS-Android/${BuildConfig.VERSION_NAME}")
        conn.setRequestProperty("Cache-Control", "no-cache")
        return conn
    }

    private fun followGitHubRedirects(
        initialUrl: String,
        accept: String,
        maxHops: Int = 4
    ): HttpURLConnection {
        var currentUrl = initialUrl
        repeat(maxHops) {
            val conn = openSafeConnection(currentUrl, accept = accept)
            val code = conn.responseCode
            if (code in 301..308) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (!ReleaseMetadataParser.isAllowedHttpsUrl(location, requireOfficialRepoPathOnGitHub = true)) {
                    throw SecurityException("Update redirect rejected (unsupported host, repo, or scheme).")
                }
                currentUrl = location!!
            } else {
                return conn
            }
        }
        throw IllegalStateException("Too many redirects while contacting GitHub Releases.")
    }

    suspend fun checkLatestRelease(
        repoSlug: String = BuildConfig.GITHUB_REPO.ifBlank { ReleaseMetadataParser.OFFICIAL_REPO_SLUG }
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        if (!hasActiveNetwork()) {
            return@withContext UpdateCheckResult.Error(
                "No internet connection. Connect to Wi-Fi or mobile data to check for updates."
            )
        }
        if (!ReleaseMetadataParser.isOfficialRepoSlug(repoSlug)) {
            return@withContext UpdateCheckResult.Error(
                "Blocked update check: repository must be ${ReleaseMetadataParser.OFFICIAL_REPO_SLUG}."
            )
        }

        val apiUrl = "https://api.github.com/repos/${ReleaseMetadataParser.OFFICIAL_REPO_SLUG}/releases/latest"
        var conn: HttpURLConnection? = null
        try {
            conn = followGitHubRedirects(
                initialUrl = apiUrl,
                accept = "application/vnd.github+json"
            )
            val status = conn.responseCode
            if (status == 404) {
                return@withContext UpdateCheckResult.Unavailable(
                    ReleaseMetadataParser.mapHttpStatusError(status)
                )
            }
            if (status !in 200..299) {
                return@withContext UpdateCheckResult.Error(
                    ReleaseMetadataParser.mapHttpStatusError(status)
                )
            }

            val bodyText = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val json = JSONObject(bodyText)

            val isDraft = json.optBoolean("draft", false)
            val isPrerelease = json.optBoolean("prerelease", false)
            if (!ReleaseMetadataParser.isProductionRelease(isDraft, isPrerelease)) {
                return@withContext UpdateCheckResult.Unavailable(
                    "Latest GitHub release is a draft or prerelease and was skipped for safety."
                )
            }

            val tagName = json.optString("tag_name", "").trim()
            val releaseTitle = json.optString("name", tagName).trim()
            val releaseNotes = json.optString("body", "").trim()
            val publishedAt = json.optString("published_at", "").trim()

            if (tagName.isEmpty()) {
                return@withContext UpdateCheckResult.Error("Malformed release metadata: missing tag_name.")
            }

            val assets = json.optJSONArray("assets")
            var apkUrl: String? = null
            var apkSize = -1L
            var checksumsTxtUrl: String? = null
            var sidecarShaUrl: String? = null

            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name", "").trim()
                    val url = asset.optString("browser_download_url", "").trim()
                    if (!ReleaseMetadataParser.isAllowedHttpsUrl(url, requireOfficialRepoPathOnGitHub = true)) {
                        continue
                    }
                    when {
                        name.equals(ReleaseMetadataParser.OFFICIAL_APK_FILENAME, ignoreCase = true) -> {
                            apkUrl = url
                            apkSize = asset.optLong("size", -1L)
                        }
                        name.equals(ReleaseMetadataParser.CHECKSUMS_FILENAME, ignoreCase = true) -> {
                            checksumsTxtUrl = url
                        }
                        name.equals(ReleaseMetadataParser.SIDECAR_SHA256_FILENAME, ignoreCase = true) -> {
                            sidecarShaUrl = url
                        }
                    }
                }
            }

            if (apkUrl == null) {
                return@withContext UpdateCheckResult.Unavailable(
                    "Latest GitHub Release does not contain the official ${ReleaseMetadataParser.OFFICIAL_APK_FILENAME} asset."
                )
            }

            val remoteCode = ReleaseMetadataParser.extractVersionCode(tagName, releaseNotes)
                ?: return@withContext UpdateCheckResult.Error(
                    "Malformed release metadata: missing valid numeric versionCode."
                )

            val versionName = ReleaseMetadataParser.extractVersionName(tagName, releaseTitle)
            val bodySha = ReleaseMetadataParser.extractSha256FromReleaseBody(releaseNotes)

            if (!ReleaseMetadataParser.isNewerVersionCode(remoteCode, BuildConfig.VERSION_CODE)) {
                return@withContext UpdateCheckResult.UpToDate(
                    installedVersionName = BuildConfig.VERSION_NAME,
                    installedVersionCode = BuildConfig.VERSION_CODE,
                    latestVersionName = versionName,
                    latestVersionCode = remoteCode,
                    publishedAtIso = publishedAt,
                    releaseNotes = releaseNotes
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
                    apkSizeBytes = apkSize,
                    sha256AssetUrl = checksumsTxtUrl ?: sidecarShaUrl,
                    sidecarSha256AssetUrl = if (checksumsTxtUrl != null) sidecarShaUrl else null,
                    expectedSha256 = bodySha
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            UpdateCheckResult.Error(ReleaseMetadataParser.mapNetworkError(t, "checking for updates"))
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun downloadAndVerifyApk(
        release: ReleaseUpdateInfo,
        onProgress: ((DownloadProgress) -> Unit)? = null,
        onPhaseMessage: ((String) -> Unit)? = null
    ): UpdateDownloadResult = withContext(Dispatchers.IO) {
        if (!hasActiveNetwork()) {
            return@withContext UpdateDownloadResult.Failed(
                "No internet connection. Download cancelled."
            )
        }
        if (!ReleaseMetadataParser.isAllowedHttpsUrl(release.apkDownloadUrl, requireOfficialRepoPathOnGitHub = true)) {
            return@withContext UpdateDownloadResult.Failed(
                "Blocked APK download URL: not an official HTTPS GitHub release asset."
            )
        }
        if (!ReleaseMetadataParser.isNewerVersionCode(release.versionCode, BuildConfig.VERSION_CODE)) {
            return@withContext UpdateDownloadResult.Failed(
                "Refusing downgrade or same-version install (remote code ${release.versionCode} <= installed ${BuildConfig.VERSION_CODE})."
            )
        }

        val updatesDir = File(context.cacheDir, UPDATES_SUBDIR).apply { mkdirs() }
        val canonicalBase = updatesDir.canonicalPath + File.separator
        val safeFileName = ReleaseMetadataParser.sanitizeApkFileName(release.versionName, release.versionCode)
        val partFile = File(updatesDir, "$safeFileName.part")
        val verifyFile = File(updatesDir, "${safeFileName.removeSuffix(".apk")}.verify.apk")
        val targetFile = File(updatesDir, safeFileName)
        if (!partFile.canonicalPath.startsWith(canonicalBase) ||
            !verifyFile.canonicalPath.startsWith(canonicalBase) ||
            !targetFile.canonicalPath.startsWith(canonicalBase)
        ) {
            return@withContext UpdateDownloadResult.Failed("Invalid APK cache destination.")
        }

        onPhaseMessage?.invoke("Fetching SHA-256 release checksum…")
        val expectedSha = release.sha256AssetUrl?.let { fetchExpectedSha256(it) }
            ?: release.sidecarSha256AssetUrl?.let { fetchExpectedSha256(it) }
            ?: release.expectedSha256?.trim()?.lowercase(Locale.US)

        if (expectedSha.isNullOrBlank() || !expectedSha.matches(Regex("^[a-f0-9]{64}$"))) {
            return@withContext UpdateDownloadResult.Failed(
                "Invalid or missing SHA-256 checksum in release metadata. Refusing unverified APK installation."
            )
        }

        // Pre-check available storage before starting download.
        val estimatedSize = if (release.apkSizeBytes > 0L) release.apkSizeBytes else 16L * 1024L * 1024L
        if (updatesDir.usableSpace < estimatedSize + ReleaseMetadataParser.STORAGE_BUFFER_BYTES) {
            return@withContext UpdateDownloadResult.Failed(
                "Insufficient storage space to download and verify GIGAPOWERBMS.apk."
            )
        }

        var conn: HttpURLConnection? = null
        try {
            if (partFile.exists()) partFile.delete()
            if (verifyFile.exists()) verifyFile.delete()
            if (targetFile.exists()) targetFile.delete()

            onPhaseMessage?.invoke("Downloading ${ReleaseMetadataParser.OFFICIAL_APK_FILENAME}…")
            conn = followGitHubRedirects(
                initialUrl = release.apkDownloadUrl,
                accept = "application/octet-stream"
            )
            val status = conn.responseCode
            if (status !in 200..299) {
                return@withContext UpdateDownloadResult.Failed(
                    "APK download failed: ${ReleaseMetadataParser.mapHttpStatusError(status)}"
                )
            }

            val totalBytes = conn.contentLengthLong.takeIf { it > 0L } ?: release.apkSizeBytes
            if (totalBytes > ReleaseMetadataParser.MAX_APK_BYTES) {
                return@withContext UpdateDownloadResult.Failed("APK exceeds maximum permitted download size.")
            }
            if (totalBytes > 0L && updatesDir.usableSpace < totalBytes + ReleaseMetadataParser.STORAGE_BUFFER_BYTES) {
                return@withContext UpdateDownloadResult.Failed(
                    "Insufficient storage space (${ReleaseMetadataParser.formatBytes(totalBytes)} required)."
                )
            }

            val digest = MessageDigest.getInstance("SHA-256")
            var downloaded = 0L
            var lastReportedPct = -1
            conn.inputStream.use { input ->
                FileOutputStream(partFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        downloaded += read
                        if (downloaded > ReleaseMetadataParser.MAX_APK_BYTES) {
                            throw IllegalStateException("Downloaded APK exceeded safety size limit.")
                        }
                        digest.update(buffer, 0, read)
                        output.write(buffer, 0, read)
                        val pct = if (totalBytes > 0L) {
                            ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                        } else {
                            0
                        }
                        if (pct != lastReportedPct || downloaded == totalBytes) {
                            lastReportedPct = pct
                            onProgress?.invoke(DownloadProgress(downloaded, totalBytes, pct))
                        }
                    }
                    output.flush()
                }
            }

            if (downloaded <= 0L) {
                partFile.delete()
                return@withContext UpdateDownloadResult.Failed("Download interrupted: received empty APK file.")
            }
            if (totalBytes > 0L && downloaded != totalBytes) {
                partFile.delete()
                return@withContext UpdateDownloadResult.Failed(
                    "Download interrupted or incomplete (${ReleaseMetadataParser.formatBytes(downloaded)} of ${ReleaseMetadataParser.formatBytes(totalBytes)})."
                )
            }

            onPhaseMessage?.invoke("Verifying SHA-256 checksum, versionCode & signing certificate…")
            val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
            if (!actualSha.equals(expectedSha, ignoreCase = true)) {
                partFile.delete()
                return@withContext UpdateDownloadResult.Failed(
                    "Invalid SHA-256 checksum: downloaded APK integrity check failed and file was discarded."
                )
            }

            // Rename from .part to a genuine .apk extension before invoking PackageManager, because
            // some Android 10-15 PackageParser implementations fail to extract signing certificates
            // from files without an .apk suffix.
            if (verifyFile.exists()) verifyFile.delete()
            if (!partFile.renameTo(verifyFile)) {
                partFile.copyTo(verifyFile, overwrite = true)
                partFile.delete()
            }

            val identityFailure = verifyApkIdentityVersionAndSignature(
                apkFile = verifyFile,
                expectedVersionCode = release.versionCode
            )
            if (identityFailure != null) {
                verifyFile.delete()
                return@withContext UpdateDownloadResult.Failed(identityFailure)
            }

            if (!verifyFile.renameTo(targetFile)) {
                verifyFile.copyTo(targetFile, overwrite = true)
                verifyFile.delete()
            }

            UpdateDownloadResult.VerifiedReadyToInstall(
                apkFile = targetFile,
                sha256Hex = actualSha,
                sizeBytes = downloaded,
                versionCode = release.versionCode,
                versionName = release.versionName
            )
        } catch (ce: CancellationException) {
            partFile.delete()
            verifyFile.delete()
            targetFile.delete()
            throw ce
        } catch (t: Throwable) {
            partFile.delete()
            verifyFile.delete()
            targetFile.delete()
            UpdateDownloadResult.Failed(ReleaseMetadataParser.mapNetworkError(t, "downloading update"))
        } finally {
            conn?.disconnect()
        }
    }

    private fun fetchExpectedSha256(url: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = followGitHubRedirects(url, accept = "text/plain")
            if (conn.responseCode !in 200..299) return null
            val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            ReleaseMetadataParser.extractSha256ForAsset(text, ReleaseMetadataParser.OFFICIAL_APK_FILENAME)
        } catch (_: Throwable) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    /**
     * Read-only diagnostic helper: downloads an official GitHub release APK (e.g. `v1.1.0+4`) into
     * an isolated temp file inside `cacheDir/apk_updates/`, runs full SHA-256 checksum, package
     * identity, version metadata, and signing-certificate verification, returns the full safe
     * [CertVerificationReport], and ALWAYS deletes the temporary APK.
     *
     * Never attempts installation and never alters or bypasses production OTA checks.
     */
    suspend fun runReadOnlyReleaseDiagnostic(
        tagName: String = "v1.1.0+4",
        onStatus: ((String) -> Unit)? = null
    ): ReleaseDiagnosticResult = withContext(Dispatchers.IO) {
        val cleanTag = tagName.trim()
        if (!cleanTag.matches(Regex("^[A-Za-z0-9._+-]+$"))) {
            return@withContext ReleaseDiagnosticResult(
                allPassed = false,
                tagName = cleanTag,
                checksumOk = false,
                packageOk = false,
                versionOk = false,
                certReport = null,
                summaryText = "Diagnostic aborted: invalid release tag '$cleanTag'."
            )
        }
        if (!hasActiveNetwork()) {
            return@withContext ReleaseDiagnosticResult(
                allPassed = false,
                tagName = cleanTag,
                checksumOk = false,
                packageOk = false,
                versionOk = false,
                certReport = null,
                summaryText = "Diagnostic aborted: no internet connection."
            )
        }

        val updatesDir = File(context.cacheDir, UPDATES_SUBDIR).apply { mkdirs() }
        val canonicalBase = updatesDir.canonicalPath + File.separator
        val diagFile = File(updatesDir, "diag-${System.currentTimeMillis()}.verify.apk")
        if (!diagFile.canonicalPath.startsWith(canonicalBase)) {
            return@withContext ReleaseDiagnosticResult(
                allPassed = false,
                tagName = cleanTag,
                checksumOk = false,
                packageOk = false,
                versionOk = false,
                certReport = null,
                summaryText = "Diagnostic aborted: invalid cache destination."
            )
        }

        val encodedTag = cleanTag.replace("+", "%2B")
        val apiUrl = "https://api.github.com/repos/${ReleaseMetadataParser.OFFICIAL_REPO_SLUG}/releases/tags/$encodedTag"
        var metaConn: HttpURLConnection? = null
        var apkConn: HttpURLConnection? = null
        try {
            onStatus?.invoke("Fetching $cleanTag release metadata…")
            metaConn = followGitHubRedirects(apiUrl, accept = "application/vnd.github+json")
            val metaStatus = metaConn.responseCode
            if (metaStatus !in 200..299) {
                return@withContext ReleaseDiagnosticResult(
                    allPassed = false,
                    tagName = cleanTag,
                    checksumOk = false,
                    packageOk = false,
                    versionOk = false,
                    certReport = null,
                    summaryText = "Diagnostic failed: ${ReleaseMetadataParser.mapHttpStatusError(metaStatus)}"
                )
            }

            val json = JSONObject(metaConn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() })
            if (!ReleaseMetadataParser.isProductionRelease(json.optBoolean("draft", false), json.optBoolean("prerelease", false))) {
                return@withContext ReleaseDiagnosticResult(
                    allPassed = false,
                    tagName = cleanTag,
                    checksumOk = false,
                    packageOk = false,
                    versionOk = false,
                    certReport = null,
                    summaryText = "Diagnostic aborted: $cleanTag is a draft or prerelease."
                )
            }

            val releaseNotes = json.optString("body", "").trim()
            val expectedCode = ReleaseMetadataParser.extractVersionCode(cleanTag, releaseNotes)
            val assets = json.optJSONArray("assets")
            var apkUrl: String? = null
            var apkSize = -1L
            var checksumsTxtUrl: String? = null
            var sidecarShaUrl: String? = null

            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name", "").trim()
                    val url = asset.optString("browser_download_url", "").trim()
                    if (!ReleaseMetadataParser.isAllowedHttpsUrl(url, requireOfficialRepoPathOnGitHub = true)) continue
                    when {
                        name.equals(ReleaseMetadataParser.OFFICIAL_APK_FILENAME, ignoreCase = true) -> {
                            apkUrl = url
                            apkSize = asset.optLong("size", -1L)
                        }
                        name.equals(ReleaseMetadataParser.CHECKSUMS_FILENAME, ignoreCase = true) -> checksumsTxtUrl = url
                        name.equals(ReleaseMetadataParser.SIDECAR_SHA256_FILENAME, ignoreCase = true) -> sidecarShaUrl = url
                    }
                }
            }

            if (apkUrl == null) {
                return@withContext ReleaseDiagnosticResult(
                    allPassed = false,
                    tagName = cleanTag,
                    checksumOk = false,
                    packageOk = false,
                    versionOk = false,
                    certReport = null,
                    summaryText = "Diagnostic failed: $cleanTag does not contain ${ReleaseMetadataParser.OFFICIAL_APK_FILENAME}."
                )
            }

            onStatus?.invoke("Fetching $cleanTag SHA-256 checksum…")
            val expectedSha = checksumsTxtUrl?.let { fetchExpectedSha256(it) }
                ?: sidecarShaUrl?.let { fetchExpectedSha256(it) }
                ?: ReleaseMetadataParser.extractSha256FromReleaseBody(releaseNotes)

            if (expectedSha.isNullOrBlank() || !expectedSha.matches(Regex("^[a-f0-9]{64}$"))) {
                return@withContext ReleaseDiagnosticResult(
                    allPassed = false,
                    tagName = cleanTag,
                    checksumOk = false,
                    packageOk = false,
                    versionOk = false,
                    certReport = null,
                    summaryText = "Diagnostic failed: missing or invalid published SHA-256 checksum for $cleanTag."
                )
            }

            val estSize = if (apkSize > 0L) apkSize else 16L * 1024L * 1024L
            if (updatesDir.usableSpace < estSize + ReleaseMetadataParser.STORAGE_BUFFER_BYTES) {
                return@withContext ReleaseDiagnosticResult(
                    allPassed = false,
                    tagName = cleanTag,
                    checksumOk = false,
                    packageOk = false,
                    versionOk = false,
                    certReport = null,
                    summaryText = "Diagnostic aborted: insufficient storage space."
                )
            }

            onStatus?.invoke("Downloading $cleanTag APK for read-only verification…")
            apkConn = followGitHubRedirects(apkUrl, accept = "application/octet-stream")
            val apkStatus = apkConn.responseCode
            if (apkStatus !in 200..299) {
                return@withContext ReleaseDiagnosticResult(
                    allPassed = false,
                    tagName = cleanTag,
                    checksumOk = false,
                    packageOk = false,
                    versionOk = false,
                    certReport = null,
                    summaryText = "Diagnostic download failed: ${ReleaseMetadataParser.mapHttpStatusError(apkStatus)}"
                )
            }

            val totalBytes = apkConn.contentLengthLong.takeIf { it > 0L } ?: apkSize
            if (totalBytes > ReleaseMetadataParser.MAX_APK_BYTES) {
                return@withContext ReleaseDiagnosticResult(
                    allPassed = false,
                    tagName = cleanTag,
                    checksumOk = false,
                    packageOk = false,
                    versionOk = false,
                    certReport = null,
                    summaryText = "Diagnostic aborted: APK exceeds safety size limit."
                )
            }

            val digest = MessageDigest.getInstance("SHA-256")
            var downloaded = 0L
            var lastPct = -1
            apkConn.inputStream.use { input ->
                FileOutputStream(diagFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        downloaded += read
                        if (downloaded > ReleaseMetadataParser.MAX_APK_BYTES) {
                            throw IllegalStateException("Diagnostic APK exceeded safety size limit.")
                        }
                        digest.update(buffer, 0, read)
                        output.write(buffer, 0, read)
                        val pct = if (totalBytes > 0L) ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100) else 0
                        if (pct != lastPct && (pct % 10 == 0 || downloaded == totalBytes)) {
                            lastPct = pct
                            onStatus?.invoke("Downloading $cleanTag… $pct%")
                        }
                    }
                    output.flush()
                }
            }

            onStatus?.invoke("Running checksum, identity, version & cert verification…")
            val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
            val sizeOk = downloaded > 0L && (totalBytes <= 0L || downloaded == totalBytes)
            val checksumOk = sizeOk && actualSha.equals(expectedSha, ignoreCase = true)

            val pm = context.packageManager
            val archiveInfo = queryArchivePackageInfo(pm, diagFile.absolutePath, PackageManager.GET_SIGNING_CERTIFICATES)
                ?: queryArchivePackageInfo(pm, diagFile.absolutePath, 0)
            val installedInfo = queryInstalledPackageInfo(pm, context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)

            val actualPkg = archiveInfo?.packageName
            val packageOk = actualPkg == context.packageName

            val archiveCode = archiveInfo?.longVersionCode
            val installedCode = installedInfo?.longVersionCode
            val versionOk = archiveCode != null && (expectedCode == null || archiveCode == expectedCode.toLong())

            val certReport = if (archiveInfo != null && installedInfo != null) {
                val installedTrace = resolveInstalledCertTrace(pm, installedInfo)
                val archiveTrace = resolveArchiveCertTrace(pm, archiveInfo, diagFile)
                SigningCertificateVerifier.verifySignerDigestsDetailed(
                    installedTrace = installedTrace,
                    archiveTrace = archiveTrace
                )
            } else {
                null
            }

            val allPassed = checksumOk && packageOk && versionOk && (certReport?.isValid == true)
            val versionNote = when {
                archiveCode == null || installedCode == null -> "Unavailable"
                archiveCode == installedCode -> "same-version (install blocked by production OTA)"
                archiveCode < installedCode -> "older than installed (downgrade blocked)"
                else -> "newer than installed"
            }

            val reportText = buildString {
                append("BUILD 4 READ-ONLY DIAGNOSTIC — ").append(if (allPassed) "PASS" else "FAIL")
                append("\nInstall attempted: NO (temp APK deleted)")
                append("\nRelease Tag: ").append(cleanTag)
                append("\nBytes: ").append(downloaded).append(" / expected ").append(if (totalBytes > 0L) totalBytes else "unknown")
                append("\nSHA-256 Checksum: ").append(if (checksumOk) "PASS" else "FAIL")
                append("\n  Expected: ").append(expectedSha.lowercase(Locale.US))
                append("\n  Actual:   ").append(actualSha.lowercase(Locale.US))
                append("\nPackage Identity: ").append(if (packageOk) "PASS" else "FAIL")
                    .append(" (expected ").append(context.packageName)
                    .append(", got ").append(actualPkg ?: "null").append(")")
                append("\nVersion Metadata: ").append(if (versionOk) "PASS" else "FAIL")
                    .append(" (expectedCode=").append(expectedCode ?: "null")
                    .append(", archiveCode=").append(archiveCode ?: "null")
                    .append(", installedCode=").append(installedCode ?: "null")
                    .append(", ").append(versionNote).append(")")
                if (certReport != null) {
                    append("\n").append(SigningCertificateVerifier.formatDiagnosticReport(certReport))
                    val noteLine = certReport.userMessage?.lineSequence()
                        ?.firstOrNull { it.startsWith("Note:") }
                    if (!noteLine.isNullOrBlank()) {
                        append("\n").append(noteLine)
                    }
                } else {
                    append("\nCert Check: FAIL (unable to load PackageInfo for archive or installed app)")
                }
            }

            if (allPassed) {
                Log.i(TAG, reportText)
            } else {
                Log.w(TAG, reportText)
            }

            ReleaseDiagnosticResult(
                allPassed = allPassed,
                tagName = cleanTag,
                checksumOk = checksumOk,
                packageOk = packageOk,
                versionOk = versionOk,
                certReport = certReport,
                summaryText = reportText
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            val msg = "Diagnostic error: ${ReleaseMetadataParser.mapNetworkError(t, "running Build 4 diagnostic")}"
            Log.w(TAG, msg)
            ReleaseDiagnosticResult(
                allPassed = false,
                tagName = cleanTag,
                checksumOk = false,
                packageOk = false,
                versionOk = false,
                certReport = null,
                summaryText = msg
            )
        } finally {
            metaConn?.disconnect()
            apkConn?.disconnect()
            runCatching { if (diagFile.exists()) diagFile.delete() }
        }
    }

    private fun verifyApkIdentityVersionAndSignature(
        apkFile: File,
        expectedVersionCode: Int
    ): String? {
        if (!apkFile.exists() || !apkFile.canRead()) {
            return "Unable to read downloaded APK for verification."
        }
        val pm = context.packageManager
        val archiveInfo = queryArchivePackageInfo(pm, apkFile.absolutePath, PackageManager.GET_SIGNING_CERTIFICATES)
            ?: queryArchivePackageInfo(pm, apkFile.absolutePath, 0)
            ?: return "Downloaded file is not a valid Android APK package."

        if (archiveInfo.packageName != context.packageName) {
            return "Incorrect package identity: expected ${context.packageName}, got ${archiveInfo.packageName}."
        }

        val installedInfo = queryInstalledPackageInfo(pm, context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            ?: return "Unable to inspect installed application metadata."

        val installedVersionCode = installedInfo.longVersionCode
        val archiveVersionCode = archiveInfo.longVersionCode
        if (archiveVersionCode <= installedVersionCode) {
            return "Downgrade or duplicate blocked: APK versionCode $archiveVersionCode is not newer than installed $installedVersionCode."
        }
        if (archiveVersionCode != expectedVersionCode.toLong()) {
            return "APK versionCode mismatch: release metadata specified $expectedVersionCode, APK contains $archiveVersionCode."
        }

        val installedTrace = resolveInstalledCertTrace(pm, installedInfo)
        val archiveTrace = resolveArchiveCertTrace(pm, archiveInfo, apkFile)

        val report = SigningCertificateVerifier.verifySignerDigestsDetailed(
            installedTrace = installedTrace,
            archiveTrace = archiveTrace
        )

        if (report.isValid) {
            Log.i(
                TAG,
                "APK signing verification PASSED. pinnedSha256=${report.pinnedSha256} " +
                    "pinnedSha1=${report.pinnedSha1} " +
                    "installedSource=${installedTrace.sourceMethod} " +
                    "archiveSource=${archiveTrace.sourceMethod} " +
                    "v2v3Tried=${archiveTrace.v2v3FallbackAttempted}"
            )
            return null
        }

        Log.w(
            TAG,
            "APK signing verification FAILED [stage=${report.failureStage}]:\n${report.userMessage}"
        )
        return report.userMessage
    }

    private data class PackageInfoExtraction(
        val digests: Set<CertificateDigest>,
        val sourceMethod: String,
        val hasMultipleSigners: Boolean?
    )

    private fun resolveInstalledCertTrace(
        pm: PackageManager,
        primaryInfo: PackageInfo
    ): CertExtractionTrace {
        val fromPrimary = extractCertDigestsFromPackageInfo(primaryInfo, "GET_SIGNING_CERTIFICATES")
        if (fromPrimary.digests.isNotEmpty()) {
            return CertExtractionTrace(
                label = "Installed",
                digests = fromPrimary.digests,
                pmQuerySucceeded = true,
                sourceMethod = fromPrimary.sourceMethod,
                hasMultipleSigners = fromPrimary.hasMultipleSigners
            )
        }

        // Separate legacy GET_SIGNATURES query (avoids OEM flag-combination bugs).
        @Suppress("DEPRECATION")
        val legacyInfo = queryInstalledPackageInfo(pm, context.packageName, PackageManager.GET_SIGNATURES)
        if (legacyInfo != null) {
            val fromLegacy = extractCertDigestsFromPackageInfo(legacyInfo, "GET_SIGNATURES")
            if (fromLegacy.digests.isNotEmpty()) {
                return CertExtractionTrace(
                    label = "Installed",
                    digests = fromLegacy.digests,
                    pmQuerySucceeded = true,
                    sourceMethod = fromLegacy.sourceMethod,
                    hasMultipleSigners = fromPrimary.hasMultipleSigners
                )
            }
        }

        // Final cryptographic fallback against the installed base APK itself.
        val sourceApk = context.applicationInfo?.sourceDir?.takeIf { it.isNotBlank() }?.let { File(it) }
        val fallback = sourceApk?.let {
            SigningCertificateVerifier.extractVerifiedSignerCertsFromApkDetailed(it, Build.VERSION.SDK_INT)
        } ?: ApkBlockVerificationResult(emptyList(), "none", "source_apk_unavailable")
        val fallbackDigests = fallback.certs
            .map { der -> SigningCertificateVerifier.digestCertificateDer(der) }
            .toSet()

        return CertExtractionTrace(
            label = "Installed",
            digests = fallbackDigests,
            pmQuerySucceeded = legacyInfo != null,
            sourceMethod = if (fallbackDigests.isNotEmpty()) "v2v3Fallback:${fallback.schemeUsed}" else "none",
            hasMultipleSigners = fromPrimary.hasMultipleSigners,
            v2v3FallbackAttempted = true,
            v2v3FallbackResult = fallback.detail
        )
    }

    private fun resolveArchiveCertTrace(
        pm: PackageManager,
        primaryInfo: PackageInfo,
        apkFile: File
    ): CertExtractionTrace {
        val fromPrimary = extractCertDigestsFromPackageInfo(primaryInfo, "GET_SIGNING_CERTIFICATES")
        if (fromPrimary.digests.isNotEmpty()) {
            return CertExtractionTrace(
                label = "Archive",
                digests = fromPrimary.digests,
                pmQuerySucceeded = true,
                sourceMethod = fromPrimary.sourceMethod,
                hasMultipleSigners = fromPrimary.hasMultipleSigners
            )
        }

        // Separate legacy GET_SIGNATURES query for Android 10-15 ROMs where getPackageArchiveInfo
        // leaves signingInfo null when queried only with GET_SIGNING_CERTIFICATES.
        @Suppress("DEPRECATION")
        val legacyInfo = queryArchivePackageInfo(pm, apkFile.absolutePath, PackageManager.GET_SIGNATURES)
        if (legacyInfo != null) {
            val fromLegacy = extractCertDigestsFromPackageInfo(legacyInfo, "GET_SIGNATURES")
            if (fromLegacy.digests.isNotEmpty()) {
                return CertExtractionTrace(
                    label = "Archive",
                    digests = fromLegacy.digests,
                    pmQuerySucceeded = true,
                    sourceMethod = fromLegacy.sourceMethod,
                    hasMultipleSigners = fromPrimary.hasMultipleSigners
                )
            }
        }

        // Cryptographically verify APK Signature Scheme v3/v2 block directly (no unverified trust).
        val fallback = SigningCertificateVerifier.extractVerifiedSignerCertsFromApkDetailed(
            apkFile = apkFile,
            runtimeSdkInt = Build.VERSION.SDK_INT
        )
        val fallbackDigests = fallback.certs
            .map { der -> SigningCertificateVerifier.digestCertificateDer(der) }
            .toSet()

        return CertExtractionTrace(
            label = "Archive",
            digests = fallbackDigests,
            pmQuerySucceeded = legacyInfo != null,
            sourceMethod = if (fallbackDigests.isNotEmpty()) "v2v3Fallback:${fallback.schemeUsed}" else "none",
            hasMultipleSigners = fromPrimary.hasMultipleSigners,
            v2v3FallbackAttempted = true,
            v2v3FallbackResult = fallback.detail
        )
    }

    private fun extractCertDigestsFromPackageInfo(
        info: PackageInfo,
        queryLabel: String
    ): PackageInfoExtraction {
        val signingInfo = info.signingInfo
        if (signingInfo != null) {
            val isMulti = signingInfo.hasMultipleSigners()
            val activeSigners = signingInfo.apkContentsSigners
            val historySigners = if (!isMulti) signingInfo.signingCertificateHistory else null

            val (chosenSigners, chosenField) = when {
                isMulti -> activeSigners to "$queryLabel:apkContentsSigners"
                !activeSigners.isNullOrEmpty() -> activeSigners to "$queryLabel:apkContentsSigners"
                !historySigners.isNullOrEmpty() -> arrayOf(historySigners.last()) to "$queryLabel:signingCertificateHistory"
                else -> null to "$queryLabel:signingInfoEmpty"
            }

            val digests = chosenSigners
                ?.mapNotNull { sig ->
                    runCatching { SigningCertificateVerifier.digestCertificateDer(sig.toByteArray()) }.getOrNull()
                }
                ?.toSet()
                .orEmpty()
            if (digests.isNotEmpty()) {
                return PackageInfoExtraction(
                    digests = digests,
                    sourceMethod = chosenField,
                    hasMultipleSigners = isMulti
                )
            }
        }

        @Suppress("DEPRECATION")
        val legacyDigests = info.signatures
            ?.mapNotNull { sig ->
                runCatching { SigningCertificateVerifier.digestCertificateDer(sig.toByteArray()) }.getOrNull()
            }
            ?.toSet()
            .orEmpty()

        return PackageInfoExtraction(
            digests = legacyDigests,
            sourceMethod = if (legacyDigests.isNotEmpty()) "$queryLabel:signatures" else "$queryLabel:empty",
            hasMultipleSigners = signingInfo?.hasMultipleSigners()
        )
    }

    private fun queryArchivePackageInfo(
        pm: PackageManager,
        apkPath: String,
        flags: Int
    ): PackageInfo? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(apkPath, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(apkPath, flags)
            }
        }.getOrNull()
    }

    private fun queryInstalledPackageInfo(
        pm: PackageManager,
        packageName: String,
        flags: Int
    ): PackageInfo? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, flags)
            }
        }.getOrNull()
    }

    fun cleanupCacheDir(keepFileName: String? = null) {
        runCatching {
            val dir = File(context.cacheDir, UPDATES_SUBDIR)
            if (!dir.exists()) return
            dir.listFiles()?.forEach { file ->
                if (keepFileName == null || file.name != keepFileName) {
                    file.delete()
                }
            }
        }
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
