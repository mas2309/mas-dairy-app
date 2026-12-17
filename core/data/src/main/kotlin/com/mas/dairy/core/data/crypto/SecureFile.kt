package com.mas.dairy.core.data.crypto

import android.content.Context
import android.util.AtomicFile
import java.io.File
import java.io.IOException

/**
 * Archivos cifrados en `noBackupFilesDir`: no se copian a la nube ni a otro equipo.
 * La escritura es atómica para no dejar archivos a medias si la app se cierra.
 */
class SecureFile(context: Context, name: String, private val cipher: KeystoreCipher, purpose: String) {
    private val file = AtomicFile(File(context.noBackupFilesDir, name))
    private val aad = purpose.toByteArray(Charsets.UTF_8)

    fun exists(): Boolean = file.baseFile.exists()

    fun read(): ByteArray? {
        if (!exists()) return null
        return cipher.decrypt(file.readFully(), aad)
    }

    fun write(plain: ByteArray) {
        val encrypted = cipher.encrypt(plain, aad)
        val stream = file.startWrite()
        try {
            stream.write(encrypted)
            file.finishWrite(stream)
        } catch (e: IOException) {
            file.failWrite(stream)
            throw e
        }
    }

    fun delete() {
        file.delete()
    }
}
