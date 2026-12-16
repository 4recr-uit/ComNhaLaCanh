package com.example.comnhalacanh.ui.home

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.comnhalacanh.R
import com.example.comnhalacanh.data.GuestKitchen
import com.example.comnhalacanh.ui.fridge.*
import com.example.comnhalacanh.ui.ai.AiChatScreen
import com.example.comnhalacanh.ui.ai.rememberAiConversation
import com.example.comnhalacanh.ui.components.RecipeRow
import com.example.comnhalacanh.ui.discover.DiscoverScreen
import com.example.comnhalacanh.ui.discover.RecipeFilters
import com.example.comnhalacanh.ui.notebook.NotebookScreen
import com.example.comnhalacanh.ui.profile.ProfileScreen
import com.example.comnhalacanh.ui.profile.TasteEditorScreen
import com.example.comnhalacanh.ui.recipe.RecipeDetailScreen
import com.example.comnhalacanh.ui.recipe.SampleRecipeDetails
import com.example.comnhalacanh.ui.theme.*

private enum class FridgeRoute { Edit, Suggestions }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MainScreen(preferences: android.content.SharedPreferences? = null, onSignIn: () -> Unit = {}) {
    val focus = LocalFocusManager.current
    val resources = LocalResources.current
    var tab by rememberSaveable { mutableStateOf(MainTab.Home) }
    var kitchen by rememberSaveable(stateSaver = GuestKitchen.StateSaver) { mutableStateOf(GuestKitchen.load(preferences)) }
    fun updateKitchen(next: GuestKitchen) {
        kitchen = next
        next.persist(preferences)
    }
    val savedIds = kitchen.savedIds
    val tastes = kitchen.tastes
    var fridge by rememberSaveable { mutableStateOf<FridgeRoute?>(null) }
    val suggestions = remember(kitchen.items, kitchen.servings, kitchen.maxMinutes, tastes) {
        sampleSuggestions(kitchen.items, kitchen.servings, kitchen.maxMinutes, tastes)
    }
    val resultsList = rememberLazyListState()
    var chatRecipeId by rememberSaveable { mutableStateOf<String?>(null) }
    var chatServings by rememberSaveable { mutableIntStateOf(1) }
    var returnToDish by rememberSaveable { mutableStateOf(false) }
    var tasteEditor by rememberSaveable { mutableStateOf(false) }
    var showAi by rememberSaveable { mutableStateOf(false) }
    val conversation = rememberAiConversation()
    val aiScreenState = rememberSaveableStateHolder()
    val aiList = rememberLazyListState()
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
    BackHandler(enabled = tab != MainTab.Home && !tasteEditor && !showAi && selectedRecipe == null) { tab = MainTab.Home }
    fun closeChat() {
        showAi = false
        if (returnToDish) selectedRecipeId = chatRecipeId
        if (chatRecipeId == null) returnToDish = false
    }
    BackHandler(enabled = showAi && selectedRecipe == null, onBack = ::closeChat)

    fun toggleSaved(recipe: HomeRecipe) {
        val current = kitchen.savedIds
        updateKitchen(kitchen.copy(savedIds = if (recipe.id in current) current - recipe.id else current + recipe.id))
        // A later explicit action on this recipe takes precedence over an older undo.
        pendingUndoIds = pendingUndoIds - recipe.id
    }

