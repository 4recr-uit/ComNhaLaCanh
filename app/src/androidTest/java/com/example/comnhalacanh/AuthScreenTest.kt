package com.example.comnhalacanh

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import com.example.comnhalacanh.ui.auth.AuthRoute
import com.example.comnhalacanh.ui.theme.ComNhaLaCanhTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class AuthScreenTest {
    @get:Rule val compose = createComposeRule()
    private fun submitForm() {
        // Espresso waits for the platform IME to close before pointer coordinates are used.
        androidx.test.espresso.Espresso.closeSoftKeyboard()
        compose.onNodeWithTag("submit").performScrollTo().performClick()
    }
    @Test fun emailAndGoogleAuthKeepGuestModeAvailable() {
        var google = 0; var guest = 0
        compose.setContent { ComNhaLaCanhTheme { AuthRoute(onExplore = { guest++ }, onGoogleSignIn = { google++ }) } }
        compose.onNodeWithTag("google_sign_in").performScrollTo().performClick()
        compose.onNodeWithTag("guest_explore").performScrollTo().performClick()
        compose.onNodeWithTag("password").assertExists()
        compose.onNodeWithText("Quên mật khẩu?").assertExists()
        compose.runOnIdle { assertEquals(1, google); assertEquals(1, guest) }
    }

    @Test fun forgotPasswordOpensRecovery() {
        var opened = false
        compose.setContent { ComNhaLaCanhTheme { AuthRoute(onForgotPassword = { opened = true }) } }
        compose.onNodeWithTag("forgot_password").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(true, opened) }
    }
    @Test fun registerFormValidatesLocallyAndCallsEmailRegister() {
        var submitted: List<String>? = null
        compose.setContent {
            ComNhaLaCanhTheme {
                AuthRoute(onRegister = { name, email, password -> submitted = listOf(name, email, password) })
            }
        }
        compose.onNodeWithTag("open_register").performScrollTo().performClick()
        compose.onNodeWithTag("name").performTextReplacement("Nguyễn An")
        compose.onNodeWithTag("email").performTextReplacement("an@example.com")
        compose.onNodeWithTag("password").performTextReplacement("a sufficiently long password")
        compose.onNodeWithTag("confirmation").performTextReplacement("a sufficiently long password")
        submitForm()
        compose.runOnIdle { assertEquals(listOf("Nguyễn An", "an@example.com", "a sufficiently long password"), submitted) }
    }

    @Test fun loginFormCallsEmailLogin() {
        var submitted: List<String>? = null
        compose.setContent {
            ComNhaLaCanhTheme {
                AuthRoute(onLogin = { email, password -> submitted = listOf(email, password) })
            }
        }
        compose.onNodeWithTag("email").performTextReplacement("an@example.com")
        compose.onNodeWithTag("password").performTextReplacement("old-password")
        submitForm()
        compose.runOnIdle { assertEquals(listOf("an@example.com", "old-password"), submitted) }
    }

    @Test fun loginPasswordRemainsAvailableAfterRecoverableFailure() {
        var busy by mutableStateOf(false)
        var message by mutableStateOf<String?>(null)
        val submitted = mutableListOf<String>()
        compose.setContent {
            ComNhaLaCanhTheme {
                AuthRoute(busy = busy, message = message, onLogin = { _, password ->
                    submitted += password
                    busy = true
                })
            }
        }
        compose.onNodeWithTag("email").performTextReplacement("an@example.com")
        compose.onNodeWithTag("password").performTextReplacement("old-password")
        submitForm()
        compose.runOnIdle { assertEquals(listOf("old-password"), submitted) }

        compose.runOnIdle {
            busy = false
            message = "Chưa kết nối được máy chủ. Vui lòng thử lại."
        }
        submitForm()
        compose.runOnIdle { assertEquals(listOf("old-password", "old-password"), submitted) }
    }
    @Test fun busyStateDisablesDuplicateSignInAndGuestNavigation() {
        compose.setContent { ComNhaLaCanhTheme { AuthRoute(onExplore = {}, busy = true) } }
        compose.onNodeWithTag("google_sign_in").assertIsNotEnabled()
        compose.onNodeWithTag("guest_explore").assertIsNotEnabled()
    }
    @Test fun largeTextCanReachGoogleButtonAndError() {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                ComNhaLaCanhTheme { AuthRoute(onExplore = {}, message = "Vui lòng thử lại.") }
            }
        }
        compose.onNodeWithTag("google_sign_in").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("auth_message").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("guest_explore").performScrollTo().assertIsDisplayed()
    }
}
