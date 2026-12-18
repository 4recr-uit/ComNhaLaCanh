package com.example.comnhalacanh.data.remote

import com.example.comnhalacanh.data.mapper.TasteMapper
import com.example.comnhalacanh.data.mapper.UnitMapper
import com.example.comnhalacanh.data.mapper.toDomain
import com.example.comnhalacanh.data.mapper.toDto
import com.example.comnhalacanh.data.remote.dto.ChatRequestDto
import com.example.comnhalacanh.data.remote.dto.ChatResponseDto
import com.example.comnhalacanh.data.remote.dto.RecipeDetailDto
import com.example.comnhalacanh.data.remote.dto.RecipePageDto
import com.example.comnhalacanh.data.remote.dto.RecommendationRequestDto
import com.example.comnhalacanh.data.remote.dto.RecommendationResponseDto
import com.example.comnhalacanh.domain.model.MatchGroup
import com.example.comnhalacanh.domain.model.NutritionStatus
import com.example.comnhalacanh.ui.fridge.PantryItem
import com.example.comnhalacanh.ui.profile.TastePreferences
import org.junit.Assert.*
import org.junit.Test

class DtoSerializationAndMappingTest {

    @Test
    fun recipePageIgnoresUnknownFieldsAndHandlesOmittedNullables() {
        val raw = """
            {
              "items": [
                {
                  "id": "trung-chien-hanh",
                  "title": "Trứng chiên hành lá",
                  "category": "main",
                  "defaultServings": 2,
                  "futureField": "ignored"
                }
              ],
              "total": 1,
              "extraMeta": 42
            }
        """.trimIndent()

        val page = KitchenJson.decodeFromString<RecipePageDto>(raw).toDomain()
        assertEquals(1, page.items.size)
        assertNull(page.nextCursor)
        val item = page.items.single()
        assertEquals("trung-chien-hanh", item.id)
        assertNull(item.totalMinutes)
        assertNull(item.imageUrl)
        assertEquals(2, item.defaultServings)
    }

    @Test
    fun nutritionStatusesNeverTurnNullIntoZero() {
        val raw = """
            {
              "id": "mon-moi",
              "title": "Món mới",
              "defaultServings": 2,
              "selectedServings": 2,
              "ingredients": [
                {"id": "1", "ingredientId": "tieu", "displayName": "Tiêu", "note": "Vừa đủ", "role": "to_taste"}
              ],
              "steps": [],
              "nutrition": {
                "status": "insufficient_data",
                "servings": 2,
                "uncalculatedItems": ["Tiêu (Vừa đủ)"],
                "assumptions": ["Giả định mẫu"],
                "message": "Chưa đủ dữ liệu"
              }
            }
        """.trimIndent()

        val detail = KitchenJson.decodeFromString<RecipeDetailDto>(raw).toDomain()
        assertEquals(NutritionStatus.InsufficientData, detail.nutrition.status)
        assertNull(detail.nutrition.perServing)
        assertNull(detail.nutrition.total)
        assertEquals("Chưa đủ dữ liệu", detail.nutrition.message)
        assertNull(detail.ingredients.single().quantity)
    }

    @Test
    fun recommendationRequestOmitsNullQuantityAndNeverSendsZeroQuantity() {
        val items = listOf(
            PantryItem("thit-ba-chi", 300.0, "g"),
            PantryItem("tieu", null, "g"),
        )
        val req = RecommendationRequestDto(
            servings = 4,
            pantry = items.map(PantryItem::toDto),
            taste = TasteMapper.toDto(TastePreferences().choose("mild").choose("braised").choose("shrimp")),
        )
        val json = KitchenJson.encodeToString(RecommendationRequestDto.serializer(), req)
        assertTrue(json.contains("\"servings\":4"))
        assertTrue(json.contains("\"ingredientId\":\"thit-ba-chi\""))
        assertTrue(json.contains("\"quantity\":300.0"))
        assertFalse(json.contains("\"quantity\":0"))
        assertFalse(json.contains("\"maxMinutes\":null"))
        assertTrue(json.contains("\"spiceLevel\":\"mild\""))
        assertTrue(json.contains("\"preferredTags\":[\"braised\"]"))
        assertTrue(json.contains("\"avoided\":[\"shrimp\"]"))
    }

