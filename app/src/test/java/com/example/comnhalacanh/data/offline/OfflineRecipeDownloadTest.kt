package com.example.comnhalacanh.data.offline

import com.example.comnhalacanh.data.local.KitchenLocalCache
import com.example.comnhalacanh.data.remote.ApiClient
import com.example.comnhalacanh.data.repository.DefaultKitchenRepository
import com.example.comnhalacanh.data.repository.DefaultRecipeRepository
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonObject
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException
import java.util.concurrent.TimeUnit

class OfflineRecipeDownloadTest {
    @get:Rule val temp = TemporaryFolder()

    @Test fun undoRestoresOfflineDownloadWithoutFetchingAgain() = runBlocking {
        val server = MockWebServer(); server.start(java.net.InetAddress.getByName("127.0.0.1"), 0)
        try {
            val base = offlineRecipe()
            val store = OfflineRecipeStore(temp.newFolder()).apply { saveDetail(base) }
            val kitchen = DefaultKitchenRepository(null).apply { setRecipeSaved(base.id, true) }
            val manager = NotebookOfflineManager(kitchen, store,
                OfflineRecipeDownloader(ApiClient("http://127.0.0.1:${server.port}/").kitchenApi, KitchenLocalCache(null), store, OfflineImageSource { pngBytes }), { true })
            val worker = launch { manager.run() }
            withTimeout(5000) { manager.status.first { it[base.id]?.phase == OfflineRecipePhase.Ready } }
            kitchen.setRecipeSaved(base.id, false)
            withTimeout(5000) { manager.status.first { it.isEmpty() } }
            assertTrue(store.isReady(base.id))
            kitchen.setRecipeSaved(base.id, true)
            withTimeout(5000) { manager.status.first { it[base.id]?.phase == OfflineRecipePhase.Ready } }
            worker.cancelAndJoin()
            assertTrue(store.isReady(base.id))
            assertEquals(0, server.requestCount)
        } finally { server.shutdown() }
    }

    @Test fun transientFailureStopsBatchThenOtherRecipesGetATurn() = runBlocking {
        val server = MockWebServer(); server.start(java.net.InetAddress.getByName("127.0.0.1"), 0)
        try {
            val base = offlineRecipe()
            val cache = KitchenLocalCache(temp.newFolder())
            val store = OfflineRecipeStore(temp.newFolder())
            val kitchen = DefaultKitchenRepository(null)
            for (id in listOf("first", "second")) {
                cache.saveRecipeDetail(base.copy(id = id, imageUrl = "https://images.test/$id.png"))
                kitchen.setRecipeSaved(id, true)
            }
            val calls = mutableListOf<String>()
            val source = OfflineImageSource { url -> calls += url; if (url.endsWith("first.png")) throw IOException("network unavailable"); pngBytes }
            val manager = NotebookOfflineManager(kitchen, store, OfflineRecipeDownloader(ApiClient("http://127.0.0.1:${server.port}/").kitchenApi, cache, store, source), { true })
            manager.downloadPass()
            assertEquals(1, calls.size)
            manager.downloadPass()
            assertTrue(store.isReady("second"))
            assertEquals(listOf("https://images.test/first.png", "https://images.test/second.png", "https://images.test/first.png"), calls)
        } finally { server.shutdown() }
    }

    @Test fun serverRetryAfterCannotBeBypassedByManualRetry() = runBlocking {
        val server = MockWebServer(); server.start(java.net.InetAddress.getByName("127.0.0.1"), 0)
        try {
            val base = offlineRecipe().copy(imageUrl = "https://images.test/limited.png")
            val cache = KitchenLocalCache(temp.newFolder()).apply { saveRecipeDetail(base) }
            val store = OfflineRecipeStore(temp.newFolder())
            val kitchen = DefaultKitchenRepository(null).apply { setRecipeSaved(base.id, true) }
            var now = 1000L; var calls = 0; var limited = true
            val source = OfflineImageSource { calls++; if (limited) throw OfflineImageResponseException(429, 60); pngBytes }
            val manager = NotebookOfflineManager(kitchen, store, OfflineRecipeDownloader(ApiClient("http://127.0.0.1:${server.port}/").kitchenApi, cache, store, source), { true }, nowMillis = { now })
            manager.downloadPass(); manager.retry(); manager.downloadPass()
            assertEquals(1, calls)
            now = 61_000; limited = false
            manager.downloadPass()
            assertTrue(store.isReady(base.id))
        } finally { server.shutdown() }
    }

