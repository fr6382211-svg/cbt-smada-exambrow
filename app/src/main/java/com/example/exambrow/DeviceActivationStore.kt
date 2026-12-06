package com.example.exambrow

import android.content.Context
import android.content.SharedPreferences
import java.security.MessageDigest
import java.util.UUID

/**
 * Persists one-time permanent device activation in SharedPreferences, cryptographically bound
 * to the device's unique identifier so transferring app preferences to another device will
 * not bypass initial verification. Also tracks real-time admin revocation (Blokir/Pulihkan).
 */
class DeviceActivationStore(context: Context) {

    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    fun isActivatedForDevice(deviceId: String): Boolean {
        val cleanId = deviceId.trim()
        if (cleanId.isEmpty()) return false
        if (isRevokedForDevice(cleanId)) return false

        val activated = prefs.getBoolean(KEY_IS_ACTIVATED, false)
        val storedDeviceId = prefs.getString(KEY_DEVICE_ID, null)?.trim().orEmpty()
        val storedToken = prefs.getString(KEY_TOKEN_CODE, null)?.trim().orEmpty()
        val storedAt = prefs.getString(KEY_ACTIVATED_AT, null)?.trim().orEmpty()
        val storedProof = prefs.getString(KEY_PROOF_HASH, null)?.trim().orEmpty()

        if (!activated || storedDeviceId != cleanId || storedToken.isEmpty()) {
            return false
        }
        val expectedProof = computeProof(cleanId, storedToken, storedAt)
        return storedProof == expectedProof
    }

    fun isRevokedForDevice(deviceId: String): Boolean {
        val cleanId = deviceId.trim()
        if (cleanId.isEmpty()) return false
        val revoked = prefs.getBoolean(KEY_IS_REVOKED, false)
        val storedDeviceId = prefs.getString(KEY_DEVICE_ID, null)?.trim().orEmpty()
        return revoked && storedDeviceId == cleanId
    }

    fun getRevokedReason(): String {
        return prefs.getString(KEY_REVOKED_REASON, null)?.trim().orEmpty()
    }

    fun setRevokedForDevice(deviceId: String, revoked: Boolean, reason: String = "") {
        val cleanId = deviceId.trim()
        if (cleanId.isEmpty()) return
        prefs.edit()
            .putString(KEY_DEVICE_ID, cleanId)
            .putBoolean(KEY_IS_REVOKED, revoked)
            .putString(KEY_REVOKED_REASON, if (revoked) reason.trim() else "")
            .apply()
    }

    fun saveActivation(deviceId: String, tokenCode: String, activatedAt: String) {
        val cleanId = deviceId.trim()
        val cleanToken = tokenCode.trim().uppercase()
        val cleanAt = activatedAt.trim().ifEmpty { System.currentTimeMillis().toString() }
        val proof = computeProof(cleanId, cleanToken, cleanAt)

        prefs.edit()
            .putBoolean(KEY_IS_ACTIVATED, true)
            .putBoolean(KEY_IS_REVOKED, false)
            .putString(KEY_REVOKED_REASON, "")
            .putString(KEY_DEVICE_ID, cleanId)
            .putString(KEY_TOKEN_CODE, cleanToken)
            .putString(KEY_ACTIVATED_AT, cleanAt)
            .putString(KEY_PROOF_HASH, proof)
            .apply()
    }

    fun clearActivation() {
        val fallbackId = prefs.getString(KEY_FALLBACK_UUID, null)
        prefs.edit()
            .clear()
            .apply {
                if (!fallbackId.isNullOrBlank()) {
                    putString(KEY_FALLBACK_UUID, fallbackId)
                }
            }
            .apply()
    }

    fun getOrCreateFallbackInstallId(): String {
        val existing = prefs.getString(KEY_FALLBACK_UUID, null)?.trim().orEmpty()
        if (existing.isNotEmpty()) return existing
        val generated = "INST-${UUID.randomUUID()}"
        prefs.edit().putString(KEY_FALLBACK_UUID, generated).apply()
        return generated
    }

    companion object {
        private const val PREFS_NAME = "exam_device_activation_prefs"
        private const val KEY_IS_ACTIVATED = "is_activated"
        private const val KEY_IS_REVOKED = "is_revoked"
        private const val KEY_REVOKED_REASON = "revoked_reason"
        private const val KEY_DEVICE_ID = "device_id"
        private const val KEY_TOKEN_CODE = "token_code"
        private const val KEY_ACTIVATED_AT = "activated_at"
        private const val KEY_PROOF_HASH = "proof_hash"
        private const val KEY_FALLBACK_UUID = "fallback_uuid"
        private const val PROOF_SALT = "SMADA_CBT_STANDALONE_ACTIVATION_V1"

        fun computeProof(deviceId: String, tokenCode: String, activatedAt: String): String {
            val payload = "${deviceId.trim()}|${tokenCode.trim().uppercase()}|${activatedAt.trim()}|$PROOF_SALT"
            val digest = MessageDigest.getInstance("SHA-256").digest(payload.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }
    }
}
