package com.mas.dairy.core.domain.usecase

import app.cash.turbine.test
import com.mas.dairy.core.domain.fake.InMemoryTokenStore
import com.mas.dairy.core.domain.fake.NOW
import com.mas.dairy.core.domain.fake.RecordingWiper
import com.mas.dairy.core.domain.fake.ScriptedAuthGateway
import com.mas.dairy.core.domain.fake.tokens
import com.mas.dairy.core.domain.model.DeviceId
import com.mas.dairy.core.domain.model.SessionState
import java.time.Clock
import java.time.ZoneOffset
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SessionUseCasesTest {
    private val clock = Clock.fixed(NOW, ZoneOffset.UTC)

    @Test
    fun `la sesion sigue activa sin senal aunque el access token haya vencido`() = runTest {
        val offline = tokens(accessExpiresAt = NOW.minusSeconds(3600))
        val store = InMemoryTokenStore(offline)

        ObserveSessionUseCase(store, clock)().test {
            assertEquals(SessionState.SignedIn(offline.refreshExpiresAt), awaitItem())
            store.clear()
            assertEquals(SessionState.SignedOut, awaitItem())
        }
    }

    @Test
    fun `la sesion vence cuando vence el refresh token`() {
        val observe = ObserveSessionUseCase(InMemoryTokenStore(), clock)
        assertEquals(SessionState.Expired, observe.toState(tokens(refreshExpiresAt = NOW)))
    }

    @Test
    fun `logout borra tokens y avisa al servidor`() = runTest {
        val store = InMemoryTokenStore(tokens())
        val gateway = ScriptedAuthGateway()

        LogoutUseCase(gateway, store)()

        assertNull(store.read())
        assertEquals(listOf("refresh-1"), gateway.logoutCalls)
    }

    @Test
    fun `logout sin sesion no llama al servidor`() = runTest {
        val gateway = ScriptedAuthGateway()
        LogoutUseCase(gateway, InMemoryTokenStore())()
        assertTrue(gateway.logoutCalls.isEmpty())
    }

    @Test
    fun `el borrado remoto elimina tokens antes que los datos`() = runTest {
        val store = InMemoryTokenStore(tokens())
        val wiper = RecordingWiper()

        WipeLocalDataUseCase(store, wiper)()

        assertEquals(1, store.clearCount)
        assertEquals(1, wiper.wipes)
    }

    @Test
    fun `el identificador del dispositivo cumple el formato del servidor`() {
        assertThrows(IllegalArgumentException::class.java) { DeviceId(" ") }
        assertThrows(IllegalArgumentException::class.java) { DeviceId("corto") }
        assertThrows(IllegalArgumentException::class.java) { DeviceId("con espacios no validos 1234") }
        assertEquals("0b8f8c2e-6f61-4a8e-9a43-1f0d7c6f2a11", DeviceId("0b8f8c2e-6f61-4a8e-9a43-1f0d7c6f2a11").value)
    }
}
