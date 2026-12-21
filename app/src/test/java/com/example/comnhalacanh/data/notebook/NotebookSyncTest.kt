package com.example.comnhalacanh.data.notebook

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException
import java.util.UUID

internal class MemoryNotebookPersistence(var raw: String? = null) : NotebookPersistence {
    var fail = false
    var writes = 0
    override fun read() = raw
    override fun write(json: String): Boolean { writes++; if (fail) return false; raw = json; return true }
}

internal class MemoryNotebookServer : NotebookRemote {
    var snapshot = NotebookSnapshot(0, emptyList())
    val receipts = mutableMapOf<String, NotebookMutation>()
    val requests = mutableListOf<NotebookMutation>()
    var reads = 0
    var loseReply = false
    var beforeRead: suspend () -> Unit = {}
    var beforeApply: suspend (NotebookMutation) -> Unit = {}
    override suspend fun read(): NotebookSnapshot { reads++; beforeRead(); return snapshot }
    override suspend fun apply(mutation: NotebookMutation): NotebookReply {
        requests += mutation
        beforeApply(mutation)
        receipts[mutation.operationId]?.let { check(it == mutation); return NotebookReply(snapshot) }
        if (mutation.baseRevision != snapshot.revision) return NotebookReply(snapshot, conflict = true)
        val ids = snapshot.savedIds.toMutableSet()
        if (mutation.saved) ids.add(mutation.recipeId) else ids.remove(mutation.recipeId)
        snapshot = NotebookSnapshot(snapshot.revision + 1, ids.sorted())
        receipts[mutation.operationId] = mutation
        if (loseReply) { loseReply = false; throw IOException("committed response was lost") }
        return NotebookReply(snapshot)
    }
    suspend fun otherDevice(recipe: String, saved: Boolean) {
        apply(NotebookMutation(UUID.randomUUID().toString(), recipe, saved, snapshot.revision))
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class NotebookSyncTest {
    @Test fun anotherForegroundOwnerTakesOverWithoutConcurrentSyncWriters() = runTest {
        val local = NotebookLocalStore(MemoryNotebookPersistence())
        val server = MemoryNotebookServer()
        val sync = NotebookSync(local, server, { true })
        val first = backgroundScope.launch { sync.run() }
        val second = backgroundScope.launch { sync.run() }
        runCurrent()
        assertEquals(1, server.reads)
        first.cancel(); runCurrent()
        assertEquals(2, server.reads)
        local.setSaved("mine", true); runCurrent()
        assertEquals(1, server.receipts.size)
        second.cancel(); runCurrent()
    }
    @Test fun offlineEditsAndPreparedRequestSurviveRecreation() = runTest {
        val disk = MemoryNotebookPersistence()
        val server = MemoryNotebookServer()
        server.beforeRead = { throw IOException("offline") }
        val local = NotebookLocalStore(disk, listOf("existing-account-favorite"))
        local.setSaved("new", true)
        assertFalse(NotebookSync(local, server, { true }).syncOnce())
        val restored = NotebookLocalStore(disk)
        assertEquals(setOf("existing-account-favorite", "new"), restored.state.value.savedIds.toSet())
        server.beforeRead = {}
        restored.acceptSnapshot(NotebookSnapshot(0, emptyList()))
        val prepared = restored.prepareNext()
        assertEquals(prepared, NotebookLocalStore(disk).prepareNext())
        assertTrue(NotebookSync(NotebookLocalStore(disk), server, { true }).syncOnce())
        assertEquals(2, server.snapshot.savedIds.size)
        assertTrue(NotebookLocalStore(disk).state.value.pending.isEmpty())
    }

    @Test fun lostResponseReplayCannotResurrectRemoteDeletion() = runTest {
        val disk = MemoryNotebookPersistence()
        val local = NotebookLocalStore(disk)
        val server = MemoryNotebookServer()
        local.setSaved("dish", true)
        server.loseReply = true
        assertFalse(NotebookSync(local, server, { true }).syncOnce())
        val original = server.requests.single()
        server.otherDevice("dish", false)
        val restarted = NotebookLocalStore(disk)
        assertTrue(NotebookSync(restarted, server, { true }).syncOnce())
        assertEquals(original, server.requests.last())
        assertTrue(restarted.state.value.savedIds.isEmpty())
        assertEquals(2L, server.snapshot.revision)
    }

    @Test fun staleDeviceRebasesOnlyItsChangedRecipe() = runTest {
        val local = NotebookLocalStore(MemoryNotebookPersistence())
        val server = MemoryNotebookServer()
        local.setSaved("mine", true)
        var raced = false
        server.beforeApply = {
            if (!raced) { raced = true; server.beforeApply = {}; server.otherDevice("theirs", true) }
        }
        assertTrue(NotebookSync(local, server, { true }).syncOnce())
        assertEquals(setOf("mine", "theirs"), local.state.value.savedIds.toSet())
        assertEquals(2L, server.snapshot.revision)
        assertTrue(local.state.value.pending.isEmpty())
    }

    @Test fun newerLocalUnsaveDuringConflictingSaveIsNotReversed() = runTest {
        val local = NotebookLocalStore(MemoryNotebookPersistence())
        val server = MemoryNotebookServer()
        local.setSaved("mine", true)
        server.beforeApply = {
            server.beforeApply = {}
            local.setSaved("mine", false)
            server.otherDevice("theirs", true)
        }
        assertTrue(NotebookSync(local, server, { true }).syncOnce())
        assertEquals(listOf("theirs"), server.snapshot.savedIds)
        assertEquals(listOf("theirs"), local.state.value.savedIds)
    }

    @Test fun acknowledgedSaveKeepsNewerLocalUnsaveQueued() = runTest {
        val local = NotebookLocalStore(MemoryNotebookPersistence())
        val server = MemoryNotebookServer()
        local.setSaved("mine", true)
        server.beforeApply = { server.beforeApply = {}; local.setSaved("mine", false) }
        assertTrue(NotebookSync(local, server, { true }).syncOnce())
        assertTrue(server.snapshot.savedIds.isEmpty())
        assertEquals(2L, server.snapshot.revision)
    }

    @Test fun failedAcknowledgementWriteRetainsReceiptAndOutboxAcrossRestart() = runTest {
        val disk = MemoryNotebookPersistence()
        val local = NotebookLocalStore(disk)
        val server = MemoryNotebookServer()
        local.setSaved("dish", true)
        server.beforeApply = { disk.fail = true }
        assertFalse(NotebookSync(local, server, { true }).syncOnce())
        assertTrue(local.state.value.storageError)
        assertEquals(1, NotebookLocalStore(MemoryNotebookPersistence(disk.raw)).state.value.pending.size)
        disk.fail = false
        server.beforeApply = {}
        assertTrue(NotebookSync(NotebookLocalStore(disk), server, { true }).syncOnce())
        assertEquals(1L, server.snapshot.revision)
    }

    @Test fun localWriteFailureDoesNotPublishUnpersistedBookmark() {
        val disk = MemoryNotebookPersistence()
        val local = NotebookLocalStore(disk)
        disk.fail = true
        local.setSaved("dish", true)
        assertTrue(local.state.value.savedIds.isEmpty())
        assertTrue(local.state.value.pending.isEmpty())
        assertTrue(local.state.value.storageError)
        disk.fail = false
        local.setSaved("dish", true)
        assertEquals(listOf("dish"), local.state.value.savedIds)
    }

    @Test fun corruptOrUnsupportedOutboxIsPreservedAndNeverUploaded() = runTest {
        for (raw in listOf("{broken", """{"schemaVersion":2}""")) {
            val disk = MemoryNotebookPersistence(raw)
            val local = NotebookLocalStore(disk, listOf("local-original"))
            val server = MemoryNotebookServer()
            assertFalse(NotebookSync(local, server, { true }).syncOnce())
            local.setSaved("other", true)
            assertEquals(raw, disk.raw)
            assertEquals(0, server.reads)
            assertEquals(0, disk.writes)
            assertEquals(listOf("local-original"), local.state.value.savedIds)
        }
    }

    @Test fun accountSwitchDiscardsLateResponseAndPreservesPendingChanges() = runTest {
        val local = NotebookLocalStore(MemoryNotebookPersistence())
        local.setSaved("mine", true)
        val entered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        var active = true
        val server = MemoryNotebookServer().apply {
            snapshot = NotebookSnapshot(8, listOf("remote-private"))
            beforeRead = { entered.complete(Unit); release.await() }
        }
        val job = async { NotebookSync(local, server, { active }).syncOnce() }
        entered.await()
        active = false
        release.complete(Unit)
        try { job.await(); fail("late response was accepted") } catch (_: CancellationException) { }
        assertEquals(listOf("mine"), local.state.value.savedIds)
        assertNull(local.state.value.revision)
        assertEquals(1, local.state.value.pending.size)
    }

    @Test fun accountSwitchAfterCommitCannotAcknowledgeAnotherAccountsQueue() = runTest {
        val local = NotebookLocalStore(MemoryNotebookPersistence())
        local.setSaved("mine", true)
        var active = true
        val server = MemoryNotebookServer().apply { beforeApply = { active = false } }
        try { NotebookSync(local, server, { active }).syncOnce(); fail("account switch not checked") } catch (_: CancellationException) { }
        assertEquals(1, local.state.value.pending.size)
        assertNotNull(local.state.value.pending.single().baseRevision)
    }

    @Test fun retryAfterIsDurableAndManualRetryCannotBypassIt() = runTest {
        val disk = MemoryNotebookPersistence()
        val local = NotebookLocalStore(disk)
        val server = MemoryNotebookServer()
        var now = 1000L
        server.beforeRead = { throw NotebookRemoteException(429, 60_000) }
        assertFalse(NotebookSync(local, server, { true }, nowMillis = { now }).syncOnce())
        assertEquals(61_000L, NotebookLocalStore(disk).state.value.retryNotBeforeMillis)
        val next = NotebookSync(NotebookLocalStore(disk), server, { true }, nowMillis = { now })
        next.retry()
        assertFalse(next.syncOnce())
        assertEquals(1, server.reads)
        now = 61_000
        server.beforeRead = {}
        assertTrue(next.syncOnce())
        assertEquals(2, server.reads)
    }

    @Test fun foregroundLoopWakesForEditsAndPollsOtherDevices() = runTest {
        val local = NotebookLocalStore(MemoryNotebookPersistence())
        val server = MemoryNotebookServer()
        val sync = NotebookSync(local, server, { true }, nowMillis = { testScheduler.currentTime })
        val job = backgroundScope.launch { sync.run() }
        runCurrent()
        assertEquals(NotebookSyncPhase.Synced, sync.status.value.phase)
        local.setSaved("mine", true)
        runCurrent()
        assertEquals(listOf("mine"), server.snapshot.savedIds)
        server.otherDevice("theirs", true)
        advanceTimeBy(30_000); runCurrent()
        assertEquals(setOf("mine", "theirs"), local.state.value.savedIds.toSet())
        job.cancel(); runCurrent()
        val reads = server.reads
        advanceTimeBy(60_000); runCurrent()
        assertEquals(reads, server.reads)
    }

    @Test fun removalRecoversFromFullServerWithoutDroppingUnsentAddition() = runTest {
        val local = NotebookLocalStore(MemoryNotebookPersistence())
        val server = MemoryNotebookServer().apply { snapshot = NotebookSnapshot(1, listOf("old")) }
        val sync = NotebookSync(local, server, { true })
        assertTrue(sync.syncOnce())
        local.setSaved("new", true)
        server.beforeApply = { if (it.saved && server.snapshot.savedIds.contains("old")) throw NotebookRemoteException(422) }
        assertFalse(sync.syncOnce())
        local.setSaved("old", false)
        assertTrue(sync.syncOnce())
        assertEquals(listOf("new"), server.snapshot.savedIds)
        assertTrue(local.state.value.pending.isEmpty())
    }

    @Test fun missingCatalogRecipeRemainsSavedUntilExplicitlyRemoved() = runTest {
        val local = NotebookLocalStore(MemoryNotebookPersistence())
        val server = MemoryNotebookServer().apply { snapshot = NotebookSnapshot(1, listOf("not-in-catalog")) }
        val sync = NotebookSync(local, server, { true })
        assertTrue(sync.syncOnce())
        assertEquals(listOf("not-in-catalog"), local.state.value.savedIds)
        local.setSaved("not-in-catalog", false)
        assertTrue(sync.syncOnce())
        assertTrue(server.snapshot.savedIds.isEmpty())
    }
}
