package com.example.comnhalacanh.ui.discover

import com.example.comnhalacanh.R
import com.example.comnhalacanh.ui.home.HomeRecipe
import com.example.comnhalacanh.ui.home.normalizeSearch

data class RecipeFilters(
    val category: Int = R.string.discover_all,
    val maxMinutes: Int = 0,
    val savedOnly: Boolean = false,
    val quickestFirst: Boolean = false,
) {
    val activeCount: Int get() = (if (category != R.string.discover_all) 1 else 0) +
        (if (maxMinutes > 0) 1 else 0) + (if (savedOnly) 1 else 0)
}

/** Resolved text is supplied by the UI so matching uses the same ingredient names as details. */
data class SearchableRecipe(val recipe: HomeRecipe, val text: String)

fun searchRecipes(
    recipes: List<SearchableRecipe>,
    query: String,
    filters: RecipeFilters,
    savedIds: List<String>,
): List<HomeRecipe> {
    val terms = normalizeSearch(query).split(Regex("\\s+")).filter { it.isNotBlank() }
    val matches = recipes.filter { entry ->
        val recipe = entry.recipe
        val text = normalizeSearch(entry.text)
        terms.all { it in text } &&
            (filters.category == R.string.discover_all || recipe.category == filters.category) &&
            (filters.maxMinutes == 0 || recipe.minutes <= filters.maxMinutes) &&
            (!filters.savedOnly || recipe.id in savedIds)
    }.map { it.recipe }
    return if (filters.quickestFirst) matches.sortedBy { it.minutes } else matches
}
