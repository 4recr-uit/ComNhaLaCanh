package com.example.comnhalacanh.data.auth

// Secret-bearing classes deliberately do not generate data-class toString/copy methods.
class ForgotPasswordRequest(val email: String)
class ResetPasswordRequest(val token: String, val password: String)
class RegisterRequest(val displayName: String, val email: String, val password: String)
class LoginRequest(val email: String, val password: String)
class RefreshRequest(val refreshToken: String)
class GoogleLoginRequest(val idToken: String, val challengeId: String)
class GoogleChallenge(val challengeId: String, val nonce: String, val expiresIn: Int)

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
class SessionTokens(val accessToken: String, val expiresInSeconds: Int, val refreshToken: String, val refreshExpiresAt: String)
class LoginSession(val user: AuthUser, val tokens: SessionTokens)
