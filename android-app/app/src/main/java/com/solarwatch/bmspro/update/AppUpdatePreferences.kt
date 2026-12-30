package com.solarwatch.bmspro.update

import android.content.Context

/**
 * Isolated preferences strictly for the GitHub Releases app updater.
 * Stored in `gigapowerbms_update_prefs` — completely separate from Firebase Auth,
 * BMS/BLE configuration, Room offline cache, theme, and alarm preferences.
 */
class AppUpdatePreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isAutoCheckEnabled(): Boolean = prefs.getBoolean(KEY_AUTO_CHECK_ENABLED, true)

    fun setAutoCheckEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_CHECK_ENABLED, enabled).apply()
    }

    fun getLastCheckedAtMs(): Long = prefs.getLong(KEY_LAST_CHECKED_MS, 0L)

    fun getLastSuccessfulCheckAtMs(): Long = prefs.getLong(KEY_LAST_SUCCESS_MS, 0L)

    fun recordCheckAttempt(timestampMs: Long, succeeded: Boolean) {
        val editor = prefs.edit().putLong(KEY_LAST_CHECKED_MS, timestampMs)
        if (succeeded) {
            editor.putLong(KEY_LAST_SUCCESS_MS, timestampMs)
        }
        editor.apply()
    }

    fun getLastNotifiedVersionCode(): Int = prefs.getInt(KEY_LAST_NOTIFIED_VERSION_CODE, 0)

    fun setLastNotifiedVersionCode(versionCode: Int) {
        prefs.edit().putInt(KEY_LAST_NOTIFIED_VERSION_CODE, versionCode).apply()
    }

    fun saveCachedRelease(release: ReleaseUpdateInfo) {
        prefs.edit()
            .putString(KEY_CACHED_VERSION_NAME, release.versionName)
            .putInt(KEY_CACHED_VERSION_CODE, release.versionCode)
            .putString(KEY_CACHED_TAG, release.tagName)
            .putString(KEY_CACHED_TITLE, release.releaseTitle)
            .putString(KEY_CACHED_NOTES, release.releaseNotes)
            .putString(KEY_CACHED_PUBLISHED_AT, release.publishedAtIso)
            .putString(KEY_CACHED_APK_URL, release.apkDownloadUrl)
            .putLong(KEY_CACHED_APK_SIZE, release.apkSizeBytes)
            .putString(KEY_CACHED_SHA_URL, release.sha256AssetUrl)
            .putString(KEY_CACHED_SIDECAR_SHA_URL, release.sidecarSha256AssetUrl)
            .putString(KEY_CACHED_EXPECTED_SHA, release.expectedSha256)
            .apply()
    }

    fun loadCachedRelease(): ReleaseUpdateInfo? {
        val code = prefs.getInt(KEY_CACHED_VERSION_CODE, 0)
        val url = prefs.getString(KEY_CACHED_APK_URL, null)
        if (code <= 0 || url.isNullOrBlank()) return null
        return ReleaseUpdateInfo(
            versionName = prefs.getString(KEY_CACHED_VERSION_NAME, "").orEmpty(),
            versionCode = code,
            tagName = prefs.getString(KEY_CACHED_TAG, "").orEmpty(),
            releaseTitle = prefs.getString(KEY_CACHED_TITLE, "").orEmpty(),
            releaseNotes = prefs.getString(KEY_CACHED_NOTES, "").orEmpty(),
            publishedAtIso = prefs.getString(KEY_CACHED_PUBLISHED_AT, "").orEmpty(),
            apkDownloadUrl = url,
            apkSizeBytes = prefs.getLong(KEY_CACHED_APK_SIZE, -1L),
            sha256AssetUrl = prefs.getString(KEY_CACHED_SHA_URL, null),
            sidecarSha256AssetUrl = prefs.getString(KEY_CACHED_SIDECAR_SHA_URL, null),
            expectedSha256 = prefs.getString(KEY_CACHED_EXPECTED_SHA, null)
        )
    }

    fun clearCachedRelease() {
        prefs.edit()
            .remove(KEY_CACHED_VERSION_NAME)
            .remove(KEY_CACHED_VERSION_CODE)
            .remove(KEY_CACHED_TAG)
            .remove(KEY_CACHED_TITLE)
            .remove(KEY_CACHED_NOTES)
            .remove(KEY_CACHED_PUBLISHED_AT)
            .remove(KEY_CACHED_APK_URL)
            .remove(KEY_CACHED_APK_SIZE)
            .remove(KEY_CACHED_SHA_URL)
            .remove(KEY_CACHED_SIDECAR_SHA_URL)
            .remove(KEY_CACHED_EXPECTED_SHA)
            .apply()
    }

    companion object {
        const val PREFS_NAME = "gigapowerbms_update_prefs"
        const val AUTO_CHECK_COOLDOWN_MS = 30L * 60L * 1000L

        private const val KEY_AUTO_CHECK_ENABLED = "auto_check_enabled"
        private const val KEY_LAST_CHECKED_MS = "last_checked_ms"
        private const val KEY_LAST_SUCCESS_MS = "last_success_ms"
        private const val KEY_LAST_NOTIFIED_VERSION_CODE = "last_notified_version_code"

        private const val KEY_CACHED_VERSION_NAME = "cached_version_name"
        private const val KEY_CACHED_VERSION_CODE = "cached_version_code"
        private const val KEY_CACHED_TAG = "cached_tag"
        private const val KEY_CACHED_TITLE = "cached_title"
        private const val KEY_CACHED_NOTES = "cached_notes"
        private const val KEY_CACHED_PUBLISHED_AT = "cached_published_at"
        private const val KEY_CACHED_APK_URL = "cached_apk_url"
        private const val KEY_CACHED_APK_SIZE = "cached_apk_size"
        private const val KEY_CACHED_SHA_URL = "cached_sha_url"
        private const val KEY_CACHED_SIDECAR_SHA_URL = "cached_sidecar_sha_url"
        private const val KEY_CACHED_EXPECTED_SHA = "cached_expected_sha"
    }
}
