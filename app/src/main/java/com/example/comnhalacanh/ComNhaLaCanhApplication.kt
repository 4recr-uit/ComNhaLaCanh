package com.example.comnhalacanh

import android.app.Application
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.comnhalacanh.data.auth.RemoteAuthRepository
import com.example.comnhalacanh.data.auth.SecureSessionStore
import com.example.comnhalacanh.data.auth.SessionManager
import com.example.comnhalacanh.data.network.ApiClient
import com.example.comnhalacanh.di.DefaultAppContainer

/** Owns auth state for the process so every Activity shares refresh and logout serialization. */
class ComNhaLaCanhApplication : Application() {
    val authSessionManager: SessionManager by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        SessionManager(RemoteAuthRepository(ApiClient.auth()), SecureSessionStore(this), networkAvailable = {
            // Debug localhost backends (including adb reverse) do not require public Internet.
            val localDebug = BuildConfig.DEBUG && java.net.URI(BuildConfig.API_BASE_URL).host in setOf("127.0.0.1", "localhost", "::1", "10.0.2.2")
            localDebug || runCatching {
                val connectivity = getSystemService(ConnectivityManager::class.java)
                connectivity.getNetworkCapabilities(connectivity.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
            }.getOrDefault(false)
        })
    }

    private var cachedAccountId: String? = null
    private var cachedAccountContainer: DefaultAppContainer? = null

    /** Activities for the same account share the outbox and its single sync owner. */
    @Synchronized
    fun accountContainer(accountId: String): DefaultAppContainer {
        if (cachedAccountId == accountId) return requireNotNull(cachedAccountContainer)
        return DefaultAppContainer(context = this, accountId = accountId).also {
            cachedAccountId = accountId
            cachedAccountContainer = it
        }
    }
}
