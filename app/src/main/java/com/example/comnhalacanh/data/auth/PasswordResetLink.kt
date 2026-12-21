package com.example.comnhalacanh.data.auth

import java.net.URI

/** Parse only the recovery link owned by this app. Never log the input URI. */
object PasswordResetLink {
    fun token(raw: String): String? {
        val uri = try { URI(raw) } catch (_: Exception) { return null }
        if (uri.scheme != "https" || uri.host != "hdatuan.dev" || uri.port != -1 ||
            uri.rawUserInfo != null || uri.rawPath != "/reset-password" || uri.rawFragment != null) return null
        val query = uri.rawQuery ?: return null
        if (!query.startsWith("token=") || '&' in query) return null
        val value = query.substring(6)
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
        if (value.length != 43 || value.any { it !in alphabet }) return null
        if (alphabet.indexOf(value.last()) and 3 != 0) return null
        return value
    }
}
