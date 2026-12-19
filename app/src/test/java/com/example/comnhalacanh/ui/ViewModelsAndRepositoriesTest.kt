package com.example.comnhalacanh.ui

import com.example.comnhalacanh.data.GuestKitchen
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
import com.example.comnhalacanh.ui.notebook.NotebookViewModel
import com.example.comnhalacanh.ui.profile.TastePreferences
import com.example.comnhalacanh.ui.recipe.RecipeDetailViewModel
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

private class FakeKitchenRepo(initial: GuestKitchen = GuestKitchen()) : KitchenRepository {
    private val _kitchen = MutableStateFlow(initial)
    override val kitchen: StateFlow<GuestKitchen> = _kitchen.asStateFlow()
    override fun updateItems(items: List<PantryItem>) { _kitchen.update { it.copy(items = items) } }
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
        val vm = FridgeViewModel(repo)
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
                sort: String, cursor: String?, pageSize: Int,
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
            override suspend fun getRecipes(query: String, category: String?, maxMinutes: Int?, ids: List<String>?, sort: String, cursor: String?, pageSize: Int) =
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
    fun notebookViewModelPreservesSavedIdsOnNetworkErrorAndReportsMissingIds() = runTest(testDispatcher) {
        val kitchen = FakeKitchenRepo(GuestKitchen(savedIds = listOf("thit-kho-trung", "mon-da-xoa")))
        var shouldFail = true
        val recipeRepo = object : RecipeRepository {
            override val knownRecipes = MutableStateFlow<Map<String, RecipeSummary>>(emptyMap())
            override suspend fun getRecipes(query: String, category: String?, maxMinutes: Int?, ids: List<String>?, sort: String, cursor: String?, pageSize: Int) =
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
        val requests = mutableListOf<Pair<String, List<String>?>>()
        val repo = object : RecipeRepository {
            override val knownRecipes = MutableStateFlow(mapOf("pork" to pork, "soup" to soup))
            override suspend fun getRecipesByIds(ids: List<String>) = CachedData(RecipeBatchResult(listOf(pork, soup), emptyList()))
            override suspend fun getRecipeDetail(id: String, servings: Int?) = throw UnsupportedOperationException()
            override suspend fun getRecipes(query: String, category: String?, maxMinutes: Int?, ids: List<String>?, sort: String, cursor: String?, pageSize: Int): CachedData<RecipePage> {
                requests += query to ids
                if (failSearch) throw AppException(AppError(AppErrorKind.Offline, userMessage = "Offline", isOffline = true))
                if (query == "slow") delay(1000)
                val result = if (query == "nuoc dua") pork else soup
                return CachedData(RecipePage(listOf(result, RecipeSummary("unsaved", "Unrelated"))))
            }
        }
        val vm = NotebookViewModel(kitchen, repo)
        advanceUntilIdle()
        vm.onQueryChange("nuoc dua")
        advanceUntilIdle()
        assertEquals(listOf("pork"), vm.uiState.value.filteredRecipes.map { it.id })
        assertEquals(listOf("pork", "soup"), requests.last().second)
        vm.onQueryChange("slow")
        advanceTimeBy(400)
        vm.onQueryChange("canh")
        advanceUntilIdle()
        assertEquals("canh", vm.uiState.value.query)
        assertEquals(listOf("soup"), vm.uiState.value.filteredRecipes.map { it.id })
        failSearch = true
        vm.onQueryChange("offline")
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.error)
        assertTrue(vm.uiState.value.filteredRecipes.isEmpty())
        assertEquals(listOf("pork", "soup"), kitchen.kitchen.value.savedIds)
        vm.onQueryChange("")
        advanceUntilIdle()
        assertNull(vm.uiState.value.error)
        assertEquals(2, vm.uiState.value.filteredRecipes.size)
        assertFalse(vm.uiState.value.isLoading)
    }
}
