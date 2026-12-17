package com.mas.dairy.core.data.crypto

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.security.ProviderException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Cifrado AES-256-GCM con una clave que vive en el Android Keystore y nunca sale de él
 * (respaldada por hardware o StrongBox cuando el equipo lo permite).
 *
 * El formato de salida es: versión (1 byte) + IV (12 bytes) + texto cifrado con etiqueta GCM.
 * El parámetro [associatedData] liga el texto cifrado a su propósito (por ejemplo "tokens")
 * para que no se pueda intercambiar un archivo por otro.
 */
class KeystoreCipher(private val context: Context, private val alias: String) {
    fun encrypt(plain: ByteArray, associatedData: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        cipher.updateAAD(associatedData)
        val iv = cipher.iv
        val encrypted = cipher.doFinal(plain)
        return byteArrayOf(FORMAT_VERSION) + iv + encrypted
    }

    fun decrypt(payload: ByteArray, associatedData: ByteArray): ByteArray {
        require(payload.size > HEADER_SIZE && payload[0] == FORMAT_VERSION) { "Formato cifrado no reconocido" }
        val iv = payload.copyOfRange(1, HEADER_SIZE)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(TAG_BITS, iv))
        cipher.updateAAD(associatedData)
        return cipher.doFinal(payload, HEADER_SIZE, payload.size - HEADER_SIZE)
    }

    /** Elimina la clave del Keystore: todo lo cifrado con ella queda ilegible para siempre. */
    fun deleteKey() {
        keyStore().takeIf { it.containsAlias(alias) }?.deleteEntry(alias)
    }

    private fun keyStore(): KeyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }

    @Synchronized
    private fun getOrCreateKey(): SecretKey {
        (keyStore().getEntry(alias, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        return if (supportsStrongBox()) {
            try {
                generateKey(strongBox = true)
            } catch (ignore: ProviderException) {
                // StrongBoxUnavailableException (API 28+) hereda de ProviderException.
                generateKey(strongBox = false)
            }
        } else {
            generateKey(strongBox = false)
        }
    }

    private fun supportsStrongBox(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_STRONGBOX_KEYSTORE)

    private fun generateKey(strongBox: Boolean): SecretKey {
        val spec = KeyGenParameterSpec
            .Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(KEY_BITS)
            .setRandomizedEncryptionRequired(true)
            .apply { if (strongBox && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) setIsStrongBoxBacked(true) }
            .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE).run {
            init(spec)
            generateKey()
        }
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val FORMAT_VERSION: Byte = 1
        const val IV_SIZE = 12
        const val HEADER_SIZE = 1 + IV_SIZE
        const val TAG_BITS = 128
        const val KEY_BITS = 256
    }
}
