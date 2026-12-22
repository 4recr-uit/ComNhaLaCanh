package com.example.comnhalacanh.data.repository

import android.content.SharedPreferences
import com.example.comnhalacanh.data.CanonicalIngredientIds
import com.example.comnhalacanh.data.GuestKitchen
import com.example.comnhalacanh.data.LegacyKitchenMigrator
import com.example.comnhalacanh.data.notebook.NotebookLocalStore
import com.example.comnhalacanh.ui.fridge.PantryItem
import com.example.comnhalacanh.ui.profile.TastePreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

interface KitchenRepository {
    val kitchen: StateFlow<GuestKitchen>
    fun updateItems(items: List<PantryItem>)
    fun migrateToCanonicalIds()
    fun upsertItem(item: PantryItem)
    fun removeItem(ingredientId: String)
    fun updateServings(servings: Int)
    fun updateMaxMinutes(maxMinutes: Int)
    fun updateTastes(tastes: TastePreferences)
    fun setRecipeSaved(recipeId: String, saved: Boolean)
    fun toggleRecipeSaved(recipeId: String)
    fun removeSavedRecipes(recipeIds: List<String>)
    fun restoreSavedRecipes(recipeIds: List<String>)
}

class DefaultKitchenRepository(
    private val preferences: SharedPreferences?,
    private val notebook: NotebookLocalStore? = null,
) : KitchenRepository {
    private val _kitchen = MutableStateFlow(GuestKitchen.load(preferences))
    override val kitchen: StateFlow<GuestKitchen> = _kitchen.asStateFlow()

    init { notebook?.observeSavedIds { ids -> updateAndPersist { it.copy(savedIds = ids) } } }

    private fun updateAndPersist(transform: (GuestKitchen) -> GuestKitchen) {
        var latest: GuestKitchen? = null
        _kitchen.update { current ->
            transform(current).also { latest = it }
        }
        latest?.persist(preferences)
    }

    override fun updateItems(items: List<PantryItem>) {
        val normalized = items.mapNotNull(LegacyKitchenMigrator::normalizePantryItem)
        updateAndPersist { it.copy(items = normalized) }
    }

    override fun migrateToCanonicalIds() {
        val current = _kitchen.value.items
        if (CanonicalIngredientIds.migrate(current) == current) return
        updateAndPersist { it.copy(items = CanonicalIngredientIds.migrate(it.items)) }
    }

    override fun upsertItem(item: PantryItem) {
        val normalized = LegacyKitchenMigrator.normalizePantryItem(item) ?: return
        updateAndPersist { current ->
            val index = current.items.indexOfFirst { it.ingredientId == normalized.ingredientId }
            val nextItems = if (index < 0) {
                current.items + normalized
            } else {
                current.items.toMutableList().apply { set(index, normalized) }
            }
            current.copy(items = nextItems)
        }
    }

    override fun removeItem(ingredientId: String) {
        val canonicalId = LegacyKitchenMigrator.mapIngredientId(ingredientId)
        updateAndPersist { current ->
            current.copy(items = current.items.filterNot { it.ingredientId == canonicalId })
        }
    }

    override fun updateServings(servings: Int) {
        val coerced = servings.coerceIn(1, 50)
        updateAndPersist { it.copy(servings = coerced) }
    }

    override fun updateMaxMinutes(maxMinutes: Int) {
        val coerced = maxMinutes.coerceAtLeast(0)
        updateAndPersist { it.copy(maxMinutes = coerced) }
    }

    override fun updateTastes(tastes: TastePreferences) {
        updateAndPersist { it.copy(tastes = tastes) }
    }

    override fun setRecipeSaved(recipeId: String, saved: Boolean) {
        if (notebook != null) { notebook.setSaved(recipeId, saved); return }
        if (recipeId.isBlank()) return
        updateAndPersist { current ->
            val next = if (saved) {
                (current.savedIds + recipeId).distinct()
            } else {
                current.savedIds - recipeId
            }
            current.copy(savedIds = next)
        }
    }

    override fun toggleRecipeSaved(recipeId: String) {
        if (notebook != null) { notebook.toggleSaved(recipeId); return }
        if (recipeId.isBlank()) return
        updateAndPersist { current ->
            val next = if (recipeId in current.savedIds) {
                current.savedIds - recipeId
            } else {
                current.savedIds + recipeId
            }
            current.copy(savedIds = next)
        }
    }

    override fun removeSavedRecipes(recipeIds: List<String>) {
        if (notebook != null) { recipeIds.forEach { notebook.setSaved(it, false) }; return }
        if (recipeIds.isEmpty()) return
        val removeSet = recipeIds.toSet()
        updateAndPersist { current ->
            current.copy(savedIds = current.savedIds.filterNot { it in removeSet })
        }
    }

    override fun restoreSavedRecipes(recipeIds: List<String>) {
        if (notebook != null) { recipeIds.forEach { notebook.setSaved(it, true) }; return }
        if (recipeIds.isEmpty()) return
        updateAndPersist { current ->
            current.copy(savedIds = (current.savedIds + recipeIds).distinct())
        }
    }
}
