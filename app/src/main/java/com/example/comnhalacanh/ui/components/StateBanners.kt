package com.example.comnhalacanh.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.comnhalacanh.R
import com.example.comnhalacanh.ui.theme.BrandTerracotta
import com.example.comnhalacanh.ui.theme.OrganicOlive
import com.example.comnhalacanh.ui.theme.OrganicPeach
import com.example.comnhalacanh.ui.theme.TextSecondary

@Composable
fun InlineLoadingCard(
    message: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = OrganicPeach,
        shape = MaterialTheme.shapes.large,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = BrandTerracotta,
            )
            Text(message, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        }
    }
}

@Composable
fun InlineErrorCard(
    message: String,
    onRetry: (() -> Unit)?,
    modifier: Modifier = Modifier,
    retryTag: String = "retry_button",
) {
    Surface(
        color = OrganicPeach,
        shape = MaterialTheme.shapes.large,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(message, style = MaterialTheme.typography.bodyMedium)
            if (onRetry != null) {
                OutlinedButton(
                    onClick = onRetry,
                    modifier = Modifier.testTag(retryTag),
                ) {
                    Text(stringResource(R.string.common_retry))
                }
            }
        }
    }
}

@Composable
fun CacheNoticeBanner(
    modifier: Modifier = Modifier,
) {
    Surface(
        color = OrganicOlive,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier.fillMaxWidth().testTag("cache_notice_banner"),
    ) {
        Text(
            text = stringResource(R.string.common_cached_notice),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        )
    }
}
