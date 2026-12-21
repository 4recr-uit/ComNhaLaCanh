package com.example.comnhalacanh.data.offline

import com.example.comnhalacanh.data.mapper.toDomain
import com.example.comnhalacanh.data.remote.KitchenJson
import com.example.comnhalacanh.data.remote.dto.NutritionEstimateDto
import com.example.comnhalacanh.data.remote.dto.RecipeDetailDto
import com.example.comnhalacanh.data.remote.dto.RecipeIngredientDto
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class OfflineRecipeScalingTest {
    @Test fun seventyOnlineCasesMatchOfflineQuantitiesNutritionAndUnknowns() {
        var count = 0
        for (recipe in offlineFixture()) {
            val entry = recipe.jsonObject
            val base = KitchenJson.decodeFromString<RecipeDetailDto>(entry.getValue("base").toString()).toDomain()
            for (case in entry.getValue("cases").jsonArray) {
                val c = case.jsonObject
                val servings = c.getValue("servings").jsonPrimitive.int
                val actual = base.forOfflineServings(servings)
                assertEquals(servings, actual.data.selectedServings)
                assertNull(actual.warningMessage)
                val expectedIngredients = KitchenJson.decodeFromString<List<RecipeIngredientDto>>(c.getValue("ingredients").toString()).map { it.toDomain() }
                assertEquals("${base.id}/$servings ingredients", expectedIngredients, actual.data.ingredients)
                val expectedNutrition = KitchenJson.decodeFromString<NutritionEstimateDto>(c.getValue("nutrition").toString()).toDomain()
                assertEquals("${base.id}/$servings nutrition", expectedNutrition, actual.data.nutrition)
                assertEquals(base.steps, actual.data.steps)
                assertEquals(base.tips, actual.data.tips)
                count++
            }
        }
        assertEquals(70, count)
    }

    @Test fun legacyDownloadsScaleWithoutInventingUnknownQuantitiesAndDeclareRounding() {
        val base = offlineRecipe().copy(offlineScaling = null)
        val actual = base.forOfflineServings(7)
        assertEquals(7, actual.data.nutrition.servings)
        assertNotNull(actual.warningMessage)
        assertEquals(base.ingredients.filter { it.quantity == null }, actual.data.ingredients.filter { it.quantity == null })
        assertEquals(base.nutrition.status, actual.data.nutrition.status)
        assertEquals(base, base.forOfflineServings(base.selectedServings).data)
    }

    @Test fun repeatedChangesAlwaysUseOriginalBasisRatherThanRoundedDerivedValues() {
        val base = KitchenJson.decodeFromString<RecipeDetailDto>(offlineFixture().last().jsonObject.getValue("base").toString()).toDomain()
        val viaOne = base.forOfflineServings(1).data.forOfflineServings(50).data
        val direct = base.forOfflineServings(50).data
        assertEquals(direct.ingredients, viaOne.ingredients)
        assertEquals(direct.nutrition, viaOne.nutrition)
    }
}
