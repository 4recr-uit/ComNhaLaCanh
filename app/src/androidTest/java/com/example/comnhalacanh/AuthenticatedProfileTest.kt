package com.example.comnhalacanh

import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.comnhalacanh.data.auth.AuthUser
import com.example.comnhalacanh.ui.profile.ProfileScreen
import com.example.comnhalacanh.ui.profile.TastePreferences
import com.example.comnhalacanh.ui.theme.ComNhaLaCanhTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class AuthenticatedProfileTest {
    @get:Rule val compose = createComposeRule()
    @Test fun authenticatedProfileShowsIdentityAndLogoutInsteadOfGuestSignIn() {
        var logoutCalls = 0
        compose.setContent {
            ComNhaLaCanhTheme {
                ProfileScreen(TastePreferences(), 0, rememberLazyListState(), {}, {}, {},
                    user = AuthUser("user-id", "Nguyễn An", "an@gmail.com", true), onLogout = { logoutCalls++ })
            }
        }
        compose.onNodeWithTag("profile_user").assertTextEquals("an@gmail.com")
        compose.onNodeWithText("Nguyễn An").assertExists()
        compose.onNodeWithTag("profile_guest").assertDoesNotExist()
        compose.onNodeWithTag("profile_sign_in").assertDoesNotExist()
        compose.onNodeWithTag("profile_list").performScrollToNode(hasTestTag("profile_logout"))
        compose.onNodeWithTag("profile_logout").performClick()
        compose.runOnIdle { assertEquals(1, logoutCalls) }
    }
}
