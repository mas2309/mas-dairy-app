package com.mas.dairy.core.data.auth

import com.mas.dairy.core.data.auth.dto.StoredTokens
import com.mas.dairy.core.data.crypto.SecureFile
import com.mas.dairy.core.domain.model.AuthTokens
import com.mas.dairy.core.domain.port.TokenStore
import java.security.GeneralSecurityException
import java.time.Instant
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * Guarda los tokens en un archivo cifrado con AES-GCM (clave del Keystore). Nunca usa
 * SharedPreferences en claro y nunca escribe tokens en el log.
 */
class EncryptedFileTokenStore(private val file: SecureFile, private val json: Json, private val io: CoroutineDispatcher) : TokenStore {
    private val mutex = Mutex()
    private val cache = MutableStateFlow<Cached?>(null)

    override fun observe(): Flow<AuthTokens?> = cache
        .onStart { ensureLoaded() }
        .filterNotNull()
        .map { it.tokens }

    override suspend fun read(): AuthTokens? = ensureLoaded()

    override suspend fun save(tokens: AuthTokens) = mutex.withLock {
        withContext(io) { file.write(json.encodeToString(StoredTokens.serializer(), tokens.toStored()).toByteArray()) }
        cache.value = Cached(tokens)
    }

    override suspend fun clear() = mutex.withLock {
        withContext(io) { file.delete() }
        cache.value = Cached(null)
    }

    private suspend fun ensureLoaded(): AuthTokens? = mutex.withLock {
        cache.value?.let { return@withLock it.tokens }
        val loaded = withContext(io) { load() }
        cache.value = Cached(loaded)
        loaded
    }

    /** Si el archivo está dañado o la clave del Keystore se perdió, se trata como sesión cerrada. */
    private fun load(): AuthTokens? = try {
        file.read()?.let { json.decodeFromString(StoredTokens.serializer(), it.decodeToString()).toDomain() }
    } catch (ignore: GeneralSecurityException) {
        file.delete()
        null
    } catch (ignore: SerializationException) {
        file.delete()
        null
    } catch (ignore: IllegalArgumentException) {
        file.delete()
        null
    }

    private class Cached(val tokens: AuthTokens?)

    private fun AuthTokens.toStored() = StoredTokens(
        accessToken = accessToken,
        refreshToken = refreshToken,
        accessExpiresAtEpochMs = accessExpiresAt.toEpochMilli(),
        refreshExpiresAtEpochMs = refreshExpiresAt.toEpochMilli()
    )

    private fun StoredTokens.toDomain() = AuthTokens(
        accessToken = accessToken,
        refreshToken = refreshToken,
        accessExpiresAt = Instant.ofEpochMilli(accessExpiresAtEpochMs),
        refreshExpiresAt = Instant.ofEpochMilli(refreshExpiresAtEpochMs)
    )
}
