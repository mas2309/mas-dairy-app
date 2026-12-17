package com.mas.dairy.core.data.db

import android.content.Context
import androidx.room.Room
import com.mas.dairy.core.data.crypto.DatabaseKeyProvider
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

/**
 * Abre la base cifrada bajo demanda y permite cerrarla y borrarla (borrado remoto).
 * Después de [closeAndDelete], la siguiente llamada a [get] crea una base nueva con una clave nueva.
 */
class DatabaseProvider(private val context: Context, private val keyProvider: DatabaseKeyProvider) {
    @Volatile
    private var instance: DairyDatabase? = null

    fun get(): DairyDatabase = instance ?: synchronized(this) { instance ?: open().also { instance = it } }

    @Synchronized
    fun closeAndDelete() {
        instance?.close()
        instance = null
        context.deleteDatabase(DairyDatabase.NAME)
        keyProvider.destroy()
    }

    private fun open(): DairyDatabase {
        System.loadLibrary("sqlcipher")
        val passphrase = keyProvider.passphrase()
        return Room
            .databaseBuilder(context, DairyDatabase::class.java, DairyDatabase.NAME)
            .openHelperFactory(SupportOpenHelperFactory(passphrase))
            .build()
    }
}
