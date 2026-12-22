package com.example.comnhalacanh

import android.content.SharedPreferences
import com.example.comnhalacanh.data.local.SeedFallbackCatalog
import com.example.comnhalacanh.data.mapper.TasteMapper
import com.example.comnhalacanh.data.repository.ChatRepository
import com.example.comnhalacanh.data.repository.DefaultKitchenRepository
import com.example.comnhalacanh.data.repository.IngredientRepository
import com.example.comnhalacanh.data.repository.KitchenRepository
import com.example.comnhalacanh.data.repository.RecipeRepository
import com.example.comnhalacanh.data.repository.RecommendationRepository
import com.example.comnhalacanh.di.AppContainer
import com.example.comnhalacanh.domain.model.AppError
import com.example.comnhalacanh.domain.model.AppErrorKind
import com.example.comnhalacanh.domain.model.AppException
import com.example.comnhalacanh.domain.model.CachedData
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
import com.example.comnhalacanh.domain.model.RecipeBatchResult
import com.example.comnhalacanh.domain.model.RecipeDetail
import com.example.comnhalacanh.domain.model.RecipePage
import com.example.comnhalacanh.domain.model.RecipeRecommendationMatch
import com.example.comnhalacanh.domain.model.RecipeSummary
import com.example.comnhalacanh.domain.model.RecommendationResult
import com.example.comnhalacanh.domain.model.ScaledIngredient
import com.example.comnhalacanh.domain.model.UnknownIngredient
import com.example.comnhalacanh.ui.discover.allVietnameseTokensMatch
import com.example.comnhalacanh.ui.discover.tokenizeVietnameseSearch
import com.example.comnhalacanh.ui.fridge.PantryItem
import com.example.comnhalacanh.ui.fridge.formatQuantity
import com.example.comnhalacanh.ui.home.normalizeSearch
import com.example.comnhalacanh.ui.profile.TastePreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.round

