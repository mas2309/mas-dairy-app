package com.mas.dairy.core.domain.usecase

import com.mas.dairy.core.domain.port.AuthGateway
import com.mas.dairy.core.domain.port.TokenStore

/**
 * Cierra la sesión: avisa al servidor (si hay señal) y borra los tokens locales.
 * No borra las recolecciones pendientes de sincronizar; eso solo lo hace el borrado remoto.
 */
class LogoutUseCase(private val gateway: AuthGateway, private val tokenStore: TokenStore) {
    suspend operator fun invoke() {
        val tokens = tokenStore.read()
        tokenStore.clear()
        if (tokens != null) gateway.logout(tokens.refreshToken)
    }
}
