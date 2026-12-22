package com.example.comnhalacanh.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.*
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.comnhalacanh.BuildConfig
import com.example.comnhalacanh.di.DefaultAppContainer
import com.example.comnhalacanh.ui.auth.AuthViewModel
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import com.example.comnhalacanh.di.AppContainer
import com.example.comnhalacanh.ui.auth.AuthRoute
import com.example.comnhalacanh.ui.auth.PasswordRecoveryScreen
import com.example.comnhalacanh.ui.home.MainScreen
import com.example.comnhalacanh.ui.ai.AiEntryRequest
import com.example.comnhalacanh.data.auth.SessionManager
import com.example.comnhalacanh.ui.update.AppUpdateDialog
import com.example.comnhalacanh.ui.update.AppUpdateViewModel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

@Composable
fun AppRoot(
    preferences: SharedPreferences? = null,
    container: AppContainer? = null,
    resetToken: String? = null,
    clearResetToken: () -> Unit = {},
    autoCheckUpdates: Boolean = !BuildConfig.DEBUG,
    sessionManager: SessionManager? = null,
    accountContainerFactory: ((String) -> AppContainer)? = null,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val currentAutoCheckUpdates by rememberUpdatedState(autoCheckUpdates)
    val auth: AuthViewModel = viewModel(factory = AuthViewModel.Factory(context.applicationContext, sessionManager))
    val updater: AppUpdateViewModel = viewModel(factory = AppUpdateViewModel.Factory(context.applicationContext))
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, auth, updater) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) {
                auth.setForeground(true)
                if (currentAutoCheckUpdates) updater.checkOnStartup()
            }
            if (event == Lifecycle.Event.ON_RESUME) updater.onHostResume()
            if (event == Lifecycle.Event.ON_STOP) {
                auth.setForeground(false)
                updater.onAppBackground(isChangingConfigurations = activity?.isChangingConfigurations == true)
            }
        }
        lifecycle.addObserver(observer)
        val isStarted = lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        auth.setForeground(isStarted)
        if (isStarted && currentAutoCheckUpdates) updater.checkOnStartup()
        onDispose { lifecycle.removeObserver(observer); auth.setForeground(false) }
    }
    val session by auth.state.collectAsStateWithLifecycle()
    val updateState by updater.state.collectAsStateWithLifecycle()
    var showRecovery by remember { mutableStateOf(false) }
    var showAuth by rememberSaveable { mutableStateOf(true) }
    var explored by rememberSaveable { mutableStateOf(false) }
    var previousUser by remember { mutableStateOf<String?>(null) }
    var pendingAi by rememberSaveable(stateSaver = AiEntryRequest.Saver) { mutableStateOf<AiEntryRequest?>(null) }
    var activeAi by rememberSaveable(stateSaver = AiEntryRequest.Saver) { mutableStateOf<AiEntryRequest?>(null) }
    val userId = session.user?.id
    LaunchedEffect(userId) {
        if (userId != null) { showAuth = false; explored = true }
        else if (previousUser != null) {
            pendingAi = activeAi
            activeAi = null
            showAuth = true
        }
        previousUser = userId
    }
    BackHandler(enabled = showAuth && explored && !session.busy) { pendingAi = null; showAuth = false }
    if (session.restoring) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    if (resetToken != null || showRecovery) {
        key(resetToken) {
            PasswordRecoveryScreen(token = resetToken,
                onBack = { clearResetToken(); showRecovery = false; showAuth = session.user == null },
                onResetDone = {
                    clearResetToken()
                    showRecovery = false
                    showAuth = session.user == null
                    auth.recheckSession()
                })
        }
        return
    }
    val resolvedContainer = remember(userId, container, preferences, accountContainerFactory) {
        if (userId == null) container ?: if (preferences != null) DefaultAppContainer(context, preferences) else DefaultAppContainer.getInstance(context)
        else accountContainerFactory?.invoke(userId)
            ?: (context.applicationContext as com.example.comnhalacanh.ComNhaLaCanhApplication).accountContainer(userId)
    }
    LaunchedEffect(resolvedContainer, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            coroutineScope {
                launch { resolvedContainer.notebookSync?.run() }
                launch { resolvedContainer.notebookOffline?.run() }
            }
        }
    }
    LaunchedEffect(autoCheckUpdates) {
        if (autoCheckUpdates && lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            updater.checkOnStartup()
        }
    }
    if (updateState.showDialog && updateState.availableRelease != null) {
        AppUpdateDialog(
            state = updateState,
            onConfirmUpdate = updater::startUpdate,
            onDismiss = updater::dismissDialog,
            onCancelDownload = updater::cancelDownload,
            onOpenPermissionSettings = updater::openInstallPermissionSettings,
        )
    }
    // Dispose ViewModels and screen state on an account switch.
    key(userId ?: "guest") {
        val owner = remember { object : ViewModelStoreOwner { override val viewModelStore = ViewModelStore() } }
        DisposableEffect(owner) { onDispose { owner.viewModelStore.clear() } }
        val screens = rememberSaveableStateHolder()
        if (showAuth) {
            AuthRoute(onExplore = { pendingAi = null; explored = true; showAuth = false },
                onGoogleSignIn = { auth.signIn(context) },
                onLogin = auth::login,
                onRegister = auth::register,
                onClearMessage = auth::clearMessage,
                onForgotPassword = { showRecovery = true },
                busy = session.busy,
                operation = session.operation,
                message = session.message,
                failure = session.failure)
        } else {
            CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
                screens.SaveableStateProvider("main") {
                    MainScreen(
                        container = resolvedContainer,
                        onSignIn = { showAuth = true },
                        onAiSignIn = { entry -> pendingAi = entry; showAuth = true },
                        aiEntryRequest = pendingAi,
                        onAiEntryConsumed = { pendingAi = null },
                        onAiVisibilityChanged = { activeAi = it },
                        user = session.user,
                        onLogout = { pendingAi = null; activeAi = null; auth.logout() },
                        sessionMessage = session.message,
                        updateState = updateState,
                        onCheckUpdate = updater::checkManually,
                        onStartUpdate = updater::startUpdate,
                        onCancelUpdate = updater::cancelDownload,
                        onOpenInstallPermission = updater::openInstallPermissionSettings,
                    )
                }
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
