package com.example.comnhalacanh

import androidx.test.platform.app.InstrumentationRegistry
import com.example.comnhalacanh.data.auth.*
import com.example.comnhalacanh.data.network.AuthResult
import com.example.comnhalacanh.data.remote.ApiClient
import com.example.comnhalacanh.data.remote.dto.ChatRequestDto
import com.example.comnhalacanh.data.repository.DefaultChatRepository
import com.example.comnhalacanh.domain.model.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import retrofit2.HttpException
import java.net.URI
import java.util.UUID

/** Uses only the isolated local API also used by the notebook integration suite. */
class AiAccessBackendTest {
    private class MemoryStore(var value: StoredSession? = null) : SessionStore {
        override suspend fun read() = value
        override suspend fun write(session: StoredSession) { value = session }
        override suspend fun clear() { value = null }
    }

    @Test fun guestIsRejectedAndAccountRefreshOfflineAndRevocationUseRealBackend() = runBlocking {
        val base = InstrumentationRegistry.getArguments().getString("notebookTestBaseUrl")
        assumeTrue("Requires isolated local API", base != null)
        val uri = URI(base!!)
        require(uri.host in setOf("127.0.0.1", "localhost", "10.0.2.2") && uri.port == 18081)
        val remote = RemoteAuthRepository(com.example.comnhalacanh.data.network.ApiClient.auth(base))
        var refreshes = 0
        val tracked = object : AuthRepository by remote {
            override suspend fun refresh(refreshToken: String): AuthResult<SessionTokens> {
                refreshes++
                return remote.refresh(refreshToken)
            }
        }
        val api = ApiClient(base).chatApi
        val request = ChatRequestDto(turnId = "guest-access", message = "Hôm nay nấu gì?")
        for (authorization in listOf("", "Bearer invalid")) {
            try { api.sendChat(request, authorization); fail("Anonymous/invalid token reached AI") }
            catch (e: HttpException) {
                assertEquals(401, e.code())
                assertEquals("no-store", e.response()?.headers()?.get("Cache-Control"))
                assertTrue(e.response()?.errorBody()?.string().orEmpty().contains("UNAUTHENTICATED"))
            }
        }
        val unique = UUID.randomUUID().toString()
        val store = MemoryStore()
        val initial = SessionManager(tracked, store)
        val other = SessionManager(remote, MemoryStore())
        initial.restore(); other.restore()
        initial.register("AI Access A", "ai-$unique-a@example.test", "a sufficiently long access password")
        other.register("AI Access B", "ai-$unique-b@example.test", "a sufficiently long access password")
        assertNotNull(initial.state.value.user)
        assertNotNull(other.state.value.user)
        val original = checkNotNull(store.value)
        store.value = StoredSession(original.user, original.accessToken, System.currentTimeMillis() - 1,
            original.refreshToken, original.refreshExpiresAt)
        var online = false
        val manager = SessionManager(tracked, store, networkAvailable = { online })
        manager.restore()
        val accountId = original.user.id
        val repo = DefaultChatRepository(api, accessToken = { manager.requireAccessTokenFor(accountId) },
            activeAccount = { manager.state.value.user?.id == accountId },
            onUnauthorized = { manager.rejectAccessTokenFor(accountId, it) })
        val otherId = checkNotNull(other.state.value.user).id
        val otherRepo = DefaultChatRepository(api, accessToken = { other.requireAccessTokenFor(otherId) },
            activeAccount = { other.state.value.user?.id == otherId })
        try {
            try { repo.sendMessage("offline", "Hôm nay nấu gì?"); fail("Expired offline token used") }
            catch (e: AppException) { assertEquals(AppErrorKind.Offline, e.error.kind) }
            assertEquals(accountId, manager.state.value.user?.id)
            assertEquals(0, refreshes)
            online = true
            val reply = repo.sendMessage("online", "Hướng dẫn nấu món này", "thit-kho-trung", 2)
            assertEquals("online", reply.turnId)
            assertTrue(reply.reply.isNotBlank())
            assertEquals(1, refreshes)
            assertTrue(otherRepo.sendMessage("other", "Hôm nay nấu gì?").reply.isNotBlank())
            val revoked = checkNotNull(store.value)
            assertTrue(remote.logout(revoked.refreshToken) is AuthResult.Success)
            try { repo.sendMessage("revoked", "Hôm nay nấu gì?"); fail("Revoked session used AI") }
            catch (e: AppException) { assertEquals(AppErrorKind.Unauthenticated, e.error.kind) }
            assertNull(manager.state.value.user)
            assertNull(store.value)
            assertTrue(otherRepo.sendMessage("other-after-revoke", "Hôm nay nấu gì?").reply.isNotBlank())
        } finally {
            manager.logout()
            other.logout()
        }
    }
}
