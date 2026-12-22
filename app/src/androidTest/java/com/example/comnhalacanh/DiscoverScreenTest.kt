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

class DiscoverScreenTest {
    @get:Rule val compose = createComposeRule()

    private fun start() {
        compose.setContent { ComNhaLaCanhTheme { MainScreen(container = FakeTestContainer()) } }
        compose.onNodeWithTag("tab_Discover").performClick()
    }

    private fun openFilters() {
        compose.onNodeWithTag("main_list").performScrollToNode(hasTestTag("open_filters"))
        compose.onNodeWithTag("open_filters").performClick()
    }

    @Test fun searchesFullIngredientsAndClearingQueryKeepsCategory() {
        start()
        compose.onNodeWithTag("recipe_search").performTextInput("NUOC   DUA")
        compose.onNodeWithTag("recipe_search").performImeAction()
        // Auto scope falls back to single-ingredient matching only:
        // tofu must NOT match ("nước" in ingredients + "đưa cơm" in summary).
        compose.awaitAssertion { compose.onNodeWithTag("result_count").assertTextEquals("1 công thức") }
        compose.onNodeWithTag("ingredient_match_notice").assertExists()
        compose.onNodeWithTag("open_thit-kho-trung").assertExists()
        compose.onNodeWithTag("open_dau-hu").assertDoesNotExist()
        compose.onNodeWithTag("open_canh-rau-ngot").assertDoesNotExist()
        compose.onNodeWithTag("clear_query").performClick()
        compose.onNodeWithTag("category_${R.string.discover_vegetable}").performClick()
        compose.onNodeWithTag("recipe_search").performTextInput("toi")
        compose.onNodeWithTag("clear_query").performClick()
        compose.onNodeWithTag("category_${R.string.discover_vegetable}").assertIsSelected()
        compose.awaitAssertion { compose.onNodeWithTag("result_count").assertTextEquals("2 công thức") }
    }

    @Test fun sheetOnlyAppliesConfirmedDraftAndResetCanBeCancelled() {
        start()
        openFilters()
        compose.onNodeWithTag("duration_15").performClick()
        compose.awaitAssertion { compose.onNodeWithTag("apply_filters").assertTextContains("Xem kết quả (2)") }
        compose.onNodeWithTag("close_filters").performClick()
        compose.awaitAssertion { compose.onNodeWithTag("result_count").assertTextEquals("5 công thức") }
        openFilters()
        compose.onNodeWithTag("duration_0").assertIsSelected()
        compose.onNodeWithTag("duration_15").performClick()
        compose.onNodeWithTag("apply_filters").performClick()
        compose.awaitAssertion { compose.onNodeWithTag("result_count").assertTextEquals("2 công thức") }
        openFilters()
        compose.onNodeWithTag("reset_filters").performClick()
        compose.onNodeWithTag("close_filters").performClick()
        compose.awaitAssertion { compose.onNodeWithTag("result_count").assertTextEquals("2 công thức") }
        openFilters()
        compose.onNodeWithTag("reset_filters").performClick()
        compose.onNodeWithTag("apply_filters").performClick()
        compose.awaitAssertion { compose.onNodeWithTag("result_count").assertTextEquals("5 công thức") }
    }

    @Test fun incompatibleFiltersShowEmptyStateAndClearAllRecovers() {
        start()
        compose.onNodeWithTag("category_${R.string.discover_main}").performClick()
        openFilters()
        compose.onNodeWithTag("duration_15").performClick()
        compose.onNodeWithTag("apply_filters").performClick()
        compose.awaitAssertion { compose.onNodeWithTag("result_count").assertTextEquals("1 công thức") }
        openFilters()
        compose.onNodeWithTag("saved_only").performScrollTo().performClick()
        compose.onNodeWithTag("apply_filters").performClick()
        compose.awaitAssertion { compose.onNodeWithTag("result_count").assertTextEquals("0 công thức") }
        compose.onNodeWithTag("main_list").performScrollToNode(hasTestTag("clear_discovery"))
        compose.onNodeWithTag("clear_discovery").performClick()
        compose.awaitAssertion { compose.onNodeWithTag("result_count").assertTextEquals("5 công thức") }
        compose.onNodeWithTag("category_${R.string.discover_all}").assertIsSelected()
    }

    @Test fun savedOnlyUpdatesAfterRemovingBookmarkInDetails() {
        start()
        compose.onNodeWithTag("main_list").performScrollToNode(hasTestTag("save_thit-kho-trung"))
        compose.onNodeWithTag("save_thit-kho-trung").performClick()
        openFilters()
        compose.onNodeWithTag("saved_only").performScrollTo().performClick()
        compose.onNodeWithTag("apply_filters").performClick()
        compose.onNodeWithTag("main_list").performScrollToNode(hasTestTag("open_thit-kho-trung"))
        compose.onNodeWithTag("open_thit-kho-trung").performClick()
        compose.onNodeWithTag("detail_save").performClick()
        compose.onNodeWithTag("detail_back").performClick()
        compose.onNodeWithTag("main_list").performScrollToNode(hasTestTag("result_count"))
        compose.awaitAssertion { compose.onNodeWithTag("result_count").assertTextEquals("0 công thức") }
        openFilters()
        compose.onNodeWithTag("saved_only").assertIsOn()
    }

    @Test fun queryAndAppliedFiltersSurviveRestorationAndTabSwitch() {
        val restoration = StateRestorationTester(compose)
        val container = FakeTestContainer()
        restoration.setContent { ComNhaLaCanhTheme { MainScreen(container = container) } }
        compose.onNodeWithTag("tab_Discover").performClick()
        compose.onNodeWithTag("recipe_search").performTextInput("rau")
        compose.onNodeWithTag("recipe_search").performImeAction()
        openFilters()
        compose.onNodeWithTag("duration_15").performClick()
        compose.onNodeWithTag("apply_filters").performClick()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("recipe_search").assertTextContains("rau")
        compose.awaitAssertion { compose.onNodeWithTag("result_count").assertTextEquals("1 công thức") }
        compose.onNodeWithTag("tab_Home").performClick()
        compose.onNodeWithTag("tab_Discover").performClick()
        compose.awaitAssertion { compose.onNodeWithTag("result_count").assertTextEquals("1 công thức") }
        openFilters()
        compose.onNodeWithTag("duration_15").assertIsSelected()
    }

    @Test fun sheetControlsRemainReachableAtLargeText() {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                ComNhaLaCanhTheme { MainScreen(container = FakeTestContainer()) }
            }
        }
        compose.onNodeWithTag("tab_Discover").performClick()
        openFilters()
        compose.onNodeWithTag("duration_30").performScrollTo().performClick()
        compose.onNodeWithTag("sort_quickest").performScrollTo().performClick()
        compose.onNodeWithTag("apply_filters").assertIsDisplayed().performClick()
        compose.onNodeWithTag("main_list").performScrollToNode(hasTestTag("open_rau-muong"))
        compose.onNodeWithTag("open_rau-muong").performClick()
        compose.onNodeWithTag("recipe_detail").assertExists()
    }
}
