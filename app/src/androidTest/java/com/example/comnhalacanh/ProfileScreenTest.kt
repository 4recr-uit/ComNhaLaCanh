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
import com.example.comnhalacanh.ui.AppRoot
import com.example.comnhalacanh.ui.home.MainScreen
import com.example.comnhalacanh.ui.theme.ComNhaLaCanhTheme
import org.junit.Rule
import org.junit.Test

class ProfileScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private fun start() { compose.setContent { ComNhaLaCanhTheme { MainScreen(container = FakeTestContainer()) } } }
    private fun profile() { compose.onNodeWithTag("tab_Profile").performClick() }
    private fun edit() {
        compose.onNodeWithTag("profile_list").performScrollToNode(hasTestTag("profile_edit_taste"))
        compose.onNodeWithTag("profile_edit_taste").performClick()
    }
    private fun choose(id: String) {
        compose.onNodeWithTag("taste_list").performScrollToNode(hasTestTag("taste_$id"))
        compose.onNodeWithTag("taste_$id").performClick()
    }
    private fun summary(text: String) {
        compose.onNodeWithTag("profile_list").performScrollToNode(hasText(text))
        compose.onNodeWithText(text).assertIsDisplayed()
    }

    @Test fun notebookCountUsesSharedBookmarksAndOpensNotebook() {
        start()
        profile()
        compose.onNodeWithTag("profile_guest").assertExists()
        compose.onNodeWithTag("profile_list").performScrollToNode(hasTestTag("profile_notebook"))
        compose.onNodeWithTag("profile_notebook").performClick()
        compose.onNodeWithTag("notebook_empty").assertExists()
        compose.onNodeWithTag("tab_Home").performClick()
        compose.onNodeWithTag("main_list").performScrollToNode(hasTestTag("save_thit-kho-trung"))
        compose.onNodeWithTag("save_thit-kho-trung").performClick()
        profile()
        compose.onNodeWithTag("profile_list").performScrollToNode(hasTestTag("profile_notebook"))
        compose.onNodeWithTag("profile_notebook").assertTextContains("1 món đã lưu · Mở sổ tay")
        compose.onNodeWithTag("profile_notebook").performClick()
        compose.onNodeWithTag("save_thit-kho-trung").performClick()
        profile()
        compose.onNodeWithTag("profile_notebook").assertTextContains("Chưa lưu món nào. Ghé bếp tìm món bạn thích.")
    }

    @Test fun saveSyncsGroupsWithHomeAndClearOnlyAppliesOnSave() {
        start(); profile(); edit()
        compose.onNodeWithTag("main_bottom_bar").assertDoesNotExist()
        compose.onNodeWithTag("taste_save").assertIsNotEnabled()
        choose("mild"); choose("medium")
        compose.onNodeWithTag("taste_mild").assertIsNotSelected()
        compose.onNodeWithTag("taste_medium").assertIsSelected()
        choose("vegetables"); choose("shrimp")
        compose.onNodeWithTag("taste_save").performClick()
        summary("Không thích tôm")
        compose.onNodeWithTag("tab_Home").performClick()
        compose.onNodeWithTag("main_list").performScrollToNode(hasText("Cay vừa"))
        compose.onNodeWithText("Cay vừa").assertIsDisplayed()
        profile(); edit()
        choose("clear")
        compose.onNodeWithTag("taste_save").performClick()
        compose.onNodeWithTag("profile_list").performScrollToNode(hasTestTag("profile_taste_empty"))
        compose.onNodeWithTag("profile_taste_empty").assertExists()
    }

    @Test fun dirtyBackCanContinueOrDiscardAndCleanBackDoesNotPrompt() {
        start(); profile(); edit()
        compose.onNodeWithTag("taste_back").performClick()
        compose.onNodeWithTag("taste_discard").assertDoesNotExist()
        edit(); choose("mild")
        pressBack()
        compose.onNodeWithTag("taste_keep_editing").performClick()
        compose.onNodeWithTag("taste_mild").assertIsSelected()
        compose.onNodeWithTag("taste_back").performClick()
        compose.onNodeWithTag("taste_discard").performClick()
        compose.onNodeWithTag("tab_Profile").assertIsSelected()
        edit()
        compose.onNodeWithTag("taste_list").performScrollToNode(hasTestTag("taste_mild"))
        compose.onNodeWithTag("taste_mild").assertIsNotSelected()
        compose.onNodeWithTag("taste_save").assertIsNotEnabled()
    }

    @Test fun draftAndDiscardDialogSurviveRestorationWithoutCommitting() {
        val restoration = StateRestorationTester(compose)
        val container = FakeTestContainer()
        restoration.setContent { ComNhaLaCanhTheme { MainScreen(container = container) } }
        profile(); edit(); choose("mild"); choose("peanut")
        compose.onNodeWithTag("taste_back").performClick()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("taste_keep_editing").performClick()
        compose.onNodeWithTag("taste_peanut").assertIsOn()
        compose.onNodeWithTag("taste_save").performClick()
        restoration.emulateSavedInstanceStateRestore()
        summary("Không thích đậu phộng")
        edit()
        compose.onNodeWithTag("taste_list").performScrollToNode(hasTestTag("taste_mild"))
        compose.onNodeWithTag("taste_mild").assertIsSelected()
        compose.onNodeWithTag("taste_save").assertIsNotEnabled()
    }

    @Test fun narrowLargeTextKeepsEditingAndSaveReachable() {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                ComNhaLaCanhTheme { Box(Modifier.width(320.dp)) { MainScreen(container = FakeTestContainer()) } }
            }
        }
        profile(); edit(); choose("mushroom")
        compose.onNodeWithTag("taste_mushroom").assertHeightIsAtLeast(48.dp).assertIsOn()
        compose.onNodeWithTag("taste_save").assertIsDisplayed().performClick()
        summary("Không thích nấm")
    }

    @Test fun signInReturnsToProfileWithSavedPreferences() {
        compose.setContent { ComNhaLaCanhTheme { AppRoot(container = FakeTestContainer()) } }
        compose.onNodeWithText("Khám phá trước").performScrollTo().performClick()
        profile(); edit(); choose("mild")
        compose.onNodeWithTag("taste_save").performClick()
        compose.onNodeWithTag("profile_list").performScrollToNode(hasTestTag("profile_sign_in"))
        compose.onNodeWithTag("profile_sign_in").performClick()
        compose.onNodeWithText("Chào mừng bạn trở về").assertExists()
        pressBack()
        compose.onNodeWithTag("tab_Profile").assertIsSelected()
        summary("Ít cay")
    }
}
