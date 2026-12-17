package com.mas.dairy.core.domain.usecase

import com.mas.dairy.core.domain.fake.DEVICE
import com.mas.dairy.core.domain.fake.InMemoryTokenStore
import com.mas.dairy.core.domain.fake.RecordingWiper
import com.mas.dairy.core.domain.fake.ScriptedAuthGateway
import com.mas.dairy.core.domain.fake.fixedDevice
import com.mas.dairy.core.domain.fake.tokens
import com.mas.dairy.core.domain.model.AuthGatewayResult
import com.mas.dairy.core.domain.model.Credentials
import com.mas.dairy.core.domain.model.LoginResult
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource

class LoginUseCaseTest {
    private val gateway = ScriptedAuthGateway()
    private val store = InMemoryTokenStore()
    private val wiper = RecordingWiper()
    private val login = LoginUseCase(gateway, store, fixedDevice, WipeLocalDataUseCase(store, wiper))

    @Test
    fun `guarda los tokens y envia el dispositivo cuando el login es correcto`() = runTest {
        val issued = tokens()
        gateway.loginResult = AuthGatewayResult.Success(issued)

        val result = login(Credentials("  recolector1@lecheria.co ", "secreta"))

        assertEquals(LoginResult.Success, result)
        assertEquals(issued, store.read())
        assertEquals("recolector1@lecheria.co", gateway.loginCalls.single().first.email)
        assertEquals(DEVICE, gateway.loginCalls.single().second)
    }

    @Test
    fun `no llama al servidor si faltan datos`() = runTest {
        assertEquals(LoginResult.MissingFields, login(Credentials("   ", "x")))
        assertEquals(LoginResult.MissingFields, login(Credentials("u", "")))
        assertEquals(0, gateway.loginCalls.size)
    }

    @Test
    fun `borra los datos locales si el dispositivo esta revocado`() = runTest {
        store.save(tokens())
        gateway.loginResult = AuthGatewayResult.DeviceRevoked

        assertEquals(LoginResult.DeviceRevoked, login(Credentials("u", "p")))
        assertEquals(1, wiper.wipes)
        assertNull(store.read())
    }

    @ParameterizedTest
    @MethodSource("failures")
    fun `traduce los errores del servidor sin guardar tokens`(gatewayResult: AuthGatewayResult, expected: LoginResult) = runTest {
        gateway.loginResult = gatewayResult

        assertEquals(expected, login(Credentials("u", "p")))
        assertNull(store.read())
        assertEquals(0, wiper.wipes)
    }

    @Test
    fun `la contrasena nunca aparece en toString`() {
        assertFalse(Credentials("u", "supersecreta").toString().contains("supersecreta"))
        assertFalse(tokens().toString().contains("access-1"))
        assertFalse(tokens().toString().contains("refresh-1"))
    }

    companion object {
        @JvmStatic
        fun failures() = listOf(
            Arguments.of(AuthGatewayResult.InvalidCredentials, LoginResult.InvalidCredentials),
            Arguments.of(AuthGatewayResult.SessionRejected, LoginResult.InvalidCredentials),
            Arguments.of(AuthGatewayResult.RateLimited, LoginResult.RateLimited),
            Arguments.of(AuthGatewayResult.NetworkUnavailable, LoginResult.NetworkUnavailable),
            Arguments.of(AuthGatewayResult.UnexpectedError, LoginResult.UnexpectedError)
        )
    }
}
