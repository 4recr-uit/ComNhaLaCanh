package com.example.comnhalacanh.ui.auth

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.comnhalacanh.R
import com.example.comnhalacanh.data.network.AuthFailure
import com.example.comnhalacanh.ui.components.BrandDivider
import com.example.comnhalacanh.ui.components.BrandPrimaryButton
import com.example.comnhalacanh.ui.components.BrandSecondaryButton
import com.example.comnhalacanh.ui.components.BrandTextField
import com.example.comnhalacanh.ui.theme.BrandOlive
import com.example.comnhalacanh.ui.theme.BrandSpacing
import com.example.comnhalacanh.ui.theme.ComNhaLaCanhTheme
import com.example.comnhalacanh.ui.theme.DecorativeOutline
import com.example.comnhalacanh.ui.theme.OrganicOlive
import com.example.comnhalacanh.ui.theme.OrganicPeach
import com.example.comnhalacanh.ui.theme.TextSecondary

private enum class AuthNotice { GoogleUnavailable, ResetUnavailable }

@Composable
fun AuthRoute(
    viewModel: AuthViewModel? = null,
    onExplore: (() -> Unit)? = null,
    logoutUnconfirmedNotice: Boolean = false,
    onDismissLogoutNotice: (() -> Unit)? = null,
    clockEpochMillis: () -> Long = { System.currentTimeMillis() },
) {
    if (viewModel == null) {
        // Standalone preview / test fallback without a ViewModel.
        var mode by rememberSaveable { mutableStateOf(AuthMode.Login) }
        BackHandler(enabled = mode != AuthMode.Login) { mode = AuthMode.Login }
        key(mode) {
            AuthScreen(
                mode = mode,
                onNavigate = { mode = it },
                onExplore = onExplore,
                logoutUnconfirmedNotice = logoutUnconfirmedNotice,
                onDismissLogoutNotice = onDismissLogoutNotice,
            )
        }
        return
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // Persist only non-secret verification metadata across recreation (no password, no OTP).
    var savedRegId by rememberSaveable { mutableStateOf<String?>(null) }
    var savedRegEmail by rememberSaveable { mutableStateOf<String?>(null) }
    var savedExpiresAt by rememberSaveable { mutableLongStateOf(0L) }
    var savedResendAt by rememberSaveable { mutableLongStateOf(0L) }

    LaunchedEffect(Unit) {
        val id = savedRegId
        val email = savedRegEmail
        if (uiState.verification == null && !id.isNullOrBlank() && !email.isNullOrBlank() && savedExpiresAt > 0L) {
            viewModel.restoreVerificationState(id, email, savedExpiresAt, savedResendAt)
        }
    }

    LaunchedEffect(uiState.verification) {
        val v = uiState.verification
        if (v != null) {
            savedRegId = v.registrationId
            savedRegEmail = v.email
            savedExpiresAt = v.expiresAtEpochMillis
            savedResendAt = v.resendAtEpochMillis
        } else if (uiState.destination != AuthDestination.VerifyEmail) {
            savedRegId = null
            savedRegEmail = null
            savedExpiresAt = 0L
            savedResendAt = 0L
        }
    }

    BackHandler(enabled = uiState.destination != AuthDestination.Login) {
        if (uiState.destination == AuthDestination.VerifyEmail) {
            viewModel.changeEmailFromVerification()
        } else {
            viewModel.switchDestination(AuthDestination.Login)
        }
    }

    when (uiState.destination) {
        AuthDestination.VerifyEmail -> {
            val verification = uiState.verification
            if (verification != null) {
                VerifyEmailScreen(
                    verification = verification,
                    isSubmitting = uiState.isSubmitting,
                    pendingOperation = uiState.pendingOperation,
                    failure = uiState.failure,
                    serverFieldErrors = uiState.serverFieldErrors,
                    otpClearCount = uiState.otpClearCount,
                    onConfirm = viewModel::submitVerifyEmail,
                    onResend = viewModel::resendVerification,
                    onChangeEmail = viewModel::changeEmailFromVerification,
                    clockEpochMillis = clockEpochMillis,
                )
            } else {
                viewModel.switchDestination(AuthDestination.Register)
            }
        }
        AuthDestination.Login, AuthDestination.Register -> {
            val mode = if (uiState.destination == AuthDestination.Register) AuthMode.Register else AuthMode.Login
            key(mode) {
                AuthScreen(
                    mode = mode,
                    initialName = uiState.displayName,
                    initialEmail = uiState.email,
                    isSubmitting = uiState.isSubmitting,
                    externalFieldErrors = uiState.fieldErrors,
                    serverFieldErrors = uiState.serverFieldErrors,
                    failure = uiState.failure,
                    emailVerifiedNotice = uiState.emailVerifiedNotice,
                    logoutUnconfirmedNotice = logoutUnconfirmedNotice,
                    onDismissLogoutNotice = onDismissLogoutNotice,
                    onNameChanged = viewModel::onDisplayNameChanged,
                    onEmailChanged = viewModel::onEmailChanged,
                    onPasswordChanged = viewModel::clearPasswordError,
                    onConfirmationChanged = viewModel::clearConfirmationError,
                    onSubmitRegister = viewModel::submitRegister,
                    onSubmitLogin = viewModel::submitLogin,
                    onNavigate = { next ->
                        when (next) {
                            AuthMode.Login -> viewModel.switchDestination(AuthDestination.Login)
                            AuthMode.Register -> viewModel.switchDestination(AuthDestination.Register)
                            AuthMode.ResetPassword -> Unit
                        }
                    },
                    onExplore = onExplore,
                )
            }
        }
    }
}

@Composable
fun AuthScreen(
    mode: AuthMode,
    onNavigate: (AuthMode) -> Unit,
    onExplore: (() -> Unit)? = null,
    initialName: String = "",
    initialEmail: String = "",
    isSubmitting: Boolean = false,
    externalFieldErrors: Map<AuthField, AuthError> = emptyMap(),
    serverFieldErrors: Map<String, String> = emptyMap(),
    failure: AuthFailure? = null,
    emailVerifiedNotice: Boolean = false,
    logoutUnconfirmedNotice: Boolean = false,
    onDismissLogoutNotice: (() -> Unit)? = null,
    onNameChanged: ((String) -> Unit)? = null,
    onEmailChanged: ((String) -> Unit)? = null,
    onPasswordChanged: (() -> Unit)? = null,
    onConfirmationChanged: (() -> Unit)? = null,
    onSubmitRegister: ((name: String, email: String, password: String, confirmation: String) -> Unit)? = null,
    onSubmitLogin: ((email: String, password: String) -> Unit)? = null,
) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    var email by rememberSaveable { mutableStateOf(initialEmail) }
    // Passwords deliberately stay in memory: never saved in an Activity Bundle.
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var localErrors by remember { mutableStateOf(emptyMap<AuthField, AuthError>()) }
    var notice by remember { mutableStateOf<AuthNotice?>(null) }
    val focusManager = LocalFocusManager.current

    // Sync email when returning from VerifyEmail with verified address populated.
    LaunchedEffect(initialEmail) {
        if (initialEmail.isNotEmpty() && email.isEmpty()) {
            email = initialEmail
        }
    }

    val errors = if (localErrors.isNotEmpty()) localErrors else externalFieldErrors

    fun navigate(destination: AuthMode) {
        if (isSubmitting) return
        focusManager.clearFocus()
        if (destination == AuthMode.ResetPassword) {
            notice = AuthNotice.ResetUnavailable
            return
        }
        onNavigate(destination)
    }

    fun submit() {
        if (isSubmitting) return
        focusManager.clearFocus()
        val validationErrors = validateAuthForm(mode, name, email, password, confirmation)
        localErrors = validationErrors
        if (validationErrors.isNotEmpty()) return

        when (mode) {
            AuthMode.Register -> {
                if (onSubmitRegister != null) {
                    onSubmitRegister(name, email, password, confirmation)
                }
            }
            AuthMode.Login -> {
                if (onSubmitLogin != null) {
                    onSubmitLogin(email, password)
                }
            }
            AuthMode.ResetPassword -> {
                notice = AuthNotice.ResetUnavailable
            }
        }
    }

    fun clearError(field: AuthField) {
        localErrors = localErrors - field
        if (field == AuthField.Password) localErrors = localErrors - AuthField.Confirmation
    }

    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize().clipToBounds()) {
            AuthDecorations()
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
                        if (mode != AuthMode.Login) {
                            TextButton(
                                onClick = { navigate(AuthMode.Login) },
                                enabled = !isSubmitting,
                                modifier = Modifier.align(Alignment.Start).heightIn(min = 48.dp),
                            ) {
                                Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = null)
                                Text(stringResource(R.string.back_to_login), modifier = Modifier.padding(start = 8.dp))
                            }
                            Spacer(Modifier.height(BrandSpacing.sm))
                        } else {
                            if (onExplore != null) {
                                TextButton(onClick = onExplore, modifier = Modifier.align(Alignment.End)) {
                                    Text(stringResource(R.string.guest_explore))
                                    Icon(
                                        painterResource(R.drawable.ic_arrow_right),
                                        null,
                                        modifier = Modifier.padding(start = 8.dp).size(18.dp),
                                    )
                                }
                            } else {
                                Spacer(Modifier.height(BrandSpacing.lg))
                            }
                        }

                        BrandHeader(compact = mode != AuthMode.Login)
                        Spacer(Modifier.height(BrandSpacing.xl))
                        Text(
                            text = stringResource(mode.titleResource()),
                            style = MaterialTheme.typography.headlineLarge,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().semantics { heading() },
                        )
                        Spacer(Modifier.height(BrandSpacing.sm))
                        Text(
                            text = stringResource(mode.subtitleResource()),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(BrandSpacing.lg))

                        if (mode == AuthMode.Login && logoutUnconfirmedNotice) {
                            Surface(
                                color = OrganicOlive,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth().testTag("auth_logout_notice"),
                            ) {
                                Column(
                                    modifier = Modifier.padding(BrandSpacing.md),
                                    verticalArrangement = Arrangement.spacedBy(BrandSpacing.xs),
                                ) {
                                    Text(
                                        text = stringResource(R.string.profile_logout_unconfirmed),
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                    if (onDismissLogoutNotice != null) {
                                        TextButton(
                                            onClick = onDismissLogoutNotice,
                                            modifier = Modifier.align(Alignment.End).testTag("auth_logout_notice_dismiss"),
                                        ) {
                                            Text(stringResource(R.string.understood))
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(BrandSpacing.md))
                        }

                        if (mode == AuthMode.Login && emailVerifiedNotice && failure == null) {
                            Surface(
                                color = OrganicOlive,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth().testTag("email_verified_notice"),
                            ) {
                                Text(
                                    text = stringResource(R.string.verify_success_login),
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(BrandSpacing.md),
                                )
                            }
                            Spacer(Modifier.height(BrandSpacing.md))
                        }

                        if (failure != null) {
                            Surface(
                                color = OrganicPeach,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth().testTag("auth_error_banner"),
                            ) {
                                Text(
                                    text = authFailureMessage(failure, isVerification = false),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.padding(BrandSpacing.md),
                                )
                            }
                            Spacer(Modifier.height(BrandSpacing.md))
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(BrandSpacing.md)) {
                            if (mode == AuthMode.Register) {
                                BrandTextField(
                                    value = name,
                                    onValueChange = {
                                        name = it
                                        clearError(AuthField.Name)
                                        onNameChanged?.invoke(it)
                                    },
                                    label = stringResource(R.string.full_name),
                                    leadingIcon = R.drawable.ic_person,
                                    errorText = serverFieldErrors["displayName"] ?: errors[AuthField.Name]?.message(),
                                    enabled = !isSubmitting,
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = KeyboardCapitalization.Words,
                                        imeAction = ImeAction.Next,
                                    ),
                                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                                    modifier = Modifier.testTag("name"),
                                )
                            }
                            BrandTextField(
                                value = email,
                                onValueChange = {
                                    email = it
                                    clearError(AuthField.Email)
                                    onEmailChanged?.invoke(it)
                                },
                                label = stringResource(R.string.email),
                                leadingIcon = R.drawable.ic_mail,
                                errorText = serverFieldErrors["email"] ?: errors[AuthField.Email]?.message(),
                                enabled = !isSubmitting,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Email,
                                    imeAction = if (mode == AuthMode.ResetPassword) ImeAction.Done else ImeAction.Next,
                                ),
                                keyboardActions = KeyboardActions(
                                    onNext = { focusManager.moveFocus(FocusDirection.Down) },
                                    onDone = { submit() },
                                ),
                                modifier = Modifier.testTag("email"),
                            )
                            if (mode != AuthMode.ResetPassword) {
                                BrandTextField(
                                    value = password,
                                    onValueChange = {
                                        password = it
                                        clearError(AuthField.Password)
                                        onPasswordChanged?.invoke()
                                    },
                                    label = stringResource(R.string.password),
                                    leadingIcon = R.drawable.ic_lock,
                                    errorText = serverFieldErrors["password"] ?: errors[AuthField.Password]?.message(),
                                    enabled = !isSubmitting,
                                    password = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Password,
                                        imeAction = if (mode == AuthMode.Register) ImeAction.Next else ImeAction.Done,
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onNext = { focusManager.moveFocus(FocusDirection.Down) },
                                        onDone = { submit() },
                                    ),
                                    modifier = Modifier.testTag("password"),
                                )
                            }
                            if (mode == AuthMode.Register) {
                                BrandTextField(
                                    value = confirmation,
                                    onValueChange = {
                                        confirmation = it
                                        clearError(AuthField.Confirmation)
                                        onConfirmationChanged?.invoke()
                                    },
                                    label = stringResource(R.string.confirm_password),
                                    leadingIcon = R.drawable.ic_lock,
                                    errorText = errors[AuthField.Confirmation]?.message(),
                                    enabled = !isSubmitting,
                                    password = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Password,
                                        imeAction = ImeAction.Done,
                                    ),
                                    keyboardActions = KeyboardActions(onDone = { submit() }),
                                    modifier = Modifier.testTag("confirmation"),
                                )
                                Text(
                                    stringResource(R.string.password_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    modifier = Modifier.padding(horizontal = BrandSpacing.lg),
                                )
                            }
                        }

                        if (mode == AuthMode.Login) {
                            TextButton(
                                onClick = {
                                    focusManager.clearFocus()
                                    notice = AuthNotice.ResetUnavailable
                                },
                                enabled = !isSubmitting,
                                modifier = Modifier.align(Alignment.End).heightIn(min = 48.dp),
                            ) {
                                Text(stringResource(R.string.forgot_password), style = MaterialTheme.typography.labelMedium)
                            }
                            Spacer(Modifier.height(BrandSpacing.md))
                        } else {
                            Spacer(Modifier.height(BrandSpacing.xl))
                        }

                        BrandPrimaryButton(
                            text = if (isSubmitting) {
                                stringResource(R.string.auth_submitting)
                            } else {
                                stringResource(mode.actionResource())
                            },
                            enabled = !isSubmitting,
                            onClick = { submit() },
                            modifier = Modifier.testTag("submit"),
                        )

                        if (mode != AuthMode.ResetPassword) {
                            Spacer(Modifier.height(BrandSpacing.xl))
                            BrandDivider(stringResource(R.string.or))
                            Spacer(Modifier.height(BrandSpacing.xl))
                            BrandSecondaryButton(
                                text = stringResource(
                                    if (mode == AuthMode.Login) R.string.google_login else R.string.google_register,
                                ),
                                leadingIcon = R.drawable.ic_google,
                                enabled = !isSubmitting,
                                onClick = {
                                    focusManager.clearFocus()
                                    notice = AuthNotice.GoogleUnavailable
                                },
                            )
                            Spacer(Modifier.height(BrandSpacing.lg))
                            // A column avoids clipped or overlapping labels at large font scales.
                            Text(
                                stringResource(if (mode == AuthMode.Login) R.string.no_account else R.string.have_account),
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                                textAlign = TextAlign.Center,
                            )
                            TextButton(
                                enabled = !isSubmitting,
                                onClick = {
                                    navigate(if (mode == AuthMode.Login) AuthMode.Register else AuthMode.Login)
                                },
                            ) {
                                Text(
                                    stringResource(if (mode == AuthMode.Login) R.string.register else R.string.login),
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }

                        Spacer(Modifier.weight(1f))
                        Spacer(Modifier.height(BrandSpacing.xxl))
                        BrandFooter()
                    }
                }
            }
        }
    }

    notice?.let { current ->
        AlertDialog(
            onDismissRequest = { notice = null },
            title = { Text(stringResource(R.string.auth_feature_unavailable_title)) },
            text = {
                Text(
                    stringResource(
                        when (current) {
                            AuthNotice.GoogleUnavailable -> R.string.auth_google_unavailable
                            AuthNotice.ResetUnavailable -> R.string.auth_reset_unavailable
                        },
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = { notice = null }) { Text(stringResource(R.string.understood)) }
            },
        )
    }
}

