package com.example.comnhalacanh.ui.notebook

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.comnhalacanh.data.repository.KitchenRepository
import com.example.comnhalacanh.data.repository.RecipeRepository
import com.example.comnhalacanh.domain.model.AppError
import com.example.comnhalacanh.domain.model.AppException
import com.example.comnhalacanh.domain.model.RecipeSummary
import com.example.comnhalacanh.domain.model.CachedData
import com.example.comnhalacanh.domain.model.AppErrorKind
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class NotebookUiState(
    val query: String = "",
    val savedRecipes: List<RecipeSummary> = emptyList(),
    val filteredRecipes: List<RecipeSummary> = emptyList(),
    val missingIds: List<String> = emptyList(),
    val isLoading: Boolean = false,
    val isFromCache: Boolean = false,
    val error: AppError? = null,
)

@OptIn(FlowPreview::class)
class NotebookViewModel(
    private val kitchenRepository: KitchenRepository,
    private val recipeRepository: RecipeRepository,
) : ViewModel() {

    private val queryFlow = MutableStateFlow("")
    private val retrySignal = MutableStateFlow(0)
    private val _uiState = MutableStateFlow(NotebookUiState())
    val uiState: StateFlow<NotebookUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val savedIdsFlow = kitchenRepository.kitchen
                .map { it.savedIds }
                .distinctUntilChanged()

            combine(savedIdsFlow, queryFlow.debounce { if (it.isBlank()) 0L else 300L }, retrySignal, recipeRepository.offlineRevision) { ids, query, _, _ -> ids to query }
                .collectLatest { (ids, query) ->
                    if (ids.isEmpty()) {
                        _uiState.update {
                            it.copy(
                                savedRecipes = emptyList(),
                                filteredRecipes = emptyList(),
                                missingIds = emptyList(),
                                isLoading = false,
                                isFromCache = false,
                                error = null,
                            )
                        }
                        return@collectLatest
                    }

                    _uiState.update { it.copy(isLoading = true, error = null) }
                    try {
                        val batch = recipeRepository.getRecipesByIds(ids)
                        val loaded = batch.data.recipes
                        val filtered = searchSavedRecipes(loaded, query)
                        if (query != queryFlow.value) return@collectLatest
                        _uiState.update {
                            it.copy(
                                savedRecipes = loaded,
                                filteredRecipes = filtered.data,
                                missingIds = batch.data.missingIds,
                                isLoading = false,
                                isFromCache = batch.isFromCache || filtered.isFromCache,
                                error = null,
                            )
                        }
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (e: AppException) {
                        if (query != queryFlow.value) return@collectLatest
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                error = e.error,
                            )
                        }
                    }
                }
        }
    }

    fun onQueryChange(query: String) {
        if (query == queryFlow.value) return
        // Update loading before emitting: Main.immediate can finish an empty query
        // synchronously, and its result must not be overwritten by a loading state.
        _uiState.update { state ->
            state.copy(
                query = query,
                filteredRecipes = emptyList(),
                isLoading = kitchenRepository.kitchen.value.savedIds.isNotEmpty(),
                error = null,
            )
        }
        queryFlow.value = query
    }

    fun retry() {
        retrySignal.value += 1
    }

    private suspend fun searchSavedRecipes(recipes: List<RecipeSummary>, query: String): CachedData<List<RecipeSummary>> {
        if (query.isBlank()) return CachedData(recipes)
        recipeRepository.searchSavedRecipesLocally(recipes.map { it.id }, query)?.let { return it }
        val matches = mutableSetOf<String>()
        var fromCache = false
        // The backend searches full ingredient names; summaries cannot do that locally.
        // Chunk IDs to the API limit and consume every page, preserving bookmark order.
        for (ids in recipes.map { it.id }.chunked(40)) {
            var cursor: String? = null
            val seen = mutableSetOf<String>()
            do {
                val page = recipeRepository.getRecipes(query = query.trim(), ids = ids, cursor = cursor, pageSize = 40)
                fromCache = fromCache || page.isFromCache
                matches += page.data.items.filter { it.id in ids }.map { it.id }
                cursor = page.data.nextCursor
                if (cursor != null && !seen.add(cursor)) {
                    throw AppException(AppError(AppErrorKind.MalformedResponse, userMessage = "Không thể tải đầy đủ kết quả. Hãy thử lại."))
                }
            } while (cursor != null)
        }
        return CachedData(recipes.filter { it.id in matches }, isFromCache = fromCache)
    }
}
