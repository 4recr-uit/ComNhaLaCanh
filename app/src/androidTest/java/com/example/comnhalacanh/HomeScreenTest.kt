package com.example.comnhalacanh

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import com.example.comnhalacanh.ui.AppRoot
import com.example.comnhalacanh.ui.home.MainScreen
import com.example.comnhalacanh.ui.theme.ComNhaLaCanhTheme
import org.junit.Rule
import org.junit.Test

class HomeScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test fun guestEntryOpensHomeWithoutAuthentication() {
        compose.setContent { ComNhaLaCanhTheme { AppRoot(container = FakeTestContainer()) } }
        compose.onNodeWithText("Khám phá trước").performScrollTo().performClick()
        compose.onNodeWithTag("tab_Home").assertIsSelected()
        compose.onNodeWithTag("home_greeting").assertIsDisplayed()
    }

    @Test fun saveIsSharedAcrossHomeAndNotebook() {
        compose.setContent { ComNhaLaCanhTheme { MainScreen(container = FakeTestContainer()) } }
        compose.onNodeWithTag("main_list").performScrollToNode(hasTestTag("save_thit-kho-trung"))
        compose.onNodeWithTag("save_thit-kho-trung").performClick()
        compose.onNodeWithTag("tab_Notebook").performClick().assertIsSelected()
        compose.onNodeWithText("Thịt kho trứng").assertIsDisplayed()
        compose.onNodeWithTag("save_thit-kho-trung").performClick()
        compose.onNodeWithText("Sổ tay chờ món ngon đầu tiên").assertIsDisplayed()
    }

    @Test fun discoverySearchAcceptsUnaccentedVietnamese() {
        compose.setContent { ComNhaLaCanhTheme { MainScreen(container = FakeTestContainer()) } }
        compose.onNodeWithTag("tab_Discover").performClick()
        compose.onNodeWithTag("recipe_search").performTextInput("dau hu")
        compose.awaitAssertion { compose.onNodeWithText("Đậu hũ sốt cà chua").assertExists() }
        compose.awaitAssertion { compose.onNodeWithText("Thịt kho trứng").assertDoesNotExist() }
    }

    @Test fun tastesAreOnlyAppliedOnSave() {
        compose.setContent { ComNhaLaCanhTheme { MainScreen(container = FakeTestContainer()) } }
        compose.onNodeWithTag("main_list").performScrollToNode(hasTestTag("choose_taste"))
        compose.onNodeWithTag("choose_taste").performClick()
        compose.onNodeWithTag("taste_list").performScrollToNode(hasTestTag("taste_mild"))
        compose.onNodeWithTag("taste_mild").performClick()
        compose.onNodeWithTag("taste_back").performClick()
        compose.onNodeWithTag("taste_discard").performClick()
        compose.onNodeWithText("Ít cay").assertDoesNotExist()
        compose.onNodeWithTag("choose_taste").performClick()
        compose.onNodeWithTag("taste_list").performScrollToNode(hasTestTag("taste_mild"))
        compose.onNodeWithTag("taste_mild").performClick()
        compose.onNodeWithText("Lưu khẩu vị").performClick()
        compose.onNodeWithText("Ít cay").assertExists()
    }

    @Test fun navigationAndHomeActionRemainReachableAtLargeText() {
        compose.setContent {
            val current = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(current.density, 2f)) {
                ComNhaLaCanhTheme { MainScreen(container = FakeTestContainer()) }
            }
        }
        compose.onNodeWithTag("main_list").performScrollToNode(hasText("Tìm món hôm nay"))
        compose.onNodeWithText("Tìm món hôm nay").performClick()
        compose.onNodeWithTag("tab_Discover").assertIsSelected()
        compose.onNodeWithTag("tab_Profile").performClick().assertIsSelected()
    }
}
