package com.example.comnhalacanh.data

import android.content.SharedPreferences
import com.example.comnhalacanh.data.repository.DefaultKitchenRepository
import com.example.comnhalacanh.ui.fridge.PantryItem
import com.example.comnhalacanh.ui.profile.TastePreferences
import org.junit.Assert.*
import org.junit.Test

private class InMemorySharedPreferences(
    private val failOnCommit: Boolean = false,
) : SharedPreferences {
    val store = linkedMapOf<String, Any?>()

    override fun getAll(): MutableMap<String, *> = store.toMutableMap()
    override fun getString(key: String?, defValue: String?): String? = (store[key] as? String) ?: defValue
    override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? = defValues
    override fun getInt(key: String?, defValue: Int): Int = (store[key] as? Int) ?: defValue
    override fun getLong(key: String?, defValue: Long): Long = (store[key] as? Long) ?: defValue
    override fun getFloat(key: String?, defValue: Float): Float = (store[key] as? Float) ?: defValue
    override fun getBoolean(key: String?, defValue: Boolean): Boolean = (store[key] as? Boolean) ?: defValue
    override fun contains(key: String?): Boolean = store.containsKey(key)
    override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
    override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}

    override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
        private val pending = linkedMapOf<String, Any?>()
        private val removals = mutableSetOf<String>()
        private var clearAll = false

        override fun putString(key: String?, value: String?) = apply { if (key != null) pending[key] = value }
        override fun putStringSet(key: String?, values: MutableSet<String>?) = apply { if (key != null) pending[key] = values }
        override fun putInt(key: String?, value: Int) = apply { if (key != null) pending[key] = value }
        override fun putLong(key: String?, value: Long) = apply { if (key != null) pending[key] = value }
        override fun putFloat(key: String?, value: Float) = apply { if (key != null) pending[key] = value }
        override fun putBoolean(key: String?, value: Boolean) = apply { if (key != null) pending[key] = value }
        override fun remove(key: String?) = apply { if (key != null) removals += key }
        override fun clear() = apply { clearAll = true }
        override fun apply() { commit() }
        override fun commit(): Boolean {
            if (failOnCommit) return false
            if (clearAll) store.clear()
            removals.forEach { store.remove(it) }
            pending.forEach { (k, v) -> if (v == null) store.remove(k) else store[k] = v }
            return true
        }
    }
}

class LegacyKitchenMigrationTest {

    @Test
    fun migratesAllLegacyIdsAndUnitsWhileKeepingShrimpTasteDistinct() {
        val prefs = InMemorySharedPreferences()
        val legacyV1 = """
            {
              "servings": 4,
              "maxMinutes": 45,
              "savedIds": ["thit-kho-trung", "canh-rau-ngot"],
              "tastes": ["mild", "braised", "shrimp"],
              "items": [
                {"id": "pork-belly", "quantity": 300, "unit": "g"},
                {"id": "egg", "quantity": 4, "unit": "quả"},
                {"id": "shrimp", "quantity": 150, "unit": "g"},
                {"id": "fish-sauce", "quantity": 2, "unit": "thìa canh"},
                {"id": "pepper", "unit": ""},
                {"id": "custom-future-id", "quantity": 1, "unit": "kg"}
              ]
            }
        """.trimIndent()
        prefs.edit().putString(GuestKitchen.KEY_V1, legacyV1).commit()

        val loaded = GuestKitchen.load(prefs)

        assertEquals(4, loaded.servings)
        assertEquals(45, loaded.maxMinutes)
        assertEquals(listOf("thit-kho-trung", "canh-rau-ngot"), loaded.savedIds)
        // Taste "shrimp" stays "shrimp", while pantry "shrimp" becomes "tom-tuoi"!
        assertTrue("shrimp" in loaded.tastes.selected)
        assertTrue("mild" in loaded.tastes.selected)
        assertTrue("braised" in loaded.tastes.selected)

        val byId = loaded.items.associateBy { it.ingredientId }
        assertEquals(300.0, byId["thit-ba-chi"]?.quantity!!, 0.001)
        assertEquals("g", byId["thit-ba-chi"]?.unit)
        assertEquals("qua", byId["trung-ga"]?.unit)
        assertEquals("tom-tuoi", byId["tom-tuoi"]?.ingredientId)
        assertEquals("thia-canh", byId["nuoc-mam"]?.unit)
        assertNull(byId["tieu"]?.quantity)
        // Unknown IDs are preserved, never silently discarded.
        assertEquals(1.0, byId["custom-future-id"]?.quantity!!, 0.001)

        // V2 written & verified, V1 removed, V1 backup kept.
        assertNotNull(prefs.getString(GuestKitchen.KEY_V2, null))
        assertEquals(2, prefs.getInt(GuestKitchen.KEY_SCHEMA_VERSION, 0))
        assertNull(prefs.getString(GuestKitchen.KEY_V1, null))
        assertNotNull(prefs.getString(GuestKitchen.KEY_V1_BACKUP, null))

        // Idempotent second load produces exact same state.
        val secondLoad = GuestKitchen.load(prefs)
        assertEquals(loaded, secondLoad)
    }

