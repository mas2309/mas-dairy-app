package com.mas.dairy.core.domain.usecase

import com.mas.dairy.core.domain.fake.DEVICE
import com.mas.dairy.core.domain.fake.InMemoryTokenStore
import com.mas.dairy.core.domain.fake.NOW
import com.mas.dairy.core.domain.fake.RecordingWiper
import com.mas.dairy.core.domain.fake.ScriptedAuthGateway
import com.mas.dairy.core.domain.fake.fixedDevice
import com.mas.dairy.core.domain.fake.tokens
import com.mas.dairy.core.domain.model.AuthGatewayResult
import com.mas.dairy.core.domain.model.RefreshResult
import java.time.Clock
import java.time.ZoneOffset
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class RefreshSessionUseCaseTest {
    private val gateway = ScriptedAuthGateway()
    private val wiper = RecordingWiper()
    private val clock = Clock.fixed(NOW, ZoneOffset.UTC)

    private fun useCase(store: InMemoryTokenStore) =
        RefreshSessionUseCase(gateway, store, fixedDevice, WipeLocalDataUseCase(store, wiper), clock)

    @Test
    fun `sin sesion pide iniciar sesion`() = runTest {
        assertEquals(RefreshResult.SignInRequired, useCase(InMemoryTokenStore())())
        assertEquals(0, gateway.refreshCalls.size)
    }

    @Test
    fun `renueva y guarda los tokens rotados`() = runTest {
        val store = InMemoryTokenStore(tokens("1", accessExpiresAt = NOW.minusSeconds(1)))
        val rotated = tokens("2")
        gateway.refreshResult = AuthGatewayResult.Success(rotated)

        assertEquals(RefreshResult.Refreshed(rotated), useCase(store)("access-1"))
        assertEquals(rotated, store.read())
        assertEquals("refresh-1" to DEVICE.id, gateway.refreshCalls.single())
    }

    @Test
    fun `peticiones concurrentes usan el refresh token una sola vez`() = runTest {
        val store = InMemoryTokenStore(tokens("1", accessExpiresAt = NOW.minusSeconds(1)))
        gateway.refreshResult = AuthGatewayResult.Success(tokens("2"))
        val refresh = useCase(store)

        val results = List(5) { async { refresh("access-1") } }.awaitAll()

        assertEquals(1, gateway.refreshCalls.size)
        results.forEach { assertEquals(RefreshResult.Refreshed(tokens("2")), it) }
    }

    @Test
    fun `refresh vencido borra tokens sin llamar al servidor`() = runTest {
        val store = InMemoryTokenStore(tokens("1", refreshExpiresAt = NOW.minusSeconds(1)))

        assertEquals(RefreshResult.SignInRequired, useCase(store)())
        assertNull(store.read())
        assertEquals(0, gateway.refreshCalls.size)
    }

    @Test
    fun `refresh rechazado por el servidor pide iniciar sesion`() = runTest {
        val store = InMemoryTokenStore(tokens())
        gateway.refreshResult = AuthGatewayResult.SessionRejected

        assertEquals(RefreshResult.SignInRequired, useCase(store)())
        assertNull(store.read())
        assertEquals(0, wiper.wipes)
    }

    @Test
    fun `dispositivo revocado ejecuta el borrado remoto`() = runTest {
        val store = InMemoryTokenStore(tokens())
        gateway.refreshResult = AuthGatewayResult.DeviceRevoked

        assertEquals(RefreshResult.DeviceRevoked, useCase(store)())
        assertEquals(1, wiper.wipes)
        assertNull(store.read())
    }

    @Test
    fun `sin senal conserva la sesion para seguir trabajando`() = runTest {
        val original = tokens()
        val store = InMemoryTokenStore(original)
        gateway.refreshResult = AuthGatewayResult.NetworkUnavailable

        assertEquals(RefreshResult.TemporarilyUnavailable, useCase(store)())
        assertEquals(original, store.read())
    }
}
