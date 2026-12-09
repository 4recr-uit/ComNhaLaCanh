package com.example.comnhalacanh.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.example.comnhalacanh.R
import com.example.comnhalacanh.ui.home.HomeRecipe
import com.example.comnhalacanh.ui.theme.*

@Composable
fun RecipeRow(recipe: HomeRecipe, saved: Boolean, onSave: () -> Unit, onOpen: () -> Unit) {
    val name = stringResource(recipe.title)
    Surface(color = Color(0xFFFFFAF4), shape = MaterialTheme.shapes.large, tonalElevation = 0.dp) {
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().testTag("open_" + recipe.id).clickable(onClick = onOpen).padding(start = 12.dp, top = 12.dp, end = 4.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                // Explicit image placeholder until a licensed food photograph is supplied.
                Box(Modifier.size(72.dp).background(if (recipe.category == R.string.discover_vegetable) OrganicOlive else SurfaceBeige, MaterialTheme.shapes.medium), contentAlignment = Alignment.Center) {
                    Icon(painterResource(if (recipe.category == R.string.discover_vegetable) R.drawable.ic_leaf else R.drawable.ic_bowl), null, tint = TextSecondary, modifier = Modifier.size(32.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(name, style = MaterialTheme.typography.labelMedium)
                    Text(stringResource(recipe.description), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(painterResource(R.drawable.ic_clock), null, modifier = Modifier.size(14.dp), tint = TextSecondary)
                        Text(stringResource(R.string.recipe_time, recipe.minutes) + " · " + stringResource(R.string.recipe_easy), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
                val status = stringResource(if (saved) R.string.recipe_saved else R.string.recipe_not_saved)
                IconButton(onClick = onSave, modifier = Modifier.testTag("save_" + recipe.id).semantics { stateDescription = status }) {
                    Icon(painterResource(if (saved) R.drawable.ic_check else R.drawable.ic_bookmark), stringResource(if (saved) R.string.recipe_unsave else R.string.recipe_save, name), tint = if (saved) BrandTerracotta else TextSecondary)
                }
            }
        }
    }
}