    @Test fun interruptedRefreshKeepsTheOldCompleteManifestUntilAllNewImagesAreSaved() = runBlocking {
        val server = MockWebServer(); server.start(java.net.InetAddress.getByName("127.0.0.1"), 0)
        try {
            val old = offlineRecipe()
            val store = OfflineRecipeStore(temp.newFolder()).apply { saveDetail(old) }
            val baseJson = offlineFixture().first().jsonObject.getValue("base").jsonObject
            val updated = kotlinx.serialization.json.JsonObject(baseJson + mapOf("title" to kotlinx.serialization.json.JsonPrimitive("Updated recipe"), "imageUrl" to kotlinx.serialization.json.JsonPrimitive("https://images.test/new.png")))
            server.enqueue(MockResponse().setBody(updated.toString()))
            var failImage = true
            val downloader = OfflineRecipeDownloader(ApiClient("http://127.0.0.1:${server.port}/").kitchenApi, KitchenLocalCache(null), store, OfflineImageSource { if (failImage) throw IOException("interrupted"); pngBytes })
            try { downloader.download(old.id, { true }, refresh = true); fail("interrupted refresh succeeded") } catch (_: IOException) { }
            assertEquals(old, store.original(old.id))
            assertTrue(store.isReady(old.id))
            failImage = false
            server.enqueue(MockResponse().setBody(updated.toString()))
            downloader.download(old.id, { true }, refresh = true)
            assertEquals("Updated recipe", store.read(old.id)?.title)
            assertTrue(store.isReady(old.id))
        } finally { server.shutdown() }
    }

    @Test fun failedRefreshStillReportsThatTheOldRecipeIsUsableOffline() = runBlocking {
        val server = MockWebServer(); server.start(java.net.InetAddress.getByName("127.0.0.1"), 0)
        try {
            val base = offlineRecipe()
            val store = OfflineRecipeStore(temp.newFolder()).apply { saveDetail(base) }
            val kitchen = DefaultKitchenRepository(null).apply { setRecipeSaved(base.id, true) }
            val manager = NotebookOfflineManager(kitchen, store, OfflineRecipeDownloader(ApiClient("http://127.0.0.1:${server.port}/").kitchenApi, KitchenLocalCache(null), store, OfflineImageSource { pngBytes }), { true })
            server.enqueue(MockResponse().setResponseCode(404))
            manager.refresh(); manager.downloadPass()
            assertEquals(OfflineRecipePhase.Ready, manager.status.value[base.id]?.phase)
            assertNotNull(manager.status.value[base.id]?.message)
            assertEquals(base, store.original(base.id))
        } finally { server.shutdown() }
    }

    @Test fun failedImageRetryReusesDurableTextAndFinishesAfterRecreation() = runBlocking {
        val server = MockWebServer(); server.start(java.net.InetAddress.getByName("127.0.0.1"), 0)
        try {
            val api = ApiClient("http://127.0.0.1:${server.port}/").kitchenApi
            val cache = KitchenLocalCache(temp.newFolder("cache"))
            val dir = temp.newFolder("offline")
            val store = OfflineRecipeStore(dir)
            val base = offlineRecipe().copy(imageUrl = "https://images.test/image.png")
            cache.saveRecipeDetail(base)
            val kitchen = DefaultKitchenRepository(null).apply { setRecipeSaved(base.id, true) }
            val failed = OfflineRecipeDownloader(api, cache, store, OfflineImageSource { throw IOException("offline") })
            val manager = NotebookOfflineManager(kitchen, store, failed, { true })
            manager.downloadPass()
            assertEquals(OfflineRecipePhase.Error, manager.status.value[base.id]?.phase)
            assertNotNull(store.read(base.id))
            assertFalse(store.isReady(base.id))
            val restored = OfflineRecipeStore(dir)
            val succeeded = OfflineRecipeDownloader(api, cache, restored, OfflineImageSource { pngBytes })
            NotebookOfflineManager(kitchen, restored, succeeded, { true }).downloadPass()
            assertTrue(restored.isReady(base.id))
            assertEquals(0, server.requestCount) // no need to fetch the detail again
        } finally { server.shutdown() }
    }

    @Test fun savingFromAListDownloadsFullDetailWithoutOpeningTheRecipe() = runBlocking {
        val server = MockWebServer(); server.start(java.net.InetAddress.getByName("127.0.0.1"), 0)
        try {
            server.enqueue(MockResponse().setBody(offlineFixture().first().jsonObject.getValue("base").toString()))
            val api = ApiClient("http://127.0.0.1:${server.port}/").kitchenApi
            val store = OfflineRecipeStore(temp.newFolder())
            val kitchen = DefaultKitchenRepository(null).apply { setRecipeSaved(offlineRecipe().id, true) }
            val manager = NotebookOfflineManager(kitchen, store, OfflineRecipeDownloader(api, KitchenLocalCache(null), store, OfflineImageSource { pngBytes }), { true })
            val worker = launch { manager.run() }
            withTimeout(5000) { manager.status.first { it[offlineRecipe().id]?.phase == OfflineRecipePhase.Ready } }
            worker.cancelAndJoin()
            assertEquals("/v1/recipes/${offlineRecipe().id}", server.takeRequest().path)
            assertEquals(offlineRecipe(), store.original(offlineRecipe().id))
        } finally { server.shutdown() }
    }

