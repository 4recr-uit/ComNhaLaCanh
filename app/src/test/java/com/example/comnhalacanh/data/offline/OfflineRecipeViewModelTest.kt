package com.example.comnhalacanh.data.offline

import com.example.comnhalacanh.data.repository.*
import com.example.comnhalacanh.domain.model.*
import com.example.comnhalacanh.ui.fridge.PantryItem
import com.example.comnhalacanh.ui.profile.TastePreferences
import com.example.comnhalacanh.ui.recipe.RecipeDetailViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OfflineRecipeViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    @Before fun before() { Dispatchers.setMain(dispatcher) }
    @After fun after() { Dispatchers.resetMain() }
    private val recommendations = object : RecommendationRepository {
        override suspend fun getRecommendations(pantry: List<PantryItem>, servings: Int, maxMinutes: Int?, taste: TastePreferences, category: String?): CachedData<RecommendationResult> =
            throw AppException(AppError(AppErrorKind.Offline, userMessage = "Offline", isOffline = true))
    }
    private fun repository(load: suspend (Int?) -> CachedData<RecipeDetail>) = object : RecipeRepository {
        override val knownRecipes = MutableStateFlow(emptyMap<String, RecipeSummary>())
        override suspend fun getRecipeDetail(id: String, servings: Int?) = load(servings)
        override suspend fun getRecipes(query: String, category: String?, maxMinutes: Int?, ids: List<String>?, sort: String, cursor: String?, pageSize: Int, scope: String?) = error("Not used")
        override suspend fun getRecipesByIds(ids: List<String>) = error("Not used")
    }

    @Test fun cachedRecipeStillShowsOnlinePantryMatchWithoutBlockingItsContent() = runTest(dispatcher) {
        val base = offlineRecipe()
        val kitchen = DefaultKitchenRepository(null).apply { upsertItem(PantryItem("thit-ba-chi", 100.0, "g")) }
        val match = RecipeRecommendationMatch(base.toSummary(), MatchGroup.NeedMore, base.selectedServings,
            "Cần bổ sung", 1, 1, emptyList(), emptyList(), emptyList())
        val onlineRecommendations = object : RecommendationRepository {
            override suspend fun getRecommendations(pantry: List<PantryItem>, servings: Int, maxMinutes: Int?, taste: TastePreferences, category: String?) =
                CachedData(RecommendationResult(servings, false, false, "", emptyList(), emptyList(), listOf(match), emptyList()))
        }
        val vm = RecipeDetailViewModel(base.id, base.selectedServings, repository { CachedData(base, true) }, onlineRecommendations, kitchen)
        advanceUntilIdle()
        assertEquals(base, vm.uiState.value.detail)
        assertEquals(match, vm.uiState.value.pantryMatch)
        assertFalse(vm.uiState.value.isLoading)
    }

    @Test fun defaultServingResponseDoesNotTriggerDuplicateRequest() = runTest(dispatcher) {
        var calls = 0
        val base = offlineRecipe()
        val vm = RecipeDetailViewModel(base.id, null, repository { calls++; CachedData(base, true) }, recommendations, DefaultKitchenRepository(null))
        advanceUntilIdle()
        assertEquals(1, calls)
        assertEquals(base.selectedServings, vm.uiState.value.selectedServings)
        assertFalse(vm.uiState.value.isLoading)
        assertFalse(vm.uiState.value.isRefreshingServings)
    }

    @Test fun wrongServingResponseStopsLoadingAndDoesNotReplaceExistingDetail() = runTest(dispatcher) {
        val base = offlineRecipe().forOfflineServings(2).data
        val vm = RecipeDetailViewModel(base.id, 2, repository { CachedData(base, true) }, recommendations, DefaultKitchenRepository(null))
        advanceUntilIdle()
        vm.selectServings(4)
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.detail?.selectedServings)
        assertEquals(2, vm.uiState.value.selectedServings)
        assertNotNull(vm.uiState.value.error)
        assertFalse(vm.uiState.value.isLoading)
        assertFalse(vm.uiState.value.isRefreshingServings)
    }

    @Test fun rapidOfflineChangesFinishWithMatchingQuantitiesAndNutrition() = runTest(dispatcher) {
        val base = offlineRecipe()
        val kitchen = DefaultKitchenRepository(null)
        kitchen.upsertItem(PantryItem("thit-ba-chi", 100.0, "g"))
        val vm = RecipeDetailViewModel(base.id, 2, repository { base.forOfflineServings(it ?: base.defaultServings) }, recommendations, kitchen)
        advanceUntilIdle()
        vm.selectServings(3); vm.selectServings(4); vm.selectServings(7)
        advanceUntilIdle()
        assertEquals(base.forOfflineServings(7).data, vm.uiState.value.detail)
        assertEquals(7, vm.uiState.value.selectedServings)
        assertEquals(7, vm.uiState.value.detail?.nutrition?.servings)
        assertNull(vm.uiState.value.error)
        assertFalse(vm.uiState.value.isRefreshingServings)
    }
}
