# Reglas de R8 para release. Las de SQLCipher y los DTOs vienen de core/data (consumer-rules.pro).

# Quita los logs de depuración en release (defensa adicional a la regla de detekt).
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# Conservar números de línea en los reportes de error, pero ocultar el nombre del archivo fuente.
-keepattributes LineNumberTable
-renamesourcefileattribute SourceFile

# Retrofit usa reflexión sobre las interfaces de la API y sus tipos genéricos (funciones suspend).
-keepattributes Signature, InnerClasses, EnclosingMethod, RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations, AnnotationDefault
-keep,allowobfuscation,allowshrinking interface com.mas.dairy.core.data.auth.AuthApi
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation
-keep,allowobfuscation,allowshrinking class retrofit2.Response
