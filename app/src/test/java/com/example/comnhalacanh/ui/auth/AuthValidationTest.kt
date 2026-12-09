package com.example.comnhalacanh.ui.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthValidationTest {
    @Test
    fun emptyLoginReportsBothFields() {
        assertEquals(
            mapOf(AuthField.Email to AuthError.InvalidEmail, AuthField.Password to AuthError.RequiredPassword),
            validateAuthForm(AuthMode.Login, email = ""),
        )
    }

    @Test
    fun emailWhitespaceAroundAddressIsAcceptedButInternalWhitespaceIsRejected() {
        assertTrue(validateAuthForm(AuthMode.Login, email = "  ban@example.com  ", password = "valid-password").isEmpty())
        listOf("ban example.com", "ban@", "@example.com", "ban@@example.com", "ban@example..com", "ban@exam ple.com").forEach {
            assertEquals(AuthError.InvalidEmail, validateAuthForm(AuthMode.ResetPassword, email = it)[AuthField.Email])
        }
    }

    @Test
    fun registrationRequiresNameEightCharactersAndMatchingConfirmation() {
        val errors = validateAuthForm(AuthMode.Register, name = "  ", email = "ban@example.com", password = "123", confirmation = "456")
        assertEquals(AuthError.RequiredName, errors[AuthField.Name])
        assertEquals(AuthError.ShortPassword, errors[AuthField.Password])
        assertEquals(AuthError.PasswordMismatch, errors[AuthField.Confirmation])
    }

    @Test
    fun validVietnameseNameAndPasswordAreAccepted() {
        assertTrue(
            validateAuthForm(AuthMode.Register, name = "Nguyễn Hà", email = "ha+comnha@example.com", password = "bepnha24", confirmation = "bepnha24").isEmpty(),
        )
    }

    @Test
    fun loginDoesNotApplyNewRegistrationPasswordLengthPolicy() {
        assertFalse(validateAuthForm(AuthMode.Login, email = "ban@example.com", password = "old").containsKey(AuthField.Password))
    }

    @Test
    fun resetOnlyValidatesEmailAndNeverRequiresAPassword() {
        assertTrue(validateAuthForm(AuthMode.ResetPassword, email = "ban@example.com").isEmpty())
    }
}
