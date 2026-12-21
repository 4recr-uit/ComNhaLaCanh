package com.example.comnhalacanh.data.remote

import com.example.comnhalacanh.R
import com.example.comnhalacanh.data.mapper.toDomain
import com.example.comnhalacanh.data.remote.dto.RecipeDetailDto
import com.example.comnhalacanh.data.remote.dto.RecipePageDto
import com.example.comnhalacanh.domain.model.RecipeDetail
import com.example.comnhalacanh.ui.components.categoryLabelRes
import org.junit.Assert.*
import org.junit.Test

class RecipeCategoryContractTest {
    @Test fun normalizedListRetainsSourceAndStableIds() {
        val page = KitchenJson.decodeFromString<RecipePageDto>("""
            {"items":[
                {"id":"rec-stable-rau","title":"Rau muống xào tỏi","category":"vegetable","sourceCategory":"mon_xao"},
                {"id":"rec-stable-muc","title":"Mực xào tỏi","category":"main","sourceCategory":"mon_xao"},
                {"id":"rec-stable-canh","title":"Canh hàu","category":"soup","sourceCategory":"mon_canh"},
                {"id":"rec-stable-che","title":"Chè đậu xanh","category":"other","sourceCategory":"mon_che"}
            ],"total":4}
        """).toDomain()
        assertEquals(listOf("vegetable","main","soup","other"),page.items.map { it.category })
        assertEquals(listOf("mon_xao","mon_xao","mon_canh","mon_che"),page.items.map { it.sourceCategory })
        assertEquals("rec-stable-rau",page.items.first().id)
        assertEquals(R.string.discover_vegetable,categoryLabelRes(page.items[0].category))
        assertEquals(R.string.discover_main,categoryLabelRes(page.items[1].category))
        assertEquals(R.string.discover_soup,categoryLabelRes(page.items[2].category))
        assertNull(categoryLabelRes(page.items[3].category))
    }

    @Test fun sourceCategorySurvivesOfflineSerializationAndDetailProjection() {
        val detail=KitchenJson.decodeFromString<RecipeDetailDto>("""
            {"id":"rec-stable-rau","title":"Rau muống xào tỏi","category":"vegetable","sourceCategory":"mon_xao"}
        """).toDomain()
        val stored=KitchenJson.encodeToString(RecipeDetail.serializer(),detail)
        val restored=KitchenJson.decodeFromString<RecipeDetail>(stored)
        assertEquals(detail,restored)
        assertEquals("mon_xao",restored.sourceCategory)
        assertEquals("mon_xao",restored.toSummary().sourceCategory)
        assertEquals("vegetable",restored.toSummary().category)
        val legacy=KitchenJson.decodeFromString<RecipeDetail>("""{"id":"old","title":"Old","category":"soup"}""")
        assertEquals("",legacy.sourceCategory)
        assertEquals("soup",legacy.category)
    }
}
