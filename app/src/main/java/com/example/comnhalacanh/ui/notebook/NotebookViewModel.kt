package com.example.comnhalacanh.ui.notebook

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.comnhalacanh.data.repository.KitchenRepository
import com.example.comnhalacanh.data.repository.RecipeRepository
import com.example.comnhalacanh.domain.model.AppError
import com.example.comnhalacanh.domain.model.AppErrorKind
import com.example.comnhalacanh.domain.model.AppException
import com.example.comnhalacanh.domain.model.CachedData
import com.example.comnhalacanh.domain.model.RecipeSearchScope
import com.example.comnhalacanh.domain.model.RecipeSummary
import com.example.comnhalacanh.domain.model.searchStagePriority
import kotlinx.coroutines.CancellationException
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
data class NotebookUiState(
    val query: String = "",
    val scope: RecipeSearchScope = RecipeSearchScope.Auto,
    val matchedScope: String? = null,
    val savedRecipes: List<RecipeSummary> = emptyList(),
    val filteredRecipes: List<RecipeSummary> = emptyList(),
    val missingIds: List<String> = emptyList(),
    val isLoading: Boolean = false,
    val isFromCache: Boolean = false,
    val isIngredientScopeIncomplete: Boolean = false,
    val error: AppError? = null,
)

private data class NotebookRequestKey(
    val savedIds: List<String>,
    val query: String,
    val scope: RecipeSearchScope,
    val offlineRevision: Long,
)

private data class NotebookRequest(
    val id: Long,
    val key: NotebookRequestKey,
    val debounceMs: Long,
)

private data class NotebookSearchResult(
    val items: List<RecipeSummary>,
    val matchedScope: String?,
    val isIngredientScopeIncomplete: Boolean = false,
)

