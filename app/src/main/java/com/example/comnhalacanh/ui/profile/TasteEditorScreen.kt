package com.example.comnhalacanh.ui.profile

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.comnhalacanh.R
import com.example.comnhalacanh.ui.components.BrandPrimaryButton
import com.example.comnhalacanh.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TasteEditorScreen(
    initialValue: TastePreferences,
    onSave: (TastePreferences) -> Unit,
    onBack: () -> Unit,
    snackbarHost: @Composable () -> Unit = {},
) {
    var draft by rememberSaveable(stateSaver = TastePreferences.Saver) { mutableStateOf(initialValue) }
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    val dirty = draft != initialValue
    val list = rememberLazyListState()
    fun leave() { if (dirty) confirmDiscard = true else onBack() }
    BackHandler { leave() }

    Scaffold(
        modifier = Modifier.testTag("taste_editor"), containerColor = BackgroundCream, snackbarHost = snackbarHost,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.taste_editor_title), style = MaterialTheme.typography.titleSmall) },
                navigationIcon = { IconButton(onClick = ::leave, modifier = Modifier.testTag("taste_back")) {
                    Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.taste_back))
                } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BackgroundCream),
            )
        },
        bottomBar = {
            Surface(color = BackgroundCream, shadowElevation = 4.dp) {
                Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
                    BrandPrimaryButton(stringResource(R.string.taste_save), { onSave(draft) }, enabled = dirty,
                        modifier = Modifier.widthIn(max = 640.dp).testTag("taste_save"), trailingIcon = R.drawable.ic_check)
                }
            }
        },
    ) { insets ->
        Box(Modifier.fillMaxSize().padding(insets), contentAlignment = Alignment.TopCenter) {
            LazyColumn(state = list, modifier = Modifier.widthIn(max = 680.dp).fillMaxSize().testTag("taste_list"),
                contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item("intro") {
                    Surface(color = OrganicPeach, shape = MaterialTheme.shapes.extraLarge) {
                        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(painterResource(R.drawable.ic_leaf), null, tint = BrandTerracotta, modifier = Modifier.size(28.dp))
                            Text(stringResource(R.string.taste_editor_headline), style = MaterialTheme.typography.headlineMedium)
                            Text(stringResource(R.string.taste_editor_intro), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                    }
                }
                item("spice") {
                    TasteSectionTitle(R.string.taste_spice_title, R.string.taste_spice_hint)
                    Column(Modifier.selectableGroup()) {
                        TasteChoices.filter { it.group == TasteGroup.Spice }.forEach { option ->
                            TasteChoiceRow(option, option.id in draft.selected) { draft = draft.choose(option.id) }
                        }
                    }
                }
                item("favorites_title") { TasteSectionTitle(R.string.taste_favorites_title, R.string.taste_favorites_hint) }
                items(TasteChoices.filter { it.group == TasteGroup.Favorites }, key = { it.id }) { option ->
                    TasteChoiceRow(option, option.id in draft.selected) { draft = draft.choose(option.id) }
                }
                item("avoided_title") { TasteSectionTitle(R.string.taste_avoided_title, R.string.taste_avoided_hint) }
                items(TasteChoices.filter { it.group == TasteGroup.Avoided }, key = { it.id }) { option ->
                    TasteChoiceRow(option, option.id in draft.selected) { draft = draft.choose(option.id) }
                }
                item("clear") {
                    TextButton(onClick = { draft = TastePreferences() }, enabled = !draft.isEmpty, modifier = Modifier.fillMaxWidth().testTag("taste_clear")) {
                        Text(stringResource(R.string.taste_clear))
                    }
                }
                item("notice") { Text(stringResource(R.string.profile_taste_note), style = MaterialTheme.typography.bodySmall, color = TextSecondary) }
            }
        }
    }
    if (confirmDiscard) AlertDialog(
        onDismissRequest = { confirmDiscard = false },
        title = { Text(stringResource(R.string.taste_discard_title)) },
        text = { Text(stringResource(R.string.taste_discard_body)) },
        confirmButton = { TextButton(onClick = onBack, modifier = Modifier.testTag("taste_discard")) { Text(stringResource(R.string.taste_discard_confirm)) } },
        dismissButton = { TextButton(onClick = { confirmDiscard = false }, modifier = Modifier.testTag("taste_keep_editing")) { Text(stringResource(R.string.taste_keep_editing)) } },
    )
}

@Composable
private fun TasteSectionTitle(title: Int, hint: Int) {
    Column(Modifier.padding(top = 12.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(title), style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
        Text(stringResource(hint), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
    }
}

@Composable
private fun TasteChoiceRow(option: TasteOption, checked: Boolean, onClick: () -> Unit) {
    val radio = option.group == TasteGroup.Spice
    val interaction = if (radio) Modifier.selectable(selected = checked, role = Role.RadioButton, onClick = onClick)
        else Modifier.toggleable(value = checked, role = Role.Checkbox, onValueChange = { onClick() })
    Surface(color = if (checked) OrganicOlive else BackgroundCream, shape = MaterialTheme.shapes.large, modifier = Modifier.padding(vertical = 2.dp)) {
        Row(Modifier.fillMaxWidth().then(interaction).heightIn(min = 56.dp).testTag("taste_${option.id}").padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (radio) RadioButton(selected = checked, onClick = null, modifier = Modifier.padding(12.dp))
            else Checkbox(checked = checked, onCheckedChange = null, modifier = Modifier.padding(12.dp))
            Text(stringResource(option.label), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f).padding(end = 8.dp))
        }
    }
}

@Preview(showBackground = true, widthDp = 393, heightDp = 852)
@Preview(name = "Taste large text", showBackground = true, widthDp = 320, heightDp = 800, fontScale = 2f)
@Composable
private fun TasteEditorPreview() {
    ComNhaLaCanhTheme { TasteEditorScreen(TastePreferences().choose("mild").choose("vegetables"), {}, {}) }
}
