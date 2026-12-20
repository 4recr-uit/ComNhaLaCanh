package com.example.comnhalacanh.ui

import android.content.SharedPreferences
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.comnhalacanh.R
import com.example.comnhalacanh.di.AppContainer
import com.example.comnhalacanh.ui.auth.AuthRoute
import com.example.comnhalacanh.ui.auth.AuthSessionState
import com.example.comnhalacanh.ui.auth.AuthViewModel
import com.example.comnhalacanh.ui.components.BrandPrimaryButton
import com.example.comnhalacanh.ui.components.BrandSecondaryButton
import com.example.comnhalacanh.ui.home.MainScreen
import com.example.comnhalacanh.ui.theme.BrandSpacing
import com.example.comnhalacanh.ui.theme.TextSecondary
import kotlinx.coroutines.launch

@Composable
fun AppRoot(
    preferences: SharedPreferences? = null,
    container: AppContainer? = null,
) {
    val sessionManager = container?.sessionManager
    val authRepository = container?.authRepository
    val screens = rememberSaveableStateHolder()
    var showAuth by rememberSaveable { mutableStateOf(true) }
    var explored by rememberSaveable { mutableStateOf(false) }
    var isSigningOut by remember { mutableStateOf(false) }
    var previousIdentityKey by remember { mutableStateOf<String?>(null) }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(sessionManager) {
        if (sessionManager != null && sessionManager.sessionState.value is AuthSessionState.Restoring) {
            sessionManager.restore()
        }
    }

    val sessionState: AuthSessionState = if (sessionManager != null) {
        sessionManager.sessionState.collectAsStateWithLifecycle().value
    } else {
        AuthSessionState.Guest
    }
    val logoutUnconfirmed = if (sessionManager != null) {
        sessionManager.unconfirmedLogoutNotice.collectAsStateWithLifecycle().value
    } else {
        false
    }

    val currentIdentityKey = when (sessionState) {
        is AuthSessionState.Authenticated -> "user_${sessionState.user.id}"
        else -> "guest"
    }

    // Clear saved UI navigation state whenever the active identity changes so Back/restoration
    // can never bring back another account's screens.
    LaunchedEffect(currentIdentityKey) {
        val prev = previousIdentityKey
        if (prev != null && prev != currentIdentityKey) {
            screens.removeState(prev)
            if (sessionState is AuthSessionState.Authenticated) {
                showAuth = false
            } else if (sessionState is AuthSessionState.Guest) {
                explored = false
                showAuth = true
            }
        }
        previousIdentityKey = currentIdentityKey
    }

    when (sessionState) {
        AuthSessionState.Restoring -> {
            Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().testTag("session_restoring"), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(BrandSpacing.md),
                    ) {
                        CircularProgressIndicator()
                        Text(
                            stringResource(R.string.session_restoring),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                    }
                }
            }
        }

        is AuthSessionState.SessionUnavailable -> {
            val uncertain = sessionManager?.isSessionUncertain() == true
            Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(BrandSpacing.xl).testTag("session_unavailable"),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        modifier = Modifier.widthIn(max = 400.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(BrandSpacing.md),
                    ) {
                        Text(
                            stringResource(R.string.session_unavailable_title),
                            style = MaterialTheme.typography.headlineSmall,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            stringResource(
                                if (uncertain) R.string.session_unavailable_uncertain
                                else R.string.session_unavailable_body,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(BrandSpacing.sm))
                        if (!uncertain && sessionManager != null) {
                            BrandPrimaryButton(
                                text = stringResource(R.string.session_retry),
                                onClick = {
                                    if (sessionManager.currentAccessToken() != null) {
                                        sessionManager.retryMe()
                                    } else {
                                        sessionManager.restore()
                                    }
                                },
                                modifier = Modifier.testTag("session_retry"),
                            )
                        }
                        BrandSecondaryButton(
                            text = stringResource(R.string.session_relogin),
                            onClick = {
                                sessionManager?.resetToGuest()
                                explored = false
                                showAuth = true
                            },
                            modifier = Modifier.testTag("session_relogin"),
                        )
                    }
                }
            }
        }

        is AuthSessionState.Authenticated -> {
            val user = sessionState.user
            val scopedContainer = remember(container, user.id) {
                container?.forUserScope(user.id)
            }
            val scopeKey = scopedContainer?.scopeKey ?: "user_${user.id}"
            key(scopeKey) {
                screens.SaveableStateProvider(currentIdentityKey) {
                    MainScreen(
                        preferences = null,
                        container = scopedContainer,
                        user = user,
                        scopeKey = scopeKey,
                        isSigningOut = isSigningOut,
                        onSignOut = if (sessionManager != null) {
                            {
                                if (!isSigningOut) {
                                    isSigningOut = true
                                    coroutineScope.launch {
                                        sessionManager.logout(isOnline = true)
                                        screens.removeState(currentIdentityKey)
                                        explored = false
                                        showAuth = true
                                        isSigningOut = false
                                    }
                                }
                            }
                        } else null,
                    )
                }
            }
        }

        AuthSessionState.Guest -> {
            BackHandler(enabled = showAuth && explored) { showAuth = false }
            if (showAuth) {
                val authViewModel: AuthViewModel? = if (authRepository != null && sessionManager != null) {
                    viewModel(
                        key = "auth_flow",
                        factory = object : ViewModelProvider.Factory {
                            @Suppress("UNCHECKED_CAST")
                            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                                AuthViewModel(
                                    authRepository = authRepository,
                                    sessionManager = sessionManager,
                                ) as T
                        },
                    )
                } else null
                AuthRoute(
                    viewModel = authViewModel,
                    logoutUnconfirmedNotice = logoutUnconfirmed,
                    onDismissLogoutNotice = { sessionManager?.dismissLogoutNotice() },
                    onExplore = {
                        explored = true
                        showAuth = false
                    },
                )
            } else {
                val guestContainer = remember(container) { container?.forUserScope(null) }
                val scopeKey = guestContainer?.scopeKey ?: "guest"
                key(scopeKey) {
                    screens.SaveableStateProvider(currentIdentityKey) {
                        MainScreen(
                            preferences = preferences,
                            container = guestContainer,
                            user = null,
                            scopeKey = scopeKey,
                            logoutUnconfirmedNotice = logoutUnconfirmed,
                            onSignIn = { showAuth = true },
                        )
                    }
                }
            }
        }
    }
}
