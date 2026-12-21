package com.example.comnhalacanh.ui.auth

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.comnhalacanh.R
import com.example.comnhalacanh.data.auth.SessionOperation
import com.example.comnhalacanh.data.network.AuthFailure
import com.example.comnhalacanh.ui.components.BrandDivider
import com.example.comnhalacanh.ui.components.BrandPrimaryButton
import com.example.comnhalacanh.ui.components.BrandSecondaryButton
import com.example.comnhalacanh.ui.components.BrandTextField
import com.example.comnhalacanh.ui.theme.TextSecondary

@Composable
fun AuthRoute(
    onExplore: (() -> Unit)? = null,
    onGoogleSignIn: () -> Unit = {},
    onLogin: (String, String) -> Unit = { _, _ -> },
    onRegister: (String, String, String) -> Unit = { _, _, _ -> },
    onClearMessage: () -> Unit = {},
    onForgotPassword: () -> Unit = {},
    busy: Boolean = false,
    operation: SessionOperation? = null,
    message: String? = null,
    failure: AuthFailure? = null,
) {
    var mode by rememberSaveable { mutableStateOf(AuthMode.Login) }
    var displayName by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    BackHandler(enabled = mode == AuthMode.Register && !busy) {
        mode = AuthMode.Login
        onClearMessage()
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        key(mode) {
            var password by remember { mutableStateOf("") }
            var confirmation by remember { mutableStateOf("") }
            var errors by remember { mutableStateOf(emptyMap<AuthField, AuthError>()) }
            val focusManager = LocalFocusManager.current
            val serverErrors = failure?.fieldErrors.orEmpty()
            val emailBusy = busy && operation in setOf(SessionOperation.Login, SessionOperation.Register)
            val googleBusy = busy && operation == SessionOperation.Google

            fun clearError(field: AuthField) {
                errors = errors - field
                if (field == AuthField.Password) errors = errors - AuthField.Confirmation
                onClearMessage()
            }

            fun submit() {
                focusManager.clearFocus()
                errors = validateAuthForm(mode, displayName, email, password, confirmation)
                if (errors.isNotEmpty()) return
                onClearMessage()
                val submittedPassword = password
                if (mode == AuthMode.Register) onRegister(displayName, email, submittedPassword)
                else onLogin(email, submittedPassword)
            }

            Column(
                modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).imePadding()
                    .verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Column(modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(painterResource(R.drawable.logo), stringResource(R.string.app_name), Modifier.size(104.dp))
                    Spacer(Modifier.height(16.dp))
                    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(20.dp))
                    Text(
                        stringResource(if (mode == AuthMode.Login) R.string.login_title else R.string.register_title),
                        style = MaterialTheme.typography.headlineLarge,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().semantics { heading() },
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(if (mode == AuthMode.Login) R.string.login_subtitle else R.string.register_subtitle),
                        color = TextSecondary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(24.dp))

                    if (mode == AuthMode.Register) {
                        BrandTextField(
                            value = displayName,
                            onValueChange = { displayName = it; clearError(AuthField.Name) },
                            label = stringResource(R.string.full_name),
                            leadingIcon = R.drawable.ic_person,
                            errorText = errors[AuthField.Name]?.let { stringResource(it.resource()) } ?: serverErrors["displayName"],
                            enabled = !busy,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                            keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                            modifier = Modifier.testTag("name"),
                        )
                        Spacer(Modifier.height(12.dp))
                    }
                    BrandTextField(
                        value = email,
                        onValueChange = { email = it; clearError(AuthField.Email) },
                        label = stringResource(R.string.email),
                        leadingIcon = R.drawable.ic_mail,
                        errorText = errors[AuthField.Email]?.let { stringResource(it.resource()) } ?: serverErrors["email"],
                        enabled = !busy,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                        modifier = Modifier.testTag("email"),
                    )
                    Spacer(Modifier.height(12.dp))
                    BrandTextField(
                        value = password,
                        onValueChange = { password = it; clearError(AuthField.Password) },
                        label = stringResource(R.string.password),
                        leadingIcon = R.drawable.ic_lock,
                        errorText = errors[AuthField.Password]?.let { stringResource(it.resource()) } ?: serverErrors["password"],
                        password = true,
                        enabled = !busy,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = if (mode == AuthMode.Register) ImeAction.Next else ImeAction.Done),
                        keyboardActions = KeyboardActions(
                            onNext = { focusManager.moveFocus(FocusDirection.Down) },
                            onDone = { submit() },
                        ),
                        modifier = Modifier.testTag("password"),
                    )
                    if (mode == AuthMode.Register) {
                        Spacer(Modifier.height(12.dp))
                        BrandTextField(
                            value = confirmation,
                            onValueChange = { confirmation = it; clearError(AuthField.Confirmation) },
                            label = stringResource(R.string.confirm_password),
                            leadingIcon = R.drawable.ic_lock,
                            errorText = errors[AuthField.Confirmation]?.let { stringResource(it.resource()) },
                            password = true,
                            enabled = !busy,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { submit() }),
                            modifier = Modifier.testTag("confirmation"),
                        )
                        Text(
                            stringResource(R.string.password_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }

                    if (mode == AuthMode.Login) {
                        TextButton(onClick = onForgotPassword, enabled = !busy, modifier = Modifier.testTag("forgot_password")) { Text("Quên mật khẩu?") }
                    }
                    if (message != null) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            message,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().testTag("auth_message")
                                .semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                    BrandPrimaryButton(
                        text = stringResource(if (mode == AuthMode.Login) R.string.login else R.string.create_account),
                        onClick = ::submit,
                        enabled = !busy,
                        loading = emailBusy,
                        trailingIcon = null,
                        modifier = Modifier.testTag("submit"),
                    )
                    Spacer(Modifier.height(18.dp))
                    TextButton(
                        onClick = {
                            mode = if (mode == AuthMode.Login) AuthMode.Register else AuthMode.Login
                            onClearMessage()
                        },
                        enabled = !busy,
                        modifier = Modifier.testTag(if (mode == AuthMode.Login) "open_register" else "open_login"),
                    ) {
                        Text(stringResource(if (mode == AuthMode.Login) R.string.no_account_register else R.string.have_account_login))
                    }
                    Spacer(Modifier.height(8.dp))
                    BrandDivider(stringResource(R.string.or))
                    Spacer(Modifier.height(12.dp))
                    BrandSecondaryButton(
                        text = stringResource(R.string.google_login),
                        onClick = onGoogleSignIn,
                        enabled = !busy,
                        loading = googleBusy,
                        leadingIcon = if (googleBusy) null else R.drawable.ic_google,
                        modifier = Modifier.testTag("google_sign_in"),
                    )
                    if (onExplore != null) {
                        Spacer(Modifier.height(12.dp))
                        TextButton(onClick = onExplore, enabled = !busy, modifier = Modifier.testTag("guest_explore")) {
                            Text(stringResource(R.string.guest_explore))
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    Text(stringResource(R.string.brand_footer), style = MaterialTheme.typography.bodySmall, color = TextSecondary, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

private fun AuthError.resource(): Int = when (this) {
    AuthError.RequiredName -> R.string.error_name
    AuthError.InvalidName -> R.string.error_name_invalid
    AuthError.InvalidEmail -> R.string.error_email
    AuthError.RequiredPassword -> R.string.error_password
    AuthError.ShortPassword -> R.string.error_password_short
    AuthError.InvalidPassword -> R.string.error_password_invalid
    AuthError.PasswordMismatch -> R.string.error_confirmation
}
