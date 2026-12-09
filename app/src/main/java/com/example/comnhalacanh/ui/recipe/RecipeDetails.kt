package com.example.comnhalacanh.ui.recipe

import androidx.annotation.ArrayRes
import com.example.comnhalacanh.R

/** Local editorial fixtures, keyed by the same stable IDs as the recipe lists. */
data class RecipeDetails(
    val servings: Int,
    @param:ArrayRes val ingredients: Int,
    @param:ArrayRes val quantities: Int,
    @param:ArrayRes val steps: Int,
    @param:ArrayRes val tips: Int,
)

val SampleRecipeDetails = mapOf(
    "thit-kho-trung" to RecipeDetails(4, R.array.pork_ingredients, R.array.pork_quantities, R.array.pork_steps, R.array.pork_tips),
    "canh-rau-ngot" to RecipeDetails(3, R.array.soup_ingredients, R.array.soup_quantities, R.array.soup_steps, R.array.soup_tips),
    "rau-muong" to RecipeDetails(3, R.array.greens_ingredients, R.array.greens_quantities, R.array.greens_steps, R.array.greens_tips),
    "dau-hu" to RecipeDetails(3, R.array.tofu_ingredients, R.array.tofu_quantities, R.array.tofu_steps, R.array.tofu_tips),
)
