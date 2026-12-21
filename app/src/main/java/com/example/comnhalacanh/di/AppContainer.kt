package com.example.comnhalacanh.di

import android.content.Context
import android.content.SharedPreferences
import com.example.comnhalacanh.BuildConfig
import com.example.comnhalacanh.data.GuestKitchen
import com.example.comnhalacanh.ComNhaLaCanhApplication
import com.example.comnhalacanh.data.notebook.ApiNotebookRemote
import com.example.comnhalacanh.data.notebook.NotebookLocalStore
import com.example.comnhalacanh.data.notebook.NotebookSync
import com.example.comnhalacanh.data.notebook.PreferencesNotebookPersistence
import com.example.comnhalacanh.data.local.KitchenLocalCache
import com.example.comnhalacanh.data.offline.*
import com.example.comnhalacanh.data.remote.ApiClient
import com.example.comnhalacanh.data.repository.ChatRepository
import com.example.comnhalacanh.data.repository.DefaultChatRepository
import com.example.comnhalacanh.data.repository.DefaultIngredientRepository
import com.example.comnhalacanh.data.repository.DefaultKitchenRepository
import com.example.comnhalacanh.data.repository.DefaultRecipeRepository
import com.example.comnhalacanh.data.repository.DefaultRecommendationRepository
import com.example.comnhalacanh.data.repository.IngredientRepository
import com.example.comnhalacanh.data.repository.KitchenRepository
import com.example.comnhalacanh.data.repository.RecipeRepository
import com.example.comnhalacanh.data.repository.RecommendationRepository
import java.io.File

interface AppContainer {
    val notebookOffline: NotebookOfflineManager? get() = null
    val notebookSync: NotebookSync? get() = null
    val kitchenRepository: KitchenRepository
    val ingredientRepository: IngredientRepository
    val recipeRepository: RecipeRepository
    val recommendationRepository: RecommendationRepository
    val chatRepository: ChatRepository
}

class DefaultAppContainer(
    context: Context? = null,
    preferences: SharedPreferences? = null,
    baseUrl: String = BuildConfig.API_BASE_URL,
    accountId: String? = null,
) : AppContainer {
    init { require(accountId == null || Regex("[0-9a-fA-F-]{36}").matches(accountId)) }
    private val appContext = context?.applicationContext
    private val prefs = preferences ?: appContext?.getSharedPreferences(
        if (accountId == null) GuestKitchen.STORE else "kitchen_user_$accountId", Context.MODE_PRIVATE)
    private val cacheDir = appContext?.let {
        if (accountId == null) File(it.filesDir, "kitchen_cache") else File(it.noBackupFilesDir, "account_cache/$accountId")
    }
    private val localCache = KitchenLocalCache(cacheDir)
    private val offlineStore = cacheDir?.let { OfflineRecipeStore(File(it, "notebook_offline")) }
    private val apiClient = ApiClient(baseUrl)
    private val notebookLocal = if (accountId != null && prefs != null) {
        NotebookLocalStore(PreferencesNotebookPersistence(prefs), GuestKitchen.load(prefs).savedIds)
    } else null

    override val notebookSync: NotebookSync? = if (accountId != null && notebookLocal != null) {
        val manager = (appContext as? ComNhaLaCanhApplication)?.authSessionManager
        if (manager == null) null else NotebookSync(
            notebookLocal,
            ApiNotebookRemote(apiClient.notebookApi, { manager.accessTokenFor(accountId) }),
            activeAccount = { manager.state.value.user?.id == accountId },
            onUnauthorized = { manager.refreshProfile() },
        )
    } else null

    override val kitchenRepository: KitchenRepository = DefaultKitchenRepository(prefs, notebookLocal)
    override val ingredientRepository: IngredientRepository = DefaultIngredientRepository(apiClient.kitchenApi, localCache)
    override val recipeRepository: RecipeRepository = DefaultRecipeRepository(apiClient.kitchenApi, localCache, offlineStore)
    override val recommendationRepository: RecommendationRepository = DefaultRecommendationRepository(apiClient.kitchenApi, localCache)
    override val chatRepository: ChatRepository = DefaultChatRepository(
        apiClient.chatApi,
        accessToken = {
            val manager = (appContext as? ComNhaLaCanhApplication)?.authSessionManager
            if (accountId == null || manager == null) null else manager.requireAccessTokenFor(accountId)
        },
        activeAccount = {
            accountId != null && (appContext as? ComNhaLaCanhApplication)?.authSessionManager?.state?.value?.user?.id == accountId
        },
        onUnauthorized = { token ->
            if (accountId != null) (appContext as? ComNhaLaCanhApplication)?.authSessionManager?.rejectAccessTokenFor(accountId, token) ?: false
            else false
        },
    )

    override val notebookOffline: NotebookOfflineManager? = offlineStore?.let { store ->
        val manager = (appContext as? ComNhaLaCanhApplication)?.authSessionManager
        NotebookOfflineManager(kitchenRepository, store,
            OfflineRecipeDownloader(apiClient.kitchenApi, localCache, store, HttpOfflineImageSource(apiClient.baseOkHttpClient, BuildConfig.DEBUG)),
            activeAccount = { manager == null || manager.state.value.user?.id == accountId })
    }

    companion object {
        @Volatile
        private var instance: DefaultAppContainer? = null

        fun getInstance(context: Context): DefaultAppContainer =
            instance ?: synchronized(this) {
                instance ?: DefaultAppContainer(context = context.applicationContext).also { instance = it }
            }
    }
}
