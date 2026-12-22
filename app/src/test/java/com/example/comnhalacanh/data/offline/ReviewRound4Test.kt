package com.example.comnhalacanh.data.offline

import com.example.comnhalacanh.data.local.KitchenLocalCache
import com.example.comnhalacanh.data.remote.ApiClient
import com.example.comnhalacanh.data.repository.DefaultKitchenRepository
import com.example.comnhalacanh.data.repository.DefaultRecipeRepository
import com.example.comnhalacanh.domain.model.RecipeSearchScope
import com.example.comnhalacanh.domain.model.RecipeSummary
import com.example.comnhalacanh.ui.discover.LocalRecipeSearchMatcher
import com.example.comnhalacanh.ui.notebook.NotebookViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.util.concurrent.Executors

@OptIn(ExperimentalCoroutinesApi::class)
class ReviewRound4Test {
    @get:Rule val temp = TemporaryFolder()

    @Test
    fun mixedDownloadsOffline() = runBlocking {
        Executors.newSingleThreadExecutor().asCoroutineDispatcher().use { dispatcher ->
            Dispatchers.setMain(dispatcher)
            try {
                val base = offlineRecipe().copy(id = "thit-kho-trung", title = "Thịt kho trứng")
                val saved = OfflineRecipeStore(temp.newFolder())
                saved.saveDetail(base)
                val cache = KitchenLocalCache(temp.newFolder())
                cache.saveRecipeSummaries(listOf(RecipeSummary("ca-ri-bo", "Cà ri bò"), base.toSummary()))
                val repo = DefaultRecipeRepository(ApiClient("http://127.0.0.1:1/").kitchenApi, cache, saved)
                val k = DefaultKitchenRepository(null)
                k.setRecipeSaved(base.id, true)
                k.setRecipeSaved("ca-ri-bo", true)
                val vm = withContext(dispatcher) { NotebookViewModel(k, repo) }
                withTimeout(5000) { vm.uiState.first { !it.isLoading && it.savedRecipes.size == 2 } }
                withContext(dispatcher) { vm.onQueryChange("thịt kho") }
                val final = withTimeout(5000) { vm.uiState.first { it.query == "thịt kho" && !it.isLoading } }
                assertEquals("error=${final.error}", listOf(base.id), final.filteredRecipes.map { it.id })
                assertTrue("expected cached/offline flag", final.isFromCache)
            } finally {
                Dispatchers.resetMain()
            }
        }
    }

    @Test
    fun noBraisedDishInSavedSubset() {
        val base = offlineRecipe()
        val two = listOf(
            base.copy(id = "dry", title = "Thịt bò khô"),
            base.copy(id = "soup", title = "Canh khổ qua nhồi thịt"),
        )
        for (q in listOf("thit kho", "thịt kho")) {
            for (scope in listOf(RecipeSearchScope.Auto, RecipeSearchScope.Title)) {
                val page = LocalRecipeSearchMatcher.search(two, q, scope)
                assertTrue("q=$q scope=$scope stage=${page.matchStage} returned=${page.items.map { it.title }}", page.items.isEmpty())
            }
        }
        // Valid contextual relaxed queries still match.
        val boKho = LocalRecipeSearchMatcher.search(two, "thit bo kho", RecipeSearchScope.Auto)
        assertEquals(listOf("dry"), boKho.items.map { it.id })
        val khoQua = LocalRecipeSearchMatcher.search(two, "canh kho qua", RecipeSearchScope.Auto)
        assertEquals(listOf("soup"), khoQua.items.map { it.id })
    }
}
