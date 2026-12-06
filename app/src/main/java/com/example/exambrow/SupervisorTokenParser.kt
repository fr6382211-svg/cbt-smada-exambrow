package com.example.exambrow

import java.util.Locale

/**
 * Parses responses from http://piket.sman2tuban.sch.id/cbt/cek_token.php for both:
 * 1. POST password verification (verifikasiPasswordDatabase)
 * 2. GET ?action=get_token auto-fill (ambilTokenDariDatabase)
 *
 * Uses a zero-dependency pure-Kotlin JSON parser so behavior is identical on Android and
 * in pure JVM unit tests.
 */
object SupervisorTokenParser {

    sealed class VerificationResult {
        data object Valid : VerificationResult()
        data class Invalid(val message: String? = null) : VerificationResult()
        data class ParseError(val reason: String) : VerificationResult()
    }

    private val successTokens = setOf("success", "ok", "valid", "true", "1")
    private val failureTokens = setOf("error", "fail", "failed", "invalid", "wrong", "salah", "false", "0")
    private val invalidAutoFillTokens = setOf("error", "fail", "failed", "invalid", "null", "false", "empty", "none")

    fun parseVerificationResponse(rawResponse: String?): VerificationResult {
        val trimmed = rawResponse?.trim().orEmpty()
        if (trimmed.isEmpty()) {
            return VerificationResult.ParseError("Respon server kosong")
        }

        if (trimmed.startsWith("{")) {
            val json = MiniJsonParser.parseObject(trimmed)
                ?: return VerificationResult.ParseError("Format JSON tidak valid")

            val message = extractNonBlankString(json["message"])
                ?: extractNonBlankString(json["msg"])
                ?: extractNonBlankString(json["pesan"])

            val statusVal = json["status"]
            if (statusVal is Boolean) {
                return if (statusVal) VerificationResult.Valid else VerificationResult.Invalid(message)
            }
            val statusStr = extractNonBlankString(statusVal)?.lowercase(Locale.US)
            if (statusStr != null) {
                if (statusStr in successTokens) return VerificationResult.Valid
                if (statusStr in failureTokens) return VerificationResult.Invalid(message)
            }

            val validBool = extractBoolean(json["valid"]) ?: extractBoolean(json["success"])
            if (validBool != null) {
                return if (validBool) VerificationResult.Valid else VerificationResult.Invalid(message)
            }

            return VerificationResult.ParseError("Field status/valid tidak ditemukan pada JSON")
        }

        val normalized = trimmed.lowercase(Locale.US)
        return when {
            normalized in successTokens -> VerificationResult.Valid
            normalized in failureTokens -> VerificationResult.Invalid(trimmed)
            else -> VerificationResult.ParseError("Respon server tidak dikenali")
        }
    }

    fun parseFetchedToken(rawResponse: String?): String? {
        val trimmed = rawResponse?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        val lower = trimmed.lowercase(Locale.US)
        if (lower.startsWith("<!doctype") || lower.startsWith("<html") || lower.startsWith("<body")) {
            return null
        }

        if (trimmed.startsWith("{")) {
            val json = MiniJsonParser.parseObject(trimmed) ?: return null

            val statusVal = json["status"]
            if (statusVal is Boolean && !statusVal) return null
            val statusStr = extractNonBlankString(statusVal)?.lowercase(Locale.US)
            if (statusStr != null && statusStr in failureTokens) return null

            val directToken = extractTokenFromMap(json)
            if (directToken != null) return directToken

            val nestedData = json["data"]
            if (nestedData is Map<*, *>) {
                @Suppress("UNCHECKED_CAST")
                val nestedToken = extractTokenFromMap(nestedData as Map<String, Any?>)
                if (nestedToken != null) return nestedToken
            } else {
                val dataStr = extractNonBlankString(nestedData)
                if (dataStr != null && dataStr.lowercase(Locale.US) !in invalidAutoFillTokens) {
                    return dataStr
                }
            }
            return null
        }

        if (trimmed.contains("\n") || trimmed.contains("<") || lower in invalidAutoFillTokens) {
            return null
        }
        return trimmed
    }

    private fun extractTokenFromMap(map: Map<String, Any?>): String? {
        val candidateKeys = listOf("token", "password", "kode", "code")
        for (key in candidateKeys) {
            val value = extractNonBlankString(map[key])
            if (value != null && value.lowercase(Locale.US) !in invalidAutoFillTokens) {
                return value
            }
        }
        return null
    }

