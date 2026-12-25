package com.privnote.app.core.data

import java.security.SecureRandom
import java.util.UUID

object Ids {
    private val random = SecureRandom()

    fun newId(now: Long = System.currentTimeMillis()): String {
        val bytes = ByteArray(16)
        random.nextBytes(bytes)
        bytes[0] = (now ushr 40).toByte()
        bytes[1] = (now ushr 32).toByte()
        bytes[2] = (now ushr 24).toByte()
        bytes[3] = (now ushr 16).toByte()
        bytes[4] = (now ushr 8).toByte()
        bytes[5] = now.toByte()
        bytes[6] = ((bytes[6].toInt() and 0x0F) or 0x70).toByte()
        bytes[8] = ((bytes[8].toInt() and 0x3F) or 0x80).toByte()
        val hex = bytes.joinToString("") { "%02x".format(it.toInt() and 0xFF) }
        return "${hex.substring(0, 8)}-${hex.substring(8, 12)}-${hex.substring(12, 16)}-${hex.substring(16, 20)}-${hex.substring(20)}"
    }

    fun idForPath(path: String): String = UUID.nameUUIDFromBytes(path.toByteArray(Charsets.UTF_8)).toString()
}
