package com.mas.dairy.core.data.wipe

import android.content.Context
import androidx.work.WorkManager
import com.mas.dairy.core.data.crypto.KeystoreCipher
import com.mas.dairy.core.data.db.DatabaseProvider
import com.mas.dairy.core.data.device.InstallationDeviceInfoProvider
import com.mas.dairy.core.domain.port.LocalDataWiper
import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/**
 * Borrado remoto. Elimina, en este orden: trabajos programados, base cifrada y su clave,
 * archivos (fotos, audios, caché), identificador de instalación y claves del Keystore.
 * Los tokens ya los borró WipeLocalDataUseCase antes de llamar a este adaptador.
 * Al terminar, la app queda como recién instalada.
 */
class AndroidLocalDataWiper(
    private val context: Context,
    private val databaseProvider: DatabaseProvider,
    private val deviceInfoProvider: InstallationDeviceInfoProvider,
    private val ciphers: List<KeystoreCipher>,
    private val io: CoroutineDispatcher
) : LocalDataWiper {
    override suspend fun wipeAll() = withContext(io) {
        WorkManager.getInstance(context).run {
            cancelAllWork()
            pruneWork()
        }
        databaseProvider.closeAndDelete()
        // noBackupFilesDir no se vacía entero porque WorkManager guarda ahí su estado; los archivos
        // propios (clave de la base, tokens, id de instalación) se borran por su dueño.
        listOf(context.filesDir, context.cacheDir).forEach(::deleteChildren)
        context.externalCacheDir?.let(::deleteChildren)
        deviceInfoProvider.forget()
        ciphers.forEach(KeystoreCipher::deleteKey)
    }

    private fun deleteChildren(dir: File) {
        dir.listFiles()?.forEach { it.deleteRecursively() }
    }
}
