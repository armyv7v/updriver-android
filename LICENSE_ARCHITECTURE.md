# Arquitectura de Licenciamiento

## Objetivo

Permitir que el APK de `updriver-android` se pueda compartir libremente, pero que la licencia solo pueda activarse y usarse en un unico dispositivo a la vez.

## Principio central

- El APK NO es el activo protegido.
- La licencia SI es el activo protegido.
- El backend es la fuente de verdad.
- La app valida localmente una licencia firmada, pero la activacion solo nace en backend.

## Regla de negocio

- 1 compra = 1 licencia
- 1 licencia = 1 dispositivo activo
- La licencia se puede transferir solo mediante un flujo controlado
- El backend puede revocar, bloquear o reasignar la licencia

## Componentes

### 1. App Android

Responsabilidades:

- generar una clave local en `Android Keystore`
- crear una huella de instalacion/dispositivo
- solicitar activacion al backend
- guardar licencia firmada localmente
- validar firma local antes de habilitar uso
- revalidar periodicamente con backend

### 2. Backend de licencias

Responsabilidades:

- validar compra o suscripcion
- crear y emitir licencias
- registrar activaciones por dispositivo
- firmar tokens/licencias
- revocar licencias o activar transferencias
- auditar activaciones sospechosas

### 3. Proveedor de cobro

Opciones:

- `Stripe`
- `Mercado Pago`
- `Google Play Billing` si la distribucion pasa por Play

El proveedor confirma que la compra existe; el backend decide si esa compra genera o no una licencia activa.

## Identidad del dispositivo

NO conviene depender solo de `ANDROID_ID`.

La identidad recomendada debe combinar:

- `installationId` generado al primer arranque
- clave asimetrica creada en `Android Keystore` y no exportable
- huella derivada del certificado publico de esa clave
- opcional: `Play Integrity API`

### Resultado esperado

El backend no ata la licencia a un simple string copiable, sino a una identidad que la app puede demostrar firmando un challenge.

## Flujo de activacion

### Paso 1. Compra

El usuario compra y obtiene:

- `licenseCode`, o
- cuenta autenticada con una licencia disponible

### Paso 2. Instalacion

La app:

- genera `installationId`
- genera par de claves en `Android Keystore`
- obtiene el `publicKey`
- calcula `deviceFingerprint`

### Paso 3. Inicio de activacion

La app llama al backend:

`POST /v1/licenses/activate/start`

Payload:

```json
{
  "licenseCode": "UPD-XXXX-XXXX",
  "installationId": "uuid-local",
  "deviceFingerprint": "sha256-public-key-or-derived-proof",
  "publicKeyPem": "-----BEGIN PUBLIC KEY-----...",
  "appVersion": "0.1.0",
  "platform": "android"
}
```

### Paso 4. Challenge del backend

El backend responde con:

- `activationId`
- `challenge`
- estado de licencia

### Paso 5. Firma del challenge

La app firma el `challenge` con la clave privada del `Android Keystore`.

### Paso 6. Confirmacion de activacion

La app llama:

`POST /v1/licenses/activate/confirm`

Payload:

```json
{
  "activationId": "act_123",
  "signature": "base64-signature",
  "installationId": "uuid-local"
}
```

### Paso 7. Emision de licencia firmada

El backend valida:

- que la compra existe
- que la licencia esta disponible
- que el challenge fue firmado por la clave registrada

Si todo pasa, devuelve:

- `licenseToken`
- `refreshToken` o `revalidationToken`
- `expiresAt`

## Forma del token de licencia

Recomendacion:

- token firmado con `Ed25519` o `ES256`
- firma validable localmente por la app con clave publica embebida

Claims sugeridos:

```json
{
  "iss": "updriver-license-server",
  "sub": "license_123",
  "aud": "updriver-android",
  "deviceFingerprint": "fingerprint-bound",
  "installationId": "uuid-local",
  "plan": "pro",
  "features": ["overlay", "history", "calibration"],
  "iat": 1770000000,
  "exp": 1772592000,
  "rev": 3
}
```

## Validacion en la app

La app debe validar localmente:

- firma del token
- expiracion
- `aud`
- `installationId`
- `deviceFingerprint`

Si falla cualquiera:

- la licencia se considera invalida
- se deshabilita el modo premium/licenciado