    @Test
    fun chatRequestAndResponseMapCorrectly() {
        val req = ChatRequestDto(
            turnId = "turn-123",
            message = "Tôi còn thiếu bao nhiêu thịt?",
            recipeId = "thit-kho-trung",
            servings = 4,
        )
        val encoded = KitchenJson.encodeToString(ChatRequestDto.serializer(), req)
        assertFalse(encoded.contains("pantry"))
        assertFalse(encoded.contains("history"))

        val respJson = """
            {
              "turnId": "turn-123",
              "reply": "Bạn còn thiếu 200 g thịt ba chỉ cho 4 phần.",
              "recipes": [
                {"id": "thit-kho-trung", "title": "Thịt kho trứng", "category": "main", "defaultServings": 4}
              ],
              "calculation": {
                "recipeId": "thit-kho-trung",
                "servings": 4,
                "group": "need_more",
                "reason": "Thiếu 200 g thịt ba chỉ",
                "missingItems": [
                  {"ingredientId": "thit-ba-chi", "displayName": "Thịt ba chỉ", "missingQty": 200, "unit": "g", "formatted": "200 g thịt ba chỉ"}
                ],
                "unknownItems": []
              }
            }
        """.trimIndent()
        val domain = KitchenJson.decodeFromString<ChatResponseDto>(respJson).toDomain()
        assertEquals("turn-123", domain.turnId)
        assertEquals(1, domain.recipes.size)
        assertEquals(MatchGroup.NeedMore, domain.calculation?.group)
        assertEquals("200 g thịt ba chỉ", domain.calculation?.missingItems?.single()?.formatted)
    }

    @Test
    fun recommendationResponseMapsAllThreeGroups() {
        val raw = """
            {
              "servings": 4,
              "emptyPantry": false,
              "filteredOutAll": false,
              "cookNow": [],
              "needCheck": [],
              "needMore": [
                {
                  "recipe": {"id": "thit-kho-trung", "title": "Thịt kho trứng", "category": "main", "defaultServings": 4},
                  "group": "need_more",
                  "servings": 4,
                  "reason": "Thiếu 200 g thịt ba chỉ",
                  "matchedMainCount": 0,
                  "totalMainCount": 3,
                  "missingItems": [
                    {"ingredientId": "thit-ba-chi", "displayName": "Thịt ba chỉ", "requiredQty": 500, "availableQty": 300, "missingQty": 200, "unit": "g", "displayUnit": "g", "formatted": "200 g thịt ba chỉ"}
                  ],
                  "unknownItems": []
                }
              ]
            }
        """.trimIndent()

        val result = KitchenJson.decodeFromString<RecommendationResponseDto>(raw).toDomain()
        assertEquals(4, result.servings)
        assertTrue(result.cookNow.isEmpty())
        assertEquals(1, result.needMore.size)
        assertEquals(200.0, result.needMore.single().missingItems.single().missingQty!!, 0.001)
    }

    @Test
    fun unitMapperHandlesVietnameseLabelsAndCanonicalCodes() {
        assertEquals("qua", UnitMapper.toCanonicalCode("quả"))
        assertEquals("quả", UnitMapper.toDisplayLabel("qua"))
        assertEquals("thia-canh", UnitMapper.toCanonicalCode("thìa canh"))
        assertEquals("thìa canh", UnitMapper.toDisplayLabel("thia-canh"))
        assertEquals("thia-ca-phe", UnitMapper.toCanonicalCode("thìa cà phê"))
        assertEquals("bia", UnitMapper.toCanonicalCode("bìa"))
        assertEquals("bìa", UnitMapper.toDisplayLabel("bia"))
    }
}
