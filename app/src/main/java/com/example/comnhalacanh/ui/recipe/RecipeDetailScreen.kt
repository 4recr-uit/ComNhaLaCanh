package com.example.comnhalacanh.ui.recipe

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.comnhalacanh.R
import com.example.comnhalacanh.domain.model.MacroMetrics
import com.example.comnhalacanh.domain.model.MatchGroup
import com.example.comnhalacanh.domain.model.NutritionEstimate
import com.example.comnhalacanh.domain.model.NutritionStatus
import com.example.comnhalacanh.domain.model.RecipeDetail
import com.example.comnhalacanh.domain.model.RecipeRecommendationMatch
import com.example.comnhalacanh.ui.components.BrandPrimaryButton
import com.example.comnhalacanh.ui.components.CacheNoticeBanner
import com.example.comnhalacanh.ui.components.InlineErrorCard
import com.example.comnhalacanh.ui.components.InlineLoadingCard
import com.example.comnhalacanh.ui.components.RecipeImageBox
import com.example.comnhalacanh.ui.components.categoryLabelRes
import com.example.comnhalacanh.ui.components.difficultyLabelRes
import com.example.comnhalacanh.ui.fridge.formatQuantity
import com.example.comnhalacanh.ui.theme.*
import kotlinx.coroutines.launch

