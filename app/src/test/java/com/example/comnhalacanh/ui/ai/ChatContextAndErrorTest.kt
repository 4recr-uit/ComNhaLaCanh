package com.example.comnhalacanh.ui.ai

import com.example.comnhalacanh.data.GuestKitchen
import com.example.comnhalacanh.data.remote.ApiClient
import com.example.comnhalacanh.data.repository.ChatRepository
import com.example.comnhalacanh.data.repository.DefaultChatRepository
import com.example.comnhalacanh.data.repository.KitchenRepository
import com.example.comnhalacanh.domain.model.AppError
import com.example.comnhalacanh.domain.model.AppErrorKind
import com.example.comnhalacanh.domain.model.AppException
import com.example.comnhalacanh.domain.model.ChatCalculationSummary
import com.example.comnhalacanh.domain.model.ChatHistoryMessage
import com.example.comnhalacanh.domain.model.ChatReply
import com.example.comnhalacanh.domain.model.MatchGroup
import com.example.comnhalacanh.domain.model.RecipeSummary
import com.example.comnhalacanh.ui.fridge.PantryItem
import com.example.comnhalacanh.ui.profile.TastePreferences
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.net.InetAddress

/**
 * Unit and MockWebServer tests for chat recipe context tracking, history boundary,
 * late responses, and error handling using simulated/mock fixtures only (no live gateway).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ChatContextAndErrorTest {
    private val testDispatcher = StandardTestDispatcher()

    private class FakeKitchenRepository(initial: GuestKitchen = GuestKitchen()) : KitchenRepository {
        private val _kitchen = MutableStateFlow(initial)
        override val kitchen: StateFlow<GuestKitchen> = _kitchen.asStateFlow()
        override fun updateItems(items: List<PantryItem>) { _kitchen.update { it.copy(items = items) } }
        override fun migrateToCanonicalIds() {}
        override fun upsertItem(item: PantryItem) {}
        override fun removeItem(ingredientId: String) {}
        override fun updateServings(servings: Int) { _kitchen.update { it.copy(servings = servings) } }
        override fun updateMaxMinutes(maxMinutes: Int) { _kitchen.update { it.copy(maxMinutes = maxMinutes) } }
        override fun updateTastes(tastes: TastePreferences) { _kitchen.update { it.copy(tastes = tastes) } }
        override fun setRecipeSaved(recipeId: String, saved: Boolean) {}
        override fun toggleRecipeSaved(recipeId: String) {}
        override fun removeSavedRecipes(recipeIds: List<String>) {}
        override fun restoreSavedRecipes(recipeIds: List<String>) {}
    }

    private data class RecordedCall(
        val turnId: String,
        val message: String,
        val recipeId: String?,
        val servings: Int?,
        val pantry: List<PantryItem>,
        val history: List<ChatHistoryMessage>,
    )

    private fun calc(recipeId: String, servings: Int = 2) = ChatCalculationSummary(
        recipeId = recipeId,
        servings = servings,
        group = MatchGroup.NeedMore,
        reason = "Dữ liệu giả lập kiểm thử",
        missingItems = emptyList(),
        unknownItems = emptyList(),
        seasoningNotes = emptyList(),
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun emptyChatFollowUpAndSwitchRecipeUpdatesContextViaFakeRepository() = runTest(testDispatcher) {
        val kitchen = FakeKitchenRepository(GuestKitchen(items = emptyList(), servings = 2))
        val calls = mutableListOf<RecordedCall>()

        val repo = object : ChatRepository {
            override suspend fun sendMessage(
                turnId: String,
                message: String,
                recipeId: String?,
                servings: Int?,
                pantry: List<PantryItem>,
                taste: TastePreferences,
                history: List<ChatHistoryMessage>,
            ): ChatReply {
                calls += RecordedCall(turnId, message, recipeId, servings, pantry, history)
                return when (calls.size) {
                    1 -> ChatReply(
                        turnId = turnId,
                        reply = "[Dữ liệu giả lập] Hướng dẫn Súp gà kiểu Ý.",
                        recipes = listOf(RecipeSummary(id = "rec-093374d5e93a", title = "Súp gà kiểu Ý")),
                        calculation = calc("rec-093374d5e93a", servings = 4),
                    )
                    2 -> ChatReply(
                        turnId = turnId,
                        reply = "[Dữ liệu giả lập] Bước 2: Hầm gà nhỏ lửa 20 phút.",
                        recipes = emptyList(),
                        calculation = calc("rec-093374d5e93a", servings = 4),
                    )
                    3 -> ChatReply(
                        turnId = turnId,
                        reply = "[Dữ liệu giả lập] Đã chuyển sang Mực xào tỏi.",
                        recipes = listOf(RecipeSummary(id = "rec-d784a6fcca08", title = "Mực xào tỏi")),
                        calculation = calc("rec-d784a6fcca08", servings = 3),
                    )
                    else -> ChatReply(
                        turnId = turnId,
                        reply = "[Dữ liệu giả lập] Ướp mực khoảng 10 phút.",
                        recipes = listOf(RecipeSummary(id = "rec-d784a6fcca08", title = "Mực xào tỏi")),
                        calculation = calc("rec-d784a6fcca08", servings = 3),
                    )
                }
            }
        }

        val vm = ChatViewModel(repo, kitchen)

        // 1) Empty chat without recipeId or pantry
        vm.send("Hướng dẫn cách nấu súp gà kiểu Ý")
        advanceUntilIdle()
        assertNull(calls[0].recipeId)
        assertTrue(calls[0].pantry.isEmpty())
        assertTrue(calls[0].history.isEmpty())
        assertEquals("rec-093374d5e93a", vm.uiState.value.contextRecipeId)
        assertEquals("Súp gà kiểu Ý", vm.uiState.value.contextRecipeTitle)
        assertEquals(4, vm.uiState.value.contextServings)
        assertEquals(2, kitchen.kitchen.value.servings) // Global fridge settings untouched

        // 2) Follow-up sends confirmed ID and servings
        vm.send("Bước 2 làm gì?")
        advanceUntilIdle()
        assertEquals("rec-093374d5e93a", calls[1].recipeId)
        assertEquals(4, calls[1].servings)
        assertEquals(2, calls[1].history.size)
        assertEquals("rec-093374d5e93a", vm.uiState.value.contextRecipeId)
        assertEquals("Súp gà kiểu Ý", vm.uiState.value.contextRecipeTitle)

        // 3) Switching dish updates context ID, title, and servings
        vm.send("Đổi sang mực xào tỏi")
        advanceUntilIdle()
        assertEquals("rec-093374d5e93a", calls[2].recipeId)
        assertEquals("rec-d784a6fcca08", vm.uiState.value.contextRecipeId)
        assertEquals("Mực xào tỏi", vm.uiState.value.contextRecipeTitle)
        assertEquals(3, vm.uiState.value.contextServings)

        // 4) Next follow-up sends new ID and excludes old dish history
        vm.send("Cần ướp bao lâu?")
        advanceUntilIdle()
        assertEquals("rec-d784a6fcca08", calls[3].recipeId)
        assertEquals(3, calls[3].servings)
        assertTrue(calls[3].history.none { "súp gà" in it.content.lowercase() })
        assertEquals(2, kitchen.kitchen.value.servings)
    }

    @Test
    fun multipleSameNamedCardsWithoutCalculationClearsOldContextAndAllowsManualSelection() = runTest(testDispatcher) {
        val kitchen = FakeKitchenRepository(GuestKitchen(servings = 2))
        val calls = mutableListOf<RecordedCall>()
        val variantA = RecipeSummary(id = "rec-sup-1", title = "Súp gà kiểu Ý", summary = "Có kem béo")
        val variantB = RecipeSummary(id = "rec-sup-2", title = "Súp gà kiểu Ý", summary = "Thanh nhẹ kiểu rau củ")

        val repo = object : ChatRepository {
            override suspend fun sendMessage(
                turnId: String,
                message: String,
                recipeId: String?,
                servings: Int?,
                pantry: List<PantryItem>,
                taste: TastePreferences,
                history: List<ChatHistoryMessage>,
            ): ChatReply {
                calls += RecordedCall(turnId, message, recipeId, servings, pantry, history)
                return when (calls.size) {
                    1 -> ChatReply(
                        turnId = turnId,
                        reply = "[Giả lập] Món cũ",
                        recipes = listOf(RecipeSummary(id = "rec-old", title = "Món cũ")),
                        calculation = calc("rec-old", servings = 4),
                    )
                    2 -> ChatReply(
                        turnId = turnId,
                        reply = "[Giả lập] Có 2 biến thể cùng tên Súp gà kiểu Ý, bạn chọn món nào?",
                        recipes = listOf(variantA, variantB),
                        calculation = null,
                    )
                    else -> ChatReply(
                        turnId = turnId,
                        reply = "[Giả lập] Trả lời tiếp",
                        recipes = emptyList(),
                        calculation = null,
                    )
                }
            }
        }

        val vm = ChatViewModel(repo, kitchen)
        vm.send("Món cũ")
        advanceUntilIdle()
        assertEquals("rec-old", vm.uiState.value.contextRecipeId)

        // Multiple same-named cards with no calculation must NOT auto-select and must clear old context
        vm.send("Súp gà kiểu Ý")
        advanceUntilIdle()
        assertNull(vm.uiState.value.contextRecipeId)
        assertNull(vm.uiState.value.contextRecipeTitle)
        assertNull(vm.uiState.value.contextServings)

        // Sending without picking a card must NOT send rec-old or leak rec-old in history
        vm.send("Nấu mất bao lâu?")
        advanceUntilIdle()
        assertNull(calls[2].recipeId)
        assertTrue(calls[2].history.none { "Món cũ" in it.content })

        // Selecting variant B manually switches context cleanly without mutating global fridge servings
        vm.selectRecipeCard(variantB)
        assertEquals("rec-sup-2", vm.uiState.value.contextRecipeId)
        assertEquals("Súp gà kiểu Ý", vm.uiState.value.contextRecipeTitle)
        assertEquals(2, vm.uiState.value.contextServings)

        vm.send("Bước 1 làm gì?")
        advanceUntilIdle()
        assertEquals("rec-sup-2", calls[3].recipeId)
        assertTrue(calls[3].history.isEmpty())
    }

    @Test
    fun singleCardWithoutCalculationDoesNotAutoSelectContext() = runTest(testDispatcher) {
        val kitchen = FakeKitchenRepository()
        val repo = object : ChatRepository {
            override suspend fun sendMessage(
                turnId: String,
                message: String,
                recipeId: String?,
                servings: Int?,
                pantry: List<PantryItem>,
                taste: TastePreferences,
                history: List<ChatHistoryMessage>,
            ): ChatReply = ChatReply(
                turnId = turnId,
                reply = "[Giả lập] Gợi ý 1 món nhưng chưa xác nhận calculation.",
                recipes = listOf(RecipeSummary(id = "rec-093374d5e93a", title = "Súp gà kiểu Ý")),
                calculation = null,
            )
        }

        val vm = ChatViewModel(repo, kitchen)
        vm.send("Gợi ý món nóng")
        advanceUntilIdle()
        assertNull(vm.uiState.value.contextRecipeId)
        assertNull(vm.uiState.value.contextRecipeTitle)
        assertNull(vm.uiState.value.contextServings)
    }

    @Test
    fun clearRecipeContextKeepsVisibleTurnsAndStartsNewHistoryBoundary() = runTest(testDispatcher) {
        val kitchen = FakeKitchenRepository()
        val calls = mutableListOf<RecordedCall>()
        val repo = object : ChatRepository {
            override suspend fun sendMessage(
                turnId: String,
                message: String,
                recipeId: String?,
                servings: Int?,
                pantry: List<PantryItem>,
                taste: TastePreferences,
                history: List<ChatHistoryMessage>,
            ): ChatReply {
                calls += RecordedCall(turnId, message, recipeId, servings, pantry, history)
                return ChatReply(
                    turnId = turnId,
                    reply = "[Giả lập] Đã trả lời $message",
                    recipes = if (calls.size == 1) listOf(RecipeSummary("rec-093374d5e93a", "Súp gà kiểu Ý")) else emptyList(),
                    calculation = if (calls.size == 1) calc("rec-093374d5e93a", 2) else null,
                )
            }
        }

        val vm = ChatViewModel(repo, kitchen)
        vm.send("Hướng dẫn cách nấu súp gà kiểu Ý")
        advanceUntilIdle()
        assertEquals("rec-093374d5e93a", vm.uiState.value.contextRecipeId)

        vm.clearRecipeContext()
        assertEquals(1, vm.uiState.value.turns.size) // Visible history preserved
        assertNull(vm.uiState.value.contextRecipeId)
        assertNull(vm.uiState.value.contextRecipeTitle)
        assertNull(vm.uiState.value.contextServings)

        vm.send("Món này có cay không?")
        advanceUntilIdle()
        assertNull(calls[1].recipeId)
        assertTrue(calls[1].history.isEmpty()) // Previous recipe NOT sent in history
    }

    @Test
    fun clearContextDuringPendingRequestPreventsLateContextRestore() = runTest(testDispatcher) {
        val kitchen = FakeKitchenRepository()
        val gate = CompletableDeferred<Unit>()
        val repo = object : ChatRepository {
            override suspend fun sendMessage(
                turnId: String,
                message: String,
                recipeId: String?,
                servings: Int?,
                pantry: List<PantryItem>,
                taste: TastePreferences,
                history: List<ChatHistoryMessage>,
            ): ChatReply {
                gate.await()
                return ChatReply(
                    turnId = turnId,
                    reply = "[Giả lập] Súp gà kiểu Ý",
                    recipes = listOf(RecipeSummary("rec-093374d5e93a", "Súp gà kiểu Ý")),
                    calculation = calc("rec-093374d5e93a", 2),
                )
            }
        }

        val vm = ChatViewModel(repo, kitchen)
        vm.send("Hướng dẫn cách nấu súp gà kiểu Ý")
        testScheduler.runCurrent()
        vm.clearRecipeContext()
        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals(ChatTurnStatus.Complete, vm.uiState.value.turns.single().status)
        assertNull(vm.uiState.value.contextRecipeId)
        assertNull(vm.uiState.value.contextRecipeTitle)
    }

    @Test
    fun lateResponseAfterResetAndMismatchedTurnIdAreIgnored() = runTest(testDispatcher) {
        val kitchen = FakeKitchenRepository()
        val gate = CompletableDeferred<Unit>()
        var returnWrongTurnId = false
        val repo = object : ChatRepository {
            override suspend fun sendMessage(
                turnId: String,
                message: String,
                recipeId: String?,
                servings: Int?,
                pantry: List<PantryItem>,
                taste: TastePreferences,
                history: List<ChatHistoryMessage>,
            ): ChatReply {
                gate.await()
                return ChatReply(
                    turnId = if (returnWrongTurnId) "wrong-turn-id" else turnId,
                    reply = "[Giả lập] Phản hồi muộn",
                    recipes = listOf(RecipeSummary("rec-093374d5e93a", "Súp gà kiểu Ý")),
                    calculation = calc("rec-093374d5e93a", 2),
                )
            }
        }

        val vm = ChatViewModel(repo, kitchen)
        vm.send("Câu hỏi cũ")
        testScheduler.runCurrent()
        vm.reset()
        gate.complete(Unit)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.turns.isEmpty())
        assertNull(vm.uiState.value.contextRecipeId)

        returnWrongTurnId = true
        vm.send("Câu hỏi mới")
        advanceUntilIdle()
        assertEquals(ChatTurnStatus.Pending, vm.uiState.value.turns.single().status)
        assertNull(vm.uiState.value.contextRecipeId)
    }

    @Test
    fun retryAfter503Timeout429AndOfflinePreservesPromptWithoutDuplicateHistory() = runTest(testDispatcher) {
        val kitchen = FakeKitchenRepository()
        val outcomes = ArrayDeque<Result<ChatReply>>()
        val sentHistories = mutableListOf<List<ChatHistoryMessage>>()

        val repo = object : ChatRepository {
            override suspend fun sendMessage(
                turnId: String,
                message: String,
                recipeId: String?,
                servings: Int?,
                pantry: List<PantryItem>,
                taste: TastePreferences,
                history: List<ChatHistoryMessage>,
            ): ChatReply {
                sentHistories += history
                return outcomes.removeFirst().getOrThrow().copy(turnId = turnId)
            }
        }

        outcomes.addLast(Result.failure(AppException(AppError(AppErrorKind.AiServiceUnavailable, 503, "SERVICE_UNAVAILABLE", "503"))))
        outcomes.addLast(Result.failure(AppException(AppError(AppErrorKind.Timeout, code = "TIMEOUT", userMessage = "timeout"))))
        outcomes.addLast(Result.failure(AppException(AppError(AppErrorKind.RateLimited, 429, "RATE_LIMITED", "429", retryAfterSeconds = 12))))
        outcomes.addLast(Result.failure(AppException(AppError(AppErrorKind.Offline, code = "OFFLINE", userMessage = "offline", isOffline = true))))
        outcomes.addLast(
            Result.success(
                ChatReply(
                    turnId = "",
                    reply = "[Giả lập] Thành công",
                    recipes = listOf(RecipeSummary("rec-093374d5e93a", "Súp gà kiểu Ý")),
                    calculation = calc("rec-093374d5e93a", 2),
                ),
            ),
        )

        val vm = ChatViewModel(repo, kitchen)
        val prompt = "Hướng dẫn cách nấu súp gà kiểu Ý"
        vm.send(prompt)
        advanceUntilIdle()
        assertEquals(AppErrorKind.AiServiceUnavailable, vm.uiState.value.turns.single().error?.kind)
        assertEquals(prompt, vm.uiState.value.turns.single().prompt)

        vm.retry(vm.uiState.value.turns.single().id)
        advanceUntilIdle()
        assertEquals(AppErrorKind.Timeout, vm.uiState.value.turns.single().error?.kind)
        assertEquals(1, vm.uiState.value.turns.size)

        vm.retry(vm.uiState.value.turns.single().id)
        advanceUntilIdle()
        assertEquals(AppErrorKind.RateLimited, vm.uiState.value.turns.single().error?.kind)
        assertEquals(12L, vm.uiState.value.turns.single().error?.retryAfterSeconds)
        assertEquals(1, vm.uiState.value.turns.size)

        vm.retry(vm.uiState.value.turns.single().id)
        advanceUntilIdle()
        assertEquals(AppErrorKind.Offline, vm.uiState.value.turns.single().error?.kind)
        assertEquals(1, vm.uiState.value.turns.size)

        vm.retry(vm.uiState.value.turns.single().id)
        advanceUntilIdle()
        val done = vm.uiState.value.turns.single()
        assertEquals(ChatTurnStatus.Complete, done.status)
        assertEquals(prompt, done.prompt)
        assertEquals("rec-093374d5e93a", vm.uiState.value.contextRecipeId)
        assertTrue(sentHistories.all { it.isEmpty() })
    }

    @Test
    fun mockWebServerEndToEndChatFlowAndErrorSanitization() = runBlocking {
        val server = MockWebServer()
        server.start(InetAddress.getByName("127.0.0.1"), 0)
        try {
            val client = ApiClient("http://127.0.0.1:${server.port}/")
            val chatRepo = DefaultChatRepository(
                chatApi = client.chatApi,
                accessToken = { "test-mock-token" },
            )
            val kitchen = FakeKitchenRepository(GuestKitchen(items = emptyList(), servings = 2))
            val vm = ChatViewModel(chatRepo, kitchen)

            fun awaitIdle() {
                val deadline = System.currentTimeMillis() + 5_000L
                while (System.currentTimeMillis() < deadline) {
                    testSchedulerStep()
                    if (vm.uiState.value.pending == null) return
                    Thread.sleep(10)
                }
                fail("Timed out waiting for MockWebServer response")
            }

            // 1) Empty chat -> returns rec-093374d5e93a with servings = 4
            server.enqueue(
                MockResponse().setResponseCode(200).setHeader("Content-Type", "application/json").setBody(
                    """{"reply":"[Mock] Súp gà kiểu Ý","recipes":[{"id":"rec-093374d5e93a","title":"Súp gà kiểu Ý"}],"calculation":{"recipeId":"rec-093374d5e93a","servings":4}}""",
                ),
            )
            vm.send("Hướng dẫn cách nấu súp gà kiểu Ý")
            awaitIdle()

            val req1 = server.takeRequest(5, java.util.concurrent.TimeUnit.SECONDS)
                ?: fail("Expected first chat HTTP request to reach MockWebServer; last error=${vm.uiState.value.turns.lastOrNull()?.error}").let { throw AssertionError() }
            val req1Json = Json.parseToJsonElement(req1.body.readUtf8()).jsonObject
            assertEquals("Bearer test-mock-token", req1.getHeader("Authorization"))
            assertNull(req1Json["recipeId"])
            assertNull(req1Json["pantry"])
            assertEquals("rec-093374d5e93a", vm.uiState.value.contextRecipeId)
            assertEquals(4, vm.uiState.value.contextServings)

            // 2) Follow-up with calculation omitting servings -> keeps servings = 4
            server.enqueue(
                MockResponse().setResponseCode(200).setHeader("Content-Type", "application/json").setBody(
                    """{"reply":"[Mock] Bước 2: Đun sôi nhẹ.","recipes":[],"calculation":{"recipeId":"rec-093374d5e93a"}}""",
                ),
            )
            vm.send("Bước 2 làm gì?")
            awaitIdle()

            val req2 = server.takeRequest(5, java.util.concurrent.TimeUnit.SECONDS)
                ?: fail("Expected second chat HTTP request to reach MockWebServer; last error=${vm.uiState.value.turns.lastOrNull()?.error}").let { throw AssertionError() }
            val req2Json = Json.parseToJsonElement(req2.body.readUtf8()).jsonObject
            assertEquals("rec-093374d5e93a", req2Json["recipeId"]?.jsonPrimitive?.content)
            assertEquals("4", req2Json["servings"]?.jsonPrimitive?.content)
            assertEquals(2, req2Json["history"]?.jsonArray?.size)
            assertEquals(4, vm.uiState.value.contextServings)

            // 3) Switch recipe to rec-d784a6fcca08
            server.enqueue(
                MockResponse().setResponseCode(200).setHeader("Content-Type", "application/json").setBody(
                    """{"reply":"[Mock] Mực xào tỏi.","recipes":[{"id":"rec-d784a6fcca08","title":"Mực xào tỏi"}],"calculation":{"recipeId":"rec-d784a6fcca08","servings":2}}""",
                ),
            )
            vm.send("Đổi sang mực xào tỏi")
            awaitIdle()
            assertEquals("rec-d784a6fcca08", vm.uiState.value.contextRecipeId)
            assertEquals("Mực xào tỏi", vm.uiState.value.contextRecipeTitle)
            assertEquals(2, vm.uiState.value.contextServings)

            // 4) 429 omitting retryable still marks error retryable with Retry-After
            server.enqueue(
                MockResponse()
                    .setResponseCode(429)
                    .setHeader("Retry-After", "8")
                    .setBody("""{"error":{"code":"RATE_LIMITED","message":"Cloudflare error code: 1015 Ray ID: abc"}}"""),
            )
            vm.send("Hỏi thêm mẹo")
            awaitIdle()
            val err429 = vm.uiState.value.turns.last().error!!
            assertEquals(AppErrorKind.RateLimited, err429.kind)
            assertTrue(err429.retryable)
            assertEquals(8L, err429.retryAfterSeconds)
            assertFalse(err429.userMessage.contains("Cloudflare", ignoreCase = true))
            assertFalse(err429.userMessage.contains("1015"))

            // 5) Retry gets 503 Cloudflare HTML -> sanitized AiServiceUnavailable
            server.enqueue(
                MockResponse()
                    .setResponseCode(503)
                    .setBody("<html><body>Cloudflare Ray ID: 999 Service Unavailable</body></html>"),
            )
            vm.retry(vm.uiState.value.turns.last().id)
            awaitIdle()
            val err503 = vm.uiState.value.turns.last().error!!
            assertEquals(AppErrorKind.AiServiceUnavailable, err503.kind)
            assertTrue(err503.retryable)
            assertFalse(err503.userMessage.contains("Cloudflare", ignoreCase = true))
            assertFalse(err503.userMessage.contains("<html", ignoreCase = true))
        } finally {
            server.shutdown()
        }
    }

    private fun testSchedulerStep() {
        testDispatcher.scheduler.runCurrent()
    }
}