class FakeTestContainer(
    preferences: SharedPreferences? = null,
    var chatOffline503: Boolean = false,
) : AppContainer {
    var chatRequestCount = 0
    var lastChatPantry: List<PantryItem> = emptyList()
    var lastChatServings: Int? = null
    override val kitchenRepository: KitchenRepository = DefaultKitchenRepository(preferences)

    private val catalogItems = SeedFallbackCatalog.items

    override val ingredientRepository: IngredientRepository = object : IngredientRepository {
        override val catalogSnapshot: StateFlow<Map<String, IngredientCatalogItem>> =
            MutableStateFlow(SeedFallbackCatalog.byId).asStateFlow()

        override suspend fun searchIngredients(query: String, limit: Int): CachedData<List<IngredientCatalogItem>> {
            val terms = normalizeSearch(query).split(Regex("\\s+")).filter(String::isNotBlank)
            val matched = if (terms.isEmpty()) catalogItems else catalogItems.filter { item ->
                val searchable = normalizeSearch("${item.name} ${item.id} ${item.stateLabel}")
                terms.all { it in searchable }
            }
            return CachedData(matched.take(limit), isFromCache = false)
        }
    }

    private val sampleRecipes = listOf(
        RecipeSummary("thit-kho-trung", "Thịt kho trứng", "Đậm đà, mềm thơm, quen thuộc trong bữa cơm nhà.", "main", "easy", "none", 45, 4, tags = listOf("braised", "rich"), source = "editorial-com-nha-v1"),
        RecipeSummary("canh-rau-ngot", "Canh rau ngót tôm", "Thanh nhẹ, ngọt dịu, thêm xanh cho mâm cơm.", "soup", "easy", "none", 20, 3, tags = listOf("soup", "vegetables", "less_sweet"), source = "editorial-com-nha-v1"),
        RecipeSummary("rau-muong", "Rau muống xào tỏi", "Giòn xanh, thơm tỏi, một món rau thật dễ thương.", "vegetable", "easy", "none", 15, 3, tags = listOf("vegetables", "less_sweet"), source = "editorial-com-nha-v1"),
        RecipeSummary("dau-hu", "Đậu hũ sốt cà chua", "Mềm béo, chua dịu, giản đơn mà đưa cơm.", "vegetable", "easy", "none", 20, 3, tags = listOf("vegetables", "rich"), source = "editorial-com-nha-v1"),
        RecipeSummary("trung-chien-hanh", "Trứng chiên hành lá", "Nhanh gọn, thơm bùi, hợp bữa cơm bận rộn.", "main", "easy", "none", 10, 2, tags = listOf("less_sweet"), source = "editorial-com-nha-v1"),
    )

    private val ingredientTermsByRecipe = mapOf(
        "thit-kho-trung" to listOf("Thịt ba chỉ", "Trứng gà", "Nước dừa", "Hành tím", "Nước mắm", "Đường", "Tiêu"),
        "canh-rau-ngot" to listOf("Rau ngót", "Tôm tươi", "Hành tím", "Nước", "Dầu ăn", "Nước mắm", "Muối"),
        "rau-muong" to listOf("Rau muống", "Tỏi", "Dầu ăn", "Nước tương", "Muối"),
        "dau-hu" to listOf("Đậu hũ chiên", "Cà chua", "Hành tím", "Hành lá", "Dầu ăn", "Nước tương", "Nước", "Muối", "Đường"),
        "trung-chien-hanh" to listOf("Trứng gà", "Hành lá", "Dầu ăn", "Nước mắm", "Tiêu"),
    )

    override val recipeRepository: RecipeRepository = object : RecipeRepository {
        override val knownRecipes = MutableStateFlow(sampleRecipes.associateBy { it.id }).asStateFlow()

        override suspend fun getRecipes(
            query: String, category: String?, maxMinutes: Int?, ids: List<String>?,
            sort: String, cursor: String?, pageSize: Int, scope: String?,
        ): CachedData<RecipePage> {
            val idSet = ids?.toSet()
            val candidates = sampleRecipes.filter { rec ->
                (category.isNullOrBlank() || category == "all" || rec.category == category) &&
                    (maxMinutes == null || maxMinutes <= 0 || (rec.totalMinutes ?: Int.MAX_VALUE) <= maxMinutes) &&
                    (idSet == null || rec.id in idSet)
            }
            val trimmedQuery = query.trim()
            val queryTokens = tokenizeVietnameseSearch(query)
            val requestedScope = scope?.takeIf { it.isNotBlank() } ?: "auto"
            var matchedScope: String? = null
            var filtered: List<RecipeSummary>

            if (trimmedQuery.isEmpty()) {
                filtered = candidates
            } else if (queryTokens.isEmpty()) {
                filtered = emptyList()
            } else {
                fun evalPass(strictKho: Boolean): Pair<List<RecipeSummary>, String?> {
                    val titleMatches = if (requestedScope == "auto" || requestedScope == "title") {
                        candidates.filter { rec ->
                            allVietnameseTokensMatch(queryTokens, tokenizeVietnameseSearch(rec.title), strictKho)
                        }
                    } else {
                        emptyList()
                    }
                    if (titleMatches.isNotEmpty() || requestedScope == "title") {
                        return titleMatches to if (titleMatches.isNotEmpty()) "title" else null
                    }
                    val allowMulti = requestedScope == "ingredient"
                    val ingMatches = candidates.filter { rec ->
                        val terms = ingredientTermsByRecipe[rec.id].orEmpty()
                        val singleHit = terms.any { term ->
                            allVietnameseTokensMatch(queryTokens, tokenizeVietnameseSearch(term), strictKho)
                        }
                        if (singleHit) {
                            true
                        } else if (allowMulti) {
                            val allTokens = terms.flatMap { tokenizeVietnameseSearch(it) }
                            allVietnameseTokensMatch(queryTokens, allTokens, strictKho)
                        } else {
                            false
                        }
                    }
                    return ingMatches to if (ingMatches.isNotEmpty()) "ingredient" else null
                }
                val strictRes = evalPass(strictKho = true)
                val finalRes = if (strictRes.first.isNotEmpty() || queryTokens.any { it.hasAccent }) {
                    strictRes
                } else {
                    evalPass(strictKho = false)
                }
                filtered = finalRes.first
                matchedScope = finalRes.second
            }
            if (sort == "quickest") {
                filtered = filtered.sortedBy { it.totalMinutes ?: Int.MAX_VALUE }
            }
            return CachedData(
                RecipePage(
                    items = filtered.take(pageSize),
                    nextCursor = null,
                    total = filtered.size,
                    matchedScope = matchedScope,
                ),
                isFromCache = false,
            )
        }

        override suspend fun getRecipesByIds(ids: List<String>): CachedData<RecipeBatchResult> {
            val map = sampleRecipes.associateBy { it.id }
            return CachedData(
                RecipeBatchResult(
                    recipes = ids.mapNotNull { map[it] },
                    missingIds = ids.filterNot { it in map },
                ),
            )
        }

        override suspend fun getRecipeDetail(id: String, servings: Int?): CachedData<RecipeDetail> {
            val summary = sampleRecipes.firstOrNull { it.id == id }
                ?: throw AppException(AppError(AppErrorKind.NotFound, 404, "NOT_FOUND", "Món ăn không còn khả dụng.", retryable = false))
            val selected = (servings ?: summary.defaultServings).coerceIn(1, 50)
            val scale = selected.toDouble() / summary.defaultServings.toDouble()
            val ingredients = when (id) {
                "thit-kho-trung" -> listOf(
                    scaledIng("1", "thit-ba-chi", "Thịt ba chỉ", 500.0 * scale, "g", "g"),
                    scaledIng("2", "trung-ga", "Trứng gà", 4.0 * scale, "qua", "quả"),
                    scaledIng("3", "nuoc-dua", "Nước dừa", 400.0 * scale, "ml", "ml"),
                    scaledIng("4", "tieu", "Tiêu", null, "", "", note = "Vừa đủ"),
                )
                "dau-hu" -> listOf(
                    scaledIng("1", "dau-hu-chien", "Đậu hũ chiên", 3.0 * scale, "mieng", "miếng"),
                    scaledIng("2", "ca-chua", "Cà chua", 3.0 * scale, "qua", "quả"),
                )
                else -> listOf(
                    scaledIng("1", "rau-muong", "Rau muống", 400.0 * scale, "g", "g"),
                )
            }
            val perServing = MacroMetrics(320.0, 23.0, 12.0, 20.0)
            val total = MacroMetrics(320.0 * selected, 23.0 * selected, 12.0 * selected, 20.0 * selected)
            return CachedData(
                RecipeDetail(
                    id = summary.id,
                    title = summary.title,
                    summary = summary.summary,
                    category = summary.category,
                    difficulty = summary.difficulty,
                    spiceLevel = summary.spiceLevel,
                    totalMinutes = summary.totalMinutes,
                    defaultServings = summary.defaultServings,
                    selectedServings = selected,
                    source = summary.source,
                    tags = summary.tags,
                    ingredients = ingredients,
                    steps = listOf(
                        CookingStep("s1", 1, "Sơ chế nguyên liệu sạch sẽ."),
                        CookingStep("s2", 2, "Chế biến theo khẩu vị gia đình."),
                    ),
                    tips = listOf("Giữ lửa vừa để món ăn thấm đều."),
                    nutrition = NutritionEstimate(
                        status = NutritionStatus.Partial,
                        servings = selected,
                        perServing = perServing,
                        total = total,
                        assumptions = listOf("Tính theo định lượng công thức."),
                        sources = listOf(NutritionSource("USDA-FDC", "USDA FoodData Central", "2025.04")),
                    ),
                ),
            )
        }
    }

    override val recommendationRepository: RecommendationRepository = object : RecommendationRepository {
        override suspend fun getRecommendations(
            pantry: List<PantryItem>, servings: Int, maxMinutes: Int?, taste: TastePreferences, category: String?,
        ): CachedData<RecommendationResult> {
            val avoided = TasteMapper.toDto(taste)?.avoided.orEmpty().toSet()
            val eligible = sampleRecipes.filter { rec ->
                val okTime = maxMinutes == null || maxMinutes <= 0 || (rec.totalMinutes ?: Int.MAX_VALUE) <= maxMinutes
                val okAvoid = !("shrimp" in avoided && rec.id == "canh-rau-ngot")
                okTime && okAvoid
            }
            if (pantry.isEmpty()) {
                return CachedData(
                    RecommendationResult(
                        servings = servings,
                        emptyPantry = true,
                        filteredOutAll = eligible.isEmpty(),
                        message = "",
                        cookNow = emptyList(),
                        needCheck = emptyList(),
                        needMore = emptyList(),
                        generalSuggestions = eligible,
                    ),
                )
            }
            val cookNow = mutableListOf<RecipeRecommendationMatch>()
            val needMore = mutableListOf<RecipeRecommendationMatch>()
            eligible.forEach { rec ->
                if (rec.id == "rau-muong" && pantry.any { it.ingredientId == "rau-muong" }) {
                    cookNow += RecipeRecommendationMatch(rec, MatchGroup.CookNow, servings, "Đủ nguyên liệu cho $servings phần", 1, 1, emptyList(), emptyList(), emptyList())
                } else if (rec.id == "thit-kho-trung" && pantry.any { it.ingredientId == "thit-ba-chi" && (it.quantity ?: 0.0) >= 500.0 }) {
                    cookNow += RecipeRecommendationMatch(rec, MatchGroup.CookNow, servings, "Đủ thịt ba chỉ cho $servings phần", 1, 3, emptyList(), emptyList(), emptyList())
                } else {
                    val missing = if (rec.id == "thit-kho-trung") {
                        val have = pantry.firstOrNull { it.ingredientId == "thit-ba-chi" }?.quantity ?: 0.0
                        val need = 500.0 * servings / 4.0
                        if (have < need) listOf(MissingIngredient("thit-ba-chi", "Thịt ba chỉ", need, have, need - have, "g", "g", formatted = "${formatQuantity(need - have)} g thịt ba chỉ"))
                        else emptyList()
                    } else emptyList()
                    needMore += RecipeRecommendationMatch(rec, MatchGroup.NeedMore, servings, "Cần bổ sung", 0, 1, missing, emptyList(), emptyList())
                }
            }
            return CachedData(
                RecommendationResult(servings, false, eligible.isEmpty(), "", cookNow, emptyList(), needMore, emptyList()),
            )
        }
    }

    override val chatRepository: ChatRepository = object : ChatRepository {
        override suspend fun sendMessage(
            turnId: String, message: String, recipeId: String?, servings: Int?,
            pantry: List<PantryItem>, taste: TastePreferences, history: List<ChatHistoryMessage>,
        ): ChatReply {
            chatRequestCount++
            lastChatPantry = pantry
            lastChatServings = servings
            if (chatOffline503) {
                throw AppException(
                    AppError(
                        kind = AppErrorKind.AiServiceUnavailable,
                        httpStatus = 503,
                        code = "SERVICE_UNAVAILABLE",
                        userMessage = "Bếp AI đang tạm nghỉ.",
                        retryable = true,
                    ),
                )
            }
            val norm = normalizeSearch(message)
            val cards = when {
                recipeId != null -> sampleRecipes.filter { it.id == recipeId }
                "dau hu" in norm -> sampleRecipes.filter { it.id == "dau-hu" }
                "meo" in norm -> sampleRecipes.filter { it.id == "rau-muong" }
                else -> sampleRecipes.take(2)
            }
            val replyText = if (recipeId == "thit-kho-trung") {
                "Thịt ba chỉ · ${formatQuantity(500.0 * (servings ?: 4) / 4.0)} g"
            } else {
                "Gợi ý bếp nhà cho bạn."
            }
            return ChatReply(turnId = turnId, reply = replyText, recipes = cards)
        }
    }

    private fun scaledIng(id: String, ingId: String, name: String, qty: Double?, unit: String, displayUnit: String, note: String = "") =
        ScaledIngredient(
            id = id,
            ingredientId = ingId,
            displayName = name,
            quantity = qty?.let { round(it * 100.0) / 100.0 },
            unit = unit,
            displayUnit = displayUnit,
            note = note,
            formatted = qty?.let { "${formatQuantity(it)} $displayUnit".trim() } ?: note,
            role = "main",
        )
}
