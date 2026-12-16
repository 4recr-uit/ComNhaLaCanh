package com.example.comnhalacanh.ui.recipe

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.comnhalacanh.R
import com.example.comnhalacanh.ui.components.BrandPrimaryButton
import com.example.comnhalacanh.ui.home.HomeRecipe
import com.example.comnhalacanh.ui.home.HomeRecipes
import com.example.comnhalacanh.ui.home.artwork
import com.example.comnhalacanh.ui.fridge.PantryItem
import com.example.comnhalacanh.ui.fridge.MatchStatus
import com.example.comnhalacanh.ui.fridge.matchRecipe
import com.example.comnhalacanh.ui.fridge.scaledIngredients
import com.example.comnhalacanh.ui.theme.*
import kotlinx.coroutines.launch

private enum class DetailSection(val label: Int) {
    Ingredients(R.string.detail_ingredients), Steps(R.string.detail_steps), Tips(R.string.detail_tips), Nutrition(R.string.detail_nutrition);

    // Hero, introduction and section links precede the content sections.
    val itemIndex: Int get() = ordinal + 3
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RecipeDetailScreen(
    recipe: HomeRecipe, saved: Boolean, onSave: () -> Unit, onBack: () -> Unit,
    snackbarHost: @Composable () -> Unit = {},
    pantry: List<PantryItem> = emptyList(),
    initialServings: Int = SampleRecipeDetails[recipe.id]?.servings ?: 1,
    onAskAi: (Int) -> Unit = {},
) {
    val details = SampleRecipeDetails[recipe.id]
    var servings by rememberSaveable(recipe.id) { mutableIntStateOf(initialServings.coerceIn(1, 12)) }
    var showTotalNutrition by rememberSaveable(recipe.id) { mutableStateOf(false) }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val name = stringResource(recipe.title)
    val saveStatus = stringResource(if (saved) R.string.recipe_saved else R.string.recipe_not_saved)
    BackHandler(onBack = onBack)

    fun goTo(section: DetailSection) {
        scope.launch { list.animateScrollToItem(section.itemIndex) }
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
                        checked = saved, onCheckedChange = { onSave() },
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
            if (details != null) Surface(color = BackgroundCream, shadowElevation = 4.dp) {
                Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
                    BrandPrimaryButton(
                        stringResource(R.string.detail_view_steps), { goTo(DetailSection.Steps) },
                        modifier = Modifier.widthIn(max = 640.dp).testTag("detail_view_steps"),
                    )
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
                item("hero") { RecipeArtwork(recipe) }
                item("introduction") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(stringResource(R.string.detail_sample), color = BrandTerracotta, style = MaterialTheme.typography.labelSmall)
                        Text(name, style = MaterialTheme.typography.headlineLarge, modifier = Modifier.testTag("detail_name").semantics { heading() })
                        Text(stringResource(R.string.detail_category, stringResource(recipe.category)), color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                        Text(stringResource(recipe.description), style = MaterialTheme.typography.bodyLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            MetadataPill(R.drawable.ic_clock, stringResource(R.string.recipe_time, recipe.minutes))
                            MetadataPill(R.drawable.ic_bowl, stringResource(R.string.recipe_easy))
                            if (details != null) MetadataPill(R.drawable.ic_person, stringResource(R.string.detail_serving_count, servings))
                        }
                        Text(
                            stringResource(if (saved) R.string.detail_saved else R.string.detail_save),
                            color = TextSecondary, style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.testTag("detail_save_status"),
                        )
                    }
                }
                if (details == null) {
                    item { Text(stringResource(R.string.detail_missing)) }
                } else {
                    item("sections") {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            DetailSection.entries.forEach { section ->
                                OutlinedButton(onClick = { goTo(section) }, modifier = Modifier.sizeIn(minHeight = 48.dp), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
                                    Text(stringResource(section.label), style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                    item("ingredients") {
                        val ingredients = scaledIngredients(recipe.id, servings)
                        val match = matchRecipe(recipe, pantry, servings)
                        val servingDescription = stringResource(R.string.detail_serving_count, servings)
                        val decreaseDescription = stringResource(R.string.detail_decrease_servings)
                        val increaseDescription = stringResource(R.string.detail_increase_servings)
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SectionHeading(stringResource(R.string.detail_ingredients), "detail_ingredients")
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(stringResource(R.string.detail_servings_label), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                OutlinedButton(onClick = { servings = (servings - 1).coerceAtLeast(1) }, enabled = servings > 1, modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).testTag("detail_servings_decrease").semantics { contentDescription = decreaseDescription }, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)) { Text("−", style = MaterialTheme.typography.titleMedium) }
                                Text("$servings", style = MaterialTheme.typography.titleSmall, modifier = Modifier.testTag("detail_servings_value").semantics { stateDescription = servingDescription })
                                OutlinedButton(onClick = { servings = (servings + 1).coerceAtMost(12) }, enabled = servings < 12, modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).testTag("detail_servings_increase").semantics { contentDescription = increaseDescription }, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)) { Text("+", style = MaterialTheme.typography.titleMedium) }
                            }
                            Text(stringResource(R.string.detail_quantity_note), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.large) {
                                Column(Modifier.padding(horizontal = 16.dp)) {
                                    ingredients.forEachIndexed { index, (ingredient, amount) ->
                                        Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            Text(ingredient, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                            Text(amount, style = MaterialTheme.typography.labelMedium, color = TextSecondary, textAlign = TextAlign.End, modifier = Modifier.weight(0.65f))
                                        }
                                        if (index < ingredients.lastIndex) HorizontalDivider(color = DecorativeOutline)
                                    }
                                }
                            }
                            if (pantry.isNotEmpty()) PantryMatchCard(match.status, match.missing, match.check, servings)
                        }
                    }
                    item("steps") {
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            SectionHeading(stringResource(R.string.detail_steps), "detail_steps")
                            Text(stringResource(R.string.detail_steps_intro), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            stringArrayResource(details.steps).forEachIndexed { index, step ->
                                Surface(color = OrganicPeach, shape = MaterialTheme.shapes.large) {
                                    Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(stringResource(R.string.detail_step_number, index + 1), color = BrandTerracotta, style = MaterialTheme.typography.labelLarge)
                                        Text(step, style = MaterialTheme.typography.bodyLarge)
                                    }
                                }
                            }
                        }
                    }
                    item("tips") {
                        Surface(color = OrganicOlive, shape = MaterialTheme.shapes.large) {
                            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                Icon(painterResource(R.drawable.ic_leaf), null, tint = TextCocoa)
                                SectionHeading(stringResource(R.string.detail_tips), "detail_tips")
                                stringArrayResource(details.tips).forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
                            }
                        }
                    }
                    item("nutrition") {
                        NutritionCard(recipe.id, servings, showTotalNutrition, onToggle = { showTotalNutrition = it }, onAskAi = onAskAi)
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
private fun PantryMatchCard(status: MatchStatus, missing: List<String>, check: List<String>, servings: Int) {
    val title = when (status) {
        MatchStatus.Ready -> R.string.pantry_ready
        MatchStatus.Check -> R.string.pantry_check_title
        MatchStatus.Missing -> R.string.pantry_missing_title
    }
    Surface(color = SurfaceBeige, shape = MaterialTheme.shapes.large) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(title, servings), style = MaterialTheme.typography.titleSmall)
            if (missing.isNotEmpty()) Text(stringResource(R.string.pantry_missing, missing.joinToString()), style = MaterialTheme.typography.bodyMedium)
            if (check.isNotEmpty()) Text(stringResource(R.string.pantry_check, check.joinToString()), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

private data class NutritionSample(val kcal: Int, val protein: Int, val carbs: Int, val fat: Int)

private val nutritionSamples = mapOf(
    "thit-kho-trung" to NutritionSample(320, 23, 12, 20),
    "canh-rau-ngot" to NutritionSample(95, 8, 10, 3),
    "rau-muong" to NutritionSample(110, 4, 9, 7),
    "dau-hu" to NutritionSample(180, 14, 8, 11),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NutritionCard(recipeId: String, servings: Int, showTotal: Boolean, onToggle: (Boolean) -> Unit, onAskAi: (Int) -> Unit) {
    val sample = nutritionSamples[recipeId] ?: return
    val multiplier = if (showTotal) servings else 1
    var showHelp by rememberSaveable { mutableStateOf(false) }
    val helpDescription = stringResource(R.string.nutrition_help)
    Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.large) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionHeading(stringResource(R.string.detail_nutrition), "detail_nutrition")
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { showHelp = true }, modifier = Modifier.size(48.dp).testTag("nutrition_help").semantics { contentDescription = helpDescription }) {
                    Text("?", color = BrandTerracotta, style = MaterialTheme.typography.titleMedium)
                }
            }
            Text(stringResource(R.string.nutrition_sample), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FilterChip(selected = !showTotal, onClick = { onToggle(false) }, label = { Text(stringResource(R.string.nutrition_one_portion)) }, modifier = Modifier.testTag("nutrition_per_serving").sizeIn(minHeight = 48.dp))
                FilterChip(selected = showTotal, onClick = { onToggle(true) }, label = { Text(stringResource(R.string.nutrition_whole_dish, servings)) }, modifier = Modifier.testTag("nutrition_total").sizeIn(minHeight = 48.dp))
            }
            NutritionValueRow(stringResource(R.string.nutrition_energy), "${sample.kcal * multiplier} kcal")
            HorizontalDivider(color = DecorativeOutline)
            NutritionValueRow(stringResource(R.string.nutrition_protein), "${sample.protein * multiplier} g")
            NutritionValueRow(stringResource(R.string.nutrition_carbs), "${sample.carbs * multiplier} g")
            NutritionValueRow(stringResource(R.string.nutrition_fat), "${sample.fat * multiplier} g")
            Text(stringResource(R.string.nutrition_disclaimer), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            BrandPrimaryButton(stringResource(R.string.nutrition_ask_ai), { onAskAi(servings) }, modifier = Modifier.testTag("detail_ask_ai"))
        }
    }
    if (showHelp) AlertDialog(
        onDismissRequest = { showHelp = false },
        title = { Text(stringResource(R.string.nutrition_help_title)) },
        text = { Text(stringResource(R.string.nutrition_help_body)) },
        confirmButton = { TextButton(onClick = { showHelp = false }) { Text(stringResource(R.string.nutrition_help_close)) } },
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
private fun RecipeArtwork(recipe: HomeRecipe) {
    val vegetable = recipe.category == R.string.discover_vegetable
    Surface(color = if (vegetable) OrganicOlive else OrganicPeach, shape = MaterialTheme.shapes.extraLarge) {
        Box(Modifier.fillMaxWidth().height(195.dp).padding(10.dp), contentAlignment = Alignment.Center) {
            Image(painterResource(recipe.artwork), contentDescription = stringResource(R.string.recipe_artwork_description, stringResource(recipe.title)), modifier = Modifier.size(175.dp))
        }
    }
}

@Preview(showBackground = true, widthDp = 393, heightDp = 852)
@Preview(name = "Detail large text", showBackground = true, widthDp = 320, heightDp = 800, fontScale = 2f)
@Composable
private fun RecipeDetailPreview() {
    ComNhaLaCanhTheme { RecipeDetailScreen(HomeRecipes.first(), saved = false, onSave = {}, onBack = {}) }
}
