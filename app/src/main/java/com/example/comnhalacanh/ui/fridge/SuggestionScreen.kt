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
import com.example.comnhalacanh.ui.components.RecipeRow
import com.example.comnhalacanh.ui.home.HomeRecipe
import com.example.comnhalacanh.ui.theme.*

private val MatchStatus.title: Int get() = when (this) {
    MatchStatus.Ready -> R.string.kitchen_ready
    MatchStatus.Check -> R.string.kitchen_check
    MatchStatus.Missing -> R.string.kitchen_missing
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuggestionScreen(
    kitchen: GuestKitchen, suggestions: List<RecipeMatch>, list: LazyListState,
    onSave: (HomeRecipe) -> Unit, onOpen: (HomeRecipe) -> Unit, onBack: () -> Unit,
) {
    val isGeneral = kitchen.items.isEmpty()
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
                state = list, modifier = Modifier.widthIn(max = 680.dp).fillMaxSize().testTag("suggestion_list"),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(R.string.kitchen_samples), style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        if (kitchen.maxMinutes > 0) Text(stringResource(R.string.kitchen_limit, kitchen.maxMinutes), style = MaterialTheme.typography.bodyMedium)
                        if (isGeneral) Text(stringResource(R.string.kitchen_general), style = MaterialTheme.typography.bodyMedium)
                        if (suggestions.isEmpty()) Text(stringResource(R.string.kitchen_no_results))
                        TextButton(onClick = onBack, modifier = Modifier.testTag("edit_fridge")) {
                            Text(stringResource(R.string.kitchen_edit))
                        }
                    }
                }
                if (isGeneral) {
                    items(suggestions, key = { it.recipe.id }) { match ->
                        val recipe = match.recipe
                        RecipeRow(recipe, recipe.id in kitchen.savedIds, { onSave(recipe) }, { onOpen(recipe) })
                    }
                } else {
                    suggestions.groupBy { it.status }.forEach { (status, group) ->
                        item("header_${status.name}") {
                            Text(
                                stringResource(status.title), style = MaterialTheme.typography.headlineSmall,
                                modifier = Modifier.semantics { heading() }.testTag("group_${status.name}"),
                            )
                        }
                        items(group, key = { it.recipe.id }) { match ->
                            val recipe = match.recipe
                            RecipeRow(recipe, recipe.id in kitchen.savedIds, { onSave(recipe) }, { onOpen(recipe) }) {
                                MatchSummary(match, kitchen.servings, compact = false)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MatchSummary(match: RecipeMatch, servings: Int, compact: Boolean) {
    val background = when (match.status) {
        MatchStatus.Ready -> OrganicOlive
        MatchStatus.Check -> SurfaceBeige
        MatchStatus.Missing -> OrganicPeach
    }
    Surface(color = background) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 16.dp).testTag("match_${match.recipe.id}"),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (compact) Text(stringResource(match.status.title), style = MaterialTheme.typography.labelMedium)
            if (match.status == MatchStatus.Ready) {
                Text(stringResource(R.string.kitchen_ready_for, servings), style = MaterialTheme.typography.bodyMedium)
            }
            if (match.missing.isNotEmpty()) {
                val text = if (compact && match.missing.size > 1)
                    stringResource(R.string.kitchen_more, match.missing.first(), match.missing.size - 1)
                else match.missing.joinToString()
                Text(stringResource(R.string.kitchen_shortage, text), style = MaterialTheme.typography.bodyMedium)
            }
            if (match.check.isNotEmpty()) {
                Text(stringResource(R.string.kitchen_verify, match.check.joinToString()), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
