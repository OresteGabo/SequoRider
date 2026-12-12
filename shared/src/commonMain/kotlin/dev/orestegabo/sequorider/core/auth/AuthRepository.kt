package dev.orestegabo.sequorider.core.auth

import dev.orestegabo.sequorider.core.network.RiderRequestSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class AuthRepository(
    private val authApiClient: AuthApiClient,
    private val sessionStore: AuthSessionStore,
    private val secureSessionCache: SecureSessionCache,
) {
    private val sessionMutex = Mutex()
    private var workspace: Workspace? = null
    private val sessionEndState = MutableStateFlow<RiderSessionEnd?>(null)
    internal val sessionEnd = sessionEndState.asStateFlow()

    private class Workspace(val originToken: String, val riderId: String) {
        var needsProfileValidation = false
    }

    suspend fun testAccountsAvailable() = authApiClient.testAccountsAvailable()
    suspend fun loginWithTestAccount(username:String,password:String): CurrentUser = sessionMutex.withLock {
        startWorkspace(authApiClient.loginWithTestAccount(username,password))
    }

    suspend fun developmentAccess(): DevelopmentRiderAccess = authApiClient.developmentAccess()

    suspend fun loginWithFixture(accountKey: String): CurrentUser = sessionMutex.withLock {
        val expectedId = when (accountKey) {
            "senam" -> "local-ops-v1-rider-senam"
            "komlan" -> "local-ops-v1-rider-komlan"
            else -> error("Local fixture account is unavailable.")
        }
        startWorkspace(authApiClient.loginWithFixture(accountKey), expectedId)
    }

    suspend fun loginWithGoogle(idToken: String): CurrentUser = sessionMutex.withLock {
        if (idToken.isBlank()) throw GoogleIdTokenMissingException()
        startWorkspace(authApiClient.loginWithGoogle(idToken).session)
    }

    suspend fun restoreSavedSession(): CurrentUser? = sessionMutex.withLock {
        val session = sessionStore.get() ?: return@withLock null
        val riderId = workspace?.riderId ?: sessionStore.getRememberedUser()?.id
        withSessionValidation {
            val user = try {
                validateProfile(session, riderId)
            } catch (error: AuthApiException) {
                if (error.statusCode != 401) throw error
                refreshSession(session, riderId)
            }
            if (workspace == null) {
                workspace = Workspace(requireNotNull(sessionStore.get()).accessToken, user.id)
                sessionEndState.value = null
            }
            user
        }
    }

    internal fun requestSession(originToken: String?): RiderRequestSession = RiderRequestSession(
        accessToken = {
            sessionMutex.withLock { workspaceSession(originToken)?.accessToken }
        },
        refreshAfterUnauthorized = { rejectedToken ->
            sessionMutex.withLock {
                val current = workspaceSession(originToken) ?: return@withLock null
                if (current.accessToken != rejectedToken) return@withLock current.accessToken

                withSessionValidation {
                    refreshSession(current, workspace?.riderId)
                    sessionStore.get()?.accessToken
                }
            }
        },
        isCurrent = {
            sessionMutex.withLock { originToken != null && workspace?.originToken == originToken }
        },
    )

    suspend fun currentUser(): CurrentUser? = sessionMutex.withLock {
        val session = sessionStore.get() ?: return@withLock null
        withSessionValidation { validateProfile(session, workspace?.riderId) }
    }
    suspend fun getRememberedUser(): CurrentUser? = sessionStore.getRememberedUser()
    suspend fun hasCachedRefreshToken(): Boolean = secureSessionCache.hasCachedRefreshToken()

    suspend fun logout() = sessionMutex.withLock { endSession() }
    fun close() { authApiClient.close() }

    private suspend fun workspaceSession(originToken: String?): AuthSession? {
        val current = workspace?.takeIf { it.originToken == originToken } ?: return null
        val session = sessionStore.get() ?: return null
        if (current.needsProfileValidation) withSessionValidation { validateProfile(session, current.riderId) }
        return session
    }

    private suspend fun startWorkspace(session: AuthSession, expectedUserId: String? = null): CurrentUser {
        val user = try {
            verifiedUser(session, expectedUserId)
        } catch (error: Exception) {
            // A Google exchange can create a device session before Rider verifies the courier role.
            withContext(NonCancellable) { revokeSession(session) }
            throw error
        }
        withContext(NonCancellable) {
            try {
                saveTokens(session)
                sessionStore.saveRememberedUser(user)
                workspace = Workspace(session.accessToken, user.id)
                sessionEndState.value = null
            } catch (error: Exception) {
                try { clearSession() } finally { revokeSession(session) }
                throw error
            }
        }
        return user
    }

    private suspend fun refreshSession(session: AuthSession, riderId: String?): CurrentUser =
        withContext(NonCancellable) {
            val refreshed = authApiClient.refreshSession(session.refreshToken)
            // Persist rotation before profile validation, so an unavailable /me does not lose the new token.
            workspace?.needsProfileValidation = true
            saveTokens(refreshed)
            validateProfile(refreshed, riderId)
        }

    private suspend fun validateProfile(session: AuthSession, riderId: String?): CurrentUser {
        val user = verifiedUser(session, riderId)
        sessionStore.saveRememberedUser(user)
        workspace?.needsProfileValidation = false
        return user
    }

    private suspend fun verifiedUser(session: AuthSession, expectedUserId: String?): CurrentUser {
        val user = authApiClient.currentUser(session.accessToken)
        if (!user.active || !user.status.equals("ACTIVE", ignoreCase = true) ||
            user.id.isBlank() || (expectedUserId != null && user.id != expectedUserId)) {
            throw AuthApiException(403, AuthUserMessage.RiderAccountUnavailable)
        }
        if (!user.hasRiderAccess()) throw AuthApiException(403, AuthUserMessage.RiderRoleRequired)
        return user
    }

    private suspend inline fun <T> withSessionValidation(block: () -> T): T = try {
        block()
    } catch (error: AuthApiException) {
        if (error.statusCode in setOf(401, 403, 404)) endSession(error.userMessage)
        throw error
    }

    private suspend fun endSession(message: AuthUserMessage? = null) = withContext(NonCancellable) {
        val originToken = workspace?.originToken
        var session: AuthSession? = null
        try {
            session = sessionStore.get()
        } finally {
            try {
                clearSession()
            } finally {
                sessionEndState.value = if (originToken != null && message != null) RiderSessionEnd(originToken, message) else null
                session?.let { revokeSession(it) }
            }
        }
    }

    private suspend fun revokeSession(session: AuthSession) {
        try {
            authApiClient.logout(session.refreshToken)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // The local workspace remains closed if the service cannot revoke the device session.
        }
    }

    private suspend fun saveTokens(session: AuthSession) {
        sessionStore.save(session)
        secureSessionCache.cache(session)
    }
    private suspend fun clearSession() {
        workspace = null
        try { sessionStore.clear() } finally { secureSessionCache.clearSession() }
    }
}

internal class RiderSessionEnd(val originToken: String, val message: AuthUserMessage)

class GoogleIdTokenMissingException : Exception(AuthUserMessage.GoogleSignInTemporarilyUnavailable.name)
