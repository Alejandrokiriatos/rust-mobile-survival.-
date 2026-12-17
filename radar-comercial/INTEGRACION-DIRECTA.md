# Radar Comercial — decisión de integración directa

Estado: evaluación técnica iniciada en la rama `radar-comercial-v1`.
Fecha: 2026-12-17.

## Objetivo del producto

Radar Comercial debe detectar oportunidades de compra y venta en fuentes elegidas por el usuario, analizar el texto localmente y guardar los hallazgos únicamente en SQLite en el teléfono.

El usuario ha rechazado expresamente el modelo basado en NotificationListenerService. La versión 0.1.1 anterior es un prototipo descartable y NO representa la arquitectura objetivo.

## Hallazgo técnico que bloquea la integración universal

### WhatsApp personal

- El QR de «Dispositivos vinculados» es un flujo de WhatsApp Web/cliente vinculado, no una API pública para que una aplicación Android de terceros lea los grupos de una cuenta personal.
- La WhatsApp Business Platform/Cloud API es una integración oficial distinta y no equivale a vincular una cuenta personal por QR ni proporciona un lector universal de grupos personales.
- Usar librerías que imitan WhatsApp Web/WhatsApp Multi-Device implica protocolo no oficial, dependencia de ingeniería inversa, riesgo de desconexión/bloqueo y mantenimiento continuo. No se debe prometer estabilidad ni solicitar credenciales fuera de la pantalla oficial de vinculación.
- No implementar scraping oculto ni guardar claves de sesión sin cifrado.

### Facebook

- El inicio de sesión OAuth puede autenticar al usuario para permisos que Meta conceda, pero no da acceso general a los grupos privados ni a sus publicaciones.
- La documentación actual de Meta señala que `/me/groups` corresponde a una función retirada; el changelog de Graph API v19 documenta la retirada de Groups API y permisos asociados.
- Por tanto, un inicio de sesión correcto NO significa que Radar pueda recorrer automáticamente los grupos del usuario.

## Arquitectura segura que sí se puede construir

1. Capa de conectores independientes: WhatsApp, Facebook y entrada compartida.
2. Conectores oficiales primero: solo datos y permisos que la plataforma realmente entregue.
3. Importación voluntaria desde «Compartir» hacia Radar para mensajes/publicaciones que el usuario decida analizar cuando no exista API de lectura.
4. Motor local de intención: compra, venta, oferta, búsqueda, precio, ubicación y producto.
5. SQLite local, deduplicación y alertas locales; sin servidor ni nube.
6. Pantalla de fuentes/grupos con estados reales: conectado, permiso limitado, importación manual o no disponible. Nunca mostrar «conectado» si solo se abrió otra aplicación.

## Criterios de aceptación antes de anunciar una conexión

- Demostrar en un dispositivo real el emparejamiento QR, persistencia de sesión y recepción de un mensaje de prueba en un grupo de prueba.
- Demostrar qué datos se pueden leer y documentar qué grupos quedan fuera.
- Para Facebook, demostrar OAuth y lectura de una fuente concreta con permiso vigente; no asumir acceso a Groups API.
- No automatizar acciones, enviar mensajes ni publicar en nombre del usuario.
- Probar desconexión, cierre de sesión, revocación y borrado local de datos.

## Próxima decisión necesaria

No hay una integración oficial que cumpla simultáneamente «QR de cuenta personal + lectura de todos los grupos de WhatsApp» y «login Facebook + lectura de todos los grupos». Antes de implementar un cliente no oficial de WhatsApp, el usuario debe aceptar expresamente el riesgo de bloqueo/desconexión y que no se puede garantizar acceso a todos los chats. Para Facebook, la lectura general de grupos no se puede prometer ni siquiera con OAuth.
