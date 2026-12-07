package com.example.exambrow

import java.util.Locale

/**
 * Pure helper for building Supabase RPC URLs, parsing get_app_remote_config responses,
 * validating HTTP/HTTPS URLs, and evaluating optional vs mandatory in-app APK updates.
 */
object AppRemoteConfigClient {

    enum class UpdateRequirement {
        NONE,
        OPTIONAL,
        REQUIRED
    }

    data class RemoteConfig(
        val latestVersionCode: Long,
        val latestVersionName: String,
        val minSupportedVersionCode: Long,
        val apkDownloadUrl: String,
        val releaseNotes: String,
        val forceUpdate: Boolean,
        val cbtPortalUrl: String,
        val supervisorTokenUrl: String,
        val announcementText: String,
        val maintenanceMode: Boolean,
        val maintenanceMessage: String,
        val updatedAt: String
    )

    fun buildGetConfigRpcUrl(supabaseUrl: String): String {
        return "${supabaseUrl.trim().trimEnd('/')}/rest/v1/rpc/get_app_remote_config"
    }

    fun isSafeHttpUrl(url: String?): Boolean {
        val trimmed = url?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() }) return false
        val lower = trimmed.lowercase(Locale.US)
        val afterScheme = when {
            lower.startsWith("https://") -> trimmed.substring(8)
            lower.startsWith("http://") -> trimmed.substring(7)
            else -> return false
        }
        val hostPart = afterScheme.substringBefore('/').substringBefore('?').substringBefore('#')
        return hostPart.isNotEmpty() && !hostPart.startsWith('.') && !hostPart.startsWith(':')
    }

    fun resolveEffectiveUrl(remoteUrl: String?, fallbackUrl: String): String {
        val candidate = remoteUrl?.trim().orEmpty()
        return if (isSafeHttpUrl(candidate)) candidate else fallbackUrl.trim()
    }

    fun parseRemoteConfigResponse(
        rawResponse: String?,
        fallbackCbtUrl: String,
        fallbackTokenUrl: String,
        fallbackMaintenanceMessage: String = DEFAULT_MAINTENANCE_MESSAGE
    ): RemoteConfig? {
        val trimmed = rawResponse?.trim().orEmpty()
        if (trimmed.isEmpty()) return null

        val json = AppActivationClient.parseFlatOrNestedObject(trimmed) ?: return null
        val pgCode = (json["code"] as? String)?.trim().orEmpty()
        if (pgCode.isNotEmpty() && !json.containsKey("latest_version_code")) {
            return null
        }

        val latestCode = parsePositiveLong(json["latest_version_code"], default = 1L)
        val minCode = parsePositiveLong(json["min_supported_version_code"], default = 1L)
            .coerceAtMost(latestCode)
        val latestName = (json["latest_version_name"] as? String)?.trim().orEmpty().ifEmpty { "1.0" }
        val rawApkUrl = (json["apk_download_url"] as? String)?.trim().orEmpty()
        val safeApkUrl = if (isSafeHttpUrl(rawApkUrl)) rawApkUrl else ""
        val releaseNotes = (json["release_notes"] as? String)?.trim().orEmpty()
        val forceUpdate = json["force_update"] == true

        val cbtUrl = resolveEffectiveUrl(json["cbt_portal_url"] as? String, fallbackCbtUrl)
        val tokenUrl = resolveEffectiveUrl(json["supervisor_token_url"] as? String, fallbackTokenUrl)
        val announcement = (json["announcement_text"] as? String)?.trim().orEmpty()
        val maintenanceMode = json["maintenance_mode"] == true
        val maintenanceMessage = (json["maintenance_message"] as? String)
            ?.trim()
            .orEmpty()
            .ifEmpty { fallbackMaintenanceMessage }
        val updatedAt = (json["updated_at"] as? String)?.trim().orEmpty()

        return RemoteConfig(
            latestVersionCode = latestCode,
            latestVersionName = latestName,
            minSupportedVersionCode = minCode,
            apkDownloadUrl = safeApkUrl,
            releaseNotes = releaseNotes,
            forceUpdate = forceUpdate,
            cbtPortalUrl = cbtUrl,
            supervisorTokenUrl = tokenUrl,
            announcementText = announcement,
            maintenanceMode = maintenanceMode,
            maintenanceMessage = maintenanceMessage,
            updatedAt = updatedAt
        )
    }

    fun evaluateUpdateRequirement(
        currentVersionCode: Long,
        config: RemoteConfig
    ): UpdateRequirement {
        if (!isSafeHttpUrl(config.apkDownloadUrl)) return UpdateRequirement.NONE
        if (config.latestVersionCode <= currentVersionCode) return UpdateRequirement.NONE
        return if (config.forceUpdate || currentVersionCode < config.minSupportedVersionCode) {
            UpdateRequirement.REQUIRED
        } else {
            UpdateRequirement.OPTIONAL
        }
    }

    fun isValidApkMagicHeader(headerBytes: ByteArray, length: Int): Boolean {
        return length >= 4 &&
            headerBytes[0] == 0x50.toByte() && // 'P'
            headerBytes[1] == 0x4B.toByte() && // 'K'
            headerBytes[2] == 0x03.toByte() &&
            headerBytes[3] == 0x04.toByte()
    }

    fun formatByteSize(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        return when {
            safe >= 1_048_576L -> String.format(Locale.US, "%.1f MB", safe / 1_048_576.0)
            safe >= 1_024L -> String.format(Locale.US, "%.0f KB", safe / 1_024.0)
            else -> "$safe B"
        }
    }

    private fun parsePositiveLong(raw: Any?, default: Long): Long {
        val parsed = when (raw) {
            is Number -> raw.toLong()
            is String -> raw.trim().toLongOrNull() ?: raw.trim().toDoubleOrNull()?.toLong()
            else -> null
        } ?: return default
        return if (parsed >= 1L) parsed else default
    }

    private const val DEFAULT_MAINTENANCE_MESSAGE =
        "Aplikasi CBT sedang dalam pemeliharaan. Silakan tunggu instruksi pengawas."
}
