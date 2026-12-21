package com.example.comnhalacanh.data.auth

import com.example.comnhalacanh.data.network.*
import kotlinx.coroutines.*
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant

class SessionManagerTest {
    @Test fun aiRequiresCorrectAccountAndNeverConfusesExpiredOfflineAccessWithGuest() = runTest {
        val repo = FakeRepository()
        val manager = SessionManager(repo, MemoryStore(stored(expired = true)), networkAvailable = { false }, nowMillis = { now })
        manager.restore()
        suspend fun expect(kind: com.example.comnhalacanh.domain.model.AppErrorKind, account: String) {
            try { manager.requireAccessTokenFor(account); fail("Expected protected access failure") }
            catch (e: com.example.comnhalacanh.domain.model.AppException) { assertEquals(kind, e.error.kind) }
        }
        expect(com.example.comnhalacanh.domain.model.AppErrorKind.Offline, user.id)
        expect(com.example.comnhalacanh.domain.model.AppErrorKind.Unauthenticated, "other-account")
        assertEquals(user, manager.state.value.user)
        assertEquals(0, repo.refreshCount)
        assertEquals(0, repo.meCount)
        manager.logout()
        expect(com.example.comnhalacanh.domain.model.AppErrorKind.Unauthenticated, user.id)
    }

    @Test fun aiAccessRefreshesOnceAndLateUnauthorizedCannotClearAnotherSession() = runTest {
        val repo = FakeRepository()
        val manager = manager(repo, MemoryStore(stored()))
        manager.restore()
        assertEquals("old-access", manager.requireAccessTokenFor(user.id))
        manager.rejectAccessTokenFor("another-account", "old-access")
        assertEquals(user, manager.state.value.user)
        repo.meResult = AuthResult.Failure(AuthFailure(AuthFailureKind.Unauthenticated))
        manager.refreshProfile()
        // A refresh succeeded, but the second profile check also rejected the new session.
        assertNull(manager.state.value.user)
        assertEquals(1, repo.refreshCount)
        repo.meResult = AuthResult.Success(user)
        manager.login("an@example.com", "a sufficiently long password")
        manager.rejectAccessTokenFor(user.id, "old-access")
        assertEquals(user, manager.state.value.user)
        manager.rejectAccessTokenFor(user.id, "a")
        assertNull(manager.state.value.user)
    }

    @Test fun aiRefreshRateLimitRetainsAccountAndDoesNotReplayRotation() = runTest {
        val repo = FakeRepository().apply {
            refreshed = AuthResult.Failure(AuthFailure(AuthFailureKind.RateLimited, httpStatus = 429, retryAfterSeconds = 60))
        }
        val manager = manager(repo, MemoryStore(stored(expired = true)))
        manager.restore()
        repeat(2) {
            try { manager.requireAccessTokenFor(user.id); fail("Expected rate limit") }
            catch (e: com.example.comnhalacanh.domain.model.AppException) {
                assertEquals(com.example.comnhalacanh.domain.model.AppErrorKind.RateLimited, e.error.kind)
                assertEquals(60L, e.error.retryAfterSeconds)
            }
        }
        assertEquals(user, manager.state.value.user)
        assertEquals(1, repo.refreshCount)
    }

    @Test fun expiredAccessRestoresOfflineAccountWithoutRotatingThenRefreshesOnceWhenOnline() = runTest {
        val repo = FakeRepository()
        val store = MemoryStore(stored(expired = true))
        var online = false
        val manager = SessionManager(repo, store, networkAvailable = { online }, nowMillis = { now })
        manager.restore()
        assertEquals(user, manager.state.value.user)
        assertFalse(manager.state.value.restoring)
        assertNull(manager.accessTokenFor(user.id))
        manager.refreshProfile()
        assertEquals(0, repo.meCount)
        assertEquals(0, repo.refreshCount)
        assertEquals("old-refresh", store.value?.refreshToken)
        assertFalse(store.value!!.refreshPending)
        online = true
        assertEquals("new-access", manager.accessTokenFor(user.id))
        assertEquals(1, repo.refreshCount)
        assertEquals("new-refresh", store.value?.refreshToken)
    }

