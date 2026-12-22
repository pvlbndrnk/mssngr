package com.pvlbndrnk.chat.presentation.chat

import com.pvlbndrnk.chat.auth.data.AuthRepositoryImpl
import com.pvlbndrnk.chat.auth.data.FakeAuthApi
import com.pvlbndrnk.chat.auth.data.FakeTokenStorage
import com.pvlbndrnk.chat.auth.domain.AuthState
import com.pvlbndrnk.chat.data.remote.ChatSocketService
import com.pvlbndrnk.chat.data.remote.MessageService
import com.pvlbndrnk.chat.domain.model.Message
import com.pvlbndrnk.chat.util.Resource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.io.IOException
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModelTest {

    private val tokenStorage = FakeTokenStorage()
    private val authRepository = AuthRepositoryImpl(FakeAuthApi(), tokenStorage)
    private val authStatesOnSocketClose = mutableListOf<AuthState>()
    private val chatSocketService = FakeChatSocketService(
        onClose = { authStatesOnSocketClose += authRepository.authState.value },
    )
    private val viewModel = ChatViewModel(FakeMessageService(), chatSocketService, authRepository)

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun logout_success_closesSocketAfterLoggedOut() = runTest {
        authRepository.login("alice", "secret")

        viewModel.logout()
        advanceUntilIdle()

        assertEquals(listOf<AuthState>(AuthState.LoggedOut), authStatesOnSocketClose)
        assertNull(viewModel.chatState.value.errorMessage)
    }

    @Test
    fun logout_failure_showsError_socketKeptOpen() = runTest {
        authRepository.login("alice", "secret")
        tokenStorage.onClear = { throw IOException("disk error") }

        viewModel.logout()
        advanceUntilIdle()

        assertEquals("Couldn't log out. Try again.", viewModel.chatState.value.errorMessage)
        assertEquals(emptyList(), authStatesOnSocketClose)
    }

    @Test
    fun logout_success_clearsMessageInput() = runTest {
        authRepository.login("alice", "secret")
        viewModel.onMessageChange("draft")

        viewModel.logout()
        advanceUntilIdle()

        assertEquals("", viewModel.messageText.value)
    }

    @Test
    fun sendMessage_success_clearsMessageInput() = runTest {
        viewModel.onMessageChange("hello")

        viewModel.sendMessage()
        advanceUntilIdle()

        assertEquals(listOf("hello"), chatSocketService.sentMessages)
        assertEquals("", viewModel.messageText.value)
    }

    @Test
    fun sendMessage_failure_keepsMessageInput() = runTest {
        chatSocketService.isConnected = false
        viewModel.onMessageChange("hello")

        viewModel.sendMessage()
        advanceUntilIdle()

        assertEquals(listOf("hello"), chatSocketService.sentMessages)
        assertEquals("hello", viewModel.messageText.value)
    }

    private class FakeMessageService : MessageService {
        override suspend fun getAllMessages(): List<Message> = emptyList()
    }

    private class FakeChatSocketService(private val onClose: () -> Unit) : ChatSocketService {
        var isConnected = true
        val sentMessages = mutableListOf<String>()

        override suspend fun initSession(): Resource<Unit> = Resource.Success(Unit)
        override suspend fun closeSession() = onClose()
        override fun observeMessages(): Flow<Message> = emptyFlow()
        override suspend fun sendMessage(message: String): Boolean {
            sentMessages += message
            return isConnected
        }
    }
}
