package com.nvllz.notifsy.backup

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.security.SecureRandom
import java.util.Arrays
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object BackupCrypto {

    private const val TAG = "BackupCrypto"
    private const val CRYPTO_PREFS = "backup_crypto"
    private const val KEYSTORE_ALIAS = "notifsy_backup_chain"

    const val PBKDF2_ITERATIONS = 600_000
    const val MAX_IMPORT_BYTES = 25_000_000

    private val MAGIC = "NOTIFSYENC".toByteArray(StandardCharsets.US_ASCII)
    private const val VERSION = 2
    private const val KDF_ID_PBKDF2_SHA256 = 1
    private const val DEK_ALGO_ID_AES_GCM = 1
    private const val MIN_PBKDF2_ITERATIONS = 100_000
    private const val MAX_PBKDF2_ITERATIONS = 2_000_000
    private const val MAX_HEADER_BYTES = 1024
    private const val SALT_SIZE = 16
    private const val IV_SIZE = 12
    private const val KEY_SIZE_BYTES = 32
    private const val GCM_TAG_BITS = 128
    private const val GCM_TAG_BYTES = GCM_TAG_BITS / 8
    private const val ENCODED_DEK_SIZE = IV_SIZE + KEY_SIZE_BYTES + GCM_TAG_BYTES
    private const val HEADER_BYTES = 2 + SALT_SIZE + 1 + 4 + 1 + 2 + ENCODED_DEK_SIZE

    private val AAD_DEK_WRAP = "notifsyenc/dek-wrap/pw".toByteArray(StandardCharsets.US_ASCII)
    private val AAD_KEK_WRAP = "notifsyenc/dek-wrap/keystore".toByteArray(StandardCharsets.US_ASCII)

    class InvalidEncryptionConfigException(message: String, cause: Throwable? = null) :
        IllegalStateException(message, cause)

    private class CryptoConfig(
        val salt: ByteArray,
        val iterations: Int,
        val encDek: ByteArray,
        val wrappedKek: ByteArray,
    )

    fun setBackupPassword(context: Context, password: CharArray) {
        val salt = random(SALT_SIZE)
        val dek = random(KEY_SIZE_BYTES)
        val kek = pbkdf2(password, salt, PBKDF2_ITERATIONS)
        val kekBytes = kek.encoded
        try {
            val encDek = gcmEncryptSoftware(kek, dek, AAD_DEK_WRAP)
            val wrappedKek = gcmEncryptKeystore(createOrGetKeystoreKey(), kekBytes, AAD_KEK_WRAP)
            val written = cryptoPrefs(context).edit()
                .putString("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
                .putString("iterations", PBKDF2_ITERATIONS.toString())
                .putString("enc_dek", Base64.encodeToString(encDek, Base64.NO_WRAP))
                .putString("wrapped_kek", Base64.encodeToString(wrappedKek, Base64.NO_WRAP))
                .commit()
            if (!written) error("Failed to persist backup encryption configuration")
        } finally {
            zero(kekBytes)
            zero(dek)
        }
        BackupPreferences(context).encrypted = true
    }

    fun clearBackupPassword(context: Context) {
        cryptoPrefs(context).edit().clear().apply()
        deleteKeystoreKey()
        BackupPreferences(context).encrypted = false
    }

    fun isLocalConfigHealthy(context: Context): Boolean = try {
        val config = loadConfig(context)
        zero(gcmUnwrapKek(context, config.wrappedKek))
        true
    } catch (_: Exception) {
        false
    }

    fun repairWithPassword(context: Context, password: CharArray): Boolean {
        val config = try {
            loadConfig(context)
        } catch (_: InvalidEncryptionConfigException) {
            return false
        }

        try {
            zero(gcmUnwrapKek(context, config.wrappedKek))
            return true
        } catch (_: Exception) {
        }

        var dekBytes: ByteArray? = null
        try {
            val kek = pbkdf2(password, config.salt, config.iterations)
            val kekBytes = kek.encoded
            try {
                dekBytes = gcmDecrypt(SecretKeySpec(kekBytes, "AES"), config.encDek, AAD_DEK_WRAP)
            } finally {
                zero(kekBytes)
            }

            val newSalt = random(SALT_SIZE)
            val newKek = pbkdf2(password, newSalt, PBKDF2_ITERATIONS)
            val newKekBytes = newKek.encoded
            var newEncDek: ByteArray? = null
            var newWrappedKek: ByteArray? = null
            try {
                newEncDek = gcmEncryptSoftware(newKek, dekBytes!!, AAD_DEK_WRAP)
                newWrappedKek = gcmEncryptKeystore(
                    recreatedKeystoreKey(),
                    newKekBytes,
                    AAD_KEK_WRAP,
                )
                val written = cryptoPrefs(context).edit()
                    .putString("salt", Base64.encodeToString(newSalt, Base64.NO_WRAP))
                    .putString("iterations", PBKDF2_ITERATIONS.toString())
                    .putString("enc_dek", Base64.encodeToString(newEncDek, Base64.NO_WRAP))
                    .putString("wrapped_kek", Base64.encodeToString(newWrappedKek, Base64.NO_WRAP))
                    .commit()
                if (!written) error("Failed to persist backup encryption configuration")
                return true
            } finally {
                zero(newKekBytes)
                zero(newEncDek)
                zero(newWrappedKek)
            }
        } catch (failure: Exception) {
            Log.e(TAG, "Local backup encryption recovery failed", failure)
            return false
        } finally {
            zero(dekBytes)
        }
    }

    fun isEncryptedBackup(file: ByteArray?): Boolean {
        if (file == null || file.size < MAGIC.size + 1) return false
        return MAGIC.indices.all { file[it] == MAGIC[it] }
    }

    fun encryptBackup(context: Context, json: ByteArray): ByteArray {
        if (!BackupPreferences(context).encrypted) return json

        val config = loadConfig(context)
        var kekBytes: ByteArray? = null
        var dekBytes: ByteArray? = null
        try {
            kekBytes = gcmUnwrapKek(context, config.wrappedKek)
            dekBytes = gcmDecrypt(SecretKeySpec(kekBytes!!, "AES"), config.encDek, AAD_DEK_WRAP)

            val header = ByteBuffer.allocate(HEADER_BYTES)
            header.putShort(SALT_SIZE.toShort())
            header.put(config.salt)
            header.put(KDF_ID_PBKDF2_SHA256.toByte())
            header.putInt(config.iterations)
            header.put(DEK_ALGO_ID_AES_GCM.toByte())
            header.putShort(ENCODED_DEK_SIZE.toShort())
            header.put(config.encDek)

            val headerBytes = header.array()
            val headerPrefix = ByteBuffer.allocate(MAGIC.size + 1 + 4)
                .put(MAGIC)
                .put(VERSION.toByte())
                .putInt(headerBytes.size)
                .array()

            val aad = headerPrefix + headerBytes

            val payloadIv = random(IV_SIZE)
            val payloadCipher = Cipher.getInstance("AES/GCM/NoPadding")
            payloadCipher.init(
                Cipher.ENCRYPT_MODE,
                SecretKeySpec(dekBytes!!, "AES"),
                GCMParameterSpec(GCM_TAG_BITS, payloadIv),
            )
            payloadCipher.updateAAD(aad)
            val payloadCt = payloadCipher.doFinal(json)

            return ByteBuffer.allocate(
                headerPrefix.size + headerBytes.size + IV_SIZE + 4 + payloadCt.size,
            )
                .put(headerPrefix)
                .put(headerBytes)
                .put(payloadIv)
                .putInt(payloadCt.size)
                .put(payloadCt)
                .array()
        } finally {
            zero(kekBytes)
            zero(dekBytes)
        }
    }

    fun decryptBackup(file: ByteArray, password: CharArray): String {
        require(isEncryptedBackup(file)) { "Not an encrypted backup" }

        val buffer = ByteBuffer.wrap(file)
        buffer.position(MAGIC.size)
        val version = buffer.get().toInt()
        require(version == VERSION) { "Unsupported backup format version $version" }
        return decryptBackupV2(buffer, password)
    }

    private fun decryptBackupV2(buffer: ByteBuffer, password: CharArray): String {
        require(buffer.remaining() >= 4) { "Truncated backup header length" }
        val headerLength = buffer.getInt()
        require(headerLength > 0 && headerLength <= MAX_HEADER_BYTES) {
            "Invalid backup header length"
        }
        require(headerLength <= buffer.remaining()) {
            "Backup header length exceeds file size"
        }
        require(headerLength == HEADER_BYTES) { "Invalid backup header length" }

        val header = ByteArray(headerLength)
        buffer.get(header)

        val aad = ByteBuffer.allocate(MAGIC.size + 1 + 4 + headerLength)
            .put(MAGIC)
            .put(VERSION.toByte())
            .putInt(headerLength)
            .put(header)
            .array()

        val fields = ByteBuffer.wrap(header)
        val saltLength = fields.getShort().toInt() and 0xFFFF
        require(saltLength == SALT_SIZE) { "Invalid backup salt length" }
        require(fields.remaining() >= saltLength + 1 + 4 + 1 + 2 + ENCODED_DEK_SIZE) {
            "Truncated backup header"
        }

        val salt = ByteArray(saltLength)
        fields.get(salt)

        val kdfId = fields.get().toInt()
        require(kdfId == KDF_ID_PBKDF2_SHA256) { "Unsupported backup KDF" }
        val iterations = fields.getInt()
        require(iterations in MIN_PBKDF2_ITERATIONS..MAX_PBKDF2_ITERATIONS) {
            "Invalid backup KDF parameters"
        }
        require(fields.get().toInt() == DEK_ALGO_ID_AES_GCM) {
            "Unsupported backup DEK algorithm"
        }
        val encDekLength = fields.getShort().toInt() and 0xFFFF
        require(encDekLength == ENCODED_DEK_SIZE) { "Invalid backup encrypted DEK length" }
        val encDek = ByteArray(encDekLength)
        fields.get(encDek)
        require(fields.remaining() == 0) { "Unexpected bytes in backup header" }

        require(buffer.remaining() >= IV_SIZE + 4 + GCM_TAG_BYTES) {
            "Truncated backup payload header"
        }
        val payloadIv = ByteArray(IV_SIZE)
        buffer.get(payloadIv)
        val payloadLength = buffer.getInt()
        require(payloadLength >= GCM_TAG_BYTES) { "Invalid backup payload length" }
        require(payloadLength <= MAX_IMPORT_BYTES) { "Backup payload too large" }
        require(payloadLength <= buffer.remaining()) { "Backup payload length exceeds file size" }
        require(buffer.remaining() == payloadLength) { "Unexpected trailing bytes in backup" }
        val payloadCt = ByteArray(payloadLength)
        buffer.get(payloadCt)

        val kek = pbkdf2(password, salt, iterations)
        val dekBytes = gcmDecrypt(kek, encDek, AAD_DEK_WRAP)
        try {
            val json = gcmDecrypt(
                SecretKeySpec(dekBytes, "AES"),
                payloadCt,
                payloadIv,
                aad,
            )
            return String(json, StandardCharsets.UTF_8)
        } catch (corrupted: javax.crypto.AEADBadTagException) {
            throw IllegalArgumentException("Backup is corrupted or has been modified", corrupted)
        } finally {
            zero(dekBytes)
        }
    }

    private fun cryptoPrefs(context: Context): SharedPreferences =
        context.getSharedPreferences(CRYPTO_PREFS, Context.MODE_PRIVATE)

    private fun loadConfig(context: Context): CryptoConfig {
        val stored = cryptoPrefs(context).all
        val salt = stored["salt"] as? String
        val iterations = stored["iterations"] as? String
        val encDek = stored["enc_dek"] as? String
        val wrappedKek = stored["wrapped_kek"] as? String

        if (salt == null || encDek == null) {
            throw InvalidEncryptionConfigException("Backup encryption configuration is missing")
        }
        if (wrappedKek == null) {
            throw InvalidEncryptionConfigException("Local Keystore wrap is missing")
        }
        if (iterations == null) {
            throw InvalidEncryptionConfigException("Backup KDF iterations are missing")
        }

        val iterationsValue = iterations.toIntOrNull()
            ?: throw InvalidEncryptionConfigException("Invalid backup KDF iterations")
        val saltBytes = decode(salt)
        val encDekBytes = decode(encDek)
        val wrappedKekBytes = decode(wrappedKek)
        if (saltBytes.size != SALT_SIZE || encDekBytes.size != ENCODED_DEK_SIZE ||
            iterationsValue !in MIN_PBKDF2_ITERATIONS..MAX_PBKDF2_ITERATIONS
        ) {
            throw InvalidEncryptionConfigException("Invalid backup encryption configuration")
        }
        return CryptoConfig(saltBytes, iterationsValue, encDekBytes, wrappedKekBytes)
    }

    private fun decode(value: String): ByteArray {
        if (value.isEmpty()) throw InvalidEncryptionConfigException("Missing backup encryption value")
        return try {
            Base64.decode(value, Base64.NO_WRAP)
        } catch (failure: IllegalArgumentException) {
            throw InvalidEncryptionConfigException("Corrupt backup encryption value", failure)
        }
    }

    private fun gcmUnwrapKek(context: Context, wrapped: ByteArray): ByteArray = try {
        gcmDecrypt(keystoreKey(), wrapped, AAD_KEK_WRAP)
    } catch (tampered: javax.crypto.AEADBadTagException) {
        throw InvalidEncryptionConfigException(
            "Local Keystore key cannot unwrap the stored KEK",
            tampered,
        )
    }

    private fun keystoreKey(): SecretKey {
        val keyStore = androidKeyStore()
        if (!keyStore.containsAlias(KEYSTORE_ALIAS)) {
            throw InvalidEncryptionConfigException("Local Keystore key is missing")
        }
        return keyStore.getKey(KEYSTORE_ALIAS, null) as? SecretKey
            ?: throw InvalidEncryptionConfigException("Local Keystore key is unreadable")
    }

    private fun createOrGetKeystoreKey(): SecretKey {
        val keyStore = androidKeyStore()
        if (keyStore.containsAlias(KEYSTORE_ALIAS)) {
            (keyStore.getKey(KEYSTORE_ALIAS, null) as? SecretKey)?.let { return it }
        }
        return generateKeystoreKey()
    }

    private fun recreatedKeystoreKey(): SecretKey {
        val keyStore = androidKeyStore()
        if (keyStore.containsAlias(KEYSTORE_ALIAS)) keyStore.deleteEntry(KEYSTORE_ALIAS)
        return generateKeystoreKey()
    }

    private fun generateKeystoreKey(): SecretKey {
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                KEYSTORE_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(KEY_SIZE_BYTES * 8)
                .build(),
        )
        generator.generateKey()
        return keystoreKey()
    }

    private fun deleteKeystoreKey() {
        try {
            val keyStore = androidKeyStore()
            if (keyStore.containsAlias(KEYSTORE_ALIAS)) keyStore.deleteEntry(KEYSTORE_ALIAS)
        } catch (failure: Exception) {
            Log.e(TAG, "Failed to delete Keystore key", failure)
        }
    }

    private fun androidKeyStore(): KeyStore = KeyStore.getInstance("AndroidKeyStore").apply {
        load(null)
    }

    private fun pbkdf2(password: CharArray, salt: ByteArray, iterations: Int): SecretKey {
        val spec = PBEKeySpec(password, salt, iterations, KEY_SIZE_BYTES * 8)
        return try {
            val encoded = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(spec)
                .encoded
            SecretKeySpec(encoded, "AES")
        } finally {
            spec.clearPassword()
        }
    }

    private fun random(size: Int): ByteArray = ByteArray(size).also {
        SecureRandom().nextBytes(it)
    }

    private fun gcmEncryptSoftware(key: SecretKey, plaintext: ByteArray, aad: ByteArray): ByteArray =
        gcmEncryptSoftware(key, plaintext, random(IV_SIZE), aad)

    private fun gcmEncryptSoftware(
        key: SecretKey,
        plaintext: ByteArray,
        iv: ByteArray,
        aad: ByteArray,
    ): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.updateAAD(aad)
        return iv + cipher.doFinal(plaintext)
    }

    private fun gcmEncryptKeystore(key: SecretKey, plaintext: ByteArray, aad: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        cipher.updateAAD(aad)
        val iv = cipher.iv
        return iv + cipher.doFinal(plaintext)
    }

    private fun gcmDecrypt(key: SecretKey, ivAndCiphertext: ByteArray, aad: ByteArray): ByteArray {
        val buffer = ByteBuffer.wrap(ivAndCiphertext)
        if (buffer.remaining() < IV_SIZE + GCM_TAG_BYTES) {
            throw IllegalArgumentException("Encrypted blob too short")
        }
        val iv = ByteArray(IV_SIZE)
        buffer.get(iv)
        val ciphertext = ByteArray(buffer.remaining())
        buffer.get(ciphertext)
        return gcmDecrypt(key, ciphertext, iv, aad)
    }

    private fun gcmDecrypt(
        key: SecretKey,
        ciphertext: ByteArray,
        iv: ByteArray,
        aad: ByteArray,
    ): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.updateAAD(aad)
        return cipher.doFinal(ciphertext)
    }

    private fun zero(buffer: ByteArray?) {
        if (buffer != null) Arrays.fill(buffer, 0.toByte())
    }
}
