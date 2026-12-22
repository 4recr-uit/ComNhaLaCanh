package com.example.comnhalacanh.ui.fridge

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.comnhalacanh.data.CanonicalIngredientIds
import com.example.comnhalacanh.data.local.SeedFallbackCatalog
import com.example.comnhalacanh.data.repository.IngredientRepository
import com.example.comnhalacanh.data.repository.KitchenRepository
import com.example.comnhalacanh.domain.model.AppError
import com.example.comnhalacanh.domain.model.AppException
import com.example.comnhalacanh.domain.model.IngredientCatalogItem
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
sealed interface IngredientSearchState {
    data object Idle : IngredientSearchState
    data object Searching : IngredientSearchState
    data class Results(val items: List<IngredientCatalogItem>, val isFromCache: Boolean = false) : IngredientSearchState
    data object Empty : IngredientSearchState
    data class Error(val error: AppError) : IngredientSearchState
}

@Immutable
data class FridgeUiState(
    val searchQuery: String = "",
    val searchState: IngredientSearchState = IngredientSearchState.Idle,
    val quickAddIngredients: List<IngredientCatalogItem> = SeedFallbackCatalog.quickAddIds.mapNotNull(SeedFallbackCatalog.byId::get),
    val basicSeasonings: List<IngredientCatalogItem> = SeedFallbackCatalog.basicSeasoningIds.mapNotNull(SeedFallbackCatalog.byId::get),
    val catalogById: Map<String, IngredientCatalogItem> = SeedFallbackCatalog.byId,
)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class FridgeViewModel(
    private val ingredientRepository: IngredientRepository,
    private val kitchenRepository: KitchenRepository,
) : ViewModel() {

    private val queryFlow = MutableStateFlow("")
    private val retrySignal = MutableStateFlow(0)

    private val _uiState = MutableStateFlow(catalogState(FridgeUiState(), ingredientRepository.catalogSnapshot.value))
    val uiState: StateFlow<FridgeUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(ingredientRepository.catalogSnapshot, kitchenRepository.kitchen) { snapshot, kitchen ->
                snapshot to kitchen.items
            }.collect { (snapshot, items) ->
                _uiState.update { catalogState(it, snapshot) }
                // Stored slug IDs are rewritten once the catalog serves canonical IDs. Left-over slugs
                // that could not merge make the repository write nothing, so this cannot loop.
                val hasSlug = items.any { CanonicalIngredientIds.canonicalOf(it.ingredientId) != it.ingredientId }
                if (hasSlug && CanonicalIngredientIds.isUsedBy(snapshot.keys)) {
                    kitchenRepository.migrateToCanonicalIds()
                }
            }
        }

        // Warm up ingredient catalog from backend on first open (non-fatal if offline).
        viewModelScope.launch {
            try {
                ingredientRepository.searchIngredients("", limit = 50)
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                // Keep bootstrap/cached snapshot silently when initial warm-up fails.
            }
        }

        viewModelScope.launch {
            val debouncedQuery = queryFlow
                .debounce { if (it.isBlank()) 0L else 350L }
                .distinctUntilChanged()

            combine(debouncedQuery, retrySignal) { q, _ -> q }
                .collectLatest { q ->
                    val trimmed = q.trim()
                    if (trimmed.isEmpty()) {
                        _uiState.update { it.copy(searchState = IngredientSearchState.Idle) }
                        return@collectLatest
                    }
                    _uiState.update { it.copy(searchState = IngredientSearchState.Searching) }
                    try {
                        val result = ingredientRepository.searchIngredients(trimmed, limit = 20)
                        val nextSearchState = if (result.data.isEmpty()) {
                            IngredientSearchState.Empty
                        } else {
                            IngredientSearchState.Results(result.data, result.isFromCache)
                        }
                        _uiState.update { it.copy(searchState = nextSearchState) }
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (e: AppException) {
                        _uiState.update { it.copy(searchState = IngredientSearchState.Error(e.error)) }
                    }
                }
        }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        queryFlow.value = query
    }

    fun retrySearch() {
        retrySignal.value += 1
    }

    private fun catalogState(state: FridgeUiState, snapshot: Map<String, IngredientCatalogItem>): FridgeUiState {
        val quickAdd = pickQuickAdd(snapshot)
        val basics = SeedFallbackCatalog.basicSeasoningIds.mapNotNull { resolveSeed(it, snapshot) }
        return state.copy(
            catalogById = snapshot + (quickAdd + basics).associateBy { it.id },
            quickAddIngredients = quickAdd,
            basicSeasonings = basics,
        )
    }

    private fun pickQuickAdd(snapshot: Map<String, IngredientCatalogItem>): List<IngredientCatalogItem> {
        if (CanonicalIngredientIds.isUsedBy(snapshot.keys)) {
            return SeedFallbackCatalog.quickAddIds.mapNotNull { resolveSeed(it, snapshot) }
        }
        val preferred = SeedFallbackCatalog.quickAddIds.mapNotNull { snapshot[it] }
        return if (preferred.isNotEmpty()) preferred else snapshot.values.take(6)
    }

    /** Canonical catalog entry for a seed slug, or the seed entry re-keyed to the canonical ID. */
    private fun resolveSeed(slug: String, snapshot: Map<String, IngredientCatalogItem>): IngredientCatalogItem? {
        val id = if (CanonicalIngredientIds.isUsedBy(snapshot.keys)) CanonicalIngredientIds.canonicalOf(slug) else slug
        return snapshot[id] ?: SeedFallbackCatalog.byId[slug]?.copy(id = id)
    }
}
