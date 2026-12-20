package com.example.comnhalacanh.data

import java.io.File
import java.security.MessageDigest

/**
 * Isolates SharedPreferences and file cache directories between guest mode and each
 * authenticated server user ID. Guest mode preserves the existing `guest_kitchen` store
 * so kitchen_v1 -> kitchen_v2 migration continues to work unchanged.
 */
sealed interface UserStorageScope {
    val identityKey: String
    val preferencesName: String

    fun cacheDir(baseFilesDir: File): File

    data object Guest : UserStorageScope {
        override val identityKey: String = "guest"
        override val preferencesName: String = GuestKitchen.STORE
        override fun cacheDir(baseFilesDir: File): File = File(baseFilesDir, "kitchen_cache")
    }

    data class User(val userId: String) : UserStorageScope {
        private val safeId: String = hashUserId(userId)
        override val identityKey: String = "user_$safeId"
        override val preferencesName: String = "user_kitchen_$safeId"
        override fun cacheDir(baseFilesDir: File): File =
            File(File(File(baseFilesDir, "kitchen_cache"), "users"), safeId)
    }

    companion object {
        fun forUserId(userId: String?): UserStorageScope =
            if (userId.isNullOrBlank()) Guest else User(userId)

        internal fun hashUserId(userId: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(userId.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }.take(32)
        }
    }
}
