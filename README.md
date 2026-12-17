# mas-dairy-app

App Android offline-first para recolectores de leche (App Lácteos). Kotlin, Jetpack Compose,
Hilt, Room + SQLCipher y WorkManager. Android 8.0 (API 26) o superior.

## Módulos

| Módulo | Qué contiene | Puede depender de |
|---|---|---|
| `core:domain` | Modelo, puertos y casos de uso. Kotlin/JVM puro. | Solo Kotlin y kotlinx |
| `core:data` | Adaptadores: Room + SQLCipher, API (Retrofit/OkHttp), Keystore, borrado remoto | `core:domain` |
| `core:ui` | Tema de Compose y `SecureScreen` (FLAG_SECURE) | — |
| `feature:*` | Pantallas (MVVM con StateFlow). Hoy: `feature:login` | `core:domain`, `core:ui` |
| `app` | Composición con Hilt, navegación por estado de sesión, manifest y R8 | todos |

La regla de `core:domain` se verifica tres veces: no tiene el SDK de Android en su classpath, la tarea
`verifyDomainDependencies` revisa una lista blanca de dependencias y ArchUnit revisa los paquetes.

## Seguridad

- Base local cifrada con SQLCipher. La clave son 32 bytes aleatorios guardados cifrados con AES-GCM
  y una clave del Android Keystore (StrongBox cuando existe).
- Tokens en un archivo cifrado igual, nunca en SharedPreferences ni en logs (`toString` los oculta).
- `allowBackup=false` y reglas de extracción que excluyen todo.
- Solo HTTPS, sin certificados de usuario, y pinning de clave pública en OkHttp con pin de respaldo.
  Un release sin dos pines no compila (`verifyReleasePins`).
- Borrado remoto: si el servidor responde `dispositivo_revocado`, se borran tokens, base, clave, archivos,
  trabajos programados e identificador de instalación, y la app vuelve al login.
- Renovación del access token serializada con un Mutex para no reutilizar nunca un refresh rotativo.
- Contrato esperado del backend: [docs/contrato-auth.md](docs/contrato-auth.md).

## Calidad (equivalente a Checkstyle + SpotBugs de mas-erp-solutions)

```bash
./gradlew ktlintCheck detekt                 # estilo y code smells (cero hallazgos)
./gradlew :core:domain:check                 # pruebas, ArchUnit, SpotBugs + FindSecBugs, cobertura >= 80 %
./gradlew lintDebug                          # Android Lint con warningsAsErrors
./gradlew :core:data:spotbugsDebug           # SpotBugs + FindSecBugs sobre core/data
./gradlew testDebugUnitTest                  # pruebas unitarias de los módulos Android
./gradlew dependencyCheckAnalyze --no-parallel           # OWASP Dependency-Check (falla con CVSS >= 7)
./gradlew ktlintFormat                       # corrige el formato
```

Configuración en `config/` (detekt, SpotBugs, Lint y supresiones de OWASP). El CI está en
`.github/workflows/ci.yml` y además corre gitleaks.

## Correr en local

Requisitos: JDK 21 y Android SDK con la plataforma 37.

```bash
./gradlew :app:installDebug
```

El build debug usa un servidor de autenticación simulado: cualquier correo con la contraseña
`demo1234` entra, y el correo `revocado@demo.co` simula un celular revocado (prueba el borrado remoto).

## Release

Al crear un tag `v*`, `.github/workflows/release.yml` compila y firma con la clave guardada en los
secretos del entorno `release` (`DAIRY_KEYSTORE_BASE64`, `DAIRY_KEYSTORE_PASSWORD`, `DAIRY_KEY_ALIAS`,
`DAIRY_KEY_PASSWORD`) y las variables `DAIRY_API_BASE_URL` y `DAIRY_CERT_PINS`.
