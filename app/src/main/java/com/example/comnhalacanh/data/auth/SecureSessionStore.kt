package com.example.comnhalacanh.data.auth

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import com.example.comnhalacanh.BuildConfig
import com.example.comnhalacanh.data.network.ApiClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileNotFoundException
import java.io.InputStream
import java.io.IOException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** AES-GCM via Android Keystore; ciphertext is atomically stored outside backups. */
class SecureSessionStore(context: Context) : SessionStore {
    private val file = AtomicFile(File(context.noBackupFilesDir, "auth-session-v1.bin"))
    private val adapter = ApiClient.moshi.adapter(StoredSession::class.java)
    private val binding = (BuildConfig.API_BASE_URL + "|" + BuildConfig.GOOGLE_WEB_CLIENT_ID).toByteArray(Charsets.UTF_8)
    private val alias = "comnhalacanh.auth.session.v1"

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).build())
        }.generateKey()
    }

    override suspend fun read(): StoredSession? = withContext(Dispatchers.IO) {
        val input = try { file.openRead() }
        catch (_: FileNotFoundException) { return@withContext null }
        try {
            val bytes = input.use(::readBounded)
            require(bytes.size in 29..32768 && bytes[0] == 1.toByte())
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes.copyOfRange(1, 13)))
            cipher.updateAAD(binding)
            adapter.fromJson(String(cipher.doFinal(bytes.copyOfRange(13, bytes.size)), Charsets.UTF_8))
        } catch (_: Exception) {
            // Corrupt files, invalidated keys, and a changed API origin require a new login.
            file.delete()
            runCatching { KeyStore.getInstance("AndroidKeyStore").apply { load(null); deleteEntry(alias) } }
            null
        }
    }

    private fun readBounded(input: InputStream): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(4096)
        var total = 0
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            total += count
            require(total <= 32768)
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }

    override suspend fun write(session: StoredSession): Unit = withContext(Dispatchers.IO) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        cipher.updateAAD(binding)
        val encrypted = byteArrayOf(1) + cipher.iv + cipher.doFinal(adapter.toJson(session).toByteArray(Charsets.UTF_8))
        val output = file.startWrite()
        try { output.write(encrypted); file.finishWrite(output) }
        catch (e: Exception) { file.failWrite(output); throw e }
    }

    override suspend fun clear(): Unit = withContext(Dispatchers.IO) {
        file.delete()
        if (file.baseFile.exists()) {
            // Make any leftover ciphertext unreadable even if filesystem deletion failed.
            KeyStore.getInstance("AndroidKeyStore").apply { load(null); deleteEntry(alias) }
            throw IOException("Cannot remove session storage")
        }
    }
}
