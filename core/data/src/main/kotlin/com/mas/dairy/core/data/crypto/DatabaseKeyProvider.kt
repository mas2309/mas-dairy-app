package com.mas.dairy.core.data.crypto

import java.security.SecureRandom

/**
 * Clave de la base SQLCipher: 32 bytes aleatorios generados en la primera ejecución,
 * guardados cifrados con una clave del Keystore. La clave en claro solo existe en memoria.
 */
class DatabaseKeyProvider(private val keyFile: SecureFile) {
    @Synchronized
    fun passphrase(): ByteArray = keyFile.read() ?: generate()

    private fun generate(): ByteArray {
        val key = ByteArray(KEY_BYTES)
        SecureRandom().nextBytes(key)
        keyFile.write(key)
        return key
    }

    fun destroy() {
        keyFile.delete()
    }

    private companion object {
        const val KEY_BYTES = 32
    }
}
