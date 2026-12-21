package com.example.comnhalacanh

import android.os.Bundle
import android.content.Intent
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.comnhalacanh.data.auth.PasswordResetLink
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.graphics.toArgb
import com.example.comnhalacanh.data.GuestKitchen
import com.example.comnhalacanh.di.DefaultAppContainer
import com.example.comnhalacanh.ui.AppRoot
import com.example.comnhalacanh.ui.theme.BackgroundCream
import com.example.comnhalacanh.ui.theme.ComNhaLaCanhTheme
import com.example.comnhalacanh.ui.theme.TextCocoa

class RecoveryLinkViewModel : ViewModel() {
    val token = mutableStateOf<String?>(null)
}

class MainActivity : ComponentActivity() {
    private val recoveryLink by lazy { ViewModelProvider(this)[RecoveryLinkViewModel::class.java] }
    private fun handleLink(intent: Intent?) {
        val raw = intent?.dataString ?: return
        if (intent.action == Intent.ACTION_VIEW) recoveryLink.token.value = PasswordResetLink.token(raw)
        intent.data = null
    }
    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); handleLink(intent) }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleLink(intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(BackgroundCream.toArgb(), BackgroundCream.toArgb()),
            navigationBarStyle = SystemBarStyle.light(BackgroundCream.toArgb(), TextCocoa.toArgb()),
        )
        val preferences = getSharedPreferences(GuestKitchen.STORE, MODE_PRIVATE)
        val container = DefaultAppContainer.getInstance(applicationContext)
        setContent {
            ComNhaLaCanhTheme {
                AppRoot(preferences = preferences, container = container, resetToken = recoveryLink.token.value, clearResetToken = { recoveryLink.token.value = null })
            }
        }
    }
}
