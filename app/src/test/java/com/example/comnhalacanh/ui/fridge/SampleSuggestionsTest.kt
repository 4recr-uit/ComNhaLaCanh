package com.example.comnhalacanh.ui.fridge

import com.example.comnhalacanh.ui.home.HomeRecipes
import com.example.comnhalacanh.ui.profile.TastePreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SampleSuggestionsTest {
    @Test fun porkScalesFromFourServingsToTwoAndNamesAreCapitalized() {
        val rows = scaledIngredients("thit-kho-trung", 2)
        assertEquals("250 g", rows.first { it.first == "Thịt ba chỉ" }.second)
        assertEquals("Vừa đủ", rows.first { it.first == "Tiêu" }.second)
        assertEquals("Đậu hũ chiên", scaledIngredients("dau-hu", 3).first().first)
    }

    @Test fun measuredPorkShortageAndUnknownPepperAreReportedSeparately() {
        val stock = porkStock(pork = 300.0, pepper = null)
        val result = matchRecipe(HomeRecipes.first(), stock, 4)
        assertEquals(MatchStatus.Missing, result.status)
        assertTrue(result.missing.contains("200 g thịt ba chỉ"))
        assertFalse(result.check.any { it.contains("tiêu") })
    }

    @Test fun unknownPorkQuantityIsCheckRatherThanMissing() {
        val result = matchRecipe(HomeRecipes.first(), porkStock(pork = null, pepper = null), 4)
        assertEquals(MatchStatus.Check, result.status)
        assertTrue(result.check.any { it.contains("thịt ba chỉ (cần 500 g)") })
        assertFalse(result.missing.any { it.contains("thịt ba chỉ") })
    }

    @Test fun threeHundredGramsPorkIsEnoughForTwoButShortForFour() {
        val stock = porkStock(pork = 300.0, pepper = null)
        assertEquals(MatchStatus.Ready, matchRecipe(HomeRecipes.first(), stock, 2).status)
        val fourServings = matchRecipe(HomeRecipes.first(), stock, 4)
        assertEquals(MatchStatus.Missing, fourServings.status)
        assertTrue(fourServings.missing.contains("200 g thịt ba chỉ"))
    }

    @Test fun completePorkRecipeIsReadyWithUnknownOrMeasuredPepper() {
        assertEquals(MatchStatus.Ready, matchRecipe(HomeRecipes.first(), porkStock(500.0, null), 4).status)
        assertEquals(MatchStatus.Ready, matchRecipe(HomeRecipes.first(), porkStock(500.0, 0.0), 4).status)
    }

    @Test fun teaspoonAndTablespoonConvertToMilliliters() {
        val recipe = HomeRecipes.first { it.id == "dau-hu" }
        val rows = listOf(
            PantryItem("fried-tofu", 3.0, "miếng"), PantryItem("tomato", 3.0, "quả"),
            PantryItem("shallot", 1.0, "củ"), PantryItem("scallion", 2.0, "nhánh"),
            PantryItem("cooking-oil", 2.0, "thìa cà phê"), // 10 ml; recipe needs 15 ml
            PantryItem("soy-sauce", 15.0, "ml"), PantryItem("water", 100.0, "ml"),
            PantryItem("salt", null, ""), PantryItem("sugar", null, ""),
        )
        val result = matchRecipe(recipe, rows, 3)
        assertEquals(MatchStatus.Missing, result.status)
        assertTrue(result.missing.contains("1 thìa cà phê dầu ăn"))
        assertFalse(result.missing.any { it.contains("nước tương") })
    }

    @Test fun enoughMeasuredDuplicateStockOverridesUnknownDuplicate() {
        val recipe = HomeRecipes.first { it.id == "thit-kho-trung" }
        val stock = porkStock(pork = 300.0, pepper = null) + listOf(
            PantryItem("pork-belly", 0.2, "kg"), PantryItem("pork-belly", null, "g"),
        )
        val result = matchRecipe(recipe, stock, 4)
        assertFalse(result.missing.any { it.contains("thịt ba chỉ") })
        assertEquals(MatchStatus.Ready, result.status)
    }

    @Test fun emptyPantryKeepsEditorialOrderAndFiltersTimeAndAvoidedShrimp() {
        val all = sampleSuggestions(emptyList(), 3, 0, TastePreferences())
        assertEquals(listOf("thit-kho-trung", "canh-rau-ngot", "rau-muong", "dau-hu"), all.map { it.recipe.id })
        val withPreference = sampleSuggestions(emptyList(), 3, 0, TastePreferences(listOf("vegetables")))
        assertEquals("rau-muong", withPreference.first().recipe.id)
        val quick = sampleSuggestions(emptyList(), 3, 20, TastePreferences(listOf("shrimp")))
        assertFalse(quick.any { it.recipe.id == "canh-rau-ngot" })
        assertTrue(quick.none { it.recipe.minutes > 20 })
    }

    @Test fun prioritizesMainIngredientCoverageThenFewerMissingItems() {
        val results = sampleSuggestions(listOf(PantryItem("pork-belly", 500.0, "g"), PantryItem("egg", 4.0, "quả")), 4, 0, TastePreferences())
        assertEquals("thit-kho-trung", results.first().recipe.id)
    }

    private fun porkStock(pork: Double?, pepper: Double?): List<PantryItem> = listOf(
        PantryItem("pork-belly", pork, "g"), PantryItem("egg", 4.0, "quả"),
        PantryItem("coconut-water", 400.0, "ml"), PantryItem("shallot", 2.0, "củ"),
        PantryItem("fish-sauce", 2.0, "thìa canh"), PantryItem("sugar", 1.0, "thìa canh"),
        PantryItem("pepper", pepper, if (pepper == null) "" else "g"),
    )
}