    fun removeFromNotebook(recipe: HomeRecipe) {
        if (recipe.id in kitchen.savedIds) {
            updateKitchen(kitchen.copy(savedIds = kitchen.savedIds - recipe.id))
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
                if (result == SnackbarResult.ActionPerformed) {
                    updateKitchen(kitchen.copy(savedIds = (kitchen.savedIds + batch).distinct()))
                }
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

    if (tasteEditor) {
        TasteEditorScreen(
            initialValue = tastes,
            onSave = { updateKitchen(kitchen.copy(tastes = it)); tasteEditor = false },
            onBack = { tasteEditor = false },
            snackbarHost = undoHost,
        )
        return
    }

    if (selectedRecipe != null) {
        key(selectedRecipe.id) {
            RecipeDetailScreen(
                recipe = selectedRecipe,
                saved = selectedRecipe.id in savedIds,
                onSave = { toggleSaved(selectedRecipe) },
                onBack = {
                    selectedRecipeId = null
                    if (!showAi) returnToDish = false
                },
                snackbarHost = undoHost,
                pantry = kitchen.items,
                initialServings = when {
                    chatRecipeId == selectedRecipe.id && (showAi || returnToDish) -> chatServings
                    showAi || fridge == FridgeRoute.Suggestions || kitchen.items.isNotEmpty() -> kitchen.servings
                    else -> SampleRecipeDetails[selectedRecipe.id]?.servings ?: 1
                },
                onAskAi = { count ->
                    val previousStarter = HomeRecipes.find { it.id == chatRecipeId }?.let {
                        resources.getString(R.string.kitchen_ask, resources.getString(it.title), chatServings)
                    }
                    returnToDish = returnToDish || !showAi
                    chatRecipeId = selectedRecipe.id
                    chatServings = count
                    if (conversation.draft.isBlank() || conversation.draft == previousStarter) {
                        conversation.edit(resources.getString(R.string.kitchen_ask, resources.getString(selectedRecipe.title), count))
                    }
                    selectedRecipeId = null
                    showAi = true
                },
            )
        }
        return
    }

    if (!showAi && fridge == FridgeRoute.Edit) {
        FridgeScreen(
            items = kitchen.items, servings = kitchen.servings, maxMinutes = kitchen.maxMinutes,
            onItemsChange = { updateKitchen(kitchen.copy(items = it)) },
            onServingsChange = { updateKitchen(kitchen.copy(servings = it)) },
            onMaxMinutesChange = { updateKitchen(kitchen.copy(maxMinutes = it)) },
            onSuggest = {
                resultsList.requestScrollToItem(0)
                fridge = FridgeRoute.Suggestions
            },
            onBack = { fridge = null },
        )
        return
    }
    if (!showAi && fridge == FridgeRoute.Suggestions) {
        SuggestionScreen(kitchen, suggestions, resultsList, ::toggleSaved,
            onOpen = { selectedRecipeId = it.id }, onBack = { fridge = FridgeRoute.Edit })
        return
    }

    Scaffold(
        containerColor = BackgroundCream,
        snackbarHost = undoHost,
        bottomBar = {
            if (!showAi || WindowInsets.ime.getBottom(LocalDensity.current) == 0) {
                MainBottomBar(selectedTab = tab, onSelect = {
                    focus.clearFocus()
                    showAi = false
                    returnToDish = false
                    fridge = null
                    tab = it
                }, onOpenAi = { focus.clearFocus(); showAi = true }, aiSelected = showAi)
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
            if (showAi) {
                aiScreenState.SaveableStateProvider("chat") {
                    AiChatScreen(
                        conversation, aiList, savedIds, ::toggleSaved, { selectedRecipeId = it.id }, ::closeChat,
                        kitchen = kitchen, contextRecipe = HomeRecipes.find { it.id == chatRecipeId },
                        contextServings = chatServings, onClearRecipe = { chatRecipeId = null },
                    )
                }
            } else if (tab == MainTab.Discover) {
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
            } else if (tab == MainTab.Profile) {
                ProfileScreen(tastes, savedIds.size, profileList,
                    onEditTaste = { tasteEditor = true },
                    onNotebook = { tab = MainTab.Notebook },
                    onSignIn = onSignIn,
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
                            item("hero") {
                                HomeHero(kitchen, onFridge = { fridge = FridgeRoute.Edit }, onExplore = { tab = MainTab.Discover })
                            }
                            item("taste") {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    SectionTitle(R.string.home_taste_title, if (tastes.isEmpty) null else R.string.home_taste_edit) { tasteEditor = true }
                                    if (tastes.isEmpty) {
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
                                            tastes.summaryLabels.forEach { taste -> SuggestionChip(onClick = { tasteEditor = true }, label = { Text(stringResource(taste)) }) }
                                        }
                                    }
                                }
                            }
                            item("section") {
                                Column {
                                    val general = kitchen.items.isEmpty()
                                    SectionTitle(if (general) R.string.home_suggestions else R.string.kitchen_matches, R.string.home_see_all) {
                                        if (general) tab = MainTab.Discover else fridge = FridgeRoute.Suggestions
                                    }
                                    Text(stringResource(R.string.kitchen_samples), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                            }
                            if (suggestions.isEmpty()) item {
                                Text(stringResource(R.string.kitchen_no_results), style = MaterialTheme.typography.bodyMedium)
                            }
                            items(suggestions.take(3), key = { it.recipe.id }) { match ->
                                val recipe = match.recipe
                                RecipeRow(recipe, recipe.id in savedIds, { toggleSaved(recipe) }, { selectedRecipeId = recipe.id },
                                    footer = if (kitchen.items.isEmpty()) null else {
                                        { MatchSummary(match, kitchen.servings, compact = true) }
                                    })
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
                        MainTab.Profile -> Unit
                    }
                }
            }
        }
    }

}

@Composable
private fun HomeHero(kitchen: GuestKitchen, onFridge: () -> Unit, onExplore: () -> Unit) {
    val empty = kitchen.items.isEmpty()
    val names = kitchen.items.mapNotNull { item -> Ingredients.find { it.id == item.ingredientId }?.name }
    Surface(color = OrganicPeach, shape = MaterialTheme.shapes.extraLarge) {
        Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.kitchen_home_title), style = MaterialTheme.typography.headlineMedium)
                    Text(
                        if (empty) stringResource(R.string.kitchen_empty)
                        else stringResource(R.string.kitchen_stock, kitchen.items.size, kitchen.servings),
                        style = MaterialTheme.typography.bodyMedium, color = TextSecondary,
                    )
                }
                if (LocalDensity.current.fontScale <= 1.5f) {
                    Image(painterResource(R.drawable.kitchen_fridge), null, modifier = Modifier.fillMaxWidth(0.38f).widthIn(max = 145.dp))
                }
            }
            if (names.isNotEmpty()) {
                val preview = names.take(3).joinToString().replaceFirstChar { it.uppercase() }
                Text(
                    if (names.size > 3) stringResource(R.string.kitchen_more, preview, names.size - 3) else preview,
                    style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 8.dp),
                )
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onFridge, shape = MaterialTheme.shapes.extraLarge, contentPadding = PaddingValues(16.dp, 14.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("open_fridge"),
            ) {
                Text(stringResource(if (empty) R.string.kitchen_add else R.string.kitchen_edit), modifier = Modifier.weight(1f, fill = false))
                Spacer(Modifier.width(12.dp))
                Icon(painterResource(R.drawable.ic_arrow_right), null, modifier = Modifier.size(20.dp))
            }
            TextButton(onClick = onExplore, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text(stringResource(R.string.home_hero_action), color = TextCocoa)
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

@Preview(showBackground = true, widthDp = 393, heightDp = 852)
@Preview(name = "Home large text", showBackground = true, widthDp = 320, heightDp = 800, fontScale = 2f)
@Composable
private fun HomePreview() { ComNhaLaCanhTheme { MainScreen() } }
