package com.example.comnhalacanh.ui.recipe

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.comnhalacanh.R
import com.example.comnhalacanh.ui.components.BrandPrimaryButton
import com.example.comnhalacanh.ui.home.HomeRecipe
import com.example.comnhalacanh.ui.home.HomeRecipes
import com.example.comnhalacanh.ui.theme.*
import kotlinx.coroutines.launch

private enum class DetailSection(val label: Int) {
    Ingredients(R.string.detail_ingredients), Steps(R.string.detail_steps), Tips(R.string.detail_tips);

    // Hero, introduction and section links precede the three content sections.
    val itemIndex: Int get() = ordinal + 3
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RecipeDetailScreen(
    recipe: HomeRecipe, saved: Boolean, onSave: () -> Unit, onBack: () -> Unit,
    snackbarHost: @Composable () -> Unit = {},
) {
    val details = SampleRecipeDetails[recipe.id]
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
                            if (details != null) MetadataPill(R.drawable.ic_person, stringResource(R.string.detail_servings, details.servings))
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
                                OutlinedButton(onClick = { goTo(section) }, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
                                    Text(stringResource(section.label), style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                    item("ingredients") {
                        val ingredients = stringArrayResource(details.ingredients)
                        val quantities = stringArrayResource(details.quantities)
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SectionHeading(stringResource(R.string.detail_ingredients), "detail_ingredients")
                            Text(stringResource(R.string.detail_prepare, details.servings), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.large) {
                                Column(Modifier.padding(horizontal = 16.dp)) {
                                    ingredients.forEachIndexed { index, ingredient ->
                                        Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            Text(ingredient, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                            Text(quantities[index], style = MaterialTheme.typography.labelMedium, color = TextSecondary, textAlign = TextAlign.End, modifier = Modifier.weight(0.65f))
                                        }
                                        if (index < ingredients.lastIndex) HorizontalDivider(color = DecorativeOutline)
                                    }
                                }
                            }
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
        Column(
            Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(Modifier.size(96.dp).background(BackgroundCream, CircleShape), contentAlignment = Alignment.Center) {
                Icon(painterResource(if (vegetable) R.drawable.ic_leaf else R.drawable.ic_bowl), null, tint = BrandTerracotta, modifier = Modifier.size(48.dp))
            }
            Text(stringResource(R.string.detail_artwork), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Text(stringResource(R.string.detail_no_photo), style = MaterialTheme.typography.bodySmall, color = TextSecondary, textAlign = TextAlign.Center)
        }
    }
}

@Preview(showBackground = true, widthDp = 393, heightDp = 852)
@Preview(name = "Detail large text", showBackground = true, widthDp = 320, heightDp = 800, fontScale = 2f)
@Composable
private fun RecipeDetailPreview() {
    ComNhaLaCanhTheme { RecipeDetailScreen(HomeRecipes.first(), saved = false, onSave = {}, onBack = {}) }
}
