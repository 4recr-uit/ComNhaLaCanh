package com.example.comnhalacanh.ui.home

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.comnhalacanh.R
import com.example.comnhalacanh.ui.components.BrandPrimaryButton
import com.example.comnhalacanh.ui.components.RecipeRow
import com.example.comnhalacanh.ui.discover.DiscoverScreen
import com.example.comnhalacanh.ui.discover.RecipeFilters
import com.example.comnhalacanh.ui.notebook.NotebookScreen
import com.example.comnhalacanh.ui.recipe.RecipeDetailScreen
import com.example.comnhalacanh.ui.theme.*

private enum class MainTab(@param:StringRes val label: Int, @param:DrawableRes val icon: Int) {
    Home(R.string.nav_home, R.drawable.ic_home),
    Discover(R.string.nav_discover, R.drawable.ic_search),
    Notebook(R.string.nav_notebook, R.drawable.ic_book),
    Profile(R.string.nav_profile, R.drawable.ic_person),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MainScreen(onSignIn: () -> Unit = {}) {
    var tab by rememberSaveable { mutableStateOf(MainTab.Home) }
    // Prototype state survives configuration changes, but is not durable account storage.
    var savedIds by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    var tastes by rememberSaveable { mutableStateOf<List<Int>>(emptyList()) }
    var tasteEditor by remember { mutableStateOf(false) }
    var selectedRecipeId by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedRecipe = HomeRecipes.find { it.id == selectedRecipeId }
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableIntStateOf(R.string.discover_all) }
    var maxMinutes by rememberSaveable { mutableIntStateOf(0) }
    var savedOnly by rememberSaveable { mutableStateOf(false) }
    var quickestFirst by rememberSaveable { mutableStateOf(false) }
    var notebookQuery by rememberSaveable { mutableStateOf("") }
    var pendingUndoIds by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    val snackbar = remember { SnackbarHostState() }
    val homeList = rememberLazyListState()
    val discoverList = rememberLazyListState()
    val notebookList = rememberLazyListState()
    val profileList = rememberLazyListState()
    BackHandler(enabled = tab != MainTab.Home && !tasteEditor && selectedRecipe == null) { tab = MainTab.Home }

    fun toggleSaved(recipe: HomeRecipe) {
        savedIds = if (recipe.id in savedIds) savedIds - recipe.id else savedIds + recipe.id
        // A later explicit action on this recipe takes precedence over an older undo.
        pendingUndoIds = pendingUndoIds - recipe.id
    }

    fun removeFromNotebook(recipe: HomeRecipe) {
        if (recipe.id in savedIds) {
            savedIds = savedIds - recipe.id
            pendingUndoIds = (pendingUndoIds + recipe.id).distinct()
        }
    }

    val removedRecipe = HomeRecipes.find { it.id == pendingUndoIds.singleOrNull() }
    val undoMessage = if (removedRecipe != null) stringResource(R.string.notebook_removed, stringResource(removedRecipe.title))
        else pluralStringResource(R.plurals.notebook_removed_count, pendingUndoIds.size, pendingUndoIds.size)
    val undoLabel = stringResource(R.string.notebook_undo)
    LaunchedEffect(pendingUndoIds) {
        val batch = pendingUndoIds
        if (batch.isNotEmpty()) {
            val result = snackbar.showSnackbar(undoMessage, undoLabel, withDismissAction = true, duration = SnackbarDuration.Long)
            if (pendingUndoIds == batch) {
                if (result == SnackbarResult.ActionPerformed) savedIds = (savedIds + batch).distinct()
                pendingUndoIds = emptyList()
            }
        }
    }
    val undoHost: @Composable () -> Unit = {
        SnackbarHost(snackbar, modifier = Modifier.imePadding().testTag("notebook_snackbar")) { data ->
            Snackbar(
                snackbarData = data, actionOnNewLine = true,
                containerColor = TextCocoa, contentColor = BackgroundCream,
                actionColor = BrandHoney, dismissActionContentColor = BackgroundCream,
                shape = MaterialTheme.shapes.large,
            )
        }
    }

    if (selectedRecipe != null) {
        key(selectedRecipe.id) {
            RecipeDetailScreen(
                recipe = selectedRecipe,
                saved = selectedRecipe.id in savedIds,
                onSave = { toggleSaved(selectedRecipe) },
                onBack = { selectedRecipeId = null },
                snackbarHost = undoHost,
            )
        }
        return
    }

