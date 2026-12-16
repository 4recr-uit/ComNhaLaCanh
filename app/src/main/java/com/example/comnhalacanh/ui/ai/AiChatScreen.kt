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
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.comnhalacanh.R
import com.example.comnhalacanh.data.GuestKitchen
import com.example.comnhalacanh.ui.components.RecipeRow
import com.example.comnhalacanh.ui.home.HomeRecipe
import com.example.comnhalacanh.ui.home.HomeRecipes
import com.example.comnhalacanh.ui.theme.*

private fun itemCount(turn: AiTurn) = 2 + if (turn.status == AiTurnStatus.Complete) turn.reply.recipeIds.size else 0

@Composable
fun AiChatScreen(
    conversation: AiConversation,
    listState: LazyListState,
    savedIds: List<String>,
    onSave: (HomeRecipe) -> Unit,
    onOpen: (HomeRecipe) -> Unit,
    onBack: () -> Unit,
    kitchen: GuestKitchen = GuestKitchen(),
    contextRecipe: HomeRecipe? = null,
    contextServings: Int = 2,
    onClearRecipe: () -> Unit = {},
) {
    val resources = LocalResources.current
    val focus = LocalFocusManager.current
    val inputFocus = remember { FocusRequester() }
    var input by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(conversation.draft, TextRange(conversation.draft.length)))
    }
    LaunchedEffect(conversation.draft) {
        if (input.text != conversation.draft) {
            input = TextFieldValue(conversation.draft, TextRange(conversation.draft.length))
        }
    }
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    var lastScrolledEvent by rememberSaveable { mutableStateOf("") }
    val last = conversation.turns.lastOrNull()
    val event = "${last?.id}:${last?.status}:${last?.fallback}"
    LaunchedEffect(event) {
        if (last == null && lastScrolledEvent != event) listState.scrollToItem(0)
        if (last != null && lastScrolledEvent != event) {
            val preceding = conversation.turns.dropLast(1).sumOf(::itemCount)
            // Keep the response (including the pending indicator) reachable after long prompts.
            listState.scrollToItem(preceding + 1)
        }
        lastScrolledEvent = event
    }

    fun send(prompt: String = conversation.draft) {
        focus.clearFocus()
        conversation.send(prompt, resources.kitchenDemo(prompt, kitchen, contextRecipe, contextServings))
    }

    Column(Modifier.widthIn(max = 680.dp).fillMaxSize().imePadding().testTag("ai_chat")) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { focus.clearFocus(); onBack() }, modifier = Modifier.testTag("close_ai")) {
                Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.ai_close))
            }
            Text(stringResource(R.string.ai_title), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f).semantics { heading() })
            IconButton(
                onClick = { focus.clearFocus(); confirmReset = true },
                enabled = conversation.turns.isNotEmpty() || conversation.draft.isNotEmpty(),
                modifier = Modifier.testTag("ai_new"),
            ) { Icon(painterResource(R.drawable.ic_new_chat), stringResource(R.string.ai_new)) }
        }
        Surface(color = OrganicOlive, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.ai_demo_badge), color = TextCocoa, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp).testTag("ai_demo_badge"))
        }
        LazyColumn(
            state = listState, modifier = Modifier.weight(1f).fillMaxWidth().testTag("ai_messages"),
            contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (conversation.turns.isEmpty() && contextRecipe != null) {
                item("context_welcome") {
                    Text(stringResource(R.string.ai_context_intro), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }
            } else if (conversation.turns.isEmpty()) {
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
                    QuickPrompt(prompt, "ai_quick_meal") { send(prompt) }
                }
                item("ingredients") {
                    val draft = stringResource(R.string.ai_ingredient_draft)
                    val fromFridge = stringResource(R.string.kitchen_ask_fridge)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        QuickPrompt(stringResource(R.string.ai_quick_ingredients), "ai_quick_ingredients") {
                            if (kitchen.items.isNotEmpty()) send(fromFridge) else {
                                conversation.edit(draft)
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
                    QuickPrompt(stringResource(R.string.ai_quick_tips), "ai_quick_tips") { send(prompt) }
                }
                item("notice") {
                    Text(stringResource(R.string.ai_preview_notice), style = MaterialTheme.typography.bodySmall, color = TextSecondary, modifier = Modifier.testTag("ai_preview_notice"))
                }
            }
            conversation.turns.forEach { turn ->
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
                    Column(
                        Modifier.fillMaxWidth().testTag("ai_reply_${turn.id}").semantics { liveRegion = LiveRegionMode.Polite },
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(stringResource(R.string.ai_assistant), color = BrandTerracotta, style = MaterialTheme.typography.labelSmall)
                        when (turn.status) {
                            AiTurnStatus.Pending -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.testTag("ai_loading")) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = BrandTerracotta)
                                Text(stringResource(R.string.ai_replying), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            }
                            AiTurnStatus.Unavailable -> {
                                Text(stringResource(R.string.ai_unavailable), style = MaterialTheme.typography.bodyMedium)
                                if (turn.id == last?.id) OutlinedButton(onClick = {
                                    conversation.retry(turn.id, resources.kitchenDemo(turn.prompt, kitchen, null, contextServings, retry = true))
                                }, modifier = Modifier.testTag("ai_retry")) {
                                    Text(stringResource(R.string.ai_retry))
                                }
                            }
                            AiTurnStatus.Complete -> {
                                val replyText = when (turn.reply.kind) {
                                    DemoReplyKind.Meal -> R.string.ai_meal_reply
                                    DemoReplyKind.Ingredients -> R.string.ai_ingredients_reply
                                    DemoReplyKind.Tips -> R.string.ai_tips_reply
                                    DemoReplyKind.Unavailable -> R.string.ai_unavailable
                                }
                                Text(turn.reply.text ?: stringResource(replyText), style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }
                if (turn.status == AiTurnStatus.Complete) turn.reply.recipeIds.forEach { id ->
                    val recipe = HomeRecipes.find { it.id == id }
                    if (recipe != null) item("card_${turn.id}_$id") {
                        Box(Modifier.testTag("ai_recipe_${turn.id}_$id")) {
                            RecipeRow(recipe, id in savedIds, { onSave(recipe) }, { focus.clearFocus(); onOpen(recipe) })
                        }
                    }
                }
            }
        }
        HorizontalDivider(color = DecorativeOutline)
        if (contextRecipe != null) {
            val title = stringResource(contextRecipe.title)
            val starter = stringResource(R.string.kitchen_ask, title, contextServings)
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp).testTag("ai_recipe_context"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.kitchen_ai_context, title, contextServings),
                    style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = {
                    if (conversation.draft == starter) conversation.edit("")
                    onClearRecipe()
                }) { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.kitchen_ai_remove)) }
            }
        }
        if (conversation.full) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
                Text(stringResource(R.string.ai_limit), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                TextButton(onClick = { confirmReset = true }) { Text(stringResource(R.string.ai_new)) }
            }
        } else {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedTextField(
                    value = input, onValueChange = {
                        input = it.copy(text = it.text.take(AiConversation.MAX_LENGTH))
                        conversation.edit(input.text)
                    },
                    label = { Text(stringResource(R.string.ai_input)) },
                    minLines = 1, maxLines = 3, shape = MaterialTheme.shapes.large,
                    supportingText = if (conversation.draft.isNotEmpty()) {
                        { Text(stringResource(R.string.ai_character_count, conversation.draft.length, AiConversation.MAX_LENGTH), style = MaterialTheme.typography.bodySmall) }
                    } else null,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { send() }),
                    modifier = Modifier.weight(1f).focusRequester(inputFocus).testTag("ai_input"),
                )
                FilledIconButton(onClick = { send() }, enabled = conversation.canSend, modifier = Modifier.size(48.dp).testTag("ai_send")) {
                    Icon(painterResource(R.drawable.ic_arrow_right), stringResource(R.string.ai_send))
                }
            }
        }
    }
    if (confirmReset) AlertDialog(
        onDismissRequest = { confirmReset = false },
        title = { Text(stringResource(R.string.ai_reset_title)) },
        text = { Text(stringResource(R.string.ai_reset_body)) },
        confirmButton = { TextButton(onClick = { conversation.reset(); onClearRecipe(); confirmReset = false }, modifier = Modifier.testTag("ai_reset_confirm")) { Text(stringResource(R.string.ai_reset_confirm)) } },
        dismissButton = { TextButton(onClick = { confirmReset = false }) { Text(stringResource(R.string.ai_reset_cancel)) } },
    )
}

@Composable
private fun QuickPrompt(text: String, tag: String, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, shape = MaterialTheme.shapes.large, contentPadding = PaddingValues(16.dp), modifier = Modifier.fillMaxWidth().testTag(tag)) {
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
            AiChatScreen(remember { AiConversation() }, rememberLazyListState(), emptyList(), {}, {}, {})
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 740)
@Composable
private fun AiReplyPreview() {
    val state = remember { AiConversation().apply { send("Hôm nay nấu gì?"); finish(pending!!.id) } }
    ComNhaLaCanhTheme {
        Surface(color = BackgroundCream) {
            AiChatScreen(state, rememberLazyListState(), listOf("thit-kho-trung"), {}, {}, {})
        }
    }
}
