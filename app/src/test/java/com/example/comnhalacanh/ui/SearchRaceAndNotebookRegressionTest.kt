package com.example.comnhalacanh.ui

import com.example.comnhalacanh.data.repository.DefaultKitchenRepository
import com.example.comnhalacanh.data.repository.RecipeRepository
import com.example.comnhalacanh.domain.model.AppError
import com.example.comnhalacanh.domain.model.AppErrorKind
import com.example.comnhalacanh.domain.model.AppException
import com.example.comnhalacanh.domain.model.CachedData
import com.example.comnhalacanh.domain.model.RecipeBatchResult
import com.example.comnhalacanh.domain.model.RecipeDetail
import com.example.comnhalacanh.domain.model.RecipePage
import com.example.comnhalacanh.domain.model.RecipeSearchScope
import com.example.comnhalacanh.domain.model.RecipeSummary
import com.example.comnhalacanh.ui.discover.DiscoverViewModel
import com.example.comnhalacanh.ui.notebook.NotebookViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SearchRaceAndNotebookRegressionTest {
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun recipe(id: String, title: String = "Món $id", rankKey: String? = null) = RecipeSummary(
        id = id,
        title = title,
        summary = "Tóm tắt",
        category = "main",
        difficulty = "easy",
        spiceLevel = "none",
        totalMinutes = 30,
        defaultServings = 4,
        rankKey = rankKey,
    )

    private class ControllableRecipeRepo(
        private val onGetRecipes: suspend (
            query: String, category: String?, maxMinutes: Int?, ids: List<String>?,
            sort: String, cursor: String?, pageSize: Int, scope: String?,
        ) -> CachedData<RecipePage>,
        private val onGetByIds: suspend (ids: List<String>) -> CachedData<RecipeBatchResult> = { ids ->
            CachedData(RecipeBatchResult(ids.map { RecipeSummary(it, "Món $it", "", "main", "easy", "none", 30, 4) }, emptyList()))
        },
    ) : RecipeRepository {
        override val knownRecipes: StateFlow<Map<String, RecipeSummary>> = MutableStateFlow(emptyMap())
        override suspend fun getRecipes(
            query: String, category: String?, maxMinutes: Int?, ids: List<String>?,
            sort: String, cursor: String?, pageSize: Int, scope: String?,
        ): CachedData<RecipePage> = onGetRecipes(query, category, maxMinutes, ids, sort, cursor, pageSize, scope)

        override suspend fun getRecipesByIds(ids: List<String>): CachedData<RecipeBatchResult> = onGetByIds(ids)

        override suspend fun getRecipeDetail(id: String, servings: Int?): CachedData<RecipeDetail> =
            throw UnsupportedOperationException()
    }

    @Test
    fun discoverQueryAClearsImmediatelyWhenSwitchingToQueryBAndShowsErrorOnTimeout() = runTest {
        var failNext = false
        val repo = ControllableRecipeRepo(onGetRecipes = { query, _, _, _, _, _, _, _ ->
            if (failNext) {
                throw AppException(AppError(AppErrorKind.Timeout, userMessage = "Hết thời gian chờ", retryable = true))
            }
            val item = if (query == "gà kho") recipe("ga-kho", "Gà kho gừng") else recipe("browse-1", "Món mặc định")
            CachedData(RecipePage(listOf(item), nextCursor = "cursor-ga", total = 10, matchedScope = if (query.isNotEmpty()) "title" else null))
        })
        val vm = DiscoverViewModel(repo, DefaultKitchenRepository(null))
        advanceUntilIdle()

        vm.onQueryChange("gà kho")
        advanceTimeBy(300)
        advanceUntilIdle()
        assertEquals(listOf("ga-kho"), vm.uiState.value.recipes.map { it.id })
        assertEquals("cursor-ga", vm.uiState.value.nextCursor)
        assertEquals("title", vm.uiState.value.matchedScope)

        // Query B starts loading: stale results, cursor, total, matchedScope cleared immediately.
        failNext = true
        vm.onQueryChange("thịt kho")
        assertTrue(vm.uiState.value.isLoading)
        assertTrue(vm.uiState.value.recipes.isEmpty())
        assertEquals(0, vm.uiState.value.total)
        assertNull(vm.uiState.value.nextCursor)
        assertNull(vm.uiState.value.matchedScope)

        // Query B times out: error shown, NO stale gà kho results.
        advanceTimeBy(300)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isLoading)
        assertTrue(vm.uiState.value.recipes.isEmpty())
        assertNotNull(vm.uiState.value.error)

        // Retry uses latest query ("thịt kho") and clears error.
        failNext = false
        vm.retry()
        advanceUntilIdle()
        assertNull(vm.uiState.value.error)
        assertEquals(1, vm.uiState.value.recipes.size)
    }

    @Test
    fun discoverSlowQueryACannotOverwriteFastQueryBOrLeakDuringDebounce() = runTest {
        val gateA = CompletableDeferred<CachedData<RecipePage>>()
        val repo = ControllableRecipeRepo(onGetRecipes = { query, _, _, _, _, _, _, _ ->
            when (query) {
                "gà kho" -> gateA.await()
                "thịt kho" -> CachedData(RecipePage(listOf(recipe("thit-kho", "Thịt kho")), null, 1, "title"))
                else -> CachedData(RecipePage(listOf(recipe("init", "Khởi tạo")), null, 1, null))
            }
        })
        val vm = DiscoverViewModel(repo, DefaultKitchenRepository(null))
        advanceUntilIdle()

        vm.onQueryChange("gà kho")
        advanceTimeBy(300)
        runCurrent() // Request A is now suspended on gateA.

        // User switches to "thịt kho" while A is still in flight.
        vm.onQueryChange("thịt kho")
        // Response A arrives DURING the debounce window of B -> must NOT overwrite UI!
        gateA.complete(CachedData(RecipePage(listOf(recipe("ga-kho", "Gà kho")), null, 1, "title")))
        runCurrent()
        assertTrue(vm.uiState.value.recipes.isEmpty())
        assertTrue(vm.uiState.value.isLoading)

        // Debounce finishes and B wins.
        advanceTimeBy(300)
        advanceUntilIdle()
        assertEquals(listOf("thit-kho"), vm.uiState.value.recipes.map { it.id })
    }

    @Test
    fun discoverWhitespaceOnlyChangeDoesNotStickLoading() = runTest {
        val repo = ControllableRecipeRepo(onGetRecipes = { query, _, _, _, _, _, _, _ ->
            CachedData(RecipePage(listOf(recipe("r1", query)), null, 1, if (query.isNotEmpty()) "title" else null))
        })
        val vm = DiscoverViewModel(repo, DefaultKitchenRepository(null))
        advanceUntilIdle()

        vm.onQueryChange("thịt kho")
        advanceTimeBy(300)
        advanceUntilIdle()
        assertEquals(listOf("r1"), vm.uiState.value.recipes.map { it.id })
        assertFalse(vm.uiState.value.isLoading)

        vm.onQueryChange("thịt kho   ")
        advanceTimeBy(300)
        advanceUntilIdle()
        assertEquals(listOf("r1"), vm.uiState.value.recipes.map { it.id })
        assertFalse(vm.uiState.value.isLoading)
    }

    @Test
    fun notebookAutoScopeUsesBackendAutoPerChunkAndPrioritizesTitleAcrossChunks() = runTest {
        val seenScopes = mutableListOf<String?>()
        val ids = (1..81).map { "r-$it" }
        val kitchen = DefaultKitchenRepository(null)
        ids.forEach { kitchen.toggleRecipeSaved(it) }

        val repo = ControllableRecipeRepo(onGetRecipes = { _, _, _, chunkIds, _, _, _, scope ->
            seenScopes += scope
            val set = chunkIds.orEmpty().toSet()
            when {
                "r-1" in set -> CachedData(
                    RecipePage(listOf(recipe("r-1", "Món khớp nguyên liệu", rankKey = "1|00|00|00|00|00|0000|0000|0000|00000000001|r-1")), null, 1, "ingredient"),
                )
                "r-81" in set -> CachedData(
                    RecipePage(listOf(recipe("r-81", "Món khớp tên cuối", rankKey = "0|00|00|00|00|00|0000|0000|0000|00000000001|r-81")), null, 1, "title"),
                )
                else -> CachedData(RecipePage(emptyList(), null, 0, null))
            }
        })

        val vm = NotebookViewModel(kitchen, repo)
        advanceUntilIdle()

        vm.onQueryChange("thit kho")
        advanceTimeBy(300)
        advanceUntilIdle()

        // Must ALWAYS call backend with scope=auto (never escalate to multi-ingredient scope=ingredient!).
        assertTrue(seenScopes.isNotEmpty())
        assertTrue(seenScopes.all { it == RecipeSearchScope.Auto.apiValue })
        // Global title match from chunk 3 (r-81) must strictly beat ingredient match from chunk 1 (r-1).
        assertEquals("title", vm.uiState.value.matchedScope)
        assertEquals(listOf("r-81"), vm.uiState.value.filteredRecipes.map { it.id })

        // Clearing query restores original bookmark order.
        vm.onQueryChange("")
        advanceUntilIdle()
        assertNull(vm.uiState.value.matchedScope)
        assertEquals(ids, vm.uiState.value.filteredRecipes.map { it.id })
    }

    @Test
    fun notebookAutoScopeWithNoTitleMatchesUsesGlobalIngredientFallbackAndRankKey() = runTest {
        val ids = (1..41).map { "r-$it" }
        val kitchen = DefaultKitchenRepository(null)
        ids.forEach { kitchen.toggleRecipeSaved(it) }

        val repo = ControllableRecipeRepo(onGetRecipes = { _, _, _, chunkIds, _, _, _, scope ->
            assertEquals("auto", scope)
            val set = chunkIds.orEmpty().toSet()
            when {
                "r-2" in set -> CachedData(
                    RecipePage(listOf(recipe("r-2", "Ing weaker", rankKey = "1|00|02|00|01|00|0000|0000|0001|00000000002|r-2")), null, 1, "ingredient"),
                )
                "r-41" in set -> CachedData(
                    RecipePage(listOf(recipe("r-41", "Ing stronger", rankKey = "1|00|00|00|00|00|0000|0000|0000|00000000001|r-41")), null, 1, "ingredient"),
                )
                else -> CachedData(RecipePage(emptyList(), null, 0, null))
            }
        })

        val vm = NotebookViewModel(kitchen, repo)
        advanceUntilIdle()
        vm.onQueryChange("nuoc dua")
        advanceTimeBy(300)
        advanceUntilIdle()

        assertEquals("ingredient", vm.uiState.value.matchedScope)
        assertEquals(listOf("r-41", "r-2"), vm.uiState.value.filteredRecipes.map { it.id })
    }

    // --- Independent regression tests from Round 2 Review ---

    @Test
    fun discoverReturnBeforeDebounce() = runTest {
        val repo = ControllableRecipeRepo(onGetRecipes = { q, _, _, _, _, _, _, _ ->
            CachedData(RecipePage(listOf(recipe("id", q.ifEmpty { "browse" })), null, 1, "title", "strict_title"))
        })
        val vm = DiscoverViewModel(repo, DefaultKitchenRepository(null))
        advanceUntilIdle()
        vm.onQueryChange("thit kho")
        advanceUntilIdle()
        assertEquals("thit kho", vm.uiState.value.recipes.single().title)
        vm.onQueryChange("thit kho t")
        advanceTimeBy(100)
        vm.onQueryChange("thit kho")
        advanceUntilIdle()
        assertFalse("stuck: ${vm.uiState.value}", vm.uiState.value.isLoading)
        assertEquals("thit kho", vm.uiState.value.recipes.single().title)
    }

    @Test
    fun notebookReturnBeforeDebounce() = runTest {
        val k = DefaultKitchenRepository(null)
        k.toggleRecipeSaved("id")
        val repo = ControllableRecipeRepo(onGetRecipes = { q, _, _, _, _, _, _, _ ->
            CachedData(RecipePage(listOf(recipe("id", q.ifEmpty { "browse" })), null, 1, "title", "strict_title"))
        })
        val vm = NotebookViewModel(k, repo)
        advanceUntilIdle()
        vm.onQueryChange("thit kho")
        advanceUntilIdle()
        assertEquals("thit kho", vm.uiState.value.filteredRecipes.single().title)
        vm.onQueryChange("thit kho t")
        advanceTimeBy(100)
        vm.onQueryChange("thit kho")
        advanceUntilIdle()
        assertFalse("stuck: ${vm.uiState.value}", vm.uiState.value.isLoading)
        assertEquals("thit kho", vm.uiState.value.filteredRecipes.single().title)
    }

    @Test
    fun discoverScopeDuringDebounce() = runTest {
        val repo = ControllableRecipeRepo(onGetRecipes = { q, _, _, _, _, _, _, _ ->
            CachedData(RecipePage(listOf(recipe("id", q.ifEmpty { "browse" })), null, 1, "title", "strict_title"))
        })
        val vm = DiscoverViewModel(repo, DefaultKitchenRepository(null))
        advanceUntilIdle()
        vm.onQueryChange("ga kho")
        advanceUntilIdle()
        vm.onQueryChange("thit kho")
        advanceTimeBy(100)
        vm.onScopeChange(RecipeSearchScope.Title)
        runCurrent()
        val before = vm.uiState.value
        advanceUntilIdle()
        assertEquals("thit kho", vm.uiState.value.recipes.single().title)
        assertTrue("stale: $before", before.recipes.none { it.title == "ga kho" })
    }

    // --- Additional virtual-time race condition regression tests ---

    @Test
    fun discoverABA_at299msAnd301ms() = runTest {
        val repo = ControllableRecipeRepo(onGetRecipes = { q, _, _, _, _, _, _, _ ->
            CachedData(RecipePage(listOf(recipe("id", q.ifEmpty { "browse" })), null, 1, "title", "strict_title"))
        })
        val vm = DiscoverViewModel(repo, DefaultKitchenRepository(null))
        advanceUntilIdle()
        vm.onQueryChange("thit kho")
        advanceUntilIdle()

        vm.onQueryChange("thit kho x")
        advanceTimeBy(299)
        vm.onQueryChange("thit kho")
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isLoading)
        assertEquals("thit kho", vm.uiState.value.recipes.single().title)

        vm.onQueryChange("thit kho y")
        advanceTimeBy(301)
        vm.onQueryChange("thit kho")
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isLoading)
        assertEquals("thit kho", vm.uiState.value.recipes.single().title)
    }

    @Test
    fun discoverBrowseToQueryToBrowseDuringDebounce() = runTest {
        val repo = ControllableRecipeRepo(onGetRecipes = { q, _, _, _, _, _, _, _ ->
            CachedData(RecipePage(listOf(recipe("id", q.ifEmpty { "browse" })), null, 1, if (q.isEmpty()) null else "title"))
        })
        val vm = DiscoverViewModel(repo, DefaultKitchenRepository(null))
        advanceUntilIdle()
        assertEquals("browse", vm.uiState.value.recipes.single().title)

        vm.onQueryChange("ca kho")
        advanceTimeBy(100)
        vm.onQueryChange("")
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isLoading)
        assertEquals("browse", vm.uiState.value.recipes.single().title)
        assertNull(vm.uiState.value.matchedScope)
    }

    @Test
    fun discoverLateErrorFromQueryACannotOverwriteQueryB() = runTest {
        val gateA = CompletableDeferred<CachedData<RecipePage>>()
        val repo = ControllableRecipeRepo(onGetRecipes = { q, _, _, _, _, _, _, _ ->
            when (q) {
                "a" -> gateA.await()
                "b" -> CachedData(RecipePage(listOf(recipe("b-1", "Result B")), null, 1, "title"))
                else -> CachedData(RecipePage(listOf(recipe("init", "Init")), null, 1, null))
            }
        })
        val vm = DiscoverViewModel(repo, DefaultKitchenRepository(null))
        advanceUntilIdle()

        vm.onQueryChange("a")
        advanceTimeBy(300)
        runCurrent()

        vm.onQueryChange("b")
        advanceTimeBy(300)
        runCurrent()
        assertEquals("Result B", vm.uiState.value.recipes.single().title)

        // Late error from A arrives after B already succeeded.
        gateA.completeExceptionally(AppException(AppError(AppErrorKind.Timeout, userMessage = "Old timeout")))
        advanceUntilIdle()
        assertNull(vm.uiState.value.error)
        assertEquals("Result B", vm.uiState.value.recipes.single().title)
    }

    @Test
    fun discoverStaleFilterPreviewAndPaginationAreIgnored() = runTest {
        val previewGate = CompletableDeferred<CachedData<RecipePage>>()
        val page2Gate = CompletableDeferred<CachedData<RecipePage>>()
        val repo = ControllableRecipeRepo(onGetRecipes = { q, _, _, _, _, cursor, pageSize, _ ->
            when {
                pageSize == 1 && q == "a" -> previewGate.await()
                pageSize == 1 && q == "b" -> CachedData(RecipePage(listOf(recipe("p-b")), null, 7, "title"))
                cursor == "c-a" -> page2Gate.await()
                q == "a" -> CachedData(RecipePage(listOf(recipe("a-1", "A1")), "c-a", 2, "title"))
                q == "b" -> CachedData(RecipePage(listOf(recipe("b-1", "B1")), null, 1, "title"))
                else -> CachedData(RecipePage(listOf(recipe("init", "Init")), null, 1, null))
            }
        })
        val vm = DiscoverViewModel(repo, DefaultKitchenRepository(null))
        advanceUntilIdle()

        vm.onQueryChange("a")
        advanceTimeBy(300)
        runCurrent()
        vm.loadNextPage()
        runCurrent()
        vm.onDraftFilterChange(com.example.comnhalacanh.ui.discover.RecipeFilters(maxMinutes = 30))
        advanceTimeBy(250)
        runCurrent()

        // Switch to query B while both pagination and filter preview for A are in flight.
        vm.onQueryChange("b")
        // Immediately cleared before either debounce elapses.
        assertNull(vm.uiState.value.draftPreviewCount)
        advanceTimeBy(300)
        runCurrent()
        assertEquals(listOf("b-1"), vm.uiState.value.recipes.map { it.id })
        // At 300ms, preview for B (250ms debounce) already returned fresh count 7.
        assertEquals(7, vm.uiState.value.draftPreviewCount)

        // Complete stale responses from A.
        page2Gate.complete(CachedData(RecipePage(listOf(recipe("a-2", "A2")), null, 2, "title")))
        previewGate.complete(CachedData(RecipePage(listOf(recipe("p-a")), null, 99, "title")))
        advanceUntilIdle()
        assertEquals(listOf("b-1"), vm.uiState.value.recipes.map { it.id })
        assertEquals(7, vm.uiState.value.draftPreviewCount)
    }

    @Test
    fun notebook42RecipesStrictTitleExcludesRelaxedChunkMatches() = runTest {
        val strictIds = (1..12).map { "strict-$it" }
        val fillerIds = (13..40).map { "filler-$it" }
        val relaxedIds = listOf("thit-bo-kho", "canh-kho-qua")
        val allIds = strictIds + fillerIds + relaxedIds // 42 bookmarks

        val kitchen = DefaultKitchenRepository(null)
        allIds.forEach { kitchen.toggleRecipeSaved(it) }

        val repo = ControllableRecipeRepo(onGetRecipes = { q, _, _, chunkIds, _, _, _, scope ->
            assertEquals("thit kho", q)
            assertEquals("auto", scope)
            val set = chunkIds.orEmpty().toSet()
            val chunkStrict = strictIds.filter { it in set }
            if (chunkStrict.isNotEmpty()) {
                CachedData(
                    RecipePage(
                        items = chunkStrict.mapIndexed { idx, id ->
                            recipe(id, "Thịt kho $id", rankKey = "0|00|01|00|00|00|0000|0000|0001|${"%011d".format(idx)}|$id")
                        },
                        nextCursor = null,
                        total = chunkStrict.size,
                        matchedScope = "title",
                        matchStage = "strict_title",
                    ),
                )
            } else {
                val chunkRelaxed = relaxedIds.filter { it in set }
                if (chunkRelaxed.isNotEmpty()) {
                    CachedData(
                        RecipePage(
                            items = chunkRelaxed.mapIndexed { idx, id ->
                                recipe(id, "Relaxed $id", rankKey = "0|00|02|00|01|00|0000|0000|0001|${"%011d".format(idx)}|$id")
                            },
                            nextCursor = null,
                            total = chunkRelaxed.size,
                            matchedScope = "title",
                            matchStage = "relaxed_title",
                        ),
                    )
                } else {
                    CachedData(RecipePage(emptyList(), null, 0, null, null))
                }
            }
        })

        val vm = NotebookViewModel(kitchen, repo)
        advanceUntilIdle()
        vm.onQueryChange("thit kho")
        advanceTimeBy(300)
        advanceUntilIdle()

        assertEquals("title", vm.uiState.value.matchedScope)
        assertEquals(strictIds.toSet(), vm.uiState.value.filteredRecipes.map { it.id }.toSet())
        assertEquals(12, vm.uiState.value.filteredRecipes.size)
        assertTrue(vm.uiState.value.filteredRecipes.none { it.id in relaxedIds })
    }

    @Test
    fun notebookRelaxedFirstChunkDiscardedWhenStrictInLastChunk() = runTest {
        val relaxedIds = listOf("thit-bo-kho", "canh-kho-qua")
        val fillerIds = (1..39).map { "filler-$it" }
        val strictId = "strict-last"
        val allIds = relaxedIds + fillerIds + strictId // 42 bookmarks (chunk 1 has relaxed, chunk 2 has strict)

        val kitchen = DefaultKitchenRepository(null)
        allIds.forEach { kitchen.toggleRecipeSaved(it) }

        val repo = ControllableRecipeRepo(onGetRecipes = { _, _, _, chunkIds, _, _, _, _ ->
            val set = chunkIds.orEmpty().toSet()
            when {
                strictId in set -> CachedData(
                    RecipePage(listOf(recipe(strictId, "Thịt kho", rankKey = "0|00|00|00|00|00|0000|0000|0000|00000000001|$strictId")), null, 1, "title", "strict_title"),
                )
                relaxedIds.any { it in set } -> CachedData(
                    RecipePage(relaxedIds.filter { it in set }.map { recipe(it, "Relaxed $it", rankKey = "0|00|02|00|01|00|0000|0000|0001|00000000001|$it") }, null, 2, "title", "relaxed_title"),
                )
                else -> CachedData(RecipePage(emptyList(), null, 0, null, null))
            }
        })

        val vm = NotebookViewModel(kitchen, repo)
        advanceUntilIdle()
        vm.onQueryChange("thit kho")
        advanceTimeBy(300)
        advanceUntilIdle()

        assertEquals(listOf(strictId), vm.uiState.value.filteredRecipes.map { it.id })
        assertEquals("title", vm.uiState.value.matchedScope)
    }

    @Test
    fun notebookStrictIngredientBeatsRelaxedTitleAcrossChunks() = runTest {
        val allIds = (1..41).map { "r-$it" }
        val kitchen = DefaultKitchenRepository(null)
        allIds.forEach { kitchen.toggleRecipeSaved(it) }

        val repo = ControllableRecipeRepo(onGetRecipes = { _, _, _, chunkIds, _, _, _, _ ->
            val set = chunkIds.orEmpty().toSet()
            when {
                "r-1" in set -> CachedData(
                    RecipePage(listOf(recipe("r-1", "Relaxed title", rankKey = "0|00|02|00|01|00|0000|0000|0001|00000000001|r-1")), null, 1, "title", "relaxed_title"),
                )
                "r-41" in set -> CachedData(
                    RecipePage(listOf(recipe("r-41", "Strict ing", rankKey = "1|00|00|00|00|00|0000|0000|0000|00000000001|r-41")), null, 1, "ingredient", "strict_ingredient"),
                )
                else -> CachedData(RecipePage(emptyList(), null, 0, null, null))
            }
        })

        val vm = NotebookViewModel(kitchen, repo)
        advanceUntilIdle()
        vm.onQueryChange("kho qua")
        advanceTimeBy(300)
        advanceUntilIdle()

        assertEquals("ingredient", vm.uiState.value.matchedScope)
        assertEquals(listOf("r-41"), vm.uiState.value.filteredRecipes.map { it.id })
    }

    @Test
    fun notebookEmptyBookmarksDuringSearchClearsLoadingAndResults() = runTest {
        val kitchen = DefaultKitchenRepository(null)
        kitchen.toggleRecipeSaved("r-1")
        val repo = ControllableRecipeRepo(onGetRecipes = { q, _, _, _, _, _, _, _ ->
            CachedData(RecipePage(listOf(recipe("r-1", q)), null, 1, "title", "strict_title"))
        })
        val vm = NotebookViewModel(kitchen, repo)
        advanceUntilIdle()
        vm.onQueryChange("thit kho")
        advanceTimeBy(300)
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.filteredRecipes.size)

        kitchen.toggleRecipeSaved("r-1") // Remove last bookmark
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isLoading)
        assertTrue(vm.uiState.value.filteredRecipes.isEmpty())
        assertTrue(vm.uiState.value.savedRecipes.isEmpty())
        assertNull(vm.uiState.value.matchedScope)
    }

    @Test
    fun offlineLocalSearchMatcherMatchesNewVietnameseSemantics() {
        fun detail(id: String, title: String, summary: String, ings: List<Pair<String, String>>) = RecipeDetail(
            id = id,
            title = title,
            summary = summary,
            category = "main",
            difficulty = "easy",
            spiceLevel = "none",
            totalMinutes = 30,
            defaultServings = 4,
            selectedServings = 4,
            ingredients = ings.mapIndexed { i, (name, role) ->
                com.example.comnhalacanh.domain.model.ScaledIngredient(
                    id = "$id-ing-$i",
                    ingredientId = "ing-$i",
                    displayName = name,
                    role = role,
                )
            },
        )

        val dataset = listOf(
            detail("thit-kho", "Thịt kho", "Bản truyền thống.", listOf("Thịt ba chỉ" to "main")),
            detail("thit-kho-trung", "Thịt kho trứng", "Đậm đà.", listOf("Thịt ba chỉ" to "main", "Nước dừa" to "main")),
            detail("ga-kho-me", "Gà kho me", "Chua ngọt đưa cơm.", listOf("Thịt gà" to "main", "Tỏi" to "required_seasoning")),
            detail("thit-bo-kho", "Thịt bò khô", "Cay mặn.", listOf("Thịt bò" to "main", "Tỏi" to "required_seasoning", "Ớt" to "required_seasoning")),
            detail("canh-kho-qua", "Canh khổ qua nhồi thịt", "Thanh mát.", listOf("Khổ qua" to "main", "Thịt băm" to "main")),
            detail("dau-hu-sot", "Đậu hũ sốt cà chua", "Giản đơn mà đưa cơm.", listOf("Đậu hũ chiên" to "main")),
            detail("ca-kho", "Cá kho", "Cá kho dân dã.", listOf("Cá rô" to "main")),
            detail("ca-tim-kho", "Cà tím kho", "Món chay.", listOf("Cà tím" to "main")),
        )

        // Strict "thit kho" excludes relaxed/unrelated dishes
        val tk = com.example.comnhalacanh.ui.discover.LocalRecipeSearchMatcher.search(dataset, "thit kho", RecipeSearchScope.Auto)
        assertEquals("title", tk.matchedScope)
        assertEquals("strict_title", tk.matchStage)
        assertEquals(listOf("thit-kho", "thit-kho-trung"), tk.items.map { it.id })

        // "ca kho" prioritizes cá before cà
        val ck = com.example.comnhalacanh.ui.discover.LocalRecipeSearchMatcher.search(dataset, "ca kho", RecipeSearchScope.Auto)
        assertEquals("ca-kho", ck.items.first().id)

        // "canh kho qua" matches as a strong contextual title phrase (strict_title)
        val ckq = com.example.comnhalacanh.ui.discover.LocalRecipeSearchMatcher.search(dataset, "canh kho qua", RecipeSearchScope.Auto)
        assertEquals("strict_title", ckq.matchStage)
        assertEquals(listOf("canh-kho-qua"), ckq.items.map { it.id })

        // "nuoc dua" falls back to single-ingredient match and excludes summary "đưa cơm"
        val nd = com.example.comnhalacanh.ui.discover.LocalRecipeSearchMatcher.search(dataset, "nuoc dua", RecipeSearchScope.Auto)
        assertEquals("strict_ingredient", nd.matchStage)
        assertEquals(listOf("thit-kho-trung"), nd.items.map { it.id })

        // "tỏi ớt" returns empty in auto (no multi-ingredient mixing) but matches in explicit ingredient scope
        assertTrue(com.example.comnhalacanh.ui.discover.LocalRecipeSearchMatcher.search(dataset, "tỏi ớt", RecipeSearchScope.Auto).items.isEmpty())
        assertEquals(listOf("thit-bo-kho"), com.example.comnhalacanh.ui.discover.LocalRecipeSearchMatcher.search(dataset, "tỏi ớt", RecipeSearchScope.Ingredient).items.map { it.id })

        // Punctuation-only returns empty
        assertTrue(com.example.comnhalacanh.ui.discover.LocalRecipeSearchMatcher.search(dataset, "!!! ---", RecipeSearchScope.Auto).items.isEmpty())
    }
}
