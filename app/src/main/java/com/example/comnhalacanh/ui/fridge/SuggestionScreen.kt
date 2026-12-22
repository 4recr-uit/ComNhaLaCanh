package com.example.comnhalacanh.ui.fridge

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.comnhalacanh.R
import com.example.comnhalacanh.data.GuestKitchen
import com.example.comnhalacanh.domain.model.MatchGroup
import com.example.comnhalacanh.domain.model.RecipeRecommendationMatch
import com.example.comnhalacanh.domain.model.RecipeSummary
import com.example.comnhalacanh.ui.components.CacheNoticeBanner
import com.example.comnhalacanh.ui.components.InlineErrorCard
import com.example.comnhalacanh.ui.components.InlineLoadingCard
import com.example.comnhalacanh.ui.components.RecipeRow
import com.example.comnhalacanh.ui.theme.*

private val MatchGroup.titleRes: Int
    get() = when (this) {
        MatchGroup.CookNow -> R.string.kitchen_ready
        MatchGroup.NeedCheck -> R.string.kitchen_check
        MatchGroup.NeedMore -> R.string.kitchen_missing
    }

private val MatchGroup.tagSuffix: String
    get() = when (this) {
        MatchGroup.CookNow -> "Ready"
        MatchGroup.NeedCheck -> "Check"
        MatchGroup.NeedMore -> "Missing"
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuggestionScreen(
    kitchen: GuestKitchen,
    uiState: SuggestionUiState,
    list: LazyListState,
    onRetry: () -> Unit,
    onSave: (RecipeSummary) -> Unit,
    onOpen: (RecipeSummary) -> Unit,
    onBack: () -> Unit,
    onEdit: () -> Unit,
) {
    BackHandler(onBack = onBack)
    Scaffold(
        containerColor = BackgroundCream,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.kitchen_results, kitchen.servings), style = MaterialTheme.typography.titleSmall) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("suggestions_back")) {
                        Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.fridge_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BackgroundCream),
            )
        },
    ) { insets ->
        Box(Modifier.fillMaxSize().padding(insets), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                state = list,
                modifier = Modifier.widthIn(max = 680.dp).fillMaxSize().testTag("suggestion_list"),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item("header") {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(R.string.kitchen_samples), style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        if (kitchen.maxMinutes > 0) {
                            Text(stringResource(R.string.kitchen_limit, kitchen.maxMinutes), style = MaterialTheme.typography.bodyMedium)
                        }
                        TextButton(onClick = onEdit, modifier = Modifier.testTag("edit_fridge")) {
                            Text(stringResource(R.string.kitchen_edit))
                        }
                    }
                }

                if (uiState.isFromCache) {
                    item("cache_banner") { CacheNoticeBanner() }
                }

                when {
                    uiState.isLoading -> {
                        item("loading") {
                            InlineLoadingCard(stringResource(R.string.home_loading))
                        }
                    }
                    uiState.error != null -> {
                        item("error") {
                            InlineErrorCard(
                                message = uiState.error.userMessage,
                                onRetry = if (uiState.error.retryable) onRetry else null,
                                retryTag = "suggestion_retry",
                            )
                        }
                    }
                    uiState.result != null -> {
                        val result = uiState.result
                        if (result.filteredOutAll) {
                            item("filtered_out") {
                                Surface(color = OrganicPeach, shape = MaterialTheme.shapes.large) {
                                    Text(
                                        text = result.message.ifBlank { stringResource(R.string.kitchen_no_results) },
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                                    )
                                }
                            }
                        } else if (result.emptyPantry) {
                            item("empty_pantry_msg") {
                                Text(
                                    text = result.message.ifBlank { stringResource(R.string.kitchen_general) },
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                            items(result.generalSuggestions, key = { it.id }) { recipe ->
                                RecipeRow(recipe, recipe.id in kitchen.savedIds, { onSave(recipe) }, { onOpen(recipe) })
                            }
                        } else {
                            val groups = listOf(
                                MatchGroup.CookNow to result.cookNow,
                                MatchGroup.NeedCheck to result.needCheck,
                                MatchGroup.NeedMore to result.needMore,
                            ).filter { it.second.isNotEmpty() }

                            if (groups.isEmpty()) {
                                item("no_results") {
                                    Text(
                                        text = result.message.ifBlank { stringResource(R.string.kitchen_no_results) },
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                            } else {
                                groups.forEach { (group, matches) ->
                                    item("header_${group.name}") {
                                        Text(
                                            stringResource(group.titleRes),
                                            style = MaterialTheme.typography.headlineSmall,
                                            modifier = Modifier.semantics { heading() }.testTag("group_${group.tagSuffix}"),
                                        )
                                    }
                                    items(matches, key = { it.recipe.id }) { match ->
                                        val recipe = match.recipe
                                        RecipeRow(recipe, recipe.id in kitchen.savedIds, { onSave(recipe) }, { onOpen(recipe) }) {
                                            MatchSummary(match, compact = false)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MatchSummary(match: RecipeRecommendationMatch, compact: Boolean) {
    val background = when (match.group) {
        MatchGroup.CookNow -> OrganicOlive
        MatchGroup.NeedCheck -> SurfaceBeige
        MatchGroup.NeedMore -> OrganicPeach
    }
    Surface(color = background) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 16.dp).testTag("match_${match.recipe.id}"),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (compact) {
                Text(stringResource(match.group.titleRes), style = MaterialTheme.typography.labelMedium)
            }
            if (match.group == MatchGroup.CookNow) {
                Text(
                    match.reason.ifBlank { stringResource(R.string.kitchen_ready_for, match.servings) },
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (match.group != MatchGroup.CookNow && match.totalMainCount > 0 && match.matchedMainCount > 0) {
                Text(
                    stringResource(R.string.kitchen_coverage, match.matchedMainCount, match.totalMainCount),
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.testTag("match_coverage_${match.recipe.id}"),
                )
            }
            if (match.missingItems.isNotEmpty()) {
                val labels = match.missingItems.map { item ->
                    item.formatted.ifBlank { item.displayName }
                }
                val text = if (compact && labels.size > 1) {
                    stringResource(R.string.kitchen_more, labels.first(), labels.size - 1)
                } else {
                    labels.joinToString()
                }
                Text(stringResource(R.string.kitchen_shortage, text), style = MaterialTheme.typography.bodyMedium)
            }
            if (match.unknownItems.isNotEmpty()) {
                val prompts = match.unknownItems.map { item ->
                    item.prompt.ifBlank { item.displayName }
                }
                Text(stringResource(R.string.kitchen_verify, prompts.joinToString()), style = MaterialTheme.typography.bodyMedium)
            }
            if (!compact && match.seasoningNotes.isNotEmpty()) {
                Text(match.seasoningNotes.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }
    }
}
