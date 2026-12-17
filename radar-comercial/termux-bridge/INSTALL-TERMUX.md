# Instalar la prueba local de WhatsApp en Termux

Esta versión incorpora una primera integración entre la APK Radar Comercial y un conector Node.js que corre en el mismo teléfono. La APK no abre la cuenta de WhatsApp por sí sola: Termux mantiene el proceso local.

## Antes de empezar

- Android 13 es compatible a nivel de sistema.
- Instala Termux actualizado desde una sola fuente oficial. No mezcles versiones de F-Droid y GitHub porque pueden tener firmas distintas.
- La receta actual de `nodejs-lts` de Termux ofrece Node.js 24.24.0; Baileys 7.2.3 exige Node.js 20 o superior.
- Reserva aproximadamente 180 MB o más para Termux, bootstrap, Node y dependencias. El consumo exacto varía por arquitectura y versión.
- La primera prueba debe hacerse con una cuenta secundaria de WhatsApp y un grupo de prueba. El conector es comunitario/no oficial y WhatsApp puede desconectarlo o restringir la cuenta.
- No introduzcas contraseñas, códigos de verificación ni tokens en el repositorio. No compartas el token que aparece en Termux.

## Instalar y arrancar

Abre Termux y pega el bloque completo:

```sh
pkg update -y
pkg install -y nodejs-lts npm curl
node -p "'Node ' + process.version + ' | arquitectura ' + process.arch + ' | plataforma ' + process.platform"
mkdir -p ~/radar-whatsapp
cd ~/radar-whatsapp
BASE="https://raw.githubusercontent.com/Alejandrokiriatos/rust-mobile-survival.-/radar-comercial-v1/radar-comercial/termux-bridge"
curl -fL "$BASE/package.json" -o package.json
curl -fL "$BASE/core.mjs" -o core.mjs
curl -fL "$BASE/server.mjs" -o server.mjs
npm install --omit=dev
node --check server.mjs
npm test
npm start
```

La primera instalación de dependencias puede tardar y consumir datos móviles. Si falla la instalación de Baileys/WASM, no fuerces versiones antiguas ni instales paquetes de fuentes desconocidas; copia el error para revisarlo.

Al arrancar, Termux mostrará un token aleatorio de 64 caracteres. Déjalo ejecutándose en primer plano durante la prueba.

## Conectar desde Radar Comercial

1. Abre Radar Comercial 0.2.0 Local Preview.
2. Copia el token mostrado en Termux, pégalo en la casilla de Radar y pulsa «Guardar token de forma cifrada».
3. Pulsa «Comprobar conexión local» y después «Iniciar vinculación de WhatsApp».
4. Para emparejar con QR, muéstralo en Radar y escanéalo desde otro dispositivo: WhatsApp → Dispositivos vinculados → Vincular dispositivo.
5. Como el QR no puede escanearse con la misma pantalla del teléfono, también puedes introducir tu número con código de país y usar «Obtener código alternativo». En WhatsApp, abre Dispositivos vinculados → Vincular con número de teléfono e introduce el código que muestra Radar.
6. Espera a que Radar muestre «connected», pulsa «Actualizar lista de grupos», marca solo el grupo de prueba y pulsa «Guardar selección de grupos».
7. Añade términos de interés; los mensajes de texto y pies de foto nuevos de ese grupo se analizarán localmente.

No des por hecho que el historial anterior aparecerá. Esta prueba escucha eventos nuevos y solo procesa grupos seleccionados.

## Cómo funciona el puente local

- El servidor escucha exclusivamente en `127.0.0.1:8765`; no abre el puerto a la red Wi-Fi ni a Internet.
- La API requiere un token aleatorio Bearer. Radar lo guarda cifrado con Android Keystore AES-GCM.
- La sesión de WhatsApp y las claves Signal permanecen solo en memoria en esta prueba. No se guardan en archivos, SQLite, logs ni GitHub.
- Si Termux se cierra o Android mata el proceso, las claves desaparecen y hay que volver a vincular. El token local cambia al reiniciar Termux y Radar debe recibir el nuevo.
- Para revisar la salud local, desde otra sesión Termux: `curl http://127.0.0.1:8765/health`.

## Privacidad, límites y salida segura

- Solo mensajes de texto y pies de foto nuevos de grupos marcados; máximo 150 eventos recientes en RAM del puente.
- No lee chats privados, no descarga imágenes/archivos, no publica, no responde, no reacciona, no se une a grupos y no ejecuta acciones en tu nombre.
- Baileys no es una API oficial de Meta/WhatsApp; no hay garantía de continuidad, acceso a todos los mensajes ni ausencia de restricciones de cuenta.
- Para salir y desvincular, usa el botón «Cerrar sesión y desvincular WhatsApp» de Radar mientras Termux siga abierto. Después puedes cerrar Termux. Si cierras Termux a la fuerza sin cerrar sesión, la sesión local en RAM se pierde, pero puede quedar una entrada de dispositivo vinculado en WhatsApp; elimínala manualmente desde Dispositivos vinculados.
- La APK utiliza HTTP solo para hablar con `127.0.0.1`. No cambies la dirección del servidor a una IP de Wi-Fi ni publiques el puerto.
- No habilites arranque automático ni Termux:Boot hasta comprobar consumo y estabilidad en el TECNO. Mantén Termux en primer plano durante la primera prueba; Android puede detener procesos en segundo plano.

## Comprobaciones automáticas ya realizadas

GitHub Actions comprobó:
- instalación de Baileys 7.2.3 en Node 24;
- sintaxis del servidor;
- importación de las funciones exportadas por Baileys;
- pruebas de extracción de texto y filtro de grupos.

Todavía faltan emparejamiento QR/código, lectura en un grupo real y prueba de consumo/estabilidad en el teléfono físico.
