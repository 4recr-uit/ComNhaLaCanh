package com.example.comnhalacanh.ui.discover

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.comnhalacanh.R
import com.example.comnhalacanh.data.repository.KitchenRepository
import com.example.comnhalacanh.data.repository.RecipeRepository
import com.example.comnhalacanh.domain.model.AppError
import com.example.comnhalacanh.domain.model.AppException
import com.example.comnhalacanh.domain.model.RecipeSummary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class DiscoverUiState(
    val query: String = "",
    val filters: RecipeFilters = RecipeFilters(),
    val recipes: List<RecipeSummary> = emptyList(),
    val total: Int = 0,
    val nextCursor: String? = null,
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val isFromCache: Boolean = false,
    val error: AppError? = null,
    val loadMoreError: AppError? = null,
    val draftPreviewCount: Int? = null,
)

private data class DiscoverRequestKey(
    val query: String,
    val filters: RecipeFilters,
    val savedIds: List<String>,
)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class DiscoverViewModel(
    private val recipeRepository: RecipeRepository,
    private val kitchenRepository: KitchenRepository,
) : ViewModel() {

    private val queryFlow = MutableStateFlow("")
    private val filtersFlow = MutableStateFlow(RecipeFilters())
    private val refreshSignal = MutableStateFlow(0)
    private val draftFlow = MutableStateFlow<RecipeFilters?>(null)

    private val _uiState = MutableStateFlow(DiscoverUiState())
    val uiState: StateFlow<DiscoverUiState> = _uiState.asStateFlow()

    private var activeKey: DiscoverRequestKey? = null
    private var loadMoreJob: Job? = null

    init {
        viewModelScope.launch {
            val debouncedQuery = queryFlow
                .map { it.trim() }
                .debounce { if (it.isEmpty()) 0L else 300L }
                .distinctUntilChanged()

            val relevantSavedIds = combine(
                filtersFlow,
                kitchenRepository.kitchen.map { it.savedIds }.distinctUntilChanged(),
            ) { filters, savedIds ->
                if (filters.savedOnly) savedIds else emptyList()
            }.distinctUntilChanged()

            val keyFlow = combine(debouncedQuery, filtersFlow, relevantSavedIds) { q, filters, savedIds ->
                DiscoverRequestKey(q, filters, savedIds)
            }

            combine(keyFlow, refreshSignal) { key, _ -> key }
                .collectLatest { key ->
                    loadMoreJob?.cancel()
                    activeKey = key
                    if (key.filters.savedOnly && key.savedIds.isEmpty()) {
                        _uiState.update {
                            it.copy(
                                recipes = emptyList(),
                                total = 0,
                                nextCursor = null,
                                isLoading = false,
                                isLoadingMore = false,
                                isFromCache = false,
                                error = null,
                                loadMoreError = null,
                            )
                        }
                        return@collectLatest
                    }

                    _uiState.update {
                        it.copy(
                            isLoading = true,
                            isLoadingMore = false,
                            error = null,
                            loadMoreError = null,
                        )
                    }
                    try {
                        val response = recipeRepository.getRecipes(
                            query = key.query,
                            category = categoryCode(key.filters.category),
                            maxMinutes = key.filters.maxMinutes.takeIf { it > 0 },
                            ids = if (key.filters.savedOnly) key.savedIds else null,
                            sort = if (key.filters.quickestFirst) "quickest" else "editorial",
                            cursor = null,
                            pageSize = PAGE_SIZE,
                        )
                        if (activeKey != key) return@collectLatest
                        val page = response.data
                        _uiState.update {
                            it.copy(
                                recipes = page.items.distinctBy(RecipeSummary::id),
                                total = page.total,
                                nextCursor = page.nextCursor,
                                isLoading = false,
                                isLoadingMore = false,
                                isFromCache = response.isFromCache,
                                error = null,
                                loadMoreError = null,
                            )
                        }
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (e: AppException) {
                        if (activeKey != key) return@collectLatest
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isLoadingMore = false,
                                error = e.error,
                            )
                        }
                    }
                }
        }

        // Lightweight preview count for Filter bottom sheet.
        viewModelScope.launch {
            combine(
                draftFlow.debounce(250L),
                queryFlow.map { it.trim() },
                kitchenRepository.kitchen.map { it.savedIds },
            ) { draft, q, savedIds ->
                Triple(draft, q, savedIds)
            }.collectLatest { (draft, q, savedIds) ->
                if (draft == null) {
                    _uiState.update { it.copy(draftPreviewCount = null) }
                    return@collectLatest
                }
                if (draft.savedOnly && savedIds.isEmpty()) {
                    _uiState.update { it.copy(draftPreviewCount = 0) }
                    return@collectLatest
                }
                try {
                    val response = recipeRepository.getRecipes(
                        query = q,
                        category = categoryCode(draft.category),
                        maxMinutes = draft.maxMinutes.takeIf { it > 0 },
                        ids = if (draft.savedOnly) savedIds else null,
                        sort = if (draft.quickestFirst) "quickest" else "editorial",
                        cursor = null,
                        pageSize = 1,
                    )
                    _uiState.update { it.copy(draftPreviewCount = response.data.total) }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Throwable) {
                    _uiState.update { it.copy(draftPreviewCount = null) }
                }
            }
        }
    }

    fun onQueryChange(query: String) {
        _uiState.update { it.copy(query = query) }
        queryFlow.value = query
    }

    fun onFiltersChange(filters: RecipeFilters) {
        _uiState.update { it.copy(filters = filters) }
        filtersFlow.value = filters
    }

    fun onDraftFilterChange(draft: RecipeFilters?) {
        draftFlow.value = draft
    }

    fun retry() {
        refreshSignal.value += 1
    }

    fun loadNextPage() {
        val current = _uiState.value
        val cursor = current.nextCursor ?: return
        val key = activeKey ?: return
        if (current.isLoading || current.isLoadingMore) return

        loadMoreJob?.cancel()
        loadMoreJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMore = true, loadMoreError = null) }
            try {
                val response = recipeRepository.getRecipes(
                    query = key.query,
                    category = categoryCode(key.filters.category),
                    maxMinutes = key.filters.maxMinutes.takeIf { it > 0 },
                    ids = if (key.filters.savedOnly) key.savedIds else null,
                    sort = if (key.filters.quickestFirst) "quickest" else "editorial",
                    cursor = cursor,
                    pageSize = PAGE_SIZE,
                )
                if (activeKey != key) return@launch
                val page = response.data
                _uiState.update { state ->
                    state.copy(
                        recipes = (state.recipes + page.items).distinctBy(RecipeSummary::id),
                        total = page.total,
                        nextCursor = page.nextCursor,
                        isLoadingMore = false,
                        loadMoreError = null,
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: AppException) {
                if (activeKey != key) return@launch
                _uiState.update { it.copy(isLoadingMore = false, loadMoreError = e.error) }
            }
        }
    }

    companion object {
        private const val PAGE_SIZE = 20

        fun categoryCode(categoryResId: Int): String = when (categoryResId) {
            R.string.discover_main -> "main"
            R.string.discover_soup -> "soup"
            R.string.discover_vegetable -> "vegetable"
            else -> "all"
        }
    }
}
