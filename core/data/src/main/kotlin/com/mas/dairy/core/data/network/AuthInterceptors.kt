package com.mas.dairy.core.data.network

import com.mas.dairy.core.domain.model.RefreshResult
import com.mas.dairy.core.domain.port.TokenStore
import com.mas.dairy.core.domain.usecase.RefreshSessionUseCase
import kotlinx.coroutines.runBlocking
import okhttp3.Authenticator
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route

private const val AUTHORIZATION = "Authorization"
private const val BEARER = "Bearer "

/** Agrega el access token vigente a cada petición de la API (excepto las de /auth). */
class BearerTokenInterceptor(private val tokenStore: TokenStore) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val token = runBlocking { tokenStore.read() }?.accessToken
        val request = chain.request()
        if (token == null || request.header(AUTHORIZATION) != null) return chain.proceed(request)
        return chain.proceed(request.newBuilder().header(AUTHORIZATION, BEARER + token).build())
    }
}

/**
 * Ante un 401, renueva el access token con el refresh rotativo y reintenta la petición una sola vez.
 * Si el servidor informa que el dispositivo fue revocado, el caso de uso ya ejecutó el borrado remoto
 * y aquí solo se abandona la petición.
 */
class TokenRefreshAuthenticator(private val refreshSession: RefreshSessionUseCase) : Authenticator {
    override fun authenticate(route: Route?, response: Response): Request? {
        if (response.priorResponse != null) return null // ya se reintentó una vez
        val stale = response.request.header(AUTHORIZATION)?.removePrefix(BEARER)
        return when (val result = runBlocking { refreshSession(stale) }) {
            is RefreshResult.Refreshed ->
                response.request
                    .newBuilder()
                    .header(AUTHORIZATION, BEARER + result.tokens.accessToken)
                    .build()

            RefreshResult.SignInRequired, RefreshResult.DeviceRevoked, RefreshResult.TemporarilyUnavailable -> null
        }
    }
}
