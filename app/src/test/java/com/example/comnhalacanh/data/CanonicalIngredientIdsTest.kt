package com.example.comnhalacanh.data

import com.example.comnhalacanh.ui.fridge.PantryItem
import org.junit.Assert.*
import org.junit.Test

class CanonicalIngredientIdsTest {
    private val slug = "thit-ba-chi"
    private val canonical = "ing-a072a0284dae"

    @Test
    fun simpleSlugIsReplacedByCanonicalIdKeepingFields() {
        val migrated = CanonicalIngredientIds.migrate(
            listOf(PantryItem(slug, 300.0, "g", displayName = "Thịt ba chỉ", supportedUnits = listOf("g"))),
        )
        assertEquals(listOf(PantryItem(canonical, 300.0, "g", displayName = "Thịt ba chỉ", supportedUnits = listOf("g"))), migrated)
    }

    @Test
    fun sameUnitQuantitiesMergeIntoPositionOfFirstEntry() {
        val migrated = CanonicalIngredientIds.migrate(
            listOf(
                PantryItem("trung-ga", null, "qua"),
                PantryItem(slug, 300.0, "g", supportedUnits = listOf("g")),
                PantryItem(canonical, 200.0, "g", displayName = "Thịt", supportedUnits = listOf("g", "kg")),
            ),
        )
        assertEquals(2, migrated.size)
        assertEquals("ing-7018987212d6", migrated[0].ingredientId)
        assertEquals(canonical, migrated[1].ingredientId)
        assertEquals(500.0, migrated[1].quantity!!, 0.001)
        assertEquals("Thịt", migrated[1].displayName)
        assertEquals(listOf("g", "kg"), migrated[1].supportedUnits)
    }

    @Test
    fun bothNullQuantitiesMerge() {
        val migrated = CanonicalIngredientIds.migrate(
            listOf(PantryItem(canonical, null, "g"), PantryItem(slug, null, "g", stateLabel = "Tươi sống")),
        )
        assertEquals(1, migrated.size)
        assertEquals(canonical, migrated.single().ingredientId)
        assertNull(migrated.single().quantity)
        assertEquals("Tươi sống", migrated.single().stateLabel)
    }

    @Test
    fun differentUnitsLeaveSlugAsSeparateEntry() {
        val items = listOf(PantryItem(slug, 300.0, "g"), PantryItem(canonical, 2.0, "kg"))
        assertEquals(listOf(slug, canonical), CanonicalIngredientIds.migrate(items).map { it.ingredientId })
        assertEquals(items, CanonicalIngredientIds.migrate(items))
    }

    @Test
    fun oneKnownQuantityLeavesSlugAsSeparateEntry() {
        val slugKnown = listOf(PantryItem(slug, 300.0, "g"), PantryItem(canonical, null, "g"))
        val migratedSlugKnown = CanonicalIngredientIds.migrate(slugKnown)
        assertEquals(listOf(slug, canonical), migratedSlugKnown.map { it.ingredientId })
        assertEquals(300.0, migratedSlugKnown[0].quantity!!, 0.001)
        assertNull(migratedSlugKnown[1].quantity)

        val canonicalKnown = listOf(PantryItem(slug, null, "g"), PantryItem(canonical, 2.0, "g"))
        assertEquals(listOf(slug, canonical), CanonicalIngredientIds.migrate(canonicalKnown).map { it.ingredientId })
    }

    @Test
    fun migrationIsIdempotent() {
        val items = listOf(
            PantryItem(slug, 300.0, "g"),
            PantryItem(canonical, 200.0, "g"),
            PantryItem("trung-ga", 2.0, "qua"),
            PantryItem("ing-7018987212d6", 1.0, "qua"),
            PantryItem("trung-ga", 1.0, "kg"),
        )
        val once = CanonicalIngredientIds.migrate(items)
        assertEquals(once, CanonicalIngredientIds.migrate(once))
    }

    @Test
    fun resultNeverContainsDuplicateIds() {
        // Each ingredient ID appears at most once in the input, as persisted pantries do.
        val items = listOf(
            PantryItem(slug, 300.0, "g"),
            PantryItem(canonical, 2.0, "kg"),
            PantryItem("trung-ga", null, "qua"),
            PantryItem("ing-7018987212d6", 1.0, "qua"),
            PantryItem("custom-food", null, ""),
        )
        val migrated = CanonicalIngredientIds.migrate(items)
        assertEquals(migrated.size, migrated.map { it.ingredientId }.distinct().size)
        assertEquals(5, migrated.size)
    }

    @Test
    fun unknownIdsAreUntouched() {
        val items = listOf(PantryItem("ing-unknown123", 1.0, "g"), PantryItem("custom-food", null, ""))
        assertEquals(items, CanonicalIngredientIds.migrate(items))
    }

    @Test
    fun canonicalOfAndSameIngredientResolveSlugs() {
        assertEquals(canonical, CanonicalIngredientIds.canonicalOf(slug))
        assertEquals("ing-unknown", CanonicalIngredientIds.canonicalOf("ing-unknown"))
        assertTrue(CanonicalIngredientIds.sameIngredient(slug, canonical))
        assertFalse(CanonicalIngredientIds.sameIngredient(slug, "trung-ga"))
        assertTrue(CanonicalIngredientIds.isUsedBy(setOf("ing-unrelated", canonical)))
        assertFalse(CanonicalIngredientIds.isUsedBy(setOf(slug, "trung-ga")))
    }
}
