package com.example.comnhalacanh.ui.home

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.comnhalacanh.data.repository.IngredientRepository
import com.example.comnhalacanh.data.repository.KitchenRepository
import com.example.comnhalacanh.data.repository.RecommendationRepository
import com.example.comnhalacanh.domain.model.AppError
import com.example.comnhalacanh.domain.model.AppException
import com.example.comnhalacanh.domain.model.IngredientCatalogItem
import com.example.comnhalacanh.domain.model.RecipeRecommendationMatch
import com.example.comnhalacanh.domain.model.RecipeSummary
import com.example.comnhalacanh.domain.model.RecommendationResult
import com.example.comnhalacanh.ui.fridge.PantryItem
import com.example.comnhalacanh.ui.profile.TastePreferences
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

private data class HomeInput(
    val items: List<PantryItem>,
    val servings: Int,
    val maxMinutes: Int,
    val tastes: TastePreferences,
)

class HomeViewModel(
    private val kitchenRepository: KitchenRepository,
    private val recommendationRepository: RecommendationRepository,
    private val ingredientRepository: IngredientRepository,
) : ViewModel() {

    private val retrySignal = MutableStateFlow(0)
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
            val inputFlow = kitchenRepository.kitchen
                .map { k -> HomeInput(k.items, k.servings, k.maxMinutes, k.tastes) }
                .distinctUntilChanged()

            combine(inputFlow, retrySignal) { input, _ -> input }
                .collectLatest { input ->
                    _uiState.update { it.copy(isLoading = true, error = null) }
                    try {
                        val response = recommendationRepository.getRecommendations(
                            pantry = input.items,
                            servings = input.servings,
                            maxMinutes = input.maxMinutes.takeIf { it > 0 },
                            taste = input.tastes,
                        )
                        val result: RecommendationResult = response.data
                        _uiState.update { state ->
                            state.copy(
                                isLoading = false,
                                matches = result.allMatches.take(3),
                                generalSuggestions = result.generalSuggestions.take(3),
                                filteredOutAll = result.filteredOutAll,
                                statusMessage = result.message,
                                isFromCache = response.isFromCache,
                                error = null,
                            )
                        }
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (e: AppException) {
                        _uiState.update { state ->
                            state.copy(
                                isLoading = false,
                                matches = emptyList(),
                                generalSuggestions = emptyList(),
                                isFromCache = false,
                                error = e.error,
                            )
                        }
                    }
                }
        }
    }

    fun retry() {
        retrySignal.value += 1
    }
}
