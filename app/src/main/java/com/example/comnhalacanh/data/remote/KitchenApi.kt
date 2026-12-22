package com.example.comnhalacanh.data.remote

import com.example.comnhalacanh.data.remote.dto.ChatRequestDto
import com.example.comnhalacanh.data.remote.dto.ChatResponseDto
import com.example.comnhalacanh.data.remote.dto.HealthResponseDto
import com.example.comnhalacanh.data.remote.dto.IngredientListResponseDto
import com.example.comnhalacanh.data.remote.dto.RecipeDetailDto
import com.example.comnhalacanh.data.remote.dto.RecipePageDto
import com.example.comnhalacanh.data.remote.dto.RecommendationRequestDto
import com.example.comnhalacanh.data.remote.dto.RecommendationResponseDto
import okhttp3.ResponseBody
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming

interface KitchenApi {
    @GET("healthz")
    suspend fun getHealth(): HealthResponseDto

    @GET("readyz")
    suspend fun getReady(): HealthResponseDto

    @GET("v1/ingredients")
    suspend fun searchIngredients(
        @Query("q") query: String? = null,
        @Query("limit") limit: Int? = null,
    ): IngredientListResponseDto

    @GET("v1/recipes")
    suspend fun listRecipes(
        @Query("q") query: String? = null,
        @Query("scope") scope: String? = null,
        @Query("category") category: String? = null,
        @Query("maxMinutes") maxMinutes: Int? = null,
        @Query("ids") ids: String? = null,
        @Query("sort") sort: String? = null,
        @Query("cursor") cursor: String? = null,
        @Query("pageSize") pageSize: Int? = null,
    ): RecipePageDto

    @GET("v1/recipes/{id}")
    suspend fun getRecipeDetail(
        @Path("id") id: String,
        @Query("servings") servings: Int? = null,
    ): RecipeDetailDto

    @POST("v1/recommendations")
    suspend fun getRecommendations(
        @Body request: RecommendationRequestDto,
    ): RecommendationResponseDto
}

interface ChatApi {
    @POST("v1/chat")
    suspend fun sendChat(
        @Body request: ChatRequestDto,
        @Header("Authorization") authorization: String,
    ): ChatResponseDto

    /** Same request as [sendChat], asking for `text/event-stream`. Never auto-retried (chatOkHttpClient). */
    @Streaming
    @Headers("Accept: text/event-stream")
    @POST("v1/chat")
    fun streamChat(
        @Body request: ChatRequestDto,
        @Header("Authorization") authorization: String,
    ): Call<ResponseBody>
}