class NotebookViewModel(
    private val kitchenRepository: KitchenRepository,
    private val recipeRepository: RecipeRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(NotebookUiState())
    val uiState: StateFlow<NotebookUiState> = _uiState.asStateFlow()

    private var rawQuery: String = ""
    private var currentScope: RecipeSearchScope = RecipeSearchScope.Auto
    private var currentSavedIds: List<String> = kitchenRepository.kitchen.value.savedIds
    private var currentOfflineRevision: Long = recipeRepository.offlineRevision.value
    private var requestCounter: Long = 0L

    private val requestFlow = MutableStateFlow(
        NotebookRequest(
            id = 0L,
            key = NotebookRequestKey(
                savedIds = emptyList(),
                query = "",
                scope = RecipeSearchScope.Auto,
                offlineRevision = currentOfflineRevision,
            ),
            debounceMs = 0L,
        ),
    )

    init {
        viewModelScope.launch {
            kitchenRepository.kitchen
                .map { it.savedIds }
                .distinctUntilChanged()
                .collect { savedIds ->
                    currentSavedIds = savedIds
                    submitRequest(
                        savedIds = savedIds,
                        query = rawQuery,
                        scope = currentScope,
                        offlineRevision = currentOfflineRevision,
                        debounceMs = 0L,
                        clearFiltered = true,
                    )
                }
        }

        viewModelScope.launch {
            recipeRepository.offlineRevision
                .collect { rev ->
                    if (rev == currentOfflineRevision) return@collect
                    currentOfflineRevision = rev
                    submitRequest(
                        savedIds = currentSavedIds,
                        query = rawQuery,
                        scope = currentScope,
                        offlineRevision = rev,
                        debounceMs = 0L,
                        clearFiltered = false,
                    )
                }
        }

        viewModelScope.launch {
            requestFlow.collectLatest { req ->
                if (req.debounceMs > 0L) {
                    delay(req.debounceMs)
                }
                if (!isCurrentRequest(req)) return@collectLatest

                val key = req.key
                if (key.savedIds.isEmpty()) {
                    _uiState.update {
                        it.copy(
                            savedRecipes = emptyList(),
                            filteredRecipes = emptyList(),
                            matchedScope = null,
                            missingIds = emptyList(),
                            isLoading = false,
                            isFromCache = false,
                            isIngredientScopeIncomplete = false,
                            error = null,
                        )
                    }
                    return@collectLatest
                }

                try {
                    val batch = recipeRepository.getRecipesByIds(key.savedIds)
                    if (!isCurrentRequest(req)) return@collectLatest
                    val loaded = batch.data.recipes
                    val filtered = searchSavedRecipes(loaded, key.query, key.scope, req)
                    if (!isCurrentRequest(req)) return@collectLatest
                    _uiState.update {
                        it.copy(
                            savedRecipes = loaded,
                            filteredRecipes = filtered.data.items,
                            matchedScope = filtered.data.matchedScope,
                            missingIds = batch.data.missingIds,
                            isLoading = false,
                            isFromCache = batch.isFromCache || filtered.isFromCache,
                            isIngredientScopeIncomplete = filtered.data.isIngredientScopeIncomplete,
                            error = null,
                        )
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: AppException) {
                    if (!isCurrentRequest(req)) return@collectLatest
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
        if (query == rawQuery) return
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

        submitRequest(
            savedIds = currentSavedIds,
            query = query,
            scope = nextScope,
            offlineRevision = currentOfflineRevision,
            debounceMs = if (nextTrimmed.isEmpty()) 0L else SEARCH_DEBOUNCE_MS,
            clearFiltered = true,
        )
    }

    fun onScopeChange(scope: RecipeSearchScope) {
        if (scope == currentScope) return
        currentScope = scope
        if (rawQuery.trim().isEmpty()) {
            _uiState.update { it.copy(scope = scope) }
            return
        }
        submitRequest(
            savedIds = currentSavedIds,
            query = rawQuery,
            scope = scope,
            offlineRevision = currentOfflineRevision,
            debounceMs = 0L,
            clearFiltered = true,
        )
    }

    fun retry() {
        submitRequest(
            savedIds = currentSavedIds,
            query = rawQuery,
            scope = currentScope,
            offlineRevision = currentOfflineRevision,
            debounceMs = 0L,
            clearFiltered = false,
        )
    }

    private fun submitRequest(
        savedIds: List<String>,
        query: String,
        scope: RecipeSearchScope,
        offlineRevision: Long,
        debounceMs: Long,
        clearFiltered: Boolean,
    ) {
        val trimmed = query.trim()
        val effectiveScope = if (trimmed.isEmpty()) RecipeSearchScope.Auto else scope
        val key = NotebookRequestKey(
            savedIds = savedIds,
            query = trimmed,
            scope = effectiveScope,
            offlineRevision = offlineRevision,
        )
        val req = NotebookRequest(id = ++requestCounter, key = key, debounceMs = debounceMs)

        _uiState.update { state ->
            if (clearFiltered) {
                state.copy(
                    query = query,
                    scope = scope,
                    matchedScope = null,
                    filteredRecipes = emptyList(),
                    isLoading = savedIds.isNotEmpty(),
                    isIngredientScopeIncomplete = false,
                    error = null,
                )
            } else {
                state.copy(
                    query = query,
                    scope = scope,
                    isLoading = savedIds.isNotEmpty(),
                    error = null,
                )
            }
        }
        requestFlow.value = req
    }

    private fun isCurrentRequest(req: NotebookRequest): Boolean =
        req.id == requestFlow.value.id && req.key == requestFlow.value.key

    private suspend fun searchSavedRecipes(
        recipes: List<RecipeSummary>,
        query: String,
        scope: RecipeSearchScope,
        req: NotebookRequest,
    ): CachedData<NotebookSearchResult> {
        if (query.isBlank()) {
            return CachedData(NotebookSearchResult(recipes, matchedScope = null))
        }
        val cleanQuery = query.trim()

        // Prefer offline search when all saved recipes are downloaded locally.
        // LocalRecipeSearchMatcher matches backend token-boundary, strict-accent, strict-"kho",
        // scope separation, and matchStage semantics (never substring over title+summary+ingredients).
        recipeRepository.searchSavedRecipesLocally(recipes.map { it.id }, cleanQuery, scope)?.let { local ->
            if (!isCurrentRequest(req)) {
                throw CancellationException("Superseded notebook search request")
            }
            return CachedData(
                NotebookSearchResult(
                    items = local.data.items,
                    matchedScope = local.data.matchedScope,
                ),
                isFromCache = local.isFromCache,
            )
        }

        val bookmarkIndex = recipes.mapIndexed { index, recipe -> recipe.id to index }.toMap()

        fun sortResults(map: Map<String, RecipeSummary>): List<RecipeSummary> =
            map.values.sortedWith(
                compareBy<RecipeSummary>(
                    { it.rankKey ?: "\uffff" },
                    { bookmarkIndex[it.id] ?: Int.MAX_VALUE },
                ),
            )

        fun putBest(target: MutableMap<String, RecipeSummary>, item: RecipeSummary) {
            val existing = target[item.id]
            if (existing == null || (item.rankKey != null && (existing.rankKey == null || item.rankKey < existing.rankKey))) {
                target[item.id] = item
            }
        }

        // Global stage merging across all chunks:
        // Backend returns matchStage with exact precedence:
        // strict_title (0) < strict_ingredient (1) < relaxed_title (2) < relaxed_ingredient (3).
        // Keeping only items from chunks matching the minimum stage guarantees:
        // search(allIds) == merge(search(chunk1), ..., search(chunkN)).
        var bestPriority = Int.MAX_VALUE
        var winningScope: String? = null
        val winningMatches = linkedMapOf<String, RecipeSummary>()
        var fromCache = false
        try {
            for (ids in recipes.map { it.id }.chunked(BATCH_SIZE)) {
                if (!isCurrentRequest(req)) {
                    throw CancellationException("Superseded notebook search request")
                }
                val chunkSet = ids.toSet()
                var cursor: String? = null
                val seenCursors = mutableSetOf<String>()
                do {
                    val page = recipeRepository.getRecipes(
                        query = cleanQuery,
                        ids = ids,
                        cursor = cursor,
                        pageSize = BATCH_SIZE,
                        scope = scope.apiValue,
                    )
                    if (!isCurrentRequest(req)) {
                        throw CancellationException("Superseded notebook search request")
                    }
                    fromCache = fromCache || page.isFromCache
                    val pageItems = page.data.items.filter { it.id in chunkSet }
                    if (pageItems.isNotEmpty()) {
                        val stageScope = when (scope) {
                            RecipeSearchScope.Title -> RecipeSearchScope.Title.apiValue
                            RecipeSearchScope.Ingredient -> RecipeSearchScope.Ingredient.apiValue
                            RecipeSearchScope.Auto -> page.data.matchedScope ?: RecipeSearchScope.Title.apiValue
                        }
                        val prio = searchStagePriority(page.data.matchStage, stageScope)
                        if (prio < bestPriority) {
                            bestPriority = prio
                            winningScope = stageScope
                            winningMatches.clear()
                        }
                        if (prio == bestPriority) {
                            pageItems.forEach { putBest(winningMatches, it) }
                        }
                    }
                    cursor = page.data.nextCursor
                    if (cursor != null && !seenCursors.add(cursor)) {
                        throw AppException(AppError(AppErrorKind.MalformedResponse, userMessage = "Không thể tải đầy đủ kết quả. Hãy thử lại."))
                    }
                } while (cursor != null)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: AppException) {
            // Only fall back to partial local search on genuine connectivity failures;
            // never swallow auth/validation/malformed errors as offline.
            if (e.error.isOffline) {
                recipeRepository.searchSavedRecipesOfflinePartialWithCoverage(recipes, cleanQuery, scope)?.let { partial ->
                    if (!isCurrentRequest(req)) {
                        throw CancellationException("Superseded notebook search request")
                    }
                    return CachedData(
                        NotebookSearchResult(
                            items = partial.data.page.items,
                            matchedScope = partial.data.page.matchedScope,
                            isIngredientScopeIncomplete = partial.data.missingIngredientCount > 0,
                        ),
                        isFromCache = true,
                    )
                }
            }
            throw e
        }

        val sorted = sortResults(winningMatches)
        return CachedData(
            NotebookSearchResult(
                items = sorted,
                matchedScope = if (sorted.isNotEmpty()) winningScope else null,
            ),
            isFromCache = fromCache,
        )
    }

    companion object {
        private const val BATCH_SIZE = 40
        private const val SEARCH_DEBOUNCE_MS = 300L
    }
}
