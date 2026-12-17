@file:OptIn(ExperimentalSerializationApi::class)

package com.mas.dairy.core.data.auth.dto

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// Contrato de /api/v1/auth definido por mas-dairy-service (docs/contrato-auth.md de ese repo).
// El servidor rechaza campos desconocidos (422): no agregar campos sin que el backend los acepte.

@Serializable
data class LoginRequest(
    @SerialName("email") val email: String,
    @SerialName("contrasena") val password: String,
    @SerialName("dispositivo") val device: DeviceDto,
    @EncodeDefault @SerialName("cliente") val client: String = "movil"
) {
    override fun toString(): String = "LoginRequest(email=$email, contrasena=***, dispositivo=$device)"
}

@Serializable
data class DeviceDto(
    @SerialName("identificador") val id: String,
    @SerialName("nombre") val name: String? = null,
    @EncodeDefault @SerialName("plataforma") val platform: String = "android"
)

@Serializable
data class RefreshRequest(@SerialName("refresh_token") val refreshToken: String) {
    override fun toString(): String = "RefreshRequest(***)"
}

@Serializable
data class LogoutRequest(@SerialName("refresh_token") val refreshToken: String) {
    override fun toString(): String = "LogoutRequest(***)"
}

@Serializable
data class TokenResponse(
    @SerialName("access_token") val accessToken: String,
    @SerialName("refresh_token") val refreshToken: String,
    @SerialName("token_type") val tokenType: String,
    @SerialName("expires_in") val expiresInSeconds: Long,
    @SerialName("refresh_expires_in") val refreshExpiresInSeconds: Long
) {
    override fun toString(): String = "TokenResponse(expiresIn=$expiresInSeconds, refreshExpiresIn=$refreshExpiresInSeconds)"
}

/** Error en formato application/problem+json (RFC 9457) con un código estable para la app. */
@Serializable
data class ProblemDto(
    @SerialName("type") val type: String? = null,
    @SerialName("title") val title: String? = null,
    @SerialName("status") val status: Int? = null,
    @SerialName("code") val code: String? = null
)

/** Forma en que se guardan los tokens dentro del archivo cifrado. */
@Serializable
internal data class StoredTokens(
    @SerialName("a") val accessToken: String,
    @SerialName("r") val refreshToken: String,
    @SerialName("ae") val accessExpiresAtEpochMs: Long,
    @SerialName("re") val refreshExpiresAtEpochMs: Long
) {
    override fun toString(): String = "StoredTokens(***)"
}
