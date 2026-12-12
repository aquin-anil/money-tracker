package com.example.data.local

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import net.zetetic.database.sqlcipher.SQLiteDatabase
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

object DatabaseKeyManager {

    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val MASTER_KEY_ALIAS = "pennytrack_db_master_key"
    private const val KEY_FILE_NAME = "pt_db_key.bin"
    private const val FALLBACK_KEY_FILE_NAME = "pt_db_key_fallback.bin"
    private val SQLITE_HEADER = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)

    @Synchronized
    fun getOrCreateDatabasePassphrase(context: Context): ByteArray {
        val keystoreFile = File(context.filesDir, KEY_FILE_NAME)
        val hasAndroidKeyStore = runCatching {
            KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
            true
        }.getOrDefault(false)

        if (hasAndroidKeyStore) {
            runCatching {
                val masterKey = getOrCreateKeystoreSecretKey()
                if (keystoreFile.exists()) {
                    val raw = keystoreFile.readBytes()
                    if (raw.size > 16) {
                        val ivLen = raw[0].toInt() and 0xFF
                        if (ivLen in 12..16 && raw.size > 1 + ivLen) {
                            val iv = raw.copyOfRange(1, 1 + ivLen)
                            val cipherBytes = raw.copyOfRange(1 + ivLen, raw.size)
                            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                            cipher.init(Cipher.DECRYPT_MODE, masterKey, GCMParameterSpec(128, iv))
                            return cipher.doFinal(cipherBytes)
                        }
                    }
                }
                val newPassphrase = ByteArray(32).also { SecureRandom().nextBytes(it) }
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.ENCRYPT_MODE, masterKey)
                val iv = cipher.iv
                val encrypted = cipher.doFinal(newPassphrase)
                val packed = ByteArray(1 + iv.size + encrypted.size)
                packed[0] = iv.size.toByte()
                System.arraycopy(iv, 0, packed, 1, iv.size)
                System.arraycopy(encrypted, 0, packed, 1 + iv.size, encrypted.size)
                keystoreFile.writeBytes(packed)
                return newPassphrase
            }
        }

        // Robolectric / non-Keystore JVM test fallback (strictly app-private filesDir)
        val fallbackFile = File(context.filesDir, FALLBACK_KEY_FILE_NAME)
        if (fallbackFile.exists()) {
            val existing = fallbackFile.readBytes()
            if (existing.size == 32) return existing
        }
        val created = ByteArray(32).also { SecureRandom().nextBytes(it) }
        fallbackFile.writeBytes(created)
        return created
    }

    private fun getOrCreateKeystoreSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = keyStore.getKey(MASTER_KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            MASTER_KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    fun isPlaintextSqliteFile(file: File): Boolean {
        if (!file.exists() || file.length() < SQLITE_HEADER.size) return false
        val header = ByteArray(SQLITE_HEADER.size)
        file.inputStream().use { input ->
            val read = input.read(header)
            if (read < SQLITE_HEADER.size) return false
        }
        return header.contentEquals(SQLITE_HEADER)
    }

    @Synchronized
    fun ensureDatabaseEncryptedIfNeeded(context: Context, dbName: String, passphrase: ByteArray) {
        val dbFile = context.getDatabasePath(dbName)
        if (!dbFile.exists() || !isPlaintextSqliteFile(dbFile)) return

        val tempEncrypted = File(dbFile.parentFile, "$dbName.sqlcipher.tmp")
        if (tempEncrypted.exists()) tempEncrypted.delete()

        val hexKey = passphrase.joinToString("") { "%02x".format(it) }
        val plainDb = SQLiteDatabase.openDatabase(
            dbFile.absolutePath,
            ByteArray(0),
            null,
            SQLiteDatabase.OPEN_READWRITE,
            null
        )
        try {
            val escapedPath = tempEncrypted.absolutePath.replace("'", "''")
            plainDb.execSQL("ATTACH DATABASE '$escapedPath' AS encrypted KEY \"x'$hexKey'\";")
            plainDb.rawQuery("SELECT sqlcipher_export('encrypted');", null)?.use { cursor ->
                cursor.moveToFirst()
            }
            plainDb.execSQL("DETACH DATABASE encrypted;")
        } finally {
            plainDb.close()
        }

        if (tempEncrypted.exists() && tempEncrypted.length() > 0L) {
            File("${dbFile.absolutePath}-wal").delete()
            File("${dbFile.absolutePath}-shm").delete()
            File("${dbFile.absolutePath}-journal").delete()
            if (dbFile.delete()) {
                tempEncrypted.renameTo(dbFile)
            } else {
                tempEncrypted.copyTo(dbFile, overwrite = true)
                tempEncrypted.delete()
            }
        }
    }
}
