package com.pvlbndrnk.chat.auth.presentation

import com.pvlbndrnk.chat.auth.data.AuthRepositoryImpl
import com.pvlbndrnk.chat.auth.data.FakeAuthApi
import com.pvlbndrnk.chat.auth.data.FakeTokenStorage
import com.pvlbndrnk.chat.auth.domain.AuthState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest {

    private val authRepository = AuthRepositoryImpl(FakeAuthApi(), FakeTokenStorage())
    private val viewModel = AuthViewModel(authRepository)

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun login_success_clearsForm() = runTest {
        viewModel.onUsernameChange("alice")
        viewModel.onPasswordChange("secret")

        viewModel.onSubmit()
        advanceUntilIdle()

        assertIs<AuthState.LoggedIn>(authRepository.authState.value)
        assertEquals(AuthUiState(), viewModel.uiState.value)
    }
}
