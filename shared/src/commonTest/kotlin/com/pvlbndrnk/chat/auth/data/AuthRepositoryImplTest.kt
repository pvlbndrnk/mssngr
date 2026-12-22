package com.pvlbndrnk.chat.auth.data

import com.pvlbndrnk.chat.auth.data.remote.model.LoginResponseDto
import com.pvlbndrnk.chat.auth.data.remote.model.TokenRequestDto
import com.pvlbndrnk.chat.auth.data.remote.model.UserResponseDto
import com.pvlbndrnk.chat.auth.domain.AuthState
import com.pvlbndrnk.chat.auth.domain.error.AuthException
import com.pvlbndrnk.chat.core.user.model.User
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class AuthRepositoryImplTest {

    private val authApi = FakeAuthApi()
    private val tokenStorage = FakeTokenStorage(token = "refresh")
    private val repository = AuthRepositoryImpl(authApi, tokenStorage)

    @Test
    fun initialState_isRestoringWithoutAccessToken() {
        assertEquals(AuthState.Restoring, repository.authState.value)
        assertNull(repository.accessToken)
    }

    @Test
    fun restore_success_loggedIn() = runTest {
        repository.restore()

        assertEquals(AuthState.LoggedIn(USER), repository.authState.value)
        assertEquals("access2", repository.accessToken)
        assertEquals(listOf(TokenRequestDto("refresh")), authApi.refreshRequests)
        assertEquals("refresh", tokenStorage.token)
    }

    @Test
    fun restore_invalidToken_clearsStorage_loggedOut() = runTest {
        authApi.onRefresh = { throw AuthException.InvalidToken() }

        repository.restore()

        assertEquals(AuthState.LoggedOut, repository.authState.value)
        assertNull(tokenStorage.token)
        assertNull(repository.accessToken)
    }

    @Test
    fun restore_networkFailure_restoreFailed_storageKept() = runTest {
        authApi.onRefresh = { throw IOException("connection reset") }

        repository.restore()

        assertEquals(AuthState.RestoreFailed, repository.authState.value)
        assertEquals("refresh", tokenStorage.token)
    }

    @Test
    fun restore_serverError_restoreFailed_storageKept() = runTest {
        authApi.onRefresh = { throw IllegalStateException("HTTP 500") }

        repository.restore()

        assertEquals(AuthState.RestoreFailed, repository.authState.value)
        assertEquals("refresh", tokenStorage.token)
    }

    @Test
    fun restore_cancelled_rethrowsWithoutRestoreFailed() = runTest {
        authApi.onRefresh = { throw CancellationException("scope closed") }

        assertFailsWith<CancellationException> { repository.restore() }

        assertEquals(AuthState.Restoring, repository.authState.value)
    }

    @Test
    fun restore_noRefreshToken_loggedOut_noApiCall() = runTest {
        tokenStorage.token = null

        repository.restore()

        assertEquals(AuthState.LoggedOut, repository.authState.value)
        assertEquals(emptyList(), authApi.refreshRequests)
    }

    @Test
    fun restore_withAccessTokenInMemory_stillCallsApi() = runTest {
        repository.login("alice", "secret")
        val refreshResponse = authApi.onRefresh
        var stateDuringRefresh: AuthState? = null
        var accessTokenDuringRefresh: String? = "not refreshed"
        authApi.onRefresh = {
            stateDuringRefresh = repository.authState.value
            accessTokenDuringRefresh = repository.accessToken
            refreshResponse()
        }

        repository.restore()

        assertEquals(1, authApi.refreshRequests.size)
        assertEquals(AuthState.Restoring, stateDuringRefresh)
        assertNull(accessTokenDuringRefresh)
        assertEquals(AuthState.LoggedIn(USER), repository.authState.value)
        assertEquals("access2", repository.accessToken)
    }

    @Test
    fun login_savesRefreshToken_loggedIn_setsAccessToken() = runTest {
        tokenStorage.token = null

        repository.login("alice", "secret")

        assertEquals("refresh", tokenStorage.token)
        assertEquals(AuthState.LoggedIn(USER), repository.authState.value)
        assertEquals("access", repository.accessToken)
    }

    @Test
    fun logout_clearsStorageAndAccessToken_loggedOut() = runTest {
        repository.login("alice", "secret")

        repository.logout()

        assertNull(tokenStorage.token)
        assertNull(repository.accessToken)
        assertEquals(AuthState.LoggedOut, repository.authState.value)
    }

    @Test
    fun logout_storageFailure_rethrows_sessionKept() = runTest {
        repository.login("alice", "secret")
        tokenStorage.onClear = { throw IOException("disk error") }

        assertFailsWith<IOException> { repository.logout() }

        assertEquals(AuthState.LoggedIn(USER), repository.authState.value)
        assertEquals("access", repository.accessToken)
        assertEquals("refresh", tokenStorage.token)
    }

    @Test
    fun refresh_success_returnsAndStoresNewAccessToken() = runTest {
        repository.login("alice", "secret")

        assertEquals("access2", repository.refresh())

        assertEquals("access2", repository.accessToken)
        assertEquals(AuthState.LoggedIn(USER), repository.authState.value)
    }

    @Test
    fun refresh_invalidToken_returnsNull_clearsEverything() = runTest {
        repository.login("alice", "secret")
        authApi.onRefresh = { throw AuthException.InvalidToken() }

        assertNull(repository.refresh())

        assertNull(repository.accessToken)
        assertNull(tokenStorage.token)
        assertEquals(AuthState.LoggedOut, repository.authState.value)
    }

    @Test
    fun refresh_failure_rethrows_stateAndStorageKept() = runTest {
        repository.login("alice", "secret")
        authApi.onRefresh = { throw IOException("connection reset") }

        assertFailsWith<IOException> { repository.refresh() }

        assertEquals(AuthState.LoggedIn(USER), repository.authState.value)
        assertEquals("access", repository.accessToken)
        assertEquals("refresh", tokenStorage.token)
    }

    @Test
    fun logoutDuringRefresh_staysLoggedOut() = runTest {
        val finishRefresh = startRefreshAsAlice()

        repository.logout()
        finishRefresh.complete(Unit)
        advanceUntilIdle()

        assertEquals(AuthState.LoggedOut, repository.authState.value)
        assertNull(repository.accessToken)
        assertNull(tokenStorage.token)
    }

    @Test
    fun otherUserLoginDuringRefresh_refreshSucceeds_newSessionKept() = runTest {
        val finishRefresh = startRefreshAsAlice()

        loginAsBob()
        finishRefresh.complete(Unit)
        advanceUntilIdle()

        assertBobSession()
    }

    @Test
    fun otherUserLoginDuringRefresh_refreshRejected_newSessionKept() = runTest {
        val finishRefresh = startRefreshAsAlice()

        loginAsBob()
        finishRefresh.completeExceptionally(AuthException.InvalidToken())
        advanceUntilIdle()

        assertBobSession()
    }

    @Test
    fun otherUserLoginDuringRestore_restoreFails_newSessionKept() = runTest {
        val finishRefresh = CompletableDeferred<Unit>()
        authApi.onRefresh = {
            finishRefresh.await()
            throw IOException("connection reset")
        }
        launch { repository.restore() }
        runCurrent()

        loginAsBob()
        finishRefresh.complete(Unit)
        advanceUntilIdle()

        assertBobSession()
    }

    @Test
    fun ordinaryAccess_doesNotReadStorage() = runTest {
        repository.login("alice", "secret")

        assertEquals("access", repository.accessToken)

        assertEquals(0, tokenStorage.readCalls)
    }

    private suspend fun TestScope.startRefreshAsAlice(): CompletableDeferred<Unit> {
        repository.login("alice", "secret")
        val finishRefresh = CompletableDeferred<Unit>()
        val refreshResponse = authApi.onRefresh
        authApi.onRefresh = {
            finishRefresh.await()
            refreshResponse()
        }
        launch { assertNull(repository.refresh()) }
        runCurrent()
        assertEquals(1, authApi.refreshRequests.size)
        return finishRefresh
    }

    private suspend fun loginAsBob() {
        authApi.loginResponse = LoginResponseDto(
            user = UserResponseDto(id = "7", username = "bob"),
            accessToken = "bob-access",
            refreshToken = "bob-refresh",
            accessTokenExpiresInSeconds = 900,
        )
        repository.login("bob", "secret")
    }

    private fun assertBobSession() {
        val expected = Triple(AuthState.LoggedIn(User("7", "bob")), "bob-access", "bob-refresh")
        assertEquals<Any>(
            expected,
            Triple(repository.authState.value, repository.accessToken, tokenStorage.token),
        )
    }

    private companion object {
        val USER = User(id = "42", username = "alice")
    }
}
