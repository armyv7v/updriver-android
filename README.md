# UpDriver Native

Base Android nativa para un asistente de toma de decisiones en vivo.

## Por que existe este proyecto

El prototipo Expo sirve para validar reglas, OCR e historial, pero no para reaccionar en milisegundos mientras otra app esta abierta. Esta base nativa apunta a Android real con estas piezas:

- `AccessibilityService` para leer jerarquia visible cuando Android la expone.
- motor de scoring local, sin latencia de red.
- overlay liviano para mostrar `TOMAR`, `REVISAR` o `DESCARTAR`.
- arquitectura separada entre captura, parseo, reglas y UI.

## Modulos iniciales

- `MainActivity`: panel interno de calibracion y estado.
- `TripAccessibilityService`: punto de entrada para lectura en vivo.
- `TripOfferParser`: parser inicial para texto plano.
- `TripDecisionEngine`: scoring local con base contextual por ciudad, franja y vehiculo.
- `DecisionOverlayController`: placeholder del overlay Android.
- `LiveDiagnosticsBus`: telemetria interna para validar lectura, parseo y latencia sin cable.

## Siguientes pasos serios

1. Instalar Android Studio, JDK 17 y SDK Android 35.
2. Abrir `updriver-android` y sincronizar Gradle.
3. Activar el servicio de accesibilidad en un dispositivo de prueba.
4. Implementar extraccion real de nodos desde la UI objetivo.
5. Medir latencia real del loop `leer -> parsear -> puntuar -> mostrar`.

## Estado actual del motor

- El parser ya incorporo heuristicas del prototipo Expo para tolerar OCR/texto sucio, etiquetas mezcladas y unidades ambiguas.
- El scoring nativo ya no usa solo umbrales fijos: ahora ajusta criterios por contexto operativo base.
- El contexto operativo ya se puede calibrar desde la UI nativa: ciudad, franja, vehiculo, demanda y seguridad.
- La app ya guarda historial local y muestra analiticas basicas por contexto dentro del panel Compose.
- Falta migrar feedback real del conductor para cerrar la brecha con el prototipo Expo.

## Modo diagnostico

La app muestra un panel interno con:

- paquete detectado
- tipo de evento
- estado del parseo
- recomendacion y score
- latencia en milisegundos
- preview del texto capturado

Esto sirve para testear en el telefono sin depender de Logcat ni cable USB.

Tambien muestra los ultimos eventos vistos para detectar el `packageName` real de la app objetivo y separar ruido del sistema (`systemui`, launcher, etc.).

Ademas conserva el ultimo evento valido del target para que, aunque vuelvas a la app y aparezca `systemui`, no pierdas la evidencia de lo que paso dentro de inDrive.

La deteccion ya no depende solo del `packageName`: ahora tambien busca firmas reales de pantalla de oferta como `Solicitud de viaje`, `Aceptar por CLP`, `PagoRUT` y `Ofrece tu tarifa`.

## Riesgos tecnicos

- La UI de la app objetivo puede cambiar y romper selectores.
- No todas las vistas exponen texto util por accesibilidad.
- Si el producto cruza la linea hacia automatizacion plena, suben mucho el riesgo y el mantenimiento.

## Licenciamiento

- El APK puede compartirse, pero la licencia debe activarse en un solo dispositivo.
- La arquitectura propuesta vive en `LICENSE_ARCHITECTURE.md`.
- La fuente de verdad sera backend, no la app local.
- Ya existe una base inicial completa en `app/src/main/java/com/enderjavier/updriverassistant/licensing/` con:
  - `DeviceIdentityProvider`: instalaciónId único y fingerprint de dispositivo
  - `KeystoreSigner`: clave EC P-256 no exportable en Android Keystore
  - `LicenseStore`: persistencia local de licencia activa
  - `LicenseValidator`: validación local (estructura, expiración, binding dispositivo)
  - `LicenseApi`: interfaz base con backend
  - `LicenseModels`: contratos para activations y tokens
- Se implementó `KeyStoreLicenseSignatureVerifier` para verificar que la licencia está firmada con la clave privada correspondiente
- Se implementó `ActivationScreen` con formulario de activación y navegación
- Se implementó `NoOpLicenseApi` para desarrollo sin backend
- La app expone en Compose el estado local de licencia y tiene botón para activar nueva licencia
