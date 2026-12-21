package com.example.comnhalacanh

import androidx.test.platform.app.InstrumentationRegistry
import com.example.comnhalacanh.data.mapper.toDomain
import com.example.comnhalacanh.data.remote.ApiClient
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.net.URI

class RecipeCategoryBackendTest {
    @Test fun realBackendReturnsApplicationGroupsAndOriginalIds() = runBlocking {
        val base=InstrumentationRegistry.getArguments().getString("categoryTestBaseUrl")
        assumeTrue("Requires isolated category fixture backend",base!=null)
        require(URI(base!!).host in setOf("127.0.0.1","10.0.2.2","localhost"))
        val api=ApiClient(base).kitchenApi
        val cases=listOf(
            Triple("category-water-spinach","vegetable","mon_xao"),
            Triple("category-production-squid","main","mon_xao"),
            Triple("category-production-soup","soup","mon_canh"),
            Triple("category-dessert","other","mon_che"),
        )
        val ids=cases.joinToString(",") { it.first }
        for ((id,category,source) in cases) {
            val page=api.listRecipes(category=category,ids=ids,pageSize=1).toDomain()
            assertEquals(1,page.total)
            assertEquals(id,page.items.single().id)
            assertEquals(category,page.items.single().category)
            assertEquals(source,page.items.single().sourceCategory)
            val detail=api.getRecipeDetail(id,2).toDomain()
            assertEquals(id,detail.id)
            assertEquals(category,detail.category)
            assertEquals(source,detail.sourceCategory)
        }
        val all=api.listRecipes(ids=ids,pageSize=20).toDomain()
        assertEquals(4,all.total)
        assertTrue(all.items.any { it.category=="other" })
    }
}
