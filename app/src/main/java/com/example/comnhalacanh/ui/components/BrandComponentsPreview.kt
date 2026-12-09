package com.example.comnhalacanh.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.example.comnhalacanh.R
import com.example.comnhalacanh.ui.theme.BrandSpacing
import com.example.comnhalacanh.ui.theme.ComNhaLaCanhTheme

@Preview(name = "Brand · Thành phần cơ bản", showBackground = true, widthDp = 393)
@Composable
private fun BrandComponentsPreview() {
    ComNhaLaCanhTheme {
        Surface {
            Column(
                modifier = Modifier.padding(BrandSpacing.xl),
                verticalArrangement = Arrangement.spacedBy(BrandSpacing.lg),
            ) {
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)
                BrandTextField("", {}, stringResource(R.string.email), R.drawable.ic_mail)
                BrandTextField(
                    "email", {}, stringResource(R.string.email), R.drawable.ic_mail,
                    errorText = stringResource(R.string.error_email),
                )
                BrandTextField("matkhau", {}, stringResource(R.string.password), R.drawable.ic_lock, password = true)
                BrandPrimaryButton(stringResource(R.string.login), {})
                BrandPrimaryButton(stringResource(R.string.login), {}, enabled = false)
                BrandPrimaryButton(stringResource(R.string.login), {}, loading = true)
                BrandDivider(stringResource(R.string.or))
                BrandSecondaryButton(stringResource(R.string.google_login), {}, leadingIcon = R.drawable.ic_google)
            }
        }
    }
}
