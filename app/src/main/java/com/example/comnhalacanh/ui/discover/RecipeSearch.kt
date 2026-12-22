package com.example.comnhalacanh.ui.discover

import com.example.comnhalacanh.R
import com.example.comnhalacanh.ui.home.HomeRecipe
import com.example.comnhalacanh.ui.home.normalizeSearch
import java.text.Normalizer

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

internal data class SearchToken(
    val raw: String,
    val folded: String,
    val hasAccent: Boolean,
)

internal fun tokenizeVietnameseSearch(input: String): List<SearchToken> {
    val nfc = Normalizer.normalize(input.trim(), Normalizer.Form.NFC)
    if (nfc.isEmpty()) return emptyList()
    val cleaned = buildString(nfc.length) {
        for (ch in nfc) {
            if (ch.isLetterOrDigit()) append(ch.lowercaseChar()) else append(' ')
        }
    }
    return cleaned.split(Regex("\\s+"))
        .filter { it.isNotBlank() }
        .map { raw ->
            val folded = normalizeSearch(raw)
            SearchToken(raw = raw, folded = folded, hasAccent = raw != folded)
        }
}

internal fun matchVietnameseToken(query: SearchToken, target: SearchToken, strictKho: Boolean = true): Boolean = when {
    query.hasAccent -> target.raw == query.raw
    strictKho && query.raw == "kho" -> target.raw == "kho"
    else -> target.folded == query.folded
}

internal fun allVietnameseTokensMatch(
    queryTokens: List<SearchToken>,
    targetTokens: List<SearchToken>,
    strictKho: Boolean = true,
): Boolean {
    if (queryTokens.isEmpty()) return true
    if (targetTokens.size < queryTokens.size) return false
    val used = BooleanArray(targetTokens.size)
    return queryTokens.all { qt ->
        val idx = targetTokens.indices.firstOrNull { !used[it] && matchVietnameseToken(qt, targetTokens[it], strictKho) }
        if (idx != null) {
            used[idx] = true
            true
        } else {
            false
        }
    }
}

fun searchRecipes(
    recipes: List<SearchableRecipe>,
    query: String,
    filters: RecipeFilters,
    savedIds: List<String>,
): List<HomeRecipe> {
    val trimmed = query.trim()
    val queryTokens = tokenizeVietnameseSearch(query)
    if (trimmed.isNotEmpty() && queryTokens.isEmpty()) return emptyList()

    val baseFiltered = recipes.filter { entry ->
        val recipe = entry.recipe
        (filters.category == R.string.discover_all || recipe.category == filters.category) &&
            (filters.maxMinutes == 0 || recipe.minutes <= filters.maxMinutes) &&
            (!filters.savedOnly || recipe.id in savedIds)
    }
    var matches = if (queryTokens.isEmpty()) {
        baseFiltered.map { it.recipe }
    } else {
        val strict = baseFiltered.filter { entry ->
            allVietnameseTokensMatch(queryTokens, tokenizeVietnameseSearch(entry.text), strictKho = true)
        }.map { it.recipe }
        if (strict.isNotEmpty() || queryTokens.any { it.hasAccent }) {
            strict
        } else {
            baseFiltered.filter { entry ->
                allVietnameseTokensMatch(queryTokens, tokenizeVietnameseSearch(entry.text), strictKho = false)
            }.map { it.recipe }
        }
    }
    return if (filters.quickestFirst) matches.sortedBy { it.minutes } else matches
}
