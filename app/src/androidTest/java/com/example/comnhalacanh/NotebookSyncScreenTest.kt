package com.example.comnhalacanh

import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.comnhalacanh.data.notebook.NotebookSyncPhase
import com.example.comnhalacanh.data.notebook.NotebookSyncStatus
import com.example.comnhalacanh.ui.notebook.NotebookScreen
import com.example.comnhalacanh.ui.notebook.NotebookUiState
import com.example.comnhalacanh.ui.theme.ComNhaLaCanhTheme
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.assertSame
import org.junit.Assert.assertNotSame
import androidx.test.platform.app.InstrumentationRegistry
import java.util.UUID

class NotebookSyncScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test fun activityRecreationUsesOneAccountContainerAndOutbox() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val app = context.applicationContext as ComNhaLaCanhApplication
        val id = UUID.randomUUID().toString()
        try {
            val first = app.accountContainer(id)
            first.kitchenRepository.setRecipeSaved("local-account-favorite", true)
            val recreated = app.accountContainer(id)
            assertSame(first.kitchenRepository, recreated.kitchenRepository)
            assertSame(first.notebookSync, recreated.notebookSync)
            assertNotSame(first, app.accountContainer(UUID.randomUUID().toString()))
        } finally { context.getSharedPreferences("kitchen_user_$id", 0).edit().clear().commit() }
    }

    @Test fun failedSyncRemainsVisibleWithEmptyNotebookAndRetryUpdatesStatus() {
        val status = mutableStateOf(NotebookSyncStatus(NotebookSyncPhase.Error, "Chưa đồng bộ được. Dữ liệu vẫn được giữ."))
        compose.setContent {
            ComNhaLaCanhTheme {
                NotebookScreen(NotebookUiState(), emptyList(), rememberLazyListState(), {}, {}, {}, {}, {}, {}, {},
                    syncStatus = status.value, pendingCount = if (status.value.phase == NotebookSyncPhase.Error) 1 else 0,
                    onSync = { status.value = NotebookSyncStatus(NotebookSyncPhase.Synced) })
            }
        }
        compose.onNodeWithTag("notebook_sync_status").assertTextContains("Dữ liệu vẫn được giữ.", substring = true)
        compose.onNodeWithTag("notebook_sync_retry").performClick()
        compose.onNodeWithTag("notebook_sync_status").assertTextEquals("Sổ tay đã đồng bộ với tài khoản.")
        compose.onNodeWithTag("notebook_empty").assertExists()
    }

    @Test fun syncingDisablesDuplicateRetryAndPendingIsNotReportedAsSynced() {
        val status = mutableStateOf(NotebookSyncStatus(NotebookSyncPhase.Syncing))
        compose.setContent {
            ComNhaLaCanhTheme {
                NotebookScreen(NotebookUiState(), emptyList(), rememberLazyListState(), {}, {}, {}, {}, {}, {}, {},
                    syncStatus = status.value, pendingCount = 2)
            }
        }
        compose.onNodeWithTag("notebook_sync_retry").assertIsNotEnabled()
        compose.runOnIdle { status.value = NotebookSyncStatus(NotebookSyncPhase.Synced) }
        compose.onNodeWithTag("notebook_sync_status").assertTextEquals("Có 2 thay đổi đang chờ đồng bộ.")
    }
}
