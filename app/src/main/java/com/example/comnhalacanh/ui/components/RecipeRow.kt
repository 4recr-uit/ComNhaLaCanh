package com.example.comnhalacanh.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.comnhalacanh.domain.model.RecipeSummary
import com.example.comnhalacanh.ui.theme.BrandTerracotta
import com.example.comnhalacanh.ui.theme.TextSecondary

@Composable
fun RecipeRow(
    recipe: RecipeSummary,
    saved: Boolean,
    onSave: () -> Unit,
    onOpen: () -> Unit,
    footer: (@Composable () -> Unit)? = null,
) {
    val name = recipe.title
    val meta = formatRecipeMetadata(recipe)
    Surface(color = Color(0xFFFFFAF4), shape = MaterialTheme.shapes.large, tonalElevation = 0.dp) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .testTag("open_" + recipe.id)
                    .clickable(onClick = onOpen)
                    .padding(start = 12.dp, top = 12.dp, end = 4.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RecipeImageBox(
                    recipeId = recipe.id,
                    category = recipe.category,
                    imageUrl = recipe.imageUrl,
                    contentDescription = null,
                    modifier = Modifier.size(80.dp),
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(name, style = MaterialTheme.typography.labelMedium)
                    if (footer == null && recipe.summary.isNotBlank()) {
                        Text(recipe.summary, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(painterResource(R.drawable.ic_clock), null, modifier = Modifier.size(14.dp), tint = TextSecondary)
                        Text(meta, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
                val status = stringResource(if (saved) R.string.recipe_saved else R.string.recipe_not_saved)
                IconButton(
                    onClick = onSave,
                    modifier = Modifier.testTag("save_" + recipe.id).semantics { stateDescription = status },
                ) {
                    Icon(
                        painterResource(if (saved) R.drawable.ic_check else R.drawable.ic_bookmark),
                        stringResource(if (saved) R.string.recipe_unsave else R.string.recipe_save, name),
                        tint = if (saved) BrandTerracotta else TextSecondary,
                    )
                }
            }
            footer?.invoke()
        }
    }
}
