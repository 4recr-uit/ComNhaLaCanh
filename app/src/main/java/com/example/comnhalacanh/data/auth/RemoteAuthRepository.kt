package com.example.comnhalacanh.data.auth

import com.example.comnhalacanh.data.network.*
import com.squareup.moshi.JsonDataException
import com.squareup.moshi.JsonEncodingException
import kotlinx.coroutines.CancellationException
import retrofit2.Response
import java.io.IOException
import java.net.SocketTimeoutException
import java.time.OffsetDateTime

class RemoteAuthRepository(private val api: AuthApi) : AuthRepository {
    private val errorAdapter = ApiClient.moshi.adapter(ApiErrorEnvelope::class.java)
    private val uuid = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")
    private val token = Regex("[A-Za-z0-9_-]{43}")
    private val base64UrlAlphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"

    override suspend fun googleChallenge(): AuthResult<GoogleChallenge> =
        execute(200, { api.googleChallenge() }) {
            require(uuid.matches(it.challengeId) && validToken(it.nonce) && it.expiresIn in 1..300)
            it
        }

    override suspend fun googleLogin(idToken: String, challengeId: String): AuthResult<LoginSession> {
        if (idToken.length !in 1..16384 || !uuid.matches(challengeId)) return invalidInput()
        return execute(200, { api.googleLogin(GoogleLoginRequest(idToken, challengeId)) }) {
            LoginSession(user(it.user), tokens(it.tokenType, it.accessToken, it.expiresIn, it.refreshToken, it.refreshExpiresAt))
        }
    }

    override suspend fun register(displayName: String, email: String, password: String): AuthResult<LoginSession> {
        if (!AuthPolicy.validName(displayName) || !AuthPolicy.validEmail(email) || !validPassword(password, registering = true)) return invalidInput()
        return execute(201, { api.register(RegisterRequest(AuthPolicy.trim(displayName), AuthPolicy.trim(email), password)) }) {
            LoginSession(user(it.user), tokens(it.tokenType, it.accessToken, it.expiresIn, it.refreshToken, it.refreshExpiresAt))
        }
    }
    override suspend fun login(email: String, password: String): AuthResult<LoginSession> {
        if (!AuthPolicy.validEmail(email) || !validPassword(password, registering = false)) return invalidInput()
        return execute(200, { api.login(LoginRequest(AuthPolicy.trim(email), password)) }) {
            LoginSession(user(it.user), tokens(it.tokenType, it.accessToken, it.expiresIn, it.refreshToken, it.refreshExpiresAt))
        }
    }
    override suspend fun refresh(refreshToken: String): AuthResult<SessionTokens> {
        if (!validToken(refreshToken)) return invalidInput()
        return execute(200, { api.refresh(RefreshRequest(refreshToken)) }) {
            tokens(it.tokenType, it.accessToken, it.expiresIn, it.refreshToken, it.refreshExpiresAt)
        }
    }
    override suspend fun logout(refreshToken: String): AuthResult<Unit> {
        if (!validToken(refreshToken)) return invalidInput()
        return execute(204, { api.logout(RefreshRequest(refreshToken)) }, allowEmpty = true) { Unit }
    }
    override suspend fun me(accessToken: String): AuthResult<AuthUser> {
        if (!validToken(accessToken)) return invalidInput()
        return execute(200, { api.me("Bearer $accessToken") }, transform = ::user)
    }

    suspend fun forgotPassword(email: String): AuthResult<Unit> {
        if (!AuthPolicy.validEmail(email)) return invalidInput()
        return execute(204, { api.forgotPassword(ForgotPasswordRequest(AuthPolicy.trim(email))) }, allowEmpty = true) { Unit }
    }

    suspend fun resetPassword(token: String, password: String): AuthResult<Unit> {
        if (!validToken(token) || !validPassword(password, registering = true)) return invalidInput()
        return execute(204, { api.resetPassword(ResetPasswordRequest(token, password)) }, allowEmpty = true) { Unit }
    }
    private fun validPassword(password: String, registering: Boolean) = AuthPolicy.validUnicode(password) &&
        AuthPolicy.codePoints(password) in (if (registering) AuthPolicy.MIN_PASSWORD_LENGTH else 1)..AuthPolicy.MAX_PASSWORD_LENGTH

