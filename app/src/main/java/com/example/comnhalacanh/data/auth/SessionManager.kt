package com.example.comnhalacanh.data.auth

import com.example.comnhalacanh.data.network.AuthFailure
import com.example.comnhalacanh.data.network.AuthFailureKind
import com.example.comnhalacanh.data.network.AuthResult
import com.example.comnhalacanh.ui.auth.AuthSessionState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.format.DateTimeParseException

data class LogoutResult(
    val serverConfirmed: Boolean,
)

sealed interface AuthorizedCallResult<out T> {
    data class Success<T>(val value: T) : AuthorizedCallResult<T>
    data class Failure(val error: AuthFailure, val sessionExpired: Boolean = false) : AuthorizedCallResult<Nothing>
}

/**
 * Coordinates authentication session state, RAM-only access tokens, encrypted refresh token
 * persistence, single-flight token refresh, and generation-guarded state transitions.
 */
class SessionManager(
    private val authRepository: AuthRepository,
    private val tokenStore: TokenStore,
    private val clockEpochMillis: () -> Long = { System.currentTimeMillis() },
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) {
    private val stateLock = Any()
    private val refreshMutex = Mutex()

    private val _sessionState = MutableStateFlow<AuthSessionState>(AuthSessionState.Restoring)
    val sessionState: StateFlow<AuthSessionState> = _sessionState.asStateFlow()

    private val _logoutNotice = MutableStateFlow<Boolean>(false)
    /** True when the most recent logout cleared local data without server confirmation. */
    val unconfirmedLogoutNotice: StateFlow<Boolean> = _logoutNotice.asStateFlow()

    @Volatile private var accessToken: String? = null
    @Volatile private var refreshToken: String? = null
    @Volatile private var refreshExpiresAt: String? = null
    @Volatile private var currentUserId: String? = null
    @Volatile private var sessionGeneration: Long = 0L
    @Volatile private var uncertainRefresh: Boolean = false

    private var activeJob: Job? = null
    private var inFlightRefresh: Pair<Long, CompletableDeferred<AuthResult<SessionTokens>>>? = null

    fun currentAccessToken(): String? = accessToken

    fun isSessionUncertain(): Boolean = uncertainRefresh

    fun dismissLogoutNotice() {
        _logoutNotice.value = false
    }

    /** Restores a persisted session at app launch. Safe to call again on retry. */
    fun restore() {
        val generation: Long
        synchronized(stateLock) {
            activeJob?.cancel()
            generation = sessionGeneration
            // If we already have a refreshed RAM access token (only /me failed earlier),
            // retry /me without consuming the refresh token again.
            val existingAccess = accessToken
            if (existingAccess != null && !uncertainRefresh) {
                activeJob = scope.launch { fetchMeWithExistingAccess(existingAccess, generation) }
                return
            }
            if (uncertainRefresh) {
                return
            }
            _sessionState.value = AuthSessionState.Restoring
            activeJob = scope.launch { performRestore(generation) }
        }
    }

    private suspend fun performRestore(generation: Long) {
        val stored = when (val read = tokenStore.load()) {
            TokenStoreRead.Empty -> {
                if (isCurrent(generation)) {
                    clearRamLocked()
                    _sessionState.value = AuthSessionState.Guest
                }
                return
            }
            is TokenStoreRead.Corrupted -> {
                if (isCurrent(generation)) {
                    clearLocal(generation)
                    _sessionState.value = AuthSessionState.Guest
                }
                return
            }
            is TokenStoreRead.Found -> read.session
        }

        if (isExpired(stored.refreshExpiresAt)) {
            if (isCurrent(generation)) {
                clearLocal(generation)
                _sessionState.value = AuthSessionState.Guest
            }
            return
        }

        if (!isCurrent(generation)) return
        refreshToken = stored.refreshToken
        refreshExpiresAt = stored.refreshExpiresAt
        currentUserId = stored.userId

        when (val refreshResult = executeSingleFlightRefresh(stored.refreshToken, generation)) {
            is AuthResult.Success -> {
                val tokens = refreshResult.value
                if (!isCurrent(generation)) return
                fetchMeWithExistingAccess(tokens.accessToken, generation)
            }
            is AuthResult.Failure -> {
                if (!isCurrent(generation)) return
                when (refreshResult.error.kind) {
                    AuthFailureKind.Unauthenticated,
                    AuthFailureKind.Forbidden,
                    AuthFailureKind.InvalidInput -> {
                        clearLocal(generation)
                        _sessionState.value = AuthSessionState.Guest
                    }
                    else -> {
                        _sessionState.value = AuthSessionState.SessionUnavailable(refreshResult.error)
                    }
                }
            }
        }
    }

    /** Retries only GET /v1/me when refresh already succeeded and saved new tokens. */
    fun retryMe() {
        val generation: Long
        val token: String?
        synchronized(stateLock) {
            generation = sessionGeneration
            token = accessToken
            if (token == null) {
                if (!uncertainRefresh) restore()
                return
            }
            activeJob?.cancel()
            activeJob = scope.launch { fetchMeWithExistingAccess(token, generation) }
        }
    }

    private suspend fun fetchMeWithExistingAccess(token: String, generation: Long) {
        when (val meResult = authRepository.me(token)) {
            is AuthResult.Success -> {
                val user = meResult.value
                synchronized(stateLock) {
                    if (!isCurrent(generation)) return
                    currentUserId = user.id
                    val rt = refreshToken
                    val exp = refreshExpiresAt
                    if (rt != null && exp != null) {
                        tokenStore.save(StoredSession(rt, exp, user.id))
                    }
                    _sessionState.value = AuthSessionState.Authenticated(user)
                }
            }
            is AuthResult.Failure -> {
                if (!isCurrent(generation)) return
                when (meResult.error.kind) {
                    AuthFailureKind.Unauthenticated,
                    AuthFailureKind.Forbidden -> {
                        clearLocal(generation)
                        _sessionState.value = AuthSessionState.Guest
                    }
                    else -> {
                        // Keep newly saved refresh token and RAM access token so user can retry /me.
                        _sessionState.value = AuthSessionState.SessionUnavailable(meResult.error)
                    }
                }
            }
        }
    }

    /** Authenticates with email/password, persists refresh token atomically before reporting success. */
    suspend fun login(email: String, password: String): AuthResult<AuthUser> {
        val loginGeneration: Long
        synchronized(stateLock) {
            activeJob?.cancel()
            activeJob = null
            loginGeneration = ++sessionGeneration
            uncertainRefresh = false
            _logoutNotice.value = false
        }

        val result = authRepository.login(email, password)
        if (!isCurrent(loginGeneration)) {
            // Another login or logout happened while this request was in flight.
            if (result is AuthResult.Success) {
                revokeBestEffort(result.value.tokens.refreshToken)
            }
            return AuthResult.Failure(AuthFailure(AuthFailureKind.Unknown))
        }

        return when (result) {
            is AuthResult.Failure -> result
            is AuthResult.Success -> {
                val session = result.value
                val saved = tokenStore.save(
                    StoredSession(
                        refreshToken = session.tokens.refreshToken,
                        refreshExpiresAt = session.tokens.refreshExpiresAt,
                        userId = session.user.id,
                    ),
                )
                if (!saved) {
                    // Never claim login success if persisting the refresh token fails.
                    revokeBestEffort(session.tokens.refreshToken)
                    clearLocal(loginGeneration)
                    return AuthResult.Failure(AuthFailure(AuthFailureKind.Unavailable, retryable = true))
                }
                synchronized(stateLock) {
                    if (!isCurrent(loginGeneration)) {
                        revokeBestEffort(session.tokens.refreshToken)
                        return AuthResult.Failure(AuthFailure(AuthFailureKind.Unknown))
                    }
                    accessToken = session.tokens.accessToken
                    refreshToken = session.tokens.refreshToken
                    refreshExpiresAt = session.tokens.refreshExpiresAt
                    currentUserId = session.user.id
                    uncertainRefresh = false
                    _sessionState.value = AuthSessionState.Authenticated(session.user)
                }
                AuthResult.Success(session.user)
            }
        }
    }

    /** Clears local session immediately, cancels active work, and revokes on server when online. */
    suspend fun logout(isOnline: Boolean = true): LogoutResult {
        val tokenToRevoke: String?
        synchronized(stateLock) {
            sessionGeneration++
            activeJob?.cancel()
            activeJob = null
            inFlightRefresh?.second?.cancel()
            inFlightRefresh = null
            tokenToRevoke = refreshToken ?: (tokenStore.load() as? TokenStoreRead.Found)?.session?.refreshToken
            clearRamLocked()
            tokenStore.clear()
            uncertainRefresh = false
            _logoutNotice.value = false
            _sessionState.value = AuthSessionState.Guest
        }

        if (!isOnline || tokenToRevoke.isNullOrBlank()) {
            _logoutNotice.value = !isOnline
            return LogoutResult(serverConfirmed = false)
        }

        val confirmed = when (authRepository.logout(tokenToRevoke)) {
            is AuthResult.Success -> true
            is AuthResult.Failure -> false
        }
        _logoutNotice.value = !confirmed
        return LogoutResult(serverConfirmed = confirmed)
    }

    /** Clears local session without network call (e.g., user chooses "Sign in again" from SessionUnavailable). */
    fun resetToGuest() {
        synchronized(stateLock) {
            sessionGeneration++
            activeJob?.cancel()
            activeJob = null
            inFlightRefresh?.second?.cancel()
            inFlightRefresh = null
            clearRamLocked()
            tokenStore.clear()
            uncertainRefresh = false
            _sessionState.value = AuthSessionState.Guest
        }
    }

    /**
     * Executes a safe (idempotent, read-only) authorized request with single-flight refresh on 401.
     * Replays at most once with a fresh access token. Never retries POST/chat automatically.
     */
    suspend fun <T> executeSafeAuthorized(
        call: suspend (accessToken: String) -> AuthResult<T>,
    ): AuthorizedCallResult<T> {
        val generation: Long
        val initialToken: String
        synchronized(stateLock) {
            generation = sessionGeneration
            initialToken = accessToken
                ?: return AuthorizedCallResult.Failure(
                    AuthFailure(AuthFailureKind.Unauthenticated),
                    sessionExpired = true,
                )
        }

        val first = call(initialToken)
        if (first is AuthResult.Success) return AuthorizedCallResult.Success(first.value)
        val firstFailure = (first as AuthResult.Failure).error
        if (firstFailure.kind != AuthFailureKind.Unauthenticated) {
            return AuthorizedCallResult.Failure(firstFailure)
        }

        if (!isCurrent(generation)) {
            return AuthorizedCallResult.Failure(firstFailure, sessionExpired = true)
        }

        // If another concurrent call already refreshed this same session generation, reuse the new token.
        val currentToken = synchronized(stateLock) {
            if (!isCurrent(generation)) return AuthorizedCallResult.Failure(firstFailure, sessionExpired = true)
            accessToken
        }
        val tokenForRetry = if (currentToken != null && currentToken != initialToken) {
            currentToken
        } else {
            val rt = refreshToken
                ?: return AuthorizedCallResult.Failure(firstFailure, sessionExpired = true)
            if (uncertainRefresh) {
                return AuthorizedCallResult.Failure(
                    AuthFailure(AuthFailureKind.Unauthenticated),
                    sessionExpired = false,
                )
            }
            when (val refreshed = executeSingleFlightRefresh(rt, generation)) {
                is AuthResult.Success -> refreshed.value.accessToken
                is AuthResult.Failure -> {
                    val expired = refreshed.error.kind == AuthFailureKind.Unauthenticated ||
                        refreshed.error.kind == AuthFailureKind.Forbidden
                    if (expired && isCurrent(generation)) {
                        clearLocal(generation)
                        _sessionState.value = AuthSessionState.Guest
                    }
                    return AuthorizedCallResult.Failure(refreshed.error, sessionExpired = expired)
                }
            }
        }

        if (!isCurrent(generation)) {
            return AuthorizedCallResult.Failure(firstFailure, sessionExpired = true)
        }

        // Replay the safe request at most once.
        return when (val second = call(tokenForRetry)) {
            is AuthResult.Success -> AuthorizedCallResult.Success(second.value)
            is AuthResult.Failure -> AuthorizedCallResult.Failure(
                second.error,
                sessionExpired = second.error.kind == AuthFailureKind.Unauthenticated,
            )
        }
    }

    private suspend fun executeSingleFlightRefresh(
        tokenToUse: String,
        generation: Long,
    ): AuthResult<SessionTokens> {
        val deferred: CompletableDeferred<AuthResult<SessionTokens>>
        val isOwner: Boolean
        refreshMutex.withLock {
            val existing = inFlightRefresh
            if (existing != null && existing.first == generation && existing.second.isActive) {
                deferred = existing.second
                isOwner = false
            } else {
                deferred = CompletableDeferred()
                inFlightRefresh = generation to deferred
                isOwner = true
            }
        }

        if (!isOwner) {
            return try {
                deferred.await()
            } catch (e: CancellationException) {
                throw e
            }
        }

        try {
            val result = authRepository.refresh(tokenToUse)
            synchronized(stateLock) {
                if (!isCurrent(generation)) {
                    // Logout or account switch happened mid-refresh; never resurrect old session.
                    if (result is AuthResult.Success) {
                        revokeBestEffort(result.value.refreshToken)
                    }
                    val cancelled = AuthResult.Failure(AuthFailure(AuthFailureKind.Unknown))
                    deferred.complete(cancelled)
                    return cancelled
                }
                when (result) {
                    is AuthResult.Success -> {
                        val tokens = result.value
                        val saved = tokenStore.save(
                            StoredSession(
                                refreshToken = tokens.refreshToken,
                                refreshExpiresAt = tokens.refreshExpiresAt,
                                userId = currentUserId,
                            ),
                        )
                        if (!saved) {
                            revokeBestEffort(tokens.refreshToken)
                            clearLocalLocked()
                            _sessionState.value = AuthSessionState.Guest
                            val fail = AuthResult.Failure(AuthFailure(AuthFailureKind.Unavailable, retryable = true))
                            deferred.complete(fail)
                            return fail
                        }
                        accessToken = tokens.accessToken
                        refreshToken = tokens.refreshToken
                        refreshExpiresAt = tokens.refreshExpiresAt
                        uncertainRefresh = false
                    }
                    is AuthResult.Failure -> {
                        if (result.error.kind == AuthFailureKind.Timeout ||
                            result.error.kind == AuthFailureKind.Network
                        ) {
                            // Lost response: do not automatically retry a possibly-consumed refresh token.
                            uncertainRefresh = true
                        }
                    }
                }
            }
            deferred.complete(result)
            return result
        } catch (e: CancellationException) {
            deferred.cancel(e)
            throw e
        } finally {
            refreshMutex.withLock {
                if (inFlightRefresh?.second === deferred) {
                    inFlightRefresh = null
                }
            }
        }
    }

    private fun revokeBestEffort(token: String) {
        scope.launch {
            runCatching { authRepository.logout(token) }
        }
    }

    private fun isCurrent(generation: Long): Boolean = synchronized(stateLock) {
        sessionGeneration == generation
    }

    private fun clearLocal(generation: Long) {
        synchronized(stateLock) {
            if (sessionGeneration == generation) {
                clearLocalLocked()
            }
        }
    }

    private fun clearLocalLocked() {
        clearRamLocked()
        tokenStore.clear()
        uncertainRefresh = false
    }

    private fun clearRamLocked() {
        accessToken = null
        refreshToken = null
        refreshExpiresAt = null
        currentUserId = null
    }

    private fun isExpired(rfc3339: String): Boolean = try {
        Instant.parse(rfc3339).toEpochMilli() <= clockEpochMillis()
    } catch (_: DateTimeParseException) {
        true
    }
}
