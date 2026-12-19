package com.example.comnhalacanh.data

import com.example.comnhalacanh.data.mapper.UnitMapper
import com.example.comnhalacanh.data.remote.KitchenJson
import com.example.comnhalacanh.ui.fridge.PantryItem
import com.example.comnhalacanh.ui.profile.TastePreferences
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

@Serializable
data class GuestKitchenSnapshotV2(
    val version: Int = 2,
    val servings: Int = 2,
    val maxMinutes: Int = 0,
    val savedIds: List<String> = emptyList(),
    val tastes: List<String> = emptyList(),
    val items: List<PantryItem> = emptyList(),
)

/**
 * Migrates legacy `kitchen_v1` guest data to `kitchen_v2` using canonical backend IDs and units.
 * Never discards unrecognized IDs and keeps `shrimp` in taste.avoided distinct from `tom-tuoi` in pantry.
 */
object LegacyKitchenMigrator {
    const val CURRENT_VERSION = 2

    val legacyIngredientIdMap: Map<String, String> = mapOf(
        "pork-belly" to "thit-ba-chi",
        "egg" to "trung-ga",
        "coconut-water" to "nuoc-dua",
        "shallot" to "hanh-tim",
        "fish-sauce" to "nuoc-mam",
        "sugar" to "duong",
        "pepper" to "tieu",
        "water-spinach" to "rau-muong",
        "garlic" to "toi",
        "soy-sauce" to "nuoc-tuong",
        "water" to "nuoc",
        "shrimp" to "tom-tuoi",
        "rau-ngot" to "rau-ngot",
        "cooking-oil" to "dau-an",
        "salt" to "muoi",
        "fried-tofu" to "dau-hu-chien",
        "tofu" to "dau-hu-trang",
        "tomato" to "ca-chua",
        "scallion" to "hanh-la",
    )

    fun mapIngredientId(rawId: String): String {
        val trimmed = rawId.trim()
        if (trimmed.isEmpty()) return ""
        return legacyIngredientIdMap[trimmed] ?: trimmed
    }

    fun normalizePantryItem(item: PantryItem): PantryItem? {
        val canonicalId = mapIngredientId(item.ingredientId)
        if (canonicalId.isEmpty()) return null
        val canonicalUnit = UnitMapper.toCanonicalCode(item.unit)
        val validQuantity = item.quantity?.takeIf { it.isFinite() && it > 0.0 }
        val normalizedSupported = item.supportedUnits
            .map(UnitMapper::toCanonicalCode)
            .filter(String::isNotBlank)
            .distinct()
        return item.copy(
            ingredientId = canonicalId,
            quantity = validQuantity,
            unit = canonicalUnit,
            supportedUnits = normalizedSupported,
        )
    }

    fun migrateV1Json(rawJson: String): GuestKitchen? {
        val element = try {
            KitchenJson.parseToJsonElement(rawJson)
        } catch (_: Throwable) {
            return null
        }
        val obj = element as? JsonObject ?: return null

        val servings = (obj["servings"] as? JsonPrimitive)?.intOrNull?.coerceIn(1, 50) ?: 2
        val maxMinutes = (obj["maxMinutes"] as? JsonPrimitive)?.intOrNull?.coerceAtLeast(0) ?: 0
        val savedIds = readStringList(obj["savedIds"] as? JsonArray)
        val rawTastes = readStringList(obj["tastes"] as? JsonArray)
        val tastes = rawTastes.fold(TastePreferences()) { acc, id -> acc.choose(id) }

        val rawItems = (obj["items"] as? JsonArray).orEmpty()
        val migratedItems = mutableListOf<PantryItem>()
        for (entry in rawItems) {
            val itemObj = entry as? JsonObject ?: continue
            val rawId = (itemObj["id"] as? JsonPrimitive)?.contentOrNull
                ?: (itemObj["ingredientId"] as? JsonPrimitive)?.contentOrNull
                ?: continue
            val canonicalId = mapIngredientId(rawId)
            if (canonicalId.isEmpty()) continue

            val rawUnit = (itemObj["unit"] as? JsonPrimitive)?.contentOrNull.orEmpty()
            val canonicalUnit = UnitMapper.toCanonicalCode(rawUnit)
            val rawQty = (itemObj["quantity"] as? JsonPrimitive)?.doubleOrNull
                ?.takeIf { it.isFinite() && it > 0.0 }

            val displayName = (itemObj["displayName"] as? JsonPrimitive)?.contentOrNull
            val stateLabel = (itemObj["stateLabel"] as? JsonPrimitive)?.contentOrNull
            val supportedUnits = readStringList(itemObj["supportedUnits"] as? JsonArray)
                .map(UnitMapper::toCanonicalCode)
                .filter(String::isNotBlank)
                .distinct()

            migratedItems += PantryItem(
                ingredientId = canonicalId,
                quantity = rawQty,
                unit = canonicalUnit,
                displayName = displayName,
                stateLabel = stateLabel,
                supportedUnits = supportedUnits,
            )
        }

        return GuestKitchen(
            items = deduplicatePantryItems(migratedItems),
            servings = servings,
            maxMinutes = maxMinutes,
            savedIds = savedIds,
            tastes = tastes,
        )
    }

