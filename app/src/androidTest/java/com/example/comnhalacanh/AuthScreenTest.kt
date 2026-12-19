package com.example.comnhalacanh

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.Density
import com.example.comnhalacanh.ui.auth.AuthRoute
import com.example.comnhalacanh.ui.theme.ComNhaLaCanhTheme
import org.junit.Rule
import org.junit.Test

class AuthScreenTest {
    @get:Rule val compose = createComposeRule()

    private fun launch(fontScale: Float = 1f) {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                ComNhaLaCanhTheme { AuthRoute() }
            }
        }
    }

    @Test
    fun emptyLoginShowsBothErrorsAndDoesNotPretendToAuthenticate() {
        launch()
        compose.onNodeWithTag("submit").performScrollTo().performClick()
        compose.onNodeWithText("Nhập địa chỉ email hợp lệ, ví dụ ban@example.com.").assertExists()
        compose.onNodeWithText("Bạn chưa nhập mật khẩu.").assertExists()
        compose.onNodeWithText("Bản xem trước giao diện").assertDoesNotExist()
    }

    @Test
    fun registrationValidatesConfirmationThenShowsExplicitPreview() {
        launch()
        compose.onNodeWithText("Đăng ký", substring = false).performScrollTo().performClick()
        compose.onNodeWithTag("name").performScrollTo().performTextInput("Ha Nguyen")
        compose.onNodeWithTag("email").performScrollTo().performTextInput("ha@example.com")
        compose.onNodeWithTag("password").performScrollTo().performTextInput("bep nha cua chung ta")
        compose.onNodeWithTag("confirmation").performScrollTo().performTextInput("wrong")
        compose.onNodeWithTag("submit").performScrollTo().performClick()
        compose.onNodeWithText("Mật khẩu nhập lại chưa trùng khớp.").assertExists()
        compose.onNodeWithTag("confirmation").performScrollTo().performTextReplacement("bep nha cua chung ta")
        compose.onNodeWithTag("submit").performScrollTo().performClick()
        val notice = compose.onNodeWithText("Thông tin đã đúng định dạng. Bản xem trước chưa đăng nhập hoặc tạo tài khoản thật.")
        // Dialog visibility can lag Compose idleness while the Android IME window closes.
        compose.waitUntil(timeoutMillis = 5_000) {
            try { notice.assertIsDisplayed(); true } catch (_: AssertionError) { false }
        }
    }

    @Test
    fun passwordCanBeRevealedAndHidden() {
        launch()
        compose.onNodeWithContentDescription("Hiện mật khẩu").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Ẩn mật khẩu").assertExists().performClick()
        compose.onNodeWithContentDescription("Hiện mật khẩu").assertExists()
    }

    @Test
    fun resetOnlyNeedsEmailAndExplainsThatNoEmailWasSent() {
        launch()
        compose.onNodeWithText("Quên mật khẩu?").performScrollTo().performClick()
        compose.onNodeWithTag("password").assertDoesNotExist()
        compose.onNodeWithTag("email").performTextInput("ha@example.com")
        compose.onNodeWithTag("submit").performScrollTo().performClick()
        compose.onNodeWithText("Email đã đúng định dạng. Bản xem trước chưa gửi email đặt lại mật khẩu.").assertIsDisplayed()
        compose.onNodeWithText("Đã hiểu").performClick()
        compose.onNodeWithText("Về đăng nhập").performScrollTo().performClick()
        compose.onNodeWithTag("password").assertExists()
    }

    @Test
    fun largeTextCanStillReachPrimaryActionAndRegistration() {
        launch(fontScale = 2f)
        compose.onNodeWithTag("submit").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Đăng ký", substring = false).performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithTag("confirmation").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun googleButtonDoesNotCreateAFakeAuthenticatedSession() {
        launch()
        compose.onNodeWithText("Đăng nhập với Google").performScrollTo().performClick()
        compose.onNodeWithText("Đăng nhập Google chưa khả dụng trong bản xem trước này. Chưa có tài khoản nào được kết nối.").assertIsDisplayed()
    }
}
