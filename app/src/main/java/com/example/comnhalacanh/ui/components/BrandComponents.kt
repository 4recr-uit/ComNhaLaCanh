package com.example.comnhalacanh.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.comnhalacanh.R
import com.example.comnhalacanh.ui.theme.BrandSpacing
import com.example.comnhalacanh.ui.theme.TextSecondary

@Composable
fun BrandPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    @DrawableRes trailingIcon: Int? = R.drawable.ic_arrow_right,
) {
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        shape = MaterialTheme.shapes.extraLarge,
        modifier = modifier.fillMaxWidth().heightIn(min = 56.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            horizontal = BrandSpacing.xl, vertical = BrandSpacing.lg,
        ),
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp), strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.width(BrandSpacing.md))
        }
        Text(text = text, style = MaterialTheme.typography.labelLarge)
        if (trailingIcon != null && !loading) {
            Spacer(Modifier.width(BrandSpacing.md))
            Icon(painterResource(trailingIcon), contentDescription = null, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
fun BrandSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes leadingIcon: Int? = null,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled && !loading,
        shape = MaterialTheme.shapes.extraLarge,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            horizontal = BrandSpacing.xl, vertical = BrandSpacing.lg,
        ),
        modifier = modifier.fillMaxWidth().heightIn(min = 56.dp),
    ) {
        if (loading) {
            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(BrandSpacing.md))
        } else if (leadingIcon != null) {
            Icon(
                painterResource(leadingIcon), contentDescription = null,
                tint = Color.Unspecified, modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(BrandSpacing.md))
        }
        Text(text, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
fun BrandTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    @DrawableRes leadingIcon: Int,
    modifier: Modifier = Modifier,
    errorText: String? = null,
    password: Boolean = false,
    enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    var passwordVisible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        label = { Text(label) },
        textStyle = MaterialTheme.typography.bodyLarge,
        leadingIcon = { Icon(painterResource(leadingIcon), contentDescription = null) },
        trailingIcon = if (password) {
            {
                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                    Icon(
                        painterResource(if (passwordVisible) R.drawable.ic_eye else R.drawable.ic_eye_off),
                        contentDescription = stringResource(
                            if (passwordVisible) R.string.hide_password else R.string.show_password,
                        ),
                    )
                }
            }
        } else null,
        visualTransformation = if (password && !passwordVisible) {
            PasswordVisualTransformation()
        } else VisualTransformation.None,
        singleLine = true,
        isError = errorText != null,
        supportingText = if (errorText != null) {
            {
                Text(
                    text = errorText,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        } else null,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        shape = MaterialTheme.shapes.extraLarge,
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
            unfocusedLabelColor = TextSecondary,
            unfocusedLeadingIconColor = TextSecondary,
            unfocusedTrailingIconColor = TextSecondary,
            focusedLeadingIconColor = MaterialTheme.colorScheme.primary,
            focusedTrailingIconColor = TextSecondary,
        ),
        modifier = modifier.fillMaxWidth().heightIn(min = 64.dp),
    )
}

@Composable
fun BrandDivider(label: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BrandSpacing.lg),
    ) {
        HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
        Text(label, color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
        HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
    }
}
