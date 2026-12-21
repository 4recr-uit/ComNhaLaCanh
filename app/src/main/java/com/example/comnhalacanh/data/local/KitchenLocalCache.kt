package com.example.comnhalacanh.data.local

import com.example.comnhalacanh.data.remote.KitchenJson
import com.example.comnhalacanh.domain.model.IngredientCatalogItem
import com.example.comnhalacanh.domain.model.RecipeDetail
import com.example.comnhalacanh.domain.model.RecipePage
import com.example.comnhalacanh.domain.model.RecipeSummary
import com.example.comnhalacanh.domain.model.RecommendationResult
import kotlinx.serialization.Serializable
import java.io.File

@Serializable
private data class CachedIngredientsEnvelope(
    val cachedAtEpochMs: Long,
    val items: List<IngredientCatalogItem>,
)

@Serializable
private data class CachedRecipePageEnvelope(
    val cachedAtEpochMs: Long,
    val page: RecipePage,
)

@Serializable
private data class CachedRecipeMapEnvelope(
    val cachedAtEpochMs: Long,
    val items: Map<String, RecipeSummary>,
)

@Serializable
private data class CachedRecipeDetailEnvelope(
    val cachedAtEpochMs: Long,
    val detail: RecipeDetail,
)

@Serializable
private data class CachedRecommendationEnvelope(
    val inputHash: String,
    val cachedAtEpochMs: Long,
    val result: RecommendationResult,
)

/**
 * File-based JSON cache stored in `filesDir/kitchen_cache` (excluded from Android backup).
 * Avoids storing large API payloads inside SharedPreferences.
 */
