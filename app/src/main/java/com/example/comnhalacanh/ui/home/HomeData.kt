package com.example.comnhalacanh.ui.home

import androidx.annotation.StringRes
import androidx.annotation.DrawableRes
import com.example.comnhalacanh.R
import java.text.Normalizer

/** Small, shared editorial fixtures. No ratings or personalized claims. */
data class HomeRecipe(
    val id: String,
    @param:StringRes val title: Int,
    @param:StringRes val description: Int,
    val minutes: Int,
    val category: Int,
    val searchIngredients: String,
)

val HomeRecipes = listOf(
    HomeRecipe("thit-kho-trung", R.string.recipe_pork, R.string.recipe_pork_description, 45, R.string.discover_main, "thịt heo thịt ba chỉ trứng"),
    HomeRecipe("canh-rau-ngot", R.string.recipe_soup, R.string.recipe_soup_description, 20, R.string.discover_soup, "rau ngót tôm"),
    HomeRecipe("rau-muong", R.string.recipe_greens, R.string.recipe_greens_description, 15, R.string.discover_vegetable, "rau muống tỏi"),
    HomeRecipe("dau-hu", R.string.recipe_tofu, R.string.recipe_tofu_description, 20, R.string.discover_vegetable, "đậu hũ cà chua"),
)

@get:DrawableRes
val HomeRecipe.artwork: Int
    get() = when (id) {
        "thit-kho-trung" -> R.drawable.dish_pork
        "canh-rau-ngot" -> R.drawable.dish_soup
        "rau-muong" -> R.drawable.dish_greens
        "dau-hu" -> R.drawable.dish_tofu
        else -> R.drawable.ic_bowl
    }

fun normalizeSearch(value: String): String = Normalizer.normalize(value.trim().lowercase(java.util.Locale.ROOT), Normalizer.Form.NFD)
    .replace(Regex("\\p{M}+"), "").replace('đ', 'd')
