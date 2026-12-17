package com.mas.dairy.core.data.device

import android.content.Context
import android.os.Build
import com.mas.dairy.core.domain.model.DeviceId
import com.mas.dairy.core.domain.model.DeviceInfo
import com.mas.dairy.core.domain.port.DeviceInfoProvider
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/**
 * Identificador aleatorio de la instalación (no IMEI ni ANDROID_ID). Se guarda en
 * noBackupFilesDir: si la app se reinstala o se ejecuta el borrado remoto, cambia.
 */
class InstallationDeviceInfoProvider(private val context: Context, private val appVersion: String, private val io: CoroutineDispatcher) :
    DeviceInfoProvider {
    @Volatile
    private var cached: DeviceId? = null

    override suspend fun current(): DeviceInfo = DeviceInfo(
        id = cached ?: withContext(io) { loadOrCreate() },
        model = "${Build.MANUFACTURER} ${Build.MODEL}".take(MAX_MODEL_LENGTH),
        osVersion = Build.VERSION.SDK_INT.toString(),
        appVersion = appVersion
    )

    @Synchronized
    private fun loadOrCreate(): DeviceId {
        cached?.let { return it }
        val file = File(context.noBackupFilesDir, FILE_NAME)
        val id = file.takeIf { it.exists() }?.readText()?.trim()?.takeIf { it.isNotEmpty() }
            ?: UUID.randomUUID().toString().also { file.writeText(it) }
        return DeviceId(id).also { cached = it }
    }

    @Synchronized
    fun forget() {
        cached = null
        File(context.noBackupFilesDir, FILE_NAME).delete()
    }

    private companion object {
        const val FILE_NAME = "installation_id"
        const val MAX_MODEL_LENGTH = 64
    }
}
