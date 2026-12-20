package com.example.comnhalacanh.data.auth

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import com.example.comnhalacanh.data.network.ApiClient
import java.io.File
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Secret-bearing session record; deliberately not a data class to avoid leaking tokens in toString(). */
class StoredSession(
    val refreshToken: String,
    val refreshExpiresAt: String,
    val userId: String? = null,
) {
    override fun toString(): String = "StoredSession(redacted)"
}

sealed interface TokenStoreRead {
    data object Empty : TokenStoreRead
    data class Found(val session: StoredSession) : TokenStoreRead
    data class Corrupted(val cause: Throwable? = null) : TokenStoreRead
}

interface TokenStore {
    fun load(): TokenStoreRead
    fun save(session: StoredSession): Boolean
    fun clear(): Boolean
}

private data class StoredSessionDto(
    val refreshToken: String,
    val refreshExpiresAt: String,
    val userId: String? = null,
)

/**
 * Stores only the refresh token (and its expiry/userId metadata) encrypted with an
 * Android Keystore AES-256-GCM key, written atomically into noBackupFilesDir.
 * Access tokens must remain strictly in RAM.
 */
class KeystoreTokenStore(
    private val sessionFile: File,
    private val keyAlias: String = DEFAULT_KEY_ALIAS,
) : TokenStore {
    private val adapter = ApiClient.moshi.adapter(StoredSessionDto::class.java)
    private val atomicFile = AtomicFile(sessionFile)
    private val lock = Any()

    constructor(context: Context) : this(
        sessionFile = File(context.noBackupFilesDir, SESSION_FILE_NAME),
    )

    override fun load(): TokenStoreRead = synchronized(lock) {
        if (!sessionFile.exists()) return TokenStoreRead.Empty
        return try {
            val raw = atomicFile.readFully()
            if (raw.size < 3 || raw[0] != FORMAT_VERSION) {
                clearLocked()
                return TokenStoreRead.Corrupted()
            }
            val ivLength = raw[1].toInt() and 0xFF
            if (ivLength <= 0 || raw.size <= 2 + ivLength) {
                clearLocked()
                return TokenStoreRead.Corrupted()
            }
            val iv = raw.copyOfRange(2, 2 + ivLength)
            val cipherBytes = raw.copyOfRange(2 + ivLength, raw.size)
            val key = getOrCreateKey()
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            val plain = cipher.doFinal(cipherBytes).toString(Charsets.UTF_8)
            val dto = adapter.fromJson(plain)
            if (dto == null || dto.refreshToken.isBlank() || dto.refreshExpiresAt.isBlank()) {
                clearLocked()
                return TokenStoreRead.Corrupted()
            }
            TokenStoreRead.Found(StoredSession(dto.refreshToken, dto.refreshExpiresAt, dto.userId))
        } catch (e: GeneralSecurityException) {
            deleteKeyBestEffort()
            clearLocked()
            TokenStoreRead.Corrupted(e)
        } catch (e: Exception) {
            clearLocked()
            TokenStoreRead.Corrupted(e)
        }
    }

    override fun save(session: StoredSession): Boolean = synchronized(lock) {
        if (session.refreshToken.isBlank() || session.refreshExpiresAt.isBlank()) return false
        var out: java.io.FileOutputStream? = null
        return try {
            sessionFile.parentFile?.mkdirs()
            val json = adapter.toJson(
                StoredSessionDto(
                    refreshToken = session.refreshToken,
                    refreshExpiresAt = session.refreshExpiresAt,
                    userId = session.userId,
                ),
            ).toByteArray(Charsets.UTF_8)
            val key = getOrCreateKey()
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val encrypted = cipher.doFinal(json)
            val payload = ByteArray(2 + iv.size + encrypted.size)
            payload[0] = FORMAT_VERSION
            payload[1] = iv.size.toByte()
            System.arraycopy(iv, 0, payload, 2, iv.size)
            System.arraycopy(encrypted, 0, payload, 2 + iv.size, encrypted.size)

            out = atomicFile.startWrite()
            out.write(payload)
            out.fd.sync()
            atomicFile.finishWrite(out)
            true
        } catch (_: IOException) {
            out?.let { atomicFile.failWrite(it) }
            false
        } catch (_: GeneralSecurityException) {
            out?.let { atomicFile.failWrite(it) }
            deleteKeyBestEffort()
            false
        }
    }

    override fun clear(): Boolean = synchronized(lock) { clearLocked() }

    private fun clearLocked(): Boolean = try {
        atomicFile.delete()
        !sessionFile.exists()
    } catch (_: Exception) {
        false
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(keyAlias, null)
        if (existing is SecretKey) return existing
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun deleteKeyBestEffort() {
        runCatching {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (keyStore.containsAlias(keyAlias)) keyStore.deleteEntry(keyAlias)
        }
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val DEFAULT_KEY_ALIAS = "cnlc_auth_refresh_key_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
        private const val FORMAT_VERSION: Byte = 1
        const val SESSION_FILE_NAME = "auth_session.enc"
    }
}