    private fun user(dto: AuthUserDto): AuthUser {
        require(uuid.matches(dto.id) && AuthPolicy.validName(dto.displayName) && AuthPolicy.validEmail(dto.email))
        return AuthUser(dto.id, dto.displayName, dto.email, dto.emailVerified)
    }
    private fun tokens(type: String, access: String, expires: Int, refresh: String, until: String): SessionTokens {
        require(type == "Bearer" && validToken(access) && validToken(refresh) && expires in 1..AuthPolicy.ACCESS_TOKEN_SECONDS)
        OffsetDateTime.parse(until).toInstant() // Validate RFC 3339 now; SessionManager interprets expiry later.
        return SessionTokens(access, expires, refresh, until)
    }

    private fun validToken(value: String): Boolean {
        if (!token.matches(value)) return false
        // Raw base64url encoding of 32 bytes has 2 unused low bits in the last symbol.
        return (base64UrlAlphabet.indexOf(value.last()) and 0b11) == 0
    }

    private suspend fun <D, T> execute(
        status: Int, call: suspend () -> Response<D>, allowEmpty: Boolean = false, transform: (D) -> T,
    ): AuthResult<T> = try {
        val response = call()
        if (!response.isSuccessful) AuthResult.Failure(httpFailure(response))
        else if (response.code() != status) invalidResponse()
        else if (allowEmpty && status == 204) {
            // Retrofit intentionally has no body for HTTP 204.
            @Suppress("UNCHECKED_CAST")
            AuthResult.Success(Unit as T)
        } else {
            val body = response.body()
            if (body == null) invalidResponse() else AuthResult.Success(transform(body))
        }
    } catch (e: CancellationException) { throw e
    } catch (_: JsonDataException) { invalidResponse()
    } catch (_: JsonEncodingException) { invalidResponse()
    } catch (_: java.io.EOFException) { invalidResponse()
    } catch (_: SocketTimeoutException) { AuthResult.Failure(AuthFailure(AuthFailureKind.Timeout, retryable = true))
    } catch (_: IOException) { AuthResult.Failure(AuthFailure(AuthFailureKind.Network, retryable = true))
    } catch (_: IllegalArgumentException) { invalidResponse()
    } catch (_: java.time.format.DateTimeParseException) { invalidResponse() }

    private fun httpFailure(response: Response<*>): AuthFailure {
        // Bound error decoding; HTML/proxy errors and unknown codes still map by HTTP status.
        val dto = try {
            response.errorBody()?.use { body ->
                val source = body.source()
                source.request(16_385)
                if (source.buffer.size > 16_384) null else errorAdapter.fromJson(source.readUtf8())?.error
            }
        } catch (_: IOException) { null } catch (_: JsonDataException) { null }
        val kind = when (response.code()) {
            400 -> AuthFailureKind.InvalidInput
            401 -> AuthFailureKind.Unauthenticated
            403 -> AuthFailureKind.Forbidden
            429 -> AuthFailureKind.RateLimited
            408, 504 -> AuthFailureKind.Timeout
            in 500..599 -> AuthFailureKind.Unavailable
            else -> AuthFailureKind.Unknown
        }
        val retryable = kind in setOf(AuthFailureKind.RateLimited, AuthFailureKind.Timeout, AuthFailureKind.Unavailable)
        return AuthFailure(kind, retryable && (dto?.retryable != false),
            fieldErrors = dto?.fieldErrors.orEmpty().filterKeys { it in setOf("displayName", "email", "password") },
            requestId = dto?.requestId ?: response.headers()["X-Request-Id"],
            retryAfterSeconds = response.headers()["Retry-After"]?.toLongOrNull()?.takeIf { it >= 0 },
            httpStatus = response.code())
    }
    private fun invalidInput() = AuthResult.Failure(AuthFailure(AuthFailureKind.InvalidInput))
    private fun invalidResponse() = AuthResult.Failure(AuthFailure(AuthFailureKind.InvalidResponse))
}
