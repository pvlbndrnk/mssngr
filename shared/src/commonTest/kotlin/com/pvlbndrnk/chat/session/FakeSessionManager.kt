package com.pvlbndrnk.chat.session

import com.pvlbndrnk.chat.core.user.model.User
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class FakeSessionManager(
    override var accessToken: String? = null,
    var refreshToken: String? = null,
) : SessionManager {

    private val state = MutableStateFlow<SessionState>(SessionState.Unauthenticated)
    override val sessionState: StateFlow<SessionState> = state

    override suspend fun startSession(user: User, accessToken: String, refreshToken: String) {
        this.accessToken = accessToken
        this.refreshToken = refreshToken
        state.value = SessionState.Authenticated(user)
    }

    override suspend fun clearSession() {
        accessToken = null
        refreshToken = null
        state.value = SessionState.Unauthenticated
    }

    override suspend fun readRefreshToken(): String? = refreshToken

    override fun setAccessToken(user: User, accessToken: String) {
        this.accessToken = accessToken
        state.value = SessionState.Authenticated(user)
    }

    override fun markUnauthenticated() {
        state.value = SessionState.Unauthenticated
    }

    override fun markRestoring() {
        state.value = SessionState.Restoring
    }

    override fun markRestoreFailed() {
        state.value = SessionState.RestoreFailed
    }
}
