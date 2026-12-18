package com.example.comnhalacanh.data.repository

import com.example.comnhalacanh.data.local.KitchenLocalCache
import com.example.comnhalacanh.data.mapper.TasteMapper
import com.example.comnhalacanh.data.mapper.toDomain
import com.example.comnhalacanh.data.mapper.toDto
import com.example.comnhalacanh.data.remote.ApiErrorParser
import com.example.comnhalacanh.data.remote.KitchenApi
import com.example.comnhalacanh.data.remote.dto.RecommendationRequestDto
import com.example.comnhalacanh.domain.model.AppException
import com.example.comnhalacanh.domain.model.CachedData
import com.example.comnhalacanh.domain.model.RecommendationResult
import com.example.comnhalacanh.ui.fridge.PantryItem
import com.example.comnhalacanh.ui.profile.TastePreferences
import kotlinx.coroutines.CancellationException

interface RecommendationRepository {
    suspend fun getRecommendations(
        pantry: List<PantryItem>,
        servings: Int,
        maxMinutes: Int?,
        taste: TastePreferences,
        category: String? = null,
    ): CachedData<RecommendationResult>
}

class DefaultRecommendationRepository(
    private val api: KitchenApi,
    private val cache: KitchenLocalCache,
) : RecommendationRepository {

    override suspend fun getRecommendations(
        pantry: List<PantryItem>,
        servings: Int,
        maxMinutes: Int?,
        taste: TastePreferences,
        category: String?,
    ): CachedData<RecommendationResult> {
        val validServings = servings.coerceIn(1, 50)
        val cleanMaxMinutes = maxMinutes?.takeIf { it > 0 }
        val cleanCategory = category?.takeIf { it.isNotBlank() && it != "all" }
        val requestDto = RecommendationRequestDto(
            servings = validServings,
            pantry = pantry.map(PantryItem::toDto),
            maxMinutes = cleanMaxMinutes,
            category = cleanCategory,
            taste = TasteMapper.toDto(taste),
        )
        val inputHash = buildInputHash(requestDto)

        return try {
            val dto = ApiErrorParser.safeApiCall {
                api.getRecommendations(requestDto)
            }
            val result = dto.toDomain()
            cache.saveRecommendation(inputHash, result)
            CachedData(result, isFromCache = false)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: AppException) {
            if (e.error.isOffline) {
                val cached = cache.loadRecommendationIfMatches(inputHash)
                if (cached != null) {
                    return CachedData(cached, isFromCache = true)
                }
            }
            throw e
        }
    }

    private fun buildInputHash(req: RecommendationRequestDto): String {
        val pantryKey = req.pantry
            .sortedBy { it.ingredientId }
            .joinToString(";") { "${it.ingredientId}:${it.quantity ?: ""}:${it.unit ?: ""}" }
        val tasteKey = req.taste?.let {
            "${it.spiceLevel ?: ""}|${it.preferredTags.orEmpty().sorted().joinToString(",")}|${it.avoided.orEmpty().sorted().joinToString(",")}"
        }.orEmpty()
        return "${req.servings}|${req.maxMinutes ?: 0}|${req.category ?: ""}|$pantryKey|$tasteKey"
    }
}
