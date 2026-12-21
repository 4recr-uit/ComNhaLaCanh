package com.example.comnhalacanh.data.update

import android.content.SharedPreferences
import com.example.comnhalacanh.ui.update.AppUpdateViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.security.MessageDigest

@OptIn(ExperimentalCoroutinesApi::class)
class GitHubReleaseUpdaterTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun parseTagVersionMatchesReleaseWorkflowFormula() {
        assertEquals("0.3.0" to 3001, ReleaseParser.parseTagVersion("v0.3.0"))
        assertEquals("1.2.3" to 1_002_004, ReleaseParser.parseTagVersion("v1.2.3"))
        assertNull(ReleaseParser.parseTagVersion("0.3.0"))
        assertNull(ReleaseParser.parseTagVersion("v01.0.0"))
        assertNull(ReleaseParser.parseTagVersion("v1.0.0-beta1"))
        assertNull(ReleaseParser.parseTagVersion("v2101.0.0"))
    }

    @Test
    fun parseReleaseValidatesOriginDraftAndSha256() {
        val validSha = "15f7cc6478d9ffbfc8bfd78ede3e123c9cc30f60dee75d1004b280327fda550f"
        val validJson = """
            {
              "tag_name": "v0.4.0",
              "draft": false,
              "prerelease": false,
              "body": "## What's Changed\n* feat: auto update by @hdatuan in https://github.com/4recr-uit/ComNhaLaCanh/pull/12\n**Full Changelog**: https://github.com/4recr-uit/ComNhaLaCanh/compare/v0.3.0...v0.4.0",
              "assets": [
                {
                  "name": "ComNhaLaCanh-v0.4.0.apk",
                  "size": 1024,
                  "digest": "sha256:$validSha",
                  "browser_download_url": "https://github.com/4recr-uit/ComNhaLaCanh/releases/download/v0.4.0/ComNhaLaCanh-v0.4.0.apk"
                }
              ]
            }
        """.trimIndent()

        val parsed = ReleaseParser.parseRelease(validJson)
        assertNotNull(parsed)
        assertEquals("0.4.0", parsed!!.versionName)
        assertEquals(4001, parsed.versionCode)
        assertEquals(validSha, parsed.sha256Hex)
        assertEquals("* feat: auto update by @hdatuan (#12)", parsed.releaseNotes)

        val evilOrigin = validJson.replace(
            "https://github.com/4recr-uit/ComNhaLaCanh/releases/download/",
            "https://evil.example/download/",
        )
        assertNull(ReleaseParser.parseRelease(evilOrigin))

        val draftJson = validJson.replace("\"draft\": false", "\"draft\": true")
        assertNull(ReleaseParser.parseRelease(draftJson))

        val badDigest = validJson.replace("sha256:$validSha", "sha256:not-hex")
        assertNull(ReleaseParser.parseRelease(badDigest))
    }

    @Test
    fun clientChecksDownloadsReusesVerifiedFileAndRejectsTamperedSha256() = runTest {
        MockWebServer().use { server ->
            server.start()
            val apkBytes = ByteArray(4096) { (it % 251).toByte() }
            val shaHex = MessageDigest.getInstance("SHA-256").digest(apkBytes)
                .joinToString("") { "%02x".format(it) }
            val downloadUrl = server.url("/download/ComNhaLaCanh-v0.4.0.apk").toString()
            val releaseJson = """
                {
                  "tag_name": "v0.4.0",
                  "draft": false,
                  "prerelease": false,
                  "body": "Bản cập nhật mới",
                  "assets": [
                    {
                      "name": "ComNhaLaCanh-v0.4.0.apk",
                      "size": ${apkBytes.size},
                      "digest": "sha256:$shaHex",
                      "browser_download_url": "$downloadUrl"
                    }
                  ]
                }
            """.trimIndent()

            val updatesDir = tempFolder.newFolder("updates")
            val client = GitHubUpdateClient(
                updatesDir = updatesDir,
                latestReleaseUrl = server.url("/releases/latest").toString(),
                allowTestHttp = true,
            )

            server.enqueue(MockResponse().setResponseCode(200).setBody(releaseJson))
            val check = client.checkForUpdate(installedVersionCode = 3001, force = true)
            assertTrue(check is UpdateCheckResult.UpdateAvailable)
            val release = (check as UpdateCheckResult.UpdateAvailable).release

            server.enqueue(MockResponse().setResponseCode(302).setHeader("Location", server.url("/asset?sig=test")))
            server.enqueue(MockResponse().setResponseCode(200).setBody(Buffer().write(apkBytes)))
            val file = client.downloadApk(release) { _, _ -> }
            assertEquals(3, server.requestCount)
            assertEquals("/releases/latest", server.takeRequest().path)
            assertEquals("/download/ComNhaLaCanh-v0.4.0.apk", server.takeRequest().path)
            assertEquals("/asset?sig=test", server.takeRequest().path)
            assertTrue(file.isFile)
            assertEquals(apkBytes.size.toLong(), file.length())

            // Second call reuses verified cached APK without hitting network again.
            val requestsBefore = server.requestCount
            val reused = client.downloadApk(release) { _, _ -> }
            assertEquals(file.absolutePath, reused.absolutePath)
            assertEquals(requestsBefore, server.requestCount)

            // Tampered payload fails SHA-256 check and leaves no partial/corrupt file behind.
            file.delete()
            val tampered = apkBytes.copyOf().also { it[0] = (it[0].toInt() xor 0xFF).toByte() }
            server.enqueue(MockResponse().setResponseCode(200).setBody(Buffer().write(tampered)))
            val failed = runCatching { client.downloadApk(release) { _, _ -> } }.exceptionOrNull()
            assertTrue(failed is UpdateDownloadException)
            assertFalse(File(updatesDir, release.apkName).exists())
            assertFalse(File(updatesDir, "${release.apkName}.part").exists())
        }
    }

    @Test
    fun viewModelHandlesSnoozeAndResumesInstallAfterPermissionGrant() = runTest {
        val apkFile = tempFolder.newFile("ComNhaLaCanh-v0.4.0.apk").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val release = AppReleaseInfo(
            tagName = "v0.4.0",
            versionName = "0.4.0",
            versionCode = 4001,
            releaseNotes = "Cải thiện hiệu năng",
            apkName = apkFile.name,
            apkUrl = "https://github.com/4recr-uit/ComNhaLaCanh/releases/download/v0.4.0/ComNhaLaCanh-v0.4.0.apk",
            apkSizeBytes = 3L,
            sha256Hex = null,
        )
        var snoozedTag: String? = null
        val fakeClient = object : AppUpdateClient {
            override suspend fun checkForUpdate(installedVersionCode: Int, force: Boolean): UpdateCheckResult =
                UpdateCheckResult.UpdateAvailable(release)

            override suspend fun downloadApk(
                release: AppReleaseInfo,
                onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
            ): File {
                onProgress(3L, 3L)
                return apkFile
            }

            override fun isSnoozed(tagName: String): Boolean = snoozedTag == tagName
            override fun snooze(tagName: String) { snoozedTag = tagName }
        }

        var permissionGranted = false
        var settingsOpened = 0
        var launchedCount = 0

        val vm = AppUpdateViewModel(
            client = fakeClient,
            installedVersionCode = 3001,
            installedVersionName = "0.3.0",
            installLauncher = {
                if (!permissionGranted) InstallPrepResult.NeedsUnknownSourcesPermission
                else {
                    launchedCount++
                    InstallPrepResult.Launched
                }
            },
            canInstallChecker = { permissionGranted },
            openPermissionSettings = { settingsOpened++ },
        )

        vm.checkOnStartup()
        advanceUntilIdle()
        assertTrue(vm.state.value.showDialog)
        assertEquals("0.4.0", vm.state.value.availableRelease?.versionName)

        vm.dismissDialog()
        assertFalse(vm.state.value.showDialog)
        assertEquals("v0.4.0", snoozedTag)
        // Profile screen still sees availableRelease even after snoozing dialog.
        assertNotNull(vm.state.value.availableRelease)

        // Start update without unknown-sources permission -> pauses and opens settings.
        vm.startUpdate()
        advanceUntilIdle()
        assertTrue(vm.state.value.awaitingInstallPermission)
        assertEquals(1, settingsOpened)
        assertEquals(0, launchedCount)

        // User grants permission in Settings and returns to app -> installs automatically without re-downloading.
        permissionGranted = true
        vm.onHostResume()
        assertFalse(vm.state.value.awaitingInstallPermission)
        assertFalse(vm.state.value.showDialog)
        assertEquals(1, launchedCount)
    }

    @Test
    fun clientChecksOnEveryCallWithoutSixHourCooldownAndUsesEtag() = runTest {
        MockWebServer().use { server ->
            server.start()
            val v100Json = """
                {
                  "tag_name": "v1.0.0",
                  "draft": false,
                  "prerelease": false,
                  "body": "Bản 1.0.0",
                  "assets": [
                    {
                      "name": "ComNhaLaCanh-v1.0.0.apk",
                      "size": 100,
                      "browser_download_url": "${server.url("/download/ComNhaLaCanh-v1.0.0.apk")}"
                    }
                  ]
                }
            """.trimIndent()
            val v101Json = """
                {
                  "tag_name": "v1.0.1",
                  "draft": false,
                  "prerelease": false,
                  "body": "Bản 1.0.1",
                  "assets": [
                    {
                      "name": "ComNhaLaCanh-v1.0.1.apk",
                      "size": 120,
                      "browser_download_url": "${server.url("/download/ComNhaLaCanh-v1.0.1.apk")}"
                    }
                  ]
                }
            """.trimIndent()

            var nowMs = 1_000_000L
            val client = GitHubUpdateClient(
                updatesDir = tempFolder.newFolder("updates-etag"),
                preferences = InMemorySharedPreferences(),
                latestReleaseUrl = server.url("/releases/latest").toString(),
                allowTestHttp = true,
                clockMs = { nowMs },
            )

            // First check -> 200 OK with ETag.
            server.enqueue(MockResponse().setResponseCode(200).setHeader("ETag", "\"etag-v100\"").setBody(v100Json))
            val first = client.checkForUpdate(installedVersionCode = 1_000_001, force = false)
            assertTrue(first is UpdateCheckResult.UpToDate)
            val req1 = server.takeRequest()
            assertNull(req1.getHeader("If-None-Match"))

            // Second check 1 minute later (force = false) -> still hits network with If-None-Match.
            nowMs += 60_000L
            server.enqueue(MockResponse().setResponseCode(304))
            val second = client.checkForUpdate(installedVersionCode = 1_000_001, force = false)
            assertTrue(second is UpdateCheckResult.UpToDate)
            val req2 = server.takeRequest()
            assertEquals("\"etag-v100\"", req2.getHeader("If-None-Match"))

            // Third check 1 minute later -> detects new release immediately.
            nowMs += 60_000L
            server.enqueue(MockResponse().setResponseCode(200).setHeader("ETag", "\"etag-v101\"").setBody(v101Json))
            val third = client.checkForUpdate(installedVersionCode = 1_000_001, force = false)
            assertTrue(third is UpdateCheckResult.UpdateAvailable)
            assertEquals("v1.0.1", (third as UpdateCheckResult.UpdateAvailable).release.tagName)
            val req3 = server.takeRequest()
            assertEquals("\"etag-v100\"", req3.getHeader("If-None-Match"))
            assertEquals(3, server.requestCount)
        }
    }

    @Test
    fun viewModelChecksOnEveryAppOpenExceptConfigChangeAndRespectsSnoozePerVersion() = runTest {
        val v101 = AppReleaseInfo(
            tagName = "v1.0.1",
            versionName = "1.0.1",
            versionCode = 1_000_002,
            releaseNotes = "Sửa lỗi",
            apkName = "ComNhaLaCanh-v1.0.1.apk",
            apkUrl = "https://github.com/4recr-uit/ComNhaLaCanh/releases/download/v1.0.1/ComNhaLaCanh-v1.0.1.apk",
            apkSizeBytes = 10L,
            sha256Hex = null,
        )
        val v102 = v101.copy(
            tagName = "v1.0.2",
            versionName = "1.0.2",
            versionCode = 1_000_003,
            apkName = "ComNhaLaCanh-v1.0.2.apk",
            apkUrl = "https://github.com/4recr-uit/ComNhaLaCanh/releases/download/v1.0.2/ComNhaLaCanh-v1.0.2.apk",
        )
        var currentRelease: AppReleaseInfo? = v101
        var checkCalls = 0
        var snoozedTag: String? = null
        val fakeClient = object : AppUpdateClient {
            override suspend fun checkForUpdate(installedVersionCode: Int, force: Boolean): UpdateCheckResult {
                checkCalls++
                return currentRelease?.let(UpdateCheckResult::UpdateAvailable) ?: UpdateCheckResult.UpToDate
            }

            override suspend fun downloadApk(
                release: AppReleaseInfo,
                onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
            ): File = error("unused")

            override fun isSnoozed(tagName: String): Boolean = snoozedTag == tagName
            override fun snooze(tagName: String) { snoozedTag = tagName }
        }

        val vm = AppUpdateViewModel(
            client = fakeClient,
            installedVersionCode = 1_000_001,
            installedVersionName = "1.0.0",
            installLauncher = { InstallPrepResult.Launched },
            canInstallChecker = { true },
            openPermissionSettings = {},
        )

        // First open detects v1.0.1 and shows dialog.
        vm.checkOnStartup()
        advanceUntilIdle()
        assertEquals(1, checkCalls)
        assertTrue(vm.state.value.showDialog)

        // User taps "Để sau" for v1.0.1.
        vm.dismissDialog()
        assertFalse(vm.state.value.showDialog)
        assertEquals("v1.0.1", snoozedTag)

        // Duplicate call while already in foreground does not re-check.
        vm.checkOnStartup()
        advanceUntilIdle()
        assertEquals(1, checkCalls)

        // Configuration change (rotation) does not trigger a new open check.
        vm.onAppBackground(isChangingConfigurations = true)
        vm.checkOnStartup()
        advanceUntilIdle()
        assertEquals(1, checkCalls)

        // Returning from background checks again, but keeps dialog hidden for snoozed v1.0.1.
        vm.onAppBackground(isChangingConfigurations = false)
        vm.checkOnStartup()
        advanceUntilIdle()
        assertEquals(2, checkCalls)
        assertFalse(vm.state.value.showDialog)
        assertEquals("v1.0.1", vm.state.value.availableRelease?.tagName)

        // Next open when a newer release v1.0.2 is published shows dialog immediately.
        currentRelease = v102
        vm.onAppBackground(isChangingConfigurations = false)
        vm.checkOnStartup()
        advanceUntilIdle()
        assertEquals(3, checkCalls)
        assertTrue(vm.state.value.showDialog)
        assertEquals("v1.0.2", vm.state.value.availableRelease?.tagName)
    }

    private class InMemorySharedPreferences : SharedPreferences {
        private val data = mutableMapOf<String, Any?>()

        override fun getAll(): MutableMap<String, *> = data.toMutableMap()
        override fun getString(key: String?, defValue: String?): String? = data[key] as? String ?: defValue
        @Suppress("UNCHECKED_CAST")
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
            (data[key] as? Set<String>)?.toMutableSet() ?: defValues
        override fun getInt(key: String?, defValue: Int): Int = data[key] as? Int ?: defValue
        override fun getLong(key: String?, defValue: Long): Long = data[key] as? Long ?: defValue
        override fun getFloat(key: String?, defValue: Float): Float = data[key] as? Float ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean): Boolean = data[key] as? Boolean ?: defValue
        override fun contains(key: String?): Boolean = data.containsKey(key)
        override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
            private val pending = mutableMapOf<String, Any?>()
            private var clearAll = false

            override fun putString(key: String?, value: String?) = apply { if (key != null) pending[key] = value }
            override fun putStringSet(key: String?, values: MutableSet<String>?) = apply {
                if (key != null) pending[key] = values?.toSet()
            }
            override fun putInt(key: String?, value: Int) = apply { if (key != null) pending[key] = value }
            override fun putLong(key: String?, value: Long) = apply { if (key != null) pending[key] = value }
            override fun putFloat(key: String?, value: Float) = apply { if (key != null) pending[key] = value }
            override fun putBoolean(key: String?, value: Boolean) = apply { if (key != null) pending[key] = value }
            override fun remove(key: String?) = apply { if (key != null) pending[key] = null }
            override fun clear() = apply { clearAll = true }
            override fun commit(): Boolean {
                apply()
                return true
            }
            override fun apply() {
                if (clearAll) data.clear()
                for ((k, v) in pending) {
                    if (v == null) data.remove(k) else data[k] = v
                }
            }
        }
        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
    }
}
