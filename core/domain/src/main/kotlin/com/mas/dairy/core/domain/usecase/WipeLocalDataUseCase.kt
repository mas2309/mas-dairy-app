package com.mas.dairy.core.domain.usecase

import com.mas.dairy.core.domain.port.LocalDataWiper
import com.mas.dairy.core.domain.port.TokenStore

/**
 * Borrado remoto: se ejecuta cuando el servidor informa que el dispositivo fue revocado.
 * Primero borra los tokens (para que ninguna petición en curso pueda seguir) y luego el resto.
 */
class WipeLocalDataUseCase(private val tokenStore: TokenStore, private val wiper: LocalDataWiper) {
    suspend operator fun invoke() {
        tokenStore.clear()
        wiper.wipeAll()
    }
}
