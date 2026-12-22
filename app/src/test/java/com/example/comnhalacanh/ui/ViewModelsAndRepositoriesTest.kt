package com.example.comnhalacanh.ui

import com.example.comnhalacanh.data.CanonicalIngredientIds
import com.example.comnhalacanh.data.GuestKitchen
import com.example.comnhalacanh.data.local.SeedFallbackCatalog
import com.example.comnhalacanh.data.repository.ChatRepository
import com.example.comnhalacanh.data.repository.IngredientRepository
import com.example.comnhalacanh.data.repository.KitchenRepository
import com.example.comnhalacanh.data.repository.RecipeRepository
import com.example.comnhalacanh.data.repository.RecommendationRepository
import com.example.comnhalacanh.domain.model.AppError
import com.example.comnhalacanh.domain.model.AppErrorKind
import com.example.comnhalacanh.domain.model.AppException
import com.example.comnhalacanh.domain.model.CachedData
import com.example.comnhalacanh.domain.model.ChatHistoryMessage
import com.example.comnhalacanh.domain.model.ChatReply
import com.example.comnhalacanh.domain.model.IngredientCatalogItem
import com.example.comnhalacanh.domain.model.MatchGroup
import com.example.comnhalacanh.domain.model.MissingIngredient
import com.example.comnhalacanh.domain.model.NutritionEstimate
import com.example.comnhalacanh.domain.model.NutritionStatus
import com.example.comnhalacanh.domain.model.RecipeBatchResult
import com.example.comnhalacanh.domain.model.RecipeDetail
import com.example.comnhalacanh.domain.model.RecipePage
import com.example.comnhalacanh.domain.model.RecipeRecommendationMatch
import com.example.comnhalacanh.domain.model.RecipeSearchScope
import com.example.comnhalacanh.domain.model.RecipeSummary
import com.example.comnhalacanh.domain.model.RecommendationResult
import com.example.comnhalacanh.ui.ai.ChatTurnStatus
import com.example.comnhalacanh.ui.ai.ChatViewModel
import com.example.comnhalacanh.ui.discover.DiscoverViewModel
import com.example.comnhalacanh.ui.discover.RecipeFilters
import com.example.comnhalacanh.ui.fridge.FridgeViewModel
import com.example.comnhalacanh.ui.fridge.IngredientSearchState
import com.example.comnhalacanh.ui.fridge.PantryItem
import com.example.comnhalacanh.ui.fridge.SuggestionViewModel
import com.example.comnhalacanh.ui.home.HomeViewModel
import com.example.comnhalacanh.ui.notebook.NotebookViewModel
import com.example.comnhalacanh.ui.profile.TastePreferences
import com.example.comnhalacanh.ui.recipe.RecipeDetailViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

private class FakeIngredientRepo(snapshot: Map<String, IngredientCatalogItem> = emptyMap()) : IngredientRepository {
    override val catalogSnapshot = MutableStateFlow(snapshot)
    override suspend fun searchIngredients(query: String, limit: Int): CachedData<List<IngredientCatalogItem>> =
        CachedData(emptyList())
}