## Revalidacion periodica

No conviene pegarle al backend en cada arranque.

Modelo recomendado:

- validacion local en cada inicio
- revalidacion remota cada 24-72 horas
- revalidacion forzada en eventos sensibles:
  - cambio de version mayor
  - restauracion de app
  - integridad sospechosa

Endpoint sugerido:

`POST /v1/licenses/revalidate`

Payload:

```json
{
  "licenseToken": "signed-token",
  "installationId": "uuid-local",
  "deviceFingerprint": "fingerprint-bound"
}
```

## Transferencia de licencia

Esto es CLAVE para soporte real.

La licencia no debe quedar eternamente atrapada si el usuario cambia de telefono.

Flujo recomendado:

1. el usuario solicita transferencia
2. el backend invalida el dispositivo actual
3. se genera una ventana corta de reactivacion
4. el nuevo dispositivo ejecuta activacion normal

Endpoint sugerido:

`POST /v1/licenses/transfer`

## Revocacion

Casos:

- fraude
- devolucion/cancelacion de pago
- abuso de activaciones
- licencia expirada

Endpoint admin sugerido:

`POST /v1/admin/licenses/{licenseId}/revoke`

## Modelo de datos sugerido

### Tabla `licenses`

Campos:

- `id`
- `code`
- `customer_id`
- `status` (`pending`, `active`, `revoked`, `expired`)
- `plan`
- `max_devices` (por ahora `1`)
- `created_at`
- `expires_at`
- `last_revalidated_at`

### Tabla `license_activations`

Campos:

- `id`
- `license_id`
- `installation_id`
- `device_fingerprint`
- `public_key_pem`
- `status` (`active`, `transferred`, `revoked`)
- `activated_at`
- `revoked_at`
- `last_seen_at`
- `app_version`
- `platform`

### Tabla `payments`

Campos:

- `id`
- `provider`
- `provider_payment_id`
- `customer_id`
- `status`
- `amount`
- `currency`
- `created_at`

## Endpoints minimos

### Publicos app

- `POST /v1/licenses/activate/start`
- `POST /v1/licenses/activate/confirm`
- `POST /v1/licenses/revalidate`
- `POST /v1/licenses/transfer`
- `GET /v1/licenses/me`

### Webhooks de pago

- `POST /v1/webhooks/stripe`
- `POST /v1/webhooks/mercadopago`

### Admin

- `POST /v1/admin/licenses/{licenseId}/revoke`
- `POST /v1/admin/licenses/{licenseId}/reactivate`
- `GET /v1/admin/licenses/{licenseId}`

## Integracion en `updriver-android`

### Modulos Android sugeridos

- `licensing/LicenseRepository.kt`
- `licensing/LicenseApi.kt`
- `licensing/LicenseStore.kt`
- `licensing/DeviceIdentityProvider.kt`
- `licensing/KeystoreSigner.kt`
- `licensing/LicenseValidator.kt`

### Orden de implementacion

1. `DeviceIdentityProvider`
2. `KeystoreSigner`
3. `LicenseApi`
4. `LicenseStore`
5. `LicenseValidator`
6. pantalla de activacion en `MainActivity`
7. guard de licencia antes de habilitar overlay/servicio

### Estado actual

- `DeviceIdentityProvider`: iniciado
- `KeystoreSigner`: iniciado
- `LicenseStore`: iniciado
- `LicenseApi`: contrato base iniciado
- `LicenseValidator`: iniciado
- pantalla de activacion: pendiente
- bloqueo funcional por licencia: pendiente

## Regla de seguridad importante

Si la licencia no es valida:

- la app puede abrir
- pero las funciones protegidas no deben activarse

En este proyecto, lo razonable es bloquear:

- `AccessibilityService` operativo
- overlay de decision
- historial/calibracion avanzada si queres separarlo por plan

## Riesgos y limites

- Ningun esquema cliente-only evita copia total
- un atacante con root y tiempo puede intentar parchear la app
- la meta realista es elevar el costo del abuso, no volverlo imposible

## Recomendacion final

Para este proyecto:

- APK compartible
- licencia firmada por backend
- activacion con challenge-response
- clave local en `Android Keystore`
- 1 dispositivo activo por licencia
- transferencia manual controlada
- revalidacion periodica
