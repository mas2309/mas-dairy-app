package com.mas.dairy.core.domain.usecase

import com.mas.dairy.core.domain.model.AuthGatewayResult
import com.mas.dairy.core.domain.model.AuthTokens
import com.mas.dairy.core.domain.model.RefreshResult
import com.mas.dairy.core.domain.port.AuthGateway
import com.mas.dairy.core.domain.port.DeviceInfoProvider
import com.mas.dairy.core.domain.port.TokenStore
import java.time.Clock
import java.time.Instant
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Renueva el access token con el refresh rotativo.
 *
 * El refresh token se puede usar una sola vez: si dos peticiones intentaran renovar a la vez,
 * la segunda reutilizaría un token ya usado y el servidor revocaría toda la sesión. Por eso la
 * renovación va detrás de un Mutex y, si otra petición ya renovó, se devuelven los tokens nuevos
 * sin llamar al servidor.
 */
class RefreshSessionUseCase(
    private val gateway: AuthGateway,
    private val tokenStore: TokenStore,
    private val deviceInfoProvider: DeviceInfoProvider,
    private val wipeLocalData: WipeLocalDataUseCase,
    private val clock: Clock
) {
    private val mutex = Mutex()

    /** @param staleAccessToken el access token que el servidor rechazó, o null para forzar la renovación. */
    suspend operator fun invoke(staleAccessToken: String? = null): RefreshResult = mutex.withLock {
        val current = tokenStore.read() ?: return@withLock RefreshResult.SignInRequired
        val now = clock.instant()

        if (alreadyRefreshedByAnotherCall(current, staleAccessToken, now)) {
            return@withLock RefreshResult.Refreshed(current)
        }
        if (!current.isRefreshValid(now)) {
            tokenStore.clear()
            return@withLock RefreshResult.SignInRequired
        }
        renew(current)
    }

    private fun alreadyRefreshedByAnotherCall(current: AuthTokens, staleAccessToken: String?, now: Instant): Boolean =
        staleAccessToken != null && current.accessToken != staleAccessToken && current.isAccessValid(now)

    private suspend fun renew(current: AuthTokens): RefreshResult {
        val deviceId = deviceInfoProvider.current().id
        return when (val result = gateway.refresh(current.refreshToken, deviceId)) {
            is AuthGatewayResult.Success -> {
                tokenStore.save(result.tokens)
                RefreshResult.Refreshed(result.tokens)
            }

            AuthGatewayResult.DeviceRevoked -> {
                wipeLocalData()
                RefreshResult.DeviceRevoked
            }

            AuthGatewayResult.SessionRejected, AuthGatewayResult.InvalidCredentials -> {
                tokenStore.clear()
                RefreshResult.SignInRequired
            }

            AuthGatewayResult.NetworkUnavailable,
            AuthGatewayResult.RateLimited,
            AuthGatewayResult.UnexpectedError
            -> RefreshResult.TemporarilyUnavailable
        }
    }
}
