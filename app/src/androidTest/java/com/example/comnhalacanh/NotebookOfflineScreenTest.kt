package com.example.comnhalacanh

import android.graphics.BitmapFactory
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.platform.app.InstrumentationRegistry
import com.example.comnhalacanh.data.local.KitchenLocalCache
import com.example.comnhalacanh.data.offline.*
import com.example.comnhalacanh.data.remote.ApiClient
import com.example.comnhalacanh.data.remote.KitchenJson
import com.example.comnhalacanh.data.remote.dto.*
import com.example.comnhalacanh.data.repository.*
import com.example.comnhalacanh.di.AppContainer
import com.example.comnhalacanh.domain.model.*
import com.example.comnhalacanh.ui.home.MainScreen
import com.example.comnhalacanh.ui.recipe.RecipeDetailScreen
import com.example.comnhalacanh.ui.recipe.RecipeDetailUiState
import com.example.comnhalacanh.ui.recipe.RecipeDetailViewModel
import com.example.comnhalacanh.ui.theme.ComNhaLaCanhTheme
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.io.IOException
import java.net.URI
import java.util.UUID

class NotebookOfflineScreenTest {
    @get:Rule val compose = createComposeRule()
    private val image by lazy { InstrumentationRegistry.getInstrumentation().targetContext.resources.openRawResource(R.drawable.logo).use { it.readBytes() } }

    private fun fixture(server: MockWebServer) = RecipeDetailDto(
        id = "thit-kho-trung", title = "Thịt kho trứng", defaultServings = 2, selectedServings = 2,
        imageUrl = "http://127.0.0.1:${server.port}/cover.png",
        ingredients = listOf(RecipeIngredientDto(id = "pork", ingredientId = "thit-ba-chi", displayName = "Thịt ba chỉ", quantity = 250.0, unit = "g", displayUnit = "g", formatted = "250 g", role = "main")),
        steps = listOf(CookingStepDto("step-1", 1, "Kho nhỏ lửa đến khi thịt mềm.", "http://127.0.0.1:${server.port}/step.png")),
        tips = listOf("Để thịt nghỉ trước khi dùng."),
        nutrition = NutritionEstimateDto("complete", 2, MacroMetricsDto(100.0, 10.0, 2.0, 5.0), MacroMetricsDto(200.0, 20.0, 4.0, 10.0)),
        offlineScaling = OfflineScalingBasisDto(1, 2, mapOf("pork" to 250.0), MacroMetricsDto(100.0, 10.0, 2.0, 5.0)),
    )

