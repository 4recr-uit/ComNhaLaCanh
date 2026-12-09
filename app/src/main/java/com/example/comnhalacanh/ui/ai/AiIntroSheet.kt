package com.example.comnhalacanh.ui.ai

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.comnhalacanh.R
import com.example.comnhalacanh.ui.components.BrandPrimaryButton
import com.example.comnhalacanh.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiIntroSheet(onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = BackgroundCream,
    ) {
        Column(Modifier.fillMaxWidth().testTag("ai_intro")) {
            Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.ai_title), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f).semantics { heading() })
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_ai")) {
                    Icon(painterResource(R.drawable.ic_close), stringResource(R.string.ai_close))
                }
            }
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Surface(color = OrganicPeach, shape = MaterialTheme.shapes.extraLarge) {
                    Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(painterResource(R.drawable.ic_sparkles), null, tint = BrandTerracotta, modifier = Modifier.size(36.dp))
                        Text(stringResource(R.string.ai_headline), style = MaterialTheme.typography.headlineSmall)
                        Text(stringResource(R.string.ai_description), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                }
                Text(stringResource(R.string.ai_planned), style = MaterialTheme.typography.titleSmall)
                listOf(
                    R.string.ai_ingredients_title to R.string.ai_ingredients_body,
                    R.string.ai_taste_title to R.string.ai_taste_body,
                    R.string.ai_cooking_title to R.string.ai_cooking_body,
                ).forEach { (title, body) ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(title), style = MaterialTheme.typography.labelLarge)
                        Text(stringResource(body), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                }
                Text(stringResource(R.string.ai_preview_notice), style = MaterialTheme.typography.bodyMedium, color = BrandTerracotta, modifier = Modifier.testTag("ai_preview_notice"))
            }
            BrandPrimaryButton(
                stringResource(R.string.ai_continue), onDismiss,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp).testTag("ai_continue"),
                trailingIcon = null,
            )
        }
    }
}