    @Test fun offlineModeDoesNotRestorePendingRotationOrAbsolutelyExpiredSession() = runTest {
        for (saved in listOf(stored(pending = true), StoredSession(user, "a", now - 1, "r", "2020-01-01T00:00:00Z"))) {
            val repo = FakeRepository()
            val store = MemoryStore(saved)
            val manager = SessionManager(repo, store, networkAvailable = { false }, nowMillis = { now })
            manager.restore()
            assertNull(manager.state.value.user)
            assertNull(store.value)
            assertEquals(0, repo.refreshCount)
        }
    }
    @Test fun notebookCannotObtainAnotherAccountsTokenOrTokenAfterLogout() = runTest {
        val repo = FakeRepository()
        val store = MemoryStore(stored())
        val manager = manager(repo, store)
        manager.restore()
        assertEquals("old-access", manager.accessTokenFor(user.id))
        assertNull(manager.accessTokenFor("another-user"))
        assertEquals(0, repo.refreshCount)
        manager.logout()
        assertNull(manager.accessTokenFor(user.id))
    }
    private val now = Instant.parse("2026-12-01T00:00:00Z").toEpochMilli()
    private val user = AuthUser("c6a960bd-3c6e-4a93-9001-b9c056d57829", "An", "an@gmail.com", true)
    private fun tokens(access: String = "a", refresh: String = "r") = SessionTokens(access, 900, refresh, Instant.ofEpochMilli(now + 86400_000).toString())
    private fun stored(expired: Boolean = false, pending: Boolean = false) = StoredSession(user, "old-access", if (expired) now - 1 else now + 900_000, "old-refresh", tokens().refreshExpiresAt, pending)
    private class MemoryStore(var value: StoredSession? = null) : SessionStore {
        var pendingWasWritten = false
        var failWrite = false
        var failCompletedRefresh = false
        override suspend fun read() = value
        override suspend fun write(session: StoredSession) {
            if (failWrite) throw java.io.IOException("storage unavailable")
            if (failCompletedRefresh && pendingWasWritten && !session.refreshPending) throw java.io.IOException("rotation storage unavailable")
            value = session; pendingWasWritten = pendingWasWritten || session.refreshPending
        }
        override suspend fun clear() { value = null }
    }
    private inner class FakeRepository : AuthRepository {
        var refreshCount = 0
        var loginCount = 0
        var emailLoginCount = 0
        var registerCount = 0
        var logoutCount = 0
        var meCount = 0
        var refreshed: AuthResult<SessionTokens> = AuthResult.Success(tokens("new-access", "new-refresh"))
        var meResult: AuthResult<AuthUser> = AuthResult.Success(user)
        var logoutResult: AuthResult<Unit> = AuthResult.Success(Unit)
        var loginResult: AuthResult<LoginSession> = AuthResult.Success(LoginSession(user, tokens()))
        var emailLoginResult: AuthResult<LoginSession> = AuthResult.Success(LoginSession(user, tokens()))
        var registerResult: AuthResult<LoginSession> = AuthResult.Success(LoginSession(user, tokens()))
        var onLogout: () -> Unit = {}
        override suspend fun googleChallenge() = AuthResult.Success(GoogleChallenge("challenge", "server-nonce", 300))
        override suspend fun googleLogin(idToken: String, challengeId: String): AuthResult<LoginSession> { loginCount++; assertEquals("challenge", challengeId); return loginResult }
        override suspend fun register(displayName: String, email: String, password: String): AuthResult<LoginSession> { registerCount++; return registerResult }
        override suspend fun login(email: String, password: String): AuthResult<LoginSession> { emailLoginCount++; return emailLoginResult }
        override suspend fun refresh(refreshToken: String): AuthResult<SessionTokens> { refreshCount++; yield(); return refreshed }
        override suspend fun logout(refreshToken: String): AuthResult<Unit> { logoutCount++; onLogout(); return logoutResult }
        override suspend fun me(accessToken: String): AuthResult<AuthUser> { meCount++; return meResult }
    }
    private fun manager(repo: FakeRepository, store: MemoryStore) = SessionManager(repo, store) { now }

