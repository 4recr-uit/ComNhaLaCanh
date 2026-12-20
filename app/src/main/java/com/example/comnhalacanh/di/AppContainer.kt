package com.example.comnhalacanh.di

import android.content.Context
import android.content.SharedPreferences
import com.example.comnhalacanh.BuildConfig
import com.example.comnhalacanh.data.GuestKitchen
import com.example.comnhalacanh.data.local.KitchenLocalCache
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
    private val apiClient = ApiClient(baseUrl)

    override val kitchenRepository: KitchenRepository = DefaultKitchenRepository(prefs)
    override val ingredientRepository: IngredientRepository = DefaultIngredientRepository(apiClient.kitchenApi, localCache)
    override val recipeRepository: RecipeRepository = DefaultRecipeRepository(apiClient.kitchenApi, localCache)
    override val recommendationRepository: RecommendationRepository = DefaultRecommendationRepository(apiClient.kitchenApi, localCache)
    override val chatRepository: ChatRepository = DefaultChatRepository(apiClient.chatApi)

    companion object {
        @Volatile
        private var instance: DefaultAppContainer? = null

        fun getInstance(context: Context): DefaultAppContainer =
            instance ?: synchronized(this) {
                instance ?: DefaultAppContainer(context = context.applicationContext).also { instance = it }
            }
    }
}
