package com.example.comnhalacanh

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.espresso.Espresso.pressBack
import com.example.comnhalacanh.data.auth.*
import com.example.comnhalacanh.data.network.*
import com.example.comnhalacanh.ui.AppRoot
import com.example.comnhalacanh.ui.fridge.PantryItem
import com.example.comnhalacanh.ui.home.MainScreen
import com.example.comnhalacanh.ui.theme.ComNhaLaCanhTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.time.Instant

class GuestAccessScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private class MemoryStore : SessionStore {
        var value: StoredSession? = null
        override suspend fun read() = value
        override suspend fun write(session: StoredSession) { value = session }
        override suspend fun clear() { value = null }
    }
    private class Accounts : AuthRepository {
        var rejectLogin = false
        var loginCalls = 0
        private fun session() = AuthResult.Success(LoginSession(signedInTestUser,
            SessionTokens("test-access", 900, "test-refresh", Instant.now().plusSeconds(86400).toString())))
        override suspend fun login(email: String, password: String): AuthResult<LoginSession> {
            loginCalls++
            return if (rejectLogin) AuthResult.Failure(AuthFailure(AuthFailureKind.Unauthenticated, httpStatus = 401)) else session()
        }
        override suspend fun register(displayName: String, email: String, password: String) = session()
        override suspend fun googleChallenge() = AuthResult.Success(GoogleChallenge("challenge", "nonce", 300))
        override suspend fun googleLogin(idToken: String, challengeId: String) = session()
        override suspend fun refresh(refreshToken: String) = AuthResult.Success((session().value).tokens)
        override suspend fun logout(refreshToken: String) = AuthResult.Success(Unit)
        override suspend fun me(accessToken: String) = AuthResult.Success(signedInTestUser)
    }

    private fun startRoot(guest: FakeTestContainer, account: FakeTestContainer, manager: SessionManager,
                          restoration: StateRestorationTester? = null) {
        val content: @androidx.compose.runtime.Composable () -> Unit = {
            ComNhaLaCanhTheme { AppRoot(container = guest, sessionManager = manager,
                accountContainerFactory = { account }, autoCheckUpdates = false) }
        }
        if (restoration == null) compose.setContent(content) else restoration.setContent(content)
        compose.onNodeWithTag("guest_explore").performScrollTo().performClick()
    }

    private fun login() {
        compose.onNodeWithTag("email").performScrollTo().performTextReplacement("account@example.test")
        compose.onNodeWithTag("password").performScrollTo().performTextReplacement("a sufficiently long password")
        androidx.test.espresso.Espresso.closeSoftKeyboard()
        compose.onNodeWithTag("submit").performScrollTo().performClick()
    }

    private fun openRecipeAndAskForTwoServings() {
        compose.onNodeWithTag("main_list").performScrollToNode(hasTestTag("open_thit-kho-trung"))
        compose.onNodeWithTag("open_thit-kho-trung").performClick()
        compose.onNodeWithTag("detail_list").performScrollToNode(hasTestTag("detail_servings_decrease"))
        repeat(2) { compose.onNodeWithTag("detail_servings_decrease").performClick() }
        compose.awaitAssertion { compose.onNodeWithTag("detail_servings_value").assertTextEquals("2") }
        compose.onNodeWithTag("detail_list").performScrollToNode(hasTestTag("detail_ask_ai"))
        compose.onNodeWithTag("detail_ask_ai").performClick()
    }

    @Test fun everyTabPromptsGuestWithoutIssuingChatAndDismissKeepsDestination() {
        val container = FakeTestContainer()
        compose.setContent { ComNhaLaCanhTheme { MainScreen(container = container) } }
        for (tab in listOf("Home", "Discover", "Notebook", "Profile")) {
            compose.onNodeWithTag("tab_$tab").performClick()
            compose.onNodeWithTag("open_ai").performClick()
            compose.onNodeWithText("Đăng nhập để dùng Bếp AI").assertIsDisplayed()
            compose.onNodeWithTag("ai_chat").assertDoesNotExist()
            compose.onNodeWithTag("ai_sign_in_dismiss").performClick()
            compose.onNodeWithTag("tab_$tab").assertIsSelected()
        }
        compose.runOnIdle { assertEquals(0, container.chatRequestCount) }
    }

    @Test fun narrowLargeTextGuestDialogKeepsBothActionsReachable() {
        val container = FakeTestContainer()
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                ComNhaLaCanhTheme { Box(Modifier.width(320.dp)) { MainScreen(container = container) } }
            }
        }
        compose.onNodeWithTag("open_ai").performClick()
        compose.onNodeWithTag("ai_sign_in_confirm").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("ai_sign_in_dismiss").assertIsDisplayed().performClick()
        compose.onNodeWithTag("ai_chat").assertDoesNotExist()
        compose.runOnIdle { assertEquals(0, container.chatRequestCount) }
    }

    @Test fun recipePromptSurvivesRestorationAndDismissKeepsRecipeAndServings() {
        val restoration = StateRestorationTester(compose)
        val container = FakeTestContainer()
        restoration.setContent { ComNhaLaCanhTheme { MainScreen(container = container) } }
        openRecipeAndAskForTwoServings()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("ai_sign_in_dialog").assertExists()
        compose.onNodeWithTag("ai_sign_in_dismiss").performClick()
        compose.onNodeWithTag("detail_list").performScrollToNode(hasTestTag("detail_name"))
        compose.onNodeWithTag("detail_name").assertTextEquals("Thịt kho trứng")
        compose.onNodeWithTag("detail_list").performScrollToNode(hasTestTag("detail_servings_value"))
        compose.onNodeWithTag("detail_servings_value").assertTextEquals("2")
        compose.runOnIdle { assertEquals(0, container.chatRequestCount) }
    }

    @Test fun loginReturnsToRecipeAiWithoutSendingOrImportingGuestData() {
        val guest = FakeTestContainer().apply {
            kitchenRepository.setRecipeSaved("guest-only", true)
            kitchenRepository.upsertItem(PantryItem("thit-ba-chi", 300.0, "g"))
            kitchenRepository.updateServings(4)
        }
        val account = FakeTestContainer()
        val manager = SessionManager(Accounts(), MemoryStore())
        val restoration = StateRestorationTester(compose)
        startRoot(guest, account, manager, restoration)
        openRecipeAndAskForTwoServings()
        compose.onNodeWithTag("ai_sign_in_confirm").performClick()
        restoration.emulateSavedInstanceStateRestore()
        login()
        compose.awaitAssertion { compose.onNodeWithTag("ai_recipe_context").assertExists() }
        compose.onNodeWithTag("ai_input").assertTextContains("2 người", substring = true)
        compose.runOnIdle {
            assertEquals(0, guest.chatRequestCount)
            assertEquals(0, account.chatRequestCount)
            assertTrue(account.kitchenRepository.kitchen.value.savedIds.isEmpty())
            assertTrue(account.kitchenRepository.kitchen.value.items.isEmpty())
            assertEquals(listOf("guest-only"), guest.kitchenRepository.kitchen.value.savedIds)
        }
        compose.onNodeWithTag("ai_send").performClick()
        compose.awaitAssertion { assertEquals(1, account.chatRequestCount) }
        compose.runOnIdle {
            assertTrue(account.lastChatPantry.isEmpty())
            assertEquals(2, account.lastChatServings)
        }
        compose.onNodeWithTag("close_ai").performClick()
        compose.onNodeWithTag("detail_name").assertTextEquals("Thịt kho trứng")
        compose.onNodeWithTag("detail_list").performScrollToNode(hasTestTag("detail_servings_value"))
        compose.onNodeWithTag("detail_servings_value").assertTextEquals("2")
    }

    @Test fun cancelLoginReturnsToDiscoveryAndDoesNotReopenAiOnLaterProfileLogin() {
        val guest = FakeTestContainer()
        val account = FakeTestContainer()
        val accounts = Accounts()
        val manager = SessionManager(accounts, MemoryStore())
        startRoot(guest, account, manager)
        compose.onNodeWithTag("tab_Discover").performClick()
        compose.onNodeWithTag("recipe_search").performTextInput("dau hu")
        compose.onNodeWithTag("open_ai").performClick()
        compose.onNodeWithTag("ai_sign_in_confirm").performClick()
        pressBack()
        compose.onNodeWithTag("tab_Discover").assertIsSelected()
        compose.onNodeWithTag("recipe_search").assertTextContains("dau hu")
        compose.onNodeWithTag("tab_Profile").performClick()
        compose.onNodeWithTag("profile_sign_in").performClick()
        login()
        compose.awaitAssertion {
            assertNotNull("Profile login did not complete (calls=${accounts.loginCalls})", manager.state.value.user)
            compose.onNodeWithTag("ai_chat").assertDoesNotExist()
            compose.onNodeWithTag("open_ai").assertExists()
        }
        compose.onNodeWithTag("ai_chat").assertDoesNotExist()
        compose.runOnIdle { assertEquals(0, account.chatRequestCount) }
    }

    @Test fun failedLoginRetainsIntentAndRetryReturnsToAiWithoutSending() {
        val accounts = Accounts().apply { rejectLogin = true }
        val account = FakeTestContainer()
        startRoot(FakeTestContainer(), account, SessionManager(accounts, MemoryStore()))
        compose.onNodeWithTag("open_ai").performClick()
        compose.onNodeWithTag("ai_sign_in_confirm").performClick()
        login()
        compose.awaitAssertion { compose.onNodeWithTag("auth_message").assertExists() }
        compose.onNodeWithTag("ai_chat").assertDoesNotExist()
        compose.runOnIdle { accounts.rejectLogin = false }
        compose.onNodeWithTag("submit").performScrollTo().performClick()
        compose.awaitAssertion { compose.onNodeWithTag("ai_chat").assertExists() }
        compose.runOnIdle { assertEquals(0, account.chatRequestCount) }
    }

    @Test fun revokedSessionDuringAiReturnsToLoginAndRestoresOnlyPublicRecipeContext() {
        val manager = SessionManager(Accounts(), MemoryStore())
        val account = FakeTestContainer()
        startRoot(FakeTestContainer(), account, manager)
        openRecipeAndAskForTwoServings()
        compose.onNodeWithTag("ai_sign_in_confirm").performClick()
        login()
        compose.awaitAssertion { compose.onNodeWithTag("ai_recipe_context").assertExists() }
        compose.onNodeWithTag("ai_send").performClick()
        compose.awaitAssertion { assertEquals(1, account.chatRequestCount) }
        runBlocking { manager.rejectAccessTokenFor(signedInTestUser.id, "test-access") }
        compose.awaitAssertion { compose.onNodeWithTag("email").assertExists() }
        login()
        compose.awaitAssertion { compose.onNodeWithTag("ai_recipe_context").assertExists() }
        compose.onNodeWithTag("ai_user_0").assertDoesNotExist()
        compose.onNodeWithTag("ai_input").assertTextContains("2 người", substring = true)
        compose.runOnIdle { assertEquals(1, account.chatRequestCount) }
    }
}
