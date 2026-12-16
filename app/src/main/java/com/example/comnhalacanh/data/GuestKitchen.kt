package com.example.comnhalacanh.data

import android.content.SharedPreferences
import androidx.compose.runtime.saveable.Saver
import androidx.core.content.edit
import com.example.comnhalacanh.ui.fridge.Ingredients
import com.example.comnhalacanh.ui.fridge.PantryItem
import com.example.comnhalacanh.ui.profile.TastePreferences
import org.json.JSONArray
import org.json.JSONObject

/** Small, device-only guest snapshot. History, credentials and drafts stay out of this store. */
data class GuestKitchen(
    val items: List<PantryItem> = emptyList(),
    val servings: Int = 2,
    val maxMinutes: Int = 0,
    val savedIds: List<String> = emptyList(),
    val tastes: TastePreferences = TastePreferences(),
) {
    private fun encode() = JSONObject().apply {
        put("servings", servings)
        put("maxMinutes", maxMinutes)
        put("savedIds", JSONArray(savedIds))
        put("tastes", JSONArray(tastes.selected))
        put("items", JSONArray().apply {
            items.forEach { item ->
                put(JSONObject().put("id", item.ingredientId).put("quantity", item.quantity).put("unit", item.unit))
            }
        })
    }.toString()

    fun persist(preferences: SharedPreferences?) {
        preferences?.edit { putString(KEY, encode()) }
    }

    companion object {
        const val STORE = "guest_kitchen"
        private const val KEY = "kitchen_v1"
        val StateSaver = Saver<GuestKitchen, String>(save = { it.encode() }, restore = { decode(it) })

        fun load(preferences: SharedPreferences?): GuestKitchen =
            preferences?.getString(KEY, null)?.let(::decode) ?: GuestKitchen()

        private fun decode(data: String): GuestKitchen {
            val json = try { JSONObject(data) } catch (_: org.json.JSONException) { return GuestKitchen() }
            fun readIds(key: String): List<String> {
                val ids = json.optJSONArray(key) ?: return emptyList()
                return List(ids.length()) { ids.optString(it) }.distinct()
            }
            val entries = json.optJSONArray("items") ?: JSONArray()
            val items = (0 until entries.length()).mapNotNull { index ->
                val entry = entries.optJSONObject(index) ?: return@mapNotNull null
                val ingredient = Ingredients.find { it.id == entry.optString("id") } ?: return@mapNotNull null
                val unit = entry.optString("unit").takeIf { it in ingredient.units } ?: return@mapNotNull null
                val quantity = entry.optDouble("quantity").takeIf { it.isFinite() && it > 0 }
                PantryItem(ingredient.id, quantity, unit)
            }.distinctBy { it.ingredientId }
            return GuestKitchen(
                items = items,
                servings = json.optInt("servings", 2).coerceIn(1, 12),
                maxMinutes = json.optInt("maxMinutes").coerceAtLeast(0),
                savedIds = readIds("savedIds"),
                tastes = readIds("tastes").fold(TastePreferences()) { profile, id -> profile.choose(id) },
            )
        }
    }
}
