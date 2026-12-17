package com.mas.dairy.app.di

import com.mas.dairy.app.BuildConfig
import com.mas.dairy.core.data.network.NetworkConfig
import com.mas.dairy.core.domain.port.AuthGateway
import com.mas.dairy.core.domain.port.DeviceInfoProvider
import com.mas.dairy.core.domain.port.LocalDataWiper
import com.mas.dairy.core.domain.port.TokenStore
import com.mas.dairy.core.domain.usecase.LoginUseCase
import com.mas.dairy.core.domain.usecase.LogoutUseCase
import com.mas.dairy.core.domain.usecase.ObserveSessionUseCase
import com.mas.dairy.core.domain.usecase.RefreshSessionUseCase
import com.mas.dairy.core.domain.usecase.WipeLocalDataUseCase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import javax.inject.Singleton

/**
 * Composición: el dominio no conoce Hilt, así que los casos de uso se construyen aquí
 * con los adaptadores de core/data (inversión de dependencias).
 */
@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides @Singleton
    fun networkConfig() = NetworkConfig(
        baseUrl = BuildConfig.API_BASE_URL,
        certificatePins = BuildConfig.CERT_PINS.split(',').map(String::trim).filter(String::isNotEmpty),
        appVersion = BuildConfig.VERSION_NAME,
        useFakeAuth = BuildConfig.USE_FAKE_AUTH
    )

    @Provides @Singleton
    fun wipeLocalData(tokenStore: TokenStore, wiper: LocalDataWiper) = WipeLocalDataUseCase(tokenStore, wiper)

    @Provides
    fun login(gateway: AuthGateway, tokenStore: TokenStore, device: DeviceInfoProvider, wipe: WipeLocalDataUseCase) =
        LoginUseCase(gateway, tokenStore, device, wipe)

    /** Singleton: el Mutex que evita reutilizar el refresh token debe ser uno solo en toda la app. */
    @Provides @Singleton
    fun refreshSession(gateway: AuthGateway, tokenStore: TokenStore, device: DeviceInfoProvider, wipe: WipeLocalDataUseCase, clock: Clock) =
        RefreshSessionUseCase(gateway, tokenStore, device, wipe, clock)

    @Provides
    fun observeSession(tokenStore: TokenStore, clock: Clock) = ObserveSessionUseCase(tokenStore, clock)

    @Provides
    fun logout(gateway: AuthGateway, tokenStore: TokenStore) = LogoutUseCase(gateway, tokenStore)
}
