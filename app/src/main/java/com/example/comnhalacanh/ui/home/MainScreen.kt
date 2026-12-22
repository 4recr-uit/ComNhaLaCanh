package com.example.comnhalacanh.ui.home

import android.content.SharedPreferences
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.comnhalacanh.R
import com.example.comnhalacanh.data.GuestKitchen
import com.example.comnhalacanh.data.auth.AppFeature
import com.example.comnhalacanh.data.auth.FeatureAccessPolicy
import com.example.comnhalacanh.di.AppContainer
import com.example.comnhalacanh.di.DefaultAppContainer
import com.example.comnhalacanh.domain.model.IngredientCatalogItem
import com.example.comnhalacanh.domain.model.RecipeSummary
import com.example.comnhalacanh.ui.ai.AiChatScreen
import com.example.comnhalacanh.ui.ai.AiEntryRequest
import com.example.comnhalacanh.domain.model.AppErrorKind
import com.example.comnhalacanh.ui.ai.ChatViewModel
import com.example.comnhalacanh.ui.components.CacheNoticeBanner
import com.example.comnhalacanh.ui.components.InlineErrorCard
import com.example.comnhalacanh.ui.components.InlineLoadingCard
import com.example.comnhalacanh.ui.components.RecipeRow
import com.example.comnhalacanh.ui.discover.DiscoverScreen
import com.example.comnhalacanh.ui.discover.DiscoverViewModel
import com.example.comnhalacanh.ui.fridge.FridgeScreen
import com.example.comnhalacanh.ui.fridge.FridgeViewModel
import com.example.comnhalacanh.ui.fridge.MatchSummary
import com.example.comnhalacanh.ui.fridge.SuggestionScreen
import com.example.comnhalacanh.ui.fridge.SuggestionViewModel
import com.example.comnhalacanh.ui.notebook.NotebookScreen
import com.example.comnhalacanh.ui.notebook.NotebookViewModel
import com.example.comnhalacanh.ui.profile.ProfileScreen
import com.example.comnhalacanh.ui.profile.TasteEditorScreen
import com.example.comnhalacanh.ui.recipe.RecipeDetailScreen
import com.example.comnhalacanh.ui.recipe.RecipeDetailViewModel
import com.example.comnhalacanh.ui.theme.*
import com.example.comnhalacanh.ui.update.AppUpdateUiState

private enum class FridgeRoute { Edit, Suggestions }

