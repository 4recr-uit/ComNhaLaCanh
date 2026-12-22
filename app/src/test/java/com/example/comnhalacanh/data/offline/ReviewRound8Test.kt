package com.example.comnhalacanh.data.offline

import com.example.comnhalacanh.domain.model.ScaledIngredient
import com.example.comnhalacanh.domain.model.RecipeDetail
import com.example.comnhalacanh.domain.model.RecipeSearchScope
import com.example.comnhalacanh.ui.discover.LocalRecipeSearchMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewRound8Test {

    private fun recipe(id: String, title: String, ingredient: String = "Gia vị"): RecipeDetail = RecipeDetail(
        id = id,
        title = title,
        summary = "Dữ liệu giả lập kiểm thử vòng 8",
        category = "main",
        difficulty = "easy",
        spiceLevel = "none",
        totalMinutes = 30,
        defaultServings = 4,
        selectedServings = 4,
        imageUrl = null,
        source = "test-fixture-round8",
        tags = emptyList(),
        ingredients = listOf(
            ScaledIngredient(
                id = "$id-line",
                ingredientId = "$id-ing",
                displayName = ingredient,
                quantity = 100.0,
                unit = "g",
                displayUnit = "g",
                role = "main",
            ),
        ),
        steps = emptyList(),
    )

    @Test
    fun negationQueries_requireDirectNegationInTarget() {
        val base = listOf(
            recipe("rec-7ff48ac7d77b", "Kho quẹt không thịt", "Nước mắm"),
            recipe("rec-79fbdea2976a", "Thịt kho trứng không cần nước dừa", "Thịt heo"),
            recipe("rec-59995af36366", "Mực nhồi thịt bằng nồi chiên không dầu", "Mực"),
            recipe("rec-thit-kho-ncd", "Thịt kho bằng nồi chiên không dầu", "Thịt heo"),
            recipe("rec-double-neg", "Bánh flan không đường không dầu", "Trứng gà"),
        )
        val withoutMeatless = base.filterNot { it.id == "rec-7ff48ac7d77b" }

        for (scope in listOf(RecipeSearchScope.Title, RecipeSearchScope.Auto)) {
            for (q in listOf("không thịt", "khong thit")) {
                val res = LocalRecipeSearchMatcher.search(base, q, scope)
                assertEquals("base q=$q scope=$scope", listOf("rec-7ff48ac7d77b"), res.items.map { it.id })

                val emptyRes = LocalRecipeSearchMatcher.search(withoutMeatless, q, scope)
                assertEquals("without meatless q=$q scope=$scope", 0, emptyRes.total)
                assertTrue(emptyRes.items.isEmpty())
            }

            for (q in listOf("thịt kho", "thit kho")) {
                val res = LocalRecipeSearchMatcher.search(base, q, scope)
                assertEquals(
                    "reverse q=$q scope=$scope",
                    listOf("rec-79fbdea2976a", "rec-thit-kho-ncd"),
                    res.items.map { it.id },
                )
            }

            for (q in listOf("không đường không dầu", "khong duong khong dau")) {
                val res = LocalRecipeSearchMatcher.search(base, q, scope)
                assertEquals("double neg q=$q scope=$scope", listOf("rec-double-neg"), res.items.map { it.id })
            }

            val noOil = LocalRecipeSearchMatcher.search(base, "không dầu", scope)
            assertEquals(
                listOf("rec-double-neg", "rec-thit-kho-ncd", "rec-59995af36366"),
                noOil.items.map { it.id },
            )
            val airFryer = LocalRecipeSearchMatcher.search(base, "nồi chiên không dầu", scope)
            assertEquals(
                listOf("rec-thit-kho-ncd", "rec-59995af36366"),
                airFryer.items.map { it.id },
            )
        }
    }

    @Test
    fun khoVsDried_respectsAccentAndPhrasePosition_withAndWithoutSuffix() {
        for (withSuffix in listOf(false, true)) {
            val suffix = if (withSuffix) " (Công thức được chia sẻ từ người dùng)" else ""
            val recipes = listOf(
                recipe("ga-kho", "Gà kho lá chanh", "Thịt gà"),
                recipe("kho-ga-lc", "Khô gà lá chanh$suffix", "Thịt gà"),
                recipe("kho-ga-exact", "Khô gà", "Thịt gà"),
                recipe("goi-xoai-1", "Gỏi xoài khô gà tóp mỡ", "Xoài"),
                recipe("goi-xoai-2", "Gỏi xoài khô gà chanh ớt", "Xoài"),
                recipe("ga-mang-kho", "Gà nấu măng khô", "Măng khô"),
                recipe("bo-kho", "Thịt bò kho", "Thịt bò"),
                recipe("bo-kho-dried", "Thịt bò khô$suffix", "Thịt bò"),
                recipe("muc-kho-nuong", "Mực khô nướng", "Mực"),
                recipe("kho-muc-nuong", "Khô mực nướng", "Mực"),
            )

            val gaKho = LocalRecipeSearchMatcher.search(recipes, "gà kho lá chanh", RecipeSearchScope.Auto).items.map { it.id }
            assertEquals("suffix=$withSuffix gà kho lá chanh", listOf("ga-kho"), gaKho)

            val khoGaLc = LocalRecipeSearchMatcher.search(recipes, "khô gà lá chanh", RecipeSearchScope.Auto).items.map { it.id }
            assertEquals("suffix=$withSuffix khô gà lá chanh", listOf("kho-ga-lc"), khoGaLc)

            val thitBoKho = LocalRecipeSearchMatcher.search(recipes, "thịt bò kho", RecipeSearchScope.Auto).items.map { it.id }
            assertEquals("suffix=$withSuffix thịt bò kho", listOf("bo-kho"), thitBoKho)

            val thitBoKhoNoAccent = LocalRecipeSearchMatcher.search(recipes, "thit bo kho", RecipeSearchScope.Auto).items.map { it.id }
            assertEquals("suffix=$withSuffix thit bo kho", listOf("bo-kho", "bo-kho-dried"), thitBoKhoNoAccent)

            val khoGaUnacc = LocalRecipeSearchMatcher.search(recipes, "kho ga", RecipeSearchScope.Auto).items.map { it.id }
            assertEquals("suffix=$withSuffix kho ga top", "kho-ga-exact", khoGaUnacc.firstOrNull())
            assertTrue("goi-xoai-1 missing in $khoGaUnacc", "goi-xoai-1" in khoGaUnacc)
            assertTrue("goi-xoai-2 missing in $khoGaUnacc", "goi-xoai-2" in khoGaUnacc)
            assertFalse("ga-mang-kho forbidden in $khoGaUnacc", "ga-mang-kho" in khoGaUnacc)

            val khoMuc = LocalRecipeSearchMatcher.search(recipes, "kho muc nuong", RecipeSearchScope.Auto).items.map { it.id }
            assertTrue("kho-muc-nuong missing in $khoMuc", "kho-muc-nuong" in khoMuc)
            assertTrue("muc-kho-nuong missing in $khoMuc", "muc-kho-nuong" in khoMuc)

            val gaKhoUnacc = LocalRecipeSearchMatcher.search(recipes, "ga kho la chanh", RecipeSearchScope.Auto).items.map { it.id }
            assertEquals("suffix=$withSuffix ga kho la chanh", listOf("ga-kho"), gaKhoUnacc)
        }
    }

    @Test
    fun khoQua_excludesOvernightTemporalPhrase_keepsExplicitQueries() {
        val full = listOf(
            recipe("ca-kho-qua-dem", "Cá kho qua đêm", "Cá"),
            recipe("kho-qua-ham-chay", "Khổ qua hầm chay", "Khổ qua"),
            recipe("vit-kho-kho-qua", "Vịt kho khổ qua", "Vịt"),
            recipe("ca-qua-kho-chuoi", "Cá quả kho chuối", "Cá quả"),
            recipe("canh-kho-qua", "Canh khổ qua nhồi thịt", "Khổ qua"),
        )
        val onlyOvernight = listOf(recipe("ca-kho-qua-dem", "Cá kho qua đêm", "Cá"))

        val resFull = LocalRecipeSearchMatcher.search(full, "kho qua", RecipeSearchScope.Auto).items.map { it.id }
        assertEquals("kho-qua-ham-chay", resFull.firstOrNull())
        assertFalse("ca-kho-qua-dem" in resFull)
        assertFalse("ca-qua-kho-chuoi" in resFull)

        val resOnly = LocalRecipeSearchMatcher.search(onlyOvernight, "kho qua", RecipeSearchScope.Auto)
        assertEquals(0, resOnly.total)

        assertEquals(
            "ca-kho-qua-dem",
            LocalRecipeSearchMatcher.search(full, "cá kho qua đêm", RecipeSearchScope.Auto).items.firstOrNull()?.id,
        )
        assertEquals(
            "ca-qua-kho-chuoi",
            LocalRecipeSearchMatcher.search(full, "cá quả kho", RecipeSearchScope.Auto).items.firstOrNull()?.id,
        )
        assertEquals(
            "canh-kho-qua",
            LocalRecipeSearchMatcher.search(full, "canh kho qua", RecipeSearchScope.Auto).items.firstOrNull()?.id,
        )
        assertEquals(
            "kho-qua-ham-chay",
            LocalRecipeSearchMatcher.search(full, "khổ qua", RecipeSearchScope.Auto).items.firstOrNull()?.id,
        )
    }

    @Test
    fun searchMixed_partialOfflineNotebook_preservesIngredientCacheSearch() {
        val details = listOf(
            recipe("r-full-1", "Gà kho lá chanh", "Khổ qua"),
            recipe("r-full-2", "Cá kho qua đêm", "Thịt heo"),
        )
        val summaryOnly = recipe("r-sum-1", "Khô gà lá chanh", "Không có cache").toSummary()
        val summaries = details.map { it.toSummary() } + summaryOnly
        val detailsById = details.associateBy { it.id }

        val accented = LocalRecipeSearchMatcher.searchMixed(summaries, detailsById, "gà kho lá chanh", RecipeSearchScope.Auto)
        assertEquals(listOf("r-full-1"), accented.items.map { it.id })

        val cachedIng = LocalRecipeSearchMatcher.searchMixed(summaries, detailsById, "khổ qua", RecipeSearchScope.Auto)
        assertEquals(listOf("r-full-1"), cachedIng.items.map { it.id })
        assertEquals("ingredient", cachedIng.matchedScope)

        val emptyOvernight = LocalRecipeSearchMatcher.searchMixed(summaries, detailsById, "kho qua", RecipeSearchScope.Auto)
        assertEquals(listOf("r-full-1"), emptyOvernight.items.map { it.id })
        assertEquals("ingredient", emptyOvernight.matchedScope)
    }
}
