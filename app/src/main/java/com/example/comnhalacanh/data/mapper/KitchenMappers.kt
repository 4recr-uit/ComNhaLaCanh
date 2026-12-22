package com.example.comnhalacanh.data.mapper

import com.example.comnhalacanh.data.remote.dto.CalculationSummaryDto
import com.example.comnhalacanh.data.remote.dto.ChatHistoryDto
import com.example.comnhalacanh.data.remote.dto.ChatResponseDto
import com.example.comnhalacanh.data.remote.dto.CookingStepDto
import com.example.comnhalacanh.data.remote.dto.IngredientDto
import com.example.comnhalacanh.data.remote.dto.MacroMetricsDto
import com.example.comnhalacanh.data.remote.dto.MissingItemDto
import com.example.comnhalacanh.data.remote.dto.NutritionEstimateDto
import com.example.comnhalacanh.data.remote.dto.NutritionSourceDto
import com.example.comnhalacanh.data.remote.dto.PantryItemDto
import com.example.comnhalacanh.data.remote.dto.RecipeDetailDto
import com.example.comnhalacanh.data.remote.dto.RecipeIngredientDto
import com.example.comnhalacanh.data.remote.dto.RecipeMatchDto
import com.example.comnhalacanh.data.remote.dto.RecipePageDto
import com.example.comnhalacanh.data.remote.dto.RecipeSummaryDto
import com.example.comnhalacanh.data.remote.dto.RecommendationResponseDto
import com.example.comnhalacanh.data.remote.dto.TasteInputDto
import com.example.comnhalacanh.data.remote.dto.UnknownItemDto
import com.example.comnhalacanh.domain.model.ChatCalculationSummary
import com.example.comnhalacanh.domain.model.ChatHistoryMessage
import com.example.comnhalacanh.domain.model.ChatReply
import com.example.comnhalacanh.domain.model.CookingStep
import com.example.comnhalacanh.domain.model.IngredientCatalogItem
import com.example.comnhalacanh.domain.model.MacroMetrics
import com.example.comnhalacanh.domain.model.MatchGroup
import com.example.comnhalacanh.domain.model.MissingIngredient
import com.example.comnhalacanh.domain.model.NutritionEstimate
import com.example.comnhalacanh.domain.model.NutritionSource
import com.example.comnhalacanh.domain.model.NutritionStatus
import com.example.comnhalacanh.domain.model.RecipeDetail
import com.example.comnhalacanh.domain.model.RecipePage
import com.example.comnhalacanh.domain.model.RecipeRecommendationMatch
import com.example.comnhalacanh.domain.model.RecipeSummary
import com.example.comnhalacanh.domain.model.RecommendationResult
import com.example.comnhalacanh.domain.model.ScaledIngredient
import com.example.comnhalacanh.domain.model.UnknownIngredient
import com.example.comnhalacanh.ui.fridge.PantryItem
import com.example.comnhalacanh.ui.profile.TasteGroup
import com.example.comnhalacanh.ui.profile.TasteChoices
import com.example.comnhalacanh.ui.profile.TastePreferences

fun IngredientDto.toDomain(): IngredientCatalogItem = IngredientCatalogItem(
    id = id,
    name = name,
    state = state,
    stateLabel = stateLabel,
    category = category,
    defaultUnit = UnitMapper.toCanonicalCode(defaultUnit).ifBlank { "g" },
    supportedUnits = supportedUnits
        .map(UnitMapper::toCanonicalCode)
        .filter(String::isNotBlank)
        .distinct()
        .ifEmpty { listOf(UnitMapper.toCanonicalCode(defaultUnit).ifBlank { "g" }) },
    avoidTags = avoidTags,
)

fun RecipeSummaryDto.toDomain(): RecipeSummary = RecipeSummary(
    id = id,
    title = title,
    summary = summary,
    category = category,
    difficulty = difficulty,
    spiceLevel = spiceLevel,
    totalMinutes = totalMinutes,
    defaultServings = defaultServings.coerceAtLeast(1),
    imageUrl = imageUrl?.takeIf { it.isNotBlank() },
    tags = tags,
    source = source,
    sourceCategory = sourceCategory,
    rankKey = rankKey?.takeIf { it.isNotBlank() },
)

