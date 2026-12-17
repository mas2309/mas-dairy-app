# Contrato de autenticación que espera la app (borrador)

La app ya consume este contrato. Mientras el backend (MES-19 y MES-20) no esté listo, los builds
debug usan `FakeAuthGateway`. Si el backend define algo distinto, se ajusta solo
`core/data/.../auth` (DTOs y `RemoteAuthGateway`); el dominio no cambia.

## POST /api/v1/auth/login

```json
{
  "username": "recolector1",
  "password": "********",
  "device": {
    "id": "0b8f8c2e-6f61-4a8e-9a43-1f0d7c6f2a11",
    "platform": "android",
    "model": "Samsung SM-A145",
    "os_version": "34",
    "app_version": "0.1.0"
  }
}
```

`device.id` es un UUID aleatorio por instalación (no IMEI ni ANDROID_ID).

## POST /api/v1/auth/refresh

```json
{ "refresh_token": "...", "device_id": "0b8f8c2e-..." }
```

## Respuesta exitosa (login y refresh): 200

```json
{
  "access_token": "<JWT EdDSA>",
  "refresh_token": "<opaco, 256 bits>",
  "token_type": "Bearer",
  "expires_in": 600,
  "refresh_expires_in": 2592000
}
```

El refresh rota en cada uso; la app garantiza que nunca reutiliza uno (renovación serializada).

## POST /api/v1/auth/logout

```json
{ "refresh_token": "..." }
```

Respuesta 204. La app lo llama en mejor esfuerzo.

## Errores (application/problem+json)

| Situación | HTTP | `code` | Qué hace la app |
|---|---|---|---|
| Usuario o contraseña incorrectos | 401 | `invalid_credentials` | Mensaje genérico |
| Refresh inválido, vencido o reutilizado | 401 | `invalid_session` | Borra tokens y pide login |
| Dispositivo revocado | 401 o 403 | `device_revoked` | **Borrado remoto** y vuelve al login |
| Demasiados intentos | 429 | `rate_limited` | Pide esperar |

Ejemplo:

```json
{ "type": "about:blank", "title": "Dispositivo revocado", "status": 403, "code": "device_revoked" }
```

Solo `code = device_revoked` dispara el borrado; un 403 sin ese código (por ejemplo, de un proxy) no borra nada.
