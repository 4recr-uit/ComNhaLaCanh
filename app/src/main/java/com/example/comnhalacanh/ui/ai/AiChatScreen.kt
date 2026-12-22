package com.example.comnhalacanh.ui.ai

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.comnhalacanh.R
import com.example.comnhalacanh.data.GuestKitchen
import com.example.comnhalacanh.domain.model.AppErrorKind
import com.example.comnhalacanh.domain.model.NutritionStatus
import com.example.comnhalacanh.domain.model.RecipeSummary
import com.example.comnhalacanh.ui.components.RecipeRow
import com.example.comnhalacanh.ui.fridge.formatQuantity
import com.example.comnhalacanh.ui.theme.*

private fun itemCount(turn: ChatTurn): Int =
    2 + if (turn.status == ChatTurnStatus.Complete) turn.recipes.distinctBy { it.id }.size else 0

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiChatScreen(
    uiState: ChatUiState,
    listState: LazyListState,
    savedIds: List<String>,
    onDraftChange: (String) -> Unit,
    onSend: (String) -> Unit,
    onRetry: (Int) -> Unit,
    onReset: () -> Unit,
    onSave: (RecipeSummary) -> Unit,
    onOpen: (RecipeSummary) -> Unit,
    onBack: () -> Unit,
    onExplore: () -> Unit,
    kitchen: GuestKitchen = GuestKitchen(),
    onClearRecipe: () -> Unit = {},
    onSelectRecipe: (RecipeSummary) -> Unit = {},
) {
    val focus = LocalFocusManager.current
    val inputFocus = remember { FocusRequester() }
    var input by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(uiState.draft, TextRange(uiState.draft.length)))
    }
    LaunchedEffect(uiState.draft) {
        if (input.text != uiState.draft) {
            input = TextFieldValue(uiState.draft, TextRange(uiState.draft.length))
        }
    }
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    var lastScrolledEvent by rememberSaveable { mutableStateOf("") }
    val last = uiState.turns.lastOrNull()
    val event = "${last?.id}:${last?.status}:${last?.turnId}"
    LaunchedEffect(event) {
        if (last == null && lastScrolledEvent != event) listState.scrollToItem(0)
        if (last != null && lastScrolledEvent != event) {
            val preceding = uiState.turns.dropLast(1).sumOf(::itemCount)
            listState.scrollToItem(preceding + 1)
        }
        lastScrolledEvent = event
    }

    fun submit(prompt: String = uiState.draft) {
        focus.clearFocus()
        onSend(prompt)
    }

    Column(Modifier.widthIn(max = 680.dp).fillMaxSize().imePadding().testTag("ai_chat")) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { focus.clearFocus(); onBack() }, modifier = Modifier.testTag("close_ai")) {
                Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.ai_close))
            }
            Text(stringResource(R.string.ai_title), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f).semantics { heading() })
            IconButton(
                onClick = { focus.clearFocus(); confirmReset = true },
                enabled = uiState.turns.isNotEmpty() || uiState.draft.isNotEmpty() || uiState.contextRecipeId != null,
                modifier = Modifier.testTag("ai_new"),
            ) { Icon(painterResource(R.drawable.ic_new_chat), stringResource(R.string.ai_new)) }
        }
        Surface(color = OrganicOlive, modifier = Modifier.fillMaxWidth()) {
            Text(
                stringResource(R.string.ai_demo_badge),
                color = TextCocoa,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp).testTag("ai_demo_badge"),
            )
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth().testTag("ai_messages"),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (uiState.turns.isEmpty() && uiState.contextRecipeId != null) {
                item("context_welcome") {
                    Text(stringResource(R.string.ai_context_intro), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }
            } else if (uiState.turns.isEmpty()) {
                item("welcome") {
                    Surface(color = OrganicPeach, shape = MaterialTheme.shapes.extraLarge) {
                        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(painterResource(R.drawable.ic_sparkles), null, tint = BrandTerracotta, modifier = Modifier.size(32.dp))
                            Text(stringResource(R.string.ai_headline), style = MaterialTheme.typography.headlineMedium)
                            Text(stringResource(R.string.ai_description), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                    }
                }
                item("meal") {
                    val prompt = stringResource(R.string.ai_quick_meal)
                    QuickPrompt(prompt, "ai_quick_meal") { submit(prompt) }
                }
                item("ingredients") {
                    val draft = stringResource(R.string.ai_ingredient_draft)
                    val fromFridge = stringResource(R.string.kitchen_ask_fridge)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        QuickPrompt(stringResource(R.string.ai_quick_ingredients), "ai_quick_ingredients") {
                            if (kitchen.items.isNotEmpty()) submit(fromFridge) else {
                                onDraftChange(draft)
                                input = TextFieldValue(draft, TextRange(draft.length))
                                inputFocus.requestFocus()
                            }
                        }
                        val hint = if (kitchen.items.isEmpty()) stringResource(R.string.ai_ingredient_hint)
                        else stringResource(R.string.kitchen_ask_hint, kitchen.items.size)
                        Text(hint, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
                item("tips") {
                    val prompt = stringResource(R.string.ai_tip_prompt)
                    QuickPrompt(stringResource(R.string.ai_quick_tips), "ai_quick_tips") { submit(prompt) }
                }
                item("notice") {
                    Text(stringResource(R.string.ai_preview_notice), style = MaterialTheme.typography.bodySmall, color = TextSecondary, modifier = Modifier.testTag("ai_preview_notice"))
                }
            }
            uiState.turns.forEach { turn ->
                item("user_${turn.id}") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Surface(color = SurfaceBeige, shape = MaterialTheme.shapes.large, modifier = Modifier.padding(start = 24.dp)) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(stringResource(R.string.ai_you), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                Text(turn.prompt, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.testTag("ai_user_${turn.id}"))
                            }
                        }
                    }
                }
                item("reply_${turn.id}") {
                    // While text streams in, no polite live region: TalkBack would re-read on every chunk.
                    val streaming = turn.status == ChatTurnStatus.Pending && turn.replyText.isNotBlank()
                    Column(
                        Modifier.fillMaxWidth().testTag("ai_reply_${turn.id}").semantics { if (!streaming) liveRegion = LiveRegionMode.Polite },
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(stringResource(R.string.ai_assistant), color = BrandTerracotta, style = MaterialTheme.typography.labelSmall)
                        when (turn.status) {
                            ChatTurnStatus.Pending -> {
                                if (streaming) {
                                    Text(turn.replyText, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.testTag("ai_streaming_text"))
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.testTag("ai_loading"),
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = BrandTerracotta)
                                    Text(stringResource(R.string.ai_replying), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                }
                            }
                            ChatTurnStatus.Unavailable -> {
                                val err = turn.error
                                val message = when (err?.kind) {
                                    AppErrorKind.Offline -> stringResource(R.string.ai_error_offline)
                                    AppErrorKind.Timeout -> stringResource(R.string.ai_error_timeout)
                                    AppErrorKind.RateLimited -> {
                                        val wait = err.retryAfterSeconds
                                        if (wait != null && wait > 0) {
                                            stringResource(R.string.ai_error_rate_limited_seconds, wait)
                                        } else {
                                            stringResource(R.string.ai_error_rate_limited)
                                        }
                                    }
                                    AppErrorKind.AiServiceUnavailable -> stringResource(R.string.ai_unavailable)
                                    AppErrorKind.ServiceUnavailable -> stringResource(R.string.ai_error_service_unavailable)
                                    else -> err?.userMessage?.takeIf { it.isNotBlank() } ?: stringResource(R.string.ai_error_generic)
                                }
                                Surface(color = OrganicPeach, shape = MaterialTheme.shapes.large) {
                                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text(message, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("ai_error_message"))
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            if (turn.id == last?.id && (err == null || err.retryable)) {
                                                OutlinedButton(
                                                    onClick = { onRetry(turn.id) },
                                                    modifier = Modifier.testTag("ai_retry"),
                                                ) {
                                                    Text(stringResource(R.string.ai_retry))
                                                }
                                            }
                                            TextButton(
                                                onClick = { focus.clearFocus(); onExplore() },
                                                modifier = Modifier.testTag("ai_explore_recipes"),
                                            ) {
                                                Text(stringResource(R.string.ai_explore_recipes))
                                            }
                                            if (uiState.contextRecipeId != null) {
                                                TextButton(
                                                    onClick = { focus.clearFocus(); onBack() },
                                                    modifier = Modifier.testTag("ai_back_to_recipe"),
                                                ) {
                                                    Text(stringResource(R.string.ai_back_to_recipe))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            ChatTurnStatus.Complete -> {
                                Text(turn.replyText, style = MaterialTheme.typography.bodyLarge)
                                turn.calculation?.let { calc ->
                                    Surface(color = SurfaceBeige, shape = MaterialTheme.shapes.large) {
                                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            if (calc.reason.isNotBlank()) {
                                                Text(calc.reason, style = MaterialTheme.typography.bodyMedium)
                                            }
                                            if (calc.missingItems.isNotEmpty()) {
                                                val missingText = calc.missingItems.joinToString { it.formatted.ifBlank { it.displayName } }
                                                Text(stringResource(R.string.pantry_missing, missingText), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                            }
                                        }
                                    }
                                }
                                turn.nutrition?.let { est ->
                                    val hasAnyCalculated = est.status != NutritionStatus.InsufficientData &&
                                        (est.total != null || est.perServing != null)
                                    val isPartial = est.status == NutritionStatus.Partial
                                    val isMissingMain = est.missingMainCount > 0
                                    val isSeasoningOrOptionalOnly = hasAnyCalculated && (
                                        est.seasoningOrOptionalOnly ||
                                            (est.totalMainCount > 0 && est.calculatedMainCount == 0)
                                        )
                                    val scopeLine = when {
                                        est.totalLineCount > 0 && isPartial ->
                                            stringResource(R.string.nutrition_status_partial, est.calculatedLineCount, est.totalLineCount)
                                        est.scopeLabel.isNotBlank() -> est.scopeLabel
                                        !hasAnyCalculated -> stringResource(R.string.nutrition_status_insufficient)
                                        else -> ""
                                    }
                                    val badgeText = if (est.isUnverifiedCandidate && hasAnyCalculated) {
                                        est.displayLabel.ifBlank { stringResource(R.string.nutrition_unverified_badge) }
                                    } else {
                                        ""
                                    }
                                    val bodyLine = when {
                                        !hasAnyCalculated -> stringResource(R.string.nutrition_status_insufficient)
                                        isSeasoningOrOptionalOnly -> stringResource(R.string.nutrition_seasoning_only_note)
                                        est.perServing != null -> {
                                            val per = est.perServing
                                            val prefix = if (isPartial) "Đã tính / khẩu phần" else "Dinh dưỡng 1 phần"
                                            "$prefix: ${formatQuantity(per.kcal)} kcal · Đạm ${formatQuantity(per.proteinG)} g · Carb ${formatQuantity(per.carbsG)} g · Béo ${formatQuantity(per.fatG)} g"
                                        }
                                        else -> est.message
                                    }
                                    if (bodyLine.isNotBlank() || scopeLine.isNotBlank() || badgeText.isNotBlank()) {
                                        Surface(color = OrganicOlive, shape = MaterialTheme.shapes.large) {
                                            Column(
                                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                if (badgeText.isNotBlank()) {
                                                    Text(
                                                        text = badgeText,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = BrandTerracotta,
                                                    )
                                                }
                                                if (scopeLine.isNotBlank()) {
                                                    Text(
                                                        text = scopeLine,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = TextSecondary,
                                                    )
                                                }
                                                if (isPartial && isMissingMain && !isSeasoningOrOptionalOnly) {
                                                    Text(
                                                        text = stringResource(R.string.nutrition_missing_main_note, est.missingMainCount, est.totalMainCount),
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = BrandTerracotta,
                                                    )
                                                }
                                                if (bodyLine.isNotBlank()) {
                                                    Text(
                                                        text = bodyLine,
                                                        style = MaterialTheme.typography.bodySmall,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (turn.status == ChatTurnStatus.Complete) {
                    turn.recipes.distinctBy { it.id }.forEach { recipe ->
                        item("card_${turn.id}_${recipe.id}") {
                            val isSelected = uiState.contextRecipeId == recipe.id
                            Box(Modifier.testTag("ai_recipe_${turn.id}_${recipe.id}")) {
                                RecipeRow(
                                    recipe = recipe,
                                    saved = recipe.id in savedIds,
                                    onSave = { onSave(recipe) },
                                    onOpen = { focus.clearFocus(); onOpen(recipe) },
                                    footer = {
                                        Column(
                                            Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            if (recipe.summary.isNotBlank()) {
                                                Text(
                                                    recipe.summary,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = TextSecondary,
                                                )
                                            }
                                            if (isSelected) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    modifier = Modifier
                                                        .padding(vertical = 4.dp)
                                                        .testTag("ai_selected_recipe_${turn.id}_${recipe.id}"),
                                                ) {
                                                    Icon(
                                                        painterResource(R.drawable.ic_check),
                                                        contentDescription = null,
                                                        tint = BrandTerracotta,
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                    Text(
                                                        stringResource(R.string.ai_context_selected),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = BrandTerracotta,
                                                    )
                                                }
                                            } else {
                                                TextButton(
                                                    onClick = { focus.clearFocus(); onSelectRecipe(recipe) },
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                    modifier = Modifier.testTag("ai_select_recipe_${turn.id}_${recipe.id}"),
                                                ) {
                                                    Text(
                                                        stringResource(R.string.ai_select_recipe),
                                                        style = MaterialTheme.typography.labelSmall,
                                                    )
                                                }
                                            }
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
        HorizontalDivider(color = DecorativeOutline)
        if (uiState.contextRecipeId != null) {
            val title = uiState.contextRecipeTitle ?: uiState.contextRecipeId
            val servings = uiState.contextServings ?: kitchen.servings
            val starter = stringResource(R.string.kitchen_ask, title, servings)
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp).testTag("ai_recipe_context"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.kitchen_ai_context, title, servings),
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = {
                        if (uiState.draft == starter) onDraftChange("")
                        onClearRecipe()
                    },
                    modifier = Modifier.testTag("ai_context_clear"),
                ) { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.kitchen_ai_remove)) }
            }
        }
        if (uiState.full) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
                Text(stringResource(R.string.ai_limit), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                TextButton(onClick = { confirmReset = true }) { Text(stringResource(R.string.ai_new)) }
            }
        } else {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = {
                        input = it.copy(text = it.text.take(ChatUiState.MAX_LENGTH))
                        onDraftChange(input.text)
                    },
                    label = { Text(stringResource(R.string.ai_input)) },
                    minLines = 1,
                    maxLines = 3,
                    shape = MaterialTheme.shapes.large,
                    supportingText = if (uiState.draft.isNotEmpty()) {
                        { Text(stringResource(R.string.ai_character_count, uiState.draft.length, ChatUiState.MAX_LENGTH), style = MaterialTheme.typography.bodySmall) }
                    } else null,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { submit() }),
                    modifier = Modifier.weight(1f).focusRequester(inputFocus).testTag("ai_input"),
                )
                FilledIconButton(
                    onClick = { submit() },
                    enabled = uiState.canSend,
                    modifier = Modifier.size(48.dp).testTag("ai_send"),
                ) {
                    Icon(painterResource(R.drawable.ic_arrow_right), stringResource(R.string.ai_send))
                }
            }
        }
    }
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text(stringResource(R.string.ai_reset_title)) },
            text = { Text(stringResource(R.string.ai_reset_body)) },
            confirmButton = {
                TextButton(
                    onClick = { onReset(); onClearRecipe(); confirmReset = false },
                    modifier = Modifier.testTag("ai_reset_confirm"),
                ) { Text(stringResource(R.string.ai_reset_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) { Text(stringResource(R.string.ai_reset_cancel)) }
            },
        )
    }
}

@Composable
private fun QuickPrompt(text: String, tag: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        contentPadding = PaddingValues(16.dp),
        modifier = Modifier.fillMaxWidth().testTag(tag),
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(12.dp))
        Icon(painterResource(R.drawable.ic_arrow_right), null, modifier = Modifier.size(20.dp))
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 740)
@Composable
private fun AiWelcomePreview() {
    ComNhaLaCanhTheme {
        Surface(color = BackgroundCream) {
            AiChatScreen(
                uiState = ChatUiState(),
                listState = rememberLazyListState(),
                savedIds = emptyList(),
                onDraftChange = {},
                onSend = {},
                onRetry = {},
                onReset = {},
                onSave = {},
                onOpen = {},
                onBack = {},
                onExplore = {},
            )
        }
    }
}
