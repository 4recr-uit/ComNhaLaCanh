package com.example.comnhalacanh

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.comnhalacanh.ui.home.MainScreen
import com.example.comnhalacanh.ui.theme.ComNhaLaCanhTheme
import org.junit.Rule
import org.junit.Test

class FridgeScreenTest {
    @get:Rule val compose = createComposeRule()

    private fun openFridge() {
        compose.onNodeWithTag("main_list").performScrollToNode(hasTestTag("open_fridge"))
        compose.onNodeWithTag("open_fridge").performClick()
    }

    @Test fun addEditDeleteAndSuggestWithTimeFilter() {
        compose.setContent { ComNhaLaCanhTheme { MainScreen(container = FakeTestContainer()) } }
        openFridge()

        compose.onNodeWithTag("fridge_quick_thit-ba-chi").performClick()
        compose.onNodeWithTag("fridge_unit").performClick()
        compose.onNodeWithText("kg").performClick()
        compose.onNodeWithTag("fridge_quantity").performTextReplacement("0,0001")
        compose.onNodeWithTag("fridge_save").performClick()
        compose.onNodeWithText("Nhập số dương có tối đa 2 chữ số thập phân hoặc để trống.").assertExists()
        compose.onNodeWithTag("fridge_quantity").performTextReplacement("0,5")
        compose.onNodeWithTag("fridge_save").performClick()
        compose.onNodeWithTag("fridge_content").performScrollToNode(hasText("0,5 kg"))
        compose.onNodeWithText("0,5 kg").assertIsDisplayed()

        compose.onNodeWithTag("fridge_edit_thit-ba-chi").performClick()
        compose.onNodeWithTag("fridge_quantity").assertTextContains("0,5")
        compose.onNodeWithTag("fridge_quantity").performTextReplacement("0.75")
        compose.onNodeWithTag("fridge_save").performClick()
        compose.onNodeWithText("0,75 kg").assertExists()

        compose.onNodeWithTag("fridge_delete_thit-ba-chi").performClick()
        compose.onNodeWithTag("fridge_content").performScrollToNode(hasText("Tủ lạnh đang chờ bạn"))
        compose.onNodeWithTag("fridge_content").performScrollToNode(hasTestTag("fridge_add_search"))
        compose.onNodeWithTag("fridge_add_search").performTextInput("rau muong")
        compose.awaitAssertion { compose.onNodeWithTag("fridge_content").performScrollToNode(hasTestTag("fridge_add_rau-muong")) }
        compose.onNodeWithTag("fridge_add_rau-muong").performClick()
        compose.onNodeWithTag("fridge_save").performClick()

        compose.onNodeWithTag("fridge_content").performScrollToNode(hasTestTag("fridge_time_filter"))
        compose.onNodeWithTag("fridge_time_filter").performClick()
        compose.onNodeWithText("15 phút").performClick()
        compose.onNodeWithTag("fridge_suggest").performClick()
        compose.onNodeWithTag("suggestion_list").performScrollToNode(hasTestTag("open_rau-muong"))
        compose.onNodeWithTag("open_rau-muong").assertExists()
        compose.onNodeWithTag("suggestions_back").performClick()
        compose.onNodeWithTag("fridge_content").performScrollToNode(hasTestTag("fridge_time_filter"))
        compose.onNodeWithTag("fridge_time_filter").assertTextContains("15 phút")
    }

    @Test fun ingredientDialogAndQuantityRestoreAfterRecreation() {
        val restoration = StateRestorationTester(compose)
        val container = FakeTestContainer()
        restoration.setContent { ComNhaLaCanhTheme { MainScreen(container = container) } }
        openFridge()
        compose.onNodeWithTag("fridge_quick_trung-ga").performClick()
        compose.onNodeWithTag("fridge_quantity").performTextInput("2,5")
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("fridge_quantity").assertTextContains("2,5")
        compose.onNodeWithTag("fridge_save").performClick()
        compose.onNodeWithTag("fridge_content").performScrollToNode(hasText("2,5 quả"))
        compose.onNodeWithText("2,5 quả").assertIsDisplayed()
    }

    @Test fun basicSeasoningsAddOnlyCheckedMissingItems() {
        compose.setContent { ComNhaLaCanhTheme { MainScreen(container = FakeTestContainer()) } }
        openFridge()

        compose.onNodeWithTag("fridge_content").performScrollToNode(hasTestTag("fridge_add_basics"))
        compose.onNodeWithTag("fridge_add_basics").performClick()
        compose.onNodeWithTag("basic_tieu").performClick()
        compose.onNodeWithTag("fridge_basics_confirm").performClick()

        // Rows are lazy, so scroll to each one; the count on Home proves the unchecked one was not added.
        listOf("nuoc-mam", "muoi", "duong", "dau-an", "toi", "hanh-tim", "hanh-la").forEach { id ->
            compose.onNodeWithTag("fridge_content").performScrollToNode(hasTestTag("fridge_edit_$id"))
        }
        compose.onNodeWithTag("fridge_back").performClick()
        compose.onNodeWithText("7 nguyên liệu cho 2 người").assertExists()
    }

    @Test fun screenRemainsReachableAt320DpAndLargeText() {
        compose.setContent {
            Box(Modifier.width(320.dp).height(800.dp)) {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                    ComNhaLaCanhTheme { MainScreen(container = FakeTestContainer()) }
                }
            }
        }
        openFridge()
        compose.onNodeWithTag("fridge_content").performScrollToNode(hasTestTag("fridge_add_search"))
        compose.onNodeWithTag("fridge_add_search").assertIsDisplayed()
        compose.onNodeWithTag("fridge_suggest").assertIsDisplayed()
    }
}