class KitchenLocalCache(
    private val cacheDir: File?,
) {
    private val lock = Any()

    private fun ensureDir(dir: File?): File? {
        if (dir == null) return null
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun saveIngredients(items: List<IngredientCatalogItem>) {
        if (items.isEmpty()) return
        val dir = ensureDir(cacheDir) ?: return
        synchronized(lock) {
            runCatching {
                val existing = loadIngredientsLocked(dir).associateBy { it.id }.toMutableMap()
                items.forEach { existing[it.id] = it }
                val payload = CachedIngredientsEnvelope(
                    cachedAtEpochMs = System.currentTimeMillis(),
                    items = existing.values.toList(),
                )
                File(dir, INGREDIENTS_FILE).writeText(
                    KitchenJson.encodeToString(CachedIngredientsEnvelope.serializer(), payload),
                )
            }
        }
    }

    fun loadIngredients(): List<IngredientCatalogItem> {
        val dir = cacheDir ?: return emptyList()
        synchronized(lock) {
            return loadIngredientsLocked(dir)
        }
    }

    private fun loadIngredientsLocked(dir: File): List<IngredientCatalogItem> {
        val file = File(dir, INGREDIENTS_FILE)
        if (!file.exists()) return emptyList()
        return runCatching {
            KitchenJson.decodeFromString<CachedIngredientsEnvelope>(file.readText()).items
        }.getOrDefault(emptyList())
    }

    fun saveFirstRecipesPage(page: RecipePage) {
        val dir = ensureDir(cacheDir) ?: return
        synchronized(lock) {
            runCatching {
                val payload = CachedRecipePageEnvelope(System.currentTimeMillis(), page)
                File(dir, RECIPES_FIRST_PAGE_FILE).writeText(
                    KitchenJson.encodeToString(CachedRecipePageEnvelope.serializer(), payload),
                )
                mergeRecipeSummariesLocked(dir, page.items)
            }
        }
    }

    fun loadFirstRecipesPage(): RecipePage? {
        val dir = cacheDir ?: return null
        synchronized(lock) {
            val file = File(dir, RECIPES_FIRST_PAGE_FILE)
            if (!file.exists()) return null
            return runCatching {
                KitchenJson.decodeFromString<CachedRecipePageEnvelope>(file.readText()).page
            }.getOrNull()
        }
    }

    fun saveRecipeSummaries(summaries: List<RecipeSummary>) {
        if (summaries.isEmpty()) return
        val dir = ensureDir(cacheDir) ?: return
        synchronized(lock) {
            runCatching { mergeRecipeSummariesLocked(dir, summaries) }
        }
    }

    fun loadRecipeSummariesByIds(ids: List<String>): Map<String, RecipeSummary> {
        if (ids.isEmpty()) return emptyMap()
        val dir = cacheDir ?: return emptyMap()
        synchronized(lock) {
            val map = loadRecipeSummariesLocked(dir)
            return ids.mapNotNull { id -> map[id]?.let { id to it } }.toMap()
        }
    }

    private fun mergeRecipeSummariesLocked(dir: File, summaries: List<RecipeSummary>) {
        val map = loadRecipeSummariesLocked(dir).toMutableMap()
        summaries.forEach { map[it.id] = it }
        // Bound summary cache to 300 entries.
        val trimmed = if (map.size > 300) {
            map.entries.toList().takeLast(300).associate { it.key to it.value }
        } else {
            map
        }
        val payload = CachedRecipeMapEnvelope(System.currentTimeMillis(), trimmed)
        File(dir, RECIPE_SUMMARIES_FILE).writeText(
            KitchenJson.encodeToString(CachedRecipeMapEnvelope.serializer(), payload),
        )
    }

    private fun loadRecipeSummariesLocked(dir: File): Map<String, RecipeSummary> {
        val file = File(dir, RECIPE_SUMMARIES_FILE)
        if (!file.exists()) return emptyMap()
        return runCatching {
            KitchenJson.decodeFromString<CachedRecipeMapEnvelope>(file.readText()).items
        }.getOrDefault(emptyMap())
    }

    fun saveRecipeDetail(detail: RecipeDetail) {
        val dir = ensureDir(cacheDir) ?: return
        val detailsDir = ensureDir(File(dir, DETAILS_DIR)) ?: return
        synchronized(lock) {
            runCatching {
                mergeRecipeSummariesLocked(dir, listOf(detail.toSummary()))
                val file = File(detailsDir, "${safeFileKey(detail.id)}_${detail.selectedServings}.json")
                val payload = CachedRecipeDetailEnvelope(System.currentTimeMillis(), detail)
                file.writeText(
                    KitchenJson.encodeToString(CachedRecipeDetailEnvelope.serializer(), payload),
                )
                pruneOldDetailsLocked(detailsDir)
            }
        }
    }

    fun loadRecipeDetail(id: String, servings: Int?): RecipeDetail? {
        val dir = cacheDir ?: return null
        val detailsDir = File(dir, DETAILS_DIR)
        if (!detailsDir.exists()) return null
        synchronized(lock) {
            if (servings != null) {
                val exact = File(detailsDir, "${safeFileKey(id)}_$servings.json")
                if (exact.exists()) {
                    return runCatching {
                        KitchenJson.decodeFromString<CachedRecipeDetailEnvelope>(exact.readText()).detail
                    }.getOrNull()
                }
                return null
            }
            val prefix = "${safeFileKey(id)}_"
            val anyServingFile = detailsDir.listFiles { f -> f.isFile && f.name.startsWith(prefix) }
                ?.maxByOrNull { it.lastModified() }
                ?: return null
            return runCatching {
                KitchenJson.decodeFromString<CachedRecipeDetailEnvelope>(anyServingFile.readText()).detail
            }.getOrNull()
        }
    }

    private fun pruneOldDetailsLocked(detailsDir: File) {
        val files = detailsDir.listFiles()?.filter { it.isFile }.orEmpty()
        if (files.size <= MAX_CACHED_DETAILS) return
        files.sortedBy { it.lastModified() }
            .take(files.size - MAX_CACHED_DETAILS)
            .forEach { it.delete() }
    }

    fun saveRecommendation(inputHash: String, result: RecommendationResult) {
        val dir = ensureDir(cacheDir) ?: return
        synchronized(lock) {
            runCatching {
                val summaries = buildList {
                    addAll(result.generalSuggestions)
                    result.allMatches.forEach { add(it.recipe) }
                }
                if (summaries.isNotEmpty()) {
                    mergeRecipeSummariesLocked(dir, summaries)
                }
                val payload = CachedRecommendationEnvelope(
                    inputHash = inputHash,
                    cachedAtEpochMs = System.currentTimeMillis(),
                    result = result,
                )
                File(dir, LAST_RECOMMENDATION_FILE).writeText(
                    KitchenJson.encodeToString(CachedRecommendationEnvelope.serializer(), payload),
                )
            }
        }
    }

    fun loadRecommendationIfMatches(inputHash: String): RecommendationResult? {
        val dir = cacheDir ?: return null
        synchronized(lock) {
            val file = File(dir, LAST_RECOMMENDATION_FILE)
            if (!file.exists()) return null
            val env = runCatching {
                KitchenJson.decodeFromString<CachedRecommendationEnvelope>(file.readText())
            }.getOrNull() ?: return null
            return env.result.takeIf { env.inputHash == inputHash }
        }
    }

    private fun safeFileKey(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_-]"), "_")

    companion object {
        private const val INGREDIENTS_FILE = "ingredients_catalog.json"
        private const val RECIPES_FIRST_PAGE_FILE = "recipes_first_page.json"
        private const val RECIPE_SUMMARIES_FILE = "saved_recipes_cache.json"
        private const val LAST_RECOMMENDATION_FILE = "last_recommendation.json"
        private const val DETAILS_DIR = "recipe_details"
        private const val MAX_CACHED_DETAILS = 40
    }
}
