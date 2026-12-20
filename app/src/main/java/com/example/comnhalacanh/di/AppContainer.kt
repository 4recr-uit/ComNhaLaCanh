package com.example.comnhalacanh.di

import android.content.Context
import android.content.SharedPreferences
import com.example.comnhalacanh.BuildConfig
import com.example.comnhalacanh.data.GuestKitchen
import com.example.comnhalacanh.data.UserStorageScope
import com.example.comnhalacanh.data.auth.AuthRepository
import com.example.comnhalacanh.data.auth.KeystoreTokenStore
import com.example.comnhalacanh.data.auth.RemoteAuthRepository
import com.example.comnhalacanh.data.auth.SessionManager
import com.example.comnhalacanh.data.auth.TokenStore
import com.example.comnhalacanh.data.auth.TokenStoreRead
import com.example.comnhalacanh.data.local.KitchenLocalCache
import com.example.comnhalacanh.data.network.ApiClient as AuthNetworkClient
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
    val authRepository: AuthRepository? get() = null
    val sessionManager: SessionManager? get() = null
    val scopeKey: String get() = UserStorageScope.Guest.identityKey

    /** Returns a kitchen container isolated to guest mode (null) or the given server user ID. */
    fun forUserScope(userId: String?): AppContainer = this
}

private class InMemoryTokenStore : TokenStore {
    override fun load(): TokenStoreRead = TokenStoreRead.Empty
    override fun save(session: com.example.comnhalacanh.data.auth.StoredSession): Boolean = true
    override fun clear(): Boolean = true
}

class DefaultAppContainer(
    context: Context? = null,
    preferences: SharedPreferences? = null,
    baseUrl: String = BuildConfig.API_BASE_URL,
    private val userScope: UserStorageScope = UserStorageScope.Guest,
    sharedAuthRepository: AuthRepository? = null,
    sharedSessionManager: SessionManager? = null,
    sharedApiClient: ApiClient? = null,
) : AppContainer {
    private val appContext = context?.applicationContext
    private val baseFilesDir: File? = appContext?.filesDir
    private val resolvedPrefs: SharedPreferences? = preferences ?: appContext?.getSharedPreferences(
        userScope.preferencesName,
        Context.MODE_PRIVATE,
    )
    private val cacheDir: File? = baseFilesDir?.let { userScope.cacheDir(it) }
    private val localCache = KitchenLocalCache(cacheDir)
    private val apiClient = sharedApiClient ?: ApiClient(baseUrl)

    override val scopeKey: String = userScope.identityKey
    override val kitchenRepository: KitchenRepository = DefaultKitchenRepository(resolvedPrefs)
    override val ingredientRepository: IngredientRepository = DefaultIngredientRepository(apiClient.kitchenApi, localCache)
    override val recipeRepository: RecipeRepository = DefaultRecipeRepository(apiClient.kitchenApi, localCache)
    override val recommendationRepository: RecommendationRepository = DefaultRecommendationRepository(apiClient.kitchenApi, localCache)
    override val chatRepository: ChatRepository = DefaultChatRepository(apiClient.chatApi)

    override val authRepository: AuthRepository = sharedAuthRepository
        ?: RemoteAuthRepository(AuthNetworkClient.auth(baseUrl = baseUrl, allowLocalHttp = BuildConfig.DEBUG))

    override val sessionManager: SessionManager = sharedSessionManager ?: SessionManager(
        authRepository = authRepository,
        tokenStore = appContext?.let { KeystoreTokenStore(it) } ?: InMemoryTokenStore(),
    )

    private val scopedContainers = mutableMapOf<String, DefaultAppContainer>()

    override fun forUserScope(userId: String?): AppContainer {
        val targetScope = UserStorageScope.forUserId(userId)
        if (targetScope.identityKey == userScope.identityKey) return this
        return synchronized(scopedContainers) {
            scopedContainers.getOrPut(targetScope.identityKey) {
                DefaultAppContainer(
                    context = appContext,
                    preferences = if (targetScope is UserStorageScope.Guest && resolvedPrefs != null && userScope is UserStorageScope.Guest) {
                        resolvedPrefs
                    } else {
                        appContext?.getSharedPreferences(targetScope.preferencesName, Context.MODE_PRIVATE)
                    },
                    userScope = targetScope,
                    sharedAuthRepository = authRepository,
                    sharedSessionManager = sessionManager,
                    sharedApiClient = apiClient,
                )
            }
        }
    }

    companion object {
        @Volatile
        private var instance: DefaultAppContainer? = null

        fun getInstance(context: Context): DefaultAppContainer =
            instance ?: synchronized(this) {
                instance ?: DefaultAppContainer(
                    context = context.applicationContext,
                    preferences = context.applicationContext.getSharedPreferences(GuestKitchen.STORE, Context.MODE_PRIVATE),
                ).also { instance = it }
            }
    }
}