private inline fun <T : ViewModel> singleVmFactory(crossinline creator: () -> T): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <VM : ViewModel> create(modelClass: Class<VM>): VM = creator() as VM
    }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MainScreen(
    preferences: SharedPreferences? = null,
    container: AppContainer? = null,
    onSignIn: () -> Unit = {},
    user: com.example.comnhalacanh.data.auth.AuthUser? = null,
    onLogout: () -> Unit = {},
    sessionMessage: String? = null,
    updateState: AppUpdateUiState = AppUpdateUiState(),
    onCheckUpdate: () -> Unit = {},
    onStartUpdate: () -> Unit = {},
    onCancelUpdate: () -> Unit = {},
    onOpenInstallPermission: () -> Unit = {},
    onAiSignIn: (AiEntryRequest) -> Unit = { onSignIn() },
    aiEntryRequest: AiEntryRequest? = null,
    onAiEntryConsumed: () -> Unit = {},
    onAiVisibilityChanged: (AiEntryRequest?) -> Unit = {},
) {
    val context = LocalContext.current
    val resolvedContainer = remember(container, preferences, context) {
        container ?: if (preferences != null) {
            DefaultAppContainer(context = context, preferences = preferences)
        } else {
            DefaultAppContainer.getInstance(context)
        }
    }

    val kitchenRepo = resolvedContainer.kitchenRepository
    val kitchen by kitchenRepo.kitchen.collectAsStateWithLifecycle()
    val knownRecipes by resolvedContainer.recipeRepository.knownRecipes.collectAsStateWithLifecycle()
    val savedIds = kitchen.savedIds
    val notebookSync = resolvedContainer.notebookSync
    val notebookSyncStatus = notebookSync?.status?.collectAsStateWithLifecycle()?.value
    val notebookLocal = notebookSync?.local?.state?.collectAsStateWithLifecycle()?.value
    val notebookOffline = resolvedContainer.notebookOffline
    val offlineStatus = notebookOffline?.status?.collectAsStateWithLifecycle()?.value
    val tastes = kitchen.tastes

    val suggestionViewModel: SuggestionViewModel = viewModel(
        factory = singleVmFactory {
            SuggestionViewModel(
                kitchenRepository = kitchenRepo,
                recommendationRepository = resolvedContainer.recommendationRepository,
            )
        },
    )
    val homeViewModel: HomeViewModel = viewModel(
        factory = singleVmFactory {
            HomeViewModel(
                suggestions = suggestionViewModel.uiState,
                onRetry = suggestionViewModel::retry,
                ingredientRepository = resolvedContainer.ingredientRepository,
            )
        },
    )
    val discoverViewModel: DiscoverViewModel = viewModel(
        factory = singleVmFactory {
            DiscoverViewModel(
                recipeRepository = resolvedContainer.recipeRepository,
                kitchenRepository = kitchenRepo,
            )
        },
    )
    val fridgeViewModel: FridgeViewModel = viewModel(
        factory = singleVmFactory {
            FridgeViewModel(
                ingredientRepository = resolvedContainer.ingredientRepository,
                kitchenRepository = kitchenRepo,
            )
        },
    )
    val notebookViewModel: NotebookViewModel = viewModel(
        factory = singleVmFactory {
            NotebookViewModel(
                kitchenRepository = kitchenRepo,
                recipeRepository = resolvedContainer.recipeRepository,
            )
        },
    )
    val chatViewModel: ChatViewModel = viewModel(
        factory = singleVmFactory {
            ChatViewModel(
                chatRepository = resolvedContainer.chatRepository,
                kitchenRepository = kitchenRepo,
            )
        },
    )

    val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
    val discoverState by discoverViewModel.uiState.collectAsStateWithLifecycle()
    val fridgeState by fridgeViewModel.uiState.collectAsStateWithLifecycle()
    val suggestionState by suggestionViewModel.uiState.collectAsStateWithLifecycle()
    val notebookState by notebookViewModel.uiState.collectAsStateWithLifecycle()
    val chatState by chatViewModel.uiState.collectAsStateWithLifecycle()

    val focus = LocalFocusManager.current
    val resources = LocalResources.current
    var tab by rememberSaveable { mutableStateOf(MainTab.Home) }
    var fridge by rememberSaveable { mutableStateOf<FridgeRoute?>(null) }
    var suggestionsFromHome by rememberSaveable { mutableStateOf(false) }
    val resultsList = rememberLazyListState()
    var returnToDish by rememberSaveable { mutableStateOf(false) }
    var tasteEditor by rememberSaveable { mutableStateOf(false) }
    var showAi by rememberSaveable { mutableStateOf(false) }
    val aiScreenState = rememberSaveableStateHolder()
    val aiList = rememberLazyListState()
    var selectedRecipeId by rememberSaveable { mutableStateOf<String?>(null) }
    var detailReturnServings by rememberSaveable { mutableIntStateOf(0) }
    var pendingUndoIds by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    var removedTitles by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    val snackbar = remember { SnackbarHostState() }
    val homeList = rememberLazyListState()
    val discoverList = rememberLazyListState()
    val notebookList = rememberLazyListState()
    val profileList = rememberLazyListState()
    var signInRequest by rememberSaveable(stateSaver = AiEntryRequest.Saver) { mutableStateOf<AiEntryRequest?>(null) }
    val canUseAi = FeatureAccessPolicy.allows(AppFeature.AiChat, user?.id)

    fun openAi(entry: AiEntryRequest) {
        if (entry.recipeId != null) {
            val count = entry.servings ?: kitchen.servings
            val title = entry.recipeTitle.orEmpty()
            val previousStarter = chatState.contextRecipeTitle?.let {
                resources.getString(R.string.kitchen_ask, it, chatState.contextServings ?: count)
            }
            chatViewModel.setRecipeContext(entry.recipeId, title, count)
            if (chatState.draft.isBlank() || chatState.draft == previousStarter) {
                chatViewModel.editDraft(resources.getString(R.string.kitchen_ask, title, count))
            }
            returnToDish = true
            selectedRecipeId = null
            detailReturnServings = 0
        }
        focus.clearFocus()
        showAi = true
    }

    fun requestAi(entry: AiEntryRequest = AiEntryRequest()) {
        focus.clearFocus()
        if (canUseAi) openAi(entry) else signInRequest = entry
    }

    LaunchedEffect(user?.id, aiEntryRequest) {
        if (canUseAi && aiEntryRequest != null) {
            openAi(aiEntryRequest)
            onAiEntryConsumed()
        }
        if (!canUseAi && showAi) { chatViewModel.reset(); showAi = false }
    }
    LaunchedEffect(showAi, chatState.contextRecipeId, chatState.contextRecipeTitle, chatState.contextServings) {
        onAiVisibilityChanged(if (showAi) AiEntryRequest(
            chatState.contextRecipeId, chatState.contextRecipeTitle, chatState.contextServings,
        ) else null)
    }
    val chatError = chatState.turns.lastOrNull()?.error
    LaunchedEffect(chatError) {
        if (chatError?.kind in setOf(AppErrorKind.Unauthenticated, AppErrorKind.Forbidden)) {
            signInRequest = AiEntryRequest(chatState.contextRecipeId, chatState.contextRecipeTitle, chatState.contextServings)
        }
    }
    signInRequest?.let { entry ->
        AlertDialog(
            modifier = Modifier.testTag("ai_sign_in_dialog"),
            onDismissRequest = { signInRequest = null },
            title = { Text(stringResource(R.string.ai_sign_in_title)) },
            text = { Text(stringResource(R.string.ai_sign_in_body)) },
            confirmButton = {
                TextButton(modifier = Modifier.heightIn(min = 48.dp).testTag("ai_sign_in_confirm"), onClick = {
                    signInRequest = null
                    onAiSignIn(entry)
                }) { Text(stringResource(R.string.ai_sign_in_confirm)) }
            },
            dismissButton = {
                TextButton(modifier = Modifier.heightIn(min = 48.dp).testTag("ai_sign_in_dismiss"), onClick = { signInRequest = null }) {
                    Text(stringResource(R.string.ai_sign_in_later))
                }
            },
        )
    }

    BackHandler(enabled = tab != MainTab.Home && !tasteEditor && !showAi && selectedRecipeId == null) {
        tab = MainTab.Home
    }
    fun closeChat() {
        showAi = false
        if (returnToDish && chatState.contextRecipeId != null) {
            detailReturnServings = chatState.contextServings ?: 0
            selectedRecipeId = chatState.contextRecipeId
        }
        if (chatState.contextRecipeId == null) returnToDish = false
    }
    BackHandler(enabled = showAi && selectedRecipeId == null, onBack = ::closeChat)

    fun toggleSaved(recipe: RecipeSummary) {
        kitchenRepo.toggleRecipeSaved(recipe.id)
        pendingUndoIds = pendingUndoIds - recipe.id
    }

    fun removeFromNotebook(recipe: RecipeSummary) {
        if (recipe.id in kitchen.savedIds) {
            kitchenRepo.removeSavedRecipes(listOf(recipe.id))
            removedTitles = removedTitles + (recipe.id to recipe.title)
            pendingUndoIds = (pendingUndoIds + recipe.id).distinct()
        }
    }

    val singleRemovedId = pendingUndoIds.singleOrNull()
    val singleRemovedTitle = singleRemovedId?.let { id ->
        removedTitles[id] ?: knownRecipes[id]?.title
    }
    val undoMessage = if (singleRemovedTitle != null) {
        stringResource(R.string.notebook_removed, singleRemovedTitle)
    } else {
        pluralStringResource(R.plurals.notebook_removed_count, pendingUndoIds.size, pendingUndoIds.size)
    }
    val undoLabel = stringResource(R.string.notebook_undo)
    LaunchedEffect(pendingUndoIds) {
        val batch = pendingUndoIds
        if (batch.isNotEmpty()) {
            val result = snackbar.showSnackbar(undoMessage, undoLabel, withDismissAction = true, duration = SnackbarDuration.Long)
            if (pendingUndoIds == batch) {
                if (result == SnackbarResult.ActionPerformed) {
                    kitchenRepo.restoreSavedRecipes(batch)
                }
                pendingUndoIds = emptyList()
            }
        }
    }
    val undoHost: @Composable () -> Unit = {
        SnackbarHost(snackbar, modifier = Modifier.imePadding().testTag("notebook_snackbar")) { data ->
            Snackbar(
                snackbarData = data,
                actionOnNewLine = true,
                containerColor = TextCocoa,
                contentColor = BackgroundCream,
                actionColor = BrandHoney,
                dismissActionContentColor = BackgroundCream,
                shape = MaterialTheme.shapes.large,
            )
        }
    }

    if (tasteEditor) {
        TasteEditorScreen(
            initialValue = tastes,
            onSave = {
                kitchenRepo.updateTastes(it)
                tasteEditor = false
            },
            onBack = { tasteEditor = false },
            snackbarHost = undoHost,
        )
        return
    }

    val activeRecipeId = selectedRecipeId
    if (activeRecipeId != null) {
        key(activeRecipeId) {
            val initialServingsForDetail = when {
                detailReturnServings > 0 -> detailReturnServings
                chatState.contextRecipeId == activeRecipeId && (showAi || returnToDish) -> chatState.contextServings
                showAi || fridge == FridgeRoute.Suggestions || kitchen.items.isNotEmpty() -> kitchen.servings
                else -> null
            }
            val detailViewModel: RecipeDetailViewModel = viewModel(
                key = "detail_${activeRecipeId}_${initialServingsForDetail ?: 0}",
                factory = singleVmFactory {
                    RecipeDetailViewModel(
                        recipeId = activeRecipeId,
                        initialServings = initialServingsForDetail,
                        recipeRepository = resolvedContainer.recipeRepository,
                        recommendationRepository = resolvedContainer.recommendationRepository,
                        kitchenRepository = kitchenRepo,
                    )
                },
            )
            val detailState by detailViewModel.uiState.collectAsStateWithLifecycle()
            RecipeDetailScreen(
                uiState = detailState,
                saved = activeRecipeId in savedIds,
                hasPantry = kitchen.items.isNotEmpty(),
                onSave = {
                    kitchenRepo.toggleRecipeSaved(activeRecipeId)
                    pendingUndoIds = pendingUndoIds - activeRecipeId
                },
                onServingsChange = detailViewModel::selectServings,
                onRetry = detailViewModel::retry,
                onBack = {
                    selectedRecipeId = null
                    detailReturnServings = 0
                    if (!showAi) returnToDish = false
                },
                snackbarHost = undoHost,
                onAskAi = { count, recipeTitle ->
                    requestAi(AiEntryRequest(activeRecipeId, recipeTitle, count))
                },
            )
        }
        return
    }

    if (!showAi && fridge == FridgeRoute.Edit) {
        FridgeScreen(
            items = kitchen.items,
            servings = kitchen.servings,
            maxMinutes = kitchen.maxMinutes,
            uiState = fridgeState,
            onSearchQueryChange = fridgeViewModel::onSearchQueryChange,
            onRetrySearch = fridgeViewModel::retrySearch,
            onItemsChange = kitchenRepo::updateItems,
            onServingsChange = kitchenRepo::updateServings,
            onMaxMinutesChange = kitchenRepo::updateMaxMinutes,
            onSuggest = {
                resultsList.requestScrollToItem(0)
                suggestionsFromHome = false
                fridge = FridgeRoute.Suggestions
            },
            onBack = { fridge = null },
        )
        return
    }
    if (!showAi && fridge == FridgeRoute.Suggestions) {
        SuggestionScreen(
            kitchen = kitchen,
            uiState = suggestionState,
            list = resultsList,
            onRetry = suggestionViewModel::retry,
            onSave = ::toggleSaved,
            onOpen = { selectedRecipeId = it.id },
            onBack = { fridge = if (suggestionsFromHome) null else FridgeRoute.Edit },
            onEdit = { fridge = FridgeRoute.Edit },
        )
        return
    }

    Scaffold(
        containerColor = BackgroundCream,
        snackbarHost = undoHost,
        bottomBar = {
            if (!showAi || WindowInsets.ime.getBottom(LocalDensity.current) == 0) {
                MainBottomBar(
                    selectedTab = tab,
                    onSelect = {
                        focus.clearFocus()
                        showAi = false
                        returnToDish = false
                        fridge = null
                        tab = it
                    },
                    onOpenAi = { requestAi() },
                    aiSelected = showAi,
                )
            }
        },
    ) { insets ->
        Box(Modifier.fillMaxSize().padding(insets).consumeWindowInsets(insets), contentAlignment = Alignment.TopCenter) {
            if (showAi) {
                aiScreenState.SaveableStateProvider("chat") {
                    AiChatScreen(
                        uiState = chatState,
                        listState = aiList,
                        savedIds = savedIds,
                        onDraftChange = chatViewModel::editDraft,
                        onSend = { prompt ->
                            if (canUseAi) chatViewModel.send(prompt)
                            else signInRequest = AiEntryRequest(chatState.contextRecipeId, chatState.contextRecipeTitle, chatState.contextServings)
                        },
                        onRetry = { id ->
                            if (canUseAi) chatViewModel.retry(id)
                            else signInRequest = AiEntryRequest(chatState.contextRecipeId, chatState.contextRecipeTitle, chatState.contextServings)
                        },
                        onReset = chatViewModel::reset,
                        onSave = ::toggleSaved,
                        onOpen = { selectedRecipeId = it.id },
                        onBack = ::closeChat,
                        onExplore = {
                            showAi = false
                            returnToDish = false
                            tab = MainTab.Discover
                        },
                        kitchen = kitchen,
                        onClearRecipe = chatViewModel::clearRecipeContext,
                        onSelectRecipe = chatViewModel::selectRecipeCard,
                    )
                }
            } else if (tab == MainTab.Discover) {
                DiscoverScreen(
                    uiState = discoverState,
                    savedIds = savedIds,
                    listState = discoverList,
                    onQueryChange = discoverViewModel::onQueryChange,
                    onScopeChange = discoverViewModel::onScopeChange,
                    onFiltersChange = discoverViewModel::onFiltersChange,
                    onDraftFilterChange = discoverViewModel::onDraftFilterChange,
                    onRetry = discoverViewModel::retry,
                    onLoadMore = discoverViewModel::loadNextPage,
                    onSave = ::toggleSaved,
                    onOpen = { selectedRecipeId = it.id },
                )
            } else if (tab == MainTab.Notebook) {
                NotebookScreen(
                    offlineStatus = offlineStatus,
                    onRetryOffline = { notebookOffline?.retry(); notebookViewModel.retry() },
                    onRefreshOffline = { notebookOffline?.refresh() },
                    syncStatus = if (notebookLocal?.storageError == true) com.example.comnhalacanh.data.notebook.NotebookSyncStatus(
                        com.example.comnhalacanh.data.notebook.NotebookSyncPhase.Error,
                        stringResource(R.string.notebook_sync_storage_error),
                    ) else notebookSyncStatus,
                    pendingCount = notebookLocal?.pending?.size ?: 0,
                    onSync = { notebookSync?.retry() },
                    uiState = notebookState,
                    savedIds = savedIds,
                    listState = notebookList,
                    onQueryChange = notebookViewModel::onQueryChange,
                    onScopeChange = notebookViewModel::onScopeChange,
                    onRetry = notebookViewModel::retry,
                    onRemove = ::removeFromNotebook,
                    onRemoveMissingId = { id -> kitchenRepo.removeSavedRecipes(listOf(id)) },
                    onOpen = { selectedRecipeId = it.id },
                    onExplore = {
                        discoverViewModel.onQueryChange("")
                        discoverViewModel.onFiltersChange(com.example.comnhalacanh.ui.discover.RecipeFilters())
                        tab = MainTab.Discover
                    },
                )
            } else if (tab == MainTab.Profile) {
                ProfileScreen(
                    tastes = tastes,
                    savedCount = savedIds.size,
                    listState = profileList,
                    onEditTaste = { tasteEditor = true },
                    onNotebook = { tab = MainTab.Notebook },
                    onSignIn = onSignIn,
                    user = user,
                    onLogout = onLogout,
                    sessionMessage = sessionMessage,
                    updateState = updateState,
                    onCheckUpdate = onCheckUpdate,
                    onStartUpdate = onStartUpdate,
                    onCancelUpdate = onCancelUpdate,
                    onOpenInstallPermission = onOpenInstallPermission,
                )
            } else {
                LazyColumn(
                    state = homeList,
                    modifier = Modifier.widthIn(max = 680.dp).fillMaxSize().testTag("main_list"),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    item("greeting") {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Surface(onClick = { tab = MainTab.Profile }, shape = CircleShape, color = SurfaceBeige, modifier = Modifier.size(40.dp)) {
                                Icon(painterResource(R.drawable.ic_person), stringResource(R.string.nav_profile), modifier = Modifier.padding(10.dp), tint = BrandTerracotta)
                            }
                            Text(stringResource(R.string.home_question), style = MaterialTheme.typography.titleSmall, color = TextCocoa)
                        }
                    }
                    item("hero") {
                        HomeHero(
                            kitchen = kitchen,
                            catalogById = homeState.catalogById,
                            onFridge = { fridge = FridgeRoute.Edit },
                            onSuggest = {
                                resultsList.requestScrollToItem(0)
                                suggestionsFromHome = true
                                fridge = FridgeRoute.Suggestions
                            },
                            onExplore = { tab = MainTab.Discover },
                        )
                    }
                    item("taste") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            SectionTitle(R.string.home_taste_title, R.string.home_taste_edit) { tasteEditor = true }
                            if (tastes.isEmpty) {
                                TextButton(onClick = { tasteEditor = true }, modifier = Modifier.testTag("choose_taste")) {
                                    Icon(painterResource(R.drawable.ic_leaf), null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(stringResource(R.string.home_taste_action))
                                    }
                            } else {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    tastes.summaryLabels.forEach { taste ->
                                        SuggestionChip(onClick = { tasteEditor = true }, label = { Text(stringResource(taste)) })
                                    }
                                }
                            }
                        }
                    }
                    item("section") {
                        Column {
                            val general = kitchen.items.isEmpty()
                            SectionTitle(if (general) R.string.home_suggestions else R.string.kitchen_matches, R.string.home_see_all) {
                                if (general) {
                                    tab = MainTab.Discover
                                } else {
                                    suggestionsFromHome = true
                                    fridge = FridgeRoute.Suggestions
                                }
                            }
                        }
                    }
                    if (homeState.isFromCache) {
                        item("home_cache_banner") { CacheNoticeBanner() }
                    }
                    when {
                        homeState.isLoading && homeState.matches.isEmpty() && homeState.generalSuggestions.isEmpty() -> {
                            item("home_loading") { InlineLoadingCard(stringResource(R.string.home_loading)) }
                        }
                        homeState.error != null && homeState.matches.isEmpty() && homeState.generalSuggestions.isEmpty() -> {
                            item("home_error") {
                                InlineErrorCard(
                                    message = homeState.error!!.userMessage,
                                    onRetry = if (homeState.error!!.retryable) homeViewModel::retry else null,
                                    retryTag = "home_retry",
                                )
                            }
                        }
                        kitchen.items.isEmpty() -> {
                            if (homeState.generalSuggestions.isEmpty()) {
                                item("home_empty") {
                                    Text(
                                        homeState.statusMessage.ifBlank { stringResource(R.string.kitchen_no_results) },
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                            } else {
                                items(homeState.generalSuggestions, key = { it.id }) { recipe ->
                                    RecipeRow(recipe, recipe.id in savedIds, { toggleSaved(recipe) }, { selectedRecipeId = recipe.id })
                                }
                            }
                        }
                        homeState.matches.isEmpty() -> {
                            item("home_no_matches") {
                                Text(
                                    homeState.statusMessage.ifBlank { stringResource(R.string.kitchen_no_results) },
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                        else -> {
                            items(homeState.matches, key = { it.recipe.id }) { match ->
                                val recipe = match.recipe
                                RecipeRow(recipe, recipe.id in savedIds, { toggleSaved(recipe) }, { selectedRecipeId = recipe.id }) {
                                    MatchSummary(match, compact = true)
                                }
                            }
                        }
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
            }
        }
    }
}

@Composable
private fun HomeHero(
    kitchen: GuestKitchen,
    catalogById: Map<String, IngredientCatalogItem>,
    onFridge: () -> Unit,
    onSuggest: () -> Unit,
    onExplore: () -> Unit,
) {
    val empty = kitchen.items.isEmpty()
    val names = kitchen.items.map { item ->
        catalogById[item.ingredientId]?.name ?: item.displayName ?: item.ingredientId
    }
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
            if (empty) {
                Button(
                    onClick = onFridge,
                    shape = MaterialTheme.shapes.extraLarge,
                    contentPadding = PaddingValues(16.dp, 14.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("open_fridge"),
                ) {
                    Text(stringResource(R.string.kitchen_add), modifier = Modifier.weight(1f, fill = false))
                    Spacer(Modifier.width(12.dp))
                    Icon(painterResource(R.drawable.ic_arrow_right), null, modifier = Modifier.size(20.dp))
                }
            } else {
                Button(
                    onClick = onSuggest,
                    shape = MaterialTheme.shapes.extraLarge,
                    contentPadding = PaddingValues(16.dp, 14.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("home_suggest"),
                ) {
                    Text(stringResource(R.string.fridge_suggest), modifier = Modifier.weight(1f, fill = false))
                    Spacer(Modifier.width(12.dp))
                    Icon(painterResource(R.drawable.ic_arrow_right), null, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onFridge,
                    shape = MaterialTheme.shapes.extraLarge,
                    contentPadding = PaddingValues(16.dp, 14.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("open_fridge"),
                ) {
                    Text(stringResource(R.string.kitchen_edit), modifier = Modifier.weight(1f, fill = false))
                    Spacer(Modifier.width(12.dp))
                    Icon(painterResource(R.drawable.ic_arrow_right), null, modifier = Modifier.size(20.dp))
                }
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
@Composable
private fun HomePreview() {
    ComNhaLaCanhTheme { MainScreen() }
}
