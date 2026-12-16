package com.example.comnhalacanh.ui.ai

import android.content.res.Resources
import com.example.comnhalacanh.R
import com.example.comnhalacanh.data.GuestKitchen
import com.example.comnhalacanh.ui.fridge.*
import com.example.comnhalacanh.ui.home.HomeRecipe
import com.example.comnhalacanh.ui.home.normalizeSearch
import com.example.comnhalacanh.ui.recipe.SampleRecipeDetails

/** Build the local response once so editing the fridge never rewrites an earlier conversation. */
internal fun Resources.kitchenDemo(
    prompt: String, kitchen: GuestKitchen, recipe: HomeRecipe?, servings: Int, retry: Boolean = false,
): DemoReply {
    val generic = sampleAiReply(prompt, retry)
    if (recipe != null && !retry) {
        val text = normalizeSearch(prompt)
        val count = Regex("""\b(\d{1,2})\s*(?:nguoi|phan|khau phan)\b""").find(text)
            ?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it in 1..12 } ?: servings
        val match = sampleSuggestions(kitchen.items, count, 0, kitchen.tastes).find { it.recipe.id == recipe.id }
            ?: return DemoReply(DemoReplyKind.Ingredients, text = getString(R.string.kitchen_ai_blocked))
        val details = SampleRecipeDetails.getValue(recipe.id)
        val body = when {
            "meo" in text -> getStringArray(details.tips).first()
            "cach nau" in text || "cach lam" in text -> getStringArray(details.steps).joinToString("\n")
            else -> {
                val heading = getString(R.string.kitchen_ai_context, getString(recipe.title), count)
                val lines = mutableListOf(heading)
                if (kitchen.items.isEmpty()) {
                    lines += scaledIngredients(recipe.id, count).map { (name, amount) -> "$name · $amount" }
                } else {
                    if (match.status == MatchStatus.Ready) lines += getString(R.string.kitchen_ready_for, count)
                    if (match.missing.isNotEmpty()) lines += getString(R.string.kitchen_shortage, match.missing.joinToString())
                    if (match.check.isNotEmpty()) lines += getString(R.string.kitchen_verify, match.check.joinToString())
                }
                lines.joinToString("\n")
            }
        }
        return DemoReply(DemoReplyKind.Ingredients, listOf(recipe.id), body)
    }
    if (generic.kind == DemoReplyKind.Unavailable) return generic
    val candidates = sampleSuggestions(kitchen.items, kitchen.servings, kitchen.maxMinutes, kitchen.tastes).map { it.recipe.id }
    val ids = if (generic.kind == DemoReplyKind.Meal) candidates.take(2) else generic.recipeIds.filter { it in candidates }
    if (ids.isEmpty()) return DemoReply(generic.kind, text = getString(R.string.kitchen_ai_empty))
    return generic.copy(recipeIds = ids, text = if (generic.kind == DemoReplyKind.Meal)
        getString(R.string.kitchen_ai_meals, kitchen.servings) else null)
}
