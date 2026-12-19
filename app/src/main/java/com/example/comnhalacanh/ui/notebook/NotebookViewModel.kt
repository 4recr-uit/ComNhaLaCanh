package com.example.comnhalacanh.ui.notebook

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.comnhalacanh.data.repository.KitchenRepository
import com.example.comnhalacanh.data.repository.RecipeRepository
import com.example.comnhalacanh.domain.model.AppError
import com.example.comnhalacanh.domain.model.AppException
import com.example.comnhalacanh.domain.model.RecipeSummary
import com.example.comnhalacanh.ui.home.normalizeSearch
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

            combine(savedIdsFlow, retrySignal) { ids, _ -> ids }
                .collectLatest { ids ->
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
                        val filtered = filterRecipes(loaded, queryFlow.value)
                        _uiState.update {
                            it.copy(
                                savedRecipes = loaded,
                                filteredRecipes = filtered,
                                missingIds = batch.data.missingIds,
                                isLoading = false,
                                isFromCache = batch.isFromCache,
                                error = null,
                            )
                        }
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (e: AppException) {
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
        queryFlow.value = query
        _uiState.update { state ->
            state.copy(
                query = query,
                filteredRecipes = filterRecipes(state.savedRecipes, query),
            )
        }
    }

    fun retry() {
        retrySignal.value += 1
    }

    private fun filterRecipes(recipes: List<RecipeSummary>, query: String): List<RecipeSummary> {
        val terms = normalizeSearch(query).split(Regex("\\s+")).filter(String::isNotBlank)
        if (terms.isEmpty()) return recipes
        return recipes.filter { recipe ->
            val searchable = normalizeSearch("${recipe.title} ${recipe.summary} ${recipe.tags.joinToString(" ")}")
            terms.all { it in searchable }
        }
    }
}
