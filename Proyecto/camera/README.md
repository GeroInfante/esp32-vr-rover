# Cámara ESP32-CAM

El proyecto usa dos placas. La ESP32-CAM DFR0602 crea el AP, sirve la interfaz web y el stream MJPEG, y reenvía las tramas JSON recibidas por WebSocket. Una ESP32 DevKit V1 ejecuta `ControlRouter`, los drivers de control y el driver del puente H. La microSD de la CAM no se utiliza; GPIO13 queda reservado para UART1 TX.

## Confirmar la placa antes de flashear

El sensor de tu flex es **OV3660**. El firmware usa `esp_camera` y reporta el PID detectado por Serial y en `/health`.

El pinout incluido asume una **placa host AI Thinker ESP32-CAM**:

- PlatformIO: `board = esp32cam` en el `platformio.ini` raíz.
- Pinout: constantes `cameraPin...` en `src/camera_stream.cpp`.
- Resolución inicial: VGA, JPEG.

El pinout de `src/camera_stream.cpp` es el de AI Thinker. Si la placa host es otra variante, hay que ajustar esas constantes.

Usa una fuente estable de 5 V con capacidad suficiente para los picos de la cámara y el Wi-Fi. Para programar, el adaptador USB-serial debe usar lógica UART de 3.3 V y compartir GND con la placa. En una AI Thinker sin base de programación, GPIO0 debe conectarse a GND durante la carga y desconectarse para iniciar el stream.

## Cableado UART y motores

El enlace CAM→DevKit es unidireccional a 115200 baudios, con una trama por línea (`JSON` + `LF`):

| ESP32-CAM DFR0602 | ESP32 DevKit V1 | Función |
| --- | --- | --- |
| GPIO13 / TX1 | GPIO16 / RX2 | JSON y heartbeat desde la CAM |
| GND | GND | Referencia común |

No conectar el TX del DevKit. No se usa GPIO1/TX0 de la CAM, por lo que su puerto USB-serial queda disponible para depuración. No montar ni inicializar una tarjeta microSD mientras GPIO13 se use para UART.

Pines iniciales del puente H en la ESP32 DevKit V1:

| Señal | GPIO DevKit |
| --- | ---: |
| Motor derecho IN1 / IN2 / PWM | 25 / 26 / 27 |
| Motor izquierdo IN1 / IN2 / PWM | 32 / 33 / 23 |

Alimenta los motores desde la fuente apropiada a través del puente H, no desde 3V3 de la placa. Comparte GND de la fuente, el puente H y ambas ESP32. Verifica los GPIO de la revisión física de la DevKit antes de conectar motores.

La CAM envía `!` como heartbeat cada 200 ms mientras haya al menos un cliente WebSocket conectado y `!STOP` al desconectarse el último. Si el controlador no recibe heartbeat durante 750 ms, frena y exige una nueva selección de driver. Cada mensaje JSON recibido por WebSocket se reenvía sin modificar, terminado en `LF`; las líneas vacías, demasiado largas (>512 bytes) o con CR/LF literal se rechazan.

## Red y endpoint

La ESP32-CAM crea el punto de acceso y también sirve la cámara:

- SSID: `Proyecto-Autito`
- Contraseña: `autito1234` (debe coincidir con `src/web_control_interface.cpp`).
La página principal se sirve desde `http://192.168.4.1`. El stream y el estado usan el puerto 82 del mismo host:

- Stream: `http://192.168.4.1:82/stream`.
- Estado: `http://192.168.4.1:82/health`.
- Stream UDP para Unity: puerto `5005`.

Unity envía `START` al puerto 5005 para registrar su IP y puerto origen. La CAM responde con JPEG fragmentados y reemplaza el registro si Unity vuelve a enviar `START`. Al desactivar el componente Unity envía `STOP`.

Cada datagrama UDP usa este encabezado little-endian de 16 bytes:

| Offset | Tipo | Campo |
| --- | --- | --- |
| 0 | 4 bytes | Magic `AEC1` |
| 4 | uint32 | ID del frame |
| 8 | uint32 | Largo total del JPEG |
| 12 | uint16 | Índice de parte |
| 14 | uint16 | Cantidad de partes |
| 16 | bytes | Datos JPEG |

La carga útil máxima es de 1384 bytes por datagrama. Un frame incompleto se descarta en Unity.

La sección “Solo cámara” inicia la petición y la cancela al salir del modo.

## Compilar y cargar

Desde la raíz del proyecto, compila cada firmware por separado:

```sh
pio run -e esp32cam
pio run -e esp32dev
```

Carga cada entorno a la placa correspondiente con `pio run -e esp32cam -t upload` o `pio run -e esp32dev -t upload`. Si PlatformIO no detecta automáticamente el puerto, indica `--upload-port`. El monitor serie de la CAM muestra Wi-Fi/cámara y el del DevKit muestra el estado del router y la UART.

## Prueba

1. Carga `esp32cam` en la DFR0602 y `esp32dev` en la ESP32 DevKit; conecta GPIO13→GPIO16 y GND común.
2. Confirma por Serial que el AP inició y que `esp_camera` inicializó con PID OV3660 (`0x3660`).
3. Con el teléfono conectado al AP, abre `http://192.168.4.1:82/health`; debe responder con `"camera":"ready"` y el PID del sensor.
4. Abre `http://192.168.4.1:82/stream` y confirma que el video se actualice.
5. Entra a “Solo cámara” en `http://192.168.4.1`, cambia a otro modo y vuelve a entrar.

Si `/health` no responde, revisa el monitor serie y que estés conectado al AP de la ESP32-CAM. Si responde con `"camera":"unavailable"`, revisa el flex, el pinout y la alimentación; Serial muestra el error de inicialización.
