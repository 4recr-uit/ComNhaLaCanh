package com.example.comnhalacanh.ui.fridge

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.comnhalacanh.data.GuestKitchen
import com.example.comnhalacanh.data.repository.KitchenRepository
import com.example.comnhalacanh.data.repository.RecommendationRepository
import com.example.comnhalacanh.domain.model.AppError
import com.example.comnhalacanh.domain.model.AppException
import com.example.comnhalacanh.domain.model.RecommendationResult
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
data class SuggestionUiState(
    val isLoading: Boolean = true,
    val result: RecommendationResult? = null,
    val isFromCache: Boolean = false,
    val error: AppError? = null,
)

private data class RecommendationInput(
    val items: List<PantryItem>,
    val servings: Int,
    val maxMinutes: Int,
    val tastes: com.example.comnhalacanh.ui.profile.TastePreferences,
)

class SuggestionViewModel(
    private val kitchenRepository: KitchenRepository,
    private val recommendationRepository: RecommendationRepository,
) : ViewModel() {

    private val retrySignal = MutableStateFlow(0)
    private val _uiState = MutableStateFlow(SuggestionUiState())
    val uiState: StateFlow<SuggestionUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val inputFlow = kitchenRepository.kitchen
                .map { k: GuestKitchen ->
                    RecommendationInput(
                        items = k.items,
                        servings = k.servings,
                        maxMinutes = k.maxMinutes,
                        tastes = k.tastes,
                    )
                }
                .distinctUntilChanged()

            combine(inputFlow, retrySignal) { input, _ -> input }
                .collectLatest { input ->
                    // Clear stale results immediately when inputs change so outdated matches never show.
                    _uiState.update { it.copy(isLoading = true, result = null, error = null) }
                    try {
                        val response = recommendationRepository.getRecommendations(
                            pantry = input.items,
                            servings = input.servings,
                            maxMinutes = input.maxMinutes.takeIf { it > 0 },
                            taste = input.tastes,
                        )
                        _uiState.update {
                            SuggestionUiState(
                                isLoading = false,
                                result = response.data,
                                isFromCache = response.isFromCache,
                                error = null,
                            )
                        }
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (e: AppException) {
                        _uiState.update {
                            SuggestionUiState(
                                isLoading = false,
                                result = null,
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
