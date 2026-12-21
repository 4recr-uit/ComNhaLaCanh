package com.example.comnhalacanh

import android.app.Application
import com.example.comnhalacanh.data.auth.RemoteAuthRepository
import com.example.comnhalacanh.data.auth.SecureSessionStore
import com.example.comnhalacanh.data.auth.SessionManager
import com.example.comnhalacanh.data.network.ApiClient
import com.example.comnhalacanh.di.DefaultAppContainer

/** Owns auth state for the process so every Activity shares refresh and logout serialization. */
class ComNhaLaCanhApplication : Application() {
    val authSessionManager: SessionManager by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        SessionManager(RemoteAuthRepository(ApiClient.auth()), SecureSessionStore(this))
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
