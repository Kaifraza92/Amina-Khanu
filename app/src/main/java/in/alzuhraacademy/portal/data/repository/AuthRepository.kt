package `in`.alzuhraacademy.portal.data.repository

import `in`.alzuhraacademy.portal.core.security.SecureTokenStore
import `in`.alzuhraacademy.portal.core.security.StoredSessionUser
import `in`.alzuhraacademy.portal.data.local.AlZuhraDatabase
import `in`.alzuhraacademy.portal.data.local.MediaDiskCache
import `in`.alzuhraacademy.portal.data.local.PreferencesStore
import `in`.alzuhraacademy.portal.data.remote.ChatApiService
import `in`.alzuhraacademy.portal.data.remote.dto.AuthUserDto
import `in`.alzuhraacademy.portal.data.remote.dto.LoginRequestDto
import `in`.alzuhraacademy.portal.data.remote.dto.SsoExchangeRequestDto
import `in`.alzuhraacademy.portal.push.PushTokenManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

sealed class AuthState {
    data object Checking : AuthState()
    data class Authenticated(val user: StoredSessionUser, val token: String) : AuthState()
    data class Unauthenticated(val kickedNotice: String? = null) : AuthState()
}

class AuthRepository(
    private val apiService: ChatApiService,
    private val secureTokenStore: SecureTokenStore,
    private val database: AlZuhraDatabase,
    private val mediaDiskCache: MediaDiskCache,
    private val preferencesStore: PreferencesStore,
    private val pushTokenManager: PushTokenManager
) {
    private val _authState = MutableStateFlow<AuthState>(AuthState.Checking)
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    suspend fun verifyExistingSession() {
        val savedToken = secureTokenStore.getDeviceToken()
        val savedUser = secureTokenStore.getStoredUser()
        if (savedToken.isNullOrBlank()) {
            _authState.value = AuthState.Unauthenticated()
            return
        }

        // Optimistically restore if offline while verifying with server
        if (savedUser != null) {
            secureTokenStore.syncCookieToWebView(savedToken, preferencesStore.getSnapshot().darkTheme)
        }

        try {
            val response = apiService.verifySession()
            val body = response.body()
            if (response.isSuccessful && body?.success == true && body.user != null) {
                val canonicalUser = body.user.toStoredUser()
                val canonicalToken = body.user.token?.takeIf { it.isNotBlank() } ?: savedToken
                secureTokenStore.saveSession(canonicalToken, canonicalUser)
                secureTokenStore.syncCookieToWebView(canonicalToken, preferencesStore.getSnapshot().darkTheme)
                _authState.value = AuthState.Authenticated(canonicalUser, canonicalToken)
                syncPostAuthState()
            } else if (response.code() == 401) {
                handleSessionKicked()
            } else if (savedUser != null) {
                // Transient server error — keep cached offline session accessible
                _authState.value = AuthState.Authenticated(savedUser, savedToken)
            } else {
                _authState.value = AuthState.Unauthenticated()
            }
        } catch (_: Exception) {
            // Offline mode: allow reading archived Room circles & messages
            if (savedUser != null) {
                _authState.value = AuthState.Authenticated(savedUser, savedToken)
            } else {
                _authState.value = AuthState.Unauthenticated()
            }
        }
    }

    suspend fun loginWithCredentials(username: String, password: String): Result<StoredSessionUser> {
        val cleanUser = username.trim()
        if (cleanUser.isEmpty() || password.isEmpty()) {
            return Result.failure(IllegalArgumentException("Please enter both username and password."))
        }
        return try {
            val response = apiService.login(
                body = LoginRequestDto(username = cleanUser, password = password)
            )
            val body = response.body()
            if (response.isSuccessful && body?.success == true && !body.token.isNullOrBlank() && body.user != null) {
                val user = body.user.toStoredUser()
                secureTokenStore.saveSession(body.token, user)
                secureTokenStore.syncCookieToWebView(body.token, preferencesStore.getSnapshot().darkTheme)
                _authState.value = AuthState.Authenticated(user, body.token)
                syncPostAuthState()
                Result.success(user)
            } else {
                val msg = body?.error ?: body?.message ?: "Invalid credentials (HTTP ${response.code()})"
                Result.failure(IllegalStateException(msg))
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Network error: ${e.message ?: "Unable to connect"}"))
        }
    }

    /**
     * Exchanges the alzuhra://auth callback parameters passing BOTH sso_token and token
     * so auth.php reuses the portal's active device_session without revoking it.
     */
    suspend fun exchangeSsoCallback(ssoToken: String, deviceToken: String?): Result<StoredSessionUser> {
        if (ssoToken.isBlank()) {
            return Result.failure(IllegalArgumentException("Missing SSO token in callback."))
        }
        return try {
            val response = apiService.ssoExchange(
                body = SsoExchangeRequestDto(
                    ssoToken = ssoToken,
                    token = deviceToken?.takeIf { it.isNotBlank() }
                )
            )
            val body = response.body()
            val finalToken = body?.token?.takeIf { it.isNotBlank() } ?: deviceToken
            if (response.isSuccessful && body?.success == true && !finalToken.isNullOrBlank() && body.user != null) {
                val user = body.user.toStoredUser()
                secureTokenStore.saveSession(finalToken, user)
                secureTokenStore.syncCookieToWebView(finalToken, preferencesStore.getSnapshot().darkTheme)
                _authState.value = AuthState.Authenticated(user, finalToken)
                syncPostAuthState()
                Result.success(user)
            } else {
                val msg = body?.error ?: "SSO sign-in expired or invalid. Please sign in again."
                Result.failure(IllegalStateException(msg))
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException("SSO exchange failed: ${e.message ?: "Network error"}"))
        }
    }

    suspend fun logout() {
        try {
            pushTokenManager.unsubscribeAndDeleteToken()
        } catch (_: Exception) {
            // Proceed with logout cleanup
        }
        try {
            apiService.logout()
        } catch (_: Exception) {
            // Proceed with local wipe even if offline
        }
        wipeAllLocalSessionData()
        _authState.value = AuthState.Unauthenticated(kickedNotice = null)
    }

    suspend fun handleSessionKicked() {
        if (_authState.value is AuthState.Unauthenticated &&
            (_authState.value as AuthState.Unauthenticated).kickedNotice != null
        ) {
            return
        }
        try {
            pushTokenManager.unsubscribeAndDeleteToken()
        } catch (_: Exception) {
            // Best effort
        }
        wipeAllLocalSessionData()
        _authState.value = AuthState.Unauthenticated(
            kickedNotice = "You were signed out because your account was logged in on another device."
        )
    }

    fun clearKickoutNotice() {
        if (_authState.value is AuthState.Unauthenticated) {
            _authState.value = AuthState.Unauthenticated(kickedNotice = null)
        }
    }

    private suspend fun wipeAllLocalSessionData() = withContext(Dispatchers.IO) {
        secureTokenStore.clearAll()
        database.clearAllTables()
        mediaDiskCache.clearMediaCache()
        preferencesStore.clearSessionScopedPreferences()
    }

    private suspend fun syncPostAuthState() {
        try {
            val prefsRes = apiService.getNotificationPreferences()
            val body = prefsRes.body()
            if (prefsRes.isSuccessful && body?.success == true) {
                preferencesStore.setNotificationsEnabled(body.notificationsEnabled)
                preferencesStore.setMutedBatches(body.mutedBatches.toSet())
            }
        } catch (_: Exception) {
            // Non-fatal
        }
        try {
            pushTokenManager.fetchAndRegisterFcmToken()
        } catch (_: Exception) {
            // Non-fatal
        }
    }

    private fun AuthUserDto.toStoredUser(): StoredSessionUser = StoredSessionUser(
        id = id,
        role = role.lowercase(),
        username = username,
        name = name.ifBlank { username },
        avatar = avatar
    )
}
