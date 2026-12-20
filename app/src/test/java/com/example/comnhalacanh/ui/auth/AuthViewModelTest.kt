package com.example.comnhalacanh.ui.auth

import com.example.comnhalacanh.data.auth.*
import com.example.comnhalacanh.data.network.AuthFailure
import com.example.comnhalacanh.data.network.AuthFailureKind
import com.example.comnhalacanh.data.network.AuthResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest {
    private val testDispatcher = StandardTestDispatcher()
    private val regId = "11111111-1111-4111-8111-111111111111"
    private val userId = "22222222-2222-4222-8222-222222222222"
    private val accessToken = "A".repeat(43)
    private val refreshToken = "B".repeat(43)
    private var now = 1_700_000_000_000L

    @Before fun setUp() { Dispatchers.setMain(testDispatcher) }
    @After fun tearDown() { Dispatchers.resetMain() }

    private class FakeTokenStore : TokenStore {
        var stored: StoredSession? = null
        var saveResult: Boolean = true
        override fun load(): TokenStoreRead = stored?.let { TokenStoreRead.Found(it) } ?: TokenStoreRead.Empty
        override fun save(session: StoredSession): Boolean {
            if (!saveResult) return false
            stored = session
            return true
        }
        override fun clear(): Boolean { stored = null; return true }
    }

    private class FakeAuthRepo : AuthRepository {
        var registerHandler: suspend (String, String, String) -> AuthResult<PendingRegistration> = { _, _, _ ->
            AuthResult.Success(PendingRegistration("11111111-1111-4111-8111-111111111111", 600, 60))
        }
        var verifyHandler: suspend (String, String) -> AuthResult<Unit> = { _, _ -> AuthResult.Success(Unit) }
        var resendHandler: suspend (String) -> AuthResult<VerificationWindow> = {
            AuthResult.Success(VerificationWindow(600, 60))
        }
        var loginHandler: suspend (String, String) -> AuthResult<LoginSession> = { _, _ ->
            AuthResult.Failure(AuthFailure(AuthFailureKind.Unauthenticated))
        }
        var registerCalls = 0
        var verifyCalls = 0
        var resendCalls = 0
        var loginCalls = 0
        var lastOtp: String? = null
        var lastPassword: String? = null

        override suspend fun register(displayName: String, email: String, password: String): AuthResult<PendingRegistration> {
            registerCalls++
            lastPassword = password
            return registerHandler(displayName, email, password)
        }
        override suspend fun verifyEmail(registrationId: String, code: String): AuthResult<Unit> {
            verifyCalls++
            lastOtp = code
            return verifyHandler(registrationId, code)
        }
        override suspend fun resendVerification(registrationId: String): AuthResult<VerificationWindow> {
            resendCalls++
            return resendHandler(registrationId)
        }
        override suspend fun login(email: String, password: String): AuthResult<LoginSession> {
            loginCalls++
            lastPassword = password
            return loginHandler(email, password)
        }
        override suspend fun refresh(refreshToken: String): AuthResult<SessionTokens> =
            AuthResult.Failure(AuthFailure(AuthFailureKind.Unauthenticated))
        override suspend fun logout(refreshToken: String): AuthResult<Unit> = AuthResult.Success(Unit)
        override suspend fun me(accessToken: String): AuthResult<AuthUser> =
            AuthResult.Failure(AuthFailure(AuthFailureKind.Unauthenticated))
    }

    private fun createVm(repo: FakeAuthRepo): Pair<AuthViewModel, SessionManager> {
        val sm = SessionManager(repo, FakeTokenStore(), clockEpochMillis = { now })
        return AuthViewModel(repo, sm, clockEpochMillis = { now }) to sm
    }

    @Test fun registerVerifyWithLeadingZeroOtpThenReturnToLoginWithoutSession() = runTest(testDispatcher) {
        val repo = FakeAuthRepo()
        val (vm, sm) = createVm(repo)
        val unicodePass = "bếp nhà lá cành ấm áp"

        vm.switchDestination(AuthDestination.Register)
        vm.submitRegister("Nguyễn An", "an+test@example.com", unicodePass, unicodePass)
        advanceUntilIdle()

        assertEquals(unicodePass, repo.lastPassword)
        val state = vm.uiState.value
        assertEquals(AuthDestination.VerifyEmail, state.destination)
        assertNotNull(state.verification)
        assertEquals(regId, state.verification!!.registrationId)
        assertEquals("an+test@example.com", state.verification!!.email)
        assertEquals(now + 600_000L, state.verification!!.expiresAtEpochMillis)
        assertEquals(now + 60_000L, state.verification!!.resendAtEpochMillis)

        vm.submitVerifyEmail("004219")
        advanceUntilIdle()

        assertEquals("004219", repo.lastOtp)
        val afterVerify = vm.uiState.value
        assertEquals(AuthDestination.Login, afterVerify.destination)
        assertEquals("an+test@example.com", afterVerify.email)
        assertTrue(afterVerify.emailVerifiedNotice)
        assertNull(afterVerify.verification)
        // Verification must never authenticate directly.
        assertFalse(sm.sessionState.value is AuthSessionState.Authenticated)
    }

    @Test fun duplicateSubmitIsBlockedWhilePending() = runTest(testDispatcher) {
        val deferred = CompletableDeferred<AuthResult<PendingRegistration>>()
        val repo = FakeAuthRepo().apply { registerHandler = { _, _, _ -> deferred.await() } }
        val (vm, _) = createVm(repo)

        vm.switchDestination(AuthDestination.Register)
        vm.submitRegister("Nguyễn An", "an@example.com", "bep nha cua chung ta", "bep nha cua chung ta")
        vm.submitRegister("Nguyễn An", "an@example.com", "bep nha cua chung ta", "bep nha cua chung ta")
        runCurrent()
        assertEquals(1, repo.registerCalls)
        assertTrue(vm.uiState.value.isSubmitting)

        deferred.complete(AuthResult.Success(PendingRegistration(regId, 600, 60)))
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isSubmitting)
        assertEquals(AuthDestination.VerifyEmail, vm.uiState.value.destination)
    }

    @Test fun staleResponseIsIgnoredWhenSwitchingDestination() = runTest(testDispatcher) {
        val deferred = CompletableDeferred<AuthResult<PendingRegistration>>()
        val repo = FakeAuthRepo().apply { registerHandler = { _, _, _ -> deferred.await() } }
        val (vm, _) = createVm(repo)

        vm.switchDestination(AuthDestination.Register)
        vm.submitRegister("Nguyễn An", "an@example.com", "bep nha cua chung ta", "bep nha cua chung ta")
        vm.switchDestination(AuthDestination.Login)

        deferred.complete(AuthResult.Success(PendingRegistration(regId, 600, 60)))
        advanceUntilIdle()
        assertEquals(AuthDestination.Login, vm.uiState.value.destination)
        assertNull(vm.uiState.value.verification)
    }

    @Test fun resendClearsOtpAndUpdatesDeadlinesAndHandles429RetryAfter() = runTest(testDispatcher) {
        val repo = FakeAuthRepo()
        val (vm, _) = createVm(repo)

        vm.restoreVerificationState(regId, "an@example.com", now + 600_000L, now + 60_000L)
        // Resend before cooldown does nothing.
        vm.resendVerification()
        advanceUntilIdle()
        assertEquals(0, repo.resendCalls)

        // Advance past cooldown -> 202 clears OTP.
        now += 61_000L
        vm.resendVerification()
        advanceUntilIdle()
        assertEquals(1, repo.resendCalls)
        assertEquals(1, vm.uiState.value.otpClearCount)
        assertEquals(now + 60_000L, vm.uiState.value.verification!!.resendAtEpochMillis)

        // Next resend after cooldown returns 429 Retry-After: 120.
        now += 61_000L
        repo.resendHandler = {
            AuthResult.Failure(AuthFailure(AuthFailureKind.RateLimited, retryable = true, retryAfterSeconds = 120L, httpStatus = 429))
        }
        vm.resendVerification()
        advanceUntilIdle()
        assertEquals(AuthFailureKind.RateLimited, vm.uiState.value.failure?.kind)
        assertEquals(now + 120_000L, vm.uiState.value.verification!!.resendAtEpochMillis)
    }

    @Test fun loginDoesNotEnforceRegisterMinLengthAndDistinguishes403From401() = runTest(testDispatcher) {
        val repo = FakeAuthRepo()
        val (vm, _) = createVm(repo)

        repo.loginHandler = { _, _ ->
            AuthResult.Failure(AuthFailure(AuthFailureKind.Forbidden, httpStatus = 403, code = "ACCOUNT_DISABLED"))
        }
        vm.submitLogin("an@example.com", "short")
        advanceUntilIdle()
        assertEquals(1, repo.loginCalls)
        assertEquals(AuthFailureKind.Forbidden, vm.uiState.value.failure?.kind)
        assertEquals("ACCOUNT_DISABLED", vm.uiState.value.failure?.code)
        assertEquals("an@example.com", vm.uiState.value.email)

        repo.loginHandler = { _, _ ->
            AuthResult.Failure(AuthFailure(AuthFailureKind.Unauthenticated, httpStatus = 401, code = "INVALID_CREDENTIALS"))
        }
        vm.submitLogin("an@example.com", "short")
        advanceUntilIdle()
        assertEquals(AuthFailureKind.Unauthenticated, vm.uiState.value.failure?.kind)
    }

    @Test fun backend404IsExposedCleanly() = runTest(testDispatcher) {
        val repo = FakeAuthRepo().apply {
            loginHandler = { _, _ ->
                AuthResult.Failure(AuthFailure(AuthFailureKind.Unknown, httpStatus = 404))
            }
        }
        val (vm, _) = createVm(repo)
        vm.submitLogin("an@example.com", "old-pass")
        advanceUntilIdle()
        assertEquals(404, vm.uiState.value.failure?.httpStatus)
    }

    @Test fun restoreVerificationStateDoesNotResendRequest() = runTest(testDispatcher) {
        val repo = FakeAuthRepo()
        val (vm, _) = createVm(repo)
        vm.restoreVerificationState(regId, "an@example.com", now + 300_000L, now + 30_000L)
        advanceUntilIdle()
        assertEquals(0, repo.registerCalls)
        assertEquals(0, repo.resendCalls)
        assertEquals(0, repo.verifyCalls)
        assertEquals(AuthDestination.VerifyEmail, vm.uiState.value.destination)
        assertEquals(regId, vm.uiState.value.verification?.registrationId)
    }
}
