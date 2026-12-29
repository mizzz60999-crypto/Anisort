package com.example.data

import android.content.Context
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

enum class VaultLockType(val label: String) {
    NONE("Not Set"),
    PIN("PIN Lock"),
    PATTERN("Pattern Lock");

    companion object {
        fun fromName(raw: String?): VaultLockType =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

data class EncryptedVaultPayload(
    val encryptedPath: String,
    val saltBase64: String,
    val ivBase64: String,
    val sizeBytes: Long
)

/**
 * AES-256-GCM encryption engine for SortHide Vault.
 * Keys are derived solely from the user's PIN or 3×3 pattern using PBKDF2WithHmacSHA256.
 * No plaintext password or recovery backdoor is ever stored.
 */
class VaultCryptoManager(private val context: Context) {

    private val vaultDir: File
        get() = File(context.filesDir, "vault").apply { mkdirs() }

    private val tempDir: File
        get() = File(context.cacheDir, "vault_play").apply { mkdirs() }

    private val secureRandom = SecureRandom()

    fun generateSaltBase64(): String {
        val salt = ByteArray(SALT_BYTES)
        secureRandom.nextBytes(salt)
        return Base64.encodeToString(salt, Base64.NO_WRAP)
    }

    fun computeVerifierHash(secret: String, saltBase64: String): String {
        val keyBytes = deriveKeyBytes(secret, Base64.decode(saltBase64, Base64.NO_WRAP))
        val digest = MessageDigest.getInstance("SHA-256").digest(keyBytes)
        keyBytes.fill(0)
        return Base64.encodeToString(digest, Base64.NO_WRAP)
    }

    fun verifySecret(secret: String, saltBase64: String, expectedHashBase64: String): Boolean {
        if (secret.isBlank() || saltBase64.isBlank() || expectedHashBase64.isBlank()) return false
        return runCatching {
            val actual = computeVerifierHash(secret, saltBase64)
            MessageDigest.isEqual(
                Base64.decode(actual, Base64.NO_WRAP),
                Base64.decode(expectedHashBase64, Base64.NO_WRAP)
            )
        }.getOrDefault(false)
    }

    suspend fun encryptStreamToVault(
        inputStream: InputStream,
        secret: String
    ): Result<EncryptedVaultPayload> = withContext(Dispatchers.IO) {
        runCatching {
            val salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
            val iv = ByteArray(GCM_IV_BYTES).also { secureRandom.nextBytes(it) }
            val keySpec = deriveAesKey(secret, salt)

            val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, keySpec, GCMParameterSpec(GCM_TAG_BITS, iv))

            val outFile = File(vaultDir, "${UUID.randomUUID()}.ashide")
            var plainBytes = 0L
            try {
                FileOutputStream(outFile).use { fos ->
                    CipherOutputStream(fos, cipher).use { cos ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = inputStream.read(buffer)
                            if (read <= 0) break
                            cos.write(buffer, 0, read)
                            plainBytes += read
                        }
                        cos.flush()
                    }
                }
            } catch (e: Exception) {
                outFile.delete()
                throw e
            }
            EncryptedVaultPayload(
                encryptedPath = outFile.absolutePath,
                saltBase64 = Base64.encodeToString(salt, Base64.NO_WRAP),
                ivBase64 = Base64.encodeToString(iv, Base64.NO_WRAP),
                sizeBytes = plainBytes
            )
        }
    }

    suspend fun decryptToTempFile(
        item: VaultItemEntity,
        secret: String
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val ext = item.fileName.substringAfterLast('.', "mkv").lowercase()
                .replace(Regex("""[^a-z0-9]"""), "")
                .ifBlank { "mkv" }
            val tempFile = File(tempDir, "play_${item.id}_${System.currentTimeMillis()}.$ext")
            decryptItemToFile(item, secret, tempFile).getOrThrow()
            tempFile
        }
    }

    suspend fun decryptItemToFile(
        item: VaultItemEntity,
        secret: String,
        outputFile: File
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val src = File(item.encryptedPath)
            require(src.exists()) { "Encrypted vault file is missing" }
            val salt = Base64.decode(item.saltBase64, Base64.NO_WRAP)
            val iv = Base64.decode(item.ivBase64, Base64.NO_WRAP)
            val keySpec = deriveAesKey(secret, salt)
            val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, keySpec, GCMParameterSpec(GCM_TAG_BITS, iv))

            try {
                FileInputStream(src).use { fis ->
                    CipherInputStream(fis, cipher).use { cis ->
                        FileOutputStream(outputFile).use { fos ->
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                val read = cis.read(buffer)
                                if (read <= 0) break
                                fos.write(buffer, 0, read)
                            }
                            fos.flush()
                        }
                    }
                }
            } catch (e: Exception) {
                outputFile.delete()
                throw IllegalStateException("Could not decrypt file — wrong lock or corrupted file.", e)
            }
            outputFile
        }
    }

    fun deleteEncryptedFile(encryptedPath: String) {
        runCatching {
            val f = File(encryptedPath)
            if (f.exists()) f.delete()
        }
    }

    fun wipeTempFile(file: File?) {
        if (file == null) return
        runCatching {
            if (file.exists()) file.delete()
        }
    }

    fun wipeAllTempPlaybackFiles() {
        runCatching {
            tempDir.listFiles()?.forEach { runCatching { it.delete() } }
        }
    }

    fun wipeAllVaultFiles() {
        runCatching {
            vaultDir.listFiles()?.forEach { runCatching { it.delete() } }
            wipeAllTempPlaybackFiles()
        }
    }

    private fun deriveAesKey(secret: String, salt: ByteArray): SecretKeySpec {
        val raw = deriveKeyBytes(secret, salt)
        return try {
            SecretKeySpec(raw, "AES")
        } finally {
            raw.fill(0)
        }
    }

    private fun deriveKeyBytes(secret: String, salt: ByteArray): ByteArray {
        val chars = secret.toCharArray()
        val spec = PBEKeySpec(chars, salt, PBKDF2_ITERATIONS, KEY_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
            chars.fill('\u0000')
        }
    }

    companion object {
        private const val CIPHER_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val PBKDF2_ITERATIONS = 10_000
        private const val KEY_BITS = 256
        private const val SALT_BYTES = 16
        private const val GCM_IV_BYTES = 12
        private const val GCM_TAG_BITS = 128

        fun formatPatternSecret(nodes: List<Int>): String = nodes.joinToString("-")
    }
}
