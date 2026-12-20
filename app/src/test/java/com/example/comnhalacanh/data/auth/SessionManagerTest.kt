package com.example.comnhalacanh.data.auth

import com.example.comnhalacanh.data.UserStorageScope
import com.example.comnhalacanh.data.network.AuthFailure
import com.example.comnhalacanh.data.network.AuthFailureKind
import com.example.comnhalacanh.data.network.AuthResult
import com.example.comnhalacanh.ui.auth.AuthSessionState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class SessionManagerTest {
    private val userA = AuthUser("11111111-1111-4111-8111-111111111111", "An", "an@example.com", true)
    private val userB = AuthUser("22222222-2222-4222-8222-222222222222", "Bình", "binh@example.com", true)
    private val access1 = "A".repeat(43)
    private val access2 = "C".repeat(43)
    private val refresh1 = "B".repeat(43)
    private val refresh2 = "D".repeat(43)
    private val futureExpiry = Instant.now().plusSeconds(86_400).toString()
    private val pastExpiry = Instant.now().minusSeconds(60).toString()

    private class FakeTokenStore(var readResult: TokenStoreRead = TokenStoreRead.Empty) : TokenStore {
        var saveResult = true
        var savedCount = 0
        var clearedCount = 0
        var lastSaved: StoredSession? = null

        override fun load(): TokenStoreRead = readResult
        override fun save(session: StoredSession): Boolean {
            if (!saveResult) return false
            savedCount++
            lastSaved = session
            readResult = TokenStoreRead.Found(session)
            return true
        }
        override fun clear(): Boolean {
            clearedCount++
            lastSaved = null
            readResult = TokenStoreRead.Empty
            return true
        }
    }

    private class StubAuthRepo : AuthRepository {
        var loginHandler: suspend (String, String) -> AuthResult<LoginSession> = { _, _ ->
            AuthResult.Failure(AuthFailure(AuthFailureKind.Unauthenticated))
        }
        var refreshHandler: suspend (String) -> AuthResult<SessionTokens> = {
            AuthResult.Failure(AuthFailure(AuthFailureKind.Unauthenticated))
        }
        var logoutHandler: suspend (String) -> AuthResult<Unit> = { AuthResult.Success(Unit) }
        var meHandler: suspend (String) -> AuthResult<AuthUser> = {
            AuthResult.Failure(AuthFailure(AuthFailureKind.Unauthenticated))
        }
        var refreshCalls = 0
        var meCalls = 0
        var logoutCalls = 0
        var lastLogoutToken: String? = null

        override suspend fun register(displayName: String, email: String, password: String): AuthResult<PendingRegistration> =
            error("unused")
        override suspend fun verifyEmail(registrationId: String, code: String): AuthResult<Unit> = error("unused")
        override suspend fun resendVerification(registrationId: String): AuthResult<VerificationWindow> = error("unused")
        override suspend fun login(email: String, password: String): AuthResult<LoginSession> = loginHandler(email, password)
        override suspend fun refresh(refreshToken: String): AuthResult<SessionTokens> {
            refreshCalls++
            return refreshHandler(refreshToken)
        }
        override suspend fun logout(refreshToken: String): AuthResult<Unit> {
            logoutCalls++
            lastLogoutToken = refreshToken
            return logoutHandler(refreshToken)
        }
        override suspend fun me(accessToken: String): AuthResult<AuthUser> {
            meCalls++
            return meHandler(accessToken)
        }
    }

    @Test fun restoreRefreshesSavesNewTokenThenCallsMeAndKeepsTokenIfMeFailsOffline() = runTest {
        val store = FakeTokenStore(TokenStoreRead.Found(StoredSession(refresh1, futureExpiry, userA.id)))
        val repo = StubAuthRepo().apply {
            refreshHandler = {
                AuthResult.Success(SessionTokens(access1, 900, refresh2, futureExpiry))
            }
            meHandler = {
                AuthResult.Failure(AuthFailure(AuthFailureKind.Network, retryable = true))
            }
        }
        val sm = SessionManager(repo, store, scope = this)
        sm.restore()
        advanceUntilIdle()

        assertEquals(1, repo.refreshCalls)
        assertEquals(1, repo.meCalls)
        assertEquals(refresh2, store.lastSaved?.refreshToken)
        assertEquals(access1, sm.currentAccessToken())
        assertTrue(sm.sessionState.value is AuthSessionState.SessionUnavailable)

        // Retry /me without re-consuming refresh token.
        repo.meHandler = { AuthResult.Success(userA) }
        sm.retryMe()
        advanceUntilIdle()
        assertEquals(1, repo.refreshCalls)
        assertEquals(2, repo.meCalls)
        assertEquals(AuthSessionState.Authenticated(userA), sm.sessionState.value)
    }

    @Test fun restoreWith401FromRefreshClearsLocalAndReturnsGuest() = runTest {
        val store = FakeTokenStore(TokenStoreRead.Found(StoredSession(refresh1, futureExpiry, userA.id)))
        val repo = StubAuthRepo().apply {
            refreshHandler = { AuthResult.Failure(AuthFailure(AuthFailureKind.Unauthenticated, httpStatus = 401)) }
        }
        val sm = SessionManager(repo, store, scope = this)
        sm.restore()
        advanceUntilIdle()
        assertEquals(AuthSessionState.Guest, sm.sessionState.value)
        assertTrue(store.clearedCount > 0)
        assertNull(sm.currentAccessToken())
    }

    @Test fun lostRefreshResponseMarksUncertainWithoutRetrying() = runTest {
        val store = FakeTokenStore(TokenStoreRead.Found(StoredSession(refresh1, futureExpiry, userA.id)))
        val repo = StubAuthRepo().apply {
            refreshHandler = { AuthResult.Failure(AuthFailure(AuthFailureKind.Timeout, retryable = true)) }
        }
        val sm = SessionManager(repo, store, scope = this)
        sm.restore()
        advanceUntilIdle()
        assertTrue(sm.sessionState.value is AuthSessionState.SessionUnavailable)
        assertTrue(sm.isSessionUncertain())

        // Calling restore again must NOT resend the possibly-consumed refresh token.
        sm.restore()
        advanceUntilIdle()
        assertEquals(1, repo.refreshCalls)
    }

    @Test fun corruptedAndExpiredTokenStoresClearAndEnterGuest() = runTest {
        val repo = StubAuthRepo()
        val corruptedStore = FakeTokenStore(TokenStoreRead.Corrupted())
        val sm1 = SessionManager(repo, corruptedStore, scope = this)
        sm1.restore()
        advanceUntilIdle()
        assertEquals(AuthSessionState.Guest, sm1.sessionState.value)
        assertEquals(0, repo.refreshCalls)

        val expiredStore = FakeTokenStore(TokenStoreRead.Found(StoredSession(refresh1, pastExpiry, userA.id)))
        val sm2 = SessionManager(repo, expiredStore, scope = this)
        sm2.restore()
        advanceUntilIdle()
        assertEquals(AuthSessionState.Guest, sm2.sessionState.value)
        assertEquals(0, repo.refreshCalls)
        assertTrue(expiredStore.clearedCount > 0)
    }

    @Test fun loginFailureToPersistTokenRevokesCreatedSession() = runTest {
        val store = FakeTokenStore().apply { saveResult = false }
        val repo = StubAuthRepo().apply {
            loginHandler = { _, _ ->
                AuthResult.Success(LoginSession(userA, SessionTokens(access1, 900, refresh1, futureExpiry)))
            }
        }
        val sm = SessionManager(repo, store, scope = this)
        val result = sm.login("an@example.com", "bep nha cua chung ta")
        advanceUntilIdle()

        assertTrue(result is AuthResult.Failure)
        assertEquals(1, repo.logoutCalls)
        assertEquals(refresh1, repo.lastLogoutToken)
        assertNull(sm.currentAccessToken())
        assertFalse(sm.sessionState.value is AuthSessionState.Authenticated)
    }

    @Test fun concurrent401sPerformSingleFlightRefresh() = runTest {
        val store = FakeTokenStore()
        val refreshGate = CompletableDeferred<AuthResult<SessionTokens>>()
        val repo = StubAuthRepo().apply {
            loginHandler = { _, _ ->
                AuthResult.Success(LoginSession(userA, SessionTokens(access1, 900, refresh1, futureExpiry)))
            }
            refreshHandler = { refreshGate.await() }
        }
        val sm = SessionManager(repo, store, scope = this)
        assertTrue(sm.login("an@example.com", "bep nha cua chung ta") is AuthResult.Success)

        val calls = (1..4).map {
            async {
                sm.executeSafeAuthorized { token ->
                    if (token == access1) AuthResult.Failure(AuthFailure(AuthFailureKind.Unauthenticated, httpStatus = 401))
                    else AuthResult.Success("ok:$token")
                }
            }
        }
        advanceUntilIdle()
        refreshGate.complete(AuthResult.Success(SessionTokens(access2, 900, refresh2, futureExpiry)))
        val results = calls.awaitAll()

        assertEquals(1, repo.refreshCalls)
        assertTrue(results.all { it is AuthorizedCallResult.Success && it.value == "ok:$access2" })
    }

    @Test fun logoutDuringRefreshDoesNotResurrectSession() = runTest {
        val store = FakeTokenStore(TokenStoreRead.Found(StoredSession(refresh1, futureExpiry, userA.id)))
        val refreshGate = CompletableDeferred<AuthResult<SessionTokens>>()
        val repo = StubAuthRepo().apply {
            refreshHandler = { refreshGate.await() }
        }
        val sm = SessionManager(repo, store, scope = this)
        sm.restore()
        advanceUntilIdle()

        val logoutResult = sm.logout(isOnline = true)
        assertTrue(logoutResult.serverConfirmed)
        assertEquals(AuthSessionState.Guest, sm.sessionState.value)

        // Old refresh finishes late -> must NOT overwrite Guest state or persist old token.
        refreshGate.complete(AuthResult.Success(SessionTokens(access2, 900, refresh2, futureExpiry)))
        advanceUntilIdle()
        assertEquals(AuthSessionState.Guest, sm.sessionState.value)
        assertNull(sm.currentAccessToken())
        assertNull(store.lastSaved)
    }

    @Test fun offlineLogoutClearsLocalImmediatelyAndSetsUnconfirmedNotice() = runTest {
        val store = FakeTokenStore()
        val repo = StubAuthRepo().apply {
            loginHandler = { _, _ ->
                AuthResult.Success(LoginSession(userA, SessionTokens(access1, 900, refresh1, futureExpiry)))
            }
        }
        val sm = SessionManager(repo, store, scope = this)
        sm.login("an@example.com", "bep nha cua chung ta")
        val result = sm.logout(isOnline = false)
        assertFalse(result.serverConfirmed)
        assertTrue(sm.unconfirmedLogoutNotice.value)
        assertEquals(AuthSessionState.Guest, sm.sessionState.value)
        assertNull(sm.currentAccessToken())
        assertEquals(0, repo.logoutCalls)
    }

    @Test fun onlineLogoutWhenApiDisconnectedClearsLocalAndShowsUnconfirmedNotice() = runTest {
        val server = MockWebServer()
        server.start()
        val baseUrl = server.url("/").toString()
        val store = FakeTokenStore()
        val api = com.example.comnhalacanh.data.network.ApiClient.auth(baseUrl = baseUrl, allowLocalHttp = true)
        val repo = RemoteAuthRepository(api)
        val sm = SessionManager(repo, store, scope = this)

        server.enqueue(
            MockResponse().setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody(
                    """{"user":{"id":"${userA.id}","displayName":"${userA.displayName}","email":"${userA.email}","emailVerified":true},"tokenType":"Bearer","accessToken":"$access1","expiresIn":900,"refreshToken":"$refresh1","refreshExpiresAt":"$futureExpiry"}""",
                ),
        )
        assertTrue(sm.login(userA.email, "bep nha cua chung ta") is AuthResult.Success)
        server.shutdown()

        val result = sm.logout(isOnline = true)
        assertFalse(result.serverConfirmed)
        assertTrue(sm.unconfirmedLogoutNotice.value)
        assertEquals(AuthSessionState.Guest, sm.sessionState.value)
        assertNull(sm.currentAccessToken())
        assertTrue(store.clearedCount > 0)
    }

    @Test fun onlineLogoutWith204ClearsLocalWithoutUnconfirmedNotice() = runTest {
        val server = MockWebServer()
        server.start()
        try {
            val baseUrl = server.url("/").toString()
            val store = FakeTokenStore()
            val api = com.example.comnhalacanh.data.network.ApiClient.auth(baseUrl = baseUrl, allowLocalHttp = true)
            val repo = RemoteAuthRepository(api)
            val sm = SessionManager(repo, store, scope = this)

            server.enqueue(
                MockResponse().setResponseCode(200)
                    .setHeader("Content-Type", "application/json")
                    .setBody(
                        """{"user":{"id":"${userA.id}","displayName":"${userA.displayName}","email":"${userA.email}","emailVerified":true},"tokenType":"Bearer","accessToken":"$access1","expiresIn":900,"refreshToken":"$refresh1","refreshExpiresAt":"$futureExpiry"}""",
                    ),
            )
            assertTrue(sm.login(userA.email, "bep nha cua chung ta") is AuthResult.Success)

            server.enqueue(MockResponse().setResponseCode(204))
            val result = sm.logout(isOnline = true)
            assertTrue(result.serverConfirmed)
            assertFalse(sm.unconfirmedLogoutNotice.value)
            assertEquals(AuthSessionState.Guest, sm.sessionState.value)
            assertNull(sm.currentAccessToken())
            assertTrue(store.clearedCount > 0)
        } finally {
            server.shutdown()
        }
    }

    @Test fun bearerOriginInterceptorOnlyAttachesTokenToMatchingOriginAndAuthEndpoints() {
        val server = MockWebServer()
        server.start()
        try {
            val origin = server.url("/").toString().toHttpUrl()
            val client = OkHttpClient.Builder()
                .addInterceptor(BearerOriginInterceptor(origin) { access1 })
                .build()

            server.enqueue(MockResponse().setResponseCode(200))
            client.newCall(Request.Builder().url(server.url("/v1/me")).build()).execute().close()
            assertEquals("Bearer $access1", server.takeRequest().getHeader("Authorization"))

            // Public endpoint must NOT receive Bearer header.
            server.enqueue(MockResponse().setResponseCode(200))
            client.newCall(Request.Builder().url(server.url("/v1/recipes")).build()).execute().close()
            assertNull(server.takeRequest().getHeader("Authorization"))

            // Different origin must NOT receive Bearer header even with RequiresAuth tag.
            val otherServer = MockWebServer()
            otherServer.start()
            try {
                otherServer.enqueue(MockResponse().setResponseCode(200))
                client.newCall(
                    Request.Builder().url(otherServer.url("/v1/me")).tag(RequiresAuth::class.java, RequiresAuth).build(),
                ).execute().close()
                assertNull(otherServer.takeRequest().getHeader("Authorization"))
            } finally {
                otherServer.shutdown()
            }
        } finally {
            server.shutdown()
        }
    }

    @Test fun userStorageScopeIsolatesGuestAndUsers() {
        val base = File("/tmp/cnlc_test")
        val guest = UserStorageScope.forUserId(null)
        val a = UserStorageScope.forUserId(userA.id)
        val b = UserStorageScope.forUserId(userB.id)

        assertEquals("guest_kitchen", guest.preferencesName)
        assertNotEquals(guest.preferencesName, a.preferencesName)
        assertNotEquals(a.preferencesName, b.preferencesName)
        assertNotEquals(guest.cacheDir(base).path, a.cacheDir(base).path)
        assertNotEquals(a.cacheDir(base).path, b.cacheDir(base).path)
    }
}