private class FakeKitchenRepo(initial: GuestKitchen = GuestKitchen()) : KitchenRepository {
    private val _kitchen = MutableStateFlow(initial)
    override val kitchen: StateFlow<GuestKitchen> = _kitchen.asStateFlow()
    var migrateCalls = 0
        private set
    override fun updateItems(items: List<PantryItem>) { _kitchen.update { it.copy(items = items) } }
    override fun migrateToCanonicalIds() {
        migrateCalls++
        val current = _kitchen.value.items
        val migrated = CanonicalIngredientIds.migrate(current)
        if (migrated != current) _kitchen.update { it.copy(items = migrated) }
    }
    override fun upsertItem(item: PantryItem) {}
    override fun removeItem(ingredientId: String) {}
    override fun updateServings(servings: Int) { _kitchen.update { it.copy(servings = servings) } }
    override fun updateMaxMinutes(maxMinutes: Int) { _kitchen.update { it.copy(maxMinutes = maxMinutes) } }
    override fun updateTastes(tastes: TastePreferences) { _kitchen.update { it.copy(tastes = tastes) } }
    override fun setRecipeSaved(recipeId: String, saved: Boolean) {}
    override fun toggleRecipeSaved(recipeId: String) {
        _kitchen.update {
            it.copy(savedIds = if (recipeId in it.savedIds) it.savedIds - recipeId else it.savedIds + recipeId)
        }
    }
    override fun removeSavedRecipes(recipeIds: List<String>) {
        _kitchen.update { it.copy(savedIds = it.savedIds - recipeIds.toSet()) }
    }
    override fun restoreSavedRecipes(recipeIds: List<String>) {
        _kitchen.update { it.copy(savedIds = (it.savedIds + recipeIds).distinct()) }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class ViewModelsAndRepositoriesTest {
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun fridgeSearchDebouncesAndCancelsStaleQuery() = runTest(testDispatcher) {
        val queries = mutableListOf<String>()
        val repo = object : IngredientRepository {
            override val catalogSnapshot = MutableStateFlow<Map<String, IngredientCatalogItem>>(emptyMap())
            override suspend fun searchIngredients(query: String, limit: Int): CachedData<List<IngredientCatalogItem>> {
                queries += query
                if (query == "ca") delay(500)
                return CachedData(listOf(IngredientCatalogItem(id = "dau-hu-trang", name = "Đậu hũ trắng")))
            }
        }
        val vm = FridgeViewModel(repo, FakeKitchenRepo())
        advanceUntilIdle()
        queries.clear()

        vm.onSearchQueryChange("ca")
        advanceTimeBy(400)
        vm.onSearchQueryChange("dau phu")
        advanceUntilIdle()

        assertTrue("dau phu" in queries)
        val state = vm.uiState.value.searchState as IngredientSearchState.Results
        assertEquals("dau-hu-trang", state.items.single().id)
    }

    @Test
    fun discoverPaginationDeduplicatesAndResetsCursorOnFilterChange() = runTest(testDispatcher) {
        val repo = object : RecipeRepository {
            override val knownRecipes = MutableStateFlow<Map<String, RecipeSummary>>(emptyMap())
            override suspend fun getRecipes(
                query: String, category: String?, maxMinutes: Int?, ids: List<String>?,
                sort: String, cursor: String?, pageSize: Int, scope: String?,
            ): CachedData<RecipePage> {
                return when (cursor) {
                    null -> CachedData(
                        RecipePage(
                            items = listOf(RecipeSummary("r1", "Món 1"), RecipeSummary("r2", "Món 2")),
                            nextCursor = "page2",
                            total = 3,
                        ),
                    )
                    "page2" -> CachedData(
                        RecipePage(
                            // Duplicate r2 should be deduplicated
                            items = listOf(RecipeSummary("r2", "Món 2"), RecipeSummary("r3", "Món 3")),
                            nextCursor = null,
                            total = 3,
                        ),
                    )
                    else -> CachedData(RecipePage(emptyList(), null, 0))
                }
            }
            override suspend fun getRecipesByIds(ids: List<String>) = CachedData(RecipeBatchResult(emptyList()))
            override suspend fun getRecipeDetail(id: String, servings: Int?) = throw UnsupportedOperationException()
        }

        val kitchen = FakeKitchenRepo()
        val vm = DiscoverViewModel(repo, kitchen)
        advanceUntilIdle()
        assertEquals(listOf("r1", "r2"), vm.uiState.value.recipes.map { it.id })

        vm.loadNextPage()
        advanceUntilIdle()
        assertEquals(listOf("r1", "r2", "r3"), vm.uiState.value.recipes.map { it.id })
        assertNull(vm.uiState.value.nextCursor)

        // Enabling savedOnly with empty savedIds returns 0 without calling API.
        vm.onFiltersChange(RecipeFilters(savedOnly = true))
        advanceUntilIdle()
        assertTrue(vm.uiState.value.recipes.isEmpty())
    }

    @Test
    fun suggestionViewModelShows300gPorkMissing200gFor4Servings() = runTest(testDispatcher) {
        val kitchen = FakeKitchenRepo(
            GuestKitchen(items = listOf(PantryItem("thit-ba-chi", 300.0, "g")), servings = 4),
        )
        val recRepo = object : RecommendationRepository {
            override suspend fun getRecommendations(
                pantry: List<PantryItem>, servings: Int, maxMinutes: Int?, taste: TastePreferences, category: String?,
            ): CachedData<RecommendationResult> {
                return CachedData(
                    RecommendationResult(
                        servings = servings,
                        emptyPantry = false,
                        filteredOutAll = false,
                        message = "",
                        cookNow = emptyList(),
                        needCheck = emptyList(),
                        needMore = listOf(
                            RecipeRecommendationMatch(
                                recipe = RecipeSummary("thit-kho-trung", "Thịt kho trứng"),
                                group = MatchGroup.NeedMore,
                                servings = 4,
                                reason = "Thiếu 200 g thịt ba chỉ",
                                matchedMainCount = 0,
                                totalMainCount = 3,
                                missingItems = listOf(
                                    MissingIngredient("thit-ba-chi", "Thịt ba chỉ", 500.0, 300.0, 200.0, "g", "g", formatted = "200 g thịt ba chỉ"),
                                ),
                                unknownItems = emptyList(),
                                seasoningNotes = emptyList(),
                            ),
                        ),
                        generalSuggestions = emptyList(),
                    ),
                )
            }
        }
        val vm = SuggestionViewModel(kitchen, recRepo)
        advanceUntilIdle()
        val match = vm.uiState.value.result!!.needMore.single()
        assertEquals("thit-kho-trung", match.recipe.id)
        assertEquals(200.0, match.missingItems.single().missingQty!!, 0.001)
    }

    @Test
    fun detailViewModelCancelsIntermediateServingsAndUsesFinalServings() = runTest(testDispatcher) {
        val kitchen = FakeKitchenRepo()
        val recipeRepo = object : RecipeRepository {
            override val knownRecipes = MutableStateFlow<Map<String, RecipeSummary>>(emptyMap())
            override suspend fun getRecipes(query: String, category: String?, maxMinutes: Int?, ids: List<String>?, sort: String, cursor: String?, pageSize: Int, scope: String?) =
                CachedData(RecipePage(emptyList()))
            override suspend fun getRecipesByIds(ids: List<String>) = CachedData(RecipeBatchResult(emptyList()))
            override suspend fun getRecipeDetail(id: String, servings: Int?): CachedData<RecipeDetail> {
                val s = servings ?: 4
                return CachedData(
                    RecipeDetail(
                        id = id,
                        title = "Thịt kho trứng",
                        defaultServings = 4,
                        selectedServings = s,
                        nutrition = NutritionEstimate(NutritionStatus.Complete, s),
                    ),
                )
            }
        }
        val recRepo = object : RecommendationRepository {
            override suspend fun getRecommendations(pantry: List<PantryItem>, servings: Int, maxMinutes: Int?, taste: TastePreferences, category: String?) =
                CachedData(RecommendationResult(servings, true, false, "", emptyList(), emptyList(), emptyList(), emptyList()))
        }
        val vm = RecipeDetailViewModel("thit-kho-trung", 4, recipeRepo, recRepo, kitchen)
        advanceUntilIdle()
        assertEquals(4, vm.uiState.value.detail?.selectedServings)

        vm.selectServings(3)
        vm.selectServings(2)
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.detail?.selectedServings)
    }

    @Test
    fun chatViewModelHandles503RetryHistoryLimitAndLateResponseAfterReset() = runTest(testDispatcher) {
        val kitchen = FakeKitchenRepo()
        var failNext = true
        var sentHistorySize = -1
        var artificialDelay = 0L

        val chatRepo = object : ChatRepository {
            override suspend fun sendMessage(
                turnId: String, message: String, recipeId: String?, servings: Int?,
                pantry: List<PantryItem>, taste: TastePreferences, history: List<ChatHistoryMessage>,
            ): ChatReply {
                sentHistorySize = history.size
                if (artificialDelay > 0) delay(artificialDelay)
                if (failNext) {
                    throw AppException(
                        AppError(
                            kind = AppErrorKind.AiServiceUnavailable,
                            httpStatus = 503,
                            code = "SERVICE_UNAVAILABLE",
                            userMessage = "Bếp AI đang tạm nghỉ.",
                            retryable = true,
                        ),
                    )
                }
                return ChatReply(turnId = turnId, reply = "Trả lời: $message", recipes = emptyList())
            }
        }

        val vm = ChatViewModel(chatRepo, kitchen)
        // 1) Initial send fails with 503
        vm.send("Hôm nay nấu gì?")
        advanceUntilIdle()
        assertEquals(ChatTurnStatus.Unavailable, vm.uiState.value.turns.single().status)

        // 2) Retry succeeds; failed turn must NOT be in history
        failNext = false
        vm.retry(vm.uiState.value.turns.single().id)
        advanceUntilIdle()
        assertEquals(0, sentHistorySize)
        assertEquals(ChatTurnStatus.Complete, vm.uiState.value.turns.single().status)

        // 3) Build up 4 completed turns -> history capped at 6 items (3 turns * 2)
        repeat(4) { i ->
            vm.send("Câu hỏi $i")
            advanceUntilIdle()
        }
        assertEquals(6, sentHistorySize)

        // 4) Reset cancels in-flight / ignores late response
        artificialDelay = 1000L
        vm.send("Câu hỏi cũ")
        advanceTimeBy(100)
        vm.reset()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.turns.isEmpty())
    }

