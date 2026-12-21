package com.example.comnhalacanh.data.offline

import com.example.comnhalacanh.data.local.KitchenLocalCache
import com.example.comnhalacanh.data.mapper.toDomain
import com.example.comnhalacanh.data.remote.ApiErrorParser
import com.example.comnhalacanh.data.remote.KitchenApi
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit
import android.graphics.BitmapFactory
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

fun interface OfflineImageSource { suspend fun fetch(url: String): ByteArray }
class OfflineImageResponseException(val status: Int, val retryAfterSeconds: Long = 0) : IOException("Image request failed: $status")

class HttpOfflineImageSource(
    baseClient: OkHttpClient,
    private val allowLocalHttp: Boolean = false,
    private val imageIsDecodable: (ByteArray) -> Boolean = { bytes ->
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        if (options.outWidth <= 0 || options.outHeight <= 0) false else {
            var sample = 1
            while (maxOf(options.outWidth, options.outHeight) / sample > 512) sample *= 2
            options.inJustDecodeBounds = false
            options.inSampleSize = sample
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)?.let { it.recycle(); true } ?: false
        }
    },
) : OfflineImageSource {
    private val client = baseClient.newBuilder().callTimeout(30, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS)
        .cache(null).retryOnConnectionFailure(false).addNetworkInterceptor { chain ->
            val url = chain.request().url
            if (!url.isHttps && !(allowLocalHttp && url.host in setOf("127.0.0.1", "localhost", "10.0.2.2", "::1"))) throw IOException("Unsupported image URL")
            chain.proceed(chain.request())
        }.build()

    override suspend fun fetch(url: String): ByteArray = suspendCancellableCoroutine { continuation ->
        val call = try { client.newCall(Request.Builder().url(url).build()) }
        catch (e: Exception) { continuation.resumeWithException(e); return@suspendCancellableCoroutine }
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) { if (continuation.isActive) continuation.resumeWithException(e) }
            override fun onResponse(call: Call, response: Response) {
                try {
                    val bytes = response.use {
                        if (!it.isSuccessful) throw OfflineImageResponseException(it.code, it.header("Retry-After")?.toLongOrNull()?.coerceIn(0, 604800) ?: 0)
                        val body = it.body ?: throw IOException("Missing image")
                        if (body.contentType()?.type != "image" || body.contentLength() > MAX_IMAGE_BYTES) throw OfflineImageResponseException(415)
                        val result = ByteArrayOutputStream()
                        body.byteStream().use { input ->
                            val buffer = ByteArray(8192)
                            while (true) {
                                if (!continuation.isActive) throw IOException("Image download cancelled")
                                val count = input.read(buffer)
                                if (count < 0) break
                                if (result.size() + count > MAX_IMAGE_BYTES) throw OfflineImageResponseException(415)
                                result.write(buffer, 0, count)
                            }
                        }
                        result.toByteArray().also { data ->
                            if (data.isEmpty() || !imageIsDecodable(data)) throw OfflineImageResponseException(415)
                        }
                    }
                    if (continuation.isActive) continuation.resume(bytes)
                } catch (e: Exception) { if (continuation.isActive) continuation.resumeWithException(e) }
            }
        })
    }
    companion object { const val MAX_IMAGE_BYTES = 10 * 1024 * 1024 }
}

class OfflineRecipeDownloader(
    private val api: KitchenApi,
    private val cache: KitchenLocalCache,
    private val store: OfflineRecipeStore,
    private val images: OfflineImageSource,
) {
    suspend fun download(id: String, keep: () -> Boolean, refresh: Boolean = false) {
        suspend fun checkCurrent() { currentCoroutineContext().ensureActive(); check(keep()) }
        checkCurrent()
        // Reuse the complete detail already opened by the user, including legacy cache.
        val existing = store.original(id)
        val detail = if (existing == null || refresh) {
            val cached = if (refresh) null else cache.loadRecipeDetail(id, null)?.takeIf { runCatching { OfflineRecipeStore.requireCompleteRecipe(it) }.isSuccess }
            val candidate = cached ?: ApiErrorParser.safeApiCall { api.getRecipeDetail(id, null) }.toDomain()
            checkCurrent()
            require(candidate.id == id)
            OfflineRecipeStore.requireCompleteRecipe(candidate)
            // Initial downloads expose readable text while images finish. Refreshes
            // keep the old complete manifest until the new images are all durable.
            if (existing == null) store.saveDetail(candidate)
            candidate
        } else existing
        for (url in OfflineRecipeStore.imageUrls(detail)) {
            checkCurrent()
            if (!store.hasAsset(id, url)) {
                val bytes = images.fetch(url)
                checkCurrent()
                store.saveAsset(id, url, bytes)
            }
        }
        checkCurrent()
        if (refresh && existing != null) store.saveDetail(detail)
        store.pruneUnusedAssets(id)
        check(store.isReady(id))
    }
}
