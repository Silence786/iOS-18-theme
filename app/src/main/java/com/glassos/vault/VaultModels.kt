package com.glassos.vault

import kotlinx.serialization.Serializable
import java.security.MessageDigest
import java.security.SecureRandom

@Serializable
enum class VaultMediaType {
    PHOTO,
    VIDEO,
    AUDIO
}

@Serializable
data class VaultMediaEntry(
    val id: String,
    val type: VaultMediaType,
    val displayName: String,
    val mimeType: String,
    val fileName: String,
    val thumbFileName: String = "",
    val sizeBytes: Long = 0L,
    val durationMs: Long = 0L,
    val addedAtMs: Long = System.currentTimeMillis()
)

@Serializable
data class VaultIndex(
    val entries: List<VaultMediaEntry> = emptyList()
)

object VaultPinHasher {
    private const val PEPPER = "silence_vault_v1"

    fun generateSaltHex(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun isValidPinFormat(pin: String): Boolean {
        return pin.length == 4 && pin.all { it in '0'..'9' }
    }

    fun hashPin(pin: String, saltHex: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val input = "$saltHex:$pin:$PEPPER".toByteArray(Charsets.UTF_8)
        val hashed = digest.digest(input)
        return hashed.joinToString("") { "%02x".format(it) }
    }

    fun verifyPin(pin: String, saltHex: String, storedHash: String): Boolean {
        if (!isValidPinFormat(pin) || saltHex.isBlank() || storedHash.isBlank()) return false
        val candidate = hashPin(pin, saltHex)
        if (candidate.length != storedHash.length) return false
        var diff = 0
        for (i in candidate.indices) {
            diff = diff or (candidate[i].code xor storedHash[i].code)
        }
        return diff == 0
    }
}

@Serializable
enum class SpeedDialAction(val label: String) {
    CALL("Call"),
    WHATSAPP("WhatsApp"),
    SMS("SMS")
}

@Serializable
data class SpeedDialContact(
    val slotIndex: Int,
    val name: String,
    val phone: String,
    val action: SpeedDialAction = SpeedDialAction.CALL
) {
    val sanitizedDigits: String
        get() = buildString {
            val trimmed = phone.trim()
            trimmed.forEachIndexed { index, ch ->
                if (ch.isDigit() || (ch == '+' && index == 0)) append(ch)
            }
        }

    val initials: String
        get() = name.trim()
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.take(1).uppercase() }
            .ifBlank { "?" }
}

