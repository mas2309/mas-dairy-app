package com.mas.dairy.core.data.auth

import com.mas.dairy.core.data.auth.dto.LoginRequest
import com.mas.dairy.core.data.auth.dto.LogoutRequest
import com.mas.dairy.core.data.auth.dto.RefreshRequest
import com.mas.dairy.core.data.auth.dto.TokenResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

interface AuthApi {
    @POST("api/v1/auth/login")
    suspend fun login(@Body body: LoginRequest): Response<TokenResponse>

    @POST("api/v1/auth/refresh")
    suspend fun refresh(@Body body: RefreshRequest): Response<TokenResponse>

    @POST("api/v1/auth/logout")
    suspend fun logout(@Body body: LogoutRequest): Response<Unit>
}
