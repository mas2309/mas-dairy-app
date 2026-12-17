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
    private val device = DeviceInfo(DeviceId("dev-1"), "Pixel", "36", "0.1.0")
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
                """{"access_token":"a","refresh_token":"r","token_type":"Bearer","expires_in":600,"refresh_expires_in":2592000}"""
            )
        )

        val result = gateway.login(Credentials("recolector", "clave"), device)

        val tokens = (result as AuthGatewayResult.Success).tokens
        assertEquals(now.plusSeconds(600), tokens.accessExpiresAt)
        assertEquals(now.plusSeconds(2_592_000), tokens.refreshExpiresAt)
        val request = server.takeRequest()
        assertEquals("/api/v1/auth/login", request.path)
        val body = request.body.readUtf8()
        assertTrue(body.contains("\"id\":\"dev-1\""))
        assertTrue(body.contains("\"platform\":\"android\""))
    }

    @Test
    fun `401 en login es credencial invalida y en refresh es sesion rechazada`() = runTest {
        server.enqueue(MockResponse().setResponseCode(401))
        server.enqueue(MockResponse().setResponseCode(401))

        assertEquals(AuthGatewayResult.InvalidCredentials, gateway.login(Credentials("u", "p"), device))
        assertEquals(AuthGatewayResult.SessionRejected, gateway.refresh("r", device.id))
    }

    @Test
    fun `codigo device_revoked se traduce en dispositivo revocado`() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(403)
                .setHeader("Content-Type", "application/problem+json")
                .setBody("""{"type":"about:blank","title":"Dispositivo revocado","status":403,"code":"device_revoked"}""")
        )

        assertEquals(AuthGatewayResult.DeviceRevoked, gateway.refresh("r", device.id))
    }

    @Test
    fun `403 sin codigo de revocacion no borra datos`() = runTest {
        server.enqueue(MockResponse().setResponseCode(403).setBody("<html>proxy</html>"))

        assertEquals(AuthGatewayResult.UnexpectedError, gateway.refresh("r", device.id))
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
