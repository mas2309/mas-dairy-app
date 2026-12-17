package com.mas.dairy.core.domain.usecase

import com.mas.dairy.core.domain.model.AuthTokens
import com.mas.dairy.core.domain.model.SessionState
import com.mas.dairy.core.domain.port.TokenStore
import java.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Indica si el recolector puede usar la app. La sesión sigue válida sin señal mientras el
 * refresh token no haya vencido (hasta 30 días), aunque el access token ya haya expirado.
 */
class ObserveSessionUseCase(private val tokenStore: TokenStore, private val clock: Clock) {
    operator fun invoke(): Flow<SessionState> = tokenStore.observe().map(::toState)

    fun toState(tokens: AuthTokens?): SessionState = when {
        tokens == null -> SessionState.SignedOut
        tokens.isRefreshValid(clock.instant()) -> SessionState.SignedIn(tokens.refreshExpiresAt)
        else -> SessionState.Expired
    }
}
