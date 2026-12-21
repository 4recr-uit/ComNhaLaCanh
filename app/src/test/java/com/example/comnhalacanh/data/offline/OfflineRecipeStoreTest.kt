package com.example.comnhalacanh.data.offline

import com.example.comnhalacanh.data.local.KitchenLocalCache
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

class OfflineRecipeStoreTest {
    @get:Rule val temp = TemporaryFolder()

    @Test fun downloadedRecipesSurviveBrowsingCacheEvictionAndStoreRecreation() {
        val cache = KitchenLocalCache(temp.newFolder("browsing"))
        val folder = temp.newFolder("saved")
        val store = OfflineRecipeStore(folder)
        val original = offlineRecipe()
        store.saveDetail(original)
        cache.saveRecipeDetail(original)
        repeat(50) { cache.saveRecipeDetail(original.copy(id = "browsed-$it")) }
        assertNull(cache.loadRecipeDetail(original.id, null))
        assertEquals(original, OfflineRecipeStore(folder).read(original.id))
        assertTrue(store.isReady(original.id))
    }

    @Test fun readinessRequiresEveryProvidedImageAndLocalizesCoverAndSteps() {
        val folder = temp.newFolder()
        val store = OfflineRecipeStore(folder)
        val base = offlineRecipe()
        val detail = base.copy(imageUrl = "https://images.test/cover.png", steps = base.steps.mapIndexed { index, s -> if (index == 0) s.copy(imageUrl = "https://images.test/step.png") else s })
        store.saveDetail(detail)
        assertFalse(store.isReady(detail.id))
        store.saveAsset(detail.id, detail.imageUrl!!, pngBytes)
        assertFalse(store.isReady(detail.id))
        store.saveAsset(detail.id, detail.steps.first().imageUrl!!, pngBytes)
        assertTrue(OfflineRecipeStore(folder).isReady(detail.id))
        val localized = store.read(detail.id)!!
        assertTrue(File(java.net.URI(localized.imageUrl!!)).isFile)
        assertTrue(File(java.net.URI(localized.steps.first().imageUrl!!)).isFile)
        assertEquals(detail, store.original(detail.id))
    }

    @Test fun interruptedSnapshotReplacementRecoversBackupAndIgnoresPartialTempFiles() {
        val folder = temp.newFolder()
        val store = OfflineRecipeStore(folder)
        val detail = offlineRecipe()
        store.saveDetail(detail)
        val file = File(folder, "${detail.id}/recipe.json")
        file.copyTo(File(file.path + ".bak"))
        file.writeText("{truncated")
        File(file.parentFile, "recipe-interrupted.tmp").writeText("{broken")
        assertEquals(detail, OfflineRecipeStore(folder).read(detail.id))
        assertFalse(File(file.path + ".bak").exists())
        store.saveDetail(detail.copy(title = "Updated"))
        assertEquals("Updated", store.read(detail.id)?.title)
    }

    @Test fun invalidOrIncompleteResponseNeverReplacesTheUsableDownload() {
        val store = OfflineRecipeStore(temp.newFolder())
        val detail = offlineRecipe()
        store.saveDetail(detail)
        for (bad in listOf(detail.copy(steps = emptyList()), detail.copy(ingredients = emptyList()), detail.copy(selectedServings = 0))) {
            try { store.saveDetail(bad); fail("incomplete download accepted") } catch (_: IllegalArgumentException) { }
            assertEquals(detail, store.read(detail.id))
        }
    }

    @Test fun fullDiskOrUnwritableTargetDoesNotReportReady() {
        val rootFile = temp.newFile()
        val store = OfflineRecipeStore(rootFile)
        try { store.saveDetail(offlineRecipe()); fail("unwritable target accepted") } catch (_: IOException) { }
        assertFalse(store.isReady(offlineRecipe().id))
    }

    @Test fun removingBookmarkCleansOnlyItsAccountDownload() {
        val a = OfflineRecipeStore(temp.newFolder("account-a"))
        val b = OfflineRecipeStore(temp.newFolder("account-b"))
        val detail = offlineRecipe()
        a.saveDetail(detail); b.saveDetail(detail)
        a.pruneExcept(emptySet())
        assertNull(a.read(detail.id))
        assertTrue(b.isReady(detail.id))
        try { a.read("../account-b"); fail("path traversal accepted") } catch (_: IllegalArgumentException) { }
    }

    @Test fun cacheNoLongerReturnsTheWrongServingVariant() {
        val cache = KitchenLocalCache(temp.newFolder())
        val detail = offlineRecipe().forOfflineServings(2).data
        cache.saveRecipeDetail(detail)
        assertNull(cache.loadRecipeDetail(detail.id, 4))
        assertEquals(2, cache.loadRecipeDetail(detail.id, null)?.selectedServings)
    }
}
