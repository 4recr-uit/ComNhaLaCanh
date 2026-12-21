package com.example.comnhalacanh.ui.auth

import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.comnhalacanh.BuildConfig
import com.example.comnhalacanh.ComNhaLaCanhApplication
import com.example.comnhalacanh.data.auth.*
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class AuthViewModel(private val manager: SessionManager, context: Context) : ViewModel() {
    private val appContext = context.applicationContext
    val state = manager.state
    private var foreground = false

    init {
        viewModelScope.launch {
            manager.restore()
            while (true) { delay(60_000); if (foreground) manager.refreshProfile() }
        }
    }

    fun setForeground(active: Boolean) {
        foreground = active
        if (active) viewModelScope.launch { manager.refreshProfile() }
    }

    fun signIn(activityContext: Context) {
        if (state.value.busy || state.value.restoring) return
        viewModelScope.launch {
            manager.signIn { nonce ->
                try {
                    val option = GetSignInWithGoogleOption.Builder(BuildConfig.GOOGLE_WEB_CLIENT_ID).setNonce(nonce).build()
                    val result = CredentialManager.create(activityContext).getCredential(
                        context = activityContext,
                        request = GetCredentialRequest.Builder().addCredentialOption(option).build(),
                    )
                    val credential = result.credential
                    require(credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL)
                    GoogleIdTokenCredential.createFrom(credential.data).idToken
                } catch (_: GetCredentialCancellationException) { throw GoogleSignInCancelled()
                } catch (_: NoCredentialException) { throw GoogleSignInUnavailable() }
            }
        }
    }

    fun register(displayName: String, email: String, password: String) {
        if (state.value.busy || state.value.restoring) return
        viewModelScope.launch { manager.register(displayName, email, password) }
    }

    fun login(email: String, password: String) {
        if (state.value.busy || state.value.restoring) return
        viewModelScope.launch { manager.login(email, password) }
    }

    fun clearMessage() = manager.clearMessage()

    fun recheckSession() {
        viewModelScope.launch { manager.refreshProfile() }
    }

    fun logout() {
        if (state.value.busy) return
        viewModelScope.launch {
            try { manager.logout() }
            finally {
                try { CredentialManager.create(appContext).clearCredentialState(ClearCredentialStateRequest()) }
                catch (e: CancellationException) { throw e }
                catch (_: Exception) { /* Local/server sign-out does not depend on provider availability. */ }
            }
        }
    }

    class Factory(private val context: Context, private val manager: SessionManager? = null) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val application = context.applicationContext as ComNhaLaCanhApplication
            return AuthViewModel(manager ?: application.authSessionManager, application) as T
        }
    }
}
