package com.mas.dairy.core.data.auth

import com.mas.dairy.core.domain.model.AuthGatewayResult
import com.mas.dairy.core.domain.model.AuthTokens
import com.mas.dairy.core.domain.model.Credentials
import com.mas.dairy.core.domain.model.DeviceId
import com.mas.dairy.core.domain.model.DeviceInfo
import com.mas.dairy.core.domain.port.AuthGateway
import java.security.SecureRandom
import java.time.Clock
import java.time.Duration
import java.util.Base64
import kotlinx.coroutines.delay

/**
 * Servidor simulado para desarrollar sin backend. Solo se usa en builds debug
 * (BuildConfig.USE_FAKE_AUTH); en release R8 lo elimina.
 *
 * - Contraseña [DEMO_PASSWORD] con cualquier usuario: login correcto.
 * - Usuario [REVOKED_USER]: simula un dispositivo revocado (prueba el borrado remoto).
 */
class FakeAuthGateway(private val clock: Clock) : AuthGateway {
    private val random = SecureRandom()

    @Volatile
    private var revoked = false

    override suspend fun login(credentials: Credentials, device: DeviceInfo): AuthGatewayResult {
        delay(SIMULATED_LATENCY_MS)
        return when {
            credentials.username == REVOKED_USER -> AuthGatewayResult.DeviceRevoked.also { revoked = true }
            credentials.password == DEMO_PASSWORD -> AuthGatewayResult.Success(issue()).also { revoked = false }
            else -> AuthGatewayResult.InvalidCredentials
        }
    }

    override suspend fun refresh(refreshToken: String, deviceId: DeviceId): AuthGatewayResult {
        delay(SIMULATED_LATENCY_MS)
        return if (revoked) AuthGatewayResult.DeviceRevoked else AuthGatewayResult.Success(issue())
    }

    override suspend fun logout(refreshToken: String) = Unit

    private fun issue(): AuthTokens {
        val now = clock.instant()
        return AuthTokens(
            accessToken = randomToken(),
            refreshToken = randomToken(),
            accessExpiresAt = now.plus(ACCESS_TTL),
            refreshExpiresAt = now.plus(REFRESH_TTL)
        )
    }

    private fun randomToken(): String {
        val bytes = ByteArray(TOKEN_BYTES)
        random.nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    companion object {
        const val DEMO_PASSWORD = "demo1234"
        const val REVOKED_USER = "revocado"
        private const val SIMULATED_LATENCY_MS = 400L
        private const val TOKEN_BYTES = 32
        private val ACCESS_TTL: Duration = Duration.ofMinutes(10)
        private val REFRESH_TTL: Duration = Duration.ofDays(30)
    }
}
