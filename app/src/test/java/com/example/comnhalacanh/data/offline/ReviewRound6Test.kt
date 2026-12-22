package com.example.comnhalacanh.data.offline

import com.example.comnhalacanh.data.local.KitchenLocalCache
import com.example.comnhalacanh.data.remote.ApiClient
import com.example.comnhalacanh.data.repository.DefaultKitchenRepository
import com.example.comnhalacanh.data.repository.DefaultRecipeRepository
import com.example.comnhalacanh.domain.model.RecipeDetail
import com.example.comnhalacanh.domain.model.RecipeSearchScope
import com.example.comnhalacanh.domain.model.RecipeSummary
import com.example.comnhalacanh.domain.model.searchStagePriority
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.util.concurrent.Executors

@OptIn(ExperimentalCoroutinesApi::class)
class ReviewRound6Test {
    @get:Rule val temp = TemporaryFolder()

    @Test
    fun cachedIngredientsFoundWhenOfflineWithoutOfflineDownload() = runBlocking {
        Executors.newSingleThreadExecutor().asCoroutineDispatcher().use { dispatcher ->
            Dispatchers.setMain(dispatcher)
            try {
                val base = offlineRecipe()
                val saved = OfflineRecipeStore(temp.newFolder())
                val cache = KitchenLocalCache(temp.newFolder())
                cache.saveRecipeDetail(base)
                val repo = DefaultRecipeRepository(ApiClient("http://127.0.0.1:1/").kitchenApi, cache, saved)
                val k = DefaultKitchenRepository(null)
                k.setRecipeSaved(base.id, true)
                val vm = withContext(dispatcher) { NotebookViewModel(k, repo) }
                withTimeout(5000) { vm.uiState.first { !it.isLoading && it.savedRecipes.size == 1 } }

                withContext(dispatcher) { vm.onQueryChange("thịt kho") }
                val titleState = withTimeout(5000) { vm.uiState.first { it.query == "thịt kho" && !it.isLoading } }
                assertEquals(listOf(base.title), titleState.filteredRecipes.map { it.title })
                assertNull(titleState.error)
                assertTrue(titleState.isFromCache)

                withContext(dispatcher) { vm.onQueryChange("nước dừa") }
                val ingState = withTimeout(5000) { vm.uiState.first { it.query == "nước dừa" && !it.isLoading } }
                assertEquals(listOf(base.title), ingState.filteredRecipes.map { it.title })
                assertNull(ingState.error)
                assertTrue(ingState.isFromCache)
                assertEquals(false, ingState.isIngredientScopeIncomplete)
            } finally {
                Dispatchers.resetMain()
            }
        }
    }

    @Test
    fun missingIngredientDataOfflineReportsIncompleteScopeEvenWhenEmpty() = runBlocking {
        Executors.newSingleThreadExecutor().asCoroutineDispatcher().use { dispatcher ->
            Dispatchers.setMain(dispatcher)
            try {
                val base = offlineRecipe()
                val saved = OfflineRecipeStore(temp.newFolder())
                val cache = KitchenLocalCache(temp.newFolder())
                // Summary only — no detail in OfflineRecipeStore or KitchenLocalCache.
                cache.saveRecipeSummaries(listOf(base.toSummary()))
                val repo = DefaultRecipeRepository(ApiClient("http://127.0.0.1:1/").kitchenApi, cache, saved)
                val k = DefaultKitchenRepository(null)
                k.setRecipeSaved(base.id, true)
                val vm = withContext(dispatcher) { NotebookViewModel(k, repo) }
                withTimeout(5000) { vm.uiState.first { !it.isLoading && it.savedRecipes.size == 1 } }

                withContext(dispatcher) { vm.onQueryChange("nước dừa") }
                val state = withTimeout(5000) { vm.uiState.first { it.query == "nước dừa" && !it.isLoading } }
                assertTrue(state.filteredRecipes.isEmpty())
                assertTrue(state.isFromCache)
                assertTrue(state.isIngredientScopeIncomplete)
                assertNull(state.error)
            } finally {
                Dispatchers.resetMain()
            }
        }
    }

    @Test
    fun cachedDetailWithoutSummaryStillFoundOffline() = runBlocking {
        Executors.newSingleThreadExecutor().asCoroutineDispatcher().use { dispatcher ->
            Dispatchers.setMain(dispatcher)
            try {
                val base = offlineRecipe()
                val saved = OfflineRecipeStore(temp.newFolder())
                val cacheDir = temp.newFolder()
                val cache = KitchenLocalCache(cacheDir)
                cache.saveRecipeDetail(base)
                // Remove summary index file so only detail JSON remains.
                java.io.File(cacheDir, "saved_recipes_cache.json").delete()

                val repo = DefaultRecipeRepository(ApiClient("http://127.0.0.1:1/").kitchenApi, cache, saved)
                val k = DefaultKitchenRepository(null)
                k.setRecipeSaved(base.id, true)
                val vm = withContext(dispatcher) { NotebookViewModel(k, repo) }
                withTimeout(5000) { vm.uiState.first { !it.isLoading && it.savedRecipes.size == 1 } }

                withContext(dispatcher) { vm.onQueryChange("nước dừa") }
                val state = withTimeout(5000) { vm.uiState.first { it.query == "nước dừa" && !it.isLoading } }
                assertEquals(listOf(base.id), state.filteredRecipes.map { it.id })
                assertTrue(state.isFromCache)
                assertNull(state.error)
            } finally {
                Dispatchers.resetMain()
            }
        }
    }

