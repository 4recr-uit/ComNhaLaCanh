package com.example.comnhalacanh.data.remote

import com.example.comnhalacanh.BuildConfig
import com.example.comnhalacanh.data.network.ApiOrigin
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Response
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalSerializationApi::class)
val KitchenJson: Json = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    encodeDefaults = false
    explicitNulls = false
    isLenient = false
}

class ApiClient(
    baseUrl: String = BuildConfig.API_BASE_URL,
) {
    private val normalizedBaseUrl = ApiOrigin.parse(baseUrl, allowLocalHttp = BuildConfig.DEBUG)

    val baseOkHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .apply {
            if (BuildConfig.DEBUG) {
                addInterceptor(SanitizedDebugInterceptor())
            }
        }
        .build()

    /**
     * Separate client sharing connection pool/dispatcher with longer read timeout
     * and retryOnConnectionFailure = false so POST /v1/chat never duplicates questions.
     */
    val chatOkHttpClient: OkHttpClient = baseOkHttpClient.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .cache(null)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(65, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .callTimeout(75, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .build()

    private val mediaType = "application/json; charset=utf-8".toMediaType()
    private val converterFactory = KitchenJson.asConverterFactory(mediaType)

    val kitchenApi: KitchenApi = Retrofit.Builder()
        .baseUrl(normalizedBaseUrl)
        .client(baseOkHttpClient)
        .addConverterFactory(converterFactory)
        .build()
        .create(KitchenApi::class.java)

    val chatApi: ChatApi = Retrofit.Builder()
        .baseUrl(normalizedBaseUrl)
        .client(chatOkHttpClient)
        .addConverterFactory(converterFactory)
        .build()
        .create(ChatApi::class.java)

    val notebookApi: com.example.comnhalacanh.data.notebook.NotebookApi = Retrofit.Builder()
        .baseUrl(normalizedBaseUrl)
        .client(baseOkHttpClient.newBuilder().followRedirects(false).followSslRedirects(false)
            .retryOnConnectionFailure(false).cache(null).callTimeout(30, TimeUnit.SECONDS).build())
        .addConverterFactory(converterFactory)
        .build()
        .create(com.example.comnhalacanh.data.notebook.NotebookApi::class.java)
}

/**
 * Logs only method, path (without query parameters), HTTP status, duration, and X-Request-Id.
 * Never logs request/response bodies, chat messages, pantry items, or taste preferences.
 */
private class SanitizedDebugInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val startNs = System.nanoTime()
        val response = chain.proceed(request)
        val durationMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs)
        val requestId = response.header("X-Request-Id") ?: "-"
        runCatching {
            android.util.Log.d(
                "KitchenHttp",
                "${request.method} ${request.url.encodedPath} -> ${response.code} (${durationMs}ms, reqId=$requestId)",
            )
        }
        return response
    }
}
