package com.example.comnhalacanh

import android.os.Bundle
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

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(BackgroundCream.toArgb(), BackgroundCream.toArgb()),
            navigationBarStyle = SystemBarStyle.light(BackgroundCream.toArgb(), TextCocoa.toArgb()),
        )
        val preferences = getSharedPreferences(GuestKitchen.STORE, MODE_PRIVATE)
        val container = DefaultAppContainer.getInstance(applicationContext)
        setContent {
            ComNhaLaCanhTheme {
                AppRoot(preferences = preferences, container = container)
            }
        }
    }
}
