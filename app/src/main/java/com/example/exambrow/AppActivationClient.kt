package com.example.exambrow

import java.util.Locale

/**
 * Pure helper for building Supabase RPC verification payloads and parsing
 * responses from /rest/v1/rpc/verify_device_activation.
 */
object AppActivationClient {

    sealed class ActivationResult {
        data class Success(
            val deviceId: String,
            val activatedAt: String,
            val message: String
        ) : ActivationResult()

        data class Rejected(
            val status: String,
            val message: String
        ) : ActivationResult()

        data class ServerError(
            val code: String,
            val message: String
        ) : ActivationResult()
    }

    sealed class DeviceStatusResult {
        data class Active(
            val activatedAt: String,
            val deviceLabel: String
        ) : DeviceStatusResult()

        data class Revoked(
            val message: String
        ) : DeviceStatusResult()

        data class NotFound(
            val message: String
        ) : DeviceStatusResult()

        data class Error(
            val code: String,
            val message: String
        ) : DeviceStatusResult()
    }

    fun buildVerifyRpcUrl(supabaseUrl: String): String {
        return "${supabaseUrl.trim().trimEnd('/')}/rest/v1/rpc/verify_device_activation"
    }

    fun buildCheckStatusRpcUrl(supabaseUrl: String): String {
        return "${supabaseUrl.trim().trimEnd('/')}/rest/v1/rpc/check_device_status"
    }

    fun buildVerifyRequestJson(
        tokenCode: String,
        deviceId: String,
        deviceModel: String,
        appVersion: String
    ): String {
        val cleanToken = escapeJsonString(tokenCode.trim().uppercase(Locale.US))
        val cleanDevice = escapeJsonString(deviceId.trim())
        val cleanModel = escapeJsonString(deviceModel.trim())
        val cleanVersion = escapeJsonString(appVersion.trim().ifEmpty { "1.0" })
        return "{\"p_token\":\"$cleanToken\",\"p_device_id\":\"$cleanDevice\",\"p_device_model\":\"$cleanModel\",\"p_app_version\":\"$cleanVersion\"}"
    }

    fun buildCheckStatusRequestJson(deviceId: String): String {
        val cleanDevice = escapeJsonString(deviceId.trim())
        return "{\"p_device_id\":\"$cleanDevice\"}"
    }

    fun parseDeviceStatusResponse(rawResponse: String?): DeviceStatusResult {
        val trimmed = rawResponse?.trim().orEmpty()
        if (trimmed.isEmpty()) {
            return DeviceStatusResult.Error("EMPTY", "Respon status server kosong.")
        }

        val json = parseFlatOrNestedObject(trimmed)
            ?: return DeviceStatusResult.Error("INVALID_JSON", "Format JSON status perangkat tidak valid.")

        val pgCode = (json["code"] as? String)?.trim().orEmpty()
        if (pgCode == "PGRST202") {
            return DeviceStatusResult.Error(
                pgCode,
                "RPC check_device_status belum tersedia. Jalankan ulang supabase/schema.sql."
            )
        }

        val exists = json["exists"] as? Boolean
        val activated = json["activated"] as? Boolean
        val revoked = json["revoked"] as? Boolean
        val message = (json["message"] as? String)?.trim().orEmpty()

        return when {
            revoked == true -> DeviceStatusResult.Revoked(
                message.ifEmpty { "Perangkat ini diblokir oleh admin. Hubungi pengelola aplikasi." }
            )
            exists == false -> DeviceStatusResult.NotFound(
                message.ifEmpty { "Aktivasi perangkat ini telah dihapus/direset oleh admin." }
            )
            activated == true -> DeviceStatusResult.Active(
                activatedAt = (json["activated_at"] as? String)?.trim().orEmpty(),
                deviceLabel = (json["device_label"] as? String)?.trim().orEmpty()
            )
            else -> DeviceStatusResult.Error(
                pgCode.ifEmpty { "UNKNOWN" },
                message.ifEmpty { "Gagal membaca status perangkat." }
            )
        }
    }

