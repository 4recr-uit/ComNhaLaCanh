package com.example.comnhalacanh.data.remote.dto

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable

@Serializable
data class HealthResponseDto(
    val status: String = "",
)

@Serializable
data class IngredientDto(
    val id: String,
    val name: String,
    val state: String = "",
    val stateLabel: String = "",
    val category: String = "",
    val defaultUnit: String = "g",
    val supportedUnits: List<String> = emptyList(),
    val avoidTags: List<String> = emptyList(),
)

@Serializable
data class IngredientListResponseDto(
    val items: List<IngredientDto> = emptyList(),
)

@Serializable
data class RecipeSummaryDto(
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

@Serializable
data class RecipePageDto(
    val items: List<RecipeSummaryDto> = emptyList(),
    val nextCursor: String? = null,
    val total: Int = 0,
    val matchedScope: String? = null,
    val matchStage: String? = null,
)

@Serializable
data class RecipeIngredientDto(
    val id: String = "",
    val ingredientId: String = "",
    val displayName: String,
    val quantity: Double? = null,
    val unit: String = "",
    val displayUnit: String = "",
    val note: String = "",
    val formatted: String = "",
    val role: String = "",
)

@Serializable
data class CookingStepDto(
    val id: String = "",
    val order: Int = 0,
    val instruction: String = "",
    val imageUrl: String? = null,
)

@Serializable
data class MacroMetricsDto(
    val kcal: Double,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
)

@Serializable
data class NutritionSourceDto(
    val code: String = "",
    val name: String = "",
    val version: String = "",
)

@Serializable
data class NutritionEstimateDto(
    val status: String = "insufficient_data",
    val servings: Int = 1,
    val perServing: MacroMetricsDto? = null,
    val total: MacroMetricsDto? = null,
    val uncalculatedItems: List<String> = emptyList(),
    val assumptions: List<String> = emptyList(),
    val sources: List<NutritionSourceDto> = emptyList(),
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

@Serializable
data class OfflineScalingBasisDto(
    val version: Int,
    val baseServings: Int,
    val ingredientQuantities: Map<String, Double>,
    val nutritionPerServing: MacroMetricsDto? = null,
)

@Serializable
data class RecipeDetailDto(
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
    val ingredients: List<RecipeIngredientDto> = emptyList(),
    val steps: List<CookingStepDto> = emptyList(),
    val tips: List<String> = emptyList(),
    val nutrition: NutritionEstimateDto = NutritionEstimateDto(),
    val offlineScaling: OfflineScalingBasisDto? = null,
    val sourceCategory: String = "",
)

@Serializable
data class PantryItemDto(
    val ingredientId: String,
    val state: String? = null,
    val quantity: Double? = null,
    val unit: String? = null,
)

@Serializable
data class TasteInputDto(
    val spiceLevel: String? = null,
    val preferredTags: List<String>? = null,
    val avoided: List<String>? = null,
)

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class RecommendationRequestDto(
    @EncodeDefault val servings: Int,
    @EncodeDefault val pantry: List<PantryItemDto>,
    val maxMinutes: Int? = null,
    val category: String? = null,
    val taste: TasteInputDto? = null,
)

@Serializable
data class MissingItemDto(
    val ingredientId: String = "",
    val displayName: String = "",
    val requiredQty: Double? = null,
    val availableQty: Double? = null,
    val missingQty: Double? = null,
    val unit: String = "",
    val displayUnit: String = "",
    val note: String = "",
    val formatted: String = "",
)

@Serializable
data class UnknownItemDto(
    val ingredientId: String = "",
    val displayName: String = "",
    val requiredQty: Double? = null,
    val unit: String = "",
    val displayUnit: String = "",
    val prompt: String = "",
)

@Serializable
data class RecipeMatchDto(
    val recipe: RecipeSummaryDto,
    val group: String = "need_more",
    val servings: Int = 2,
    val reason: String = "",
    val matchedMainCount: Int = 0,
    val totalMainCount: Int = 0,
    val missingItems: List<MissingItemDto> = emptyList(),
    val unknownItems: List<UnknownItemDto> = emptyList(),
    val seasoningNotes: List<String> = emptyList(),
)

@Serializable
data class RecommendationResponseDto(
    val servings: Int = 2,
    val emptyPantry: Boolean = false,
    val filteredOutAll: Boolean = false,
    val message: String = "",
    val cookNow: List<RecipeMatchDto> = emptyList(),
    val needCheck: List<RecipeMatchDto> = emptyList(),
    val needMore: List<RecipeMatchDto> = emptyList(),
    val generalSuggestions: List<RecipeSummaryDto> = emptyList(),
)

@Serializable
data class ChatHistoryDto(
    val role: String,
    val content: String,
)

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class ChatRequestDto(
    @EncodeDefault val turnId: String,
    @EncodeDefault val message: String,
    val recipeId: String? = null,
    val servings: Int? = null,
    val pantry: List<PantryItemDto>? = null,
    val taste: TasteInputDto? = null,
    val history: List<ChatHistoryDto>? = null,
)

@Serializable
data class CalculationSummaryDto(
    val recipeId: String = "",
    val servings: Int? = null,
    val group: String = "",
    val reason: String = "",
    val missingItems: List<MissingItemDto> = emptyList(),
    val unknownItems: List<UnknownItemDto> = emptyList(),
    val seasoningNotes: List<String> = emptyList(),
)

@Serializable
data class ChatResponseDto(
    val turnId: String = "",
    val reply: String = "",
    val recipes: List<RecipeSummaryDto> = emptyList(),
    val calculation: CalculationSummaryDto? = null,
    val nutrition: NutritionEstimateDto? = null,
)

@Serializable
data class ApiErrorEnvelopeDto(
    val error: ApiErrorDto,
)

@Serializable
data class ApiErrorDto(
    val code: String = "UNKNOWN",
    val message: String = "",
    val fieldErrors: Map<String, String> = emptyMap(),
    val retryable: Boolean? = null,
    val requestId: String = "",
)