fun RecipePageDto.toDomain(): RecipePage = RecipePage(
    items = items.map(RecipeSummaryDto::toDomain),
    nextCursor = nextCursor?.takeIf { it.isNotBlank() },
    total = total,
    matchedScope = matchedScope?.takeIf { it.isNotBlank() },
    matchStage = matchStage?.takeIf { it.isNotBlank() },
)

fun RecipeIngredientDto.toDomain(): ScaledIngredient = ScaledIngredient(
    id = id,
    ingredientId = ingredientId,
    displayName = displayName,
    quantity = quantity,
    unit = unit,
    displayUnit = displayUnit.ifBlank { UnitMapper.toDisplayLabel(unit) },
    note = note,
    formatted = formatted,
    role = role,
)

fun CookingStepDto.toDomain(): CookingStep = CookingStep(
    id = id,
    order = order,
    instruction = instruction,
    imageUrl = imageUrl?.takeIf { it.isNotBlank() },
)

fun MacroMetricsDto.toDomain(): MacroMetrics = MacroMetrics(
    kcal = kcal,
    proteinG = proteinG,
    carbsG = carbsG,
    fatG = fatG,
)

fun NutritionSourceDto.toDomain(): NutritionSource = NutritionSource(
    code = code,
    name = name,
    version = version,
)

fun NutritionEstimateDto.toDomain(): NutritionEstimate = NutritionEstimate(
    status = when (status) {
        "complete" -> NutritionStatus.Complete
        "partial" -> NutritionStatus.Partial
        else -> NutritionStatus.InsufficientData
    },
    servings = servings.coerceAtLeast(1),
    perServing = perServing?.toDomain(),
    total = total?.toDomain(),
    uncalculatedItems = uncalculatedItems,
    assumptions = assumptions,
    sources = sources.map(NutritionSourceDto::toDomain),
    message = message,
    verificationStatus = verificationStatus,
    isUnverifiedCandidate = isUnverifiedCandidate,
    displayLabel = displayLabel,
    calculatedLineCount = calculatedLineCount,
    totalLineCount = totalLineCount,
    calculatedMainCount = calculatedMainCount,
    totalMainCount = totalMainCount,
    missingMainCount = missingMainCount,
    includedOptionalItems = includedOptionalItems,
    seasoningOrOptionalOnly = seasoningOrOptionalOnly,
    scopeLabel = scopeLabel,
)

fun RecipeDetailDto.toDomain(): RecipeDetail = RecipeDetail(
    offlineScaling = offlineScaling?.let { com.example.comnhalacanh.domain.model.OfflineScalingBasis(
        it.version, it.baseServings, it.ingredientQuantities, it.nutritionPerServing?.toDomain(),
    ) },
    id = id,
    title = title,
    summary = summary,
    category = category,
    difficulty = difficulty,
    spiceLevel = spiceLevel,
    totalMinutes = totalMinutes,
    defaultServings = defaultServings.coerceAtLeast(1),
    selectedServings = selectedServings.coerceAtLeast(1),
    imageUrl = imageUrl?.takeIf { it.isNotBlank() },
    source = source,
    tags = tags,
    ingredients = ingredients.map(RecipeIngredientDto::toDomain),
    steps = steps.map(CookingStepDto::toDomain).sortedBy { it.order },
    tips = tips,
    nutrition = nutrition.toDomain(),
    sourceCategory = sourceCategory,
)

fun MissingItemDto.toDomain(): MissingIngredient = MissingIngredient(
    ingredientId = ingredientId,
    displayName = displayName,
    requiredQty = requiredQty,
    availableQty = availableQty,
    missingQty = missingQty,
    unit = unit,
    displayUnit = displayUnit.ifBlank { UnitMapper.toDisplayLabel(unit) },
    note = note,
    formatted = formatted,
)

