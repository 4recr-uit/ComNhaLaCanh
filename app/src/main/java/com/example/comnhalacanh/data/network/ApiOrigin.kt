package com.example.comnhalacanh.data.network

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl

/** Shared origin policy for kitchen and authentication clients. */
object ApiOrigin {
    fun parse(baseUrl: String, allowLocalHttp: Boolean): HttpUrl {
        require(baseUrl.isNotBlank()) { "API base URL has not been configured" }
        val url = baseUrl.toHttpUrl()
        val local = url.host in setOf("10.0.2.2", "localhost", "127.0.0.1", "::1")
        require(url.isHttps || (allowLocalHttp && local)) { "HTTPS is required outside local development" }
        require(url.username.isEmpty() && url.password.isEmpty() && url.query == null && url.fragment == null && url.encodedPath == "/") {
            "API base URL must be an origin without credentials, query or fragment"
        }
        return url
    }
}
