package com.example.comnhalacanh.data.auth

// Secret-bearing classes deliberately do not generate data-class toString/copy methods.
class RegisterRequest(val displayName: String, val email: String, val password: String)
class LoginRequest(val email: String, val password: String)
class VerifyEmailRequest(val registrationId: String, val code: String)
class RefreshRequest(val refreshToken: String)
data class ResendVerificationRequest(val registrationId: String)

data class RegistrationDto(val registrationId: String, val expiresIn: Int, val resendAfter: Int, val message: String)
data class ResendVerificationDto(val expiresIn: Int, val resendAfter: Int)
data class VerificationDto(val status: String)
data class AuthUserDto(val id: String, val displayName: String, val email: String, val emailVerified: Boolean)
class TokenDto(
    val tokenType: String, val accessToken: String, val expiresIn: Int,
    val refreshToken: String, val refreshExpiresAt: String,
)
class LoginDto(
    val user: AuthUserDto, val tokenType: String, val accessToken: String, val expiresIn: Int,
    val refreshToken: String, val refreshExpiresAt: String,
)

data class AuthUser(val id: String, val displayName: String, val email: String, val emailVerified: Boolean)
data class PendingRegistration(val id: String, val expiresInSeconds: Int, val resendAfterSeconds: Int)
data class VerificationWindow(val expiresInSeconds: Int, val resendAfterSeconds: Int)
class SessionTokens(val accessToken: String, val expiresInSeconds: Int, val refreshToken: String, val refreshExpiresAt: String)
class LoginSession(val user: AuthUser, val tokens: SessionTokens)
