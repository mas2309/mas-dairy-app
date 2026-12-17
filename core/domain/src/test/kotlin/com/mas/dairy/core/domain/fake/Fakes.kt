package com.mas.dairy.core.domain.fake

import com.mas.dairy.core.domain.model.AuthGatewayResult
import com.mas.dairy.core.domain.model.AuthTokens
import com.mas.dairy.core.domain.model.Credentials
import com.mas.dairy.core.domain.model.DeviceId
import com.mas.dairy.core.domain.model.DeviceInfo
import com.mas.dairy.core.domain.port.AuthGateway
import com.mas.dairy.core.domain.port.DeviceInfoProvider
import com.mas.dairy.core.domain.port.LocalDataWiper
import com.mas.dairy.core.domain.port.TokenStore
import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

val NOW: Instant = Instant.parse("2026-12-16T12:00:00Z")

fun tokens(
    suffix: String = "1",
    accessExpiresAt: Instant = NOW.plusSeconds(600),
    refreshExpiresAt: Instant = NOW.plusSeconds(30L * 24 * 3600)
) = AuthTokens("access-$suffix", "refresh-$suffix", accessExpiresAt, refreshExpiresAt)

class InMemoryTokenStore(initial: AuthTokens? = null) : TokenStore {
    private val state = MutableStateFlow(initial)
    var clearCount = 0
        private set

    override fun observe(): Flow<AuthTokens?> = state

    override suspend fun read(): AuthTokens? = state.value

    override suspend fun save(tokens: AuthTokens) {
        state.value = tokens
    }

    override suspend fun clear() {
        clearCount++
        state.value = null
    }
}

class ScriptedAuthGateway(
    var loginResult: AuthGatewayResult = AuthGatewayResult.UnexpectedError,
    var refreshResult: AuthGatewayResult = AuthGatewayResult.UnexpectedError
) : AuthGateway {
    val loginCalls = mutableListOf<Pair<Credentials, DeviceInfo>>()
    val refreshCalls = mutableListOf<Pair<String, DeviceId>>()
    val logoutCalls = mutableListOf<String>()

    override suspend fun login(credentials: Credentials, device: DeviceInfo): AuthGatewayResult {
        loginCalls += credentials to device
        return loginResult
    }

    override suspend fun refresh(refreshToken: String, deviceId: DeviceId): AuthGatewayResult {
        refreshCalls += refreshToken to deviceId
        return refreshResult
    }

    override suspend fun logout(refreshToken: String) {
        logoutCalls += refreshToken
    }
}

class RecordingWiper : LocalDataWiper {
    var wipes = 0
        private set

    override suspend fun wipeAll() {
        wipes++
    }
}

val DEVICE = DeviceInfo(DeviceId("0b8f8c2e-6f61-4a8e-9a43-1f0d7c6f2a11"), "Pixel", "36", "0.1.0")

val fixedDevice = DeviceInfoProvider { DEVICE }
