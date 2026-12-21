package com.example.comnhalacanh.ui.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.comnhalacanh.R
import com.example.comnhalacanh.ui.theme.BackgroundCream
import com.example.comnhalacanh.ui.theme.BrandTerracotta
import com.example.comnhalacanh.ui.theme.SurfaceBeige
import com.example.comnhalacanh.ui.theme.TextCocoa
import com.example.comnhalacanh.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.roundToInt

internal fun formatMegabytes(bytes: Long): String =
    String.format(Locale.US, "%.1f MB", bytes.coerceAtLeast(0L) / (1024.0 * 1024.0))

@Composable
fun AppUpdateDialog(
    state: AppUpdateUiState,
    onConfirmUpdate: () -> Unit,
    onDismiss: () -> Unit,
    onCancelDownload: () -> Unit,
    onOpenPermissionSettings: () -> Unit,
) {
    val release = state.availableRelease ?: return
    AlertDialog(
        onDismissRequest = { if (!state.downloading) onDismiss() },
        containerColor = BackgroundCream,
        titleContentColor = TextCocoa,
        textContentColor = TextCocoa,
        modifier = Modifier.testTag("update_dialog"),
        title = {
            Text(
                text = stringResource(R.string.update_dialog_title, release.versionName),
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(
                        R.string.update_dialog_meta,
                        state.installedVersionName,
                        formatMegabytes(release.apkSizeBytes),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )

                if (release.releaseNotes.isNotBlank()) {
                    Surface(
                        color = SurfaceBeige,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = release.releaseNotes,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextCocoa,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                if (state.downloading) {
                    val fraction = state.progressFraction
                    if (fraction != null) {
                        LinearProgressIndicator(
                            progress = { fraction },
                            color = BrandTerracotta,
                            trackColor = SurfaceBeige,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        val percent = (fraction * 100f).roundToInt()
                        Text(
                            text = stringResource(
                                R.string.update_downloading_progress,
                                percent,
                                formatMegabytes(state.downloadedBytes),
                                formatMegabytes(state.totalBytes),
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                        )
                    } else {
                        LinearProgressIndicator(
                            color = BrandTerracotta,
                            trackColor = SurfaceBeige,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = stringResource(R.string.update_downloading_indeterminate),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                        )
                    }
                } else if (state.awaitingInstallPermission) {
                    Text(
                        text = stringResource(R.string.update_install_permission_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = BrandTerracotta,
                    )
                }

                if (state.statusMessage != null && state.isError) {
                    Text(
                        text = state.statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            if (!state.downloading) {
                val actionLabel = when {
                    state.awaitingInstallPermission -> stringResource(R.string.update_open_permission)
                    state.readyApkFile != null -> stringResource(R.string.update_install_now)
                    else -> stringResource(R.string.update_now)
                }
                val action = if (state.awaitingInstallPermission) onOpenPermissionSettings else onConfirmUpdate
                TextButton(
                    onClick = action,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("update_confirm"),
                ) {
                    Text(actionLabel, color = BrandTerracotta, style = MaterialTheme.typography.labelLarge)
                }
            }
        },
        dismissButton = {
            if (state.downloading) {
                TextButton(
                    onClick = onCancelDownload,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("update_cancel"),
                ) {
                    Text(stringResource(R.string.update_cancel_download), color = TextSecondary)
                }
            } else {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("update_later"),
                ) {
                    Text(stringResource(R.string.update_later), color = TextSecondary)
                }
            }
        },
    )
}
