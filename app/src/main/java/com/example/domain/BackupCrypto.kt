package com.example.domain

import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

@JsonClass(generateAdapter = true)
data class EncryptedBackupEnvelope(
    val ptbak: Int = 2,
    val iterations: Int = 30_000,
    val salt: String,
    val iv: String,
    val cipherText: String
)

object BackupCrypto {

    private val moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val adapter = moshi.adapter(EncryptedBackupEnvelope::class.java).indent("  ")

    fun isEncryptedEnvelope(raw: String): Boolean {
        val trimmed = raw.trim()
        return trimmed.startsWith("{") && trimmed.contains("\"ptbak\"") && trimmed.contains("\"cipherText\"")
    }

    fun encryptBackup(plainJson: String, passphrase: String): Result<String> = runCatching {
        require(passphrase.length >= 4) { "Passphrase must be at least 4 characters" }
        val rng = SecureRandom()
        val salt = ByteArray(16).also { rng.nextBytes(it) }
        val iv = ByteArray(12).also { rng.nextBytes(it) }
        val iterations = 30_000
        val key = deriveAesKey(passphrase, salt, iterations)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        val encrypted = cipher.doFinal(plainJson.toByteArray(Charsets.UTF_8))

        val envelope = EncryptedBackupEnvelope(
            ptbak = 2,
            iterations = iterations,
            salt = encodeBase64(salt),
            iv = encodeBase64(iv),
            cipherText = encodeBase64(encrypted)
        )
        adapter.toJson(envelope)
    }

    fun decryptBackup(rawEnvelope: String, passphrase: String): Result<String> = runCatching {
        require(passphrase.isNotEmpty()) { "Please enter your backup passphrase" }
        val envelope = adapter.fromJson(rawEnvelope)
            ?: throw IllegalArgumentException("Invalid encrypted PennyTrack backup file")
        val salt = decodeBase64(envelope.salt)
        val iv = decodeBase64(envelope.iv)
        val cipherBytes = decodeBase64(envelope.cipherText)
        val key = deriveAesKey(passphrase, salt, envelope.iterations.coerceIn(10_000, 100_000))

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        val plainBytes = try {
            cipher.doFinal(cipherBytes)
        } catch (_: Exception) {
            throw IllegalArgumentException("Incorrect passphrase or corrupted backup file")
        }
        plainBytes.toString(Charsets.UTF_8)
    }

    private fun deriveAesKey(passphrase: String, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, iterations, 256)
        return try {
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            val encoded = factory.generateSecret(spec).encoded
            SecretKeySpec(encoded, "AES")
        } finally {
            spec.clearPassword()
        }
    }

    private val base64Alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
    private val decodeLookup = IntArray(256) { -1 }.apply {
        base64Alphabet.forEachIndexed { index, c -> this[c.code] = index }
    }

    private fun encodeBase64(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        val out = StringBuilder(((bytes.size + 2) / 3) * 4)
        var i = 0
        while (i < bytes.size) {
            val b0 = bytes[i].toInt() and 0xFF
            val hasB1 = i + 1 < bytes.size
            val hasB2 = i + 2 < bytes.size
            val b1 = if (hasB1) bytes[i + 1].toInt() and 0xFF else 0
            val b2 = if (hasB2) bytes[i + 2].toInt() and 0xFF else 0
            val triple = (b0 shl 16) or (b1 shl 8) or b2

            out.append(base64Alphabet[(triple ushr 18) and 0x3F])
            out.append(base64Alphabet[(triple ushr 12) and 0x3F])
            out.append(if (hasB1) base64Alphabet[(triple ushr 6) and 0x3F] else '=')
            out.append(if (hasB2) base64Alphabet[triple and 0x3F] else '=')
            i += 3
        }
        return out.toString()
    }

    private fun decodeBase64(input: String): ByteArray {
        val clean = input.filter { !it.isWhitespace() }
        require(clean.length % 4 == 0) { "Invalid Base64 length" }
        if (clean.isEmpty()) return ByteArray(0)
        val padding = clean.takeLastWhile { it == '=' }.length
        require(padding <= 2) { "Invalid Base64 padding" }

        val outSize = (clean.length / 4) * 3 - padding
        val out = ByteArray(outSize)
        var outIdx = 0
        var i = 0
        while (i < clean.length) {
            val c0 = decodeChar(clean[i])
            val c1 = decodeChar(clean[i + 1])
            val c2 = if (clean[i + 2] == '=') 0 else decodeChar(clean[i + 2])
            val c3 = if (clean[i + 3] == '=') 0 else decodeChar(clean[i + 3])
            val triple = (c0 shl 18) or (c1 shl 12) or (c2 shl 6) or c3

            out[outIdx++] = ((triple ushr 16) and 0xFF).toByte()
            if (outIdx < outSize) out[outIdx++] = ((triple ushr 8) and 0xFF).toByte()
            if (outIdx < outSize) out[outIdx++] = (triple and 0xFF).toByte()
            i += 4
        }
        return out
    }

    private fun decodeChar(ch: Char): Int {
        val code = ch.code
        val value = if (code < 256) decodeLookup[code] else -1
        require(value >= 0) { "Invalid Base64 character: $ch" }
        return value
    }
}