fun UnknownItemDto.toDomain(): UnknownIngredient = UnknownIngredient(
    ingredientId = ingredientId,
    displayName = displayName,
    requiredQty = requiredQty,
    unit = unit,
    displayUnit = displayUnit.ifBlank { UnitMapper.toDisplayLabel(unit) },
    prompt = prompt,
)

fun String.toMatchGroup(): MatchGroup = when (this) {
    "cook_now" -> MatchGroup.CookNow
    "need_check" -> MatchGroup.NeedCheck
    else -> MatchGroup.NeedMore
}

fun RecipeMatchDto.toDomain(): RecipeRecommendationMatch = RecipeRecommendationMatch(
    recipe = recipe.toDomain(),
    group = group.toMatchGroup(),
    servings = servings.coerceAtLeast(1),
    reason = reason,
    matchedMainCount = matchedMainCount,
    totalMainCount = totalMainCount,
    missingItems = missingItems.map(MissingItemDto::toDomain),
    unknownItems = unknownItems.map(UnknownItemDto::toDomain),
    seasoningNotes = seasoningNotes,
)

fun RecommendationResponseDto.toDomain(): RecommendationResult = RecommendationResult(
    servings = servings.coerceAtLeast(1),
    emptyPantry = emptyPantry,
    filteredOutAll = filteredOutAll,
    message = message,
    cookNow = cookNow.map(RecipeMatchDto::toDomain),
    needCheck = needCheck.map(RecipeMatchDto::toDomain),
    needMore = needMore.map(RecipeMatchDto::toDomain),
    generalSuggestions = generalSuggestions.map(RecipeSummaryDto::toDomain),
)

fun CalculationSummaryDto.toDomain(): ChatCalculationSummary = ChatCalculationSummary(
    recipeId = recipeId,
    servings = servings?.takeIf { it > 0 } ?: 0,
    group = group.toMatchGroup(),
    reason = reason,
    missingItems = missingItems.map(MissingItemDto::toDomain),
    unknownItems = unknownItems.map(UnknownItemDto::toDomain),
    seasoningNotes = seasoningNotes,
)

fun ChatResponseDto.toDomain(): ChatReply = ChatReply(
    turnId = turnId,
    reply = reply,
    recipes = recipes.map(RecipeSummaryDto::toDomain),
    calculation = calculation?.toDomain(),
    nutrition = nutrition?.toDomain(),
)

fun PantryItem.toDto(): PantryItemDto {
    val validQty = quantity?.takeIf { it.isFinite() && it > 0.0 }
    val canonicalUnit = if (validQty != null) {
        UnitMapper.toCanonicalCode(unit).takeIf { it.isNotBlank() }
    } else {
        null
    }
    return PantryItemDto(
        ingredientId = ingredientId,
        quantity = validQty,
        unit = canonicalUnit,
    )
}

fun ChatHistoryMessage.toDto(): ChatHistoryDto = ChatHistoryDto(
    role = role,
    content = content,
)

object TasteMapper {
    private val spiceIds = TasteChoices.filter { it.group == TasteGroup.Spice }.map { it.id }.toSet()
    private val favoriteIds = TasteChoices.filter { it.group == TasteGroup.Favorites }.map { it.id }.toSet()
    private val avoidedIds = TasteChoices.filter { it.group == TasteGroup.Avoided }.map { it.id }.toSet()

    fun toDto(tastes: TastePreferences): TasteInputDto? {
        if (tastes.isEmpty) return null
        val spice = tastes.selected.firstOrNull { it in spiceIds }
        val preferred = tastes.selected.filter { it in favoriteIds }.takeIf { it.isNotEmpty() }
        val avoided = tastes.selected.filter { it in avoidedIds }.takeIf { it.isNotEmpty() }
        if (spice == null && preferred == null && avoided == null) return null
        return TasteInputDto(
            spiceLevel = spice,
            preferredTags = preferred,
            avoided = avoided,
        )
    }
}
