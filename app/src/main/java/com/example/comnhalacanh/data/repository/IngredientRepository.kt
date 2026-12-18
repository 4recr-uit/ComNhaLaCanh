package com.example.comnhalacanh.data.repository

import com.example.comnhalacanh.data.local.KitchenLocalCache
import com.example.comnhalacanh.data.local.SeedFallbackCatalog
import com.example.comnhalacanh.data.mapper.toDomain
import com.example.comnhalacanh.data.remote.ApiErrorParser
import com.example.comnhalacanh.data.remote.KitchenApi
import com.example.comnhalacanh.domain.model.AppException
import com.example.comnhalacanh.domain.model.CachedData
import com.example.comnhalacanh.domain.model.IngredientCatalogItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.Normalizer
import java.util.Locale

interface IngredientRepository {
    val catalogSnapshot: StateFlow<Map<String, IngredientCatalogItem>>
    suspend fun searchIngredients(query: String, limit: Int = 20): CachedData<List<IngredientCatalogItem>>
}

class DefaultIngredientRepository(
    private val api: KitchenApi,
    private val cache: KitchenLocalCache,
) : IngredientRepository {

    private val _catalogSnapshot = MutableStateFlow(buildInitialSnapshot())
    override val catalogSnapshot: StateFlow<Map<String, IngredientCatalogItem>> = _catalogSnapshot.asStateFlow()

    private fun buildInitialSnapshot(): Map<String, IngredientCatalogItem> {
        val merged = SeedFallbackCatalog.byId.toMutableMap()
        cache.loadIngredients().forEach { merged[it.id] = it }
        return merged
    }

    override suspend fun searchIngredients(query: String, limit: Int): CachedData<List<IngredientCatalogItem>> {
        val trimmed = query.trim()
        return try {
            val response = ApiErrorParser.safeApiCall {
                api.searchIngredients(
                    query = trimmed.takeIf { it.isNotEmpty() },
                    limit = limit,
                )
            }
            val items = response.items.map { it.toDomain() }
            if (items.isNotEmpty()) {
                cache.saveIngredients(items)
                _catalogSnapshot.update { current ->
                    current.toMutableMap().apply { items.forEach { put(it.id, it) } }
                }
            }
            CachedData(data = items, isFromCache = false)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: AppException) {
            val cached = cache.loadIngredients()
            if (e.error.isOffline && cached.isNotEmpty()) {
                CachedData(data = filterLocally(cached, trimmed, limit), isFromCache = true)
            } else {
                throw e
            }
        }
    }

    private fun filterLocally(
        items: List<IngredientCatalogItem>,
        query: String,
        limit: Int,
    ): List<IngredientCatalogItem> {
        if (query.isBlank()) return items.take(limit)
        val terms = normalize(query).split(Regex("\\s+")).filter(String::isNotBlank)
        return items.filter { item ->
            val searchable = normalize("${item.name} ${item.stateLabel} ${item.id}")
            terms.all { it in searchable }
        }.take(limit)
    }

    private fun normalize(value: String): String =
        Normalizer.normalize(value.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .replace('đ', 'd')
}
