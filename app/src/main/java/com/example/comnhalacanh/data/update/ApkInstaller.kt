package com.example.comnhalacanh.data.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import java.io.File
import java.security.MessageDigest

sealed interface InstallPrepResult {
    data object Launched : InstallPrepResult
    data object NeedsUnknownSourcesPermission : InstallPrepResult
    data class IncompatibleOrInvalid(val message: String) : InstallPrepResult
}

object ApkInstaller {
    fun canRequestInstall(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

    fun openUnknownSourcesSettings(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val specific = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            "package:${context.packageName}".toUri(),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(specific) }.onFailure {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }

    fun verifyAndLaunchInstall(context: Context, apkFile: File): InstallPrepResult {
        if (!apkFile.isFile) {
            return InstallPrepResult.IncompatibleOrInvalid("Không tìm thấy tệp APK đã tải. Vui lòng tải lại.")
        }
        verifyArchiveCompatibility(context, apkFile)?.let { problem ->
            return InstallPrepResult.IncompatibleOrInvalid(problem)
        }
        if (!canRequestInstall(context)) {
            return InstallPrepResult.NeedsUnknownSourcesPermission
        }
        return runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            InstallPrepResult.Launched
        }.getOrElse {
            InstallPrepResult.IncompatibleOrInvalid("Không thể mở trình cài đặt của hệ thống Android.")
        }
    }

    private fun verifyArchiveCompatibility(context: Context, apkFile: File): String? {
        val pm = context.packageManager
        val archiveInfo = getArchivePackageInfo(pm, apkFile.absolutePath)
        if (archiveInfo == null) {
            apkFile.delete()
            return "Tệp APK tải về bị lỗi hoặc không hợp lệ."
        }
        if (archiveInfo.packageName != context.packageName) {
            apkFile.delete()
            return "Tệp APK không đúng gói ứng dụng Cơm Nhà Lá Cành."
        }
        val installedDigests = runCatching { getInstalledCertDigests(pm, context.packageName) }.getOrDefault(emptySet())
        val archiveDigests = extractCertDigests(archiveInfo)
        if (installedDigests.isNotEmpty() && archiveDigests.isNotEmpty() && (installedDigests intersect archiveDigests).isEmpty()) {
            return "Bản đang cài được ký bằng khóa phát triển (Android Studio), không thể cài đè trực tiếp. Hãy gỡ bản cũ trước khi cài bản phát hành."
        }
        return null
    }

    @Suppress("DEPRECATION")
    private fun getArchivePackageInfo(pm: PackageManager, path: String): PackageInfo? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val info = pm.getPackageArchiveInfo(
                path,
                PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong()),
            )
            if (info?.signingInfo != null) return info
            return pm.getPackageArchiveInfo(
                path,
                PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNATURES.toLong()),
            ) ?: info
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = pm.getPackageArchiveInfo(path, PackageManager.GET_SIGNING_CERTIFICATES)
            if (info?.signingInfo != null) return info
            return pm.getPackageArchiveInfo(path, PackageManager.GET_SIGNATURES) ?: info
        }
        return pm.getPackageArchiveInfo(path, PackageManager.GET_SIGNATURES)
    }

    @Suppress("DEPRECATION")
    private fun getInstalledCertDigests(pm: PackageManager, packageName: String): Set<String> {
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(
                packageName,
                PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong()),
            )
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pm.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
        } else {
            pm.getPackageInfo(packageName, PackageManager.GET_SIGNATURES)
        }
        return extractCertDigests(info)
    }

    @Suppress("DEPRECATION")
    private fun extractCertDigests(info: PackageInfo): Set<String> {
        val signatures: Array<Signature> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signing = info.signingInfo
            when {
                signing == null -> info.signatures
                signing.hasMultipleSigners() -> signing.apkContentsSigners
                else -> signing.signingCertificateHistory ?: signing.apkContentsSigners
            }
        } else {
            info.signatures
        } ?: return emptySet()

        return signatures.mapTo(mutableSetOf()) { sig ->
            MessageDigest.getInstance("SHA-256").digest(sig.toByteArray())
                .joinToString("") { "%02x".format(it) }
        }
    }
}