    @Test fun accountSwitchOrUnsaveDuringImageDownloadCannotPublishALateReadyState() = runBlocking {
        val server = MockWebServer(); server.start(java.net.InetAddress.getByName("127.0.0.1"), 0)
        try {
            for (switchAccount in listOf(true, false)) {
                val base = offlineRecipe().copy(imageUrl = "https://images.test/image.png")
                val cache = KitchenLocalCache(temp.newFolder()).apply { saveRecipeDetail(base) }
                val store = OfflineRecipeStore(temp.newFolder())
                val kitchen = DefaultKitchenRepository(null).apply { setRecipeSaved(base.id, true) }
                var active = true
                val entered = CompletableDeferred<Unit>(); val release = CompletableDeferred<Unit>()
                val source = OfflineImageSource { entered.complete(Unit); release.await(); pngBytes }
                val manager = NotebookOfflineManager(kitchen, store, OfflineRecipeDownloader(ApiClient("http://127.0.0.1:${server.port}/").kitchenApi, cache, store, source), { active })
                val task = async { manager.downloadPass() }
                withTimeout(5000) { entered.await() }
                if (switchAccount) active = false else kitchen.setRecipeSaved(base.id, false)
                release.complete(Unit); task.await()
                assertFalse(store.isReady(base.id))
                assertFalse(manager.status.value[base.id]?.phase == OfflineRecipePhase.Ready)
                active = true
                kitchen.setRecipeSaved(base.id, false)
                manager.downloadPass()
                assertNull(store.read(base.id))
            }
        } finally { server.shutdown() }
    }

    @Test fun pinnedRecipesAndIngredientSearchNeedNoNetworkAfterRestart() = runBlocking {
        val server = MockWebServer(); server.start(java.net.InetAddress.getByName("127.0.0.1"), 0)
        try {
            val folder = temp.newFolder()
            val base = offlineRecipe()
            OfflineRecipeStore(folder).saveDetail(base)
            val repository = DefaultRecipeRepository(ApiClient("http://127.0.0.1:${server.port}/").kitchenApi, KitchenLocalCache(null), OfflineRecipeStore(folder))
            withTimeout(5000) {
                val detail = repository.getRecipeDetail(base.id, 7)
                assertEquals(7, detail.data.selectedServings)
                assertEquals(7, detail.data.nutrition.servings)
                assertTrue(detail.isFromCache)
                assertEquals(listOf(base.id), repository.getRecipesByIds(listOf(base.id)).data.recipes.map { it.id })
                val query = base.ingredients.first().displayName
                assertEquals(listOf(base.id), repository.searchSavedRecipesLocally(listOf(base.id), query)?.data?.items?.map { it.id })
                assertTrue(repository.searchSavedRecipesLocally(listOf(base.id), "not-an-ingredient")!!.data.items.isEmpty())
            }
            assertEquals(0, server.requestCount)
        } finally { server.shutdown() }
    }

    @Test fun invalidImageResponsesAndOversizedBodiesRemainPending() = runTest {
        val server = MockWebServer(); server.start(java.net.InetAddress.getByName("127.0.0.1"), 0)
        try {
            val source = HttpOfflineImageSource(okhttp3.OkHttpClient(), allowLocalHttp = true, imageIsDecodable = { it.contentEquals(pngBytes) })
            val url = "http://127.0.0.1:${server.port}/image"
            for (response in listOf(MockResponse().setHeader("Content-Type", "text/html").setBody("<html>error</html>"),
                MockResponse().setHeader("Content-Type", "image/png").setBody(""),
                MockResponse().setHeader("Content-Type", "image/png").setHeader("Content-Length", (HttpOfflineImageSource.MAX_IMAGE_BYTES + 1).toString()))) {
                server.enqueue(response)
                try { source.fetch(url); fail("invalid image accepted") } catch (_: IOException) { }
            }
            server.enqueue(MockResponse().setHeader("Content-Type", "image/png").setBody(okio.Buffer().write(pngBytes)))
            assertArrayEquals(pngBytes, source.fetch(url))
        } finally { server.shutdown() }
    }
}