    @Test
    fun failedCommitDoesNotDeleteLegacyV1Data() {
        val prefs = InMemorySharedPreferences(failOnCommit = true)
        prefs.store[GuestKitchen.KEY_V1] = """
            {"servings": 2, "items": [{"id": "pork-belly", "quantity": 200, "unit": "g"}]}
        """.trimIndent()

        val loaded = GuestKitchen.load(prefs)
        assertEquals("thit-ba-chi", loaded.items.single().ingredientId)
        // Legacy data must remain untouched when commit fails.
        assertNotNull(prefs.getString(GuestKitchen.KEY_V1, null))
    }

    @Test
    fun corruptedV2FallsBackToV1Backup() {
        val prefs = InMemorySharedPreferences()
        prefs.store[GuestKitchen.KEY_V2] = "{not-valid-json"
        prefs.store[GuestKitchen.KEY_V1_BACKUP] = """
            {"servings": 3, "savedIds": ["rau-muong"], "items": [{"id": "water-spinach", "quantity": 400, "unit": "g"}]}
        """.trimIndent()

        val recovered = GuestKitchen.load(prefs)
        assertEquals(3, recovered.servings)
        assertEquals(listOf("rau-muong"), recovered.savedIds)
        assertEquals("rau-muong", recovered.items.single().ingredientId)
    }

    @Test
    fun stateSaverRoundTripsNewAndLegacyItems() {
        val original = GuestKitchen(
            items = listOf(PantryItem("dau-hu-trang", 2.0, "bia", displayName = "Đậu hũ trắng")),
            servings = 4,
            maxMinutes = 30,
            savedIds = listOf("dau-hu-hap-nam"),
            tastes = TastePreferences().choose("vegetables").choose("shrimp"),
        )
        val encoded = LegacyKitchenMigrator.encodeV2Json(original)
        val restored = GuestKitchen.decode(encoded)
        assertEquals(original, restored)
    }

    @Test
    fun migrateToCanonicalIdsIsPersistedAndReloadedByNewRepository() {
        val prefs = InMemorySharedPreferences()
        DefaultKitchenRepository(prefs).apply {
            updateItems(listOf(PantryItem("thit-ba-chi", 300.0, "g"), PantryItem("trung-ga", null, "qua")))
            migrateToCanonicalIds()
        }
        val reloaded = DefaultKitchenRepository(prefs)
        assertEquals(
            listOf("ing-a072a0284dae", "ing-7018987212d6"),
            reloaded.kitchen.value.items.map { it.ingredientId },
        )
        assertEquals(300.0, reloaded.kitchen.value.items.first().quantity!!, 0.001)
    }
}
