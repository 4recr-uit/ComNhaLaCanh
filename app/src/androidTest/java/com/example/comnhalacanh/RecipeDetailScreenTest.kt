package com.example.comnhalacanh

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.test.espresso.Espresso.pressBack
import com.example.comnhalacanh.ui.home.HomeRecipes
import com.example.comnhalacanh.ui.home.MainScreen
import com.example.comnhalacanh.ui.recipe.SampleRecipeDetails
import com.example.comnhalacanh.ui.theme.ComNhaLaCanhTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class RecipeDetailScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun openPorkFromHome() {
        compose.onNodeWithTag("main_list").performScrollToNode(hasTestTag("open_thit-kho-trung"))
        compose.onNodeWithTag("open_thit-kho-trung").performClick()
    }

    @Test fun homeOpensDetailAndSaveIsSharedWithNotebook() {
        compose.setContent { ComNhaLaCanhTheme { MainScreen(container = FakeTestContainer()) } }
        openPorkFromHome()
        compose.onNodeWithTag("detail_name").assertTextEquals("Thịt kho trứng")
        compose.onNodeWithTag("tab_Home").assertDoesNotExist()
        compose.onNodeWithTag("detail_save").performClick().assertIsOn()
        compose.onNodeWithTag("detail_back").performClick()
        compose.onNodeWithTag("tab_Home").assertIsSelected()
        compose.onNodeWithTag("open_thit-kho-trung").assertIsDisplayed()
        compose.onNodeWithTag("tab_Notebook").performClick()
        compose.onNodeWithTag("open_thit-kho-trung").performClick()
        compose.onNodeWithTag("detail_save").assertIsOn().performClick().assertIsOff()
        compose.onNodeWithTag("detail_back").performClick()
        compose.onNodeWithText("Sổ tay chờ món ngon đầu tiên").assertIsDisplayed()
    }

    @Test fun discoveryOpensMatchingRecipeAndSystemBackKeepsQuery() {
        compose.setContent { ComNhaLaCanhTheme { MainScreen(container = FakeTestContainer()) } }
        compose.onNodeWithTag("tab_Discover").performClick()
        compose.onNodeWithTag("recipe_search").performTextInput("dau hu")
        compose.activityRule.scenario.onActivity { activity ->
            val manager = activity.getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
            manager.hideSoftInputFromWindow(activity.window.decorView.windowToken, 0)
        }
        // "dầu ăn" + "dễ thương" in the greens recipe also match the backend's term search.
        compose.onNodeWithTag("main_list").performScrollToNode(hasTestTag("result_count"))
        compose.awaitAssertion { compose.onNodeWithTag("result_count").assertTextEquals("2 công thức") }
        compose.onNodeWithTag("main_list").performScrollToNode(hasTestTag("open_dau-hu"))
        compose.onNodeWithTag("open_dau-hu").performClick()
        compose.onNodeWithTag("detail_name").assertTextEquals("Đậu hũ sốt cà chua")
        compose.onNodeWithTag("detail_list").performScrollToNode(hasText("Đậu hũ chiên"))
        compose.onNodeWithText("Đậu hũ chiên").assertIsDisplayed()
        pressBack()
        compose.onNodeWithTag("tab_Discover").assertIsSelected()
        compose.onNodeWithTag("recipe_search").assertTextContains("dau hu")
        compose.onNodeWithText("Thịt kho trứng").assertDoesNotExist()
    }

    @Test fun detailAndSavedStateSurviveStateRestoration() {
        val restoration = StateRestorationTester(compose)
        val container = FakeTestContainer()
        restoration.setContent { ComNhaLaCanhTheme { MainScreen(container = container) } }
        openPorkFromHome()
        compose.onNodeWithTag("detail_save").performClick()
        compose.onNodeWithTag("detail_view_steps").performClick()
        compose.onNodeWithTag("detail_steps").assertIsDisplayed()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("recipe_detail").assertExists()
        compose.onNodeWithTag("detail_save").assertIsOn()
        compose.onNodeWithTag("detail_steps").assertIsDisplayed()
        compose.onNodeWithTag("detail_back").performClick()
        compose.onNodeWithTag("open_thit-kho-trung").assertIsDisplayed()
    }

    @Test fun stepsAndTipsRemainReachableAtLargeText() {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                ComNhaLaCanhTheme { MainScreen(container = FakeTestContainer()) }
            }
        }
        openPorkFromHome()
        compose.onNodeWithTag("detail_view_steps").assertIsDisplayed().performClick()
        compose.onNodeWithTag("detail_steps").assertIsDisplayed()
        compose.onNodeWithTag("detail_list").performScrollToNode(hasTestTag("detail_tips"))
        compose.onNodeWithTag("detail_tips").assertIsDisplayed()
        compose.onNodeWithTag("detail_back").assertIsDisplayed().performClick()
        compose.onNodeWithTag("tab_Home").assertIsSelected()
    }

    @Test fun allRecipesHaveCompleteReadableFixtures() {
        val resources = compose.activity.resources
        assertEquals(HomeRecipes.map { it.id }.toSet(), SampleRecipeDetails.keys)
        SampleRecipeDetails.values.forEach { detail ->
            assertTrue(detail.servings > 0)
            val ingredients = resources.getStringArray(detail.ingredients)
            val quantities = resources.getStringArray(detail.quantities)
            assertTrue(ingredients.isNotEmpty())
            assertEquals(ingredients.size, quantities.size)
            listOf(detail.ingredients, detail.quantities, detail.steps, detail.tips).forEach { id ->
                val entries = resources.getStringArray(id)
                assertTrue(entries.isNotEmpty() && entries.all { it.isNotBlank() })
            }
        }
    }
}
