package com.example.comnhalacanh.ui.profile

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.comnhalacanh.R
import com.example.comnhalacanh.ui.components.BrandPrimaryButton
import com.example.comnhalacanh.ui.theme.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    tastes: TastePreferences,
    savedCount: Int,
    listState: LazyListState,
    onEditTaste: () -> Unit,
    onNotebook: () -> Unit,
    onSignIn: () -> Unit,
    user: com.example.comnhalacanh.data.auth.AuthUser? = null,
    onLogout: () -> Unit = {},
    sessionMessage: String? = null,
) {
    LazyColumn(
        state = listState, modifier = Modifier.widthIn(max = 680.dp).fillMaxSize().testTag("profile_list"),
        contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item("heading") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.profile_eyebrow), color = BrandTerracotta, style = MaterialTheme.typography.labelSmall)
                Text(stringResource(R.string.profile_title), style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })
                Text(stringResource(R.string.profile_subtitle), color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
            }
        }
        item("guest") {
            Surface(color = OrganicPeach, shape = MaterialTheme.shapes.extraLarge) {
                Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Surface(color = BackgroundCream, shape = CircleShape, modifier = Modifier.size(64.dp)) {
                            Icon(painterResource(R.drawable.ic_person), null, tint = BrandTerracotta, modifier = Modifier.padding(16.dp))
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(user?.displayName ?: stringResource(R.string.profile_guest_title), style = MaterialTheme.typography.titleSmall)
                            Text(user?.email ?: stringResource(R.string.profile_guest_badge), color = TextSecondary, style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.testTag(if (user == null) "profile_guest" else "profile_user"))
                        }
                    }
                    Text(stringResource(if (user == null) R.string.profile_account_note else R.string.profile_signed_in_note), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    if (sessionMessage != null) Text(sessionMessage, color = MaterialTheme.colorScheme.error)
                    if (user == null) BrandPrimaryButton(stringResource(R.string.profile_sign_in), onSignIn, modifier = Modifier.testTag("profile_sign_in"), trailingIcon = null)
                    else OutlinedButton(onClick = onLogout, modifier = Modifier.fillMaxWidth().testTag("profile_logout")) { Text(stringResource(R.string.profile_logout)) }
                }
            }
        }
        item("notebook") {
            Surface(onClick = onNotebook, shape = MaterialTheme.shapes.large, color = OrganicOlive, modifier = Modifier.testTag("profile_notebook")) {
                Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Icon(painterResource(R.drawable.ic_book), null, modifier = Modifier.size(28.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(stringResource(R.string.profile_notebook_title), style = MaterialTheme.typography.titleSmall)
                        Text(
                            if (savedCount == 0) stringResource(R.string.profile_notebook_empty) else pluralStringResource(R.plurals.profile_saved_count, savedCount, savedCount),
                            style = MaterialTheme.typography.bodyMedium, color = TextSecondary, modifier = Modifier.testTag("profile_saved_count"),
                        )
                    }
                    Icon(painterResource(R.drawable.ic_arrow_right), null, modifier = Modifier.size(20.dp))
                }
            }
        }
        item("taste") {
            Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.large, border = androidx.compose.foundation.BorderStroke(1.dp, DecorativeOutline)) {
                Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(painterResource(R.drawable.ic_leaf), null, tint = BrandTerracotta, modifier = Modifier.size(28.dp))
                    Text(stringResource(R.string.profile_taste_title), style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
                    if (tastes.isEmpty) {
                        Text(stringResource(R.string.profile_taste_empty), style = MaterialTheme.typography.bodyMedium, color = TextSecondary, modifier = Modifier.testTag("profile_taste_empty"))
                    } else {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.testTag("profile_taste_summary")) {
                            tastes.summaryLabels.forEach { label ->
                                Surface(color = SurfaceBeige, shape = MaterialTheme.shapes.medium) {
                                    Text(stringResource(label), modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                    OutlinedButton(onClick = onEditTaste, modifier = Modifier.fillMaxWidth().testTag("profile_edit_taste"), contentPadding = PaddingValues(12.dp)) {
                        Text(stringResource(R.string.profile_taste_edit), style = MaterialTheme.typography.labelMedium)
                    }
                    Text(stringResource(R.string.profile_taste_note), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
            }
        }
        item("about") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Image(painterResource(R.drawable.logo), null, modifier = Modifier.size(64.dp).clip(CircleShape))
                Text(stringResource(R.string.profile_about), style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
                Text(stringResource(R.string.profile_about_body), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                HorizontalDivider(color = DecorativeOutline)
                Text(stringResource(R.string.profile_demo_title), style = MaterialTheme.typography.labelMedium)
                Text(stringResource(R.string.profile_local_notice), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun ProfilePreview() {
    ComNhaLaCanhTheme { Surface(color = BackgroundCream) { ProfileScreen(TastePreferences(), 2, rememberLazyListState(), {}, {}, {}) } }
}
