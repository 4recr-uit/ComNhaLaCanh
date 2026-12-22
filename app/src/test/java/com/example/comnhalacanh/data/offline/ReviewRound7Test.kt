package com.example.comnhalacanh.data.offline

import com.example.comnhalacanh.domain.model.RecipeDetail
import com.example.comnhalacanh.domain.model.RecipeSearchScope
import com.example.comnhalacanh.domain.model.RecipeSummary
import com.example.comnhalacanh.domain.model.searchStagePriority
import com.example.comnhalacanh.ui.discover.LocalRecipeSearchMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewRound7Test {
    private val base = offlineRecipe()

    private fun recipe(id: String, title: String): RecipeDetail =
        base.copy(id = id, title = title, ingredients = emptyList())

    private fun mergeChunks(dishes: List<RecipeDetail>, query: String, scope: RecipeSearchScope): List<RecipeSummary> {
        var bestPrio = Int.MAX_VALUE
        val winners = linkedMapOf<String, RecipeSummary>()
        dishes.chunked(40).forEach { chunk ->
            val page = LocalRecipeSearchMatcher.search(chunk, query, scope)
            if (page.items.isNotEmpty()) {
                val prio = searchStagePriority(page.matchStage, page.matchedScope)
                if (prio < bestPrio) {
                    bestPrio = prio
                    winners.clear()
                }
                if (prio == bestPrio) {
                    page.items.forEach { winners[it.id] = it }
                }
            }
        }
        return winners.values.sortedWith(compareBy({ it.rankKey ?: "\uffff" }, { it.id }))
    }

    @Test
    fun khoGaLaChanhKeepsDriedDishFirstWhenBraisedDishExists() {
        val khoGa = recipe("rec-77e94aa7161a", "Khô gà lá chanh (Công thức được chia sẻ từ người dùng)")
        val gaKho = recipe("rec-bbcc3400655c", "Gà kho lá chanh")
        val sets = mapOf(
            "setA" to listOf(khoGa),
            "setB_fwd" to listOf(khoGa, gaKho),
            "setB_rev" to listOf(gaKho, khoGa),
        )
        for ((name, items) in sets) {
            for (scope in listOf(RecipeSearchScope.Auto, RecipeSearchScope.Title)) {
                val full = LocalRecipeSearchMatcher.search(items, "kho ga la chanh", scope)
                val mixed = LocalRecipeSearchMatcher.searchMixed(items.map { it.toSummary() }, emptyMap(), "kho ga la chanh", scope)
                assertEquals("$name full first", khoGa.id, full.items.firstOrNull()?.id)
                assertEquals("$name mixed first", khoGa.id, mixed.items.firstOrNull()?.id)

                val short = LocalRecipeSearchMatcher.search(items, "kho ga", scope)
                assertEquals("$name kho ga first", khoGa.id, short.items.firstOrNull()?.id)

                val accKho = LocalRecipeSearchMatcher.search(items, "khô gà lá chanh", scope)
                assertEquals("$name accented khô", listOf(khoGa.id), accKho.items.map { it.id })

                if (items.size == 2) {
                    val rev = LocalRecipeSearchMatcher.search(items, "ga kho la chanh", scope)
                    assertEquals("$name ga kho la chanh first", gaKho.id, rev.items.firstOrNull()?.id)
                    val accGa = LocalRecipeSearchMatcher.search(items, "gà kho lá chanh", scope)
                    assertEquals("$name accented gà kho", listOf(gaKho.id), accGa.items.map { it.id })
                }
            }
        }

        val mucSet = listOf(recipe("rec-m1", "Mực khô nướng"), recipe("rec-m2", "Khô mực nướng"))
        for (scope in listOf(RecipeSearchScope.Auto, RecipeSearchScope.Title)) {
            val page = LocalRecipeSearchMatcher.search(mucSet, "kho muc nuong", scope)
            assertTrue("both muc dishes", page.items.map { it.id }.toSet().containsAll(setOf("rec-m1", "rec-m2")))
        }
    }

    @Test
    fun khoQuaPrioritizesBitterMelonAndExcludesFruitBraisedMatches() {
        val mixed = listOf(
            recipe("rec-658e8aa1baa9", "Khổ qua hầm chay"),
            recipe("rec-766ae8d7eaf8", "Vịt kho khổ qua"),
            recipe("rec-92ee08160663", "Cá quả kho chuối"),
            recipe("rec-qua-1", "Quả chay kho cá"),
            recipe("rec-qua-2", "Rau củ quả luộc chấm kho quẹt"),
            recipe("rec-kq-canh", "Canh khổ qua nhồi thịt"),
        )
        for (scope in listOf(RecipeSearchScope.Auto, RecipeSearchScope.Title)) {
            val page = LocalRecipeSearchMatcher.search(mixed, "kho qua", scope)
            val ids = page.items.map { it.id }.toSet()
            assertTrue("contains bitter melon", ids.containsAll(setOf("rec-658e8aa1baa9", "rec-766ae8d7eaf8", "rec-kq-canh")))
            assertFalse("excludes cá quả kho chuối", "rec-92ee08160663" in ids)
            assertFalse("excludes quả chay kho cá", "rec-qua-1" in ids)
            assertFalse("excludes rau củ quả kho quẹt", "rec-qua-2" in ids)

            val caQuaKho = LocalRecipeSearchMatcher.search(mixed, "cá quả kho", scope)
            assertEquals("rec-92ee08160663", caQuaKho.items.firstOrNull()?.id)

            val canhKQ = LocalRecipeSearchMatcher.search(mixed, "canh kho qua", scope)
            assertEquals(listOf("rec-kq-canh"), canhKQ.items.map { it.id })

            val accKQ = LocalRecipeSearchMatcher.search(mixed, "khổ qua", scope)
            assertEquals(3, accKQ.items.size)
        }

        val onlyQua = mixed.filter { it.id in setOf("rec-92ee08160663", "rec-qua-1", "rec-qua-2") }
        for (scope in listOf(RecipeSearchScope.Auto, RecipeSearchScope.Title)) {
            val page = LocalRecipeSearchMatcher.search(onlyQua, "kho qua", scope)
            assertTrue("only qua subset should be empty, got=${page.items.map { it.title }}", page.items.isEmpty())
        }
    }

    @Test
    fun directNegationExcludesKhoQuetKhongThitWithoutBlockingNoOil() {
        val dishes = listOf(
            recipe("rec-7ff48ac7d77b", "Kho quẹt không thịt"),
            recipe("rec-no-oil", "Thịt kho bằng nồi chiên không dầu"),
            recipe("rec-tau", "Thịt kho tàu"),
        )
        for (scope in listOf(RecipeSearchScope.Auto, RecipeSearchScope.Title)) {
            for (q in listOf("thịt kho", "thit kho")) {
                val page = LocalRecipeSearchMatcher.search(dishes, q, scope)
                val ids = page.items.map { it.id }.toSet()
                assertFalse("$q excludes không thịt", "rec-7ff48ac7d77b" in ids)
                assertTrue("$q keeps không dầu", "rec-no-oil" in ids)
            }
            for (q in listOf("không thịt", "khong thit", "kho quẹt không thịt")) {
                val page = LocalRecipeSearchMatcher.search(dishes, q, scope)
                assertEquals("$q first", "rec-7ff48ac7d77b", page.items.firstOrNull()?.id)
            }
        }
    }

    @Test
    fun chunked40Plus2MatchesFullSetOrderAndIds() {
        val fillers = (1..39).map { i -> recipe("fill-$i", "Canh rau nấu tôm $i") }
        val lastFiller = recipe("fill-40", "Canh rau nấu tôm 40")
        val khoGa = recipe("rec-77e94aa7161a", "Khô gà lá chanh (Công thức được chia sẻ từ người dùng)")
        val gaKho = recipe("rec-bbcc3400655c", "Gà kho lá chanh")

        val full = LocalRecipeSearchMatcher.search(fillers + lastFiller + khoGa + gaKho, "kho ga la chanh", RecipeSearchScope.Auto)
        val merged1 = mergeChunks(listOf(khoGa) + fillers + lastFiller + gaKho, "kho ga la chanh", RecipeSearchScope.Auto)
        val merged2 = mergeChunks(listOf(gaKho) + fillers + lastFiller + khoGa, "kho ga la chanh", RecipeSearchScope.Auto)
        assertEquals(full.items.map { it.id }, merged1.map { it.id })
        assertEquals(full.items.map { it.id }, merged2.map { it.id })
        assertEquals(khoGa.id, merged1.first().id)
    }
}
