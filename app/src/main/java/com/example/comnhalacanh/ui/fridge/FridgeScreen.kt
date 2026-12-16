package com.example.comnhalacanh.ui.fridge

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.example.comnhalacanh.R
import com.example.comnhalacanh.ui.home.normalizeSearch
import com.example.comnhalacanh.ui.components.BrandPrimaryButton
import com.example.comnhalacanh.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FridgeScreen(
    items: List<PantryItem>, servings: Int, maxMinutes: Int,
    onItemsChange: (List<PantryItem>) -> Unit, onServingsChange: (Int) -> Unit,
    onMaxMinutesChange: (Int) -> Unit, onSuggest: () -> Unit, onBack: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val editing = editingId?.let { id -> Ingredients.firstOrNull { it.id == id } }
    BackHandler(onBack = onBack)

    val matches = remember(query) {
        val terms = normalizeSearch(query).split(Regex("\\s+")).filter(String::isNotBlank)
        if (terms.isEmpty()) emptyList() else Ingredients.filter { ingredient ->
            val searchable = normalizeSearch("${ingredient.name} ${ingredient.aliases.joinToString(" ")}")
            terms.all(searchable::contains)
        }.take(6)
    }
    fun editIngredient(ingredient: Ingredient) {
        focusManager.clearFocus()
        keyboard?.hide()
        editingId = ingredient.id
    }

    if (editing != null) {
        IngredientDialog(
            ingredient = editing,
            existing = items.firstOrNull { it.ingredientId == editing.id },
            onDismiss = { editingId = null },
            onSave = { updated ->
                val index = items.indexOfFirst { it.ingredientId == updated.ingredientId }
                onItemsChange(if (index < 0) items + updated else items.toMutableList().apply { set(index, updated) })
                editingId = null
                query = ""
            },
        )
    }

    Scaffold(
        modifier = Modifier.testTag("fridge_screen"),
        containerColor = BackgroundCream,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.fridge_title), style = MaterialTheme.typography.titleSmall) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("fridge_back")) {
                        Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.fridge_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BackgroundCream),
            )
        },
        bottomBar = {
            Surface(color = BackgroundCream, shadowElevation = 4.dp) {
                Box(
                    Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    BrandPrimaryButton(
                        stringResource(R.string.fridge_suggest),
                        onClick = { focusManager.clearFocus(); onSuggest() },
                        modifier = Modifier.widthIn(max = 640.dp).testTag("fridge_suggest"),
                    )
                }
            }
        },
    ) { insets ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(insets).consumeWindowInsets(insets).imePadding().testTag("fridge_content"),
            horizontalAlignment = Alignment.CenterHorizontally,
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item("intro") {
                Text(stringResource(R.string.fridge_intro), style = MaterialTheme.typography.bodyMedium, color = TextSecondary,
                    modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth())
            }
            item("search") {
                OutlinedTextField(
                    query, { query = it }, modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth().testTag("fridge_add_search"),
                    label = { Text(stringResource(R.string.fridge_search_label)) },
                    placeholder = { Text(stringResource(R.string.fridge_search_hint)) },
                    singleLine = true, shape = MaterialTheme.shapes.large,
                    leadingIcon = { Icon(painterResource(R.drawable.ic_search), null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) IconButton(onClick = { query = "" }) {
                            Icon(painterResource(R.drawable.ic_close), stringResource(R.string.fridge_clear_search))
                        }
                    },
                )
            }
            if (query.isBlank()) {
                item("quick_suggestions") {
                    Column(Modifier.widthIn(max = 640.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(stringResource(R.string.fridge_quick_add), style = MaterialTheme.typography.labelMedium)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("pork-belly", "egg", "tomato", "water-spinach", "rau-ngot", "scallion").forEach { id ->
                                val ingredient = Ingredients.first { it.id == id }
                                AssistChip(
                                    onClick = { editIngredient(ingredient) }, label = { Text(ingredient.name) },
                                    modifier = Modifier.testTag("fridge_quick_$id"),
                                )
                            }
                        }
                    }
                }
            } else {
                if (matches.isEmpty()) item {
                    Text(stringResource(R.string.fridge_no_results), color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                }
                items(matches, key = { "option_" + it.id }) { ingredient ->
                    val exists = items.any { it.ingredientId == ingredient.id }
                    OutlinedButton(
                        onClick = { editIngredient(ingredient) },
                        modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth().heightIn(min = 48.dp).testTag("fridge_add_${ingredient.id}"),
                    ) {
                        Text(ingredient.name, modifier = Modifier.weight(1f))
                        Text(stringResource(if (exists) R.string.fridge_edit_short else R.string.fridge_add))
                    }
                }
            }
            if (items.isEmpty()) {
                item("empty") {
                    Surface(color = OrganicPeach, shape = MaterialTheme.shapes.extraLarge) {
                        Column(Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(stringResource(R.string.fridge_empty_title), style = MaterialTheme.typography.titleMedium)
                            Text(stringResource(R.string.fridge_empty_body), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                    }
                }
            } else {
                item("heading") {
                    Text(stringResource(R.string.fridge_items_heading), style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth().semantics { heading() })
                }
                items(items, key = { it.ingredientId }) { pantry ->
                    val ingredient = Ingredients.find { it.id == pantry.ingredientId } ?: return@items
                    val editDescription = stringResource(R.string.fridge_edit, ingredient.name)
                    val deleteDescription = stringResource(R.string.fridge_remove_item, ingredient.name)
                    Surface(color = SurfaceBeige, shape = MaterialTheme.shapes.large) {
                        Row(
                            Modifier.widthIn(max = 640.dp).fillMaxWidth().heightIn(min = 64.dp).padding(start = 16.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
                                Text(ingredient.name.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelLarge)
                                val quantity = pantry.quantity?.let { "${formatQuantity(it)} ${pantry.unit}" }
                                Text(quantity ?: stringResource(R.string.fridge_unknown), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                            TextButton(
                                onClick = { editIngredient(ingredient) },
                                modifier = Modifier.testTag("fridge_edit_${ingredient.id}").semantics { contentDescription = editDescription },
                            ) { Text(stringResource(R.string.fridge_edit_short), color = TextCocoa) }
                            IconButton(
                                onClick = { onItemsChange(items - pantry) },
                                modifier = Modifier.testTag("fridge_delete_${ingredient.id}"),
                            ) { Icon(painterResource(R.drawable.ic_close), deleteDescription, tint = TextSecondary) }
                        }
                    }
                }
            }
            item("servings") {
                Row(Modifier.widthIn(max = 640.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.fridge_servings), style = MaterialTheme.typography.titleSmall)
                        Text(stringResource(R.string.fridge_servings_value, servings), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                    val decrease = stringResource(R.string.fridge_decrease_servings)
                    val increase = stringResource(R.string.fridge_increase_servings)
                    FilledTonalIconButton(
                        onClick = { onServingsChange(servings - 1) }, enabled = servings > 1,
                        modifier = Modifier.testTag("fridge_servings_decrease").semantics { contentDescription = decrease },
                    ) { Text("−", style = MaterialTheme.typography.titleMedium) }
                    Text("$servings", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 10.dp).testTag("fridge_servings_value"))
                    FilledTonalIconButton(
                        onClick = { onServingsChange(servings + 1) }, enabled = servings < 12,
                        modifier = Modifier.testTag("fridge_servings_increase").semantics { contentDescription = increase },
                    ) { Text("+", style = MaterialTheme.typography.titleMedium) }
                }
            }
            item("time") {
                val times = listOf(0, 15, 30, 45, 60)
                val options = times.map { value ->
                    if (value == 0) stringResource(R.string.fridge_unlimited) else stringResource(R.string.fridge_minutes, value)
                }
                ChoiceField(
                    stringResource(R.string.fridge_time), options, options[times.indexOf(maxMinutes).coerceAtLeast(0)],
                    "fridge_time_filter",
                ) { onMaxMinutesChange(times[options.indexOf(it)]) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChoiceField(label: String, choices: List<String>, value: String, tag: String, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value, {}, readOnly = true, label = { Text(label) },
            modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).testTag(tag),
            shape = MaterialTheme.shapes.large, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            choices.forEach { option ->
                DropdownMenuItem(text = { Text(option) }, onClick = { onSelect(option); expanded = false })
            }
        }
    }
}

@Composable
private fun IngredientDialog(ingredient: Ingredient, existing: PantryItem?, onDismiss: () -> Unit, onSave: (PantryItem) -> Unit) {
    var quantity by rememberSaveable(ingredient.id) { mutableStateOf(existing?.quantity?.let(::formatQuantity).orEmpty()) }
    var unit by rememberSaveable(ingredient.id) { mutableStateOf(existing?.unit ?: ingredient.units.first()) }
    var invalid by rememberSaveable { mutableStateOf(false) }
    val format = remember { Regex("[0-9]{0,9}([.,][0-9]{0,2})?") }
    val title = if (existing == null) R.string.fridge_add_new else R.string.fridge_edit
    fun save() {
        val parsed = quantity.replace(',', '.').toDoubleOrNull()
        invalid = quantity.isNotEmpty() && (!format.matches(quantity) || parsed == null || parsed <= 0.0)
        if (!invalid) onSave(PantryItem(ingredient.id, parsed, unit))
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(title, ingredient.name), style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    quantity, { quantity = it; invalid = false },
                    modifier = Modifier.fillMaxWidth().testTag("fridge_quantity"),
                    label = { Text(stringResource(R.string.fridge_quantity)) },
                    placeholder = { Text(stringResource(R.string.fridge_quantity_hint)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, isError = invalid,
                    supportingText = { Text(stringResource(if (invalid) R.string.fridge_invalid_quantity else R.string.fridge_optional)) },
                    shape = MaterialTheme.shapes.large,
                )
                ChoiceField(stringResource(R.string.fridge_unit), ingredient.units, unit, "fridge_unit") { unit = it }
            }
        },
        confirmButton = {
            TextButton(onClick = ::save, modifier = Modifier.testTag("fridge_save")) { Text(stringResource(R.string.fridge_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.fridge_cancel)) } },
    )
}
