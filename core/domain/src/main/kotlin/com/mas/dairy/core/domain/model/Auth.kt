package com.mas.dairy.core.domain.model

import java.time.Instant

private const val DEVICE_ID_MIN = 16
private const val DEVICE_ID_MAX = 128

private fun isAllowedDeviceIdChar(c: Char): Boolean = c in 'a'..'z' || c in 'A'..'Z' || c in '0'..'9' || c == '-' || c == '_'

private fun isValidDeviceId(value: String): Boolean = value.length in DEVICE_ID_MIN..DEVICE_ID_MAX && value.all(::isAllowedDeviceIdChar)

/**
 * Identificador estable de la instalación (UUID aleatorio, no un identificador de hardware).
 * El servidor exige de 16 a 128 caracteres [A-Za-z0-9_-]. Tras un borrado remoto se genera uno nuevo.
 */
@JvmInline
value class DeviceId(val value: String) {
    init {
        require(isValidDeviceId(value)) { "Identificador de dispositivo inválido" }
    }
}

/** Datos del celular que se envían al iniciar sesión para registrarlo en el servidor. */
data class DeviceInfo(val id: DeviceId, val name: String)

/** Correo y contraseña tal como los escribe el recolector. Nunca se imprime la contraseña. */
class Credentials(email: String, val password: String) {
    val email: String = email.trim()

    val isComplete: Boolean
        get() = email.isNotEmpty() && password.isNotEmpty()

    override fun toString(): String = "Credentials(email=$email, password=***)"
}

/**
 * Par de tokens de la sesión. El access token vive minutos; el refresh token permite trabajar
 * sin señal hasta [refreshExpiresAt] (30 días en móvil) y rota en cada renovación.
 */
class AuthTokens(val accessToken: String, val refreshToken: String, val accessExpiresAt: Instant, val refreshExpiresAt: Instant) {
    fun isAccessValid(now: Instant): Boolean = now.isBefore(accessExpiresAt)

    fun isRefreshValid(now: Instant): Boolean = now.isBefore(refreshExpiresAt)

    override fun equals(other: Any?): Boolean = other is AuthTokens &&
        accessToken == other.accessToken &&
        refreshToken == other.refreshToken &&
        accessExpiresAt == other.accessExpiresAt &&
        refreshExpiresAt == other.refreshExpiresAt

    override fun hashCode(): Int = refreshToken.hashCode()

    override fun toString(): String = "AuthTokens(accessExpiresAt=$accessExpiresAt, refreshExpiresAt=$refreshExpiresAt)"
}

/** Estado de la sesión que la interfaz usa para decidir qué pantalla mostrar. */
sealed interface SessionState {
    /** No hay sesión guardada: mostrar login. */
    data object SignedOut : SessionState

    /** Hay sesión utilizable, aunque no haya señal. */
    data class SignedIn(val refreshExpiresAt: Instant) : SessionState

    /** El refresh venció: se pide login de nuevo en cuanto haya señal. */
    data object Expired : SessionState
}
