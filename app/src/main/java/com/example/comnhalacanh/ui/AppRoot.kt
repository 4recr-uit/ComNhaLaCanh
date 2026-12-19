package com.example.comnhalacanh.ui

import android.content.SharedPreferences
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import com.example.comnhalacanh.di.AppContainer
import com.example.comnhalacanh.ui.auth.AuthRoute
import com.example.comnhalacanh.ui.home.MainScreen

@Composable
fun AppRoot(
    preferences: SharedPreferences? = null,
    container: AppContainer? = null,
) {
    var showAuth by rememberSaveable { mutableStateOf(true) }
    var explored by rememberSaveable { mutableStateOf(false) }
    val screens = rememberSaveableStateHolder()
    BackHandler(enabled = showAuth && explored) { showAuth = false }
    if (showAuth) {
        AuthRoute(onExplore = { explored = true; showAuth = false })
    } else {
        screens.SaveableStateProvider("main") {
            MainScreen(
                preferences = preferences,
                container = container,
                onSignIn = { showAuth = true },
            )
        }
    }
}