@Composable
private fun BrandHeader(compact: Boolean) {
    // Only the image's empty corners are masked; the original logo asset is untouched.
    Surface(shape = CircleShape, border = BorderStroke(1.dp, DecorativeOutline)) {
        Image(
            painter = painterResource(R.drawable.logo),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(if (compact) 88.dp else 116.dp),
        )
    }
    Spacer(Modifier.height(BrandSpacing.sm))
    Text(
        stringResource(R.string.app_name),
        style = MaterialTheme.typography.headlineSmall,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(BrandSpacing.sm))
    Box(Modifier.size(width = 40.dp, height = 3.dp).background(BrandOlive, MaterialTheme.shapes.extraLarge))
}

@Composable
private fun BrandFooter() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        Image(
            painterResource(R.drawable.decoration_branch), contentDescription = null,
            modifier = Modifier.size(20.dp).rotate(35f),
        )
        Text(
            stringResource(R.string.brand_footer), style = MaterialTheme.typography.bodySmall,
            color = TextSecondary, textAlign = TextAlign.Center,
            modifier = Modifier.padding(start = BrandSpacing.sm),
        )
    }
}

@Composable
private fun AuthDecorations() {
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.align(Alignment.TopEnd).offset(x = 100.dp, y = (-90).dp).size(200.dp).rotate(35f)
                .background(OrganicPeach.copy(alpha = 0.55f), androidx.compose.foundation.shape.RoundedCornerShape(80.dp)),
        )
        Image(
            painterResource(R.drawable.decoration_branch), contentDescription = null,
            modifier = Modifier.align(Alignment.TopStart).padding(top = 24.dp)
                .size(86.dp).alpha(0.30f),
        )
        Image(
            painterResource(R.drawable.decoration_branch), contentDescription = null,
            modifier = Modifier.align(Alignment.BottomEnd).size(110.dp).rotate(180f).alpha(0.18f),
        )
    }
}

