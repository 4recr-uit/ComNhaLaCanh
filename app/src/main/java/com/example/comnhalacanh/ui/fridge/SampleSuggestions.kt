package com.example.comnhalacanh.ui.fridge

import com.example.comnhalacanh.ui.home.HomeRecipe
import com.example.comnhalacanh.ui.home.HomeRecipes
import com.example.comnhalacanh.ui.profile.TastePreferences
import com.example.comnhalacanh.ui.recipe.SampleRecipeDetails

private data class Need(val id: String, val amount: Double?, val unit: String)

private val recipeNeeds = mapOf(
    "thit-kho-trung" to listOf(
        Need("pork-belly", 500.0, "g"), Need("egg", 4.0, "quả"),
        Need("coconut-water", 400.0, "ml"), Need("shallot", 2.0, "củ"),
        Need("fish-sauce", 2.0, "thìa canh"), Need("sugar", 1.0, "thìa canh"),
        Need("pepper", null, "vừa đủ"),
    ),
    "canh-rau-ngot" to listOf(
        Need("rau-ngot", 250.0, "g"), Need("shrimp", 150.0, "g"),
        Need("shallot", 1.0, "củ"), Need("water", 800.0, "ml"),
        Need("cooking-oil", 1.0, "thìa cà phê"), Need("fish-sauce", 1.0, "thìa cà phê"),
        Need("salt", null, "vừa đủ"),
    ),
    "rau-muong" to listOf(
        Need("water-spinach", 400.0, "g"), Need("garlic", 5.0, "tép"),
        Need("cooking-oil", 1.0, "thìa canh"), Need("soy-sauce", 1.0, "thìa canh"),
        Need("salt", null, "vừa đủ"),
    ),
    "dau-hu" to listOf(
        Need("fried-tofu", 3.0, "miếng"), Need("tomato", 3.0, "quả"),
        Need("shallot", 1.0, "củ"), Need("scallion", 2.0, "nhánh"),
        Need("cooking-oil", 1.0, "thìa canh"), Need("soy-sauce", 1.0, "thìa canh"),
        Need("water", 100.0, "ml"), Need("salt", null, "vừa đủ"),
        Need("sugar", null, "vừa đủ"),
    ),
)

private val ingredientNames = Ingredients.associate { it.id to it.name }

private fun scaled(need: Need, servings: Int, baseServings: Int): String =
    if (need.amount == null) "Vừa đủ"
    else "${formatQuantity(need.amount * servings.coerceAtLeast(1) / baseServings)} ${need.unit}"

fun scaledIngredients(recipeId: String, servings: Int): List<Pair<String, String>> {
    val base = SampleRecipeDetails[recipeId]?.servings ?: return emptyList()
    return recipeNeeds[recipeId].orEmpty().mapNotNull { need ->
        ingredientNames[need.id]?.let { name ->
            name.replaceFirstChar { it.uppercase() } to scaled(need, servings, base)
        }
    }
}

private fun toBase(quantity: Double, unit: String): Pair<Double, String> = when (unit.trim().lowercase()) {
    "kg" -> quantity * 1000.0 to "g"
    "l", "litre", "liter" -> quantity * 1000.0 to "ml"
    "thìa cà phê" -> quantity * 5.0 to "ml"
    "thìa canh" -> quantity * 15.0 to "ml"
    else -> quantity to unit.trim().lowercase()
}

private fun displayDeficit(value: Double, unit: String): String {
    val base = when (unit.trim().lowercase()) {
        "kg" -> value / 1000.0 to "kg"
        "l", "litre", "liter" -> value / 1000.0 to unit
        "thìa cà phê" -> value / 5.0 to "thìa cà phê"
        "thìa canh" -> when {
            value % 5.0 < 1e-8 -> value / 5.0 to "thìa cà phê"
            else -> value to "ml"
        }
        else -> value to unit
    }
    val amount = formatQuantity(base.first)
    return "$amount ${base.second}"
}

