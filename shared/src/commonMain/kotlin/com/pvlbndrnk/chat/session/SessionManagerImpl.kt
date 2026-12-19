package com.pvlbndrnk.chat.session

import com.pvlbndrnk.chat.core.user.model.User
import com.pvlbndrnk.chat.auth.data.local.TokenStorage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SessionManagerImpl(
    private val tokenStorage: TokenStorage,
) : SessionManager {

    private val _accessToken = MutableStateFlow<String?>(null)
    override val accessToken: String?
        get() = _accessToken.value
    private val _sessionState = MutableStateFlow<SessionState>(SessionState.Restoring)
    override val sessionState: StateFlow<SessionState> = _sessionState.asStateFlow()

    override suspend fun startSession(user: User, accessToken: String, refreshToken: String) {
        tokenStorage.write(refreshToken)
        setAccessToken(user, accessToken)
    }

    override suspend fun clearSession() {
        tokenStorage.clear()
        markUnauthenticated()
    }

    override suspend fun readRefreshToken(): String? = tokenStorage.read()

    override fun setAccessToken(user: User, accessToken: String) {
        _accessToken.value = accessToken
        _sessionState.value = SessionState.Authenticated(user)
    }

    override fun markUnauthenticated() {
        _accessToken.value = null
        _sessionState.value = SessionState.Unauthenticated
    }

    override fun markRestoring() {
        _accessToken.value = null
        _sessionState.value = SessionState.Restoring
    }

    override fun markRestoreFailed() {
        _accessToken.value = null
        _sessionState.value = SessionState.RestoreFailed
    }
}
