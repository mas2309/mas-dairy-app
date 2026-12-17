package com.mas.dairy.core.domain.port

import com.mas.dairy.core.domain.model.AuthGatewayResult
import com.mas.dairy.core.domain.model.AuthTokens
import com.mas.dairy.core.domain.model.Credentials
import com.mas.dairy.core.domain.model.DeviceId
import com.mas.dairy.core.domain.model.DeviceInfo
import kotlinx.coroutines.flow.Flow

/** Puerto de salida hacia la API de autenticación (/api/v1/auth/...). */
interface AuthGateway {
    suspend fun login(credentials: Credentials, device: DeviceInfo): AuthGatewayResult

    suspend fun refresh(refreshToken: String, deviceId: DeviceId): AuthGatewayResult

    /** Revoca la sesión en el servidor. Es de mejor esfuerzo: si no hay señal, se ignora. */
    suspend fun logout(refreshToken: String)
}

/** Almacén cifrado de tokens. La implementación usa una clave del Android Keystore. */
interface TokenStore {
    fun observe(): Flow<AuthTokens?>

    suspend fun read(): AuthTokens?

    suspend fun save(tokens: AuthTokens)

    suspend fun clear()
}

/** Entrega la información del celular para registrarlo en el servidor. */
fun interface DeviceInfoProvider {
    suspend fun current(): DeviceInfo
}

/**
 * Borra todo lo que la app guarda en el celular: base de datos cifrada, archivos, tokens, claves
 * y trabajos programados. Se usa cuando el administrador revoca el dispositivo.
 */
fun interface LocalDataWiper {
    suspend fun wipeAll()
}
