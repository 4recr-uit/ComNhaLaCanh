package com.example.comnhalacanh

import android.content.Context
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.example.comnhalacanh.data.GuestKitchen
import com.example.comnhalacanh.ui.fridge.PantryItem
import com.example.comnhalacanh.ui.home.MainScreen
import com.example.comnhalacanh.ui.profile.TastePreferences
import com.example.comnhalacanh.ui.theme.ComNhaLaCanhTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class KitchenFlowTest {
    @get:Rule val compose = createComposeRule()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun newCompositionLoadsFridgeAndSavedRecipeFromDevice() {
        val store = context.getSharedPreferences("kitchen_ui_test", Context.MODE_PRIVATE)
        val generation = mutableIntStateOf(0)
        try {
            GuestKitchen().persist(store)
            compose.setContent {
                key(generation.intValue) {
                    ComNhaLaCanhTheme {
                        MainScreen(preferences = store, container = FakeTestContainer(preferences = store))
                    }
                }
            }
            compose.onNodeWithTag("open_fridge").performClick()
            compose.onNodeWithTag("fridge_quick_trung-ga").performClick()
            compose.onNodeWithTag("fridge_quantity").performTextInput("3")
            compose.onNodeWithTag("fridge_save").performClick()
            compose.onNodeWithTag("fridge_back").performClick()
            compose.onNodeWithTag("main_list").performScrollToNode(hasTestTag("save_thit-kho-trung"))
            compose.onNodeWithTag("save_thit-kho-trung").performClick()
            compose.runOnIdle { generation.intValue++ }
            compose.onNodeWithTag("open_fridge").performClick()
            compose.onNodeWithTag("fridge_content").performScrollToNode(hasText("3 quả"))
            compose.onNodeWithText("3 quả").assertIsDisplayed()
            compose.onNodeWithTag("fridge_back").performClick()
            compose.onNodeWithTag("tab_Notebook").performClick()
            compose.onNodeWithTag("open_thit-kho-trung").assertExists()
        } finally {
            context.deleteSharedPreferences("kitchen_ui_test")
        }
    }

    @Test fun homeSuggestionsReturnHomeOnBackAndEditOpensFridge() {
        val store = context.getSharedPreferences("kitchen_home_suggest_test", Context.MODE_PRIVATE)
        try {
            GuestKitchen(items = listOf(PantryItem("trung-ga", 2.0, "qua"))).persist(store)
            compose.setContent {
                ComNhaLaCanhTheme {
                    MainScreen(preferences = store, container = FakeTestContainer(preferences = store))
                }
            }
            compose.onNodeWithTag("home_suggest").performClick()
            compose.onNodeWithTag("suggestions_back").performClick()
            compose.onNodeWithTag("main_list").assertIsDisplayed()

            compose.onNodeWithTag("home_suggest").performClick()
            compose.onNodeWithTag("edit_fridge").performClick()
            compose.onNodeWithTag("fridge_screen").assertIsDisplayed()
        } finally {
            context.deleteSharedPreferences("kitchen_home_suggest_test")
        }
    }

    @Test fun guestStorageRoundTripsAndContextRespectsPortionsAndAvoidedIngredients() {
        val store = context.getSharedPreferences("kitchen_test", Context.MODE_PRIVATE)
        val sample = GuestKitchen(
            items = listOf(PantryItem("thit-ba-chi", 0.3, "kg"), PantryItem("trung-ga", null, "qua")),
            servings = 4, maxMinutes = 45, savedIds = listOf("thit-kho-trung"),
            tastes = TastePreferences(listOf("soup", "shrimp")),
        )
        try {
            sample.persist(store)
            val restored = GuestKitchen.load(store)
            assertEquals(sample.copy(items = restored.items), restored)
            assertEquals("thit-ba-chi", restored.items[0].ingredientId)
            assertEquals("trung-ga", restored.items[1].ingredientId)
            assertEquals("qua", restored.items[1].unit)
            assertTrue("shrimp" in restored.tastes.selected)
        } finally {
            context.deleteSharedPreferences("kitchen_test")
        }
    }

    @Test fun servingsScaleTheIngredientsAndMacroTotalAndCarryThroughToChat() {
        compose.setContent { ComNhaLaCanhTheme { MainScreen(container = FakeTestContainer(), user = signedInTestUser) } }
        compose.onNodeWithTag("main_list").performScrollToNode(hasTestTag("open_thit-kho-trung"))
        compose.onNodeWithTag("open_thit-kho-trung").performClick()
        val detail = compose.onNodeWithTag("detail_list")
        detail.performScrollToNode(hasTestTag("detail_servings_decrease"))
        repeat(2) { compose.onNodeWithTag("detail_servings_decrease").performClick() }
        compose.onNodeWithTag("detail_servings_value").assertTextEquals("2")
        // Servings update immediately; ingredient quantities arrive after the ViewModel debounce.
        compose.awaitAssertion {
            detail.performScrollToNode(hasText("250 g"))
            compose.onNodeWithText("250 g").assertIsDisplayed()
        }
        detail.performScrollToNode(hasTestTag("nutrition_total"))
        compose.onNodeWithText("320 kcal").assertExists()
        compose.onNodeWithTag("nutrition_total").performClick()
        detail.performScrollToNode(hasText("640 kcal"))
        compose.onNodeWithText("640 kcal").assertIsDisplayed()
        detail.performScrollToNode(hasTestTag("detail_ask_ai"))
        compose.onNodeWithTag("detail_ask_ai").performClick()
        compose.onNodeWithTag("ai_recipe_context").assertExists()
        compose.onNodeWithTag("ai_input").assertTextContains("2 người", substring = true)
        compose.onNodeWithTag("ai_send").performClick()
        compose.awaitAssertion {
            compose.onNodeWithTag("ai_messages").performScrollToNode(hasText("Thịt ba chỉ · 250 g", substring = true))
            compose.onNodeWithText("Thịt ba chỉ · 250 g", substring = true).assertIsDisplayed()
        }
        compose.onNodeWithTag("close_ai").performClick()
        compose.onNodeWithTag("detail_name").assertTextEquals("Thịt kho trứng")
        detail.performScrollToNode(hasTestTag("detail_servings_value"))
        compose.onNodeWithTag("detail_servings_value").assertTextEquals("2")
    }
}
