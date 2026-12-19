package com.pvlbndrnk.chat.auth.domain

import com.pvlbndrnk.chat.core.user.model.User

sealed interface AuthState {
    data object Restoring : AuthState
    data object RestoreFailed : AuthState
    data object LoggedOut : AuthState
    data class LoggedIn(val user: User) : AuthState
}