    private fun extractNonBlankString(value: Any?): String? {
        return when (value) {
            is String -> value.trim().ifEmpty { null }
            is Number -> value.toString()
            else -> null
        }
    }

    private fun extractBoolean(value: Any?): Boolean? {
        return when (value) {
            is Boolean -> value
            is Number -> value.toInt() != 0
            is String -> when (value.trim().lowercase(Locale.US)) {
                "true", "1", "yes", "ok", "success" -> true
                "false", "0", "no", "error", "failed" -> false
                else -> null
            }
            else -> null
        }
    }

    private class MiniJsonParser(private val src: String) {
        private var idx = 0

        companion object {
            fun parseObject(input: String): Map<String, Any?>? {
                val parser = MiniJsonParser(input)
                parser.skipWhitespace()
                val result = parser.readObject() ?: return null
                parser.skipWhitespace()
                return if (parser.idx == parser.src.length) result else null
            }
        }

        private fun skipWhitespace() {
            while (idx < src.length && src[idx].isWhitespace()) idx++
        }

        private fun readValue(): Any? {
            skipWhitespace()
            if (idx >= src.length) return INVALID
            return when (src[idx]) {
                '{' -> readObject() ?: INVALID
                '[' -> readArray() ?: INVALID
                '"' -> readString() ?: INVALID
                't' -> if (consumeLiteral("true")) true else INVALID
                'f' -> if (consumeLiteral("false")) false else INVALID
                'n' -> if (consumeLiteral("null")) null else INVALID
                '-', in '0'..'9' -> readNumber() ?: INVALID
                else -> INVALID
            }
        }

        private fun readObject(): Map<String, Any?>? {
            if (idx >= src.length || src[idx] != '{') return null
            idx++
            skipWhitespace()
            val map = LinkedHashMap<String, Any?>()
            if (idx < src.length && src[idx] == '}') {
                idx++
                return map
            }
            while (idx < src.length) {
                skipWhitespace()
                val key = readString() ?: return null
                skipWhitespace()
                if (idx >= src.length || src[idx] != ':') return null
                idx++
                val value = readValue()
                if (value === INVALID) return null
                map[key] = value
                skipWhitespace()
                if (idx >= src.length) return null
                when (src[idx]) {
                    ',' -> idx++
                    '}' -> {
                        idx++
                        return map
                    }
                    else -> return null
                }
            }
            return null
        }

        private fun readArray(): List<Any?>? {
            if (idx >= src.length || src[idx] != '[') return null
            idx++
            skipWhitespace()
            val list = ArrayList<Any?>()
            if (idx < src.length && src[idx] == ']') {
                idx++
                return list
            }
            while (idx < src.length) {
                val value = readValue()
                if (value === INVALID) return null
                list.add(value)
                skipWhitespace()
                if (idx >= src.length) return null
                when (src[idx]) {
                    ',' -> idx++
                    ']' -> {
                        idx++
                        return list
                    }
                    else -> return null
                }
            }
            return null
        }

        private fun readString(): String? {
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
                                val hex = src.substring(idx, idx + 4)
                                val code = hex.toIntOrNull(16) ?: return null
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

        private fun readNumber(): Number? {
            val start = idx
            if (idx < src.length && src[idx] == '-') idx++
            while (idx < src.length && src[idx].isDigit()) idx++
            var isFloat = false
            if (idx < src.length && src[idx] == '.') {
                isFloat = true
                idx++
                while (idx < src.length && src[idx].isDigit()) idx++
            }
            if (idx < src.length && (src[idx] == 'e' || src[idx] == 'E')) {
                isFloat = true
                idx++
                if (idx < src.length && (src[idx] == '+' || src[idx] == '-')) idx++
                while (idx < src.length && src[idx].isDigit()) idx++
            }
            val token = src.substring(start, idx)
            return if (isFloat) token.toDoubleOrNull() else token.toLongOrNull()
        }

        private fun consumeLiteral(lit: String): Boolean {
            if (src.regionMatches(idx, lit, 0, lit.length)) {
                idx += lit.length
                return true
            }
            return false
        }

        private object INVALID
    }
}
