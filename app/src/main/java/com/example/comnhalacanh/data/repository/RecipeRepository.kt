package com.example.comnhalacanh.data.repository

import com.example.comnhalacanh.data.local.KitchenLocalCache
import com.example.comnhalacanh.data.mapper.toDomain
import com.example.comnhalacanh.data.offline.OfflineRecipeStore
import com.example.comnhalacanh.data.offline.forOfflineServings
import com.example.comnhalacanh.data.remote.ApiErrorParser
import com.example.comnhalacanh.data.remote.KitchenApi
import com.example.comnhalacanh.domain.model.AppException
import com.example.comnhalacanh.domain.model.AppError
import com.example.comnhalacanh.domain.model.AppErrorKind
import com.example.comnhalacanh.domain.model.CachedData
import com.example.comnhalacanh.domain.model.RecipeBatchResult
import com.example.comnhalacanh.domain.model.RecipeDetail
import com.example.comnhalacanh.domain.model.RecipePage
import com.example.comnhalacanh.domain.model.RecipeSummary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.Normalizer
import java.util.Locale

private val noOfflineChanges = MutableStateFlow(0L).asStateFlow()

interface RecipeRepository {
    val offlineRevision: StateFlow<Long> get() = noOfflineChanges
    suspend fun searchSavedRecipesLocally(ids: List<String>, query: String): CachedData<List<RecipeSummary>>? = null
    val knownRecipes: StateFlow<Map<String, RecipeSummary>>
    suspend fun getRecipes(
        query: String = "",
        category: String? = null,
        maxMinutes: Int? = null,
        ids: List<String>? = null,
        sort: String = "editorial",
        cursor: String? = null,
        pageSize: Int = 20,
    ): CachedData<RecipePage>

    suspend fun getRecipesByIds(ids: List<String>): CachedData<RecipeBatchResult>

    suspend fun getRecipeDetail(id: String, servings: Int? = null): CachedData<RecipeDetail>
}

