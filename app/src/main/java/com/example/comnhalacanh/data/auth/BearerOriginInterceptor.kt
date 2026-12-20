package com.example.comnhalacanh.data.auth

import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Attaches Authorization: Bearer <token> only when the request targets the exact configured
 * API origin (scheme, host, port) and explicitly requests bearer authentication.
 */
class BearerOriginInterceptor(
    private val expectedOrigin: HttpUrl,
    private val accessTokenProvider: () -> String?,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val url = request.url
        val sameOrigin = url.scheme == expectedOrigin.scheme &&
            url.host == expectedOrigin.host &&
            url.port == expectedOrigin.port
        val needsAuth = request.tag(RequiresAuth::class.java) != null ||
            url.encodedPath == "/v1/me"
        if (!sameOrigin || !needsAuth || request.header("Authorization") != null) {
            return chain.proceed(request)
        }
        val token = accessTokenProvider()
        if (token.isNullOrBlank()) {
            return chain.proceed(request)
        }
        return chain.proceed(
            request.newBuilder()
                .header("Authorization", "Bearer $token")
                .build(),
        )
    }
}

/** Marker tag placed on Retrofit/OkHttp requests that require Bearer authentication. */
object RequiresAuth
