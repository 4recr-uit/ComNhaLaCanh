package com.example.comnhalacanh

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import com.example.comnhalacanh.ui.home.MainScreen
import com.example.comnhalacanh.ui.theme.ComNhaLaCanhTheme
import org.junit.Rule
import org.junit.Test

class NotebookScreenTest {
    @get:Rule val compose = createComposeRule()

    private fun start() { compose.setContent { ComNhaLaCanhTheme { MainScreen(container = FakeTestContainer()) } } }

    private fun saveFromHome(vararg ids: String) {
        ids.forEach { id ->
            compose.onNodeWithTag("main_list").performScrollToNode(hasTestTag("save_$id"))
            compose.onNodeWithTag("save_$id").performClick()
        }
        compose.onNodeWithTag("tab_Notebook").performClick()
    }

    private fun remove(id: String) {
        compose.onNodeWithTag("main_list").performScrollToNode(hasTestTag("save_$id"))
        compose.onNodeWithTag("save_$id").performClick()
    }

    @Test fun emptyNotebookLeadsToDiscovery() {
        start()
        compose.onNodeWithTag("tab_Notebook").performClick()
        compose.onNodeWithTag("notebook_count").assertTextEquals("0 món đã lưu")
        compose.onNodeWithTag("notebook_empty").assertExists()
        compose.onNodeWithTag("notebook_search").assertDoesNotExist()
        compose.awaitAssertion { compose.onNodeWithTag("main_list").performScrollToNode(hasTestTag("notebook_empty_action")) }
        compose.onNodeWithTag("notebook_empty_action").performClick()
        compose.onNodeWithTag("tab_Discover").assertIsSelected()
        compose.onNodeWithTag("result_count").assertTextEquals("5 công thức")
    }

    @Test fun searchOnlyMatchesSavedRecipesAndClearDoesNotRemoveBookmarks() {
        start()
        saveFromHome("thit-kho-trung", "canh-rau-ngot")
        compose.onNodeWithTag("notebook_search").performTextInput("NUOC   DUA")
        compose.onNodeWithTag("notebook_search").performImeAction()
        compose.awaitAssertion { compose.onNodeWithTag("notebook_results").assertTextEquals("Kết quả: 1 / 2 món đã lưu") }
        compose.onNodeWithTag("open_thit-kho-trung").assertExists()
        compose.onNodeWithTag("open_canh-rau-ngot").assertDoesNotExist()
        compose.onNodeWithTag("notebook_search").performTextReplacement("dau hu")
        compose.onNodeWithTag("notebook_search").performImeAction()
        compose.awaitAssertion { compose.onNodeWithTag("main_list").performScrollToNode(hasTestTag("notebook_empty_action")) }
        compose.onNodeWithTag("notebook_no_matches").assertExists()
        compose.onNodeWithTag("notebook_empty").assertDoesNotExist()
        compose.onNodeWithTag("notebook_empty_action").performClick()
        compose.onNodeWithTag("main_list").performScrollToNode(hasTestTag("notebook_count"))
        compose.onNodeWithTag("notebook_count").assertTextEquals("2 món đã lưu")
        compose.awaitAssertion { compose.onNodeWithTag("main_list").performScrollToNode(hasTestTag("open_thit-kho-trung")) }
        compose.onNodeWithTag("open_thit-kho-trung").assertExists()
    }

    @Test fun removingLastMatchThenUndoRestoresRecipeAndQueryAcrossTabs() {
        start()
        saveFromHome("thit-kho-trung")
        compose.onNodeWithTag("notebook_search").performTextInput("trung")
        compose.onNodeWithTag("notebook_search").performImeAction()
        remove("thit-kho-trung")
        compose.onNodeWithTag("notebook_empty").assertExists()
        compose.onNodeWithText("Hoàn tác").assertIsDisplayed()
        compose.onNodeWithTag("tab_Discover").performClick()
        compose.onNodeWithText("Hoàn tác").performClick()
        compose.onNodeWithTag("tab_Notebook").performClick()
        compose.onNodeWithTag("notebook_search").assertTextContains("trung")
        compose.onNodeWithTag("notebook_count").assertTextEquals("1 món đã lưu")
        compose.onNodeWithTag("open_thit-kho-trung").performClick()
        compose.onNodeWithTag("detail_save").assertIsOn()
    }

