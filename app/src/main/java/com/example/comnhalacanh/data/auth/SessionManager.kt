package com.example.comnhalacanh.data.auth

import com.example.comnhalacanh.data.network.AuthFailure
import com.example.comnhalacanh.data.network.AuthFailureKind
import com.example.comnhalacanh.data.network.AuthResult
import com.example.comnhalacanh.domain.model.AppError
import com.example.comnhalacanh.domain.model.AppErrorKind
import com.example.comnhalacanh.domain.model.AppException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.OffsetDateTime

enum class SessionOperation { Google, Register, Login, Logout }

data class SessionState(
    val user: AuthUser? = null,
    val restoring: Boolean = false,
    val busy: Boolean = false,
    val message: String? = null,
    val failure: AuthFailure? = null,
    val operation: SessionOperation? = null,
)

/** Serializes login/refresh/logout. Refresh requests are never automatically replayed. */
class SessionManager(
    private val repository: AuthRepository,
    private val store: SessionStore,
    private val networkAvailable: () -> Boolean = { true },
    private val nowMillis: () -> Long = System::currentTimeMillis,
) {
    private val mutex = Mutex()
    private val mutableState = MutableStateFlow(SessionState(restoring = true))
    val state = mutableState.asStateFlow()
    private var current: StoredSession? = null

    suspend fun restore() = mutex.withLock {
        if (!mutableState.value.restoring) return@withLock
        try {
            current = store.read()
            val saved = current
            if (saved != null && (saved.refreshPending || OffsetDateTime.parse(saved.refreshExpiresAt).toInstant().toEpochMilli() <= nowMillis())) {
                forget("Phiên đã hết hạn. Vui lòng đăng nhập lại.")
            } else if (saved != null) {
                mutableState.value = SessionState(user = saved.user)
                validateProfile()
            }
        } catch (e: CancellationException) { throw e
        } catch (_: Exception) { forget("Không thể khôi phục phiên. Vui lòng đăng nhập lại.")
        } finally { mutableState.value = mutableState.value.copy(restoring = false) }
    }

    suspend fun signIn(getGoogleToken: suspend (nonce: String) -> String) = mutex.withLock {
        if (current != null) return@withLock
        mutableState.value = mutableState.value.copy(busy = true, message = null, failure = null, operation = SessionOperation.Google)
        try {
            when (val challenge = repository.googleChallenge()) {
                is AuthResult.Failure -> message(challenge.error)
                is AuthResult.Success -> {
                    val idToken = getGoogleToken(challenge.value.nonce)
                    when (val login = repository.googleLogin(idToken, challenge.value.challengeId)) {
                        is AuthResult.Failure -> message(login.error)
                        is AuthResult.Success -> persistOrRevoke(login.value)
                    }
                }
            }
        } catch (e: CancellationException) { throw e
        } catch (_: GoogleSignInCancelled) { /* User dismissal is not an authentication error. */
        } catch (_: GoogleSignInUnavailable) {
            mutableState.value = mutableState.value.copy(message = "Không tìm thấy tài khoản Google khả dụng trên thiết bị. Hãy kiểm tra tài khoản Google rồi thử lại.")
        } catch (_: Exception) { mutableState.value = mutableState.value.copy(message = "Không thể đăng nhập Google. Vui lòng thử lại.")
        } finally { mutableState.value = mutableState.value.copy(busy = false, restoring = false, operation = null) }
    }

    suspend fun register(displayName: String, email: String, password: String) = authenticateEmail(
        SessionOperation.Register,
        "Không thể tạo tài khoản lúc này. Vui lòng thử lại.",
    ) { repository.register(displayName, email, password) }

    suspend fun login(email: String, password: String) = authenticateEmail(
        SessionOperation.Login,
        "Không thể đăng nhập lúc này. Vui lòng thử lại.",
    ) { repository.login(email, password) }

    private suspend fun authenticateEmail(
        operation: SessionOperation,
        fallbackMessage: String,
        request: suspend () -> AuthResult<LoginSession>,
    ) = mutex.withLock {
        if (current != null) return@withLock
        mutableState.value = mutableState.value.copy(busy = true, message = null, failure = null, operation = operation)
        try {
            when (val result = request()) {
                is AuthResult.Failure -> message(result.error, emailCredentials = true)
                is AuthResult.Success -> persistOrRevoke(result.value)
            }
        } catch (e: CancellationException) { throw e
        } catch (_: Exception) {
            mutableState.value = mutableState.value.copy(message = fallbackMessage, failure = null)
        } finally { mutableState.value = mutableState.value.copy(busy = false, restoring = false, operation = null) }
    }

    fun clearMessage() {
        mutableState.value = mutableState.value.copy(message = null, failure = null)
    }

    suspend fun refreshProfile() = mutex.withLock {
        try {
            if (!mutableState.value.restoring && current != null) validateProfile()
        } catch (e: CancellationException) { throw e
        } catch (_: Exception) { forget("Không thể lưu phiên. Vui lòng đăng nhập lại.") }
    }

    /** Protected API callers can obtain a current token without concurrent refreshes. */
    suspend fun accessToken(): String? = mutex.withLock { ensureAccess()?.accessToken }

    /** Account-scoped callers must never receive the token of a newly signed-in user. */
    suspend fun accessTokenFor(accountId: String): String? = mutex.withLock {
        if (current?.user?.id != accountId) return@withLock null
        ensureAccess()?.takeIf { it.user.id == accountId }?.accessToken
    }

    /** A cached offline account is distinct from a guest, even when its access token expired. */
    suspend fun requireAccessTokenFor(accountId: String): String = mutex.withLock {
        fun unauthenticated(): Nothing = throw AppException(AppError(
            AppErrorKind.Unauthenticated, 401, "UNAUTHENTICATED", "Đăng nhập để dùng Bếp AI.", retryable = false,
        ))
        if (current?.user?.id != accountId) unauthenticated()
        val token = ensureAccess()?.accessToken
        if (token != null) return@withLock token
        if (current?.user?.id != accountId) unauthenticated()
        if (!networkAvailable()) throw AppException(AppError(
            AppErrorKind.Offline, code = "OFFLINE", userMessage = "Cần kết nối mạng để dùng Bếp AI.",
            isOffline = true,
        ))
        val failure = state.value.failure
        if (failure?.kind == AuthFailureKind.RateLimited) throw AppException(AppError(
            AppErrorKind.RateLimited, 429, "RATE_LIMITED", "Chưa thể gia hạn phiên. Vui lòng thử lại sau.",
            retryAfterSeconds = failure.retryAfterSeconds,
        ))
        throw AppException(AppError(AppErrorKind.ServiceUnavailable, 503, "SERVICE_UNAVAILABLE",
            "Chưa thể kiểm tra phiên đăng nhập. Vui lòng thử lại sau."))
    }

    /** A late 401 from an old request must never clear a newer session or another account. */
    suspend fun rejectAccessTokenFor(accountId: String, token: String) = mutex.withLock {
        if (current?.user?.id != accountId || current?.accessToken != token) return@withLock false
        forget("Phiên đã hết hạn. Vui lòng đăng nhập lại.")
        true
    }

    suspend fun logout() = mutex.withLock {
        val previous = current
        mutableState.value = mutableState.value.copy(busy = true, operation = SessionOperation.Logout)
        // Clear durable and in-memory state before the network call, including offline logout.
        forget(null)
        try {
            if (previous != null && repository.logout(previous.refreshToken) is AuthResult.Failure) {
                mutableState.value = mutableState.value.copy(message = "Đã đăng xuất trên thiết bị. Máy chủ chưa xác nhận thu hồi phiên.")
            }
        } finally { mutableState.value = mutableState.value.copy(busy = false, operation = null) }
    }

    private suspend fun validateProfile() {
        if (!networkAvailable()) return // Keep the cached account available for local reading.
        val session = ensureAccess() ?: return
        when (val result = repository.me(session.accessToken)) {
            is AuthResult.Success -> {
                if (result.value.id != session.user.id) { forget("Vui lòng đăng nhập lại."); return }
                val updated = StoredSession(result.value, session.accessToken, session.accessExpiresAt, session.refreshToken, session.refreshExpiresAt)
                store.write(updated); current = updated
                mutableState.value = SessionState(user = updated.user)
            }
            is AuthResult.Failure -> {
                if (result.error.kind in setOf(AuthFailureKind.Unauthenticated, AuthFailureKind.Forbidden)) {
                    val renewed = rotate() ?: return
                    when (val check = repository.me(renewed.accessToken)) {
                        is AuthResult.Success -> {
                            if (check.value.id != renewed.user.id) forget("Vui lòng đăng nhập lại.")
                            else mutableState.value = SessionState(user = check.value)
                        }
                        is AuthResult.Failure -> {
                            if (check.error.kind in setOf(AuthFailureKind.Unauthenticated, AuthFailureKind.Forbidden)) forget("Phiên đã hết hạn. Vui lòng đăng nhập lại.")
                            else message(check.error)
                        }
                    }
                } else message(result.error) // Network loss does not erase a usable cached session.
            }
        }
    }

    private suspend fun ensureAccess(): StoredSession? {
        val saved = current ?: return null
        val now = nowMillis()
        if (OffsetDateTime.parse(saved.refreshExpiresAt).toInstant().toEpochMilli() <= now) { forget("Phiên đã hết hạn. Vui lòng đăng nhập lại."); return null }
        // No rotation has been attempted: retaining this refresh token is safe.
        // Never return an expired access token to a protected API caller.
        if (!networkAvailable()) return saved.takeIf { it.accessExpiresAt > now }
        if (saved.refreshNotBeforeMillis > now) return saved.takeIf { it.accessExpiresAt > now }
        return if (saved.accessExpiresAt > now + 30_000) saved else rotate()
    }

    private suspend fun rotate(): StoredSession? {
        val saved = current ?: return null
        if (!networkAvailable()) return null
        if (saved.refreshNotBeforeMillis > nowMillis()) return null
        // If the process dies after the server rotates but before saving, never replay the old refresh token.
        store.write(saved.pending())
        try {
            when (val result = repository.refresh(saved.refreshToken)) {
                is AuthResult.Success -> {
                    try { persist(saved.user, result.value) }
                    catch (e: Exception) {
                        withContext(NonCancellable) { repository.logout(result.value.refreshToken) }
                        throw e
                    }
                }
                is AuthResult.Failure -> {
                    if (result.error.httpStatus == 429) {
                        deferRefresh(saved, result.error)
                        return null
                    } else forget("Không thể gia hạn phiên. Vui lòng đăng nhập lại.")
                }
            }
        } catch (e: CancellationException) {
            withContext(NonCancellable) { forget("Vui lòng đăng nhập lại.") }; throw e
        } catch (_: Exception) { forget("Không thể lưu phiên. Vui lòng đăng nhập lại.") }
        return current
    }

    /** A 429 from the auth middleware is returned before refresh rotation consumes the token. */
    private suspend fun deferRefresh(saved: StoredSession, error: AuthFailure) {
        val retrySeconds = (error.retryAfterSeconds ?: 30L).coerceIn(1L, 3600L)
        val restored = StoredSession(
            saved.user,
            saved.accessToken,
            saved.accessExpiresAt,
            saved.refreshToken,
            saved.refreshExpiresAt,
            refreshPending = false,
            refreshNotBeforeMillis = nowMillis() + retrySeconds * 1000L,
        )
        store.write(restored)
        current = restored
        mutableState.value = SessionState(user = restored.user)
        message(error)
    }

    private suspend fun persist(user: AuthUser, tokens: SessionTokens) {
        val saved = StoredSession(user, tokens.accessToken, nowMillis() + tokens.expiresInSeconds * 1000L, tokens.refreshToken, tokens.refreshExpiresAt)
        store.write(saved); current = saved
        mutableState.value = SessionState(user = user)
    }

    private suspend fun persistOrRevoke(login: LoginSession) {
        try { persist(login.user, login.tokens) }
        catch (e: Exception) {
            withContext(NonCancellable) { repository.logout(login.tokens.refreshToken) }
            throw e
        }
    }

    private suspend fun forget(message: String?) {
        current = null
        mutableState.value = SessionState(message = message, busy = mutableState.value.busy)
        try { store.clear() }
        catch (e: CancellationException) { throw e }
        catch (_: Exception) { mutableState.value = SessionState(message = "Không thể dọn tệp phiên trên thiết bị. Vui lòng thử lại.") }
    }
    private fun message(error: AuthFailure, emailCredentials: Boolean = false) {
        val text = when {
            error.httpStatus == 409 -> "Email này đã thuộc tài khoản khác. Hãy đăng nhập bằng phương thức hiện có."
            emailCredentials && error.httpStatus == 401 -> "Email hoặc mật khẩu không đúng."
            emailCredentials && error.kind == AuthFailureKind.InvalidInput -> "Vui lòng kiểm tra lại thông tin đã nhập."
            error.kind == AuthFailureKind.Forbidden -> "Tài khoản hiện không thể đăng nhập."
            error.kind == AuthFailureKind.RateLimited -> "Bạn thao tác hơi nhanh. Vui lòng thử lại sau."
            error.kind == AuthFailureKind.Unauthenticated -> "Phiên đã hết hạn. Vui lòng đăng nhập lại."
            else -> "Chưa kết nối được máy chủ. Vui lòng thử lại."
        }
        mutableState.value = mutableState.value.copy(message = text, failure = error)
    }
}

class GoogleSignInCancelled : Exception()
class GoogleSignInUnavailable : Exception()
