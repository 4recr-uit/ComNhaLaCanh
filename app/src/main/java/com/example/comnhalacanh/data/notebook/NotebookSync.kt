package com.example.comnhalacanh.data.notebook

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withTimeoutOrNull

enum class NotebookSyncPhase { Pending, Syncing, Synced, Error }
data class NotebookSyncStatus(val phase: NotebookSyncPhase = NotebookSyncPhase.Pending, val message: String? = null)

/** Runs only for the active account while the app is in the foreground.
 * The durable outbox survives closing the app; foreground polling also pulls other devices. */
class NotebookSync(
    val local: NotebookLocalStore,
    private val remote: NotebookRemote,
    private val activeAccount: () -> Boolean,
    private val onUnauthorized: suspend () -> Unit = {},
    private val nowMillis: () -> Long = System::currentTimeMillis,
    private val pollMillis: Long = 30_000,
) {
    private val mutableStatus = MutableStateFlow(NotebookSyncStatus())
    val status = mutableStatus.asStateFlow()
    private val wake = Channel<Unit>(Channel.CONFLATED)
    private val running = Mutex()
    fun retry() { local.retryStorage(); wake.trySend(Unit) }

    suspend fun run() = coroutineScope {
        // A second foreground Activity waits, then takes over when the first stops.
        running.lock()
        val changes = launch {
            local.edits.drop(1).collect { wake.trySend(Unit) }
        }
        var backoff = 2_000L
        try {
            while (currentCoroutineContext().isActive && activeAccount()) {
                val remaining = local.state.value.retryNotBeforeMillis - nowMillis()
                if (remaining > 0) {
                    mutableStatus.value = NotebookSyncStatus(NotebookSyncPhase.Error, "Máy chủ yêu cầu chờ trước khi đồng bộ lại.")
                    withTimeoutOrNull(remaining) { wake.receive() }
                    continue
                }
                val ok = syncOnce()
                val interval = if (ok) { backoff = 2_000; pollMillis } else backoff.also { backoff = (backoff * 2).coerceAtMost(60_000) }
                withTimeoutOrNull(interval) { wake.receive() }
            }
        } finally {
            changes.cancel()
            running.unlock()
            if (mutableStatus.value.phase == NotebookSyncPhase.Syncing) mutableStatus.value = NotebookSyncStatus()
        }
    }

    private suspend fun checkAccount() {
        currentCoroutineContext().ensureActive()
        if (!activeAccount()) throw CancellationException("Account changed")
    }

    suspend fun syncOnce(): Boolean {
        if (local.state.value.storageError) {
            mutableStatus.value = NotebookSyncStatus(NotebookSyncPhase.Error, "Chưa thể lưu Sổ tay trên thiết bị. Hãy mở lại ứng dụng và thử lại.")
            return false
        }
        var sending: NotebookMutation? = null
        try {
            checkAccount()
            if (local.state.value.retryNotBeforeMillis > nowMillis()) return false
            mutableStatus.value = NotebookSyncStatus(NotebookSyncPhase.Syncing)
            val snapshot = remote.read()
            checkAccount()
            check(local.acceptSnapshot(snapshot))
            // Bound a pass under contention, retaining every unacknowledged operation.
            repeat(100) {
                checkAccount()
                val operation = local.prepareNext()
                if (operation == null) {
                    check(!local.state.value.storageError)
                    mutableStatus.value = NotebookSyncStatus(NotebookSyncPhase.Synced)
                    return true
                }
                sending = operation
                val reply = remote.apply(operation)
                checkAccount()
                check(local.acknowledge(operation, reply.snapshot, reply.conflict))
                sending = null
            }
            mutableStatus.value = NotebookSyncStatus(NotebookSyncPhase.Pending)
            retry()
            return true
        } catch (e: CancellationException) { throw e
        } catch (e: Exception) {
            checkAccount()
            val remoteError = e as? NotebookRemoteException
            if (remoteError?.status == 401) onUnauthorized()
            checkAccount()
            if (remoteError != null && remoteError.retryAfterMillis > 0) {
                local.deferUntil(nowMillis() + remoteError.retryAfterMillis)
            }
            if (remoteError?.status in setOf(400,422)) sending?.let { local.rejected(it) }
            val message = when (remoteError?.status) {
                401,403 -> "Phiên đăng nhập cần được kiểm tra lại. Thay đổi Sổ tay vẫn được giữ trên thiết bị."
                422 -> "Sổ tay trên máy chủ đã đầy. Hãy bỏ lưu một số món rồi thử lại."
                400 -> "Có thay đổi chưa gửi được. Hãy bỏ lưu món vừa thêm hoặc thử lại sau."
                else -> "Chưa đồng bộ được. Sổ tay trên thiết bị vẫn được giữ; ứng dụng sẽ thử lại khi có kết nối."
            }
            mutableStatus.value = NotebookSyncStatus(NotebookSyncPhase.Error, message)
            return false
        }
    }
}
