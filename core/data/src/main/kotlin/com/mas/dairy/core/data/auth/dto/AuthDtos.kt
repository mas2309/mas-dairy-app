package com.mas.dairy.core.data.auth.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// Contrato de /api/v1/auth (ver docs/contrato-auth.md). Los nombres van en snake_case como en la API.

@Serializable
data class LoginRequest(
    @SerialName("username") val username: String,
    @SerialName("password") val password: String,
    @SerialName("device") val device: DeviceDto
) {
    override fun toString(): String = "LoginRequest(username=$username, password=***, device=$device)"
}

@Serializable
data class DeviceDto(
    @SerialName("id") val id: String,
    @SerialName("platform") val platform: String = "android",
    @SerialName("model") val model: String,
    @SerialName("os_version") val osVersion: String,
    @SerialName("app_version") val appVersion: String
)

@Serializable
data class RefreshRequest(@SerialName("refresh_token") val refreshToken: String, @SerialName("device_id") val deviceId: String) {
    override fun toString(): String = "RefreshRequest(deviceId=$deviceId)"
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
