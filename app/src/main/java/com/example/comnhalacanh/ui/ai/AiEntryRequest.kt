package com.example.comnhalacanh.ui.ai

import androidx.compose.runtime.saveable.listSaver

/** Only public recipe context crosses the sign-in boundary, never pantry, tastes or history. */
data class AiEntryRequest(
    val recipeId: String? = null,
    val recipeTitle: String? = null,
    val servings: Int? = null,
) {
    companion object {
        val Saver = listSaver<AiEntryRequest?, Any>(
            save = { listOf(it != null, it?.recipeId.orEmpty(), it?.recipeTitle.orEmpty(), it?.servings ?: 0) },
            restore = { if (it[0] as Boolean) AiEntryRequest(
                (it[1] as String).ifBlank { null }, (it[2] as String).ifBlank { null },
                (it[3] as Int).takeIf { count -> count in 1..50 },
            ) else null },
        )
    }
}
