package com.example.comnhalacanh.ui.update

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.comnhalacanh.BuildConfig
import com.example.comnhalacanh.data.update.ApkInstaller
import com.example.comnhalacanh.data.update.AppReleaseInfo
import com.example.comnhalacanh.data.update.AppUpdateClient
import com.example.comnhalacanh.data.update.GitHubUpdateClient
import com.example.comnhalacanh.data.update.InstallPrepResult
import com.example.comnhalacanh.data.update.UpdateCheckResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class AppUpdateUiState(
    val installedVersionName: String = BuildConfig.VERSION_NAME,
    val checking: Boolean = false,
    val availableRelease: AppReleaseInfo? = null,
    val showDialog: Boolean = false,
    val downloading: Boolean = false,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val readyApkFile: File? = null,
    val awaitingInstallPermission: Boolean = false,
    val statusMessage: String? = null,
    val isError: Boolean = false,
) {
    val progressFraction: Float?
        get() = if (downloading && totalBytes > 0L) {
            (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        } else null
}

class AppUpdateViewModel(
    private val client: AppUpdateClient,
    private val installedVersionCode: Int = BuildConfig.VERSION_CODE,
    private val installedVersionName: String = BuildConfig.VERSION_NAME,
    private val installLauncher: (File) -> InstallPrepResult,
    private val canInstallChecker: () -> Boolean,
    private val openPermissionSettings: () -> Unit,
) : ViewModel() {

    private val _state = MutableStateFlow(AppUpdateUiState(installedVersionName = installedVersionName))
    val state: StateFlow<AppUpdateUiState> = _state.asStateFlow()

    private var pendingOpenCheck = true
    private var suppressNextBackgroundReset = false
    private var autoCheckJob: Job? = null
    private var downloadJob: Job? = null

    fun checkOnStartup() {
        if (!pendingOpenCheck) return
        pendingOpenCheck = false
        if (
            autoCheckJob?.isActive == true ||
            _state.value.checking ||
            _state.value.downloading ||
            _state.value.awaitingInstallPermission
        ) {
            return
        }
        autoCheckJob = viewModelScope.launch {
            when (val result = client.checkForUpdate(installedVersionCode, force = false)) {
                is UpdateCheckResult.UpdateAvailable -> {
                    val release = result.release
                    val prompt = !client.isSnoozed(release.tagName)
                    _state.update { current ->
                        current.copy(
                            availableRelease = release,
                            showDialog = current.showDialog || prompt,
                            readyApkFile = current.readyApkFile?.takeIf { it.name == release.apkName && it.isFile },
                        )
                    }
                }
                UpdateCheckResult.UpToDate -> {
                    _state.update { current ->
                        if (current.downloading || current.awaitingInstallPermission) {
                            current
                        } else {
                            current.copy(
                                availableRelease = null,
                                showDialog = false,
                                readyApkFile = null,
                            )
                        }
                    }
                }
                is UpdateCheckResult.Failure -> Unit
            }
        }
    }

    fun onAppBackground(isChangingConfigurations: Boolean = false) {
        if (!isChangingConfigurations && !suppressNextBackgroundReset) {
            pendingOpenCheck = true
        }
    }

    fun checkManually() {
        if (_state.value.checking || _state.value.downloading) return
        _state.update { it.copy(checking = true, statusMessage = null, isError = false) }
        viewModelScope.launch {
            when (val result = client.checkForUpdate(installedVersionCode, force = true)) {
                is UpdateCheckResult.UpdateAvailable -> {
                    val release = result.release
                    _state.update { current ->
                        current.copy(
                            checking = false,
                            availableRelease = release,
                            showDialog = true,
                            statusMessage = null,
                            isError = false,
                            readyApkFile = current.readyApkFile?.takeIf { it.name == release.apkName && it.isFile },
                        )
                    }
                }
                UpdateCheckResult.UpToDate -> {
                    _state.update {
                        it.copy(
                            checking = false,
                            availableRelease = null,
                            showDialog = false,
                            readyApkFile = null,
                            awaitingInstallPermission = false,
                            statusMessage = "Bạn đang dùng phiên bản mới nhất (v$installedVersionName).",
                            isError = false,
                        )
                    }
                }
                is UpdateCheckResult.Failure -> {
                    _state.update {
                        it.copy(
                            checking = false,
                            statusMessage = result.message,
                            isError = true,
                        )
                    }
                }
            }
        }
    }

    fun dismissDialog() {
        val current = _state.value
        if (current.downloading) return
        current.availableRelease?.let { client.snooze(it.tagName) }
        _state.update { it.copy(showDialog = false, awaitingInstallPermission = false) }
    }

    fun startUpdate() {
        val current = _state.value
        val release = current.availableRelease ?: return
        if (current.downloading) return

        val existingFile = current.readyApkFile?.takeIf { it.isFile && it.name == release.apkName }
        if (existingFile != null) {
            triggerInstall(existingFile, promptSettingsImmediately = true)
            return
        }

        downloadJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    downloading = true,
                    downloadedBytes = 0L,
                    totalBytes = release.apkSizeBytes,
                    awaitingInstallPermission = false,
                    statusMessage = null,
                    isError = false,
                )
            }
            try {
                val apkFile = client.downloadApk(release) { downloaded, total ->
                    _state.update { state ->
                        if (!state.downloading) state
                        else state.copy(downloadedBytes = downloaded, totalBytes = total)
                    }
                }
                _state.update {
                    it.copy(
                        downloading = false,
                        readyApkFile = apkFile,
                        downloadedBytes = apkFile.length(),
                        totalBytes = apkFile.length(),
                    )
                }
                triggerInstall(apkFile, promptSettingsImmediately = true)
            } catch (cancelled: CancellationException) {
                _state.update {
                    it.copy(
                        downloading = false,
                        downloadedBytes = 0L,
                        statusMessage = null,
                        isError = false,
                    )
                }
                throw cancelled
            } catch (t: Throwable) {
                _state.update {
                    it.copy(
                        downloading = false,
                        statusMessage = t.message ?: "Tải bản cập nhật thất bại.",
                        isError = true,
                    )
                }
            }
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        _state.update {
            it.copy(
                downloading = false,
                downloadedBytes = 0L,
                statusMessage = null,
                isError = false,
            )
        }
    }

    fun openInstallPermissionSettings() {
        suppressNextBackgroundReset = true
        openPermissionSettings()
    }

    fun onHostResume() {
        suppressNextBackgroundReset = false
        val current = _state.value
        if (!current.awaitingInstallPermission || !canInstallChecker()) return
        val file = current.readyApkFile
        if (file != null && file.isFile) {
            triggerInstall(file, promptSettingsImmediately = false)
        } else {
            _state.update { it.copy(awaitingInstallPermission = false) }
        }
    }

    private fun triggerInstall(apkFile: File, promptSettingsImmediately: Boolean) {
        when (val result = installLauncher(apkFile)) {
            InstallPrepResult.Launched -> {
                suppressNextBackgroundReset = true
                _state.update {
                    it.copy(
                        awaitingInstallPermission = false,
                        showDialog = false,
                        statusMessage = null,
                        isError = false,
                    )
                }
            }
            InstallPrepResult.NeedsUnknownSourcesPermission -> {
                _state.update {
                    it.copy(
                        awaitingInstallPermission = true,
                        showDialog = true,
                        statusMessage = null,
                        isError = false,
                    )
                }
                if (promptSettingsImmediately) {
                    suppressNextBackgroundReset = true
                    openPermissionSettings()
                }
            }
            is InstallPrepResult.IncompatibleOrInvalid -> {
                _state.update {
                    it.copy(
                        awaitingInstallPermission = false,
                        readyApkFile = apkFile.takeIf(File::isFile),
                        statusMessage = result.message,
                        isError = true,
                    )
                }
            }
        }
    }

    class Factory(context: Context) : ViewModelProvider.Factory {
        private val appContext = context.applicationContext

        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val prefs = appContext.getSharedPreferences(GitHubUpdateClient.PREFS_NAME, Context.MODE_PRIVATE)
            val updatesDir = File(appContext.cacheDir, "updates")
            val client = GitHubUpdateClient(updatesDir = updatesDir, preferences = prefs)
            return AppUpdateViewModel(
                client = client,
                installLauncher = { file -> ApkInstaller.verifyAndLaunchInstall(appContext, file) },
                canInstallChecker = { ApkInstaller.canRequestInstall(appContext) },
                openPermissionSettings = { ApkInstaller.openUnknownSourcesSettings(appContext) },
            ) as T
        }
    }
}
