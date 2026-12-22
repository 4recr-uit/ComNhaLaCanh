package com.example.comnhalacanh.domain.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Immutable
@Serializable
data class IngredientCatalogItem(
    val id: String,
    val name: String,
    val state: String = "",
    val stateLabel: String = "",
    val category: String = "",
    val defaultUnit: String = "g",
    val supportedUnits: List<String> = listOf("g"),
    val avoidTags: List<String> = emptyList(),
)

@Serializable
enum class RecipeSearchScope(val apiValue: String) {
    Auto("auto"),
    Title("title"),
    Ingredient("ingredient"),
}

@Immutable
@Serializable
data class RecipeSummary(
    val id: String,
    val title: String,
    val summary: String = "",
    val category: String = "",
    val difficulty: String = "",
    val spiceLevel: String = "",
    val totalMinutes: Int? = null,
    val defaultServings: Int = 2,
    val imageUrl: String? = null,
    val tags: List<String> = emptyList(),
    val source: String = "",
    val sourceCategory: String = "",
    val rankKey: String? = null,
)

@Immutable
@Serializable
data class RecipePage(
    val items: List<RecipeSummary>,
    val nextCursor: String? = null,
    val total: Int = items.size,
    val matchedScope: String? = null,
    val matchStage: String? = null,
)

fun searchStagePriority(matchStage: String?, matchedScope: String?): Int = when (matchStage) {
    "strict_title" -> 0
    "strict_ingredient" -> 1
    "relaxed_title" -> 2
    "relaxed_ingredient" -> 3
    else -> when (matchedScope) {
        RecipeSearchScope.Title.apiValue -> 0
        RecipeSearchScope.Ingredient.apiValue -> 1
        else -> 99
    }
}

@Immutable
@Serializable
data class ScaledIngredient(
    val id: String,
    val ingredientId: String,
    val displayName: String,
    val quantity: Double? = null,
    val unit: String = "",
    val displayUnit: String = "",
    val note: String = "",
    val formatted: String = "",
    val role: String = "",
)

@Immutable
@Serializable
data class CookingStep(
    val id: String,
    val order: Int,
    val instruction: String,
    val imageUrl: String? = null,
)

@Serializable
enum class NutritionStatus {
    Complete,
    Partial,
    InsufficientData,
}

@Immutable
@Serializable
data class MacroMetrics(
    val kcal: Double,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
)

@Immutable
@Serializable
data class NutritionSource(
    val code: String,
    val name: String,
    val version: String,
)

@Immutable
@Serializable
data class NutritionEstimate(
    val status: NutritionStatus,
    val servings: Int,
    val perServing: MacroMetrics? = null,
    val total: MacroMetrics? = null,
    val uncalculatedItems: List<String> = emptyList(),
    val assumptions: List<String> = emptyList(),
    val sources: List<NutritionSource> = emptyList(),
    val message: String = "",
    val verificationStatus: String = "",
    val isUnverifiedCandidate: Boolean = false,
    val displayLabel: String = "",
    val calculatedLineCount: Int = 0,
    val totalLineCount: Int = 0,
    val calculatedMainCount: Int = 0,
    val totalMainCount: Int = 0,
    val missingMainCount: Int = 0,
    val includedOptionalItems: List<String> = emptyList(),
    val seasoningOrOptionalOnly: Boolean = false,
    val scopeLabel: String = "",
)

@Immutable
@Serializable
data class OfflineScalingBasis(
    val version: Int,
    val baseServings: Int,
    val ingredientQuantities: Map<String, Double>,
    val nutritionPerServing: MacroMetrics? = null,
)

@Immutable
@Serializable
data class RecipeDetail(
    val id: String,
    val title: String,
    val summary: String = "",
    val category: String = "",
    val difficulty: String = "",
    val spiceLevel: String = "",
    val totalMinutes: Int? = null,
    val defaultServings: Int = 1,
    val selectedServings: Int = 1,
    val imageUrl: String? = null,
    val source: String = "",
    val tags: List<String> = emptyList(),
    val ingredients: List<ScaledIngredient> = emptyList(),
    val steps: List<CookingStep> = emptyList(),
    val tips: List<String> = emptyList(),
    val nutrition: NutritionEstimate = NutritionEstimate(
        status = NutritionStatus.InsufficientData,
        servings = 1,
    ),
    val offlineScaling: OfflineScalingBasis? = null,
    val sourceCategory: String = "",
) {
    fun toSummary(): RecipeSummary = RecipeSummary(
        id = id,
        title = title,
        summary = summary,
        category = category,
        difficulty = difficulty,
        spiceLevel = spiceLevel,
        totalMinutes = totalMinutes,
        defaultServings = defaultServings,
        imageUrl = imageUrl,
        tags = tags,
        source = source,
        sourceCategory = sourceCategory,
    )
}

@Serializable
enum class MatchGroup {
    CookNow,
    NeedCheck,
    NeedMore,
}

@Immutable
@Serializable
data class MissingIngredient(
    val ingredientId: String,
    val displayName: String,
    val requiredQty: Double? = null,
    val availableQty: Double? = null,
    val missingQty: Double? = null,
    val unit: String = "",
    val displayUnit: String = "",
    val note: String = "",
    val formatted: String = "",
)

@Immutable
@Serializable
data class UnknownIngredient(
    val ingredientId: String,
    val displayName: String,
    val requiredQty: Double? = null,
    val unit: String = "",
    val displayUnit: String = "",
    val prompt: String = "",
)

@Immutable
@Serializable
data class RecipeRecommendationMatch(
    val recipe: RecipeSummary,
    val group: MatchGroup,
    val servings: Int,
    val reason: String,
    val matchedMainCount: Int,
    val totalMainCount: Int,
    val missingItems: List<MissingIngredient>,
    val unknownItems: List<UnknownIngredient>,
    val seasoningNotes: List<String>,
)

@Immutable
@Serializable
data class RecommendationResult(
    val servings: Int,
    val emptyPantry: Boolean,
    val filteredOutAll: Boolean,
    val message: String,
    val cookNow: List<RecipeRecommendationMatch>,
    val needCheck: List<RecipeRecommendationMatch>,
    val needMore: List<RecipeRecommendationMatch>,
    val generalSuggestions: List<RecipeSummary>,
) {
    val allMatches: List<RecipeRecommendationMatch>
        get() = cookNow + needCheck + needMore
}

@Immutable
data class ChatHistoryMessage(
    val role: String,
    val content: String,
)

@Immutable
data class ChatCalculationSummary(
    val recipeId: String,
    val servings: Int,
    val group: MatchGroup,
    val reason: String,
    val missingItems: List<MissingIngredient>,
    val unknownItems: List<UnknownIngredient>,
    val seasoningNotes: List<String>,
)

@Immutable
data class ChatReply(
    val turnId: String,
    val reply: String,
    val recipes: List<RecipeSummary>,
    val calculation: ChatCalculationSummary? = null,
    val nutrition: NutritionEstimate? = null,
)

@Immutable
data class CachedData<T>(
    val data: T,
    val isFromCache: Boolean = false,
    val warningMessage: String? = null,
)

@Immutable
data class RecipeBatchResult(
    val recipes: List<RecipeSummary>,
    val missingIds: List<String> = emptyList(),
)
