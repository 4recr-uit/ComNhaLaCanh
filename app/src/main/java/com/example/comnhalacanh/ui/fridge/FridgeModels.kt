package com.example.comnhalacanh.ui.fridge

import com.example.comnhalacanh.ui.home.HomeRecipe
import kotlinx.serialization.Serializable

@Serializable
data class PantryItem(
    val ingredientId: String,
    val quantity: Double?,
    val unit: String,
    val displayName: String? = null,
    val stateLabel: String? = null,
    val supportedUnits: List<String> = emptyList(),
)

data class Ingredient(val id: String, val name: String, val units: List<String>, val aliases: List<String>)

val Ingredients = listOf(
    Ingredient("pork-belly", "thịt ba chỉ", listOf("g", "kg"), listOf("thịt heo", "ba chỉ")),
    Ingredient("egg", "trứng gà", listOf("quả"), listOf("trứng")),
    Ingredient("coconut-water", "nước dừa", listOf("ml", "l"), listOf()),
    Ingredient("shallot", "hành tím", listOf("củ"), listOf()),
    Ingredient("fish-sauce", "nước mắm", listOf("ml", "thìa cà phê", "thìa canh"), listOf()),
    Ingredient("sugar", "đường", listOf("g", "thìa canh"), listOf()),
    Ingredient("pepper", "tiêu", listOf("g"), listOf("hạt tiêu")),
    Ingredient("water-spinach", "rau muống", listOf("g", "kg"), listOf("rau muống")),
    Ingredient("garlic", "tỏi", listOf("tép"), listOf()),
    Ingredient("soy-sauce", "nước tương", listOf("ml", "thìa canh"), listOf("xì dầu")),
    Ingredient("water", "nước", listOf("ml", "l"), listOf()),
    Ingredient("shrimp", "tôm tươi", listOf("g", "kg"), listOf("tôm")),
    Ingredient("rau-ngot", "rau ngót", listOf("g", "kg"), listOf()),
    Ingredient("cooking-oil", "dầu ăn", listOf("ml", "thìa cà phê", "thìa canh"), listOf("dầu")),
    Ingredient("salt", "muối", listOf("g"), listOf()),
    Ingredient("fried-tofu", "đậu hũ chiên", listOf("miếng"), listOf("đậu phụ chiên")),
    Ingredient("tofu", "đậu hũ", listOf("miếng"), listOf("đậu phụ")),
    Ingredient("tomato", "cà chua", listOf("quả"), listOf()),
    Ingredient("scallion", "hành lá", listOf("nhánh"), listOf("hành")),
)

fun formatQuantity(value: Double): String {
    val rounded = kotlin.math.round(value * 100.0) / 100.0
    if (value != 0.0 && rounded == 0.0) return if (value > 0) "<0,01" else ">-0,01"
    val plain = if (rounded % 1.0 == 0.0) rounded.toLong().toString() else rounded.toString().trimEnd('0').trimEnd('.')
    return plain.replace('.', ',')
}

enum class MatchStatus { Ready, Check, Missing }

data class RecipeMatch(val recipe: HomeRecipe, val status: MatchStatus, val missing: List<String>, val check: List<String>)
