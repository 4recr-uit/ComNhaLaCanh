package com.example.comnhalacanh.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.comnhalacanh.R
import com.example.comnhalacanh.data.network.AuthFailure
import com.example.comnhalacanh.ui.components.BrandPrimaryButton
import com.example.comnhalacanh.ui.components.BrandSecondaryButton
import com.example.comnhalacanh.ui.components.BrandTextField
import com.example.comnhalacanh.ui.theme.BrandSpacing
import com.example.comnhalacanh.ui.theme.OrganicOlive
import com.example.comnhalacanh.ui.theme.OrganicPeach
import com.example.comnhalacanh.ui.theme.TextSecondary
import kotlinx.coroutines.delay

@Composable
fun VerifyEmailScreen(
    verification: VerificationUiState,
    isSubmitting: Boolean,
    pendingOperation: AuthOperation?,
    failure: AuthFailure?,
    serverFieldErrors: Map<String, String>,
    otpClearCount: Int,
    onConfirm: (String) -> Unit,
    onResend: () -> Unit,
    onChangeEmail: () -> Unit,
    clockEpochMillis: () -> Long = { System.currentTimeMillis() },
) {
    // OTP stays strictly in memory (remember, never rememberSaveable or Bundle).
    var code by remember { mutableStateOf("") }
    var resendConfirmed by remember { mutableStateOf(false) }
    var nowMillis by remember { mutableLongStateOf(clockEpochMillis()) }
    val focusManager = LocalFocusManager.current

    LaunchedEffect(otpClearCount) {
        if (otpClearCount > 0) {
            code = ""
            resendConfirmed = true
        }
    }

    LaunchedEffect(verification.expiresAtEpochMillis, verification.resendAtEpochMillis) {
        while (true) {
            nowMillis = clockEpochMillis()
            val expiresLeft = verification.expiresSecondsRemaining(nowMillis)
            val resendLeft = verification.resendSecondsRemaining(nowMillis)
            if (expiresLeft <= 0 && resendLeft <= 0) break
            delay(1_000L)
        }
    }

    val resendRemaining = verification.resendSecondsRemaining(nowMillis)
    val expiresRemaining = verification.expiresSecondsRemaining(nowMillis)
    val expired = expiresRemaining <= 0

    fun submitCode() {
        if (isSubmitting) return
        focusManager.clearFocus()
        resendConfirmed = false
        onConfirm(code)
    }

    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding(),
        ) {
            val contentHeight = maxHeight
            val pagePadding = if (maxWidth < 360.dp) BrandSpacing.lg else BrandSpacing.xl
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = pagePadding),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 440.dp)
                        .fillMaxWidth()
                        .heightIn(min = contentHeight)
                        .padding(top = BrandSpacing.lg, bottom = BrandSpacing.xl),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    TextButton(
                        onClick = {
                            focusManager.clearFocus()
                            onChangeEmail()
                        },
                        modifier = Modifier
                            .align(Alignment.Start)
                            .heightIn(min = 48.dp)
                            .testTag("verify_change_email"),
                    ) {
                        Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = null)
                        Text(
                            stringResource(R.string.verify_change_email),
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }

                    Spacer(Modifier.height(BrandSpacing.lg))
                    Text(
                        text = stringResource(R.string.verify_title),
                        style = MaterialTheme.typography.headlineLarge,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().semantics { heading() },
                    )
                    Spacer(Modifier.height(BrandSpacing.sm))
                    Text(
                        text = stringResource(R.string.verify_subtitle, verification.email),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("verify_email_summary"),
                    )
                    Spacer(Modifier.height(BrandSpacing.sm))
                    Text(
                        text = stringResource(R.string.verify_neutral_notice),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(BrandSpacing.lg))

                    if (resendConfirmed && failure == null) {
                        Surface(
                            color = OrganicOlive,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth().testTag("verify_resend_notice"),
                        ) {
                            Text(
                                text = stringResource(R.string.verify_resend_success),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(BrandSpacing.md),
                            )
                        }
                        Spacer(Modifier.height(BrandSpacing.md))
                    }

                    val errorText = serverFieldErrors["code"]
                        ?: failure?.let { authFailureMessage(it, isVerification = true) }
                    if (errorText != null) {
                        Surface(
                            color = OrganicPeach,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth().testTag("verify_error"),
                        ) {
                            Text(
                                text = errorText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(BrandSpacing.md),
                            )
                        }
                        Spacer(Modifier.height(BrandSpacing.md))
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(BrandSpacing.sm)) {
                        BrandTextField(
                            value = code,
                            onValueChange = { input ->
                                // Preserve leading zeros; accept only up to 6 ASCII digits.
                                val digits = input.filter { it in '0'..'9' }.take(6)
                                code = digits
                                resendConfirmed = false
                            },
                            label = stringResource(R.string.verify_code_label),
                            leadingIcon = R.drawable.ic_lock,
                            errorText = if (code.isNotEmpty() && code.length < 6) {
                                stringResource(R.string.verify_code_invalid)
                            } else {
                                null
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Done,
                            ),
                            keyboardActions = KeyboardActions(onDone = { submitCode() }),
                            modifier = Modifier.testTag("verify_code_input"),
                        )
                        Text(
                            text = if (expired) {
                                stringResource(R.string.verify_expired)
                            } else {
                                val mins = expiresRemaining / 60
                                val secs = expiresRemaining % 60
                                stringResource(R.string.verify_expires_countdown, mins, secs)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (expired) MaterialTheme.colorScheme.error else TextSecondary,
                            modifier = Modifier
                                .padding(horizontal = BrandSpacing.sm)
                                .testTag("verify_expires_countdown"),
                        )
                        Text(
                            text = stringResource(R.string.verify_code_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            modifier = Modifier.padding(horizontal = BrandSpacing.sm),
                        )
                    }

                    Spacer(Modifier.height(BrandSpacing.xl))
                    BrandPrimaryButton(
                        text = if (pendingOperation == AuthOperation.VerifyEmail) {
                            stringResource(R.string.auth_submitting)
                        } else {
                            stringResource(R.string.verify_confirm)
                        },
                        enabled = !isSubmitting && code.length == 6,
                        onClick = { submitCode() },
                        modifier = Modifier.testTag("verify_confirm"),
                    )

                    Spacer(Modifier.height(BrandSpacing.md))
                    BrandSecondaryButton(
                        text = when {
                            pendingOperation == AuthOperation.ResendVerification ->
                                stringResource(R.string.auth_submitting)
                            resendRemaining > 0 ->
                                stringResource(R.string.verify_resend_countdown, resendRemaining)
                            else -> stringResource(R.string.verify_resend)
                        },
                        enabled = !isSubmitting && resendRemaining <= 0,
                        onClick = {
                            focusManager.clearFocus()
                            resendConfirmed = false
                            onResend()
                        },
                        modifier = Modifier.testTag("verify_resend"),
                    )
                }
            }
        }
    }
}