    @Test fun savingFromHomeDownloadsAllContentThenSearchAndServingsWorkWithServerStopped() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val server = MockWebServer().apply { start(java.net.InetAddress.getByName("127.0.0.1"), 0) }
        val root = File(context.noBackupFilesDir, "offline-ui-${UUID.randomUUID()}").apply { mkdirs() }
        val prefs = context.getSharedPreferences(root.name, 0)
        var stopped = false
        try {
            val detail = fixture(server)
            server.dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse = when {
                    request.path?.startsWith("/v1/recipes/thit-kho-trung") == true -> MockResponse().setBody(KitchenJson.encodeToString(detail))
                    request.path?.startsWith("/v1/recipes?") == true -> MockResponse().setBody(KitchenJson.encodeToString(RecipePageDto(listOf(RecipeSummaryDto(id = detail.id, title = detail.title)), total = 1)))
                    request.path == "/cover.png" || request.path == "/step.png" -> MockResponse().setHeader("Content-Type", "image/png").setBody(okio.Buffer().write(image))
                    else -> MockResponse().setResponseCode(404)
                }
            }
            val client = ApiClient("http://127.0.0.1:${server.port}/")
            val cache = KitchenLocalCache(File(root, "cache"))
            val store = OfflineRecipeStore(File(root, "saved"))
            val kitchen = DefaultKitchenRepository(prefs)
            val recipes = DefaultRecipeRepository(client.kitchenApi, cache, store)
            val offline = NotebookOfflineManager(kitchen, store, OfflineRecipeDownloader(client.kitchenApi, cache, store, HttpOfflineImageSource(client.baseOkHttpClient, true)), { true })
            val container = object : AppContainer by FakeTestContainer() {
                override val kitchenRepository = kitchen
                override val recipeRepository = recipes
                override val notebookOffline = offline
            }
            compose.setContent {
                LaunchedEffect(offline) { offline.run() }
                ComNhaLaCanhTheme { MainScreen(container = container) }
            }
            compose.awaitAssertion { compose.onNodeWithTag("main_list").performScrollToNode(hasTestTag("save_thit-kho-trung")) }
            compose.onNodeWithTag("save_thit-kho-trung").performClick()
            compose.onNodeWithTag("tab_Notebook").performClick()
            compose.waitUntil(10_000) { offline.status.value[detail.id]?.phase == OfflineRecipePhase.Ready }
            compose.onNodeWithTag("notebook_offline_count").assertTextEquals("Đã tải đầy đủ 1/1 món")
            val stored = OfflineRecipeStore(File(root, "saved")).read(detail.id)!!
            assertNotNull(BitmapFactory.decodeFile(File(URI(stored.imageUrl!!)).path))
            assertNotNull(BitmapFactory.decodeFile(File(URI(stored.steps.single().imageUrl!!)).path))
            assertEquals(listOf(detail.id), DefaultKitchenRepository(prefs).kitchen.value.savedIds)
            server.shutdown(); stopped = true
            compose.onNodeWithTag("main_list").performScrollToNode(hasTestTag("notebook_search"))
            compose.onNodeWithTag("notebook_search").performTextInput("THIT   BA CHI")
            compose.onNodeWithTag("notebook_search").performImeAction()
            compose.awaitAssertion { compose.onNodeWithTag("notebook_results").assertTextEquals("Kết quả: 1 / 1 món đã lưu") }
            compose.awaitAssertion { compose.onNodeWithTag("open_thit-kho-trung").assertExists() }
            compose.onNodeWithTag("main_list").performScrollToNode(hasTestTag("open_thit-kho-trung"))
            compose.onNodeWithTag("open_thit-kho-trung").performClick()
            compose.awaitAssertion { compose.onNodeWithTag("detail_name").assertTextEquals("Thịt kho trứng") }
            compose.onNodeWithTag("detail_list").performScrollToNode(hasTestTag("detail_servings_increase"))
            compose.onNodeWithTag("detail_servings_increase").performClick()
            compose.awaitAssertion { compose.onNodeWithTag("detail_displayed_servings").assertTextEquals("Định lượng đang hiển thị cho 3 khẩu phần") }
            compose.onNodeWithTag("detail_list").performScrollToNode(hasText("375 g"))
            compose.onNodeWithText("375 g").assertIsDisplayed()
            compose.onNodeWithTag("detail_list").performScrollToNode(hasTestTag("step_image_step-1"))
            compose.onNodeWithTag("step_image_step-1").assertIsDisplayed()
            assertTrue(store.isReady(detail.id))
        } finally {
            if (!stopped) server.shutdown()
            prefs.edit().clear().commit()
            check(root.canonicalFile.parentFile == context.noBackupFilesDir.canonicalFile)
            root.deleteRecursively()
        }
    }

    @Test fun mismatchedPendingServingSelectionLabelsTheDisplayedDataAccurately() {
        val detail = RecipeDetail("local", "Món offline", defaultServings = 2, selectedServings = 2,
            ingredients = listOf(ScaledIngredient("i", "i", "Nguyên liệu", 250.0, "g", "g", formatted = "250 g")),
            nutrition = NutritionEstimate(NutritionStatus.Complete, 2))
        compose.setContent { ComNhaLaCanhTheme {
            RecipeDetailScreen(RecipeDetailUiState("local", 4, detail = detail, isLoading = false, isRefreshingServings = true), false, false, {}, {}, {}, {})
        } }
        compose.onNodeWithTag("detail_list").performScrollToNode(hasTestTag("detail_displayed_servings"))
        compose.onNodeWithTag("detail_displayed_servings").assertTextEquals("Định lượng đang hiển thị cho 2 khẩu phần")
        compose.onNodeWithTag("detail_servings_value").assertTextEquals("4")
    }

    @Test fun imageMarkedAsPngButNotDecodableIsRejectedOnAndroid() = runBlocking {
        val server = MockWebServer().apply { start(java.net.InetAddress.getByName("127.0.0.1"), 0) }
        try {
            server.enqueue(MockResponse().setHeader("Content-Type", "image/png").setBody("not an image"))
            try { HttpOfflineImageSource(OkHttpClient(), true).fetch("http://127.0.0.1:${server.port}/broken.png"); fail("corrupt image accepted") }
            catch (_: IOException) { }
        } finally { server.shutdown() }
    }
}