    @Test
    fun chatStreamingShowsPartialTextUntilCompleteReplacesIt() = runTest(testDispatcher) {
        val gate = CompletableDeferred<Unit>()
        val chatRepo = object : ChatRepository {
            override suspend fun sendMessage(
                turnId: String, message: String, recipeId: String?, servings: Int?,
                pantry: List<PantryItem>, taste: TastePreferences, history: List<ChatHistoryMessage>,
            ): ChatReply = error("Streaming path expected")

            override suspend fun streamMessage(
                turnId: String, message: String, recipeId: String?, servings: Int?,
                pantry: List<PantryItem>, taste: TastePreferences, history: List<ChatHistoryMessage>,
                onText: (String) -> Unit,
            ): ChatReply {
                onText("Hôm ")
                onText("Hôm nay")
                gate.await()
                return ChatReply(turnId = turnId, reply = "Hôm nay nấu canh chua.", recipes = emptyList())
            }
        }
        val vm = ChatViewModel(chatRepo, FakeKitchenRepo())

        vm.send("Hôm nay nấu gì?")
        advanceUntilIdle()
        val streaming = vm.uiState.value.turns.single()
        assertEquals(ChatTurnStatus.Pending, streaming.status)
        assertEquals("Hôm nay", streaming.replyText)

        gate.complete(Unit)
        advanceUntilIdle()
        val complete = vm.uiState.value.turns.single()
        assertEquals(ChatTurnStatus.Complete, complete.status)
        assertEquals("Hôm nay nấu canh chua.", complete.replyText)
    }

