package com.mas.dairy.core.data.di

import android.content.Context
import com.mas.dairy.core.data.auth.AuthApi
import com.mas.dairy.core.data.auth.EncryptedFileTokenStore
import com.mas.dairy.core.data.auth.FakeAuthGateway
import com.mas.dairy.core.data.auth.RemoteAuthGateway
import com.mas.dairy.core.data.crypto.DatabaseKeyProvider
import com.mas.dairy.core.data.crypto.KeystoreCipher
import com.mas.dairy.core.data.crypto.SecureFile
import com.mas.dairy.core.data.db.DatabaseProvider
import com.mas.dairy.core.data.device.InstallationDeviceInfoProvider
import com.mas.dairy.core.data.network.BearerTokenInterceptor
import com.mas.dairy.core.data.network.NetworkConfig
import com.mas.dairy.core.data.network.TokenRefreshAuthenticator
import com.mas.dairy.core.data.wipe.AndroidLocalDataWiper
import com.mas.dairy.core.domain.port.AuthGateway
import com.mas.dairy.core.domain.port.DeviceInfoProvider
import com.mas.dairy.core.domain.port.LocalDataWiper
import com.mas.dairy.core.domain.port.TokenStore
import com.mas.dairy.core.domain.usecase.RefreshSessionUseCase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import java.util.concurrent.TimeUnit
import javax.inject.Named
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.json.Json
import okhttp3.CertificatePinner
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class IoDispatcher

/** Cliente HTTP para endpoints autenticados (lleva token y renovación automática). */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApiClient

@Module
@InstallIn(SingletonComponent::class)
object DataModule {
    private const val TOKENS_KEY_ALIAS = "dairy_tokens_v1"
    private const val DATABASE_KEY_ALIAS = "dairy_db_key_v1"
    private const val TIMEOUT_SECONDS = 30L

    @Provides @Singleton
    fun clock(): Clock = Clock.systemUTC()

    @Provides @IoDispatcher
    fun ioDispatcher(): CoroutineDispatcher = Dispatchers.IO

    @Provides @Singleton
    fun json(): Json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    @Provides @Singleton
    @Named(TOKENS_KEY_ALIAS)
    fun tokensCipher(@ApplicationContext context: Context) = KeystoreCipher(context, TOKENS_KEY_ALIAS)

    @Provides @Singleton
    @Named(DATABASE_KEY_ALIAS)
    fun databaseCipher(@ApplicationContext context: Context) = KeystoreCipher(context, DATABASE_KEY_ALIAS)

    @Provides @Singleton
    fun tokenStore(
        @ApplicationContext context: Context,
        @Named(TOKENS_KEY_ALIAS) cipher: KeystoreCipher,
        json: Json,
        @IoDispatcher io: CoroutineDispatcher
    ): TokenStore = EncryptedFileTokenStore(SecureFile(context, "session.bin", cipher, purpose = "tokens"), json, io)

    @Provides @Singleton
    fun databaseProvider(@ApplicationContext context: Context, @Named(DATABASE_KEY_ALIAS) cipher: KeystoreCipher) =
        DatabaseProvider(context, DatabaseKeyProvider(SecureFile(context, "db.key", cipher, purpose = "database-key")))

    @Provides @Singleton
    fun installationDeviceInfo(@ApplicationContext context: Context, config: NetworkConfig, @IoDispatcher io: CoroutineDispatcher) =
        InstallationDeviceInfoProvider(context, config.appVersion, io)

    @Provides
    fun deviceInfoProvider(impl: InstallationDeviceInfoProvider): DeviceInfoProvider = impl

    @Provides @Singleton
    fun localDataWiper(
        @ApplicationContext context: Context,
        databaseProvider: DatabaseProvider,
        deviceInfo: InstallationDeviceInfoProvider,
        @Named(TOKENS_KEY_ALIAS) tokensCipher: KeystoreCipher,
        @Named(DATABASE_KEY_ALIAS) databaseCipher: KeystoreCipher,
        @IoDispatcher io: CoroutineDispatcher
    ): LocalDataWiper = AndroidLocalDataWiper(context, databaseProvider, deviceInfo, listOf(tokensCipher, databaseCipher), io)

    /** Cliente base: solo TLS con pinning. Se usa para /auth, sin renovación automática. */
    @Provides @Singleton
    fun baseOkHttp(config: NetworkConfig): OkHttpClient {
        val pinner = CertificatePinner
            .Builder()
            .apply { config.certificatePins.forEach { add(config.host, it) } }
            .build()
        return OkHttpClient
            .Builder()
            .certificatePinner(pinner)
            .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .followRedirects(false)
            .build()
    }

    @Provides @Singleton @ApiClient
    fun apiOkHttp(base: OkHttpClient, tokenStore: TokenStore, refresh: RefreshSessionUseCase): OkHttpClient = base
        .newBuilder()
        .addInterceptor(BearerTokenInterceptor(tokenStore))
        .authenticator(TokenRefreshAuthenticator(refresh))
        .build()

    @Provides @Singleton
    fun authApi(base: OkHttpClient, config: NetworkConfig, json: Json): AuthApi = Retrofit
        .Builder()
        .baseUrl(config.baseUrl)
        .client(base)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(AuthApi::class.java)

    @Provides @Singleton
    fun authGateway(config: NetworkConfig, api: dagger.Lazy<AuthApi>, json: Json, clock: Clock): AuthGateway =
        if (config.useFakeAuth) FakeAuthGateway(clock) else RemoteAuthGateway(api.get(), json, clock)
}
