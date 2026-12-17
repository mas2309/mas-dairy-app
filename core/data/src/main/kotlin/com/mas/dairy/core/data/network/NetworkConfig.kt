package com.mas.dairy.core.data.network

/**
 * Configuración de red que entrega el módulo :app desde su BuildConfig.
 *
 * @param certificatePins pines SHA-256 de la clave pública (formato "sha256/..."), al menos dos
 *   en release: el del certificado actual y uno de respaldo para poder rotar sin dejar la app sin servicio.
 */
data class NetworkConfig(val baseUrl: String, val certificatePins: List<String>, val appVersion: String, val useFakeAuth: Boolean) {
    init {
        require(baseUrl.startsWith("https://")) { "La API solo se consume por HTTPS" }
        require(baseUrl.endsWith("/")) { "La URL base debe terminar en /" }
    }

    val host: String
        get() = baseUrl.removePrefix("https://").substringBefore('/').substringBefore(':')
}
