package com.example.comnhalacanh.ui.discover

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.comnhalacanh.R
import com.example.comnhalacanh.domain.model.RecipeSearchScope
import com.example.comnhalacanh.domain.model.RecipeSummary
import com.example.comnhalacanh.ui.components.BrandPrimaryButton
import com.example.comnhalacanh.ui.components.CacheNoticeBanner
import com.example.comnhalacanh.ui.components.InlineErrorCard
import com.example.comnhalacanh.ui.components.InlineLoadingCard
import com.example.comnhalacanh.ui.components.RecipeRow
import com.example.comnhalacanh.ui.theme.*
import kotlinx.coroutines.launch

private val categories = listOf(R.string.discover_all, R.string.discover_main, R.string.discover_soup, R.string.discover_vegetable)
private val searchScopes = listOf(
    RecipeSearchScope.Auto to R.string.discover_scope_auto,
    RecipeSearchScope.Title to R.string.discover_scope_title,
    RecipeSearchScope.Ingredient to R.string.discover_scope_ingredient,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiscoverScreen(
    uiState: DiscoverUiState,
    savedIds: List<String>,
    listState: LazyListState,
    onQueryChange: (String) -> Unit,
    onScopeChange: (RecipeSearchScope) -> Unit = {},
    onFiltersChange: (RecipeFilters) -> Unit,
    onDraftFilterChange: (RecipeFilters?) -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onSave: (RecipeSummary) -> Unit,
    onOpen: (RecipeSummary) -> Unit,
) {
    var showFilters by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val query = uiState.query
    val filters = uiState.filters
    val results = uiState.recipes
    val totalCount = if (uiState.total > 0 || results.isEmpty()) uiState.total else results.size

    // Trigger cursor pagination near end of list.
    val shouldLoadMore by remember(uiState.nextCursor, uiState.isLoading, uiState.isLoadingMore, uiState.loadMoreError) {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val totalItems = layoutInfo.totalItemsCount
            uiState.nextCursor != null &&
                !uiState.isLoading &&
                !uiState.isLoadingMore &&
                uiState.loadMoreError == null &&
                totalItems > 0 &&
                lastVisible >= totalItems - 3
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) onLoadMore()
    }

    fun changeFilters(value: RecipeFilters) {
        focus.clearFocus()
        onFiltersChange(value)
        scope.launch { listState.scrollToItem(0) }
    }

    fun clearAll() {
        onQueryChange("")
        changeFilters(RecipeFilters())
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.widthIn(max = 680.dp).fillMaxSize().imePadding().testTag("main_list"),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item("heading") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.discover_eyebrow), style = MaterialTheme.typography.labelSmall, color = BrandTerracotta)
                Text(stringResource(R.string.discover_title), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
                Text(stringResource(R.string.discover_intro), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }
        }
        item("search") {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                label = { Text(stringResource(R.string.discover_search)) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_search), null) },
                trailingIcon = if (query.isNotEmpty()) {
                    {
                        IconButton(onClick = { onQueryChange("") }, modifier = Modifier.testTag("clear_query")) {
                            Icon(painterResource(R.drawable.ic_close), stringResource(R.string.discover_clear_query))
                        }
                    }
                } else null,
                singleLine = true,
                shape = MaterialTheme.shapes.extraLarge,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                modifier = Modifier.fillMaxWidth().testTag("recipe_search"),
            )
        }
        if (query.isNotBlank()) {
            item("search_scope") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    searchScopes.forEach { (scopeOption, labelRes) ->
                        FilterChip(
                            selected = uiState.scope == scopeOption,
                            onClick = {
                                focus.clearFocus()
                                onScopeChange(scopeOption)
                                scope.launch { listState.scrollToItem(0) }
                            },
                            label = { Text(stringResource(labelRes)) },
                            modifier = Modifier.testTag("scope_${scopeOption.apiValue}"),
                        )
                    }
                }
            }
        }
        item("categories") {
            CategoryChips(filters.category) { changeFilters(filters.copy(category = it)) }
        }
        item("toolbar") {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                FilledTonalButton(
                    onClick = { focus.clearFocus(); showFilters = true },
                    modifier = Modifier.testTag("open_filters"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Icon(painterResource(R.drawable.ic_filter), null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (filters.activeCount == 0) stringResource(R.string.discover_filter) else stringResource(R.string.discover_filter_count, filters.activeCount))
                }
                Text(
                    pluralStringResource(R.plurals.discover_results, totalCount, totalCount),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                    modifier = Modifier.testTag("result_count").semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            if (filters.activeCount > 0 || filters.quickestFirst) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (filters.category != R.string.discover_all) RemovableFilter(stringResource(filters.category)) { changeFilters(filters.copy(category = R.string.discover_all)) }
                    if (filters.maxMinutes > 0) RemovableFilter(stringResource(R.string.discover_max_minutes, filters.maxMinutes)) { changeFilters(filters.copy(maxMinutes = 0)) }
                    if (filters.savedOnly) RemovableFilter(stringResource(R.string.discover_saved_only)) { changeFilters(filters.copy(savedOnly = false)) }
                    if (filters.quickestFirst) RemovableFilter(stringResource(R.string.discover_quickest)) { changeFilters(filters.copy(quickestFirst = false)) }
                }
            }
        }
        if (uiState.isFromCache) {
            item("cache_banner") { CacheNoticeBanner() }
        }
        if (query.isNotBlank() && uiState.matchedScope == RecipeSearchScope.Ingredient.apiValue && results.isNotEmpty()) {
            item("ingredient_match_notice") {
                val noticeRes = if (uiState.scope == RecipeSearchScope.Auto) {
                    R.string.discover_matched_ingredient_fallback
                } else {
                    R.string.discover_matched_ingredient_explicit
                }
                Surface(color = OrganicOlive, shape = MaterialTheme.shapes.medium) {
                    Text(
                        text = stringResource(noticeRes),
                        style = MaterialTheme.typography.labelMedium,
                        color = TextCocoa,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .testTag("ingredient_match_notice")
                            .semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
        }
        when {
            uiState.isLoading && results.isEmpty() -> {
                item("loading") { InlineLoadingCard(stringResource(R.string.common_loading)) }
            }
            uiState.error != null && results.isEmpty() -> {
                item("error") {
                    InlineErrorCard(
                        message = uiState.error.userMessage,
                        onRetry = if (uiState.error.retryable) onRetry else null,
                        retryTag = "discover_retry",
                    )
                }
            }
            results.isEmpty() -> {
                item("empty") {
                    Surface(color = OrganicPeach, shape = MaterialTheme.shapes.large) {
                        Column(
                            Modifier.fillMaxWidth().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            Icon(painterResource(R.drawable.ic_search), null, tint = BrandTerracotta, modifier = Modifier.size(36.dp))
                            Text(stringResource(R.string.discover_no_results), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                            Text(stringResource(R.string.discover_empty_hint), style = MaterialTheme.typography.bodyMedium, color = TextSecondary, textAlign = TextAlign.Center)
                            BrandPrimaryButton(stringResource(R.string.discover_clear_all), ::clearAll, modifier = Modifier.testTag("clear_discovery"), trailingIcon = null)
                        }
                    }
                }
            }
            else -> {
                items(results, key = { it.id }) { recipe ->
                    RecipeRow(recipe, recipe.id in savedIds, { onSave(recipe) }, { focus.clearFocus(); onOpen(recipe) })
                }
                if (uiState.isLoadingMore) {
                    item("loading_more") {
                        InlineLoadingCard(stringResource(R.string.discover_loading_more))
                    }
                } else if (uiState.loadMoreError != null) {
                    item("load_more_error") {
                        InlineErrorCard(
                            message = stringResource(R.string.discover_load_more_error),
                            onRetry = onLoadMore,
                            retryTag = "discover_load_more_retry",
                        )
                    }
                }
            }
        }
        item("footnote") {
            Text(stringResource(R.string.discover_sample), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
    }
    if (showFilters) {
        RecipeFilterSheet(
            applied = filters,
            isSearching = query.isNotBlank(),
            previewCount = uiState.draftPreviewCount ?: totalCount,
            onDraftChange = onDraftFilterChange,
            onDismiss = {
                onDraftFilterChange(null)
                showFilters = false
            },
            onApply = {
                onDraftFilterChange(null)
                changeFilters(it)
                showFilters = false
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryChips(selected: Int, onSelect: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        categories.forEach { category ->
            FilterChip(
                selected = selected == category,
                onClick = { onSelect(category) },
                label = { Text(stringResource(category)) },
                modifier = Modifier.testTag("category_$category"),
            )
        }
    }
}

@Composable
private fun RemovableFilter(label: String, onRemove: () -> Unit) {
    val action = stringResource(R.string.discover_remove_filter, label)
    InputChip(
        selected = true,
        onClick = onRemove,
        label = { Text(label) },
        trailingIcon = { Icon(painterResource(R.drawable.ic_close), null, modifier = Modifier.size(16.dp)) },
        modifier = Modifier.semantics { contentDescription = action },
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun RecipeFilterSheet(
    applied: RecipeFilters,
    isSearching: Boolean,
    previewCount: Int,
    onDraftChange: (RecipeFilters?) -> Unit,
    onDismiss: () -> Unit,
    onApply: (RecipeFilters) -> Unit,
) {
    var category by rememberSaveable { mutableIntStateOf(applied.category) }
    var minutes by rememberSaveable { mutableIntStateOf(applied.maxMinutes) }
    var savedOnly by rememberSaveable { mutableStateOf(applied.savedOnly) }
    var quickest by rememberSaveable { mutableStateOf(applied.quickestFirst) }
    val draft = RecipeFilters(category, minutes, savedOnly, quickest)
    LaunchedEffect(draft) {
        onDraftChange(draft)
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = BackgroundCream,
    ) {
        Column(Modifier.fillMaxWidth().testTag("filter_sheet")) {
            Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.discover_filter), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f).semantics { heading() })
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_filters")) {
                    Icon(painterResource(R.drawable.ic_close), stringResource(R.string.discover_close_filters))
                }
            }
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(stringResource(R.string.discover_filter_intro), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                FilterHeading(stringResource(R.string.discover_category))
                CategoryChips(category) { category = it }
                FilterHeading(stringResource(R.string.discover_duration))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(0, 15, 30, 60).forEach { limit ->
                        FilterChip(
                            selected = minutes == limit,
                            onClick = { minutes = limit },
                            label = { Text(if (limit == 0) stringResource(R.string.discover_any_time) else stringResource(R.string.discover_max_minutes, limit)) },
                            modifier = Modifier.testTag("duration_$limit"),
                        )
                    }
                }
                Row(
                    Modifier.fillMaxWidth().toggleable(value = savedOnly, role = Role.Checkbox, onValueChange = { savedOnly = it }).testTag("saved_only").heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = savedOnly, onCheckedChange = null)
                    Text(stringResource(R.string.discover_saved_only), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                }
                FilterHeading(stringResource(R.string.discover_sort))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val defaultSortLabel = if (isSearching) R.string.discover_relevance else R.string.discover_editorial
                    FilterChip(selected = !quickest, onClick = { quickest = false }, label = { Text(stringResource(defaultSortLabel)) }, modifier = Modifier.testTag("sort_default"))
                    FilterChip(selected = quickest, onClick = { quickest = true }, label = { Text(stringResource(R.string.discover_quickest)) }, modifier = Modifier.testTag("sort_quickest"))
                }
            }
            HorizontalDivider(color = DecorativeOutline)
            Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                TextButton(onClick = { category = R.string.discover_all; minutes = 0; savedOnly = false; quickest = false }, modifier = Modifier.testTag("reset_filters")) {
                    Text(stringResource(R.string.discover_reset_filters))
                }
                BrandPrimaryButton(stringResource(R.string.discover_apply, previewCount), { onApply(draft) }, modifier = Modifier.testTag("apply_filters"), trailingIcon = null)
            }
        }
    }
}

@Composable
private fun FilterHeading(label: String) {
    Text(label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
}

@Preview(showBackground = true, widthDp = 393, heightDp = 852)
@Preview(name = "Discover large text", showBackground = true, widthDp = 320, heightDp = 800, fontScale = 2f)
@Composable
private fun DiscoverPreview() {
    ComNhaLaCanhTheme {
        DiscoverScreen(
            uiState = DiscoverUiState(isLoading = false),
            savedIds = emptyList(),
            listState = rememberLazyListState(),
            onQueryChange = {},
            onFiltersChange = {},
            onDraftFilterChange = {},
            onRetry = {},
            onLoadMore = {},
            onSave = {},
            onOpen = {},
        )
    }
}