    Scaffold(
        containerColor = BackgroundCream,
        snackbarHost = undoHost,
        bottomBar = {
            Surface(color = BackgroundCream, shadowElevation = 6.dp) {
                Row(
                    Modifier.fillMaxWidth().navigationBarsPadding().selectableGroup().padding(horizontal = 8.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    MainTab.entries.forEach { item ->
                        val selected = item == tab
                        val label = stringResource(item.label)
                        Column(
                            Modifier.weight(1f).heightIn(min = 64.dp).clip(MaterialTheme.shapes.medium)
                                .selectable(selected = selected, role = androidx.compose.ui.semantics.Role.Tab, onClick = { tab = item })
                                .testTag("tab_" + item.name).padding(vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                Modifier.size(52.dp, 30.dp).background(if (selected) SurfaceBeige else Color.Transparent, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(painterResource(item.icon), null, tint = if (selected) BrandTerracotta else TextSecondary, modifier = Modifier.size(23.dp))
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(label, style = MaterialTheme.typography.labelSmall, color = if (selected) BrandTerracotta else TextSecondary, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        },
    ) { insets ->
        Box(Modifier.fillMaxSize().padding(insets).consumeWindowInsets(insets), contentAlignment = Alignment.TopCenter) {
            val listState = when (tab) {
                MainTab.Home -> homeList
                MainTab.Discover -> discoverList
                MainTab.Notebook -> notebookList
                MainTab.Profile -> profileList
            }
            if (tab == MainTab.Discover) {
                DiscoverScreen(
                    query = query,
                    filters = RecipeFilters(category, maxMinutes, savedOnly, quickestFirst),
                    savedIds = savedIds,
                    listState = discoverList,
                    onQueryChange = { query = it },
                    onFiltersChange = {
                        category = it.category
                        maxMinutes = it.maxMinutes
                        savedOnly = it.savedOnly
                        quickestFirst = it.quickestFirst
                    },
                    onSave = ::toggleSaved,
                    onOpen = { selectedRecipeId = it.id },
                )
            } else if (tab == MainTab.Notebook) {
                NotebookScreen(
                    query = notebookQuery, savedIds = savedIds, listState = notebookList,
                    onQueryChange = { notebookQuery = it },
                    onRemove = ::removeFromNotebook,
                    onOpen = { selectedRecipeId = it.id },
                    onExplore = {
                        query = ""
                        category = R.string.discover_all
                        maxMinutes = 0
                        savedOnly = false
                        quickestFirst = false
                        tab = MainTab.Discover
                    },
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.widthIn(max = 680.dp).fillMaxSize().testTag("main_list"),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    when (tab) {
                        MainTab.Home -> {
                            item("greeting") {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Surface(onClick = { tab = MainTab.Profile }, shape = CircleShape, color = SurfaceBeige, modifier = Modifier.size(48.dp)) {
                                        Icon(painterResource(R.drawable.ic_person), stringResource(R.string.nav_profile), modifier = Modifier.padding(12.dp), tint = BrandTerracotta)
                                    }
                                    Column {
                                        Text(stringResource(R.string.home_greeting), style = MaterialTheme.typography.titleSmall)
                                        Text(stringResource(R.string.home_question), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                                    }
                                }
                            }
                            item("hero") { HomeHero(onExplore = { tab = MainTab.Discover }) }
                            item("taste") {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    SectionTitle(R.string.home_taste_title, if (tastes.isEmpty()) null else R.string.home_taste_edit) { tasteEditor = true }
                                    if (tastes.isEmpty()) {
                                        Surface(color = SurfaceBeige, shape = MaterialTheme.shapes.large) {
                                            Column(Modifier.padding(16.dp)) {
                                                Text(stringResource(R.string.home_taste_empty), style = MaterialTheme.typography.labelMedium)
                                                Spacer(Modifier.height(4.dp))
                                                Text(stringResource(R.string.home_taste_body), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                                                TextButton(onClick = { tasteEditor = true }, modifier = Modifier.testTag("choose_taste")) {
                                                    Icon(painterResource(R.drawable.ic_leaf), null, modifier = Modifier.size(18.dp))
                                                    Spacer(Modifier.width(8.dp))
                                                    Text(stringResource(R.string.home_taste_action))
                                                }
                                            }
                                        }
                                    } else {
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            tastes.forEach { taste -> SuggestionChip(onClick = { tasteEditor = true }, label = { Text(stringResource(taste)) }) }
                                        }
                                    }
                                }
                            }
                            item("section") {
                                Column {
                                    Text(stringResource(R.string.home_sample_label), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    SectionTitle(R.string.home_suggestions, R.string.home_see_all) { tab = MainTab.Discover }
                                    Text(stringResource(R.string.home_suggestions_body), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                                }
                            }
                            items(HomeRecipes.take(3), key = { it.id }) { recipe ->
                                RecipeRow(recipe, recipe.id in savedIds, { toggleSaved(recipe) }, { selectedRecipeId = recipe.id })
                            }
                            item("note") {
                                Surface(color = OrganicOlive, shape = MaterialTheme.shapes.large) {
                                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(painterResource(R.drawable.ic_leaf), null, tint = TextCocoa)
                                        Text(stringResource(R.string.home_note_title), style = MaterialTheme.typography.headlineSmall)
                                        Text(stringResource(R.string.home_note_body), style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                        MainTab.Discover -> Unit
                        MainTab.Notebook -> Unit
                        MainTab.Profile -> {
                            item { PageTitle(R.string.profile_title, R.string.home_guest) }
                            item {
                                Surface(color = SurfaceBeige, shape = MaterialTheme.shapes.large) {
                                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                        Text(stringResource(R.string.home_guest_body), style = MaterialTheme.typography.bodyLarge)
                                        BrandPrimaryButton(stringResource(R.string.login), onSignIn)
                                    }
                                }
                            }
                            item {
                                SectionTitle(R.string.home_taste_title, R.string.home_taste_edit) { tasteEditor = true }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    tastes.forEach { SuggestionChip(onClick = { tasteEditor = true }, label = { Text(stringResource(it)) }) }
                                }
                            }
                            item { PageTitle(R.string.profile_about, R.string.profile_about_body) }
                            item { Text(stringResource(R.string.profile_local_notice), style = MaterialTheme.typography.bodyMedium, color = TextSecondary) }
                        }
                    }
                }
            }
        }
    }

    if (tasteEditor) {
        var draft by remember { mutableStateOf(tastes.toList()) }
        AlertDialog(
            onDismissRequest = { tasteEditor = false },
            title = { Text(stringResource(R.string.taste_dialog_title)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(stringResource(R.string.taste_dialog_body))
                    Spacer(Modifier.height(12.dp))
                    TasteOptions.forEach { option ->
                        Row(
                            Modifier.fillMaxWidth().toggleable(value = option in draft, role = androidx.compose.ui.semantics.Role.Checkbox, onValueChange = { checked -> draft = if (checked) draft + option else draft - option }).heightIn(min = 48.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = option in draft, onCheckedChange = null, modifier = Modifier.padding(12.dp))
                            Text(stringResource(option), modifier = Modifier.weight(1f))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { tastes = draft.toList(); tasteEditor = false }) { Text(stringResource(R.string.taste_save)) } },
            dismissButton = { TextButton(onClick = { tasteEditor = false }) { Text(stringResource(R.string.taste_cancel)) } },
        )
    }
}

@Composable
private fun HomeHero(onExplore: () -> Unit) {
    Surface(color = OrganicPeach, shape = MaterialTheme.shapes.extraLarge) {
        Column(Modifier.fillMaxWidth().padding(24.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.home_eyebrow), style = MaterialTheme.typography.labelSmall, color = BrandTerracotta)
                    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall)
                }
                Image(painterResource(R.drawable.logo), null, contentScale = ContentScale.Fit, modifier = Modifier.size(96.dp).clip(CircleShape))
            }
            Spacer(Modifier.height(20.dp))
            Text(stringResource(R.string.home_hero_title), style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(10.dp))
            Text(stringResource(R.string.home_hero_body), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            Spacer(Modifier.height(20.dp))
            Button(onClick = onExplore, shape = MaterialTheme.shapes.extraLarge, contentPadding = PaddingValues(20.dp, 14.dp)) {
                Text(stringResource(R.string.home_hero_action), modifier = Modifier.weight(1f, fill = false))
                Spacer(Modifier.width(12.dp))
                Icon(painterResource(R.drawable.ic_arrow_right), null, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun SectionTitle(@StringRes title: Int, @StringRes action: Int?, onAction: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(title), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f).semantics { heading() })
        if (action != null) TextButton(onClick = onAction) { Text(stringResource(action), style = MaterialTheme.typography.labelSmall) }
    }
}

@Composable
private fun PageTitle(@StringRes title: Int, @StringRes subtitle: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(title), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
        Text(stringResource(subtitle), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
    }
}

@Preview(showBackground = true, widthDp = 393, heightDp = 852)
@Preview(name = "Home large text", showBackground = true, widthDp = 320, heightDp = 800, fontScale = 2f)
@Composable
private fun HomePreview() { ComNhaLaCanhTheme { MainScreen() } }
