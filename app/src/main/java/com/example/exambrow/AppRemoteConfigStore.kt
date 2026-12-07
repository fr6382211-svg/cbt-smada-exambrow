package com.example.exambrow

import android.content.Context
import android.content.SharedPreferences

/**
 * Caches the latest fetched Supabase RemoteConfig locally so CBT URL / supervisor token URL
 * overrides remain available even on local-only school Wi-Fi without external internet.
 */
class AppRemoteConfigStore(context: Context) {

    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    fun save(config: AppRemoteConfigClient.RemoteConfig) {
        prefs.edit()
            .putLong(KEY_LATEST_VERSION_CODE, config.latestVersionCode)
            .putString(KEY_LATEST_VERSION_NAME, config.latestVersionName)
            .putLong(KEY_MIN_VERSION_CODE, config.minSupportedVersionCode)
            .putString(KEY_APK_DOWNLOAD_URL, config.apkDownloadUrl)
            .putString(KEY_RELEASE_NOTES, config.releaseNotes)
            .putBoolean(KEY_FORCE_UPDATE, config.forceUpdate)
            .putString(KEY_CBT_PORTAL_URL, config.cbtPortalUrl)
            .putString(KEY_SUPERVISOR_TOKEN_URL, config.supervisorTokenUrl)
            .putString(KEY_ANNOUNCEMENT_TEXT, config.announcementText)
            .putBoolean(KEY_MAINTENANCE_MODE, config.maintenanceMode)
            .putString(KEY_MAINTENANCE_MESSAGE, config.maintenanceMessage)
            .putString(KEY_UPDATED_AT, config.updatedAt)
            .apply()
    }

    fun load(
        fallbackCbtUrl: String,
        fallbackTokenUrl: String,
        fallbackMaintenanceMessage: String
    ): AppRemoteConfigClient.RemoteConfig {
        val latestCode = prefs.getLong(KEY_LATEST_VERSION_CODE, 1L).coerceAtLeast(1L)
        val minCode = prefs.getLong(KEY_MIN_VERSION_CODE, 1L).coerceIn(1L, latestCode)
        val rawApk = prefs.getString(KEY_APK_DOWNLOAD_URL, null).orEmpty()
        return AppRemoteConfigClient.RemoteConfig(
            latestVersionCode = latestCode,
            latestVersionName = prefs.getString(KEY_LATEST_VERSION_NAME, "1.0").orEmpty().ifBlank { "1.0" },
            minSupportedVersionCode = minCode,
            apkDownloadUrl = if (AppRemoteConfigClient.isSafeHttpUrl(rawApk)) rawApk else "",
            releaseNotes = prefs.getString(KEY_RELEASE_NOTES, "").orEmpty(),
            forceUpdate = prefs.getBoolean(KEY_FORCE_UPDATE, false),
            cbtPortalUrl = AppRemoteConfigClient.resolveEffectiveUrl(
                prefs.getString(KEY_CBT_PORTAL_URL, null),
                fallbackCbtUrl
            ),
            supervisorTokenUrl = AppRemoteConfigClient.resolveEffectiveUrl(
                prefs.getString(KEY_SUPERVISOR_TOKEN_URL, null),
                fallbackTokenUrl
            ),
            announcementText = prefs.getString(KEY_ANNOUNCEMENT_TEXT, "").orEmpty(),
            maintenanceMode = prefs.getBoolean(KEY_MAINTENANCE_MODE, false),
            maintenanceMessage = prefs.getString(KEY_MAINTENANCE_MESSAGE, fallbackMaintenanceMessage)
                .orEmpty()
                .ifBlank { fallbackMaintenanceMessage },
            updatedAt = prefs.getString(KEY_UPDATED_AT, "").orEmpty()
        )
    }

    companion object {
        private const val PREFS_NAME = "exam_remote_config_prefs"
        private const val KEY_LATEST_VERSION_CODE = "latest_version_code"
        private const val KEY_LATEST_VERSION_NAME = "latest_version_name"
        private const val KEY_MIN_VERSION_CODE = "min_supported_version_code"
        private const val KEY_APK_DOWNLOAD_URL = "apk_download_url"
        private const val KEY_RELEASE_NOTES = "release_notes"
        private const val KEY_FORCE_UPDATE = "force_update"
        private const val KEY_CBT_PORTAL_URL = "cbt_portal_url"
        private const val KEY_SUPERVISOR_TOKEN_URL = "supervisor_token_url"
        private const val KEY_ANNOUNCEMENT_TEXT = "announcement_text"
        private const val KEY_MAINTENANCE_MODE = "maintenance_mode"
        private const val KEY_MAINTENANCE_MESSAGE = "maintenance_message"
        private const val KEY_UPDATED_AT = "updated_at"
    }
}
