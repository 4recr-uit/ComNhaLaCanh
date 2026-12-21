package com.example.comnhalacanh.data.offline

import com.example.comnhalacanh.data.mapper.toDomain
import com.example.comnhalacanh.data.remote.KitchenJson
import com.example.comnhalacanh.data.remote.dto.RecipeDetailDto
import kotlinx.serialization.json.*

internal fun offlineFixture(): JsonArray {
    val raw = checkNotNull(object {}.javaClass.classLoader?.getResource("contracts/offline-recipes-v1.json")).readText()
    return KitchenJson.parseToJsonElement(raw).jsonObject.getValue("recipes").jsonArray
}

internal fun offlineRecipe() = KitchenJson.decodeFromString<RecipeDetailDto>(offlineFixture().first().jsonObject.getValue("base").toString()).toDomain()
internal val pngBytes: ByteArray by lazy {
    listOf("src/main/res/drawable-nodpi/logo.png", "app/src/main/res/drawable-nodpi/logo.png")
        .map { java.io.File(it) }.first { it.isFile }.readBytes()
}
