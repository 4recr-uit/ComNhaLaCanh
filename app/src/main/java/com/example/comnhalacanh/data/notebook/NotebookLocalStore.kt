package com.example.comnhalacanh.data.notebook

import android.content.SharedPreferences
import android.annotation.SuppressLint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.json.Json
import java.util.UUID

internal val NotebookJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

@Serializable
data class NotebookSnapshot(val revision: Long, val savedIds: List<String>)

@Serializable
data class NotebookMutation(
    val operationId: String,
    val recipeId: String,
    val saved: Boolean,
    val baseRevision: Long? = null,
)

@Serializable
data class NotebookLocalState(
    val schemaVersion: Int = 1,
    val revision: Long? = null,
    val serverSavedIds: List<String> = emptyList(),
    val pending: List<NotebookMutation> = emptyList(),
    val retryNotBeforeMillis: Long = 0,
    @Transient val storageError: Boolean = false,
) {
    val savedIds: List<String> get() = serverSavedIds.toMutableSet().apply {
        pending.forEach { if (it.saved) add(it.recipeId) else remove(it.recipeId) }
    }.toList()
}

interface NotebookPersistence {
    fun read(): String?
    fun write(json: String): Boolean
}

class PreferencesNotebookPersistence(private val preferences: SharedPreferences) : NotebookPersistence {
    override fun read(): String? = preferences.getString(KEY, null)
    // KTX edit returns Unit; the outbox must observe a failed durable commit.
    @SuppressLint("UseKtx")
    override fun write(json: String): Boolean = preferences.edit().putString(KEY, json).commit()
    companion object { const val KEY = "notebook_sync_v1" }
}

/** The single durable source for account bookmarks, including unacknowledged writes.
 * kitchen_v2 is only a UI projection after this store has been initialized. */
class NotebookLocalStore(
    private val persistence: NotebookPersistence,
    legacyAccountSavedIds: List<String> = emptyList(),
    private val newID: () -> String = { UUID.randomUUID().toString() },
) {
    private val lock = Any()
    private var unreadable = false
    private val mutableState = MutableStateFlow(load(legacyAccountSavedIds))
    val state = mutableState.asStateFlow()
    private val mutableEdits = MutableStateFlow(0L)
    val edits = mutableEdits.asStateFlow()
    private var listener: (List<String>) -> Unit = {}

    private fun load(legacy: List<String>): NotebookLocalState = try {
        val raw = persistence.read()
        if (raw == null) {
            val initial = NotebookLocalState(pending = legacy.distinct().map { NotebookMutation(newID(), it, true) })
            check(persistence.write(NotebookJson.encodeToString(initial)))
            initial
        } else {
            NotebookJson.decodeFromString<NotebookLocalState>(raw).also { s ->
                require(s.schemaVersion == 1 && (s.revision == null || s.revision >= 0))
                require(s.pending.map { it.operationId }.distinct().size == s.pending.size)
                require(s.pending.all { it.baseRevision == null || it.baseRevision >= 0 })
                require(s.serverSavedIds.distinct().size == s.serverSavedIds.size)
            }
        }
    } catch (_: Exception) {
        // Preserve the original bytes and block writes/sync rather than upload an empty list.
        unreadable = true
        NotebookLocalState(serverSavedIds = legacy.distinct(), storageError = true)
    }

    fun observeSavedIds(onChange: (List<String>) -> Unit) = synchronized(lock) {
        listener = onChange
        listener(state.value.savedIds)
    }

    private fun persist(next: NotebookLocalState): Boolean {
        if (unreadable) return false
        val clean = next.copy(storageError = false)
        val written = try { persistence.write(NotebookJson.encodeToString(clean)) } catch (_: Exception) { false }
        if (!written) { mutableState.value = state.value.copy(storageError = true); return false }
        mutableState.value = clean
        listener(clean.savedIds)
        return true
    }

    fun setSaved(recipeId: String, saved: Boolean) = synchronized(lock) {
        if (recipeId.isBlank() || (recipeId in state.value.savedIds) == saved) return@synchronized
        // Unsent intents for the same recipe can be replaced. A prepared request must
        // retain its exact UUID/body until acknowledged, even across process death.
        val pending = state.value.pending.filterNot { it.recipeId == recipeId && it.baseRevision == null }
        if (persist(state.value.copy(pending = pending + NotebookMutation(newID(), recipeId, saved)))) mutableEdits.value++
    }

    fun toggleSaved(recipeId: String) = synchronized(lock) { setSaved(recipeId, recipeId !in state.value.savedIds) }

    fun acceptSnapshot(snapshot: NotebookSnapshot): Boolean = synchronized(lock) {
        require(snapshot.revision >= 0 && snapshot.savedIds.distinct().size == snapshot.savedIds.size)
        val current = state.value
        if (snapshot.revision < (current.revision ?: 0)) return@synchronized true
        persist(current.copy(revision = snapshot.revision, serverSavedIds = snapshot.savedIds))
    }

    fun prepareNext(): NotebookMutation? = synchronized(lock) {
        val current = state.value
        if (current.storageError || current.revision == null) return@synchronized null
        // After a definitive rejection, send removals first so a full notebook can recover.
        val first = current.pending.firstOrNull { it.baseRevision != null }
            ?: current.pending.firstOrNull { !it.saved }
            ?: current.pending.firstOrNull() ?: return@synchronized null
        if (first.baseRevision != null) return@synchronized first
        val prepared = first.copy(baseRevision = current.revision)
        if (persist(current.copy(pending = current.pending.map { if (it.operationId == first.operationId) prepared else it }))) prepared else null
    }

    fun acknowledge(operation: NotebookMutation, snapshot: NotebookSnapshot, conflict: Boolean): Boolean = synchronized(lock) {
        val current = state.value
        if (current.pending.none { it == operation }) return@synchronized false
        require(snapshot.revision >= (current.revision ?: 0))
        require(conflict || snapshot.revision > requireNotNull(operation.baseRevision))
        val pending = if (conflict) rebaseRejected(current.pending, operation) else current.pending.filterNot { it == operation }
        persist(current.copy(revision = snapshot.revision, serverSavedIds = snapshot.savedIds, pending = pending))
    }

    fun rejected(operation: NotebookMutation) = synchronized(lock) {
        // HTTP 400/422 is a definitive non-commit; local edits may now supersede it.
        persist(state.value.copy(pending = rebaseRejected(state.value.pending, operation)))
    }

    private fun rebaseRejected(pending: List<NotebookMutation>, operation: NotebookMutation): List<NotebookMutation> {
        val index = pending.indexOf(operation)
        if (index < 0) return pending
        if (pending.drop(index + 1).any { it.recipeId == operation.recipeId }) return pending.filterNot { it == operation }
        return pending.map { if (it == operation) it.copy(operationId = newID(), baseRevision = null) else it }
    }

    fun deferUntil(deadlineMillis: Long): Boolean = synchronized(lock) {
        persist(state.value.copy(retryNotBeforeMillis = deadlineMillis))
    }

    fun retryStorage() = synchronized(lock) { if (!unreadable && state.value.storageError) persist(state.value) }
}
