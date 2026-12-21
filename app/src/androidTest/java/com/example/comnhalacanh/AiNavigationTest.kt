package com.example.comnhalacanh

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso.pressBack
import com.example.comnhalacanh.ui.home.MainScreen
import com.example.comnhalacanh.ui.theme.ComNhaLaCanhTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AiNavigationTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun centralActionOpensFromEveryTabAndKeepsSelectedDestination() {
        compose.setContent { ComNhaLaCanhTheme { MainScreen(container = FakeTestContainer(), user = signedInTestUser) } }
        listOf("Home", "Discover", "Notebook", "Profile").forEach { tab ->
            compose.onNodeWithTag("tab_$tab").performClick()
            compose.onNodeWithContentDescription("Mở trợ lý Bếp AI").performClick()
            compose.onNodeWithTag("ai_chat").assertExists()
            compose.onNodeWithTag("ai_demo_badge").assertIsDisplayed()
            compose.onNodeWithTag("open_ai").assertIsSelected()
            compose.onNodeWithTag("tab_$tab").assertIsNotSelected()
            compose.onNodeWithTag("close_ai").performClick()
            compose.onNodeWithTag("tab_$tab").assertIsSelected()
        }
    }

    @Test fun systemBackAndStateRestorationKeepDiscoveryQuery() {
        val restoration = StateRestorationTester(compose)
        val container = FakeTestContainer()
        restoration.setContent { ComNhaLaCanhTheme { MainScreen(container = container, user = signedInTestUser) } }
        compose.onNodeWithTag("tab_Discover").performClick()
        compose.onNodeWithTag("recipe_search").performTextInput("dau hu")
        compose.onNodeWithTag("recipe_search").performImeAction()
        compose.onNodeWithTag("open_ai").performClick()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("ai_chat").assertExists()
        pressBack()
        compose.onNodeWithTag("ai_chat").assertDoesNotExist()
        compose.onNodeWithTag("tab_Discover").assertIsSelected()
        compose.onNodeWithTag("recipe_search").assertTextContains("dau hu")
    }

    @Test fun narrowLargeTextNavigationHasReachableCenterActionAndTabs() {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                ComNhaLaCanhTheme { Box(Modifier.width(320.dp)) { MainScreen(container = FakeTestContainer(), user = signedInTestUser) } }
            }
        }
        val discover = compose.onNodeWithTag("tab_Discover").fetchSemanticsNode().boundsInRoot
        val ai = compose.onNodeWithTag("open_ai").assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).fetchSemanticsNode().boundsInRoot
        val notebook = compose.onNodeWithTag("tab_Notebook").fetchSemanticsNode().boundsInRoot
        assertTrue(discover.right <= ai.left && ai.right <= notebook.left)
        listOf("Home", "Discover", "Notebook", "Profile").forEach { tab ->
            compose.onNodeWithTag("tab_$tab").assertIsDisplayed().assertWidthIsAtLeast(48.dp).performClick().assertIsSelected()
        }
        compose.onNodeWithTag("open_ai").assertIsDisplayed().performClick()
        compose.onNodeWithTag("ai_input").assertIsDisplayed()
        compose.onNodeWithTag("ai_send").assertIsDisplayed().assertWidthIsAtLeast(48.dp)
        compose.onNodeWithTag("close_ai").assertIsDisplayed().performClick()
        compose.onNodeWithTag("tab_Profile").assertIsSelected()
    }

    @Test fun recipeDetailStillHidesBottomNavigation() {
        compose.setContent { ComNhaLaCanhTheme { MainScreen(container = FakeTestContainer(), user = signedInTestUser) } }
        compose.onNodeWithTag("main_list").performScrollToNode(hasTestTag("open_thit-kho-trung"))
        compose.onNodeWithTag("open_thit-kho-trung").performClick()
        compose.onNodeWithTag("main_bottom_bar").assertDoesNotExist()
        compose.onNodeWithTag("open_ai").assertDoesNotExist()
        compose.onNodeWithTag("detail_back").performClick()
        compose.onNodeWithTag("open_ai").assertIsDisplayed()
    }
}
