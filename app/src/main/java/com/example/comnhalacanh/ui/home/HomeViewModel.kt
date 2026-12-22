package com.example.comnhalacanh.ui.home

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.comnhalacanh.data.repository.IngredientRepository
import com.example.comnhalacanh.domain.model.AppError
import com.example.comnhalacanh.domain.model.IngredientCatalogItem
import com.example.comnhalacanh.domain.model.RecipeRecommendationMatch
import com.example.comnhalacanh.domain.model.RecipeSummary
import com.example.comnhalacanh.ui.fridge.SuggestionUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class HomeUiState(
    val isLoading: Boolean = true,
    val matches: List<RecipeRecommendationMatch> = emptyList(),
    val generalSuggestions: List<RecipeSummary> = emptyList(),
    val filteredOutAll: Boolean = false,
    val statusMessage: String = "",
    val isFromCache: Boolean = false,
    val error: AppError? = null,
    val catalogById: Map<String, IngredientCatalogItem> = emptyMap(),
)

/** Derives the home cards from [suggestions] so only SuggestionViewModel requests recommendations. */
class HomeViewModel(
    suggestions: StateFlow<SuggestionUiState>,
    private val onRetry: () -> Unit,
    private val ingredientRepository: IngredientRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        HomeUiState(catalogById = ingredientRepository.catalogSnapshot.value),
    )
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            ingredientRepository.catalogSnapshot.collect { snapshot ->
                _uiState.update { it.copy(catalogById = snapshot) }
            }
        }

        viewModelScope.launch {
            suggestions.collect { suggestion ->
                _uiState.update { it.withSuggestion(suggestion) }
            }
        }
    }

    fun retry() {
        onRetry()
    }
}

private fun HomeUiState.withSuggestion(suggestion: SuggestionUiState): HomeUiState {
    val result = suggestion.result
    return when {
        // Keep the previous cards while the new request is in flight.
        suggestion.isLoading -> copy(isLoading = true, error = null)
        suggestion.error != null -> copy(
            isLoading = false,
            matches = emptyList(),
            generalSuggestions = emptyList(),
            isFromCache = false,
            error = suggestion.error,
        )
        result != null -> copy(
            isLoading = false,
            matches = result.allMatches.take(3),
            generalSuggestions = result.generalSuggestions.take(3),
            filteredOutAll = result.filteredOutAll,
            statusMessage = result.message,
            isFromCache = suggestion.isFromCache,
            error = null,
        )
        else -> this
    }
}