    fun parseVerifyResponse(rawResponse: String?): ActivationResult {
        val trimmed = rawResponse?.trim().orEmpty()
        if (trimmed.isEmpty()) {
            return ActivationResult.ServerError("EMPTY", "Respon server kosong.")
        }

        val json = parseFlatOrNestedObject(trimmed)
            ?: return ActivationResult.ServerError("INVALID_JSON", "Format respon server tidak valid.")

        val pgCode = (json["code"] as? String)?.trim().orEmpty()
        if (pgCode == "PGRST202") {
            return ActivationResult.ServerError(
                pgCode,
                "Database verifikasi belum dikonfigurasi (RPC verify_device_activation tidak ditemukan)."
            )
        }

        val valid = json["valid"] as? Boolean
        val status = (json["status"] as? String)?.trim().orEmpty()
        val message = (json["message"] as? String)?.trim().orEmpty()

        if (valid == true) {
            val deviceId = (json["device_id"] as? String)?.trim().orEmpty()
            val activatedAt = (json["activated_at"] as? String)?.trim().orEmpty()
            return ActivationResult.Success(
                deviceId = deviceId,
                activatedAt = activatedAt,
                message = message.ifEmpty { "Perangkat berhasil diverifikasi permanen." }
            )
        }

        if (valid == false) {
            return ActivationResult.Rejected(
                status = status.ifEmpty { "rejected" },
                message = message.ifEmpty { "Kode verifikasi salah atau tidak aktif." }
            )
        }

        return ActivationResult.ServerError(
            pgCode.ifEmpty { "UNKNOWN" },
            message.ifEmpty { "Gagal memverifikasi kode awal." }
        )
    }

    fun formatShortDeviceId(deviceId: String): String {
        val clean = deviceId.trim().uppercase(Locale.US).replace("-", "")
        if (clean.length <= 8) return clean
        return "${clean.take(4)}-${clean.takeLast(4)}"
    }

    private fun escapeJsonString(value: String): String {
        val sb = StringBuilder(value.length + 8)
        for (ch in value) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> {
                    if (ch.code < 0x20) {
                        sb.append("\\u%04x".format(ch.code))
                    } else {
                        sb.append(ch)
                    }
                }
            }
        }
        return sb.toString()
    }

    internal fun parseFlatOrNestedObject(src: String): Map<String, Any?>? {
        var idx = 0
        fun skipWs() {
            while (idx < src.length && src[idx].isWhitespace()) idx++
        }

        fun readString(): String? {
            if (idx >= src.length || src[idx] != '"') return null
            idx++
            val sb = StringBuilder()
            while (idx < src.length) {
                val c = src[idx++]
                when (c) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (idx >= src.length) return null
                        when (val esc = src[idx++]) {
                            '"', '\\', '/' -> sb.append(esc)
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (idx + 4 > src.length) return null
                                val code = src.substring(idx, idx + 4).toIntOrNull(16) ?: return null
                                sb.append(code.toChar())
                                idx += 4
                            }
                            else -> return null
                        }
                    }
                    else -> sb.append(c)
                }
            }
            return null
        }

        fun readValue(): Any? {
            skipWs()
            if (idx >= src.length) return Unit
            return when (src[idx]) {
                '"' -> readString() ?: Unit
                't' -> if (src.regionMatches(idx, "true", 0, 4)) { idx += 4; true } else Unit
                'f' -> if (src.regionMatches(idx, "false", 0, 5)) { idx += 5; false } else Unit
                'n' -> if (src.regionMatches(idx, "null", 0, 4)) { idx += 4; null } else Unit
                '{', '[' -> {
                    val open = src[idx]
                    val close = if (open == '{') '}' else ']'
                    var depth = 0
                    var inStr = false
                    val start = idx
                    while (idx < src.length) {
                        val c = src[idx++]
                        if (c == '"' && (idx < 2 || src[idx - 2] != '\\')) inStr = !inStr
                        else if (!inStr && c == open) depth++
                        else if (!inStr && c == close) {
                            depth--
                            if (depth == 0) return src.substring(start, idx)
                        }
                    }
                    Unit
                }
                '-', in '0'..'9' -> {
                    val start = idx
                    while (idx < src.length && (src[idx].isDigit() || src[idx] in "-+.eE")) idx++
                    src.substring(start, idx)
                }
                else -> Unit
            }
        }

        skipWs()
        if (idx >= src.length || src[idx] != '{') return null
        idx++
        skipWs()
        val result = LinkedHashMap<String, Any?>()
        if (idx < src.length && src[idx] == '}') return result
        while (idx < src.length) {
            skipWs()
            val key = readString() ?: return null
            skipWs()
            if (idx >= src.length || src[idx] != ':') return null
            idx++
            val value = readValue()
            if (value === Unit) return null
            result[key] = value
            skipWs()
            if (idx >= src.length) return null
            when (src[idx]) {
                ',' -> idx++
                '}' -> return result
                else -> return null
            }
        }
        return null
    }
}
