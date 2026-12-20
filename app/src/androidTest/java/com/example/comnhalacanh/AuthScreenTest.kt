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
import com.example.comnhalacanh.data.auth.*
import com.example.comnhalacanh.data.network.AuthFailure
import com.example.comnhalacanh.data.network.AuthFailureKind
import com.example.comnhalacanh.data.network.AuthResult
import com.example.comnhalacanh.ui.auth.AuthRoute
import com.example.comnhalacanh.ui.auth.AuthViewModel
import com.example.comnhalacanh.ui.theme.ComNhaLaCanhTheme
import org.junit.Rule
import org.junit.Test

class AuthScreenTest {
    @get:Rule val compose = createComposeRule()

    private class TestTokenStore : TokenStore {
        var stored: StoredSession? = null
        override fun load(): TokenStoreRead = stored?.let { TokenStoreRead.Found(it) } ?: TokenStoreRead.Empty
        override fun save(session: StoredSession): Boolean { stored = session; return true }
        override fun clear(): Boolean { stored = null; return true }
    }

    private class TestAuthRepo : AuthRepository {
        var lastOtp: String? = null
        override suspend fun register(displayName: String, email: String, password: String): AuthResult<PendingRegistration> =
            AuthResult.Success(PendingRegistration("11111111-1111-4111-8111-111111111111", 600, 60))
        override suspend fun verifyEmail(registrationId: String, code: String): AuthResult<Unit> {
            lastOtp = code
            return AuthResult.Success(Unit)
        }
        override suspend fun resendVerification(registrationId: String): AuthResult<VerificationWindow> =
            AuthResult.Success(VerificationWindow(600, 60))
        override suspend fun login(email: String, password: String): AuthResult<LoginSession> =
            AuthResult.Failure(AuthFailure(AuthFailureKind.Unauthenticated, httpStatus = 401))
        override suspend fun refresh(refreshToken: String): AuthResult<SessionTokens> =
            AuthResult.Failure(AuthFailure(AuthFailureKind.Unauthenticated, httpStatus = 401))
        override suspend fun logout(refreshToken: String): AuthResult<Unit> = AuthResult.Success(Unit)
        override suspend fun me(accessToken: String): AuthResult<AuthUser> =
            AuthResult.Failure(AuthFailure(AuthFailureKind.Unauthenticated, httpStatus = 401))
    }

    private fun launch(fontScale: Float = 1f, viewModel: AuthViewModel? = null) {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                ComNhaLaCanhTheme { AuthRoute(viewModel = viewModel) }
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
    fun registrationNavigatesToVerifyEmailThenReturnsToLoginWithEmail() {
        val repo = TestAuthRepo()
        val sm = SessionManager(repo, TestTokenStore())
        val vm = AuthViewModel(repo, sm)
        launch(viewModel = vm)

        compose.onNodeWithText("Đăng ký", substring = false).performScrollTo().performClick()
        compose.onNodeWithTag("name").performScrollTo().performTextInput("Ha Nguyen")
        compose.onNodeWithTag("email").performScrollTo().performTextInput("ha@example.com")
        compose.onNodeWithTag("password").performScrollTo().performTextInput("bep nha cua chung ta")
        compose.onNodeWithTag("confirmation").performScrollTo().performTextInput("wrong")
        compose.onNodeWithTag("submit").performScrollTo().performClick()
        compose.onNodeWithText("Mật khẩu nhập lại chưa trùng khớp.").assertExists()

        compose.onNodeWithTag("confirmation").performScrollTo().performTextReplacement("bep nha cua chung ta")
        compose.onNodeWithTag("submit").performScrollTo().performClick()

        compose.waitUntil(timeoutMillis = 5_000) {
            try { compose.onNodeWithTag("verify_code_input").assertExists(); true } catch (_: AssertionError) { false }
        }
        compose.onNodeWithTag("verify_code_input").performScrollTo().performTextInput("001234")
        compose.onNodeWithTag("verify_confirm").performScrollTo().performClick()

        compose.waitUntil(timeoutMillis = 5_000) {
            try { compose.onNodeWithTag("email_verified_notice").assertIsDisplayed(); true } catch (_: AssertionError) { false }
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
    fun forgotPasswordShowsUnavailableNotice() {
        launch()
        compose.onNodeWithText("Quên mật khẩu?").performScrollTo().performClick()
        compose.onNodeWithText("Quên mật khẩu chưa khả dụng trong phiên bản này.").assertIsDisplayed()
        compose.onNodeWithText("Đã hiểu").performClick()
    }

    @Test
    fun largeTextCanStillReachPrimaryActionAndRegistration() {
        launch(fontScale = 2f)
        compose.onNodeWithTag("submit").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Đăng ký", substring = false).performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithTag("confirmation").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun googleButtonExplainsFeatureIsUnavailable() {
        launch()
        compose.onNodeWithText("Đăng nhập với Google").performScrollTo().performClick()
        compose.onNodeWithText("Đăng nhập Google chưa khả dụng trong phiên bản này.").assertIsDisplayed()
    }

    @Test
    fun unconfirmedLogoutNoticeStaysVisibleUntilDismissed() {
        var dismissed = false
        compose.setContent {
            ComNhaLaCanhTheme {
                AuthRoute(
                    logoutUnconfirmedNotice = true,
                    onDismissLogoutNotice = { dismissed = true },
                )
            }
        }
        compose.onNodeWithTag("auth_logout_notice").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("auth_logout_notice_dismiss").performScrollTo().performClick()
        assert(dismissed)
    }
}
