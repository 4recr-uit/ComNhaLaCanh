package com.example.comnhalacanh.data

import com.example.comnhalacanh.ui.fridge.PantryItem

/**
 * Maps slug IDs used by quick-add chips to the canonical catalog IDs returned by ingredient search.
 * Slugs keep working whenever the catalog does not contain the canonical ID.
 */
object CanonicalIngredientIds {
    val slugToCanonical: Map<String, String> = mapOf(
        "thit-ba-chi" to "ing-a072a0284dae",
        "trung-ga" to "ing-7018987212d6",
        "nuoc-dua" to "ing-ac59641469a1",
        "hanh-tim" to "ing-c9a0be549bd6",
        "nuoc-mam" to "ing-2c79bf90c1dd",
        "duong" to "ing-01ec403e2ea2",
        "tieu" to "ing-e9a0dc8f9017",
        "rau-ngot" to "ing-93a87710f168",
        "tom-tuoi" to "ing-e1cc5b23f0fd",
        "nuoc" to "ing-4c2b0da7c2a2",
        "dau-an" to "ing-01e5e9881960",
        "muoi" to "ing-8ecf82a44066",
        "rau-muong" to "ing-f0bbffdd1d47",
        "toi" to "ing-617715c8e254",
        "nuoc-tuong" to "ing-0d22d0036aad",
        "dau-hu-chien" to "ing-33b97a0e94fc",
        "dau-hu-trang" to "ing-a741c5ccfb0d",
        "ca-chua" to "ing-eb577d4dc426",
        "hanh-la" to "ing-2b941607b627",
        "nam-huong" to "ing-0e5018a21a8b",
        "dau-phong" to "ing-6aa89b404c88",
        "ot-tuoi" to "ing-468b2967144b",
        "chanh" to "ing-bce7ce8f8f76",
    )

    private val canonicalIds: Set<String> = slugToCanonical.values.toSet()

    fun isUsedBy(catalogIds: Set<String>): Boolean = catalogIds.any { it in canonicalIds }

    fun canonicalOf(id: String): String = slugToCanonical[id] ?: id

    fun sameIngredient(a: String, b: String): Boolean = canonicalOf(a) == canonicalOf(b)

    /**
     * Rewrites slug IDs to canonical IDs without losing quantities. A slug item merges into the entry
     * for its canonical ID only when quantities are compatible; otherwise it stays as a separate entry.
     */
    fun migrate(items: List<PantryItem>): List<PantryItem> {
        val result = mutableListOf<PantryItem>()
        val slots = mutableMapOf<String, Int>()
        for (item in items) {
            val canonical = canonicalOf(item.ingredientId)
            val converted = item.copy(ingredientId = canonical)
            val slot = slots[canonical]
            when {
                slot != null && canMerge(result[slot], converted) -> result[slot] = merge(result[slot], converted)
                slot != null -> result += item
                // A canonical entry already exists later in the list and cannot absorb this slug item.
                canonical != item.ingredientId && items.any { it.ingredientId == canonical && !canMerge(item, it) } ->
                    result += item
                else -> {
                    slots[canonical] = result.size
                    result += converted
                }
            }
        }
        return result
    }

    private fun canMerge(a: PantryItem, b: PantryItem): Boolean =
        (a.quantity == null && b.quantity == null) || (a.quantity != null && b.quantity != null && a.unit == b.unit)

    private fun merge(a: PantryItem, b: PantryItem): PantryItem = a.copy(
        quantity = if (a.quantity != null && b.quantity != null) a.quantity + b.quantity else null,
        displayName = a.displayName ?: b.displayName,
        stateLabel = a.stateLabel ?: b.stateLabel,
        supportedUnits = (a.supportedUnits + b.supportedUnits).distinct(),
    )
}
