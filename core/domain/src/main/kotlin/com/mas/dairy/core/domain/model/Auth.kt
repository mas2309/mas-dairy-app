package com.mas.dairy.core.domain.model

import java.time.Instant

/** Identificador estable de la instalación (UUID aleatorio, no un identificador de hardware). */
@JvmInline
value class DeviceId(val value: String) {
    init {
        require(value.isNotBlank()) { "El identificador del dispositivo no puede estar vacío" }
    }
}

/** Datos del celular que se envían al iniciar sesión para registrarlo en el servidor. */
data class DeviceInfo(val id: DeviceId, val model: String, val osVersion: String, val appVersion: String)

/** Usuario y contraseña tal como los escribe el recolector. Nunca se imprime la contraseña. */
class Credentials(username: String, val password: String) {
    val username: String = username.trim()

    val isComplete: Boolean
        get() = username.isNotEmpty() && password.isNotEmpty()

    override fun toString(): String = "Credentials(username=$username, password=***)"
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
