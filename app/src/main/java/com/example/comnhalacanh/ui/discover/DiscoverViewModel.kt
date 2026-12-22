package com.example.comnhalacanh.ui.discover

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.comnhalacanh.R
import com.example.comnhalacanh.data.repository.KitchenRepository
import com.example.comnhalacanh.data.repository.RecipeRepository
import com.example.comnhalacanh.domain.model.AppError
import com.example.comnhalacanh.domain.model.AppException
import com.example.comnhalacanh.domain.model.RecipeSearchScope
import com.example.comnhalacanh.domain.model.RecipeSummary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class DiscoverUiState(
    val query: String = "",
    val scope: RecipeSearchScope = RecipeSearchScope.Auto,
    val matchedScope: String? = null,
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
    val scope: RecipeSearchScope,
    val filters: RecipeFilters,
    val savedIds: List<String>,
)

private data class DiscoverRequest(
    val id: Long,
    val key: DiscoverRequestKey,
    val debounceMs: Long,
)

private data class DraftPreviewRequest(
    val id: Long,
    val draft: RecipeFilters?,
    val query: String,
    val scope: RecipeSearchScope,
    val savedIds: List<String>,
)

class DiscoverViewModel(
    private val recipeRepository: RecipeRepository,
    private val kitchenRepository: KitchenRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(DiscoverUiState())
    val uiState: StateFlow<DiscoverUiState> = _uiState.asStateFlow()

    private val initialKey = DiscoverRequestKey(
        query = "",
        scope = RecipeSearchScope.Auto,
        filters = RecipeFilters(),
        savedIds = emptyList(),
    )
    private val requestFlow = MutableStateFlow(DiscoverRequest(id = 0L, key = initialKey, debounceMs = 0L))
    private val draftFlow = MutableStateFlow(
        DraftPreviewRequest(
            id = 0L,
            draft = null,
            query = "",
            scope = RecipeSearchScope.Auto,
            savedIds = emptyList(),
        ),
    )

    private var rawQuery: String = ""
    private var currentScope: RecipeSearchScope = RecipeSearchScope.Auto
    private var currentFilters: RecipeFilters = RecipeFilters()
    private var currentSavedIds: List<String> = kitchenRepository.kitchen.value.savedIds
    private var requestCounter: Long = 0L
    private var previewCounter: Long = 0L
    private var loadMoreJob: Job? = null

    init {
        viewModelScope.launch {
            kitchenRepository.kitchen
                .map { it.savedIds }
                .distinctUntilChanged()
                .collect { savedIds ->
                    val prevRelevant = relevantSavedIds(currentFilters, currentSavedIds)
                    currentSavedIds = savedIds
                    val nextRelevant = relevantSavedIds(currentFilters, savedIds)
                    if (prevRelevant != nextRelevant) {
                        submitRequest(
                            query = rawQuery,
                            scope = currentScope,
                            filters = currentFilters,
                            savedIds = savedIds,
                            debounceMs = 0L,
                            clearResults = true,
                        )
                    }
                    if (draftFlow.value.draft != null) {
                        emitDraftPreview(draftFlow.value.draft)
                    }
                }
        }

        viewModelScope.launch {
            requestFlow.collectLatest { req ->
                if (req.debounceMs > 0L) {
                    delay(req.debounceMs)
                }
                if (!isCurrentRequest(req)) return@collectLatest

                val key = req.key
                if (key.filters.savedOnly && key.savedIds.isEmpty()) {
                    _uiState.update {
                        it.copy(
                            recipes = emptyList(),
                            total = 0,
                            nextCursor = null,
                            matchedScope = null,
                            isLoading = false,
                            isLoadingMore = false,
                            isFromCache = false,
                            error = null,
                            loadMoreError = null,
                        )
                    }
                    return@collectLatest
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
                        scope = if (key.query.isNotEmpty()) key.scope.apiValue else null,
                    )
                    if (!isCurrentRequest(req)) return@collectLatest
                    val page = response.data
                    _uiState.update {
                        it.copy(
                            recipes = page.items.distinctBy(RecipeSummary::id),
                            total = page.total,
                            nextCursor = page.nextCursor,
                            matchedScope = if (key.query.isNotEmpty()) page.matchedScope else null,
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
                    if (!isCurrentRequest(req)) return@collectLatest
                    _uiState.update {
                        it.copy(
                            recipes = emptyList(),
                            total = 0,
                            nextCursor = null,
                            matchedScope = null,
                            isLoading = false,
                            isLoadingMore = false,
                            error = e.error,
                        )
                    }
                }
            }
        }

        // Lightweight preview count for Filter bottom sheet using its own immutable request snapshot.
        viewModelScope.launch {
            draftFlow.collectLatest { preview ->
                val draft = preview.draft
                if (draft == null) {
                    _uiState.update { it.copy(draftPreviewCount = null) }
                    return@collectLatest
                }
                delay(PREVIEW_DEBOUNCE_MS)
                if (!isCurrentPreview(preview)) return@collectLatest

                val relevantIds = relevantSavedIds(draft, preview.savedIds)
                if (draft.savedOnly && relevantIds.isEmpty()) {
                    _uiState.update { it.copy(draftPreviewCount = 0) }
                    return@collectLatest
                }
                try {
                    val response = recipeRepository.getRecipes(
                        query = preview.query,
                        category = categoryCode(draft.category),
                        maxMinutes = draft.maxMinutes.takeIf { it > 0 },
                        ids = if (draft.savedOnly) relevantIds else null,
                        sort = if (draft.quickestFirst) "quickest" else "editorial",
                        cursor = null,
                        pageSize = 1,
                        scope = if (preview.query.isNotEmpty()) preview.scope.apiValue else null,
                    )
                    if (!isCurrentPreview(preview)) return@collectLatest
                    _uiState.update { it.copy(draftPreviewCount = response.data.total) }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Throwable) {
                    if (!isCurrentPreview(preview)) return@collectLatest
                    _uiState.update { it.copy(draftPreviewCount = null) }
                }
            }
        }
    }

    fun onQueryChange(query: String) {
        val prevTrimmed = rawQuery.trim()
        val nextTrimmed = query.trim()
        val nextScope = if (nextTrimmed.isEmpty()) RecipeSearchScope.Auto else currentScope
        val keyChanged = nextTrimmed != prevTrimmed || nextScope != currentScope

        rawQuery = query
        currentScope = nextScope

        if (!keyChanged) {
            _uiState.update { it.copy(query = query) }
            return
        }

        val debounceMs = if (nextTrimmed.isEmpty()) 0L else SEARCH_DEBOUNCE_MS
        submitRequest(
            query = query,
            scope = nextScope,
            filters = currentFilters,
            savedIds = currentSavedIds,
            debounceMs = debounceMs,
            clearResults = true,
        )
        if (draftFlow.value.draft != null) {
            emitDraftPreview(draftFlow.value.draft)
        }
    }

    fun onScopeChange(scope: RecipeSearchScope) {
        if (scope == currentScope) return
        currentScope = scope
        if (rawQuery.trim().isEmpty()) {
            _uiState.update { it.copy(scope = scope) }
            return
        }
        submitRequest(
            query = rawQuery,
            scope = scope,
            filters = currentFilters,
            savedIds = currentSavedIds,
            debounceMs = 0L,
            clearResults = true,
        )
        if (draftFlow.value.draft != null) {
            emitDraftPreview(draftFlow.value.draft)
        }
    }

    fun onFiltersChange(filters: RecipeFilters) {
        if (filters == currentFilters) return
        currentFilters = filters
        submitRequest(
            query = rawQuery,
            scope = currentScope,
            filters = filters,
            savedIds = currentSavedIds,
            debounceMs = 0L,
            clearResults = true,
        )
    }

    fun onDraftFilterChange(draft: RecipeFilters?) {
        emitDraftPreview(draft)
    }

    fun retry() {
        submitRequest(
            query = rawQuery,
            scope = currentScope,
            filters = currentFilters,
            savedIds = currentSavedIds,
            debounceMs = 0L,
            clearResults = false,
        )
    }

    fun loadNextPage() {
        val current = _uiState.value
        val cursor = current.nextCursor ?: return
        val req = requestFlow.value
        if (current.isLoading || current.isLoadingMore || !isCurrentRequest(req)) return

        loadMoreJob?.cancel()
        loadMoreJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMore = true, loadMoreError = null) }
            val key = req.key
            try {
                val response = recipeRepository.getRecipes(
                    query = key.query,
                    category = categoryCode(key.filters.category),
                    maxMinutes = key.filters.maxMinutes.takeIf { it > 0 },
                    ids = if (key.filters.savedOnly) key.savedIds else null,
                    sort = if (key.filters.quickestFirst) "quickest" else "editorial",
                    cursor = cursor,
                    pageSize = PAGE_SIZE,
                    scope = if (key.query.isNotEmpty()) key.scope.apiValue else null,
                )
                if (!isCurrentRequest(req)) return@launch
                val page = response.data
                _uiState.update { state ->
                    state.copy(
                        recipes = (state.recipes + page.items).distinctBy(RecipeSummary::id),
                        total = page.total,
                        nextCursor = page.nextCursor,
                        matchedScope = if (key.query.isNotEmpty()) (page.matchedScope ?: state.matchedScope) else null,
                        isLoadingMore = false,
                        loadMoreError = null,
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: AppException) {
                if (!isCurrentRequest(req)) return@launch
                _uiState.update { it.copy(isLoadingMore = false, loadMoreError = e.error) }
            }
        }
    }

    private fun submitRequest(
        query: String,
        scope: RecipeSearchScope,
        filters: RecipeFilters,
        savedIds: List<String>,
        debounceMs: Long,
        clearResults: Boolean,
    ) {
        loadMoreJob?.cancel()
        val trimmed = query.trim()
        val effectiveScope = if (trimmed.isEmpty()) RecipeSearchScope.Auto else scope
        val key = DiscoverRequestKey(
            query = trimmed,
            scope = effectiveScope,
            filters = filters,
            savedIds = relevantSavedIds(filters, savedIds),
        )
        val req = DiscoverRequest(id = ++requestCounter, key = key, debounceMs = debounceMs)
        val emptySaved = filters.savedOnly && key.savedIds.isEmpty()

        _uiState.update { state ->
            if (clearResults) {
                state.copy(
                    query = query,
                    scope = scope,
                    filters = filters,
                    matchedScope = null,
                    recipes = emptyList(),
                    total = 0,
                    nextCursor = null,
                    isLoading = !emptySaved,
                    isLoadingMore = false,
                    isFromCache = false,
                    error = null,
                    loadMoreError = null,
                    draftPreviewCount = null,
                )
            } else {
                state.copy(
                    query = query,
                    scope = scope,
                    filters = filters,
                    isLoading = !emptySaved,
                    isLoadingMore = false,
                    error = null,
                    loadMoreError = null,
                )
            }
        }
        requestFlow.value = req
    }

    private fun emitDraftPreview(draft: RecipeFilters?) {
        val trimmed = rawQuery.trim()
        val effectiveScope = if (trimmed.isEmpty()) RecipeSearchScope.Auto else currentScope
        val preview = DraftPreviewRequest(
            id = ++previewCounter,
            draft = draft,
            query = trimmed,
            scope = effectiveScope,
            savedIds = currentSavedIds,
        )
        _uiState.update { it.copy(draftPreviewCount = null) }
        draftFlow.value = preview
    }

    private fun isCurrentRequest(req: DiscoverRequest): Boolean =
        req.id == requestFlow.value.id && req.key == requestFlow.value.key

    private fun isCurrentPreview(preview: DraftPreviewRequest): Boolean =
        preview.id == draftFlow.value.id && preview.draft == draftFlow.value.draft

    private fun relevantSavedIds(filters: RecipeFilters, savedIds: List<String>): List<String> =
        if (filters.savedOnly) savedIds else emptyList()

    companion object {
        private const val PAGE_SIZE = 20
        private const val SEARCH_DEBOUNCE_MS = 300L
        private const val PREVIEW_DEBOUNCE_MS = 250L

        fun categoryCode(categoryResId: Int): String = when (categoryResId) {
            R.string.discover_main -> "main"
            R.string.discover_soup -> "soup"
            R.string.discover_vegetable -> "vegetable"
            else -> "all"
        }
    }
}
