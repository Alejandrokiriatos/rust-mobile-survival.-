# Instalar la prueba local de WhatsApp en Termux

Esta carpeta contiene un conector experimental para lectura de mensajes de grupos seleccionados. No es una APK ni forma parte todavía de la interfaz final de Radar Comercial.

## Requisitos

- Android 7 o superior; el teléfono del usuario utiliza Android 13.
- Termux actualizado (preferiblemente v0.118.0 o posterior), instalado desde una única fuente oficial compatible. No mezclar APK de F-Droid y GitHub: sus firmas pueden diferir.
- Node.js LTS de Termux 20 o superior.
- Espacio para descargar Termux, Node y dependencias. La instalación universal de Termux y su bootstrap pueden rondar 180 MB.
- Para el primer emparejamiento, usar una cuenta secundaria de WhatsApp y un grupo de prueba.

## Descarga ligera de esta carpeta

Abrir Termux y ejecutar estos comandos:

```sh
pkg update -y
pkg install -y nodejs-lts curl
node --version
mkdir -p ~/radar-whatsapp
cd ~/radar-whatsapp
BASE="https://raw.githubusercontent.com/Alejandrokiriatos/rust-mobile-survival.-/radar-comercial-v1/radar-comercial/termux-bridge"
curl -fL "$BASE/package.json" -o package.json
curl -fL "$BASE/core.mjs" -o core.mjs
curl -fL "$BASE/server.mjs" -o server.mjs
curl -fL "$BASE/.gitignore" -o .gitignore
npm install --omit=dev
npm test
npm start
```

El primer `npm install` descarga Baileys 7.2.3 y sus dependencias. No debe cambiarse por una versión más antigua: Baileys advierte que 7.1.1 a 7.2.1 tienen una vulnerabilidad crítica; 7.2.2 o posterior es el mínimo recomendado.

## Cómo comprobar el entorno

En Termux ejecutar:

```sh
node -p "'Node ' + process.version + ' | arquitectura ' + process.arch + ' | plataforma ' + process.platform"
```

El script soporta las arquitecturas que el Node de Termux pueda ejecutar. En caso de error de instalación de WebAssembly o del paquete Baileys, guardar el texto del error y detenerse; no intentar bajar a una versión vulnerable.

## API local

El servidor escucha exclusivamente en `127.0.0.1:8765`, no en la red Wi-Fi ni en Internet. Al iniciar muestra un token aleatorio de 64 caracteres; copiarlo directamente en la futura pantalla de conexión de Radar. El token solo vive en memoria y cambia al reiniciar.

Todos los endpoints excepto `/health` requieren el encabezado:

```
Authorization: Bearer TU_TOKEN
```

Prueba de estado desde otra sesión Termux:

```sh
curl http://127.0.0.1:8765/health
curl -H "Authorization: Bearer TU_TOKEN" http://127.0.0.1:8765/v1/status
```

Endpoints de la versión 0.1:
- `POST /v1/connect`: inicia el emparejamiento.
- `GET /v1/qr`: devuelve un QR PNG como data URL mientras esté disponible.
- `POST /v1/pairing-code` con JSON `{"phoneNumber":"535XXXXXXXX"}`: alternativa para introducir un código desde «Dispositivos vinculados → Vincular con número de teléfono» en el mismo móvil.
- `GET /v1/groups`: lista los grupos que el conector haya podido descubrir.
- `POST /v1/groups/selection` con JSON `{"groupIds":["ID@g.us"]}`: activa solo esos grupos para análisis.
- `GET /v1/messages`: obtiene mensajes nuevos capturados de los grupos elegidos.
- `POST /v1/logout`: cierra la sesión vinculada y borra el estado de autenticación en memoria.

## Limitaciones deliberadas de esta prueba

- No se guarda la sesión de WhatsApp en disco. Si Termux se cierra o el teléfono mata el proceso, hay que emparejar otra vez. Se eligió así para validar el flujo sin dejar claves de sesión persistentes ni sin cifrar.
- El servidor guarda mensajes en RAM, hasta 150 eventos recientes; no hay historial duradero todavía.
- Solo procesa texto y pies de foto de mensajes nuevos de grupos seleccionados; no descarga adjuntos ni lee chats privados.
- No envía mensajes, no responde, no reacciona, no se une a grupos y no publica.
- No se garantiza la recuperación del historial anterior.
- Baileys es un proyecto independiente y no oficial, no está respaldado por WhatsApp/Meta. Su uso puede provocar desconexiones o restricciones de la cuenta. Continuar solo con cuenta secundaria y aceptando ese riesgo.

## Android puede cerrar procesos

En Android 12 y posteriores, Termux puede verse afectado por límites del sistema y por la optimización de batería. Mantener Termux en primer plano durante la primera prueba y desactivar la optimización de batería solo para Termux si el fabricante permite esa opción. No instalar Termux:Boot ni activar ejecución permanente hasta medir estabilidad y batería.
