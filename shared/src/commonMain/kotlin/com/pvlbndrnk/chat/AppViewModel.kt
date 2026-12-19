package com.pvlbndrnk.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pvlbndrnk.chat.auth.domain.AuthRepository
import com.pvlbndrnk.chat.auth.domain.AuthState
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class AppViewModel(
    private val authRepository: AuthRepository,
) : ViewModel() {
    val authState: StateFlow<AuthState> = authRepository.authState

    init {
        retryRestore()
    }

    fun retryRestore() {
        viewModelScope.launch {
            authRepository.restore()
        }
    }
}