    @Test
    fun chatStreamingErrorClearsPartialTextAndRetryStartsEmpty() = runTest(testDispatcher) {
        var failNext = true
        val chatRepo = object : ChatRepository {
            override suspend fun sendMessage(
                turnId: String, message: String, recipeId: String?, servings: Int?,
                pantry: List<PantryItem>, taste: TastePreferences, history: List<ChatHistoryMessage>,
            ): ChatReply = error("Streaming path expected")

            override suspend fun streamMessage(
                turnId: String, message: String, recipeId: String?, servings: Int?,
                pantry: List<PantryItem>, taste: TastePreferences, history: List<ChatHistoryMessage>,
                onText: (String) -> Unit,
            ): ChatReply {
                onText("Bếp đang nấu")
                if (failNext) {
                    throw AppException(
                        AppError(
                            kind = AppErrorKind.AiServiceUnavailable,
                            httpStatus = 503,
                            code = "SERVICE_UNAVAILABLE",
                            userMessage = "Bếp AI đang tạm nghỉ.",
                            retryable = true,
                        ),
                    )
                }
                return ChatReply(turnId = turnId, reply = "Xong", recipes = emptyList())
            }
        }
        val vm = ChatViewModel(chatRepo, FakeKitchenRepo())

        vm.send("Hôm nay nấu gì?")
        advanceUntilIdle()
        val failed = vm.uiState.value.turns.single()
        assertEquals(ChatTurnStatus.Unavailable, failed.status)
        assertEquals("", failed.replyText)

        failNext = false
        vm.retry(failed.id)
        advanceUntilIdle()
        val retried = vm.uiState.value.turns.single()
        assertEquals(ChatTurnStatus.Complete, retried.status)
        assertEquals("Xong", retried.replyText)
    }

    @Test
    fun chatStreamingTextFromBeforeResetIsIgnored() = runTest(testDispatcher) {
        val callbacks = mutableListOf<(String) -> Unit>()
        val chatRepo = object : ChatRepository {
            override suspend fun sendMessage(
                turnId: String, message: String, recipeId: String?, servings: Int?,
                pantry: List<PantryItem>, taste: TastePreferences, history: List<ChatHistoryMessage>,
            ): ChatReply = error("Streaming path expected")

            override suspend fun streamMessage(
                turnId: String, message: String, recipeId: String?, servings: Int?,
                pantry: List<PantryItem>, taste: TastePreferences, history: List<ChatHistoryMessage>,
                onText: (String) -> Unit,
            ): ChatReply {
                callbacks += onText
                CompletableDeferred<Unit>().await() // never answers; only reset/cancel ends it
                error("unreachable")
            }
        }
        val vm = ChatViewModel(chatRepo, FakeKitchenRepo())

        vm.send("Câu hỏi cũ")
        advanceUntilIdle()
        vm.reset()
        advanceUntilIdle()
        vm.send("Câu hỏi mới")
        advanceUntilIdle()

        callbacks.first().invoke("late text from the old request")
        advanceUntilIdle()
        val turn = vm.uiState.value.turns.single()
        assertEquals(ChatTurnStatus.Pending, turn.status)
        assertEquals("", turn.replyText)
    }