    @Test
    fun unaccentedKhoAndDriedDishesMatchContextually() {
        val base = offlineRecipe()
        val dryAndBitter = listOf("Thịt bò khô", "Canh khổ qua nhồi thịt").mapIndexed { n, t ->
            base.copy(id = "d$n", title = t, ingredients = emptyList())
        }
        val cases1 = listOf(
            "bo kho" to emptyList(),
            "bò kho" to emptyList(),
            "thit kho" to emptyList(),
            "thịt kho" to emptyList(),
            "thit bo kho" to listOf("Thịt bò khô"),
            "kho qua" to listOf("Canh khổ qua nhồi thịt"),
            "canh kho qua" to listOf("Canh khổ qua nhồi thịt"),
        )
        for ((q, want) in cases1) {
            for (scope in listOf(RecipeSearchScope.Title, RecipeSearchScope.Auto)) {
                val page = LocalRecipeSearchMatcher.search(dryAndBitter, q, scope)
                assertEquals("dryAndBitter q=$q scope=$scope stage=${page.matchStage}", want, page.items.map { it.title })
                val mixed = LocalRecipeSearchMatcher.searchMixed(dryAndBitter.map { it.toSummary() }, emptyMap(), q, scope)
                assertEquals("dryAndBitter mixed q=$q scope=$scope", want, mixed.items.map { it.title })
            }
        }

        val dried = listOf("Khô gà lá chanh", "Khô mực nướng").mapIndexed { n, t ->
            base.copy(id = "k$n", title = t, ingredients = emptyList())
        }
        val cases2 = listOf(
            "khô gà lá chanh" to listOf("Khô gà lá chanh"),
            "kho ga la chanh" to listOf("Khô gà lá chanh"),
            "khô mực nướng" to listOf("Khô mực nướng"),
            "kho muc nuong" to listOf("Khô mực nướng"),
            "kho ga" to listOf("Khô gà lá chanh"),
            "kho muc" to listOf("Khô mực nướng"),
        )
        for ((q, want) in cases2) {
            for (scope in listOf(RecipeSearchScope.Title, RecipeSearchScope.Auto)) {
                val page = LocalRecipeSearchMatcher.search(dried, q, scope)
                assertEquals("dried q=$q scope=$scope stage=${page.matchStage}", want, page.items.map { it.title })
                val mixed = LocalRecipeSearchMatcher.searchMixed(dried.map { it.toSummary() }, emptyMap(), q, scope)
                assertEquals("dried mixed q=$q scope=$scope", want, mixed.items.map { it.title })
            }
        }
    }

    @Test
    fun caKhoRanksFishBeforeEggplantAndKeepsExactTitleFirst() {
        val base = offlineRecipe()
        val dishes = listOf("Cà kho tiêu", "Cá rô kho gừng", "Cá lóc kho tộ").mapIndexed { n, t ->
            base.copy(id = "c$n", title = t, ingredients = emptyList())
        }
        for (scope in listOf(RecipeSearchScope.Title, RecipeSearchScope.Auto)) {
            val caKho = LocalRecipeSearchMatcher.search(dishes, "ca kho", scope)
            assertEquals(
                "ca kho scope=$scope",
                listOf("Cá rô kho gừng", "Cá lóc kho tộ", "Cà kho tiêu"),
                caKho.items.map { it.title },
            )
            val caHuyen = LocalRecipeSearchMatcher.search(dishes, "cà kho", scope)
            assertEquals(listOf("Cà kho tiêu"), caHuyen.items.map { it.title })
            val caSac = LocalRecipeSearchMatcher.search(dishes, "cá kho", scope)
            assertEquals(listOf("Cá rô kho gừng", "Cá lóc kho tộ"), caSac.items.map { it.title })
        }

        // Exact title match "Cà kho" remains first.
        val withExact = listOf("Cá rô kho gừng", "Cà kho", "Cá lóc kho tộ").mapIndexed { n, t ->
            base.copy(id = "e$n", title = t, ingredients = emptyList())
        }
        val exactPage = LocalRecipeSearchMatcher.search(withExact, "ca kho", RecipeSearchScope.Auto)
        assertEquals("Cà kho", exactPage.items.first().title)

        // Chunked 40 + 2 merge preserves exact global ranking via rankKey.
        val filler = (1..40).map { i -> base.copy(id = "f$i", title = "Canh rau $i", ingredients = emptyList()) }
        val chunked = filler + listOf(
            base.copy(id = "z1", title = "Cà kho tiêu", ingredients = emptyList()),
            base.copy(id = "z2", title = "Cá rô kho gừng", ingredients = emptyList()),
        )
        val merged = mergeChunks(chunked, "ca kho", RecipeSearchScope.Auto)
        assertEquals(listOf("Cá rô kho gừng", "Cà kho tiêu"), merged.map { it.title })
    }

    private fun mergeChunks(dishes: List<RecipeDetail>, query: String, scope: RecipeSearchScope): List<RecipeSummary> {
        var bestPrio = Int.MAX_VALUE
        val winners = linkedMapOf<String, RecipeSummary>()
        dishes.chunked(40).forEach { chunk ->
            val page = LocalRecipeSearchMatcher.search(chunk, query, scope)
            if (page.items.isNotEmpty()) {
                val prio = searchStagePriority(page.matchStage, page.matchedScope)
                if (prio < bestPrio) {
                    bestPrio = prio
                    winners.clear()
                }
                if (prio == bestPrio) {
                    page.items.forEach { winners[it.id] = it }
                }
            }
        }
        return winners.values.sortedWith(compareBy({ it.rankKey ?: "\uffff" }, { it.id }))
    }
}
