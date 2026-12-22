package com.example.comnhalacanh.data.remote

import com.example.comnhalacanh.data.local.KitchenLocalCache
import com.example.comnhalacanh.data.repository.DefaultChatRepository
import com.example.comnhalacanh.data.repository.DefaultIngredientRepository
import com.example.comnhalacanh.data.repository.DefaultRecipeRepository
import com.example.comnhalacanh.data.repository.DefaultRecommendationRepository
import com.example.comnhalacanh.domain.model.AppErrorKind
import com.example.comnhalacanh.domain.model.AppException
import com.example.comnhalacanh.domain.model.MatchGroup
import com.example.comnhalacanh.domain.model.NutritionStatus
import com.example.comnhalacanh.ui.fridge.PantryItem
import com.example.comnhalacanh.ui.profile.TastePreferences
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class KitchenApiMockWebServerTest {
    private lateinit var server: MockWebServer
    private lateinit var client: ApiClient
    private val cache = KitchenLocalCache(null)

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start(java.net.InetAddress.getByName("127.0.0.1"), 0)
        client = ApiClient("http://127.0.0.1:${server.port}/")
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun healthAndReadyEndpointsWork() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"status":"ok"}"""))
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"status":"ready"}"""))

        assertEquals("ok", client.kitchenApi.getHealth().status)
        assertEquals("ready", client.kitchenApi.getReady().status)

        val r1 = server.takeRequest()
        val r2 = server.takeRequest()
        assertEquals("GET", r1.method)
        assertEquals("/healthz", r1.path)
        assertEquals("GET", r2.method)
        assertEquals("/readyz", r2.path)
    }

    @Test
    fun ingredientSearchSendsQueryParamsAndParsesResults() = runBlocking {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"items":[{"id":"dau-hu-chien","name":"Đậu hũ chiên","state":"fried","stateLabel":"Đã chiên","category":"protein","defaultUnit":"mieng","supportedUnits":["mieng","g"]}]}""",
            ),
        )
        val repo = DefaultIngredientRepository(client.kitchenApi, cache)
        val res = repo.searchIngredients("dau phu", limit = 20)

        assertFalse(res.isFromCache)
        assertEquals("dau-hu-chien", res.data.single().id)

        val recorded = server.takeRequest()
        assertEquals("GET", recorded.method)
        assertEquals("/v1/ingredients", recorded.requestUrl?.encodedPath)
        assertEquals("dau phu", recorded.requestUrl?.queryParameter("q"))
        assertEquals("20", recorded.requestUrl?.queryParameter("limit"))
    }

    @Test
    fun recipesListAndDetailParseCorrectly() = runBlocking {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"items":[{"id":"trung-chien-hanh","title":"Trứng chiên hành lá","summary":"Nhanh gọn","category":"main","totalMinutes":10,"defaultServings":2}],"nextCursor":"c2","total":9}""",
            ),
        )
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"id":"thit-kho-trung","title":"Thịt kho trứng","category":"main","defaultServings":4,"selectedServings":2,"ingredients":[{"id":"1","ingredientId":"thit-ba-chi","displayName":"Thịt ba chỉ","quantity":250,"unit":"g","displayUnit":"g","formatted":"250 g","role":"main"}],"steps":[{"id":"s1","order":1,"instruction":"Ướp thịt"}],"tips":["Giữ lửa nhỏ"],"nutrition":{"status":"partial","servings":2,"perServing":{"kcal":758.6,"proteinG":19.3,"carbsG":8.8,"fatG":71.2},"total":{"kcal":1517.3,"proteinG":38.5,"carbsG":17.5,"fatG":142.4},"assumptions":["Theo USDA"]}}""",
            ),
        )

        val repo = DefaultRecipeRepository(client.kitchenApi, cache)
        val page = repo.getRecipes(category = "main", sort = "quickest", pageSize = 20).data
        assertEquals("c2", page.nextCursor)
        assertEquals(9, page.total)
        assertEquals("trung-chien-hanh", page.items.single().id)

        val detail = repo.getRecipeDetail("thit-kho-trung", servings = 2).data
        assertEquals(2, detail.selectedServings)
        assertEquals(NutritionStatus.Partial, detail.nutrition.status)
        assertEquals(758.6, detail.nutrition.perServing!!.kcal, 0.01)

        val listReq = server.takeRequest()
        assertEquals("main", listReq.requestUrl?.queryParameter("category"))
        assertEquals("quickest", listReq.requestUrl?.queryParameter("sort"))
        assertNull(listReq.requestUrl?.queryParameter("scope"))
        val detailReq = server.takeRequest()
        assertEquals("/v1/recipes/thit-kho-trung", detailReq.requestUrl?.encodedPath)
        assertEquals("2", detailReq.requestUrl?.queryParameter("servings"))
    }

    @Test
    fun recipeDetailParsesInputTotalsNutritionFields() = runBlocking {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"id":"rec-de1c200aed4d","title":"Bơ hạnh nhân","category":"sauce","defaultServings":4,"selectedServings":2,"ingredients":[],"steps":[],"tips":[],"nutrition":{"status":"complete","servings":2,"perServing":{"kcal":884.5,"proteinG":31.7,"carbsG":36.7,"fatG":74.9},"total":{"kcal":1768.9,"proteinG":63.5,"carbsG":73.3,"fatG":149.8},"assumptions":["note"],"verificationStatus":"unverified","isUnverifiedCandidate":true,"displayLabel":"Ước tính – chưa xác minh","calculatedLineCount":3,"totalLineCount":3,"calculatedMainCount":1,"totalMainCount":1,"missingMainCount":0,"includedOptionalItems":["Muối","Mật ong"],"seasoningOrOptionalOnly":false,"scopeLabel":"Ước tính từ nguyên liệu trước khi nấu"}}""",
            ),
        )
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"id":"rec-seasoning-only","title":"Món chỉ có gia vị","category":"sauce","defaultServings":2,"selectedServings":2,"ingredients":[],"steps":[],"tips":[],"nutrition":{"status":"partial","servings":2,"perServing":{"kcal":60.0,"proteinG":0.0,"carbsG":0.0,"fatG":6.8},"total":{"kcal":120.0,"proteinG":0.0,"carbsG":0.0,"fatG":13.6},"uncalculatedItems":["Thịt bò (thiếu định lượng hoặc đơn vị)"],"assumptions":["note"],"verificationStatus":"unverified","isUnverifiedCandidate":true,"displayLabel":"Ước tính – chưa xác minh","calculatedLineCount":1,"totalLineCount":2,"calculatedMainCount":0,"totalMainCount":1,"missingMainCount":1,"seasoningOrOptionalOnly":true,"scopeLabel":"Tổng các nguyên liệu đã tính"}}""",
            ),
        )

        val repo = DefaultRecipeRepository(client.kitchenApi, cache)
        val almond = repo.getRecipeDetail("rec-de1c200aed4d", servings = 2).data.nutrition
        assertEquals(NutritionStatus.Complete, almond.status)
        assertTrue(almond.isUnverifiedCandidate)
        assertEquals("unverified", almond.verificationStatus)
        assertEquals(3, almond.calculatedLineCount)
        assertEquals(3, almond.totalLineCount)
        assertEquals(1, almond.calculatedMainCount)
        assertEquals(1, almond.totalMainCount)
        assertEquals(0, almond.missingMainCount)
        assertEquals(listOf("Muối", "Mật ong"), almond.includedOptionalItems)
        assertFalse(almond.seasoningOrOptionalOnly)
        assertEquals("Ước tính từ nguyên liệu trước khi nấu", almond.scopeLabel)

        val seasoning = repo.getRecipeDetail("rec-seasoning-only", servings = 2).data.nutrition
        assertEquals(NutritionStatus.Partial, seasoning.status)
        assertEquals(1, seasoning.missingMainCount)
        assertTrue(seasoning.seasoningOrOptionalOnly)
        assertEquals("Tổng các nguyên liệu đã tính", seasoning.scopeLabel)
    }

    @Test
    fun recipesSearchSendsScopeAndParsesMatchedScopeAndRankKey() = runBlocking {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"items":[{"id":"thit-kho-trung","title":"Thịt kho trứng","category":"main","defaultServings":4,"rankKey":"1|00|00|00|00|0000|0000|0000|02147483648|thit-kho-trung"}],"total":1,"matchedScope":"ingredient"}""",
            ),
        )
        val repo = DefaultRecipeRepository(client.kitchenApi, cache)
        val page = repo.getRecipes(query = "nuoc dua", scope = "auto", sort = "editorial", pageSize = 20).data
        assertEquals("ingredient", page.matchedScope)
        assertEquals("1|00|00|00|00|0000|0000|0000|02147483648|thit-kho-trung", page.items.single().rankKey)

        val req = server.takeRequest()
        assertEquals("/v1/recipes", req.requestUrl?.encodedPath)
        assertEquals("nuoc dua", req.requestUrl?.queryParameter("q"))
        assertEquals("auto", req.requestUrl?.queryParameter("scope"))
        assertEquals("editorial", req.requestUrl?.queryParameter("sort"))
    }

    @Test
    fun recommendationsSendsStrictJsonAndMapsMissingPorkShortage() = runBlocking {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"servings":4,"emptyPantry":false,"filteredOutAll":false,"cookNow":[],"needCheck":[],"needMore":[{"recipe":{"id":"thit-kho-trung","title":"Thịt kho trứng","category":"main","defaultServings":4},"group":"need_more","servings":4,"reason":"Thiếu 200 g thịt ba chỉ","missingItems":[{"ingredientId":"thit-ba-chi","displayName":"Thịt ba chỉ","requiredQty":500,"availableQty":300,"missingQty":200,"unit":"g","displayUnit":"g","formatted":"200 g thịt ba chỉ"}],"unknownItems":[]}]}""",
            ),
        )
        val repo = DefaultRecommendationRepository(client.kitchenApi, cache)
        val result = repo.getRecommendations(
            pantry = listOf(PantryItem("thit-ba-chi", 300.0, "g"), PantryItem("tieu", null, "g")),
            servings = 4,
            maxMinutes = null,
            taste = TastePreferences().choose("shrimp"),
        ).data

        assertEquals(MatchGroup.NeedMore, result.needMore.single().group)
        assertEquals("200 g thịt ba chỉ", result.needMore.single().missingItems.single().formatted)

        val req = server.takeRequest()
        assertEquals("POST", req.method)
        assertEquals("/v1/recommendations", req.path)
        val body = req.body.readUtf8()
        assertFalse(body.contains("\"quantity\":0"))
        assertTrue(body.contains("\"avoided\":[\"shrimp\"]"))
    }

    @Test
    fun chatSuccessAnd503OfflineThenRetrySuccess() = runBlocking {
        val chatRepo = DefaultChatRepository(client.chatApi, accessToken = { "test-chat-access" })

        // 1) AI offline -> HTTP 503
        server.enqueue(
            MockResponse().setResponseCode(503).setBody(
                """{"error":{"code":"SERVICE_UNAVAILABLE","message":"Bếp AI tạm gián đoạn.","retryable":true,"requestId":"req-503"}}""",
            ),
        )
        try {
            chatRepo.sendMessage(turnId = "t-1", message = "Hôm nay nấu gì?")
            fail("Expected AppException for HTTP 503")
        } catch (e: AppException) {
            assertEquals(AppErrorKind.AiServiceUnavailable, e.error.kind)
            assertTrue(e.error.retryable)
        }

        // 2) Retry when AI comes back online -> HTTP 200
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"turnId":"t-2","reply":"Bạn có thể nấu Thịt kho trứng.","recipes":[{"id":"thit-kho-trung","title":"Thịt kho trứng","category":"main","defaultServings":4}]}""",
            ),
        )
        val reply = chatRepo.sendMessage(turnId = "t-2", message = "Hôm nay nấu gì?")
        assertEquals("t-2", reply.turnId)
        assertEquals("Bạn có thể nấu Thịt kho trứng.", reply.reply)
        assertEquals("thit-kho-trung", reply.recipes.single().id)
    }

    @Test
    fun malformedJsonAndEmptyBodyProduceMalformedResponseError() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(200).setBody("{bad-json"))
        server.enqueue(MockResponse().setResponseCode(200).setBody(""))
        val repo = DefaultRecipeRepository(client.kitchenApi, cache)

        repeat(2) {
            try {
                repo.getRecipes()
                fail("Expected AppException")
            } catch (e: AppException) {
                assertEquals(AppErrorKind.MalformedResponse, e.error.kind)
            }
        }
    }

    @Test
    fun disconnectProducesOfflineNetworkError() = runBlocking {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
        val repo = DefaultIngredientRepository(client.kitchenApi, cache)
        try {
            repo.searchIngredients("toi")
            fail("Expected AppException")
        } catch (e: AppException) {
            assertEquals(AppErrorKind.Offline, e.error.kind)
        }
    }
}