    @Test
    fun notebookViewModelPreservesSavedIdsOnNetworkErrorAndReportsMissingIds() = runTest(testDispatcher) {
        val kitchen = FakeKitchenRepo(GuestKitchen(savedIds = listOf("thit-kho-trung", "mon-da-xoa")))
        var shouldFail = true
        val recipeRepo = object : RecipeRepository {
            override val knownRecipes = MutableStateFlow<Map<String, RecipeSummary>>(emptyMap())
            override suspend fun getRecipes(query: String, category: String?, maxMinutes: Int?, ids: List<String>?, sort: String, cursor: String?, pageSize: Int, scope: String?) =
                CachedData(RecipePage(emptyList()))
            override suspend fun getRecipesByIds(ids: List<String>): CachedData<RecipeBatchResult> {
                if (shouldFail) {
                    throw AppException(AppError(AppErrorKind.Offline, userMessage = "Offline", isOffline = true))
                }
                return CachedData(RecipeBatchResult(listOf(RecipeSummary("thit-kho-trung", "Thịt kho trứng")), listOf("mon-da-xoa")))
            }
            override suspend fun getRecipeDetail(id: String, servings: Int?) = throw UnsupportedOperationException()
        }

        val vm = NotebookViewModel(kitchen, recipeRepo)
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.error)
        assertEquals(listOf("thit-kho-trung", "mon-da-xoa"), kitchen.kitchen.value.savedIds)

