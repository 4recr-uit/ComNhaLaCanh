package com.example.comnhalacanh.ui.auth

enum class AuthMode { Login, Register, ResetPassword }
enum class AuthField { Name, Email, Password, Confirmation }
enum class AuthError { RequiredName, InvalidEmail, RequiredPassword, ShortPassword, PasswordMismatch }

/** Local form checks only. Authentication and account existence require a real service. */
fun validateAuthForm(
    mode: AuthMode,
    name: String = "",
    email: String,
    password: String = "",
    confirmation: String = "",
): Map<AuthField, AuthError> = buildMap {
    if (mode == AuthMode.Register && name.isBlank()) {
        put(AuthField.Name, AuthError.RequiredName)
    }
    val normalizedEmail = email.trim()
    if (normalizedEmail.length > 254 || !EmailPattern.matches(normalizedEmail)) {
        put(AuthField.Email, AuthError.InvalidEmail)
    }
    if (mode != AuthMode.ResetPassword) {
        if (password.isEmpty()) {
            put(AuthField.Password, AuthError.RequiredPassword)
        } else if (mode == AuthMode.Register && password.length < 8) {
            put(AuthField.Password, AuthError.ShortPassword)
        }
        if (mode == AuthMode.Register && (confirmation.isEmpty() || confirmation != password)) {
            put(AuthField.Confirmation, AuthError.PasswordMismatch)
        }
    }
}

private val EmailPattern = Regex("^[^\\s@]+@[^\\s@.]+(?:\\.[^\\s@.]+)+$")
