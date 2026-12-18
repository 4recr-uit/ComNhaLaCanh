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
import com.example.comnhalacanh.domain.model.RecipeSummary
import com.example.comnhalacanh.ui.components.BrandPrimaryButton
import com.example.comnhalacanh.ui.components.CacheNoticeBanner
import com.example.comnhalacanh.ui.components.InlineErrorCard
import com.example.comnhalacanh.ui.components.InlineLoadingCard
import com.example.comnhalacanh.ui.components.RecipeRow
import com.example.comnhalacanh.ui.theme.*

@Composable
fun NotebookScreen(
    uiState: NotebookUiState,
    savedIds: List<String>,
    listState: LazyListState,
    onQueryChange: (String) -> Unit,
    onRetry: () -> Unit,
    onRemove: (RecipeSummary) -> Unit,
    onRemoveMissingId: (String) -> Unit,
    onOpen: (RecipeSummary) -> Unit,
    onExplore: () -> Unit,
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
        }
        if (uiState.isFromCache) {
            item("cache_banner") { CacheNoticeBanner() }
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
        } else if (uiState.isLoading && savedRecipes.isEmpty()) {
            item("loading") { InlineLoadingCard(stringResource(R.string.common_loading)) }
        } else if (uiState.error != null && savedRecipes.isEmpty()) {
            item("error") {
                InlineErrorCard(
                    message = uiState.error.userMessage,
                    onRetry = if (uiState.error.retryable) onRetry else null,
                    retryTag = "notebook_retry",
                )
            }
        } else {
            if (query.isNotBlank()) item("results") {
                Text(
                    stringResource(R.string.notebook_results, results.size, savedRecipes.size),
                    color = TextSecondary,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.testTag("notebook_results").semantics { liveRegion = LiveRegionMode.Polite },
                )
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
                RecipeRow(
                    recipe = recipe,
                    saved = true,
                    onSave = { focus.clearFocus(); onRemove(recipe) },
                    onOpen = { focus.clearFocus(); onOpen(recipe) },
                )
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
            Text(stringResource(R.string.notebook_local_note), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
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