    @Test fun consecutiveRemovalsUndoTogetherWithoutDuplicateRecipes() {
        start()
        saveFromHome("thit-kho-trung", "canh-rau-ngot")
        remove("thit-kho-trung")
        remove("canh-rau-ngot")
        compose.onNodeWithText("Đã bỏ lưu 2 món").assertIsDisplayed()
        compose.onNodeWithText("Hoàn tác").performClick()
        compose.onNodeWithTag("main_list").performScrollToNode(hasTestTag("notebook_count"))
        compose.onNodeWithTag("notebook_count").assertTextEquals("2 món đã lưu")
        compose.onAllNodesWithTag("open_thit-kho-trung").assertCountEquals(1)
        compose.onNodeWithTag("main_list").performScrollToNode(hasTestTag("open_canh-rau-ngot"))
        compose.onAllNodesWithTag("open_canh-rau-ngot").assertCountEquals(1)
    }

    @Test fun pendingUndoAndSearchSurviveStateRestoration() {
        val restoration = StateRestorationTester(compose)
        val container = FakeTestContainer()
        restoration.setContent { ComNhaLaCanhTheme { MainScreen(container = container) } }
        saveFromHome("thit-kho-trung")
        compose.onNodeWithTag("notebook_search").performTextInput("thit")
        compose.onNodeWithTag("notebook_search").performImeAction()
        remove("thit-kho-trung")
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Hoàn tác").performClick()
        compose.onNodeWithTag("notebook_search").assertTextContains("thit")
        compose.onNodeWithTag("notebook_count").assertTextEquals("1 món đã lưu")
        compose.onNodeWithTag("open_thit-kho-trung").performClick()
        compose.onNodeWithTag("detail_back").performClick()
        compose.onNodeWithTag("notebook_search").assertTextContains("thit")
    }

    @Test fun laterExplicitSaveTakesPrecedenceOverPendingUndo() {
        start()
        saveFromHome("thit-kho-trung", "canh-rau-ngot")
        remove("thit-kho-trung")
        remove("canh-rau-ngot")
        compose.onNodeWithTag("notebook_empty").assertExists()
        compose.onNodeWithTag("tab_Discover").performClick()
        compose.onNodeWithTag("main_list").performScrollToNode(hasTestTag("save_thit-kho-trung"))
        compose.onNodeWithTag("save_thit-kho-trung").performClick()
        compose.onNodeWithText("Hoàn tác").performClick()
        compose.onNodeWithTag("tab_Notebook").performClick()
        compose.onNodeWithTag("notebook_count").assertTextEquals("2 món đã lưu")
    }

    @Test fun removeAndUndoRemainReachableAtLargeText() {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                ComNhaLaCanhTheme { MainScreen(container = FakeTestContainer()) }
            }
        }
        saveFromHome("thit-kho-trung")
        remove("thit-kho-trung")
        compose.onNodeWithText("Hoàn tác").assertIsDisplayed().performClick()
        compose.onNodeWithTag("main_list").performScrollToNode(hasTestTag("notebook_search"))
        compose.onNodeWithTag("notebook_search").performTextInput("banh")
        compose.onNodeWithTag("notebook_search").performImeAction()
        compose.awaitAssertion { compose.onNodeWithTag("main_list").performScrollToNode(hasTestTag("notebook_empty_action")) }
        compose.onNodeWithTag("notebook_empty_action").assertIsDisplayed().performClick()
        compose.awaitAssertion { compose.onNodeWithTag("main_list").performScrollToNode(hasTestTag("open_thit-kho-trung")) }
        compose.onNodeWithTag("open_thit-kho-trung").performClick()
        compose.onNodeWithTag("recipe_detail").assertExists()
    }
}
