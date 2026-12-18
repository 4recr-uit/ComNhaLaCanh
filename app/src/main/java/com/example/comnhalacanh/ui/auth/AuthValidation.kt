package com.example.comnhalacanh.ui.auth

import com.example.comnhalacanh.data.auth.AuthPolicy

enum class AuthMode { Login, Register, ResetPassword }
enum class AuthField { Name, Email, Password, Confirmation }
enum class AuthError { RequiredName, InvalidName, InvalidEmail, RequiredPassword, ShortPassword, InvalidPassword, PasswordMismatch }

/** Local form checks only. Authentication and account existence require a real service. */
fun validateAuthForm(
    mode: AuthMode,
    name: String = "",
    email: String,
    password: String = "",
    confirmation: String = "",
): Map<AuthField, AuthError> = buildMap {
    if (mode == AuthMode.Register && !AuthPolicy.validName(name)) {
        put(AuthField.Name, if (AuthPolicy.trim(name).isEmpty()) AuthError.RequiredName else AuthError.InvalidName)
    }
    if (!AuthPolicy.validEmail(email)) {
        put(AuthField.Email, AuthError.InvalidEmail)
    }
    if (mode != AuthMode.ResetPassword) {
        if (password.isEmpty()) {
            put(AuthField.Password, AuthError.RequiredPassword)
        } else if (!AuthPolicy.validUnicode(password) || AuthPolicy.codePoints(password) > AuthPolicy.MAX_PASSWORD_LENGTH) {
            put(AuthField.Password, AuthError.InvalidPassword)
        } else if (mode == AuthMode.Register && AuthPolicy.codePoints(password) < AuthPolicy.MIN_PASSWORD_LENGTH) {
            put(AuthField.Password, AuthError.ShortPassword)
        }
        if (mode == AuthMode.Register && (confirmation.isEmpty() || confirmation != password)) {
            put(AuthField.Confirmation, AuthError.PasswordMismatch)
        }
    }
}
