package com.example.comnhalacanh.data.update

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
}