private fun AuthMode.titleResource() = when (this) {
    AuthMode.Login -> R.string.login_title
    AuthMode.Register -> R.string.register_title
    AuthMode.ResetPassword -> R.string.reset_title
}

private fun AuthMode.subtitleResource() = when (this) {
    AuthMode.Login -> R.string.login_subtitle
    AuthMode.Register -> R.string.register_subtitle
    AuthMode.ResetPassword -> R.string.reset_subtitle
}

private fun AuthMode.actionResource() = when (this) {
    AuthMode.Login -> R.string.login
    AuthMode.Register -> R.string.create_account
    AuthMode.ResetPassword -> R.string.reset_action
}

@Composable
private fun AuthError.message(): String = stringResource(when (this) {
    AuthError.RequiredName -> R.string.error_name
    AuthError.InvalidName -> R.string.error_name_invalid
    AuthError.InvalidEmail -> R.string.error_email
    AuthError.RequiredPassword -> R.string.error_password
    AuthError.ShortPassword -> R.string.error_password_short
    AuthError.InvalidPassword -> R.string.error_password_invalid
    AuthError.PasswordMismatch -> R.string.error_confirmation
})

@Preview(name = "01 · Đăng nhập", showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun LoginPreview() { ComNhaLaCanhTheme { AuthScreen(AuthMode.Login, {}) } }

@Preview(name = "02 · Đăng ký", showBackground = true, widthDp = 393, heightDp = 980)
@Composable
private fun RegisterPreview() { ComNhaLaCanhTheme { AuthScreen(AuthMode.Register, {}) } }

@Preview(name = "03 · Quên mật khẩu", showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun ResetPreview() { ComNhaLaCanhTheme { AuthScreen(AuthMode.ResetPassword, {}) } }

@Preview(name = "04 · Chữ lớn", showBackground = true, widthDp = 320, heightDp = 800, fontScale = 2f)
@Composable
private fun LargeTextPreview() { ComNhaLaCanhTheme { AuthScreen(AuthMode.Login, {}) } }
