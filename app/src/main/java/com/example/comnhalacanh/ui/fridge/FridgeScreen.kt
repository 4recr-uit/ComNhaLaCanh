package com.example.comnhalacanh.ui.fridge

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.example.comnhalacanh.R
import com.example.comnhalacanh.data.CanonicalIngredientIds
import com.example.comnhalacanh.data.mapper.UnitMapper
import com.example.comnhalacanh.domain.model.IngredientCatalogItem
import com.example.comnhalacanh.ui.components.BrandPrimaryButton
import com.example.comnhalacanh.ui.components.CacheNoticeBanner
import com.example.comnhalacanh.ui.components.InlineErrorCard
import com.example.comnhalacanh.ui.components.InlineLoadingCard
import com.example.comnhalacanh.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FridgeScreen(
    items: List<PantryItem>,
    servings: Int,
    maxMinutes: Int,
    uiState: FridgeUiState,
    onSearchQueryChange: (String) -> Unit,
    onRetrySearch: () -> Unit,
    onItemsChange: (List<PantryItem>) -> Unit,
    onServingsChange: (Int) -> Unit,
    onMaxMinutesChange: (Int) -> Unit,
    onSuggest: () -> Unit,
    onBack: () -> Unit,
) {
    var editingIngredient by remember { mutableStateOf<IngredientCatalogItem?>(null) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var showBasics by rememberSaveable { mutableStateOf(false) }
    var uncheckedBasics by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    val missingBasics = uiState.basicSeasonings.filter { items.indexOfSameIngredient(it.id) < 0 }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    BackHandler(onBack = onBack)

    val resolvedEditing = editingIngredient
        ?: editingId?.let { id ->
            uiState.catalogById[id]
                ?: items.getOrNull(items.indexOfSameIngredient(id))?.let { pantry ->
                    IngredientCatalogItem(
                        id = pantry.ingredientId,
                        name = pantry.displayName ?: pantry.ingredientId,
                        stateLabel = pantry.stateLabel.orEmpty(),
                        defaultUnit = pantry.unit.ifBlank { "g" },
                        supportedUnits = pantry.supportedUnits.ifEmpty {
                            listOfNotNull(pantry.unit.takeIf { it.isNotBlank() }, "g").distinct()
                        },
                    )
                }
        }

    fun editIngredient(ingredient: IngredientCatalogItem) {
        focusManager.clearFocus()
        keyboard?.hide()
        editingIngredient = ingredient
        editingId = ingredient.id
    }

    if (resolvedEditing != null) {
        IngredientDialog(
            ingredient = resolvedEditing,
            existing = items.getOrNull(items.indexOfSameIngredient(resolvedEditing.id)),
            onDismiss = {
                editingIngredient = null
                editingId = null
            },
            onSave = { updated ->
                val index = items.indexOfSameIngredient(updated.ingredientId)
                onItemsChange(
                    if (index < 0) items + updated
                    else items.toMutableList().apply { set(index, updated.copy(ingredientId = items[index].ingredientId)) },
                )
                editingIngredient = null
                editingId = null
                onSearchQueryChange("")
            },
        )
    }

    if (showBasics) {
        BasicSeasoningsDialog(
            missing = missingBasics,
            unchecked = uncheckedBasics,
            onUncheckedChange = { uncheckedBasics = it },
            onDismiss = { showBasics = false },
            onConfirm = { chosen ->
                onItemsChange(items + chosen.map(IngredientCatalogItem::toBasicPantryItem))
                showBasics = false
            },
        )
    }

    Scaffold(
        modifier = Modifier.testTag("fridge_screen"),
        containerColor = BackgroundCream,
        snackbarHost = { SnackbarHost(snackbar) },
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
                Text(
                    stringResource(R.string.fridge_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth(),
                )
            }
            item("search") {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = onSearchQueryChange,
                    modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth().testTag("fridge_add_search"),
                    label = { Text(stringResource(R.string.fridge_search_label)) },
                    placeholder = { Text(stringResource(R.string.fridge_search_hint)) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.large,
                    leadingIcon = { Icon(painterResource(R.drawable.ic_search), null) },
                    trailingIcon = {
                        if (uiState.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(painterResource(R.drawable.ic_close), stringResource(R.string.fridge_clear_search))
                            }
                        }
                    },
                )
            }

            when (val searchState = uiState.searchState) {
                IngredientSearchState.Idle -> {
                    item("quick_suggestions") {
                        Column(Modifier.widthIn(max = 640.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(stringResource(R.string.fridge_quick_add), style = MaterialTheme.typography.labelMedium)
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                uiState.quickAddIngredients.forEach { ingredient ->
                                    AssistChip(
                                        onClick = { editIngredient(ingredient) },
                                        label = { Text(ingredient.name) },
                                        modifier = Modifier.testTag("fridge_quick_${ingredient.id}"),
                                    )
                                }
                            }
                            if (missingBasics.isNotEmpty()) {
                                TextButton(
                                    onClick = {
                                        uncheckedBasics = emptyList()
                                        showBasics = true
                                    },
                                    modifier = Modifier.testTag("fridge_add_basics"),
                                ) { Text(stringResource(R.string.fridge_add_basics)) }
                            }
                        }
                    }
                }
                IngredientSearchState.Searching -> {
                    item("searching") {
                        InlineLoadingCard(
                            message = stringResource(R.string.fridge_searching),
                            modifier = Modifier.widthIn(max = 640.dp),
                        )
                    }
                }
                IngredientSearchState.Empty -> {
                    item("search_empty") {
                        Text(
                            stringResource(R.string.fridge_no_results),
                            color = TextSecondary,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                is IngredientSearchState.Error -> {
                    item("search_error") {
                        InlineErrorCard(
                            message = searchState.error.userMessage,
                            onRetry = if (searchState.error.retryable) onRetrySearch else null,
                            modifier = Modifier.widthIn(max = 640.dp),
                            retryTag = "fridge_search_retry",
                        )
                    }
                }
                is IngredientSearchState.Results -> {
                    if (searchState.isFromCache) {
                        item("search_cache_notice") {
                            CacheNoticeBanner(modifier = Modifier.widthIn(max = 640.dp))
                        }
                    }
                    items(searchState.items, key = { "option_" + it.id }) { ingredient ->
                        val exists = items.indexOfSameIngredient(ingredient.id) >= 0
                        OutlinedButton(
                            onClick = { editIngredient(ingredient) },
                            modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth().heightIn(min = 48.dp).testTag("fridge_add_${ingredient.id}"),
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(ingredient.name)
                                if (ingredient.stateLabel.isNotBlank()) {
                                    Text(
                                        ingredient.stateLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                    )
                                }
                            }
                            Text(stringResource(if (exists) R.string.fridge_edit_short else R.string.fridge_add))
                        }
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
                    Text(
                        stringResource(R.string.fridge_items_heading),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth().semantics { heading() },
                    )
                }
                items(items, key = { it.ingredientId }) { pantry ->
                    val catalogItem = uiState.catalogById[pantry.ingredientId]
                    val displayName = catalogItem?.name ?: pantry.displayName ?: pantry.ingredientId
                    val editDescription = stringResource(R.string.fridge_edit, displayName)
                    val deleteDescription = stringResource(R.string.fridge_remove_item, displayName)
                    val removedMessage = stringResource(R.string.fridge_item_removed, displayName)
                    val undoLabel = stringResource(R.string.notebook_undo)
                    val ingredientForEdit = catalogItem ?: IngredientCatalogItem(
                        id = pantry.ingredientId,
                        name = displayName,
                        stateLabel = pantry.stateLabel.orEmpty(),
                        defaultUnit = pantry.unit.ifBlank { "g" },
                        supportedUnits = pantry.supportedUnits.ifEmpty {
                            listOfNotNull(pantry.unit.takeIf { it.isNotBlank() }, "g").distinct()
                        },
                    )
                    Surface(color = SurfaceBeige, shape = MaterialTheme.shapes.large) {
                        Row(
                            Modifier.widthIn(max = 640.dp).fillMaxWidth().heightIn(min = 64.dp).padding(start = 16.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
                                Text(displayName.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelLarge)
                                val unitLabel = UnitMapper.toDisplayLabel(pantry.unit)
                                val quantityText = pantry.quantity?.let { "${formatQuantity(it)} $unitLabel".trim() }
                                Text(quantityText ?: stringResource(R.string.fridge_unknown), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                            TextButton(
                                onClick = { editIngredient(ingredientForEdit) },
                                modifier = Modifier.testTag("fridge_edit_${pantry.ingredientId}").semantics { contentDescription = editDescription },
                            ) { Text(stringResource(R.string.fridge_edit_short), color = TextCocoa) }
                            IconButton(
                                onClick = {
                                    val previousItems = items
                                    onItemsChange(items - pantry)
                                    scope.launch {
                                        val result = snackbar.showSnackbar(
                                            message = removedMessage,
                                            actionLabel = undoLabel,
                                            withDismissAction = true,
                                        )
                                        if (result == SnackbarResult.ActionPerformed) onItemsChange(previousItems)
                                    }
                                },
                                modifier = Modifier.testTag("fridge_delete_${pantry.ingredientId}"),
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
private fun IngredientDialog(
    ingredient: IngredientCatalogItem,
    existing: PantryItem?,
    onDismiss: () -> Unit,
    onSave: (PantryItem) -> Unit,
) {
    val unitCodes = remember(ingredient.id, existing?.unit) {
        (ingredient.supportedUnits + listOfNotNull(existing?.unit?.takeIf { it.isNotBlank() }))
            .map(UnitMapper::toCanonicalCode)
            .filter(String::isNotBlank)
            .distinct()
            .ifEmpty { listOf("g") }
    }
    var quantity by rememberSaveable(ingredient.id) { mutableStateOf(existing?.quantity?.let(::formatQuantity).orEmpty()) }
    var unitCode by rememberSaveable(ingredient.id) {
        mutableStateOf(
            existing?.unit?.let(UnitMapper::toCanonicalCode)?.takeIf { it in unitCodes }
                ?: ingredient.defaultUnit.takeIf { it in unitCodes }
                ?: unitCodes.first(),
        )
    }
    var invalid by rememberSaveable { mutableStateOf(false) }
    val format = remember { Regex("[0-9]{0,9}([.,][0-9]{0,2})?") }
    val title = if (existing == null) R.string.fridge_add_new else R.string.fridge_edit
    fun save() {
        val parsed = quantity.replace(',', '.').toDoubleOrNull()
        invalid = quantity.isNotEmpty() && (!format.matches(quantity) || parsed == null || parsed <= 0.0)
        if (!invalid) {
            onSave(
                PantryItem(
                    ingredientId = ingredient.id,
                    quantity = parsed,
                    unit = unitCode,
                    displayName = ingredient.name,
                    stateLabel = ingredient.stateLabel.takeIf { it.isNotBlank() },
                    supportedUnits = unitCodes,
                ),
            )
        }
    }
    val unitLabels = unitCodes.map(UnitMapper::toDisplayLabel)
    val selectedUnitLabel = UnitMapper.toDisplayLabel(unitCode)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(title, ingredient.name), style = MaterialTheme.typography.titleMedium)
                if (ingredient.stateLabel.isNotBlank()) {
                    Text(ingredient.stateLabel, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
            }
        },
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
                ChoiceField(stringResource(R.string.fridge_unit), unitLabels, selectedUnitLabel, "fridge_unit") { pickedLabel ->
                    val idx = unitLabels.indexOf(pickedLabel)
                    if (idx >= 0) unitCode = unitCodes[idx]
                }
            }
        },
        confirmButton = {
            TextButton(onClick = ::save, modifier = Modifier.testTag("fridge_save")) { Text(stringResource(R.string.fridge_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.fridge_cancel)) } },
    )
}

/** Exact ingredient ID first, then an equivalent slug/canonical entry. */
private fun List<PantryItem>.indexOfSameIngredient(ingredientId: String): Int {
    val exact = indexOfFirst { it.ingredientId == ingredientId }
    return if (exact >= 0) exact else indexOfFirst { CanonicalIngredientIds.sameIngredient(it.ingredientId, ingredientId) }
}

private fun IngredientCatalogItem.toBasicPantryItem(): PantryItem = PantryItem(
    ingredientId = id,
    quantity = null,
    unit = UnitMapper.toCanonicalCode(defaultUnit),
    displayName = name,
    stateLabel = stateLabel.takeIf { it.isNotBlank() },
    supportedUnits = supportedUnits.map(UnitMapper::toCanonicalCode).filter(String::isNotBlank).distinct()
        .ifEmpty { listOf("g") },
)

@Composable
private fun BasicSeasoningsDialog(
    missing: List<IngredientCatalogItem>,
    unchecked: List<String>,
    onUncheckedChange: (List<String>) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (List<IngredientCatalogItem>) -> Unit,
) {
    val chosen = missing.filter { it.id !in unchecked }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.fridge_basics_title), style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.fridge_basics_body), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                missing.forEach { ingredient ->
                    val checked = ingredient.id !in unchecked
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .toggleable(
                                value = checked,
                                role = Role.Checkbox,
                                onValueChange = { nowChecked ->
                                    onUncheckedChange(if (nowChecked) unchecked - ingredient.id else unchecked + ingredient.id)
                                },
                            )
                            .testTag("basic_${ingredient.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = checked, onCheckedChange = null)
                        Spacer(Modifier.width(8.dp))
                        Text(ingredient.name, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(chosen) },
                enabled = chosen.isNotEmpty(),
                modifier = Modifier.testTag("fridge_basics_confirm"),
            ) { Text(stringResource(R.string.fridge_basics_confirm, chosen.size)) }
        },
        dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.testTag("fridge_cancel")) { Text(stringResource(R.string.fridge_cancel)) } },
    )
}
