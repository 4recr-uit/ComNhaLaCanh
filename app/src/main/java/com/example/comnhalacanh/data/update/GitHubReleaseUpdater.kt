package com.example.comnhalacanh.data.update

import android.content.SharedPreferences
import androidx.core.content.edit
import com.example.comnhalacanh.BuildConfig
import com.example.comnhalacanh.data.remote.KitchenJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

data class AppReleaseInfo(
    val tagName: String,
    val versionName: String,
    val versionCode: Int,
    val releaseNotes: String,
    val apkName: String,
    val apkUrl: String,
    val apkSizeBytes: Long,
    val sha256Hex: String?,
)

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val release: AppReleaseInfo) : UpdateCheckResult
    data object UpToDate : UpdateCheckResult
    data class Failure(val message: String) : UpdateCheckResult
}

class UpdateDownloadException(override val message: String) : IOException(message)

interface AppUpdateClient {
    suspend fun checkForUpdate(installedVersionCode: Int, force: Boolean): UpdateCheckResult
    suspend fun downloadApk(
        release: AppReleaseInfo,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): File
    fun isSnoozed(tagName: String): Boolean
    fun snooze(tagName: String)
}

@Serializable
private data class GitHubReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val body: String? = null,
    val assets: List<GitHubAssetDto> = emptyList(),
)

@Serializable
private data class GitHubAssetDto(
    val name: String = "",
    @SerialName("browser_download_url") val browserDownloadUrl: String = "",
    val size: Long = 0L,
    val digest: String? = null,
)

object ReleaseParser {
    private val tagRegex = Regex("^v(0|[1-9][0-9]{0,3})\\.(0|[1-9][0-9]{0,2})\\.(0|[1-9][0-9]{0,2})$")
    private val safeFileNameRegex = Regex("^[A-Za-z0-9._-]+\\.apk$", RegexOption.IGNORE_CASE)
    private val sha256HexRegex = Regex("^[0-9a-f]{64}$")
    private val prLinkRegex = Regex("\\s+in\\s+https://github\\.com/[^\\s/]+/[^\\s/]+/pull/(\\d+)")
    const val MAX_APK_BYTES: Long = 200L * 1024L * 1024L
    private const val EXPECTED_DOWNLOAD_PREFIX = "https://github.com/4recr-uit/ComNhaLaCanh/releases/download/"

    /** Matches `.github/workflows/android-release.yml` versionCode formula. */
    fun parseTagVersion(tagName: String): Pair<String, Int>? {
        val match = tagRegex.matchEntire(tagName.trim()) ?: return null
        val major = match.groupValues[1].toLong()
        val minor = match.groupValues[2].toLong()
        val patch = match.groupValues[3].toLong()
        val code = major * 1_000_000L + minor * 1_000L + patch + 1L
        if (code > 2_100_000_000L) return null
        return "$major.$minor.$patch" to code.toInt()
    }

    fun parseRelease(rawJson: String, allowTestHttp: Boolean = false): AppReleaseInfo? {
        val dto = runCatching { KitchenJson.decodeFromString<GitHubReleaseDto>(rawJson) }.getOrNull() ?: return null
        if (dto.draft || dto.prerelease) return null
        val (versionName, versionCode) = parseTagVersion(dto.tagName) ?: return null
        val expectedName = "ComNhaLaCanh-${dto.tagName}.apk"
        val asset = dto.assets.firstOrNull { it.name == expectedName }
            ?: dto.assets.firstOrNull { safeFileNameRegex.matches(it.name) }
            ?: return null
        if (!safeFileNameRegex.matches(asset.name)) return null
        if (asset.size !in 1L..MAX_APK_BYTES) return null
        if (!allowTestHttp && !asset.browserDownloadUrl.startsWith(EXPECTED_DOWNLOAD_PREFIX)) return null
        if (allowTestHttp && !asset.browserDownloadUrl.startsWith("http://") && !asset.browserDownloadUrl.startsWith("https://")) {
            return null
        }

        val sha256 = asset.digest?.trim()?.takeIf { it.isNotEmpty() }?.let { rawDigest ->
            if (!rawDigest.startsWith("sha256:", ignoreCase = true)) return null
            val hex = rawDigest.substring(7).lowercase()
            if (!sha256HexRegex.matches(hex)) return null
            hex
        }

        return AppReleaseInfo(
            tagName = dto.tagName,
            versionName = versionName,
            versionCode = versionCode,
            releaseNotes = cleanReleaseNotes(dto.body),
            apkName = asset.name,
            apkUrl = asset.browserDownloadUrl,
            apkSizeBytes = asset.size,
            sha256Hex = sha256,
        )
    }

    internal fun cleanReleaseNotes(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return raw.lineSequence()
            .map { it.trim() }
            .filterNot { it.startsWith("**Full Changelog**:") || it.startsWith("## What's Changed") }
            .map { line -> prLinkRegex.replace(line, " (#$1)") }
            .filter { it.isNotEmpty() }
            .take(8)
            .joinToString("\n")
    }
}