    fun decodeV2Json(rawJson: String): GuestKitchen? {
        val snapshot = try {
            KitchenJson.decodeFromString<GuestKitchenSnapshotV2>(rawJson)
        } catch (_: Throwable) {
            return null
        }
        val normalizedItems = deduplicatePantryItems(
            snapshot.items.mapNotNull(::normalizePantryItem),
        )
        val tastes = snapshot.tastes.fold(TastePreferences()) { acc, id -> acc.choose(id) }
        return GuestKitchen(
            items = normalizedItems,
            servings = snapshot.servings.coerceIn(1, 50),
            maxMinutes = snapshot.maxMinutes.coerceAtLeast(0),
            savedIds = snapshot.savedIds.map(String::trim).filter(String::isNotEmpty).distinct(),
            tastes = tastes,
        )
    }

    fun encodeV2Json(kitchen: GuestKitchen): String {
        val snapshot = GuestKitchenSnapshotV2(
            version = CURRENT_VERSION,
            servings = kitchen.servings.coerceIn(1, 50),
            maxMinutes = kitchen.maxMinutes.coerceAtLeast(0),
            savedIds = kitchen.savedIds.map(String::trim).filter(String::isNotEmpty).distinct(),
            tastes = kitchen.tastes.selected,
            items = deduplicatePantryItems(kitchen.items.mapNotNull(::normalizePantryItem)),
        )
        return KitchenJson.encodeToString(GuestKitchenSnapshotV2.serializer(), snapshot)
    }

    private fun deduplicatePantryItems(items: List<PantryItem>): List<PantryItem> {
        val byId = linkedMapOf<String, PantryItem>()
        for (item in items) {
            val existing = byId[item.ingredientId]
            if (existing == null) {
                byId[item.ingredientId] = item
            } else {
                val mergedQty = when {
                    existing.quantity != null && item.quantity != null && existing.unit == item.unit ->
                        existing.quantity + item.quantity
                    existing.quantity != null -> existing.quantity
                    else -> item.quantity
                }
                val mergedUnit = if (existing.quantity != null) existing.unit else item.unit.ifBlank { existing.unit }
                byId[item.ingredientId] = existing.copy(
                    quantity = mergedQty,
                    unit = mergedUnit,
                    displayName = item.displayName ?: existing.displayName,
                    stateLabel = item.stateLabel ?: existing.stateLabel,
                    supportedUnits = (existing.supportedUnits + item.supportedUnits).distinct(),
                )
            }
        }
        return byId.values.toList()
    }

    private fun readStringList(array: JsonArray?): List<String> {
        if (array == null) return emptyList()
        return array.mapNotNull { el ->
            (el as? JsonPrimitive)?.takeIf { it.isString || it.booleanOrNull == null }?.contentOrNull
                ?.trim()
                ?.takeIf(String::isNotEmpty)
        }.distinct()
    }
}
