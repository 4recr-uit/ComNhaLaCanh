package com.example.comnhalacanh.data.network

import com.example.comnhalacanh.BuildConfig
import com.example.comnhalacanh.data.auth.AuthApi
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.RequestBody
import okio.BufferedSink
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

object ApiClient {
    val moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

    /** No logging, transparent POST retries, redirects or automatic refresh on auth calls. */
    fun auth(
        baseUrl: String = BuildConfig.API_BASE_URL,
        allowLocalHttp: Boolean = BuildConfig.DEBUG,
        client: OkHttpClient = OkHttpClient.Builder().connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS).callTimeout(20, TimeUnit.SECONDS).build(),
    ): AuthApi {
        require(baseUrl.isNotBlank()) { "API base URL has not been configured" }
        val url = baseUrl.toHttpUrl()
        val local = url.host in setOf("10.0.2.2", "localhost", "127.0.0.1", "::1")
        require(url.isHttps || (allowLocalHttp && local)) { "HTTPS is required outside local development" }
        require(url.username.isEmpty() && url.password.isEmpty() && url.query == null && url.fragment == null && url.encodedPath == "/") {
            "API base URL must be an origin without credentials, query or fragment"
        }
        val authClient = client.newBuilder().retryOnConnectionFailure(false)
            .followRedirects(false).followSslRedirects(false).cache(null)
            .addInterceptor { chain ->
                val request = chain.request()
                val body = request.body
                // Also stops status-based replay (e.g. 503 Retry-After: 0), not just I/O retries.
                val once = body?.let { original -> object : RequestBody() {
                    override fun contentType() = original.contentType()
                    override fun contentLength() = original.contentLength()
                    override fun isOneShot() = true
                    override fun writeTo(sink: BufferedSink) = original.writeTo(sink)
                } }
                chain.proceed(request.newBuilder().method(request.method, once).build())
            }.build()
        return Retrofit.Builder().baseUrl(url).client(authClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi)).build().create(AuthApi::class.java)
    }
}