class GitHubUpdateClient(
    private val updatesDir: File,
    private val preferences: SharedPreferences? = null,
    private val latestReleaseUrl: String = DEFAULT_LATEST_RELEASE_URL,
    private val installedVersionName: String = BuildConfig.VERSION_NAME,
    private val allowTestHttp: Boolean = false,
    private val clockMs: () -> Long = System::currentTimeMillis,
    httpClient: OkHttpClient? = null,
) : AppUpdateClient {

    private val apiClient: OkHttpClient = (httpClient ?: defaultBaseClient())
        .newBuilder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .callTimeout(25, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(true)
        .build()

    private val downloadClient: OkHttpClient = (httpClient ?: defaultBaseClient())
        .newBuilder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        // GitHub redirects release downloads to a signed asset URL.
        .followRedirects(true)
        .followSslRedirects(false)
        .addNetworkInterceptor { chain ->
            val url = chain.request().url
            if (!allowTestHttp) {
                val trustedHost = url.host == "github.com" || url.host.endsWith(".githubusercontent.com")
                if (!url.isHttps || !trustedHost) {
                    throw UpdateDownloadException("Nguồn tải bản cập nhật không hợp lệ.")
                }
            }
            chain.proceed(chain.request())
        }
        .build()

    override fun isSnoozed(tagName: String): Boolean {
        val prefs = preferences ?: return false
        val snoozedTag = prefs.getString(KEY_SNOOZED_TAG, null) ?: return false
        val snoozedAt = prefs.getLong(KEY_SNOOZED_AT, 0L)
        return snoozedTag == tagName && (clockMs() - snoozedAt) in 0L until SNOOZE_DURATION_MS
    }

    override fun snooze(tagName: String) {
        preferences?.edit {
            putString(KEY_SNOOZED_TAG, tagName)
            putLong(KEY_SNOOZED_AT, clockMs())
        }
    }

    override suspend fun checkForUpdate(installedVersionCode: Int, force: Boolean): UpdateCheckResult =
        withContext(Dispatchers.IO) {
            val now = clockMs()
            val cachedJson = preferences?.getString(KEY_CACHED_JSON, null)
            val lastCheck = preferences?.getLong(KEY_LAST_CHECK_AT, 0L) ?: 0L
            if (!force && cachedJson != null && (now - lastCheck) in 0L until AUTO_CHECK_INTERVAL_MS) {
                return@withContext evaluateJson(cachedJson, installedVersionCode)
            }

            val etag = preferences?.getString(KEY_ETAG, null)?.takeIf { cachedJson != null }
            val request = Request.Builder()
                .url(latestReleaseUrl)
                .header("Accept", "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .header("User-Agent", "ComNhaLaCanh-Android/$installedVersionName")
                .apply { if (etag != null) header("If-None-Match", etag) }
                .get()
                .build()

            val response = try {
                apiClient.newCall(request).execute()
            } catch (_: IOException) {
                return@withContext UpdateCheckResult.Failure("Không thể kết nối tới GitHub để kiểm tra bản cập nhật.")
            }

            response.use { resp ->
                when (resp.code) {
                    200 -> {
                        val body = runCatching { resp.body?.string().orEmpty() }.getOrDefault("")
                        if (body.isBlank()) {
                            return@withContext UpdateCheckResult.Failure("Phản hồi bản cập nhật từ GitHub bị trống.")
                        }
                        preferences?.edit {
                            putLong(KEY_LAST_CHECK_AT, now)
                            putString(KEY_CACHED_JSON, body)
                            resp.header("ETag")?.let { putString(KEY_ETAG, it) }
                        }
                        evaluateJson(body, installedVersionCode)
                    }
                    304 -> {
                        preferences?.edit { putLong(KEY_LAST_CHECK_AT, now) }
                        if (cachedJson != null) {
                            evaluateJson(cachedJson, installedVersionCode)
                        } else {
                            UpdateCheckResult.Failure("Không đọc được thông tin phiên bản đã lưu.")
                        }
                    }
                    404 -> {
                        clearDirectory(updatesDir, keepName = null)
                        UpdateCheckResult.UpToDate
                    }
                    403, 429 -> UpdateCheckResult.Failure("Đã vượt giới hạn kiểm tra từ GitHub. Vui lòng thử lại sau ít phút.")
                    else -> UpdateCheckResult.Failure("Không thể kiểm tra bản cập nhật lúc này (HTTP ${resp.code}).")
                }
            }
        }

    private fun evaluateJson(rawJson: String, installedVersionCode: Int): UpdateCheckResult {
        val release = ReleaseParser.parseRelease(rawJson, allowTestHttp = allowTestHttp)
            ?: return UpdateCheckResult.Failure("Dữ liệu bản phát hành trên GitHub không hợp lệ.")
        return if (release.versionCode > installedVersionCode) {
            UpdateCheckResult.UpdateAvailable(release)
        } else {
            clearDirectory(updatesDir, keepName = null)
            UpdateCheckResult.UpToDate
        }
    }

    override suspend fun downloadApk(
        release: AppReleaseInfo,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        if (!allowTestHttp && !release.apkUrl.startsWith("https://github.com/4recr-uit/ComNhaLaCanh/releases/download/")) {
            throw UpdateDownloadException("Liên kết tải APK không thuộc kho lưu trữ chính thức.")
        }
        if (!updatesDir.exists() && !updatesDir.mkdirs()) {
            throw UpdateDownloadException("Không thể tạo thư mục lưu bản cập nhật.")
        }
        clearDirectory(updatesDir, keepName = release.apkName)

        val targetFile = File(updatesDir, release.apkName)
        if (targetFile.isFile && isVerifiedFile(targetFile, release)) {
            onProgress(targetFile.length(), targetFile.length())
            return@withContext targetFile
        }
        targetFile.delete()

        val partFile = File(updatesDir, "${release.apkName}.part")
        partFile.delete()

        val request = Request.Builder()
            .url(release.apkUrl)
            .header("Accept", "application/octet-stream")
            .header("User-Agent", "ComNhaLaCanh-Android/$installedVersionName")
            .get()
            .build()

        try {
            downloadClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw UpdateDownloadException("Tải bản cập nhật thất bại (HTTP ${resp.code}).")
                }
                val body = resp.body ?: throw UpdateDownloadException("Không nhận được dữ liệu tệp APK.")
                val expectedTotal = if (release.apkSizeBytes > 0L) {
                    release.apkSizeBytes
                } else {
                    body.contentLength().coerceAtLeast(0L)
                }
                if (expectedTotal > ReleaseParser.MAX_APK_BYTES) {
                    throw UpdateDownloadException("Kích thước tệp cập nhật vượt quá giới hạn an toàn.")
                }

                val digest = MessageDigest.getInstance("SHA-256")
                var downloaded = 0L
                var lastEmitMs = 0L
                onProgress(0L, expectedTotal)

                body.byteStream().use { input ->
                    FileOutputStream(partFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            coroutineContext.ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            downloaded += read
                            if (downloaded > ReleaseParser.MAX_APK_BYTES) {
                                throw UpdateDownloadException("Kích thước tệp cập nhật vượt quá giới hạn an toàn.")
                            }
                            digest.update(buffer, 0, read)
                            output.write(buffer, 0, read)

                            val now = clockMs()
                            if (now - lastEmitMs >= 50L) {
                                lastEmitMs = now
                                onProgress(downloaded, expectedTotal)
                            }
                        }
                        output.fd.sync()
                    }
                }

                if (release.apkSizeBytes > 0L && downloaded != release.apkSizeBytes) {
                    throw UpdateDownloadException("Tệp APK tải về chưa đầy đủ. Vui lòng thử lại.")
                }
                val actualSha256 = digest.digest().toHexLower()
                if (release.sha256Hex != null && actualSha256 != release.sha256Hex) {
                    throw UpdateDownloadException("Tệp APK không khớp mã kiểm tra SHA-256.")
                }

                if (!partFile.renameTo(targetFile)) {
                    partFile.copyTo(targetFile, overwrite = true)
                    partFile.delete()
                }
                onProgress(downloaded, expectedTotal.takeIf { it > 0L } ?: downloaded)
                targetFile
            }
        } catch (t: Throwable) {
            partFile.delete()
            if (t is UpdateDownloadException) throw t
            if (t is IOException) throw UpdateDownloadException("Mất kết nối trong khi tải bản cập nhật.")
            throw t
        }
    }

    private fun isVerifiedFile(file: File, release: AppReleaseInfo): Boolean {
        if (release.apkSizeBytes > 0L && file.length() != release.apkSizeBytes) return false
        val expectedSha = release.sha256Hex ?: return false
        return runCatching { sha256File(file) == expectedSha }.getOrDefault(false)
    }

    private fun clearDirectory(dir: File, keepName: String?) {
        val children = dir.listFiles() ?: return
        for (child in children) {
            if (keepName == null || child.name != keepName) {
                child.delete()
            }
        }
    }

    companion object {
        const val PREFS_NAME = "app_update_prefs"
        const val DEFAULT_LATEST_RELEASE_URL = "https://api.github.com/repos/4recr-uit/ComNhaLaCanh/releases/latest"
        private const val AUTO_CHECK_INTERVAL_MS = 6L * 60L * 60L * 1000L
        private const val SNOOZE_DURATION_MS = 24L * 60L * 60L * 1000L
        private const val KEY_ETAG = "latest_etag"
        private const val KEY_CACHED_JSON = "latest_release_json"
        private const val KEY_LAST_CHECK_AT = "last_check_at_ms"
        private const val KEY_SNOOZED_TAG = "snoozed_tag"
        private const val KEY_SNOOZED_AT = "snoozed_at_ms"

        private fun defaultBaseClient(): OkHttpClient = OkHttpClient.Builder().build()

        internal fun sha256File(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read == -1) break
                    digest.update(buffer, 0, read)
                }
            }
            return digest.digest().toHexLower()
        }

        private fun ByteArray.toHexLower(): String = buildString(size * 2) {
            for (b in this@toHexLower) {
                val v = b.toInt() and 0xFF
                append("0123456789abcdef"[v ushr 4])
                append("0123456789abcdef"[v and 0x0F])
            }
        }
    }
}
