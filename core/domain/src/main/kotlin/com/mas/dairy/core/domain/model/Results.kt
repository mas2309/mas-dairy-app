package com.mas.dairy.core.domain.model

/** Respuesta del servidor de autenticación, ya traducida al lenguaje del dominio. */
sealed interface AuthGatewayResult {
    data class Success(val tokens: AuthTokens) : AuthGatewayResult

    /** Usuario o contraseña incorrectos (el servidor no revela cuál). */
    data object InvalidCredentials : AuthGatewayResult

    /** El refresh token no es válido, venció o ya fue usado (código sesion_invalida). */
    data object SessionRejected : AuthGatewayResult

    /** El administrador revocó este celular (código dispositivo_revocado): hay que borrar los datos locales. */
    data object DeviceRevoked : AuthGatewayResult

    /** Demasiados intentos; el servidor pide esperar. */
    data object RateLimited : AuthGatewayResult

    /** Sin señal o el servidor no respondió. */
    data object NetworkUnavailable : AuthGatewayResult

    /** Cualquier otra respuesta inesperada. No incluye detalles para no filtrarlos a la interfaz. */
    data object UnexpectedError : AuthGatewayResult
}

sealed interface LoginResult {
    data object Success : LoginResult

    data object MissingFields : LoginResult

    data object InvalidCredentials : LoginResult

    data object RateLimited : LoginResult

    data object NetworkUnavailable : LoginResult

    /** El celular fue revocado: los datos locales ya se borraron. */
    data object DeviceRevoked : LoginResult

    data object UnexpectedError : LoginResult
}

sealed interface RefreshResult {
    data class Refreshed(val tokens: AuthTokens) : RefreshResult

    /** No hay sesión o el refresh venció/fue rechazado: los tokens se borraron y hay que iniciar sesión. */
    data object SignInRequired : RefreshResult

    /** El celular fue revocado: los datos locales ya se borraron. */
    data object DeviceRevoked : RefreshResult

    /** No se pudo renovar por falta de señal; la sesión local sigue vigente. */
    data object TemporarilyUnavailable : RefreshResult
}
