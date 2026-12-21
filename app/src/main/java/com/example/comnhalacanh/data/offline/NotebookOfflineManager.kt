package com.example.comnhalacanh.data.offline

import com.example.comnhalacanh.data.repository.KitchenRepository
import com.example.comnhalacanh.domain.model.AppException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

enum class OfflineRecipePhase { Pending, Downloading, Ready, Error }
data class OfflineRecipeStatus(val phase: OfflineRecipePhase, val message: String? = null)

/** IDs in the durable kitchen are the download queue for both guests and accounts. */
class NotebookOfflineManager(
    private val kitchen: KitchenRepository,
    private val store: OfflineRecipeStore,
    private val downloader: OfflineRecipeDownloader,
    private val activeAccount: () -> Boolean,
    private val retryMillis: Long = 30_000,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) {
    private val mutableStatus = MutableStateFlow<Map<String, OfflineRecipeStatus>>(emptyMap())
    val status = mutableStatus.asStateFlow()
    private val wake = Channel<Unit>(Channel.CONFLATED)
    private val running = Mutex()
    private var retryNotBeforeMillis = 0L
    private var startAfter: String? = null
    private val refreshIds = ConcurrentHashMap.newKeySet<String>()
    private val undoGrace = ConcurrentHashMap<String, Long>()
    private var observedIds: Set<String>? = null
    fun retry() { wake.trySend(Unit) }
    fun refresh() { refreshIds.addAll(kitchen.kitchen.value.savedIds); wake.trySend(Unit) }

    suspend fun run() = coroutineScope {
        running.lock()
        try {
            kitchen.kitchen.map { it.savedIds.distinct() }.distinctUntilChanged().collectLatest { ids ->
                observedIds?.minus(ids.toSet())?.forEach { undoGrace[it] = nowMillis() + 10_000 }
                ids.forEach { undoGrace.remove(it) }
                observedIds = ids.toSet()
                while (currentCoroutineContext().isActive && activeAccount()) {
                    val wait = retryNotBeforeMillis - nowMillis()
                    if (wait > 0) {
                        withTimeoutOrNull(wait) { wake.receive() }
                        continue
                    }
                    downloadPass(ids)
                    withTimeoutOrNull(retryMillis) { wake.receive() }
                }
            }
        } finally { running.unlock() }
    }

    suspend fun downloadPass(ids: List<String> = kitchen.kitchen.value.savedIds) = withContext(Dispatchers.IO) {
        fun keep(id: String) = activeAccount() && id in kitchen.kitchen.value.savedIds
        currentCoroutineContext().ensureActive()
        if (!activeAccount()) return@withContext
        if (retryNotBeforeMillis > nowMillis()) return@withContext
        refreshIds.retainAll(kitchen.kitchen.value.savedIds.toSet())
        undoGrace.entries.removeAll { it.value <= nowMillis() }
        try { store.pruneExcept(kitchen.kitchen.value.savedIds.toSet() + undoGrace.keys) }
        catch (_: IOException) { /* Keep active downloads; retry cleanup on the next pass. */ }
        mutableStatus.value = ids.associateWith { id ->
            OfflineRecipeStatus(if (store.isReady(id)) OfflineRecipePhase.Ready else OfflineRecipePhase.Pending)
        }
        val offset = (ids.indexOf(startAfter) + 1).coerceAtMost(ids.size)
        val ordered = ids.drop(offset) + ids.take(offset)
        for (id in ordered) {
            currentCoroutineContext().ensureActive()
            if (!keep(id)) continue
            val refresh = refreshIds.remove(id)
            if (store.isReady(id) && !refresh) continue
            mutableStatus.value = mutableStatus.value + (id to OfflineRecipeStatus(OfflineRecipePhase.Downloading))
            try {
                downloader.download(id, { keep(id) }, refresh)
                currentCoroutineContext().ensureActive()
                if (keep(id)) mutableStatus.value = mutableStatus.value + (id to OfflineRecipeStatus(OfflineRecipePhase.Ready))
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                if (!keep(id)) continue
                val message = if ((e as? AppException)?.error?.httpStatus == 404) "Món chưa tải được từ máy chủ. Bookmark vẫn được giữ."
                    else "Chưa tải đầy đủ. Giữ nội dung đã tải và thử lại khi có mạng hoặc đủ dung lượng."
                mutableStatus.value = mutableStatus.value + (id to if (store.isReady(id))
                    OfflineRecipeStatus(OfflineRecipePhase.Ready, "Chưa cập nhật được; vẫn dùng bản đã tải.") else OfflineRecipeStatus(OfflineRecipePhase.Error, message))
                val apiError = (e as? AppException)?.error
                val imageError = e as? OfflineImageResponseException
                val retrySeconds = apiError?.retryAfterSeconds ?: imageError?.retryAfterSeconds ?: 0
                if (retrySeconds > 0) retryNotBeforeMillis = nowMillis() + retrySeconds.coerceAtMost(604800) * 1000
                val transient = apiError?.isOffline == true || apiError?.kind == com.example.comnhalacanh.domain.model.AppErrorKind.Timeout ||
                    apiError?.httpStatus == 429 || (apiError?.httpStatus ?: 0) >= 500 ||
                    imageError?.status == 429 || (imageError?.status ?: 0) >= 500 || (e is IOException && imageError == null)
                if (transient) {
                    // Stop a network-wide failure from issuing one request per bookmark.
                    // Rotate on the next pass so a failing host cannot starve other recipes.
                    startAfter = id
                    return@withContext
                }
            }
        }
        startAfter = null
    }
}
