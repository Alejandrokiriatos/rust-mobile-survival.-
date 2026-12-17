# Radar Comercial — integración directa y decisión técnica

Estado: evaluación y diseño de conectores. Rama `radar-comercial-v1`.
Fecha: 2026-12-17.

## Objetivo

Radar Comercial analizará fuentes conectadas directamente por el usuario, clasificará oportunidades de compra/venta y conservará los hallazgos en SQLite local. El usuario rechazó expresamente el lector de notificaciones: el servicio NotificationListener no forma parte de la arquitectura objetivo.

La APK 0.1.1 anterior es un prototipo descartable, no una versión de la nueva arquitectura.

## WhatsApp personal: QR de Dispositivos vinculados

La ruta experimental más conocida es Baileys, un cliente comunitario no oficial que implementa el protocolo de WhatsApp Web mediante WebSocket y permite emparejar con QR. No es un SDK de Meta ni una API oficial.

- El paquete upstream `@whiskeysockets/baileys` se encuentra en la línea 7.x; la versión publicada más reciente consultada durante esta evaluación es 7.2.3. Se debe fijar una versión exacta y revisar avisos de seguridad antes de cada build.
- La librería permite eventos de mensajes y metadatos de grupos, pero su compatibilidad puede romperse cuando WhatsApp cambia el protocolo.
- El uso puede contravenir condiciones de WhatsApp y provocar cierre de sesión o bloqueo de cuenta. No existe garantía de estabilidad ni acceso completo a todo el historial.
- No pedir al usuario su contraseña ni códigos de verificación. El emparejamiento debe hacerse desde el QR oficial que se muestra en Radar y se escanea en Dispositivos vinculados.
- La sesión contiene claves privadas y tokens. No se almacenarán en texto plano, repositorios, logs, artefactos de CI ni servicios compartidos. Antes de persistir sesión se necesita almacenamiento cifrado con clave fuera del repositorio y un mecanismo de borrado/revocación.
- No habrá envío automático, respuestas, reacciones, joins ni publicaciones. El conector será de lectura y análisis.
- No se debe iniciar con la cuenta principal del usuario. La primera validación será con una cuenta secundaria y un grupo de prueba, si el usuario dispone de ella.

Documentación y paquete consultados: npm `@whiskeysockets/baileys`, versión 7.2.3; documentación Baileys. El proyecto se declara no afiliado ni respaldado por WhatsApp/Meta.

## WhatsApp Business Platform

Meta publica una Groups API dentro de WhatsApp Business Platform, pero está dirigida a casos de uso empresariales elegibles y no equivale a escanear el QR de una cuenta personal ni concede acceso universal a los grupos personales. Se evaluará como conector oficial separado si el usuario tiene una cuenta empresarial elegible y el caso de uso cumple los requisitos.

## Facebook

- Facebook Login usa OAuth y solo concede los permisos aprobados y aceptados por el usuario.
- La referencia actual de Meta para `/me/groups` indica expresamente que esa función fue retirada después de Graph API v3.2. El inicio de sesión no habilita un lector universal de grupos personales.
- No automatizar el login mediante contraseñas, cookies extraídas, WebView scraping ni técnicas para evadir controles.
- Las fuentes que se puedan importar de forma oficial o voluntaria deben etiquetarse con su alcance real. La importación manual desde «Compartir» es el fallback inicial para publicaciones que el usuario decida enviar a Radar.

## Arquitectura propuesta

1. Android app nativa: interfaz, gestión de fuentes, motor de clasificación, SQLite local y notificaciones internas.
2. WhatsApp experimental: componente aislado con Baileys 7.x, solo lectura, QR y selección de grupos. No se mezcla con la app Android ni se simula conexión cuando el servicio no está activo.
3. Seguridad de sesión: almacenamiento cifrado y local siempre que sea viable; si requiere un servicio externo, el usuario debe conocer dónde se almacenan las claves y aceptar esa arquitectura antes de vincular la cuenta.
4. Facebook: OAuth oficial solo para permisos disponibles; sin prometer acceso a grupos.
5. Importación manual: Android Sharesheet como entrada universal.
6. Motor: intención compra/venta, producto, precio, cantidad, ubicación, contacto, fecha, deduplicación y prioridad.
7. Privacidad: datos de oportunidades almacenados localmente, controles para borrar cada fuente, cerrar sesión y eliminar datos.

## Bloqueos que deben resolverse antes de una APK conectable

- Definir dónde se ejecutará Baileys. Un servicio Render gratuito puede dormir y su disco efímero no sirve para mantener una sesión segura; no desplegar ni guardar sesiones personales allí por defecto.
- Integrar almacenamiento de sesión cifrado y probar que claves y credenciales nunca se filtran en logs/artefactos.
- Probar QR, reconexión, selección de grupos y lectura de mensajes nuevos en dispositivo real con cuenta secundaria.
- Aclarar qué mensajes se entregan al dispositivo vinculado; no asumir que se recuperará todo el historial anterior.
- Facebook necesita una fuente autorizada concreta; OAuth por sí solo no basta.

## Criterios de aceptación

No llamar «conectado» a un conector hasta que:
- El QR se haya emparejado de verdad y la sesión se haya reanudado después de reiniciar el componente.
- El usuario vea los grupos que realmente se pueden listar y pueda seleccionar cuáles analizar.
- Un mensaje de prueba de un grupo seleccionado produzca un hallazgo local correcto.
- Se comprueben desconexión, cierre de sesión, revocación y borrado de credenciales.
- Los límites y riesgos estén visibles en la app.

## Estado actual

La rama contiene el prototipo de notificaciones 0.1.1 y documentación de decisión. Aún no existe conector QR funcional, ni Facebook OAuth integrado, ni una APK nueva. El siguiente desarrollo debe sustituir la arquitectura de notificaciones, no disfrazarla como integración directa.