        shouldFail = false
        vm.retry()
        advanceUntilIdle()
        assertNull(vm.uiState.value.error)
        assertEquals(listOf("thit-kho-trung"), vm.uiState.value.savedRecipes.map { it.id })
        assertEquals(listOf("mon-da-xoa"), vm.uiState.value.missingIds)
    }

    @Test
    fun notebookSearchUsesIngredientsWithinSavedIdsAndIgnoresOldQuery() = runTest(testDispatcher) {
        Dispatchers.setMain(kotlinx.coroutines.test.UnconfinedTestDispatcher(testScheduler))
        val kitchen = FakeKitchenRepo(GuestKitchen(savedIds = listOf("pork", "soup")))
        val pork = RecipeSummary("pork", "Thịt kho trứng")
        val soup = RecipeSummary("soup", "Canh rau ngót")
        var failSearch = false
        val requests = mutableListOf<Triple<String, List<String>?, String?>>()
        val repo = object : RecipeRepository {
            override val knownRecipes = MutableStateFlow(mapOf("pork" to pork, "soup" to soup))
            override suspend fun getRecipesByIds(ids: List<String>) = CachedData(RecipeBatchResult(listOf(pork, soup), emptyList()))
            override suspend fun getRecipeDetail(id: String, servings: Int?) = throw UnsupportedOperationException()
            override suspend fun getRecipes(query: String, category: String?, maxMinutes: Int?, ids: List<String>?, sort: String, cursor: String?, pageSize: Int, scope: String?): CachedData<RecipePage> {
                requests += Triple(query, ids, scope)
                if (failSearch) throw AppException(AppError(AppErrorKind.Offline, userMessage = "Offline", isOffline = true))
                if (query == "slow") delay(1000)
                return when (query) {
                    "nuoc dua" -> CachedData(RecipePage(listOf(pork, RecipeSummary("unsaved", "Unrelated")), total = 1, matchedScope = "ingredient"))
                    else -> CachedData(RecipePage(listOf(soup, RecipeSummary("unsaved", "Unrelated")), total = 1, matchedScope = "title"))
                }
            }
        }
        val vm = NotebookViewModel(kitchen, repo)
        advanceUntilIdle()
        vm.onQueryChange("nuoc dua")
        advanceUntilIdle()
        assertEquals(listOf("pork"), vm.uiState.value.filteredRecipes.map { it.id })
        assertEquals("ingredient", vm.uiState.value.matchedScope)
        assertEquals(listOf("pork", "soup"), requests.last().second)
        assertEquals("auto", requests.last().third)
        vm.onQueryChange("slow")
        advanceTimeBy(400)
        vm.onQueryChange("canh")
        advanceUntilIdle()
        assertEquals("canh", vm.uiState.value.query)
        assertEquals(listOf("soup"), vm.uiState.value.filteredRecipes.map { it.id })
        assertEquals("title", vm.uiState.value.matchedScope)
        failSearch = true
        vm.onQueryChange("offline")
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.error)
        assertTrue(vm.uiState.value.filteredRecipes.isEmpty())
        assertEquals(listOf("pork", "soup"), kitchen.kitchen.value.savedIds)
        vm.onQueryChange("")
        advanceUntilIdle()
        assertNull(vm.uiState.value.error)
        assertNull(vm.uiState.value.matchedScope)
        assertEquals(2, vm.uiState.value.filteredRecipes.size)
        assertFalse(vm.uiState.value.isLoading)
    }

    @Test
    fun discoverScopeChangeResetsCursorAndDraftPreviewUsesSameScope() = runTest(testDispatcher) {
        val seenCalls = mutableListOf<Triple<String, String?, String?>>()
        val repo = object : RecipeRepository {
            override val knownRecipes = MutableStateFlow<Map<String, RecipeSummary>>(emptyMap())
            override suspend fun getRecipes(
                query: String, category: String?, maxMinutes: Int?, ids: List<String>?,
                sort: String, cursor: String?, pageSize: Int, scope: String?,
            ): CachedData<RecipePage> {
                seenCalls += Triple(query, scope, cursor)
                return when (scope) {
                    "ingredient" -> CachedData(
                        RecipePage(
                            items = listOf(RecipeSummary("r1", "Gà kho me"), RecipeSummary("r2", "Rau muống xào tỏi")),
                            nextCursor = null,
                            total = 2,
                            matchedScope = "ingredient",
                        ),
                    )
                    else -> CachedData(
                        RecipePage(
                            items = listOf(RecipeSummary("r2", "Rau muống xào tỏi")),
                            nextCursor = "c2",
                            total = 1,
                            matchedScope = if (query.isNotBlank()) "title" else null,
                        ),
                    )
                }
            }
            override suspend fun getRecipesByIds(ids: List<String>) = CachedData(RecipeBatchResult(emptyList()))
            override suspend fun getRecipeDetail(id: String, servings: Int?) = throw UnsupportedOperationException()
        }
        val vm = DiscoverViewModel(repo, FakeKitchenRepo())
        advanceUntilIdle()
        vm.onQueryChange("tỏi")
        advanceUntilIdle()
        assertEquals("title", vm.uiState.value.matchedScope)
        assertEquals("c2", vm.uiState.value.nextCursor)

        vm.onScopeChange(RecipeSearchScope.Ingredient)
        vm.onDraftFilterChange(RecipeFilters(maxMinutes = 30))
        advanceUntilIdle()
        assertEquals("ingredient", vm.uiState.value.matchedScope)
        assertNull(vm.uiState.value.nextCursor)
        assertEquals(2, vm.uiState.value.draftPreviewCount)
        assertTrue(seenCalls.any { it.first == "tỏi" && it.second == "ingredient" && it.third == null })
    }

    @Test
    fun notebookSearchWithMoreThan40SavedIdsMergesByRankKeyAndDefersFallback() = runTest(testDispatcher) {
        val ids = (1..41).map { "r$it" }
        val allRecipes = ids.map { RecipeSummary(it, "Món $it") }
        val kitchen = FakeKitchenRepo(GuestKitchen(savedIds = ids))
        val requestedScopes = mutableListOf<String?>()
        val repo = object : RecipeRepository {
            override val knownRecipes = MutableStateFlow(allRecipes.associateBy { it.id })
            override suspend fun getRecipesByIds(ids: List<String>) = CachedData(RecipeBatchResult(allRecipes, emptyList()))
            override suspend fun getRecipeDetail(id: String, servings: Int?) = throw UnsupportedOperationException()
            override suspend fun getRecipes(
                query: String, category: String?, maxMinutes: Int?, ids: List<String>?,
                sort: String, cursor: String?, pageSize: Int, scope: String?,
            ): CachedData<RecipePage> {
                requestedScopes += scope
                val idSet = ids.orEmpty().toSet()
                val matches = mutableListOf<RecipeSummary>()
                // r1 is in chunk 1 with weaker rankKey; r41 is in chunk 2 with exact-title rankKey.
                if (scope == "auto") {
                    if ("r1" in idSet) {
                        matches += RecipeSummary("r1", "Thịt ba chỉ kho trứng", rankKey = "0|00|03|00|00|0002|0000|0003|02147483649|r1")
                    }
                    if ("r41" in idSet) {
                        matches += RecipeSummary("r41", "Thịt kho", rankKey = "0|00|00|00|00|0000|0000|0000|02147483678|r41")
                    }
                }
                return CachedData(RecipePage(matches, total = matches.size, matchedScope = if (matches.isNotEmpty()) "title" else null))
            }
        }
        val vm = NotebookViewModel(kitchen, repo)
        advanceUntilIdle()
        vm.onQueryChange("thịt kho")
        advanceUntilIdle()
        assertEquals(listOf("r41", "r1"), vm.uiState.value.filteredRecipes.map { it.id })
        assertEquals("title", vm.uiState.value.matchedScope)
        assertTrue(requestedScopes.all { it == "auto" })

        // Verify cross-chunk auto fallback: chunk 1 has ingredient match, chunk 2 HAS a title match.
        // Must return ONLY chunk 2's title match globally and never leak chunk 1's ingredient match!
        requestedScopes.clear()
        val crossChunkRepo = object : RecipeRepository {
            override val knownRecipes = MutableStateFlow(allRecipes.associateBy { it.id })
            override suspend fun getRecipesByIds(ids: List<String>) = CachedData(RecipeBatchResult(allRecipes, emptyList()))
            override suspend fun getRecipeDetail(id: String, servings: Int?) = throw UnsupportedOperationException()
            override suspend fun getRecipes(
                query: String, category: String?, maxMinutes: Int?, ids: List<String>?,
                sort: String, cursor: String?, pageSize: Int, scope: String?,
            ): CachedData<RecipePage> {
                requestedScopes += scope
                val idSet = ids.orEmpty().toSet()
                val (matches, matched) = if (scope == "auto" && "r41" in idSet) {
                    listOf(RecipeSummary("r41", "Thịt kho", rankKey = "0|00|00|00|00|0000|0000|0000|02147483678|r41")) to "title"
                } else if (scope == "auto" && "r1" in idSet) {
                    listOf(RecipeSummary("r1", "Canh khác", rankKey = "1|00|00|00|00|0000|0000|0000|02147483649|r1")) to "ingredient"
                } else {
                    emptyList<RecipeSummary>() to null
                }
                return CachedData(RecipePage(matches, total = matches.size, matchedScope = matched))
            }
        }
        val vm2 = NotebookViewModel(kitchen, crossChunkRepo)
        advanceUntilIdle()
        vm2.onQueryChange("thịt kho")
        advanceUntilIdle()
        assertEquals(listOf("r41"), vm2.uiState.value.filteredRecipes.map { it.id })
        assertEquals("title", vm2.uiState.value.matchedScope)
        assertTrue(requestedScopes.none { it == "ingredient" })
    }

    @Test
    fun fridgeCanonicalCatalogMigratesPantryAndResolvesChipsAndBasics() = runTest(testDispatcher) {
        val canonical = mapOf(
            "ing-a072a0284dae" to IngredientCatalogItem("ing-a072a0284dae", "Thịt ba chỉ", defaultUnit = "g"),
            "ing-2c79bf90c1dd" to IngredientCatalogItem("ing-2c79bf90c1dd", "Nước mắm", stateLabel = "Đóng chai"),
        )
        val kitchen = FakeKitchenRepo(GuestKitchen(items = listOf(PantryItem("thit-ba-chi", 300.0, "g"))))
        val vm = FridgeViewModel(FakeIngredientRepo(canonical), kitchen)
        advanceUntilIdle()

        assertEquals(listOf("ing-a072a0284dae"), kitchen.kitchen.value.items.map { it.ingredientId })
        assertEquals(300.0, kitchen.kitchen.value.items.single().quantity!!, 0.001)
        val state = vm.uiState.value
        assertEquals(
            listOf("ing-a072a0284dae", "ing-7018987212d6", "ing-eb577d4dc426", "ing-f0bbffdd1d47", "ing-93a87710f168", "ing-2b941607b627"),
            state.quickAddIngredients.map { it.id },
        )
        assertEquals(
            listOf("ing-2c79bf90c1dd", "ing-8ecf82a44066", "ing-01ec403e2ea2", "ing-01e5e9881960", "ing-e9a0dc8f9017", "ing-617715c8e254", "ing-c9a0be549bd6", "ing-2b941607b627"),
            state.basicSeasonings.map { it.id },
        )
        assertTrue(state.catalogById.keys.containsAll(state.quickAddIngredients.map { it.id } + state.basicSeasonings.map { it.id }))
        assertEquals("Nước mắm", state.catalogById["ing-2c79bf90c1dd"]!!.name)
    }

    @Test
    fun fridgeSlugOnlyCatalogLeavesPantryAndChipsUnchanged() = runTest(testDispatcher) {
        val kitchen = FakeKitchenRepo(GuestKitchen(items = listOf(PantryItem("thit-ba-chi", 300.0, "g"))))
        val vm = FridgeViewModel(FakeIngredientRepo(SeedFallbackCatalog.byId), kitchen)
        advanceUntilIdle()

        assertEquals(0, kitchen.migrateCalls)
        assertEquals(listOf("thit-ba-chi"), kitchen.kitchen.value.items.map { it.ingredientId })
        assertEquals(SeedFallbackCatalog.quickAddIds, vm.uiState.value.quickAddIngredients.map { it.id })
        assertEquals(SeedFallbackCatalog.basicSeasoningIds, vm.uiState.value.basicSeasonings.map { it.id })
    }

    @Test
    fun fridgeUnmergeableSlugStaysSeparateAndMigrationTerminates() = runTest(testDispatcher) {
        val canonical = mapOf(
            "ing-a072a0284dae" to IngredientCatalogItem("ing-a072a0284dae", "Thịt ba chỉ", defaultUnit = "g"),
        )
        val kitchen = FakeKitchenRepo(
            GuestKitchen(
                items = listOf(
                    PantryItem("thit-ba-chi", 300.0, "g"),
                    PantryItem("ing-a072a0284dae", 2.0, "kg"),
                ),
            ),
        )
        FridgeViewModel(FakeIngredientRepo(canonical), kitchen)
        advanceUntilIdle()

        assertEquals(listOf("thit-ba-chi", "ing-a072a0284dae"), kitchen.kitchen.value.items.map { it.ingredientId })
        assertTrue(kitchen.migrateCalls <= 2)
    }

    @Test
    fun homeAndSuggestionShareOneRecommendationRequestAndHomeKeepsMatchesWhileLoading() = runTest(testDispatcher) {
        val kitchen = FakeKitchenRepo(GuestKitchen(items = listOf(PantryItem("thit-ba-chi", 300.0, "g")), servings = 4))
        val calls = mutableListOf<Int>()
        var delayMs = 0L
        var failNext = false
        val recRepo = object : RecommendationRepository {
            override suspend fun getRecommendations(
                pantry: List<PantryItem>, servings: Int, maxMinutes: Int?, taste: TastePreferences, category: String?,
            ): CachedData<RecommendationResult> {
                calls += servings
                if (delayMs > 0) delay(delayMs)
                if (failNext) throw AppException(AppError(AppErrorKind.Offline, userMessage = "Offline", isOffline = true))
                val match = RecipeRecommendationMatch(
                    recipe = RecipeSummary("thit-kho-trung", "Thịt kho trứng"),
                    group = MatchGroup.NeedMore,
                    servings = servings,
                    reason = "",
                    matchedMainCount = 1,
                    totalMainCount = 3,
                    missingItems = emptyList(),
                    unknownItems = emptyList(),
                    seasoningNotes = emptyList(),
                )
                return CachedData(
                    RecommendationResult(servings, false, false, "", emptyList(), emptyList(), listOf(match), emptyList()),
                )
            }
        }
        val suggestion = SuggestionViewModel(kitchen, recRepo)
        val home = HomeViewModel(suggestion.uiState, suggestion::retry, FakeIngredientRepo())
        advanceUntilIdle()
        assertEquals(listOf(4), calls)
        assertEquals(listOf("thit-kho-trung"), home.uiState.value.matches.map { it.recipe.id })

        delayMs = 1000L
        kitchen.updateServings(3)
        advanceTimeBy(100)
        assertEquals(listOf(4, 3), calls)
        assertTrue(home.uiState.value.isLoading)
        assertEquals(listOf("thit-kho-trung"), home.uiState.value.matches.map { it.recipe.id })
        advanceUntilIdle()
        assertFalse(home.uiState.value.isLoading)

        failNext = true
        kitchen.updateServings(2)
        advanceUntilIdle()
        assertEquals(listOf(4, 3, 2), calls)
        assertTrue(home.uiState.value.matches.isEmpty())
        assertNotNull(home.uiState.value.error)
    }
}
