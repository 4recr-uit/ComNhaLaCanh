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
        SearchableRecipe(HomeRecipe("dried_beef", 0, 0, 90, R.string.discover_main, ""), "Thịt bò khô"),
        SearchableRecipe(HomeRecipe("bitter_melon", 0, 0, 40, R.string.discover_soup, ""), "Canh khổ qua nhồi thịt"),
        SearchableRecipe(HomeRecipe("taro_soup", 0, 0, 30, R.string.discover_soup, ""), "Canh khoai mỡ nấu thịt"),
        SearchableRecipe(HomeRecipe("fish_braised", 0, 0, 35, R.string.discover_main, ""), "Cá rô kho gừng"),
        SearchableRecipe(HomeRecipe("eggplant_braised", 0, 0, 25, R.string.discover_vegetable, ""), "Cà tím kho"),
        SearchableRecipe(HomeRecipe("butter_beef", 0, 0, 15, R.string.discover_main, ""), "Bò xào bơ tỏi"),
        SearchableRecipe(HomeRecipe("beef_braised", 0, 0, 75, R.string.discover_main, ""), "Bò kho"),
        SearchableRecipe(HomeRecipe("rice_porridge", 0, 0, 25, R.string.discover_soup, ""), "Cháo gạo rang"),
        SearchableRecipe(HomeRecipe("chicken_braised", 0, 0, 35, R.string.discover_main, ""), "Gà kho me"),
    )

    @Test fun searchHandlesAccentsCaseWhitespaceAndReorderedTerms() {
        assertEquals(listOf("tofu"), searchRecipes(fixtures, "  HŨ   đẬu  ", RecipeFilters(), emptyList()).map { it.id })
        assertEquals(listOf("soup"), searchRecipes(fixtures, "tom\nrau", RecipeFilters(), emptyList()).map { it.id })
        assertEquals(listOf("pork"), searchRecipes(fixtures, "nuoc dua", RecipeFilters(), emptyList()).map { it.id })
    }

    @Test fun enforcesWordBoundariesAndVietnameseDiacritics() {
        assertEquals(listOf("pork"), searchRecipes(fixtures, "thit kho", RecipeFilters(), emptyList()).map { it.id })
        assertEquals(listOf("pork"), searchRecipes(fixtures, "thịt kho", RecipeFilters(), emptyList()).map { it.id })
        assertEquals(listOf("dried_beef"), searchRecipes(fixtures, "thịt bò khô", RecipeFilters(), emptyList()).map { it.id })
        assertEquals(listOf("bitter_melon"), searchRecipes(fixtures, "canh khổ qua", RecipeFilters(), emptyList()).map { it.id })
        assertEquals(listOf("fish_braised"), searchRecipes(fixtures, "cá kho", RecipeFilters(), emptyList()).map { it.id })
        assertEquals(listOf("eggplant_braised"), searchRecipes(fixtures, "cà kho", RecipeFilters(), emptyList()).map { it.id })
        assertEquals(listOf("beef_braised"), searchRecipes(fixtures, "bò kho", RecipeFilters(), emptyList()).map { it.id })
        assertEquals(listOf("butter_beef"), searchRecipes(fixtures, "bơ", RecipeFilters(), emptyList()).map { it.id })
        assertEquals(listOf("chicken_braised"), searchRecipes(fixtures, "gà", RecipeFilters(), emptyList()).map { it.id })
        assertEquals(listOf("rice_porridge"), searchRecipes(fixtures, "gạo", RecipeFilters(), emptyList()).map { it.id })
        assertTrue(searchRecipes(fixtures, "cá canh", RecipeFilters(), emptyList()).isEmpty())
        assertTrue(searchRecipes(fixtures, "dừa dưa", RecipeFilters(), emptyList()).isEmpty())
    }

    @Test fun allFilterGroupsAndSearchMustMatchIncludingTimeBoundary() {
        val filters = RecipeFilters(R.string.discover_vegetable, maxMinutes = 20, savedOnly = true)
        assertEquals(listOf("tofu"), searchRecipes(fixtures, "hanh", filters, listOf("tofu", "soup")).map { it.id })
        assertTrue(searchRecipes(fixtures, "hanh", filters.copy(maxMinutes = 15), listOf("tofu", "soup")).isEmpty())
    }

    @Test fun blankQueryPreservesEditorialOrderAndTimeSortIsStable() {
        val small = fixtures.take(4)
        assertEquals(listOf("pork", "soup", "greens", "tofu"), searchRecipes(small, "  ", RecipeFilters(), emptyList()).map { it.id })
        assertEquals(listOf("greens", "soup", "tofu", "pork"), searchRecipes(small, "", RecipeFilters(quickestFirst = true), emptyList()).map { it.id })
    }

    @Test fun savedOnlyWithNoBookmarksAndUnknownSearchReturnNoMatches() {
        assertTrue(searchRecipes(fixtures, "", RecipeFilters(savedOnly = true), emptyList()).isEmpty())
        assertTrue(searchRecipes(fixtures, "banh mi", RecipeFilters(), emptyList()).isEmpty())
    }

    @Test fun unaccentedKhoFallbackAndPunctuationOnlyQueries() {
        // Punctuation-only queries return empty, NOT all recipes.
        assertTrue(searchRecipes(fixtures, "!!!", RecipeFilters(), emptyList()).isEmpty())
        assertTrue(searchRecipes(fixtures, "...", RecipeFilters(), emptyList()).isEmpty())
        assertTrue(searchRecipes(fixtures, "@@@", RecipeFilters(), emptyList()).isEmpty())
        assertTrue(searchRecipes(fixtures, "---", RecipeFilters(), emptyList()).isEmpty())

        // Valid punctuation normalizes to token search.
        assertEquals(listOf("pork"), searchRecipes(fixtures, "thit-kho", RecipeFilters(), emptyList()).map { it.id })
        assertEquals(listOf("pork"), searchRecipes(fixtures, "thịt, kho", RecipeFilters(), emptyList()).map { it.id })

        // Unaccented fallback when strict finds zero matches.
        assertEquals(listOf("bitter_melon"), searchRecipes(fixtures, "canh kho qua", RecipeFilters(), emptyList()).map { it.id })
        assertEquals(listOf("bitter_melon"), searchRecipes(fixtures, "kho qua", RecipeFilters(), emptyList()).map { it.id })
        assertEquals(listOf("dried_beef"), searchRecipes(fixtures, "thit bo kho", RecipeFilters(), emptyList()).map { it.id })
    }
}
