package com.example.comnhalacanh

import androidx.test.platform.app.InstrumentationRegistry
import com.example.comnhalacanh.data.local.KitchenLocalCache
import com.example.comnhalacanh.data.offline.*
import com.example.comnhalacanh.data.remote.ApiClient
import com.example.comnhalacanh.data.repository.DefaultKitchenRepository
import com.example.comnhalacanh.data.repository.DefaultRecipeRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.net.URI
import java.util.UUID

class NotebookOfflineBackendTest {
    @Test fun actualGoRecipeSurvivesStorageRecreationAndScalesWithoutAnyServer() = runBlocking {
        val baseUrl = InstrumentationRegistry.getArguments().getString("notebookTestBaseUrl")
        assumeTrue("Requires isolated local backend", baseUrl != null)
        require(URI(baseUrl!!).host in setOf("127.0.0.1", "10.0.2.2", "localhost"))
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val root = File(context.noBackupFilesDir, "offline-backend-${UUID.randomUUID()}").apply { mkdirs() }
        val prefs = context.getSharedPreferences(root.name, 0)
        try {
            val client = ApiClient(baseUrl)
            val cache = KitchenLocalCache(File(root, "cache"))
            val store = OfflineRecipeStore(File(root, "saved"))
            val kitchen = DefaultKitchenRepository(prefs).apply { setRecipeSaved("thit-kho-trung", true) }
            val downloads = NotebookOfflineManager(kitchen, store,
                OfflineRecipeDownloader(client.kitchenApi, cache, store, HttpOfflineImageSource(client.baseOkHttpClient, true)), { true })
            downloads.downloadPass()
            assertTrue(store.isReady("thit-kho-trung"))
            assertNotNull(store.original("thit-kho-trung")?.offlineScaling)
            val restored = OfflineRecipeStore(File(root, "saved"))
            val disconnected = ApiClient("http://127.0.0.1:1/")
            val repository = DefaultRecipeRepository(disconnected.kitchenApi, KitchenLocalCache(null), restored)
            assertEquals(listOf("thit-kho-trung"), DefaultKitchenRepository(prefs).kitchen.value.savedIds)
            for (servings in listOf(2, 3, 4, 12, 50, 2)) {
                val result = repository.getRecipeDetail("thit-kho-trung", servings)
                assertTrue(result.isFromCache)
                assertNull(result.warningMessage)
                assertEquals(servings, result.data.nutrition.servings)
                assertEquals(servings * 125.0, result.data.ingredients.first { it.ingredientId == "thit-ba-chi" }.quantity!!, 0.00001)
                assertTrue(result.data.steps.isNotEmpty())
            }
            assertEquals(1, repository.getRecipesByIds(listOf("thit-kho-trung")).data.recipes.size)
            assertEquals(1, repository.searchSavedRecipesLocally(listOf("thit-kho-trung"), "THIT   BA CHI")!!.data.items.size)
        } finally {
            prefs.edit().clear().commit()
            check(root.canonicalFile.parentFile == context.noBackupFilesDir.canonicalFile)
            root.deleteRecursively()
        }
    }
}
