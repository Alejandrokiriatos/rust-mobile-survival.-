# Radar Comercial — integración directa y decisión técnica

Fecha de actualización: 17-12-2026
Rama de trabajo: `radar-comercial-v1`

## Objetivo

Radar Comercial analiza fuentes de compra/venta conectadas voluntariamente por el usuario, clasifica oportunidades y guarda coincidencias en SQLite local. El usuario rechazó expresamente leer notificaciones como método principal. La arquitectura de esta rama ya eliminó ese servicio y lo sustituyó por una primera integración local con Termux.

La APK 0.1.1 era un prototipo anterior y no debe usarse como referencia de la nueva integración.

## WhatsApp personal: QR / código de Dispositivos vinculados

Se implementó un conector experimental mediante `@whiskeysockets/baileys` 7.2.3, ejecutado en Node.js LTS dentro de Termux en el mismo teléfono. La receta actual de Termux `nodejs-lts` entrega Node.js 24.24.0, compatible con el mínimo Node.js 20 de Baileys.

El conector incluye:
- API local ligada únicamente a `127.0.0.1:8765`.
- Token aleatorio Bearer de 256 bits mostrado por Termux y guardado cifrado por Android Keystore AES-GCM en Radar.
- Emparejamiento con QR o código por número de teléfono, utilizando el menú oficial «Dispositivos vinculados» de WhatsApp.
- Descubrimiento de grupos y selección explícita de grupos a analizar.
- Lectura de texto/pies de foto de mensajes nuevos de grupos seleccionados; sin historial completo garantizado.
- Estado de autenticación y hasta 150 eventos recientes mantenidos en RAM. Las credenciales y claves Signal no se escriben a disco en esta prueba; reiniciar Termux requiere emparejar de nuevo.
- Cierre de sesión remoto mediante el botón de Radar, mientras el servicio sigue activo.
- Ninguna acción de envío, respuesta, reacción, unión a grupos o publicación.

Baileys es comunitario, no oficial y no está afiliado ni respaldado por WhatsApp/Meta. Puede desconectarse, romperse por cambios de protocolo o provocar restricciones de cuenta. Primera prueba obligatoria: cuenta secundaria y grupo de prueba, nunca la cuenta principal.

## Facebook

Facebook Login es OAuth y concede solo los permisos aprobados. La capacidad general `/me/groups` fue retirada tras Graph API v3.2. No se promete acceso universal a grupos personales. La futura integración solo usará fuentes oficiales disponibles y permisos aprobados; importación manual desde Compartir queda como alternativa voluntaria.

## Arquitectura actual

1. Android nativo: interfaz, palabras de búsqueda, motor de clasificación y SQLite local.
2. Termux: proceso Node con Baileys aislado y enlazado a loopback local.
3. Seguridad: el token de la API local queda cifrado con Android Keystore; las claves de WhatsApp permanecen solo en memoria en esta primera prueba.
4. Facebook: conector OAuth oficial pendiente, limitado a permisos y fuentes concedidas.
5. Fallback: entrada manual voluntaria desde Android Sharesheet pendiente de integrar.

## Pruebas automáticas

GitHub Actions para el puente Node 24:
- instala Baileys 7.2.3;
- comprueba sintaxis del servidor;
- ejecuta pruebas de extracción y filtro de mensajes;
- verifica las exportaciones `makeWASocket` y `initAuthCreds`.

La ejecución inicial del puente terminó con éxito. La compilación Android y sus pruebas Gradle deben terminar en la última revisión antes de distribuir una APK.

## Pendiente de validación real

- Instalar Termux y Radar en el TECNO BG6, verificar `process.arch`, memoria y espacio disponible.
- Emparejar una cuenta secundaria mediante QR desde otro dispositivo o código de vinculación en el mismo teléfono.
- Confirmar listado y selección de grupos, y detectar un mensaje nuevo de prueba.
- Medir RAM, batería, datos y estabilidad manteniendo Termux en primer plano.
- Validar cerrar sesión, revocar dispositivo vinculado y borrado de token.
- Diseñar cifrado persistente de sesión solo después de tener una necesidad real y pruebas de protección/borrado; no guardar claves en texto plano.
- Implementar Facebook únicamente con permisos reales y una fuente disponible.

No marcar «conectado» ni «listo para producción» sin una vinculación real y un mensaje de prueba recibido.
