package com.example.comnhalacanh

import androidx.test.platform.app.InstrumentationRegistry
import com.example.comnhalacanh.data.auth.RemoteAuthRepository
import com.example.comnhalacanh.data.network.AuthResult
import com.example.comnhalacanh.data.notebook.*
import com.example.comnhalacanh.data.repository.DefaultKitchenRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.IOException
import java.net.URI
import java.util.UUID

/** Opt-in real HTTP/PostgreSQL test. Use only the isolated local test API.
 * adb reverse tcp:18081 tcp:18081, then pass
 * -Pandroid.testInstrumentationRunnerArguments.notebookTestBaseUrl=http://127.0.0.1:18081/ */
class NotebookBackendIntegrationTest {
    @Test fun twoDevicesOfflineRestartLostResponseAndAccountIsolation() = runBlocking {
        val baseUrl = InstrumentationRegistry.getArguments().getString("notebookTestBaseUrl")
        assumeTrue("Requires the isolated local notebook test API", baseUrl != null)
        require(URI(baseUrl!!).host in setOf("10.0.2.2", "127.0.0.1", "localhost"))
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val unique = UUID.randomUUID().toString()
        val prefs = (1..4).map { context.getSharedPreferences("notebook_e2e_${unique}_$it", 0) }
        val auth = RemoteAuthRepository(com.example.comnhalacanh.data.network.ApiClient.auth(baseUrl))
        val first = auth.register("Notebook E2E A", "notebook-$unique-a@example.test", "a sufficiently long notebook password")
        val second = auth.register("Notebook E2E B", "notebook-$unique-b@example.test", "a sufficiently long notebook password")
        assertTrue("Test account A registration failed: ${(first as? AuthResult.Failure)?.error?.kind}", first is AuthResult.Success)
        assertTrue("Test account B registration failed: ${(second as? AuthResult.Failure)?.error?.kind}", second is AuthResult.Success)
        val a = (first as AuthResult.Success).value
        val b = (second as AuthResult.Success).value
        val api = com.example.comnhalacanh.data.remote.ApiClient(baseUrl).notebookApi
        val remote = ApiNotebookRemote(api, { a.tokens.accessToken })
        fun local(index: Int) = NotebookLocalStore(PreferencesNotebookPersistence(prefs[index]))
        try {
            var deviceA = local(0)
            val deviceB = local(1)
            val kitchenA = DefaultKitchenRepository(prefs[0], deviceA)
            val kitchenB = DefaultKitchenRepository(prefs[1], deviceB)
            val syncB = NotebookSync(deviceB, remote, { true })
            kitchenA.setRecipeSaved("thit-kho-trung", true)
            assertTrue(NotebookSync(deviceA, remote, { true }).syncOnce())
            assertTrue(syncB.syncOnce())
            assertEquals(listOf("thit-kho-trung"), kitchenB.kitchen.value.savedIds)

            // Make an offline edit and reconstruct the durable store before reconnecting.
            kitchenA.setRecipeSaved("thit-kho-trung", false)
            val offline = object : NotebookRemote {
                override suspend fun read(): NotebookSnapshot = throw IOException("offline fixture")
                override suspend fun apply(mutation: NotebookMutation): NotebookReply = throw IOException("offline fixture")
            }
            assertFalse(NotebookSync(deviceA, offline, { true }).syncOnce())
            deviceA = local(0)
            assertTrue(deviceA.state.value.savedIds.isEmpty())
            assertEquals(1, deviceA.state.value.pending.size)
            kitchenB.setRecipeSaved("canh-rau-ngot", true)
            assertTrue(syncB.syncOnce())
            assertTrue(NotebookSync(deviceA, remote, { true }).syncOnce())
            assertTrue(syncB.syncOnce())
            assertEquals(listOf("canh-rau-ngot"), kitchenB.kitchen.value.savedIds)

            // Real server commits; the client loses the response and must replay its UUID.
            deviceA.setSaved("dau-hu-sot-ca", true)
            var lose = true
            val lossy = object : NotebookRemote {
                override suspend fun read() = remote.read()
                override suspend fun apply(mutation: NotebookMutation): NotebookReply {
                    val reply = remote.apply(mutation)
                    if (lose) { lose = false; throw IOException("lost committed response") }
                    return reply
                }
            }
            assertFalse(NotebookSync(deviceA, lossy, { true }).syncOnce())
            assertTrue(syncB.syncOnce())
            kitchenB.setRecipeSaved("dau-hu-sot-ca", false)
            assertTrue(syncB.syncOnce())
            deviceA = local(0)
            assertTrue(NotebookSync(deviceA, remote, { true }).syncOnce())
            assertEquals(listOf("canh-rau-ngot"), deviceA.state.value.savedIds)
            assertTrue(deviceA.state.value.pending.isEmpty())

            val guest = DefaultKitchenRepository(prefs[3])
            guest.setRecipeSaved("guest-only", true)
            val other = local(2)
            assertTrue(NotebookSync(other, ApiNotebookRemote(api, { b.tokens.accessToken }), { true }).syncOnce())
            assertTrue(other.state.value.savedIds.isEmpty())
            assertEquals(listOf("guest-only"), guest.kitchen.value.savedIds)
            assertTrue(auth.logout(a.tokens.refreshToken) is AuthResult.Success)
            assertFalse(NotebookSync(deviceA, remote, { true }).syncOnce())
            assertEquals(listOf("canh-rau-ngot"), deviceA.state.value.savedIds)
        } finally {
            auth.logout(a.tokens.refreshToken)
            auth.logout(b.tokens.refreshToken)
            prefs.forEach { it.edit().clear().commit() }
        }
    }
}
