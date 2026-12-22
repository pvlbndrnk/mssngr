package com.pvlbndrnk.chat.auth.data

import com.pvlbndrnk.chat.auth.data.local.TokenStorage
import com.pvlbndrnk.chat.auth.data.remote.AuthApi
import com.pvlbndrnk.chat.auth.data.remote.model.LoginRequestDto
import com.pvlbndrnk.chat.auth.data.remote.model.TokenRequestDto
import com.pvlbndrnk.chat.auth.data.remote.model.UserRequestDto
import com.pvlbndrnk.chat.auth.domain.AuthRepository
import com.pvlbndrnk.chat.auth.domain.AuthState
import com.pvlbndrnk.chat.auth.domain.error.AuthException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.concurrent.Volatile
import kotlin.coroutines.cancellation.CancellationException

class AuthRepositoryImpl(
    private val authApi: AuthApi,
    private val tokenStorage: TokenStorage,
) : AuthRepository, TokenProvider {

    @Volatile
    override var accessToken: String? = null
        private set

    private val _authState = MutableStateFlow<AuthState>(AuthState.Restoring)
    override val authState: StateFlow<AuthState> = _authState.asStateFlow()

    override suspend fun register(username: String, password: String) {
        val request = UserRequestDto(username, password)
        authApi.register(request)
    }

    override suspend fun login(username: String, password: String) {
        val request = LoginRequestDto(username, password)
        val response = authApi.login(request)
        tokenStorage.write(response.refreshToken)
        accessToken = response.accessToken
        _authState.value = AuthState.LoggedIn(response.user.toUser())
    }

    override suspend fun logout() {
        tokenStorage.clear()
        markLoggedOut()
    }

    override suspend fun restore() {
        accessToken = null
        _authState.value = AuthState.Restoring
        try {
            refresh()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            _authState.compareAndSet(AuthState.Restoring, AuthState.RestoreFailed)
        }
    }

    override suspend fun refresh(): String? {
        val previousAccessToken = accessToken
        val refreshToken = tokenStorage.read()
        if (refreshToken == null) {
            markLoggedOut()
            return null
        }
        val response = try {
            authApi.refreshAccessToken(TokenRequestDto(refreshToken))
        } catch (_: AuthException.InvalidToken) {
            null
        }
        if (accessToken != previousAccessToken) return null
        if (response == null) {
            tokenStorage.clear()
            markLoggedOut()
            return null
        }
        accessToken = response.token
        _authState.value = AuthState.LoggedIn(response.user.toUser())
        return response.token
    }

    private fun markLoggedOut() {
        accessToken = null
        _authState.value = AuthState.LoggedOut
    }
}
