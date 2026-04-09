# Arquitectura Inicial

## Objetivo

Leer texto visible de la app objetivo en Android y transformarlo en una recomendacion local con la menor latencia posible.

## Pipeline

1. `TripAccessibilityService`
   - escucha cambios de ventana
   - extrae texto y `contentDescription` del arbol accesible
2. `TripOfferParser`
   - intenta convertir texto bruto en oferta estructurada
3. `TripDecisionEngine`
   - calcula score local y recomendacion
4. `DecisionOverlayController`
   - muestra la senal visual arriba de la app objetivo
5. `LiveDiagnosticsBus`
   - expone al panel Compose el ultimo paquete, evento, parse status y latencia

## Principios

- cero dependencia de red para la decision
- reglas simples primero, ML despues
- el overlay recomienda; no toca la otra app
- logs y medicion de latencia desde el dia 1

## Fases

- Fase 1: detectar texto y mostrar recomendacion dummy
- Fase 1.1: panel diagnostico in-app para validar eventos sin cable
- Fase 2: mapear patrones reales de nodos en dispositivo
- Fase 3: optimizar latencia y estabilidad
- Fase 4: calibrar perfiles por ciudad, horario y vehiculo

## Licenciamiento

La arquitectura de licencias para distribuir el APK y atar el uso a un solo dispositivo se documenta en `LICENSE_ARCHITECTURE.md`.
