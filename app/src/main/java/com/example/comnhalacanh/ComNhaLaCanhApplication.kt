package com.example.comnhalacanh

import android.app.Application
import com.example.comnhalacanh.data.auth.RemoteAuthRepository
import com.example.comnhalacanh.data.auth.SecureSessionStore
import com.example.comnhalacanh.data.auth.SessionManager
import com.example.comnhalacanh.data.network.ApiClient

/** Owns auth state for the process so every Activity shares refresh and logout serialization. */
class ComNhaLaCanhApplication : Application() {
    val authSessionManager: SessionManager by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        SessionManager(RemoteAuthRepository(ApiClient.auth()), SecureSessionStore(this))
    }
}
