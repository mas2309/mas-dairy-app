# Contrato de autenticación que consume la app

La fuente de verdad es `docs/contrato-auth.md` en **mas2309/mas-dairy-service** (handlers en
`apps/api/src/http/handlers/auth.rs`). Este archivo resume lo que usa la app y dónde vive en el código.

| Endpoint | Cuerpo que envía la app | Código de la app |
|---|---|---|
| `POST /api/v1/auth/login` | `{email, contrasena, cliente: "movil", dispositivo: {identificador, nombre, plataforma: "android"}}` | `core/data/.../auth/dto/AuthDtos.kt` |
| `POST /api/v1/auth/refresh` | `{refresh_token}` (el servidor deduce el dispositivo) | `RemoteAuthGateway` |
| `POST /api/v1/auth/logout` | `{refresh_token}` → 204 | `RemoteAuthGateway` |

- `dispositivo.identificador`: UUID aleatorio por instalación (cumple 16 a 128 caracteres `[A-Za-z0-9_-]`).
  Tras un borrado remoto se genera uno nuevo.
- El servidor rechaza campos desconocidos (422): no agregar campos a los DTOs sin cambiar el backend.
- Respuesta 200: `access_token`, `token_type`, `expires_in`, `refresh_token`, `refresh_expires_at`,
  `refresh_expires_in`. La app calcula los vencimientos con `expires_in` y `refresh_expires_in`.

## Errores (`application/problem+json`, campo `code`)

| HTTP | `code` | Qué hace la app |
|---|---|---|
| 401 | `credenciales_invalidas` | "Correo o contraseña incorrectos" |
| 401 | `sesion_invalida` | Borra tokens y pide login cuando haya señal |
| 401 | `dispositivo_revocado` | **Borrado remoto** y vuelve al login |
| 401 | `no_autenticado` | Renueva con el refresh y reintenta una vez (`TokenRefreshAuthenticator`) |
| 429 | `demasiadas_peticiones` | Pide esperar |

Solo `code = dispositivo_revocado` dispara el borrado; un 401/403 sin ese código no borra nada.
