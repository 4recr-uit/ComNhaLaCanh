package com.example.comnhalacanh.ui.components

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.example.comnhalacanh.R
import com.example.comnhalacanh.domain.model.RecipeSummary
import com.example.comnhalacanh.ui.theme.OrganicOlive
import com.example.comnhalacanh.ui.theme.OrganicPeach

@DrawableRes
fun fallbackArtworkRes(recipeId: String): Int = when (recipeId) {
    "thit-kho-trung" -> R.drawable.dish_pork
    "canh-rau-ngot" -> R.drawable.dish_soup
    "rau-muong" -> R.drawable.dish_greens
    "dau-hu" -> R.drawable.dish_tofu
    else -> when (categoryForFallback(recipeId)) {
        "soup" -> R.drawable.dish_soup
        "vegetable" -> R.drawable.dish_greens
        else -> R.drawable.dish_tofu
    }
}

private fun categoryForFallback(id: String): String = when {
    id.contains("soup", ignoreCase = true) || id.contains("canh", ignoreCase = true) -> "soup"
    id.contains("rau", ignoreCase = true) || id.contains("vegetable", ignoreCase = true) -> "vegetable"
    else -> "main"
}

@StringRes
fun categoryLabelRes(category: String): Int? = when (category) {
    "main" -> R.string.discover_main
    "soup" -> R.string.discover_soup
    "vegetable" -> R.string.discover_vegetable
    else -> null
}

@StringRes
fun difficultyLabelRes(difficulty: String): Int = when (difficulty) {
    "medium" -> R.string.recipe_medium
    "advanced" -> R.string.recipe_advanced
    else -> R.string.recipe_easy
}

@Composable
fun RecipeImageBox(
    recipeId: String,
    category: String,
    imageUrl: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
) {
    val bgColor = if (category == "vegetable") OrganicOlive else OrganicPeach
    val fallbackRes = fallbackArtworkRes(recipeId)
    val isIconFallback = fallbackRes == R.drawable.ic_bowl
    Box(
        modifier = modifier
            .background(bgColor, MaterialTheme.shapes.medium)
            .clip(MaterialTheme.shapes.medium),
        contentAlignment = Alignment.Center,
    ) {
        if (imageUrl.isNullOrBlank()) {
            Image(
                painter = painterResource(fallbackRes),
                contentDescription = contentDescription,
                modifier = if (isIconFallback) Modifier.fillMaxSize(0.55f) else Modifier.fillMaxSize(),
            )
        } else {
            SubcomposeAsyncImage(
                model = imageUrl,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                loading = {
                    Image(
                        painter = painterResource(fallbackRes),
                        contentDescription = null,
                        modifier = if (isIconFallback) Modifier.fillMaxSize(0.55f) else Modifier.fillMaxSize(),
                    )
                },
                error = {
                    Image(
                        painter = painterResource(fallbackRes),
                        contentDescription = contentDescription,
                        modifier = if (isIconFallback) Modifier.fillMaxSize(0.55f) else Modifier.fillMaxSize(),
                    )
                },
            )
        }
    }
}

@Composable
fun formatRecipeMetadata(recipe: RecipeSummary): String {
    val diffText = stringResource(difficultyLabelRes(recipe.difficulty))
    return if (recipe.totalMinutes != null && recipe.totalMinutes > 0) {
        stringResource(R.string.recipe_time, recipe.totalMinutes) + " · " + diffText
    } else {
        diffText
    }
}
