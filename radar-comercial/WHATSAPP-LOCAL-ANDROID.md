# WhatsApp local en Android — evaluación y estado de implementación

Fecha: 2026-12-17
Proyecto: Radar Comercial
Rama: radar-comercial-v1

## Decisión técnica actual

La ruta elegida para el primer prototipo es Termux en el mismo teléfono, con Node.js LTS y Baileys 7.2.3. La investigación actual encontró que Termux ofrece Node.js LTS 24.24.0, que cumple el mínimo Node.js 20 exigido por Baileys 7.2.3. Por eso el runtime móvil Node 18 ya no es el camino considerado.

Fuentes técnicas:
- Baileys: https://github.com/WhiskeySockets/Baileys
- Requisitos de Baileys: https://github.com/WhiskeySockets/Baileys/blob/master/packages/baileys/engine-requirements.js
- Paquete Node LTS de Termux: https://github.com/termux/termux-packages/tree/master/packages/nodejs-lts

## Arquitectura implementada en la rama

- Android nativo mantiene interfaz, términos de interés y SQLite local.
- Un servicio Node.js en Termux ejecuta Baileys, y solo escucha en 127.0.0.1:8765.
- La APK habla con el puente mediante HTTP loopback y un token local aleatorio.
- El token se guarda cifrado mediante Android Keystore AES-GCM.
- El estado de autenticación de WhatsApp (credenciales y claves Signal) permanece en memoria del proceso; no se escribe en disco. Cada reinicio de Termux requiere volver a vincular. Esto es deliberado para la primera prueba, evitando persistir claves de sesión personales sin un diseño de almacenamiento cifrado probado.
- El usuario escoge grupos que el conector realmente haya descubierto; solo los mensajes nuevos de esos grupos se analizan.
- El puente mantiene un máximo de 150 eventos recientes en RAM. La aplicación guarda coincidencias de palabras clave en la base SQLite privada local.

Endpoints locales: /health, /v1/status, /v1/connect, /v1/qr, /v1/pairing-code, /v1/groups, /v1/groups/selection, /v1/messages y /v1/logout.

## Restricciones de seguridad y uso

- Baileys es un cliente comunitario no oficial, no afiliado ni respaldado por WhatsApp/Meta. Puede dejar de funcionar con cambios de protocolo, desconectarse o provocar restricciones de cuenta.
- La primera prueba debe usar una cuenta secundaria y un grupo de prueba. No introducir contraseñas ni códigos de verificación en Radar o en GitHub.
- El QR se escanea desde otro dispositivo. Para vincular desde el mismo teléfono existe el mecanismo oficial de WhatsApp «Vincular con número de teléfono» y el código de emparejamiento del puente.
- Lectura únicamente. No enviar mensajes, responder, reaccionar, unirse a grupos ni publicar.
- Solo texto y pies de foto de mensajes nuevos. No descarga adjuntos, no lee chats privados y no promete recuperar el historial anterior.
- Si se detiene Termux sin pulsar antes «Cerrar sesión y desvincular WhatsApp», las claves volátiles se pierden pero puede quedar una entrada vinculada en la cuenta. Quitarla desde Dispositivos vinculados o usar el botón de cierre de sesión antes de apagar el servicio.
- No exponer el puerto de Termux a Wi-Fi/Internet ni mover la sesión a Render gratis o almacenamiento efímero.

## Facebook

El login OAuth oficial solo concede permisos aprobados. La antigua capacidad general /me/groups fue retirada tras Graph API v3.2; no se promete leer automáticamente todos los grupos. La integración de Facebook queda separada y solo usará fuentes oficiales disponibles o importación manual voluntaria desde Compartir.

## Estado al 17 de diciembre de 2026

Completado en la rama:
- Servicio local de Termux con Baileys 7.2.3 y token en memoria.
- API de salud, conexión, QR/código alternativo, grupos, selección, lectura y cierre de sesión.
- Cliente Android loopback y almacenamiento cifrado del token con Android Keystore.
- Pantalla de Radar reemplazada: ya no muestra el lector de notificaciones.
- El permiso y servicio NotificationListener fueron retirados del Manifest.
- CI de GitHub para Node 24 instaló Baileys, comprobó sintaxis, ejecutó pruebas unitarias y verificó exports. Resultado: success.

Pendiente de validar:
- Build APK Android y tests Gradle en CI para la revisión más reciente.
- Instalar la APK en el TECNO BG6 y validar conexión con Termux local.
- Emparejar cuenta secundaria, listar grupos, seleccionar grupo y leer un mensaje de prueba.
- Medir RAM, batería, consumo de datos y estabilidad con Termux en primer plano.
- Implementar almacenamiento de sesión cifrado persistente solo si la prueba demuestra que realmente hace falta, con ciclo de borrado/revocación probado.
- Facebook OAuth para permisos y fuentes concretas disponibles.

No considerar el conector listo para producción ni vincular la cuenta principal hasta completar pruebas reales.