    @Test fun firstLoginUsesServerNonceAndPersistsBeforePublishingUser() = runTest {
        val repo = FakeRepository(); val store = MemoryStore(); val manager = manager(repo, store)
        manager.restore()
        manager.signIn { nonce -> assertEquals("server-nonce", nonce); "google-token" }
        assertEquals(user, manager.state.value.user)
        assertFalse(manager.state.value.restoring)
        assertEquals(user, store.value?.user)
        manager.signIn { error("duplicate click must not start another login") }
        assertEquals(1, repo.loginCount)
    }
    @Test fun cancelledGooglePickerDoesNotCreateSession() = runTest {
        val repo = FakeRepository(); val store = MemoryStore(); val manager = manager(repo, store)
        manager.restore(); manager.signIn { throw GoogleSignInCancelled() }
        assertNull(manager.state.value.user); assertNull(manager.state.value.message); assertNull(store.value)
        assertEquals(0, repo.loginCount); assertFalse(manager.state.value.busy)
    }
    @Test fun failedLoginNeverCreatesLocalSession() = runTest {
        val repo = FakeRepository().apply { loginResult = AuthResult.Failure(AuthFailure(AuthFailureKind.Unauthenticated)) }
        val store = MemoryStore(); val manager = manager(repo, store)
        manager.restore(); manager.signIn { "token" }
        assertNull(store.value); assertNull(manager.state.value.user); assertNotNull(manager.state.value.message)
    }
    @Test fun emailRegistrationPersistsSessionBeforePublishingUser() = runTest {
        val repo = FakeRepository(); val store = MemoryStore(); val manager = manager(repo, store)
        manager.restore(); manager.register("An", "an@example.com", "a sufficiently long password")
        assertEquals(1, repo.registerCount)
        assertEquals(user, manager.state.value.user)
        assertEquals(user, store.value?.user)
        assertFalse(manager.state.value.busy)
    }
    @Test fun emailLoginFailureShowsCredentialMessageWithoutPersistingSession() = runTest {
        val repo = FakeRepository().apply { emailLoginResult = AuthResult.Failure(AuthFailure(AuthFailureKind.Unauthenticated, httpStatus = 401)) }
        val store = MemoryStore(); val manager = manager(repo, store)
        manager.restore(); manager.login("an@example.com", "wrong password")
        assertEquals(1, repo.emailLoginCount)
        assertNull(store.value)
        assertEquals("Email hoặc mật khẩu không đúng.", manager.state.value.message)
    }
    @Test fun expiredAccessRefreshesOnceAndConcurrentCallersShareTheResult() = runTest {
        var clock = now
        val repo = FakeRepository(); val store = MemoryStore(stored()); val manager = SessionManager(repo, store) { clock }
        manager.restore(); clock += 901_000
        val tokens = List(8) { async { manager.accessToken() } }.awaitAll()
        assertTrue(tokens.all { it == "new-access" }); assertEquals(1, repo.refreshCount)
        assertTrue(store.pendingWasWritten); assertFalse(store.value!!.refreshPending)
    }
    @Test fun processDeathDuringRefreshRequiresLoginWithoutReplayingToken() = runTest {
        val repo = FakeRepository(); val store = MemoryStore(stored(pending = true)); val manager = manager(repo, store)
        manager.restore()
        assertEquals(0, repo.refreshCount); assertEquals(0, repo.meCount)
        assertNull(store.value); assertNull(manager.state.value.user)
    }
    @Test fun lostRefreshResponseClearsSessionAndNeverRetries() = runTest {
        val repo = FakeRepository().apply { refreshed = AuthResult.Failure(AuthFailure(AuthFailureKind.Network)) }
        val store = MemoryStore(stored(expired = true)); val manager = manager(repo, store)
        manager.restore(); manager.refreshProfile(); manager.accessToken()
        assertEquals(1, repo.refreshCount); assertNull(store.value); assertNull(manager.state.value.user)
    }
    @Test fun rateLimitedRefreshRestoresOldTokenAndWaitsAcrossRestart() = runTest {
        var clock = now
        val repo = FakeRepository().apply {
            refreshed = AuthResult.Failure(AuthFailure(AuthFailureKind.RateLimited, retryable = true, retryAfterSeconds = 60, httpStatus = 429))
        }
        val store = MemoryStore(stored(expired = true))
        val first = SessionManager(repo, store) { clock }
        first.restore()
        assertEquals(user, first.state.value.user)
        assertEquals(AuthFailureKind.RateLimited, first.state.value.failure?.kind)
        assertEquals(1, repo.refreshCount)
        assertFalse(store.value!!.refreshPending)
        assertEquals(now + 60_000L, store.value!!.refreshNotBeforeMillis)

        // A new Activity/ViewModel can restore the safe old session but must honor Retry-After.
        val second = SessionManager(repo, store) { clock }
        second.restore()
        assertEquals(user, second.state.value.user)
        assertEquals(1, repo.refreshCount)

        repo.refreshed = AuthResult.Success(tokens("new-access", "new-refresh"))
        clock += 60_001L
        assertEquals("new-access", second.accessToken())
        assertEquals(2, repo.refreshCount)
        assertFalse(store.value!!.refreshPending)
        assertEquals(0L, store.value!!.refreshNotBeforeMillis)
    }
    @Test fun offlineMeKeepsCachedAccountButRejectedSessionIsCleared() = runTest {
        val repo = FakeRepository().apply { meResult = AuthResult.Failure(AuthFailure(AuthFailureKind.Network)) }
        val store = MemoryStore(stored()); val manager = manager(repo, store)
        manager.restore(); assertEquals(user, manager.state.value.user)
        repo.meResult = AuthResult.Failure(AuthFailure(AuthFailureKind.Unauthenticated))
        repo.refreshed = AuthResult.Failure(AuthFailure(AuthFailureKind.Unauthenticated))
        manager.refreshProfile(); assertNull(manager.state.value.user); assertNull(store.value)
    }
    @Test fun logoutClearsLocalStateBeforeCallingServerEvenOffline() = runTest {
        val repo = FakeRepository(); val store = MemoryStore(stored()); val manager = manager(repo, store)
        manager.restore()
        repo.onLogout = { assertNull(store.value); assertNull(manager.state.value.user) }
        repo.logoutResult = AuthResult.Failure(AuthFailure(AuthFailureKind.Network))
        manager.logout(); assertEquals(1, repo.logoutCount); assertNull(manager.accessToken()); assertNotNull(manager.state.value.message)
        assertFalse(manager.state.value.restoring); assertFalse(manager.state.value.busy)
    }
    @Test fun persistenceFailureRevokesNewServerSession() = runTest {
        val repo = FakeRepository(); val store = MemoryStore().apply { failWrite = true }; val manager = manager(repo, store)
        manager.restore(); manager.signIn { "token" }
        assertEquals(1, repo.logoutCount); assertNull(manager.state.value.user); assertNull(store.value)
    }
    @Test fun meCannotSwitchTheStoredUserToAnotherAccount() = runTest {
        val repo = FakeRepository().apply { meResult = AuthResult.Success(user.copy(id = "another-user")) }
        val store = MemoryStore(stored()); val manager = manager(repo, store)
        manager.restore(); assertNull(manager.state.value.user); assertNull(store.value)
    }
    @Test fun failedRotatedTokenPersistenceRevokesNewSessionAndClearsOldToken() = runTest {
        val repo = FakeRepository(); val store = MemoryStore(stored(expired = true)).apply { failCompletedRefresh = true }
        val manager = manager(repo, store)
        manager.restore()
        assertEquals(1, repo.refreshCount); assertEquals(1, repo.logoutCount)
        assertNull(store.value); assertNull(manager.state.value.user)
    }
    @Test fun missingGoogleAccountShowsActionableMessageWithoutCallingLogin() = runTest {
        val repo = FakeRepository(); val store = MemoryStore(); val manager = manager(repo, store)
        manager.restore(); manager.signIn { throw GoogleSignInUnavailable() }
        assertEquals(0, repo.loginCount); assertNull(store.value)
        assertTrue(manager.state.value.message!!.contains("tài khoản Google"))
    }
    @Test fun periodicProfileRefreshDoesNotReturnUiToStartupLoading() = runTest {
        val repo = FakeRepository(); val store = MemoryStore(stored()); val manager = manager(repo, store)
        assertTrue(manager.state.value.restoring)
        manager.restore(); assertFalse(manager.state.value.restoring)
        manager.refreshProfile(); assertFalse(manager.state.value.restoring)
        manager.refreshProfile(); assertEquals(3, repo.meCount)
        assertEquals(user, manager.state.value.user)
    }
}
