package com.pvlbndrnk.chat.auth.data

import com.pvlbndrnk.chat.auth.data.remote.AuthApi
import com.pvlbndrnk.chat.auth.data.remote.model.LoginRequestDto
import com.pvlbndrnk.chat.auth.data.remote.model.LoginResponseDto
import com.pvlbndrnk.chat.auth.data.remote.model.TokenRequestDto
import com.pvlbndrnk.chat.auth.data.remote.model.TokenResponseDto
import com.pvlbndrnk.chat.auth.data.remote.model.UserRequestDto
import com.pvlbndrnk.chat.auth.data.remote.model.UserResponseDto

class FakeAuthApi : AuthApi {

    private val user = UserResponseDto(id = "42", username = "alice")

    val refreshRequests = mutableListOf<TokenRequestDto>()

    var loginResponse = LoginResponseDto(
        user = user,
        accessToken = "access",
        refreshToken = "refresh",
        accessTokenExpiresInSeconds = 900,
    )

    var onRefresh: suspend () -> TokenResponseDto = {
        TokenResponseDto(user, token = "access2", expiresIn = 900)
    }

    override suspend fun register(request: UserRequestDto): UserResponseDto = user

    override suspend fun login(request: LoginRequestDto): LoginResponseDto = loginResponse

    override suspend fun refreshAccessToken(request: TokenRequestDto): TokenResponseDto {
        refreshRequests += request
        return onRefresh()
    }
}
