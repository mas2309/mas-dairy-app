package com.mas.dairy.feature.login

import com.mas.dairy.core.domain.model.AuthGatewayResult
import com.mas.dairy.core.domain.model.AuthTokens
import com.mas.dairy.core.domain.model.Credentials
import com.mas.dairy.core.domain.model.DeviceId
import com.mas.dairy.core.domain.model.DeviceInfo
import com.mas.dairy.core.domain.port.AuthGateway
import com.mas.dairy.core.domain.port.TokenStore
import com.mas.dairy.core.domain.usecase.LoginUseCase
import com.mas.dairy.core.domain.usecase.WipeLocalDataUseCase
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val store = MemoryStore()
    private var gatewayResult: AuthGatewayResult = AuthGatewayResult.InvalidCredentials

    private val gateway = object : AuthGateway {
        override suspend fun login(credentials: Credentials, device: DeviceInfo) = gatewayResult

        override suspend fun refresh(refreshToken: String) = gatewayResult

        override suspend fun logout(refreshToken: String) = Unit
    }

    private fun viewModel() = LoginViewModel(
        LoginUseCase(gateway, store, {
            DeviceInfo(DeviceId("0b8f8c2e-6f61-4a8e-9a43-1f0d7c6f2a11"), "Pixel")
        }, WipeLocalDataUseCase(store) {})
    )

    @BeforeEach
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterEach
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `credenciales invalidas muestran error y limpian la contrasena`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onEmailChange("recolector@lecheria.co")
        vm.onPasswordChange("mala")

        vm.submit()
        assertTrue(vm.state.value.isLoading)
        advanceUntilIdle()

        assertEquals(LoginError.INVALID_CREDENTIALS, vm.state.value.error)
        assertEquals("", vm.state.value.password)
        assertFalse(vm.state.value.isLoading)
    }

    @Test
    fun `login correcto guarda la sesion`() = runTest(dispatcher) {
        val tokens = AuthTokens("a", "r", Instant.MAX, Instant.MAX)
        gatewayResult = AuthGatewayResult.Success(tokens)
        val vm = viewModel()
        vm.onEmailChange("recolector@lecheria.co")
        vm.onPasswordChange("buena")

        vm.submit()
        advanceUntilIdle()

        assertEquals(tokens, store.state.value)
        assertEquals(null, vm.state.value.error)
    }

    @Test
    fun `el estado nunca imprime la contrasena`() {
        assertFalse(LoginUiState(password = "secreta").toString().contains("secreta"))
    }

    private class MemoryStore : TokenStore {
        val state = MutableStateFlow<AuthTokens?>(null)

        override fun observe(): Flow<AuthTokens?> = state

        override suspend fun read() = state.value

        override suspend fun save(tokens: AuthTokens) {
            state.value = tokens
        }

        override suspend fun clear() {
            state.value = null
        }
    }
}
