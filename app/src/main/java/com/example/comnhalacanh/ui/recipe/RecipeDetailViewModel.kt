package com.example.comnhalacanh.ui.recipe

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.comnhalacanh.data.repository.KitchenRepository
import com.example.comnhalacanh.data.repository.RecipeRepository
import com.example.comnhalacanh.data.repository.RecommendationRepository
import com.example.comnhalacanh.domain.model.AppError
import com.example.comnhalacanh.domain.model.AppException
import com.example.comnhalacanh.domain.model.AppErrorKind
import com.example.comnhalacanh.domain.model.RecipeDetail
import com.example.comnhalacanh.domain.model.RecipeRecommendationMatch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class RecipeDetailUiState(
    val recipeId: String,
    val selectedServings: Int? = null,
    val detail: RecipeDetail? = null,
    val pantryMatch: RecipeRecommendationMatch? = null,
    val isLoading: Boolean = true,
    val isRefreshingServings: Boolean = false,
    val isFromCache: Boolean = false,
    val error: AppError? = null,
    val offlineWarning: String? = null,
)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class RecipeDetailViewModel(
    private val recipeId: String,
    initialServings: Int?,
    private val recipeRepository: RecipeRepository,
    private val recommendationRepository: RecommendationRepository,
    private val kitchenRepository: KitchenRepository,
) : ViewModel() {

    private val servingsFlow = MutableStateFlow(initialServings?.coerceIn(1, 50))
    private val retrySignal = MutableStateFlow(0)

    private val _uiState = MutableStateFlow(
        RecipeDetailUiState(
            recipeId = recipeId,
            selectedServings = initialServings?.coerceIn(1, 50),
        ),
    )
    val uiState: StateFlow<RecipeDetailUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val debouncedServings = servingsFlow
                .debounce { target ->
                    if (_uiState.value.detail == null || target == null) 0L else 250L
                }
                .distinctUntilChanged()

            combine(debouncedServings, retrySignal) { s, _ -> s }
                .collectLatest { requestedServings ->
                    val hasExistingDetail = _uiState.value.detail != null
                    _uiState.update {
                        it.copy(
                            isLoading = !hasExistingDetail,
                            isRefreshingServings = hasExistingDetail,
                            error = null,
                        )
                    }
                    try {
                        val response = recipeRepository.getRecipeDetail(recipeId, requestedServings)
                        val detail = response.data
                        if (requestedServings != servingsFlow.value) return@collectLatest
                        if (requestedServings != null && detail.selectedServings != requestedServings) {
                            throw AppException(AppError(AppErrorKind.MalformedResponse, userMessage = "Định lượng chưa đúng khẩu phần. Hãy thử lại."))
                        }
                        _uiState.update {
                            it.copy(
                                selectedServings = detail.selectedServings,
                                detail = detail,
                                pantryMatch = null,
                                isLoading = false,
                                isRefreshingServings = false,
                                isFromCache = response.isFromCache,
                                offlineWarning = response.warningMessage,
                                error = null,
                            )
                        }
                        // The cached recipe is already visible. Preserve online pantry
                        // matching in the background; network failure never blocks reading.
                        refreshPantryMatch(detail.selectedServings)
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (e: AppException) {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isRefreshingServings = false,
                                error = e.error,
                                selectedServings = it.detail?.selectedServings ?: requestedServings,
                            )
                        }
                    }
                }
        }
    }

    fun selectServings(servings: Int) {
        val coerced = servings.coerceIn(1, 50)
        if (servingsFlow.value == coerced || (servingsFlow.value == null && _uiState.value.detail?.selectedServings == coerced)) return
        _uiState.update { it.copy(selectedServings = coerced, pantryMatch = null) }
        servingsFlow.value = coerced
    }

    fun retry() {
        retrySignal.value += 1
    }

    private suspend fun refreshPantryMatch(servings: Int) {
        val kitchen = kitchenRepository.kitchen.value
        if (kitchen.items.isEmpty()) {
            _uiState.update { it.copy(pantryMatch = null) }
            return
        }
        try {
            val recResult = recommendationRepository.getRecommendations(
                pantry = kitchen.items,
                servings = servings,
                maxMinutes = null,
                taste = kitchen.tastes,
            ).data
            if (_uiState.value.selectedServings != servings) return
            val match = recResult.allMatches.firstOrNull { it.recipe.id == recipeId }
            _uiState.update { it.copy(pantryMatch = match) }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            // Do not fabricate pantry match if recommendation call fails.
            _uiState.update { it.copy(pantryMatch = null) }
        }
    }
}
