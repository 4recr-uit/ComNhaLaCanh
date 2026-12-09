package com.example.comnhalacanh.ui.discover

import com.example.comnhalacanh.R
import com.example.comnhalacanh.ui.home.HomeRecipe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecipeSearchTest {
    private val fixtures = listOf(
        SearchableRecipe(HomeRecipe("pork", 0, 0, 45, R.string.discover_main, ""), "Thịt kho trứng thịt heo nước dừa"),
        SearchableRecipe(HomeRecipe("soup", 0, 0, 20, R.string.discover_soup, ""), "Canh rau ngót tôm hành tím"),
        SearchableRecipe(HomeRecipe("greens", 0, 0, 15, R.string.discover_vegetable, ""), "Rau muống xào tỏi"),
        SearchableRecipe(HomeRecipe("tofu", 0, 0, 20, R.string.discover_vegetable, ""), "Đậu hũ sốt cà chua hành tím"),
    )

    @Test fun searchHandlesAccentsCaseWhitespaceAndReorderedTerms() {
        assertEquals(listOf("tofu"), searchRecipes(fixtures, "  HŨ   đẬu  ", RecipeFilters(), emptyList()).map { it.id })
        assertEquals(listOf("soup"), searchRecipes(fixtures, "tom\nrau", RecipeFilters(), emptyList()).map { it.id })
        assertEquals(listOf("pork"), searchRecipes(fixtures, "nuoc dua", RecipeFilters(), emptyList()).map { it.id })
    }

    @Test fun allFilterGroupsAndSearchMustMatchIncludingTimeBoundary() {
        val filters = RecipeFilters(R.string.discover_vegetable, maxMinutes = 20, savedOnly = true)
        assertEquals(listOf("tofu"), searchRecipes(fixtures, "hanh", filters, listOf("tofu", "soup")).map { it.id })
        assertTrue(searchRecipes(fixtures, "hanh", filters.copy(maxMinutes = 15), listOf("tofu", "soup")).isEmpty())
    }

    @Test fun blankQueryPreservesEditorialOrderAndTimeSortIsStable() {
        assertEquals(listOf("pork", "soup", "greens", "tofu"), searchRecipes(fixtures, "  ", RecipeFilters(), emptyList()).map { it.id })
        assertEquals(listOf("greens", "soup", "tofu", "pork"), searchRecipes(fixtures, "", RecipeFilters(quickestFirst = true), emptyList()).map { it.id })
    }

    @Test fun savedOnlyWithNoBookmarksAndUnknownSearchReturnNoMatches() {
        assertTrue(searchRecipes(fixtures, "", RecipeFilters(savedOnly = true), emptyList()).isEmpty())
        assertTrue(searchRecipes(fixtures, "banh mi", RecipeFilters(), emptyList()).isEmpty())
    }
}
