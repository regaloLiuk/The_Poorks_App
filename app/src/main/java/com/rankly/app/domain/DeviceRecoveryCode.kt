package com.rankly.app.domain

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale

object DeviceRecoveryCode {
    private const val CODE_BYTES = 16
    private const val HEX = "0123456789ABCDEF"
    private val secureRandom = SecureRandom()

    fun generate(): String {
        val bytes = ByteArray(CODE_BYTES)
        secureRandom.nextBytes(bytes)
        val raw = buildString(bytes.size * 2) {
            bytes.forEach { byte ->
                val value = byte.toInt() and 0xff
                append(HEX[value ushr 4])
                append(HEX[value and 0x0f])
            }
        }
        return raw.chunked(4).joinToString("-")
    }

    fun hash(code: String): String? {
        val normalized = normalize(code) ?: return null
        val bytes = MessageDigest.getInstance("SHA-256").digest(normalized.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { byte ->
            val value = byte.toInt() and 0xff
            "${HEX[value ushr 4]}${HEX[value and 0x0f]}".lowercase(Locale.ROOT)
        }
    }

    private fun normalize(code: String): String? {
        val normalized = code.filterNot { it == '-' || it.isWhitespace() }.uppercase(Locale.ROOT)
        if (normalized.length != CODE_BYTES * 2 || normalized.any { it !in HEX }) return null
        return normalized
    }
}
