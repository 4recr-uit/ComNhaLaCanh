package com.example.comnhalacanh.ui.notebook

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.comnhalacanh.R
import com.example.comnhalacanh.data.notebook.NotebookSyncPhase
import com.example.comnhalacanh.data.notebook.NotebookSyncStatus
import com.example.comnhalacanh.data.offline.OfflineRecipeStatus
import com.example.comnhalacanh.data.offline.OfflineRecipePhase
import com.example.comnhalacanh.domain.model.RecipeSearchScope
import com.example.comnhalacanh.domain.model.RecipeSummary
import com.example.comnhalacanh.ui.components.BrandPrimaryButton
import com.example.comnhalacanh.ui.components.CacheNoticeBanner
import com.example.comnhalacanh.ui.components.InlineErrorCard
import com.example.comnhalacanh.ui.components.InlineLoadingCard
import com.example.comnhalacanh.ui.components.RecipeRow
import com.example.comnhalacanh.ui.theme.*

private val notebookScopes = listOf(
    RecipeSearchScope.Auto to R.string.discover_scope_auto,
    RecipeSearchScope.Title to R.string.discover_scope_title,
    RecipeSearchScope.Ingredient to R.string.discover_scope_ingredient,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotebookScreen(
    uiState: NotebookUiState,
    savedIds: List<String>,
    listState: LazyListState,
    onQueryChange: (String) -> Unit,
    onScopeChange: (RecipeSearchScope) -> Unit = {},
    onRetry: () -> Unit,
    onRemove: (RecipeSummary) -> Unit,
    onRemoveMissingId: (String) -> Unit,
    onOpen: (RecipeSummary) -> Unit,
    onExplore: () -> Unit,
    syncStatus: NotebookSyncStatus? = null,
    pendingCount: Int = 0,
    onSync: () -> Unit = {},
    offlineStatus: Map<String, OfflineRecipeStatus>? = null,
    onRetryOffline: () -> Unit = {},
    onRefreshOffline: () -> Unit = {},
) {
    val focus = LocalFocusManager.current
    val query = uiState.query
    val savedRecipes = uiState.savedRecipes
    val results = uiState.filteredRecipes
    val totalSavedCount = savedIds.size

    LazyColumn(
        state = listState,
        modifier = Modifier.widthIn(max = 680.dp).fillMaxSize().imePadding().testTag("main_list"),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item("heading") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.notebook_eyebrow), color = BrandTerracotta, style = MaterialTheme.typography.labelSmall)
                Text(stringResource(R.string.notebook_title), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
                Text(stringResource(R.string.notebook_intro), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }
        }
        item("summary") {
            Surface(color = OrganicOlive, shape = MaterialTheme.shapes.large) {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(painterResource(R.drawable.ic_book), null, tint = TextCocoa, modifier = Modifier.size(24.dp))
                    Text(
                        pluralStringResource(R.plurals.notebook_saved_count, totalSavedCount, totalSavedCount),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.weight(1f).testTag("notebook_count").semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
        }
        if (offlineStatus != null && savedIds.isNotEmpty()) {
            item("offline") {
                val ready = savedIds.count { offlineStatus[it]?.phase == OfflineRecipePhase.Ready }
                val downloading = offlineStatus.values.any { it.phase == OfflineRecipePhase.Downloading }
                Surface(color = SurfaceBeige, shape = MaterialTheme.shapes.large, modifier = Modifier.testTag("notebook_offline")) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.notebook_offline_count, ready, savedIds.size), style = MaterialTheme.typography.labelLarge, modifier = Modifier.testTag("notebook_offline_count"))
                        Text(stringResource(if (ready == savedIds.size) R.string.notebook_offline_ready_note else R.string.notebook_offline_pending_note), style = MaterialTheme.typography.bodySmall)
                        if (downloading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        TextButton(onClick = if (ready == savedIds.size) onRefreshOffline else onRetryOffline, enabled = !downloading, modifier = Modifier.testTag("notebook_offline_retry")) {
                            Text(stringResource(if (ready == savedIds.size) R.string.notebook_offline_refresh else R.string.notebook_offline_retry))
                        }
                    }
                }
            }
        }
        if (syncStatus != null) {
            item("sync") {
                NotebookSyncPanel(syncStatus, pendingCount, onSync)
            }
        }
        if (savedIds.isNotEmpty() || query.isNotEmpty()) {
            item("search") {
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    label = { Text(stringResource(R.string.notebook_search)) },
                    supportingText = { Text(stringResource(R.string.notebook_search_hint)) },
                    leadingIcon = { Icon(painterResource(R.drawable.ic_search), null) },
                    trailingIcon = if (query.isNotEmpty()) {
                        {
                            IconButton(onClick = { onQueryChange("") }, modifier = Modifier.testTag("notebook_clear_query")) {
                                Icon(painterResource(R.drawable.ic_close), stringResource(R.string.notebook_clear_search))
                            }
                        }
                    } else null,
                    singleLine = true,
                    shape = MaterialTheme.shapes.extraLarge,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                    modifier = Modifier.fillMaxWidth().testTag("notebook_search"),
                )
            }
            if (query.isNotBlank()) {
                item("search_scope") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        notebookScopes.forEach { (scopeOption, labelRes) ->
                            FilterChip(
                                selected = uiState.scope == scopeOption,
                                onClick = {
                                    focus.clearFocus()
                                    onScopeChange(scopeOption)
                                },
                                label = { Text(stringResource(labelRes)) },
                                modifier = Modifier.testTag("notebook_scope_${scopeOption.apiValue}"),
                            )
                        }
                    }
                }
            }
        }
        if (uiState.isFromCache) {
            item("cache_banner") { CacheNoticeBanner() }
        }
        if (uiState.isFromCache && uiState.isIngredientScopeIncomplete && query.isNotBlank()) {
            item("incomplete_ingredient_notice") {
                Surface(
                    color = OrganicPeach,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.testTag("notebook_incomplete_ingredient_notice"),
                ) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.notebook_offline_ingredient_incomplete),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextCocoa,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                        TextButton(onClick = { focus.clearFocus(); onRetry() }, modifier = Modifier.testTag("notebook_retry")) {
                            Text(stringResource(R.string.notebook_retry_search))
                        }
                    }
                }
            }
        }
        if (savedIds.isEmpty()) {
            item("empty") {
                NotebookEmptyPanel(
                    title = stringResource(R.string.notebook_empty),
                    body = stringResource(R.string.notebook_empty_body),
                    action = stringResource(R.string.notebook_action),
                    noMatches = false,
                    onAction = { focus.clearFocus(); onExplore() },
                )
            }
        } else if (uiState.isLoading) {
            item("loading") { InlineLoadingCard(stringResource(R.string.common_loading)) }
        } else if (uiState.error != null) {
            item("error") {
                InlineErrorCard(
                    message = uiState.error.userMessage,
                    onRetry = if (uiState.error.retryable) onRetry else null,
                    retryTag = "notebook_retry",
                )
            }
        } else {
            if (query.isNotBlank()) item("results") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stringResource(R.string.notebook_results, results.size, savedRecipes.size),
                        color = TextSecondary,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.testTag("notebook_results").semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    if (uiState.matchedScope == RecipeSearchScope.Ingredient.apiValue && results.isNotEmpty()) {
                        val noticeRes = if (uiState.scope == RecipeSearchScope.Auto) {
                            R.string.notebook_matched_ingredient_fallback
                        } else {
                            R.string.notebook_matched_ingredient_explicit
                        }
                        Surface(color = OrganicOlive, shape = MaterialTheme.shapes.medium) {
                            Text(
                                text = stringResource(noticeRes),
                                style = MaterialTheme.typography.labelMedium,
                                color = TextCocoa,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                                    .testTag("notebook_ingredient_match_notice")
                                    .semantics { liveRegion = LiveRegionMode.Polite },
                            )
                        }
                    }
                }
            }
            if (results.isEmpty() && savedRecipes.isNotEmpty()) item("no_matches") {
                NotebookEmptyPanel(
                    title = stringResource(R.string.notebook_no_matches),
                    body = stringResource(R.string.notebook_no_matches_body),
                    action = stringResource(R.string.notebook_show_all),
                    noMatches = true,
                    onAction = { focus.clearFocus(); onQueryChange("") },
                )
            }
            items(results, key = { it.id }) { recipe ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                RecipeRow(
                    recipe = recipe,
                    saved = true,
                    onSave = { focus.clearFocus(); onRemove(recipe) },
                    onOpen = { focus.clearFocus(); onOpen(recipe) },
                )
                    if (offlineStatus != null) {
                        val status = offlineStatus[recipe.id]
                        val label = when (status?.phase) {
                            OfflineRecipePhase.Ready -> status.message ?: stringResource(R.string.notebook_offline_ready)
                            OfflineRecipePhase.Downloading -> stringResource(R.string.notebook_offline_downloading)
                            OfflineRecipePhase.Error -> status.message ?: stringResource(R.string.notebook_offline_pending)
                            else -> stringResource(R.string.notebook_offline_pending)
                        }
                        Text(label, style = MaterialTheme.typography.bodySmall, color = TextSecondary, modifier = Modifier.testTag("offline_${recipe.id}"))
                    }
                }
            }
            if (uiState.missingIds.isNotEmpty()) {
                item("missing_recipes") {
                    Surface(color = OrganicPeach, shape = MaterialTheme.shapes.large) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(stringResource(R.string.notebook_missing_recipes), style = MaterialTheme.typography.labelMedium)
                            uiState.missingIds.forEach { missingId ->
                                Row(
                                    Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(missingId, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                    TextButton(onClick = { onRemoveMissingId(missingId) }) {
                                        Text(stringResource(R.string.notebook_remove_missing))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        item("notice") {
            Text(stringResource(if (syncStatus == null) R.string.notebook_local_note else R.string.notebook_sync_note), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
    }
}

@Composable
private fun NotebookSyncPanel(status: NotebookSyncStatus, pendingCount: Int, onSync: () -> Unit) {
    Surface(color = SurfaceBeige, shape = MaterialTheme.shapes.large, modifier = Modifier.testTag("notebook_sync")) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val label = when {
                status.phase == NotebookSyncPhase.Syncing -> stringResource(R.string.notebook_sync_busy)
                status.phase == NotebookSyncPhase.Error -> status.message ?: stringResource(R.string.notebook_sync_error)
                pendingCount > 0 -> stringResource(R.string.notebook_sync_pending, pendingCount)
                status.phase == NotebookSyncPhase.Synced -> stringResource(R.string.notebook_sync_done)
                else -> stringResource(R.string.notebook_sync_waiting)
            }
            Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("notebook_sync_status").semantics { liveRegion = LiveRegionMode.Polite })
            if (pendingCount > 0 && status.phase == NotebookSyncPhase.Error) {
                Text(stringResource(R.string.notebook_sync_pending, pendingCount), style = MaterialTheme.typography.bodySmall)
            }
            TextButton(onClick = onSync, enabled = status.phase != NotebookSyncPhase.Syncing, modifier = Modifier.testTag("notebook_sync_retry")) {
                Text(stringResource(if (status.phase == NotebookSyncPhase.Error) R.string.notebook_sync_retry else R.string.notebook_sync_action))
            }
        }
    }
}

@Composable
private fun NotebookEmptyPanel(title: String, body: String, action: String, noMatches: Boolean, onAction: () -> Unit) {
    Surface(
        color = OrganicPeach,
        shape = MaterialTheme.shapes.extraLarge,
        modifier = Modifier.testTag(if (noMatches) "notebook_no_matches" else "notebook_empty"),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(Modifier.size(72.dp).background(BackgroundCream, CircleShape), contentAlignment = Alignment.Center) {
                Icon(painterResource(if (noMatches) R.drawable.ic_search else R.drawable.ic_book), null, modifier = Modifier.size(32.dp), tint = BrandTerracotta)
            }
            Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = TextSecondary, textAlign = TextAlign.Center)
            BrandPrimaryButton(action, onAction, modifier = Modifier.testTag("notebook_empty_action"), trailingIcon = if (noMatches) null else R.drawable.ic_arrow_right)
        }
    }
}

@Preview(showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun EmptyNotebookPreview() {
    ComNhaLaCanhTheme {
        NotebookScreen(
            uiState = NotebookUiState(),
            savedIds = emptyList(),
            listState = rememberLazyListState(),
            onQueryChange = {},
            onRetry = {},
            onRemove = {},
            onRemoveMissingId = {},
            onOpen = {},
            onExplore = {},
        )
    }
}
