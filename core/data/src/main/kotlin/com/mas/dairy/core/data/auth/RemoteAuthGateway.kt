package com.mas.dairy.core.data.auth

import com.mas.dairy.core.data.auth.dto.DeviceDto
import com.mas.dairy.core.data.auth.dto.LoginRequest
import com.mas.dairy.core.data.auth.dto.LogoutRequest
import com.mas.dairy.core.data.auth.dto.ProblemDto
import com.mas.dairy.core.data.auth.dto.RefreshRequest
import com.mas.dairy.core.data.auth.dto.TokenResponse
import com.mas.dairy.core.domain.model.AuthGatewayResult
import com.mas.dairy.core.domain.model.AuthTokens
import com.mas.dairy.core.domain.model.Credentials
import com.mas.dairy.core.domain.model.DeviceId
import com.mas.dairy.core.domain.model.DeviceInfo
import com.mas.dairy.core.domain.port.AuthGateway
import java.io.IOException
import java.time.Clock
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import retrofit2.Response

/** Adaptador HTTP del puerto [AuthGateway]. Traduce códigos HTTP a resultados del dominio. */
class RemoteAuthGateway(private val api: AuthApi, private val json: Json, private val clock: Clock) : AuthGateway {
    override suspend fun login(credentials: Credentials, device: DeviceInfo): AuthGatewayResult =
        call(onUnauthorized = AuthGatewayResult.InvalidCredentials) {
            api.login(LoginRequest(credentials.username, credentials.password, device.toDto()))
        }

    override suspend fun refresh(refreshToken: String, deviceId: DeviceId): AuthGatewayResult =
        call(onUnauthorized = AuthGatewayResult.SessionRejected) {
            api.refresh(RefreshRequest(refreshToken, deviceId.value))
        }

    override suspend fun logout(refreshToken: String) {
        try {
            api.logout(LogoutRequest(refreshToken))
        } catch (ignore: IOException) {
            // Mejor esfuerzo: sin señal, la sesión vence sola en el servidor.
        }
    }

    private suspend fun call(onUnauthorized: AuthGatewayResult, request: suspend () -> Response<TokenResponse>): AuthGatewayResult = try {
        map(request(), onUnauthorized)
    } catch (ignore: IOException) {
        AuthGatewayResult.NetworkUnavailable
    } catch (ignore: SerializationException) {
        AuthGatewayResult.UnexpectedError
    }

    private fun map(response: Response<TokenResponse>, onUnauthorized: AuthGatewayResult): AuthGatewayResult {
        val body = response.body()
        return when {
            response.isSuccessful && body != null -> AuthGatewayResult.Success(body.toDomain())
            isDeviceRevoked(response) -> AuthGatewayResult.DeviceRevoked
            response.code() == HTTP_UNAUTHORIZED -> onUnauthorized
            response.code() == HTTP_TOO_MANY_REQUESTS -> AuthGatewayResult.RateLimited
            else -> AuthGatewayResult.UnexpectedError
        }
    }

    private fun isDeviceRevoked(response: Response<*>): Boolean {
        val rejected = response.code() == HTTP_UNAUTHORIZED || response.code() == HTTP_FORBIDDEN
        val raw = if (rejected) response.errorBody()?.use { it.string() }.orEmpty() else ""
        return raw.isNotEmpty() && parseProblem(raw)?.code == DEVICE_REVOKED_CODE
    }

    /** Un cuerpo que no es problem+json (por ejemplo, la página de un proxy) nunca dispara el borrado. */
    private fun parseProblem(raw: String): ProblemDto? = try {
        json.decodeFromString(ProblemDto.serializer(), raw)
    } catch (ignore: SerializationException) {
        null
    } catch (ignore: IllegalArgumentException) {
        null
    }

    private fun TokenResponse.toDomain(): AuthTokens {
        val now = clock.instant()
        return AuthTokens(
            accessToken = accessToken,
            refreshToken = refreshToken,
            accessExpiresAt = now.plusSeconds(expiresInSeconds),
            refreshExpiresAt = now.plusSeconds(refreshExpiresInSeconds)
        )
    }

    private fun DeviceInfo.toDto() = DeviceDto(id = id.value, model = model, osVersion = osVersion, appVersion = appVersion)

    companion object {
        const val DEVICE_REVOKED_CODE = "device_revoked"
        private const val HTTP_UNAUTHORIZED = 401
        private const val HTTP_FORBIDDEN = 403
        private const val HTTP_TOO_MANY_REQUESTS = 429
    }
}