class DefaultRecipeRepository(
    private val api: KitchenApi,
    private val cache: KitchenLocalCache,
    private val offline: OfflineRecipeStore? = null,
) : RecipeRepository {
    override val offlineRevision: StateFlow<Long> = offline?.revision ?: noOfflineChanges

    private val _knownRecipes = MutableStateFlow<Map<String, RecipeSummary>>(emptyMap())
    override val knownRecipes: StateFlow<Map<String, RecipeSummary>> = _knownRecipes.asStateFlow()

    override suspend fun getRecipes(
        query: String,
        category: String?,
        maxMinutes: Int?,
        ids: List<String>?,
        sort: String,
        cursor: String?,
        pageSize: Int,
    ): CachedData<RecipePage> {
        if (ids != null && ids.isEmpty()) {
            return CachedData(RecipePage(emptyList(), null, 0), isFromCache = false)
        }
        val cleanQuery = query.trim().takeIf { it.isNotEmpty() }
        val cleanCategory = category?.takeIf { it.isNotBlank() && it != "all" }
        val cleanMaxMinutes = maxMinutes?.takeIf { it > 0 }
        val idsParam = ids?.distinct()?.takeIf { it.isNotEmpty() }?.joinToString(",")
        val isDefaultFirstPage = cleanQuery == null &&
            cleanCategory == null &&
            cleanMaxMinutes == null &&
            idsParam == null &&
            sort == "editorial" &&
            cursor == null

        return try {
            val dto = ApiErrorParser.safeApiCall {
                api.listRecipes(
                    query = cleanQuery,
                    category = cleanCategory,
                    maxMinutes = cleanMaxMinutes,
                    ids = idsParam,
                    sort = sort,
                    cursor = cursor,
                    pageSize = pageSize,
                )
            }
            val page = dto.toDomain()
            recordSummaries(page.items)
            if (isDefaultFirstPage) {
                cache.saveFirstRecipesPage(page)
            } else {
                cache.saveRecipeSummaries(page.items)
            }
            CachedData(page, isFromCache = false)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: AppException) {
            if (e.error.isOffline && isDefaultFirstPage) {
                val cachedPage = cache.loadFirstRecipesPage()
                if (cachedPage != null) {
                    recordSummaries(cachedPage.items)
                    return CachedData(cachedPage, isFromCache = true)
                }
            }
            throw e
        }
    }

    override suspend fun getRecipesByIds(ids: List<String>): CachedData<RecipeBatchResult> {
        val distinctIds = ids.map(String::trim).filter(String::isNotEmpty).distinct()
        if (distinctIds.isEmpty()) {
            return CachedData(RecipeBatchResult(emptyList(), emptyList()), isFromCache = false)
        }

        val downloaded = withContext(Dispatchers.IO) {
            distinctIds.mapNotNull { id -> offline?.read(id)?.toSummary()?.let { id to it } }.toMap()
        }
        if (downloaded.size == distinctIds.size) {
            val recipes = distinctIds.mapNotNull(downloaded::get)
            recordSummaries(recipes)
            return CachedData(RecipeBatchResult(recipes), isFromCache = true)
        }

        return try {
            val foundMap = linkedMapOf<String, RecipeSummary>()
            foundMap.putAll(downloaded)
            distinctIds.chunked(BATCH_SIZE).forEach { chunk ->
                val dto = ApiErrorParser.safeApiCall {
                    api.listRecipes(
                        ids = chunk.joinToString(","),
                        pageSize = BATCH_SIZE,
                    )
                }
                val page = dto.toDomain()
                page.items.forEach { if (it.id !in downloaded) foundMap[it.id] = it }
            }
            val ordered = distinctIds.mapNotNull { foundMap[it] }
            val missing = distinctIds.filterNot { it in foundMap }
            recordSummaries(ordered)
            cache.saveRecipeSummaries(ordered)
            CachedData(RecipeBatchResult(ordered, missing), isFromCache = false)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: AppException) {
            val cachedMap = cache.loadRecipeSummariesByIds(distinctIds) + downloaded
            if (e.error.isOffline && cachedMap.isNotEmpty()) {
                val ordered = distinctIds.mapNotNull { cachedMap[it] }
                recordSummaries(ordered)
                return CachedData(RecipeBatchResult(ordered, emptyList()), isFromCache = true)
            }
            throw e
        }
    }

    override suspend fun getRecipeDetail(id: String, servings: Int?): CachedData<RecipeDetail> {
        val downloaded = withContext(Dispatchers.IO) { offline?.read(id) }
        if (downloaded != null) {
            val result = downloaded.forOfflineServings(servings ?: downloaded.defaultServings)
            recordSummaries(listOf(result.data.toSummary()))
            return result
        }
        return try {
            val dto = ApiErrorParser.safeApiCall {
                api.getRecipeDetail(id = id, servings = servings)
            }
            val detail = dto.toDomain()
            if (detail.id != id || (servings != null && detail.selectedServings != servings)) {
                throw AppException(AppError(AppErrorKind.MalformedResponse, userMessage = "Định lượng trả về chưa đúng khẩu phần. Hãy thử lại."))
            }
            recordSummaries(listOf(detail.toSummary()))
            cache.saveRecipeDetail(detail)
            CachedData(detail, isFromCache = false)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: AppException) {
            if (e.error.isOffline) {
                val cached = cache.loadRecipeDetail(id, servings) ?: cache.loadRecipeDetail(id, null)
                if (cached != null) {
                    recordSummaries(listOf(cached.toSummary()))
                    return cached.forOfflineServings(servings ?: cached.defaultServings)
                }
            }
            throw e
        }
    }

    override suspend fun searchSavedRecipesLocally(ids: List<String>, query: String): CachedData<List<RecipeSummary>>? = withContext(Dispatchers.IO) {
        if (offline == null) return@withContext null
        val details = ids.map { offline.read(it) ?: return@withContext null }
        fun normalized(value: String) = Normalizer.normalize(value.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "").replace('đ', 'd')
        val terms = normalized(query).trim().split(Regex("\\s+")).filter(String::isNotBlank)
        val matched = details.filter { detail ->
            val text = normalized(listOf(detail.title, detail.summary, detail.ingredients.joinToString(" ") { it.displayName }).joinToString(" "))
            terms.all { it in text }
        }
        CachedData(matched.map { it.toSummary() }, isFromCache = true)
    }

    private fun recordSummaries(items: List<RecipeSummary>) {
        if (items.isEmpty()) return
        _knownRecipes.update { current ->
            current.toMutableMap().apply { items.forEach { put(it.id, it) } }
        }
    }

    companion object {
        private const val BATCH_SIZE = 40
    }
}
