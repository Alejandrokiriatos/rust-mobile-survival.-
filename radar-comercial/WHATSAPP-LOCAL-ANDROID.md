# WhatsApp local en Android — evaluación de viabilidad

Fecha: 2026-12-17
Proyecto: Radar Comercial
Rama: radar-comercial-v1

## Decisión técnica preliminar

No integrar todavía Baileys dentro del APK mediante nodejs-mobile. El runtime Android publicado por nodejs-mobile llega a Node.js 18.20.4, mientras que la documentación actual de Baileys 7.2.3 exige Node.js 20.0.0 o posterior y rechaza instalaciones con versiones inferiores. Por tanto, el camino de runtime embebido conocido no satisface el requisito de versión actual.

Fuentes consultadas:
- Baileys installation: https://github.com/WhiskeySockets/docs/blob/main/installation.mdx
- nodejs-mobile releases: https://github.com/nodejs-mobile/nodejs-mobile/releases
- nodejs-mobile FAQ: https://github.com/nodejs-mobile/nodejs-mobile/blob/main/doc_mobile/FAQ.md

## Ruta local para prototipo

Evaluar un proceso Node.js 20+ ejecutándose en el propio teléfono mediante Termux, con la APK Android como interfaz y cliente local. El proceso escucharía únicamente en localhost y expondría una API limitada para:
- mostrar estado real del conector;
- entregar QR de emparejamiento;
- listar chats/grupos realmente disponibles;
- recibir eventos de mensajes de grupos seleccionados;
- detener, desvincular y borrar sesión.

No exponer el puerto a la red Wi-Fi ni a Internet. No incluir secretos en URL, logs, exportaciones o repositorio. La sesión debe persistirse en almacenamiento privado de Termux con permisos restrictivos y cifrado adicional antes de usar una cuenta real. Evaluar Android battery optimization y reconexión tras cierre del proceso.

## Limitaciones y seguridad

- Termux sería una dependencia adicional y el usuario tendría que iniciar el servicio local; no sería una experiencia de un solo APK.
- Android puede detener procesos en segundo plano, especialmente en equipos con memoria limitada o ahorro de batería. Se debe medir consumo y estabilidad en el dispositivo real antes de decidir.
- Baileys no es oficial ni está respaldado por WhatsApp. Puede desconectarse, romperse por cambios del protocolo o provocar restricciones de cuenta.
- La primera prueba debe usar una cuenta secundaria y un grupo de prueba. Nunca pedir contraseña ni código de verificación.
- El conector será estrictamente de lectura. No enviar mensajes, unirse a grupos, reaccionar ni publicar.
- No afirmar que se recupera todo el historial; validar exactamente qué mensajes y grupos aparecen después de emparejar.

## Pruebas antes de integrar

1. Confirmar arquitectura del dispositivo (arm64-v8a o armeabi-v7a) y versión real de Node.js en Termux.
2. Instalar versión exacta y segura de Baileys (no usar versiones vulnerables; fijar 7.2.3 y lockfile después de validar).
3. Arrancar un servidor local mínimo ligado a 127.0.0.1.
4. Probar QR y emparejamiento con cuenta secundaria.
5. Leer un mensaje nuevo en un grupo de prueba seleccionado.
6. Probar reinicio, pérdida de red, cierre forzado, revocación y borrado de sesión.
7. Medir RAM, batería, datos móviles y tamaño de instalación.

## Criterio para continuar

Solo si las pruebas pasan se implementará el puente Android ↔ proceso local y se retirará el NotificationListenerService de la arquitectura final. La APK 0.1.1 sigue siendo un prototipo anterior y no debe presentarse como conector directo.

Si Termux no resulta estable o seguro en el teléfono, detener esta ruta y presentar alternativas antes de mover credenciales a cualquier servidor. No usar Render gratuito para guardar una sesión personal.
