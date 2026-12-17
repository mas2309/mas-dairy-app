# SQLCipher usa JNI: las clases nativas no se pueden renombrar ni eliminar.
-keep class net.zetetic.database.** { *; }
-keep class net.zetetic.database.sqlcipher.** { *; }

# DTOs de la API (kotlinx.serialization trae sus reglas; estas protegen los nombres de campos).
-keep,includedescriptorclasses class com.mas.dairy.core.data.auth.dto.**$$serializer { *; }
-keepclassmembers class com.mas.dairy.core.data.auth.dto.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
