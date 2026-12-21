package com.example.comnhalacanh

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.comnhalacanh.ui.home.MainScreen
import com.example.comnhalacanh.ui.theme.ComNhaLaCanhTheme
import org.junit.Rule
import org.junit.Test

class AiChatScreenTest {
    @get:Rule val compose = createComposeRule()
    private fun start(offline503: Boolean = false): FakeTestContainer {
        val container = FakeTestContainer(chatOffline503 = offline503)
        compose.setContent { ComNhaLaCanhTheme { MainScreen(container = container, user = signedInTestUser) } }
        compose.onNodeWithTag("open_ai").performClick()
        return container
    }
    private fun scroll(tag: String) {
        compose.onNodeWithTag("ai_messages").performScrollToNode(hasTestTag(tag))
    }
    private fun send(text: String) {
        compose.onNodeWithTag("ai_input").performTextReplacement(text)
        compose.onNodeWithTag("ai_input").performImeAction()
        compose.mainClock.advanceTimeBy(1200)
        compose.waitForIdle()
    }

    @Test fun quickMealLinksDetailAndSharedNotebook() {
        start()
        scroll("ai_quick_meal")
        compose.onNodeWithTag("ai_quick_meal").performClick()
        compose.mainClock.advanceTimeBy(1200)
        scroll("open_thit-kho-trung")
        compose.onNodeWithTag("save_thit-kho-trung").performClick()
        compose.onNodeWithTag("open_thit-kho-trung").performClick()
        compose.onNodeWithTag("detail_save").assertIsOn()
        compose.onNodeWithTag("main_bottom_bar").assertDoesNotExist()
        compose.onNodeWithTag("detail_back").performClick()
        compose.onNodeWithTag("ai_chat").assertExists()
        compose.onNodeWithTag("tab_Notebook").performClick()
        compose.onNodeWithTag("notebook_count").assertTextEquals("1 món đã lưu")
        compose.onNodeWithTag("open_thit-kho-trung").assertExists()
    }

    @Test fun ingredientsAndTipsUseExistingRecipeCards() {
        start()
        scroll("ai_quick_ingredients")
        compose.onNodeWithTag("ai_quick_ingredients").performClick()
        compose.onNodeWithTag("ai_input").assertTextContains("Tôi có ")
        compose.onNodeWithTag("ai_input").performTextInput("dau hu")
        compose.onNodeWithTag("ai_input").assertTextContains("Tôi có dau hu")
        compose.onNodeWithTag("ai_input").performImeAction()
        compose.mainClock.advanceTimeBy(1200)
        scroll("open_dau-hu")
        compose.onNodeWithTag("open_dau-hu").assertIsDisplayed()
        compose.onNodeWithTag("open_thit-kho-trung").assertDoesNotExist()
        compose.onNodeWithTag("ai_new").performClick()
        compose.onNodeWithTag("ai_reset_confirm").performClick()
        scroll("ai_quick_tips")
        compose.onNodeWithTag("ai_quick_tips").performClick()
        compose.mainClock.advanceTimeBy(1200)
        scroll("open_rau-muong")
        compose.onNodeWithTag("open_rau-muong").assertIsDisplayed()
    }

    @Test fun offline503ShowsFriendlyMessageAndRetrySucceedsWhenOnline() {
        val container = start(offline503 = true)
        send("Hôm nay nấu gì?")
        scroll("ai_retry")
        compose.onNodeWithTag("ai_error_message").assertIsDisplayed()
        compose.onNodeWithTag("ai_explore_recipes").assertIsDisplayed()
        container.chatOffline503 = false
        compose.onNodeWithTag("ai_retry").performClick()
        compose.waitForIdle()
        scroll("open_thit-kho-trung")
        compose.onNodeWithTag("ai_retry").assertDoesNotExist()
        scroll("ai_user_0")
        compose.onAllNodesWithTag("ai_user_0").assertCountEquals(1)
        compose.onNodeWithTag("ai_user_1").assertDoesNotExist()
    }

    @Test fun historyAndDraftRestoreAcrossTabsAndSavedState() {
        val restoration = StateRestorationTester(compose)
        val container = FakeTestContainer()
        restoration.setContent { ComNhaLaCanhTheme { MainScreen(container = container, user = signedInTestUser) } }
        compose.onNodeWithTag("open_ai").performClick()
        send("dau hu")
        compose.onNodeWithTag("ai_input").performTextInput("cau hoi dang viet")
        // Leave via the header, which also dismisses the IME.
        compose.onNodeWithTag("close_ai").performClick()
        compose.onNodeWithTag("tab_Discover").performClick()
        compose.onNodeWithTag("open_ai").performClick()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("ai_input").assertTextContains("cau hoi dang viet")
        scroll("ai_user_0")
        compose.onNodeWithTag("ai_user_0").assertTextEquals("dau hu")
        scroll("open_dau-hu")
        compose.onNodeWithTag("open_dau-hu").assertExists()
    }

    @Test fun newConversationConfirmsAndPreservesSavedRecipes() {
        start()
        send("dau hu")
        scroll("save_dau-hu")
        compose.onNodeWithTag("save_dau-hu").performClick()
        compose.onNodeWithTag("ai_new").performClick()
        compose.onNodeWithText("Giữ cuộc trò chuyện").performClick()
        scroll("ai_user_0")
        compose.onNodeWithTag("ai_user_0").assertExists()
        compose.onNodeWithTag("ai_new").performClick()
        compose.onNodeWithTag("ai_reset_confirm").performClick()
        scroll("ai_quick_meal")
        compose.onNodeWithTag("ai_quick_meal").assertIsDisplayed()
        compose.onNodeWithTag("ai_user_0").assertDoesNotExist()
        compose.onNodeWithTag("ai_send").assertIsNotEnabled()
        compose.onNodeWithTag("tab_Notebook").performClick()
        compose.onNodeWithTag("notebook_count").assertTextEquals("1 món đã lưu")
    }

    @Test fun pendingReplySurvivesRestorationAndBlocksDuplicateSend() {
        val restoration = StateRestorationTester(compose)
        val container = FakeTestContainer()
        restoration.setContent { ComNhaLaCanhTheme { MainScreen(container = container, user = signedInTestUser) } }
        compose.onNodeWithTag("open_ai").performClick()
        compose.onNodeWithTag("ai_input").performTextInput("dau hu")
        compose.onNodeWithTag("ai_input").performImeAction()
        compose.waitForIdle()
        restoration.emulateSavedInstanceStateRestore()
        scroll("open_dau-hu")
        compose.onNodeWithTag("open_dau-hu").assertIsDisplayed()
        compose.onNodeWithTag("ai_user_1").assertDoesNotExist()
    }
}