fun matchRecipe(recipe: HomeRecipe, items: List<PantryItem>, servings: Int): RecipeMatch {
    val needs = recipeNeeds[recipe.id].orEmpty()
    val base = SampleRecipeDetails[recipe.id]?.servings ?: 1
    val missing = mutableListOf<String>()
    val check = mutableListOf<String>()
    needs.forEach { need ->
        val name = ingredientNames[need.id] ?: need.id
        val requested = need.amount?.times(servings.coerceAtLeast(1).toDouble() / base)
        val stocks = items.filter { it.ingredientId == need.id }
        if (stocks.isEmpty()) {
            if (requested == null) missing += name
            else missing += "${formatQuantity(requested)} ${need.unit} $name"
            return@forEach
        }
        // A to-taste ingredient only needs to be present; its quantity is not measured.
        if (requested == null) return@forEach

        val target = toBase(requested, need.unit)
        val measured = stocks.mapNotNull { stock ->
            val quantity = stock.quantity ?: return@mapNotNull null
            val converted = toBase(quantity, stock.unit)
            converted.takeIf { it.second == target.second }?.first
        }.sum()
        // Unknown duplicate entries do not invalidate a sufficient measured total.
        if (measured + 1e-8 >= target.first) return@forEach

        val hasUnknown = stocks.any { it.quantity == null }
        val hasUnconvertible = stocks.any { stock ->
            stock.quantity != null && toBase(stock.quantity, stock.unit).second != target.second
        }
        if (hasUnknown || hasUnconvertible) {
            check += "$name (cần ${formatQuantity(requested)} ${need.unit})"
            return@forEach
        }
        val deficit = target.first - measured
        if (deficit > 1e-8) missing += "${displayDeficit(deficit, need.unit)} $name"
    }
    val status = when {
        missing.isNotEmpty() -> MatchStatus.Missing
        check.isNotEmpty() -> MatchStatus.Check
        else -> MatchStatus.Ready
    }
    return RecipeMatch(recipe, status, missing, check)
}

fun sampleSuggestions(items: List<PantryItem>, servings: Int, maxMinutes: Int, tastes: TastePreferences): List<RecipeMatch> {
    val avoided = tastes.selected.toSet()
    val avoidIds = buildSet {
        if ("shrimp" in avoided) add("shrimp")
        if ("peanut" in avoided) add("peanut")
        if ("mushroom" in avoided) add("mushroom")
    }
    val favored = tastes.selected.toSet()
    return HomeRecipes.asSequence()
        .filter { maxMinutes <= 0 || it.minutes <= maxMinutes }
        .filter { recipe -> recipeNeeds[recipe.id].orEmpty().none { it.id in avoidIds } }
        .map { matchRecipe(it, items, servings) }
        .sortedWith(if (items.isEmpty()) {
            if (favored.isEmpty()) {
                compareBy { HomeRecipes.indexOf(it.recipe) }
            } else {
                compareByDescending<RecipeMatch> { preferenceScore(it.recipe.id, favored) }
                    .thenBy { HomeRecipes.indexOf(it.recipe) }
            }
        } else
            compareBy<RecipeMatch> { it.status.ordinal }
                .thenByDescending { mainIngredientCoverage(it.recipe, items) }
                .thenBy { it.missing.size }
                .thenByDescending { preferenceScore(it.recipe.id, favored) }
                .thenBy { it.recipe.minutes }
                .thenBy { HomeRecipes.indexOf(it.recipe) })
        .toList()
}

private fun mainIngredientCoverage(recipe: HomeRecipe, items: List<PantryItem>): Double {
    val ids = when (recipe.id) {
        "thit-kho-trung" -> listOf("pork-belly", "egg")
        "canh-rau-ngot" -> listOf("rau-ngot", "shrimp")
        "rau-muong" -> listOf("water-spinach")
        "dau-hu" -> listOf("fried-tofu", "tomato")
        else -> emptyList()
    }
    return ids.count { id -> items.any { it.ingredientId == id } }.toDouble() / ids.size.coerceAtLeast(1)
}

private fun preferenceScore(id: String, selected: Set<String>): Int = when (id) {
    "thit-kho-trung" -> if ("braised" in selected || "rich" in selected) 1 else 0
    "canh-rau-ngot" -> if ("soup" in selected) 1 else 0
    "rau-muong" -> if ("vegetables" in selected) 1 else 0
    else -> 0
}
