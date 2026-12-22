package com.example.comnhalacanh.ui.home

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.comnhalacanh.R
import com.example.comnhalacanh.ui.theme.*

internal enum class MainTab(@param:StringRes val label: Int, @param:DrawableRes val icon: Int) {
    Home(R.string.nav_home, R.drawable.ic_home),
    Discover(R.string.nav_discover, R.drawable.ic_search),
    Notebook(R.string.nav_notebook, R.drawable.ic_book),
    Profile(R.string.nav_profile, R.drawable.ic_person),
}

/** Four destinations and a central assistant action. AI has its own active state; the previous tab remains the Back destination. */
@Composable
internal fun MainBottomBar(selectedTab: MainTab, onSelect: (MainTab) -> Unit, onOpenAi: () -> Unit, aiSelected: Boolean = false) {
    Surface(color = BackgroundCream, shadowElevation = 6.dp) {
        Row(
            Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                .padding(horizontal = 4.dp, vertical = 8.dp).testTag("main_bottom_bar"),
            verticalAlignment = Alignment.Bottom,
        ) {
            MainTab.entries.forEachIndexed { index, item ->
                if (index == 2) {
                    Column(Modifier.widthIn(min = 48.dp, max = 56.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Surface(
                            onClick = onOpenAi,
                            shape = CircleShape, color = if (aiSelected) TextCocoa else BrandTerracotta, contentColor = BackgroundCream,
                            shadowElevation = 1.dp,
                            modifier = Modifier.size(48.dp).testTag("open_ai").semantics { selected = aiSelected },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(painterResource(R.drawable.ic_sparkles), stringResource(R.string.ai_open), modifier = Modifier.size(24.dp))
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            stringResource(R.string.nav_ai),
                            style = MaterialTheme.typography.labelSmall,
                            color = BrandTerracotta,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(6.dp))
                    }
                }
                val selected = !aiSelected && selectedTab == item
                Column(
                    Modifier.weight(1f).heightIn(min = 64.dp).clip(MaterialTheme.shapes.medium)
                        .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(item) })
                        .testTag("tab_" + item.name).padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier.size(48.dp, 30.dp).background(if (selected) SurfaceBeige else Color.Transparent, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(painterResource(item.icon), null, tint = if (selected) BrandTerracotta else TextSecondary, modifier = Modifier.size(23.dp))
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(item.label),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) BrandTerracotta else TextSecondary,
                        textAlign = TextAlign.Center,
                        softWrap = false,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
