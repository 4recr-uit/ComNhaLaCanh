package com.example.comnhalacanh.data.offline

import com.example.comnhalacanh.data.mapper.UnitMapper
import com.example.comnhalacanh.domain.model.*
import java.util.Locale
import kotlin.math.floor

/** Scale only from a downloaded source, never recursively from a scaled result. */
fun RecipeDetail.forOfflineServings(servings: Int): CachedData<RecipeDetail> {
    require(servings in 1..50 && selectedServings in 1..50)
    if (servings == selectedServings) return CachedData(this, isFromCache = true)
    val basis = offlineScaling?.takeIf { b ->
        b.version == 1 && b.baseServings in 1..50 &&
            ingredients.all { it.quantity == null || b.ingredientQuantities[it.id]?.let { q -> q.isFinite() && q >= 0 } == true }
    }
    val sourceServings = basis?.baseServings ?: selectedServings
    val factor = servings.toDouble() / sourceServings
    val scaled = ingredients.map { ingredient ->
        val original = if (basis == null) ingredient.quantity else basis.ingredientQuantities[ingredient.id]
        if (original == null) ingredient else {
            val quantity = roundOffline(original * factor, 100.0)
            val number = String.format(Locale.ROOT, "%.2f", quantity).trimEnd('0').trimEnd('.')
            val label = ingredient.displayUnit.ifBlank { UnitMapper.toDisplayLabel(ingredient.unit) }
            ingredient.copy(quantity = quantity, formatted = "$number $label".trim())
        }
    }
    val perServingBasis = basis?.nutritionPerServing
    val scaledNutrition = nutrition.copy(
        servings = servings,
        perServing = perServingBasis?.rounded() ?: nutrition.perServing,
        total = if (perServingBasis != null) (perServingBasis * servings.toDouble()).rounded()
            else nutrition.total?.let { (it * (servings.toDouble() / selectedServings)).rounded() },
    )
    return CachedData(copy(selectedServings = servings, ingredients = scaled, nutrition = scaledNutrition),
        isFromCache = true,
        warningMessage = if (basis == null) "Bản đã tải dùng số liệu làm tròn; định lượng và dinh dưỡng sau điều chỉnh có thể chênh nhẹ." else null)
}

private fun roundOffline(value: Double, factor: Double): Double = floor(value * factor + 0.5) / factor
private operator fun MacroMetrics.times(factor: Double) = MacroMetrics(kcal * factor, proteinG * factor, carbsG * factor, fatG * factor)
private fun MacroMetrics.rounded() = MacroMetrics(roundOffline(kcal, 10.0), roundOffline(proteinG, 10.0), roundOffline(carbsG, 10.0), roundOffline(fatG, 10.0))
