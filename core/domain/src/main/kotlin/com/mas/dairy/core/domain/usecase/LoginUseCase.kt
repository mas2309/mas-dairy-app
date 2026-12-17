package com.mas.dairy.core.domain.usecase

import com.mas.dairy.core.domain.model.AuthGatewayResult
import com.mas.dairy.core.domain.model.Credentials
import com.mas.dairy.core.domain.model.LoginResult
import com.mas.dairy.core.domain.port.AuthGateway
import com.mas.dairy.core.domain.port.DeviceInfoProvider
import com.mas.dairy.core.domain.port.TokenStore

/** Inicia sesión enviando el identificador del dispositivo y guarda los tokens cifrados. */
class LoginUseCase(
    private val gateway: AuthGateway,
    private val tokenStore: TokenStore,
    private val deviceInfoProvider: DeviceInfoProvider,
    private val wipeLocalData: WipeLocalDataUseCase
) {
    suspend operator fun invoke(credentials: Credentials): LoginResult {
        if (!credentials.isComplete) return LoginResult.MissingFields

        return when (val result = gateway.login(credentials, deviceInfoProvider.current())) {
            is AuthGatewayResult.Success -> {
                tokenStore.save(result.tokens)
                LoginResult.Success
            }

            AuthGatewayResult.InvalidCredentials, AuthGatewayResult.SessionRejected -> LoginResult.InvalidCredentials

            AuthGatewayResult.RateLimited -> LoginResult.RateLimited

            AuthGatewayResult.NetworkUnavailable -> LoginResult.NetworkUnavailable

            AuthGatewayResult.DeviceRevoked -> {
                wipeLocalData()
                LoginResult.DeviceRevoked
            }

            AuthGatewayResult.UnexpectedError -> LoginResult.UnexpectedError
        }
    }
}
