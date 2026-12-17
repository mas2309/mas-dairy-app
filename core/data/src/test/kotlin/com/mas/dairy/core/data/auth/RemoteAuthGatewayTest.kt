package com.mas.dairy.core.data.auth

import com.mas.dairy.core.domain.model.AuthGatewayResult
import com.mas.dairy.core.domain.model.Credentials
import com.mas.dairy.core.domain.model.DeviceId
import com.mas.dairy.core.domain.model.DeviceInfo
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class RemoteAuthGatewayTest {
    private val now = Instant.parse("2026-12-16T12:00:00Z")
    private val json = Json { ignoreUnknownKeys = true }
    private val device = DeviceInfo(DeviceId("0b8f8c2e-6f61-4a8e-9a43-1f0d7c6f2a11"), "Google Pixel")
    private lateinit var server: MockWebServer
    private lateinit var gateway: RemoteAuthGateway

    @BeforeEach
    fun setUp() {
        server = MockWebServer().apply { start() }
        val api = Retrofit
            .Builder()
            .baseUrl(server.url("/"))
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(AuthApi::class.java)
        gateway = RemoteAuthGateway(api, json, Clock.fixed(now, ZoneOffset.UTC))
    }

    @AfterEach
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `login exitoso envia el dispositivo y calcula vencimientos`() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """
                {"access_token":"a","token_type":"Bearer","expires_in":600,"refresh_token":"r",
                "refresh_expires_at":"2027-01-15T12:00:00Z","refresh_expires_in":2592000}
                """.trimIndent()
            )
        )

        val result = gateway.login(Credentials("recolector@lecheria.co", "clave"), device)

        val tokens = (result as AuthGatewayResult.Success).tokens
        assertEquals(now.plusSeconds(600), tokens.accessExpiresAt)
        assertEquals(now.plusSeconds(2_592_000), tokens.refreshExpiresAt)
        val request = server.takeRequest()
        assertEquals("/api/v1/auth/login", request.path)
        val body = request.body.readUtf8()
        assertTrue(body.contains("\"email\":\"recolector@lecheria.co\""))
        assertTrue(body.contains("\"contrasena\":\"clave\""))
        assertTrue(body.contains("\"cliente\":\"movil\""))
        assertTrue(body.contains("\"identificador\":\"0b8f8c2e-6f61-4a8e-9a43-1f0d7c6f2a11\""))
        assertTrue(body.contains("\"plataforma\":\"android\""))
    }

    @Test
    fun `401 en login es credencial invalida y en refresh es sesion rechazada`() = runTest {
        server.enqueue(MockResponse().setResponseCode(401))
        server.enqueue(MockResponse().setResponseCode(401))

        assertEquals(AuthGatewayResult.InvalidCredentials, gateway.login(Credentials("u", "p"), device))
        assertEquals(AuthGatewayResult.SessionRejected, gateway.refresh("r"))
    }

    @Test
    fun `codigo dispositivo_revocado se traduce en dispositivo revocado`() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(401)
                .setHeader("Content-Type", "application/problem+json")
                .setBody("""{"type":"https://mas-dairy.co/errores/dispositivo_revocado","status":401,"code":"dispositivo_revocado"}""")
        )

        assertEquals(AuthGatewayResult.DeviceRevoked, gateway.refresh("r"))
    }

    @Test
    fun `403 sin codigo de revocacion no borra datos`() = runTest {
        server.enqueue(MockResponse().setResponseCode(403).setBody("<html>proxy</html>"))

        assertEquals(AuthGatewayResult.UnexpectedError, gateway.refresh("r"))
    }

    @Test
    fun `429 es limite de intentos`() = runTest {
        server.enqueue(MockResponse().setResponseCode(429))

        assertEquals(AuthGatewayResult.RateLimited, gateway.login(Credentials("u", "p"), device))
    }

    @Test
    fun `sin conexion devuelve red no disponible`() = runTest {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))

        assertEquals(AuthGatewayResult.NetworkUnavailable, gateway.login(Credentials("u", "p"), device))
    }
}