private enum class DetailSection(val label: Int) {
    Ingredients(R.string.detail_ingredients),
    Steps(R.string.detail_steps),
    Tips(R.string.detail_tips),
    Nutrition(R.string.detail_nutrition),
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RecipeDetailScreen(
    uiState: RecipeDetailUiState,
    saved: Boolean,
    hasPantry: Boolean,
    onSave: () -> Unit,
    onServingsChange: (Int) -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    snackbarHost: @Composable () -> Unit = {},
    onAskAi: (servings: Int, recipeTitle: String) -> Unit = { _, _ -> },
) {
    val detail = uiState.detail
    val servings = detail?.selectedServings ?: uiState.selectedServings ?: 2
    val targetServings = uiState.selectedServings ?: servings
    var showTotalNutrition by rememberSaveable(uiState.recipeId) { mutableStateOf(false) }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val name = detail?.title ?: uiState.recipeId
    val saveStatus = stringResource(if (saved) R.string.recipe_saved else R.string.recipe_not_saved)
    BackHandler(onBack = onBack)

    fun goTo(section: DetailSection) {
        if (detail == null) return
        val hasTips = detail.tips.isNotEmpty()
        val baseOffset = 3 + if (uiState.isFromCache) 1 else 0
        val index = when (section) {
            DetailSection.Ingredients -> baseOffset
            DetailSection.Steps -> baseOffset + 1
            DetailSection.Tips -> if (hasTips) baseOffset + 2 else baseOffset + 1
            DetailSection.Nutrition -> baseOffset + (if (hasTips) 3 else 2)
        }
        scope.launch { list.animateScrollToItem(index) }
    }

    Scaffold(
        modifier = Modifier.testTag("recipe_detail"),
        containerColor = BackgroundCream,
        snackbarHost = snackbarHost,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.detail_title), style = MaterialTheme.typography.titleSmall) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("detail_back")) {
                        Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.detail_back))
                    }
                },
                actions = {
                    IconToggleButton(
                        checked = saved,
                        onCheckedChange = { onSave() },
                        modifier = Modifier.testTag("detail_save").semantics { stateDescription = saveStatus },
                    ) {
                        Icon(
                            painterResource(if (saved) R.drawable.ic_check else R.drawable.ic_bookmark),
                            stringResource(if (saved) R.string.recipe_unsave else R.string.recipe_save, name),
                            tint = BrandTerracotta,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BackgroundCream, titleContentColor = TextCocoa),
            )
        },
        bottomBar = {
            if (detail != null) {
                Surface(color = BackgroundCream, shadowElevation = 4.dp) {
                    Box(
                        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        BrandPrimaryButton(
                            stringResource(R.string.detail_view_steps),
                            { goTo(DetailSection.Steps) },
                            modifier = Modifier.widthIn(max = 640.dp).testTag("detail_view_steps"),
                        )
                    }
                }
            }
        },
    ) { insets ->
        Box(Modifier.fillMaxSize().padding(insets), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                state = list,
                modifier = Modifier.widthIn(max = 680.dp).fillMaxSize().testTag("detail_list"),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                when {
                    uiState.isLoading && detail == null -> {
                        item("loading") { InlineLoadingCard(stringResource(R.string.common_loading)) }
                    }
                    uiState.error != null && detail == null -> {
                        item("error") {
                            InlineErrorCard(
                                message = uiState.error.userMessage,
                                onRetry = if (uiState.error.retryable) onRetry else null,
                                retryTag = "detail_retry",
                            )
                        }
                    }
                    detail != null -> {
                        item("hero") { RecipeArtwork(detail) }
                        if (uiState.isFromCache) {
                            item("cache_banner") {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    CacheNoticeBanner()
                                    uiState.offlineWarning?.let { Text(it, style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("detail_offline_warning")) }
                                }
                            }
                        }
                        item("introduction") {
                            val catRes = categoryLabelRes(detail.category)
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(stringResource(R.string.detail_sample), color = BrandTerracotta, style = MaterialTheme.typography.labelSmall)
                                Text(detail.title, style = MaterialTheme.typography.headlineLarge, modifier = Modifier.testTag("detail_name").semantics { heading() })
                                if (catRes != null) {
                                    Text(
                                        stringResource(R.string.detail_category, stringResource(catRes)),
                                        color = TextSecondary,
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                                if (detail.summary.isNotBlank()) {
                                    Text(detail.summary, style = MaterialTheme.typography.bodyLarge)
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (detail.totalMinutes != null && detail.totalMinutes > 0) {
                                        MetadataPill(R.drawable.ic_clock, stringResource(R.string.recipe_time, detail.totalMinutes))
                                    }
                                    MetadataPill(R.drawable.ic_bowl, stringResource(difficultyLabelRes(detail.difficulty)))
                                    MetadataPill(R.drawable.ic_person, stringResource(R.string.detail_serving_count, servings))
                                }
                                Text(
                                    stringResource(if (saved) R.string.detail_saved else R.string.detail_save),
                                    color = TextSecondary,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.testTag("detail_save_status"),
                                )
                            }
                        }
                        item("sections") {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                DetailSection.entries.filter { it != DetailSection.Tips || detail.tips.isNotEmpty() }.forEach { section ->
                                    OutlinedButton(
                                        onClick = { goTo(section) },
                                        modifier = Modifier.sizeIn(minHeight = 48.dp),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                    ) {
                                        Text(stringResource(section.label), style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                        item("ingredients") {
                            val servingDescription = stringResource(R.string.detail_serving_count, servings)
                            val decreaseDescription = stringResource(R.string.detail_decrease_servings)
                            val increaseDescription = stringResource(R.string.detail_increase_servings)
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                SectionHeading(stringResource(R.string.detail_ingredients), "detail_ingredients")
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text(stringResource(R.string.detail_servings_label), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                    OutlinedButton(
                                        onClick = { onServingsChange((targetServings - 1).coerceAtLeast(1)) },
                                        enabled = targetServings > 1,
                                        modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).testTag("detail_servings_decrease").semantics { contentDescription = decreaseDescription },
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                    ) { Text("−", style = MaterialTheme.typography.titleMedium) }
                                    Text(
                                        "$targetServings",
                                        style = MaterialTheme.typography.titleSmall,
                                        modifier = Modifier.testTag("detail_servings_value").semantics { stateDescription = servingDescription },
                                    )
                                    OutlinedButton(
                                        onClick = { onServingsChange((targetServings + 1).coerceAtMost(12)) },
                                        enabled = targetServings < 12,
                                        modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).testTag("detail_servings_increase").semantics { contentDescription = increaseDescription },
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                    ) { Text("+", style = MaterialTheme.typography.titleMedium) }
                                }
                                if (uiState.isRefreshingServings) {
                                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = BrandTerracotta)
                                }
                                Text(stringResource(R.string.detail_default_servings, detail.defaultServings), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                Text(stringResource(R.string.detail_displayed_servings, servings), style = MaterialTheme.typography.labelMedium, modifier = Modifier.testTag("detail_displayed_servings"))
                                if (uiState.error != null) {
                                    InlineErrorCard(uiState.error.userMessage, onRetry = onRetry, retryTag = "detail_retry")
                                }
                                Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.large) {
                                    Column(Modifier.padding(horizontal = 16.dp)) {
                                        detail.ingredients.forEachIndexed { index, ing ->
                                            val qtyText = ing.formatted.ifBlank {
                                                ing.quantity?.let { "${formatQuantity(it)} ${ing.displayUnit}".trim() }
                                                    ?: ing.note.ifBlank { "Vừa đủ" }
                                            }
                                            Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    Text(ing.displayName, style = MaterialTheme.typography.bodyMedium)
                                                    if (ing.quantity != null && ing.note.isNotBlank()) {
                                                        Text(ing.note, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                                    }
                                                }
                                                Text(qtyText, style = MaterialTheme.typography.labelMedium, color = TextSecondary, textAlign = TextAlign.End, modifier = Modifier.weight(0.65f))
                                            }
                                            if (index < detail.ingredients.lastIndex) HorizontalDivider(color = DecorativeOutline)
                                        }
                                    }
                                }
                                if (hasPantry && uiState.pantryMatch != null) {
                                    PantryMatchCard(uiState.pantryMatch)
                                }
                            }
                        }
                        item("steps") {
                            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                SectionHeading(stringResource(R.string.detail_steps), "detail_steps")
                                Text(stringResource(R.string.detail_steps_intro), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                                detail.steps.forEachIndexed { index, step ->
                                    val stepNum = if (step.order > 0) step.order else index + 1
                                    Surface(color = OrganicPeach, shape = MaterialTheme.shapes.large) {
                                        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(stringResource(R.string.detail_step_number, stepNum), color = BrandTerracotta, style = MaterialTheme.typography.labelLarge)
                                            Text(step.instruction, style = MaterialTheme.typography.bodyLarge)
                                            step.imageUrl?.let { url ->
                                                RecipeImageBox(recipeId = detail.id, category = detail.category, imageUrl = url,
                                                    contentDescription = stringResource(R.string.detail_step_number, stepNum),
                                                    modifier = Modifier.fillMaxWidth().height(180.dp).testTag("step_image_${step.id}"))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (detail.tips.isNotEmpty()) {
                            item("tips") {
                                Surface(color = OrganicOlive, shape = MaterialTheme.shapes.large) {
                                    Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                        Icon(painterResource(R.drawable.ic_leaf), null, tint = TextCocoa)
                                        SectionHeading(stringResource(R.string.detail_tips), "detail_tips")
                                        detail.tips.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
                                    }
                                }
                            }
                        }
                        item("nutrition") {
                            NutritionCard(
                                nutrition = detail.nutrition,
                                servings = servings,
                                showTotal = showTotalNutrition,
                                onToggle = { showTotalNutrition = it },
                                onAskAi = { onAskAi(servings, detail.title) },
                            )
                        }
                        if (detail.source.isNotBlank()) {
                            item("source") {
                                Text(
                                    stringResource(R.string.detail_source, detail.source),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                )
                            }
                        }
                    }
                    else -> {
                        item("missing") {
                            Text(stringResource(R.string.detail_missing), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeading(text: String, tag: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, modifier = Modifier.testTag(tag).semantics { heading() })
}

@Composable
private fun PantryMatchCard(match: RecipeRecommendationMatch) {
    val title = when (match.group) {
        MatchGroup.CookNow -> R.string.pantry_ready
        MatchGroup.NeedCheck -> R.string.pantry_check_title
        MatchGroup.NeedMore -> R.string.pantry_missing_title
    }
    Surface(color = SurfaceBeige, shape = MaterialTheme.shapes.large) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(title, match.servings), style = MaterialTheme.typography.titleSmall)
            if (match.missingItems.isNotEmpty()) {
                val missingText = match.missingItems.joinToString { it.formatted.ifBlank { it.displayName } }
                Text(stringResource(R.string.pantry_missing, missingText), style = MaterialTheme.typography.bodyMedium)
            }
            if (match.unknownItems.isNotEmpty()) {
                val checkText = match.unknownItems.joinToString { it.prompt.ifBlank { it.displayName } }
                Text(stringResource(R.string.pantry_check, checkText), style = MaterialTheme.typography.bodyMedium)
            }
            if (match.seasoningNotes.isNotEmpty()) {
                Text(match.seasoningNotes.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NutritionCard(
    nutrition: NutritionEstimate,
    servings: Int,
    showTotal: Boolean,
    onToggle: (Boolean) -> Unit,
    onAskAi: () -> Unit,
) {
    val activeMetrics: MacroMetrics? = if (showTotal) nutrition.total else nutrition.perServing
    var showHelp by rememberSaveable { mutableStateOf(false) }
    var showSeasoningDetail by rememberSaveable { mutableStateOf(false) }
    val helpDescription = stringResource(R.string.nutrition_help)

    val hasAnyCalculated = nutrition.status != NutritionStatus.InsufficientData &&
        (nutrition.total != null || nutrition.perServing != null)
    val isPartial = nutrition.status == NutritionStatus.Partial
    val isMissingMain = nutrition.missingMainCount > 0
    val isSeasoningOrOptionalOnly = hasAnyCalculated && (
        nutrition.seasoningOrOptionalOnly ||
            (nutrition.totalMainCount > 0 && nutrition.calculatedMainCount == 0)
        )

    val headerLabel = when {
        !hasAnyCalculated -> stringResource(R.string.nutrition_status_insufficient)
        isSeasoningOrOptionalOnly -> stringResource(R.string.nutrition_seasoning_only_title)
        isPartial && isMissingMain -> stringResource(R.string.nutrition_status_partial_missing_main)
        isPartial && nutrition.totalLineCount > 0 -> stringResource(
            R.string.nutrition_status_partial,
            nutrition.calculatedLineCount,
            nutrition.totalLineCount,
        )
        isPartial -> nutrition.scopeLabel.ifBlank { stringResource(R.string.nutrition_status_partial_missing_main) }
        else -> stringResource(R.string.nutrition_status_complete)
    }

    val scopeText = if (isPartial && nutrition.totalLineCount > 0) {
        stringResource(
            R.string.nutrition_status_partial,
            nutrition.calculatedLineCount,
            nutrition.totalLineCount,
        )
    } else {
        ""
    }

    Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.large) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionHeading(stringResource(R.string.detail_nutrition), "detail_nutrition")
                Spacer(Modifier.weight(1f))
                IconButton(
                    onClick = { showHelp = true },
                    modifier = Modifier.size(48.dp).testTag("nutrition_help").semantics { contentDescription = helpDescription },
                ) {
                    Text("?", color = BrandTerracotta, style = MaterialTheme.typography.titleMedium)
                }
            }
            Text(
                headerLabel,
                style = MaterialTheme.typography.labelMedium,
                color = BrandTerracotta,
                modifier = Modifier.testTag("nutrition_scope_label"),
            )
            if (nutrition.isUnverifiedCandidate && hasAnyCalculated) {
                Surface(
                    color = OrganicPeach,
                    shape = CircleShape,
                    modifier = Modifier.testTag("nutrition_unverified_badge"),
                ) {
                    Text(
                        nutrition.displayLabel.ifBlank { stringResource(R.string.nutrition_unverified_badge) },
                        style = MaterialTheme.typography.labelSmall,
                        color = BrandTerracotta,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
            when {
                !hasAnyCalculated -> {
                    Text(
                        stringResource(R.string.nutrition_status_insufficient),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        modifier = Modifier.testTag("nutrition_hidden_message"),
                    )
                }
                isSeasoningOrOptionalOnly -> {
                    Text(
                        stringResource(R.string.nutrition_seasoning_only_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        modifier = Modifier.testTag("nutrition_seasoning_only_note"),
                    )
                    if (scopeText.isNotBlank()) {
                        Text(
                            scopeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            modifier = Modifier.testTag("nutrition_partial_scope"),
                        )
                    }
                    OutlinedButton(
                        onClick = { showSeasoningDetail = !showSeasoningDetail },
                        modifier = Modifier.testTag("nutrition_seasoning_detail_toggle").sizeIn(minHeight = 48.dp),
                    ) {
                        Text(
                            stringResource(
                                if (showSeasoningDetail) R.string.nutrition_seasoning_only_toggle_hide
                                else R.string.nutrition_seasoning_only_toggle_show,
                            ),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                    if (showSeasoningDetail && activeMetrics != null) {
                        NutritionServingChips(servings = servings, showTotal = showTotal, onToggle = onToggle, hasPerServing = nutrition.perServing != null, isPartial = isPartial)
                        NutritionMetricsTable(activeMetrics)
                    }
                    Text(
                        stringResource(R.string.nutrition_input_disclaimer),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        modifier = Modifier.testTag("nutrition_input_disclaimer"),
                    )
                }
                else -> {
                    if (isPartial && isMissingMain) {
                        Text(
                            stringResource(
                                R.string.nutrition_missing_main_note,
                                nutrition.missingMainCount,
                                nutrition.totalMainCount,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = BrandTerracotta,
                            modifier = Modifier.testTag("nutrition_missing_main_note"),
                        )
                    }
                    NutritionServingChips(servings = servings, showTotal = showTotal, onToggle = onToggle, hasPerServing = nutrition.perServing != null, isPartial = isPartial)
                    val shownMetrics = activeMetrics ?: nutrition.total
                    if (shownMetrics != null) {
                        NutritionMetricsTable(shownMetrics)
                    }
                    Text(
                        stringResource(R.string.nutrition_input_disclaimer),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        modifier = Modifier.testTag("nutrition_input_disclaimer"),
                    )
                    if (scopeText.isNotBlank()) {
                        Text(
                            scopeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            modifier = Modifier.testTag("nutrition_partial_scope"),
                        )
                    }
                }
            }
            if (nutrition.includedOptionalItems.isNotEmpty()) {
                Text(
                    stringResource(R.string.nutrition_included_optional, nutrition.includedOptionalItems.joinToString()),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    modifier = Modifier.testTag("nutrition_included_optional"),
                )
            }
            if (nutrition.uncalculatedItems.isNotEmpty()) {
                Text(
                    stringResource(R.string.nutrition_uncalculated, nutrition.uncalculatedItems.joinToString()),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    modifier = Modifier.testTag("nutrition_uncalculated"),
                )
            }
            BrandPrimaryButton(stringResource(R.string.nutrition_ask_ai), onAskAi, modifier = Modifier.testTag("detail_ask_ai"))
        }
    }
    if (showHelp) {
        val helpBody = buildString {
            append(stringResource(R.string.nutrition_input_disclaimer))
            if (nutrition.assumptions.isNotEmpty()) {
                append("\n\n")
                nutrition.assumptions.forEach { append("• ").append(it).append('\n') }
            }
            if (nutrition.sources.isNotEmpty()) {
                append("\nNguồn tham khảo:\n")
                nutrition.sources.forEach { src ->
                    append("• ${src.name} (${src.code}, ${src.version})\n")
                }
            }
        }.trim()
        AlertDialog(
            onDismissRequest = { showHelp = false },
            title = { Text(stringResource(R.string.nutrition_help_title)) },
            text = {
                androidx.compose.foundation.text.BasicText(
                    text = helpBody,
                    modifier = Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = { TextButton(onClick = { showHelp = false }) { Text(stringResource(R.string.nutrition_help_close)) } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NutritionServingChips(
    servings: Int,
    showTotal: Boolean,
    onToggle: (Boolean) -> Unit,
    hasPerServing: Boolean,
    isPartial: Boolean = false,
) {
    val onePortionLabel = if (isPartial) {
        stringResource(R.string.nutrition_one_portion_partial)
    } else {
        stringResource(R.string.nutrition_one_portion)
    }
    val wholeDishLabel = if (isPartial) {
        stringResource(R.string.nutrition_whole_dish_partial, servings)
    } else {
        stringResource(R.string.nutrition_whole_dish, servings)
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (hasPerServing) {
            FilterChip(
                selected = !showTotal,
                onClick = { onToggle(false) },
                label = { Text(onePortionLabel) },
                modifier = Modifier.testTag("nutrition_per_serving").sizeIn(minHeight = 48.dp),
            )
        }
        FilterChip(
            selected = showTotal || !hasPerServing,
            onClick = { onToggle(true) },
            label = { Text(wholeDishLabel) },
            modifier = Modifier.testTag("nutrition_total").sizeIn(minHeight = 48.dp),
        )
    }
}

@Composable
private fun NutritionMetricsTable(metrics: MacroMetrics) {
    NutritionValueRow(
        stringResource(R.string.nutrition_energy),
        "${formatQuantity(metrics.kcal)} kcal",
    )
    HorizontalDivider(color = DecorativeOutline)
    NutritionValueRow(
        stringResource(R.string.nutrition_protein),
        "${formatQuantity(metrics.proteinG)} g",
    )
    NutritionValueRow(
        stringResource(R.string.nutrition_carbs),
        "${formatQuantity(metrics.carbsG)} g",
    )
    NutritionValueRow(
        stringResource(R.string.nutrition_fat),
        "${formatQuantity(metrics.fatG)} g",
    )
}

@Composable
private fun NutritionValueRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.End)
    }
}

@Composable
private fun MetadataPill(@DrawableRes icon: Int, label: String) {
    Surface(color = SurfaceBeige, shape = CircleShape) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(painterResource(icon), null, modifier = Modifier.size(18.dp), tint = BrandTerracotta)
            Text(label, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun RecipeArtwork(detail: RecipeDetail) {
    val vegetable = detail.category == "vegetable"
    Surface(color = if (vegetable) OrganicOlive else OrganicPeach, shape = MaterialTheme.shapes.extraLarge) {
        Box(Modifier.fillMaxWidth().height(195.dp).padding(10.dp), contentAlignment = Alignment.Center) {
            RecipeImageBox(
                recipeId = detail.id,
                category = detail.category,
                imageUrl = detail.imageUrl,
                contentDescription = stringResource(R.string.recipe_artwork_description, detail.title),
                modifier = Modifier.size(175.dp),
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun RecipeDetailPreview() {
    ComNhaLaCanhTheme {
        RecipeDetailScreen(
            uiState = RecipeDetailUiState(recipeId = "thit-kho-trung", isLoading = true),
            saved = false,
            hasPantry = false,
            onSave = {},
            onServingsChange = {},
            onRetry = {},
            onBack = {},
        )
    }
}
