# Cámara ESP32-CAM

La AI Thinker ESP32-CAM es la única placa del proyecto. El firmware raíz crea el AP y sirve la interfaz de control; la cámara y el stream MJPEG se ejecutan en esa misma placa.

## Confirmar la placa antes de flashear

El sensor de tu flex es **OV3660**. El firmware usa `esp_camera` y reporta el PID detectado por Serial y en `/health`.

El pinout incluido asume una **placa host AI Thinker ESP32-CAM**:

- PlatformIO: `board = esp32cam` en el `platformio.ini` raíz.
- Pinout: constantes `cameraPin...` en `src/camera_stream.cpp`.
- Resolución inicial: VGA, JPEG.

El pinout de `src/camera_stream.cpp` es el de AI Thinker. Si la placa host es otra variante, hay que ajustar esas constantes.

Usa una fuente estable de 5 V con capacidad suficiente para los picos de la cámara y el Wi-Fi. Para programar, el adaptador USB-serial debe usar lógica UART de 3.3 V y compartir GND con la placa. En una AI Thinker sin base de programación, GPIO0 debe conectarse a GND durante la carga y desconectarse para iniciar el stream.

## Red y endpoint

La ESP32-CAM crea el punto de acceso y también sirve la cámara:

- SSID: `Proyecto-Autito`
- Contraseña: `autito1234` (debe coincidir con `src/web_control_interface.cpp`).
La página principal se sirve desde `http://192.168.4.1`. El stream y el estado usan el puerto 82 del mismo host:

- Stream: `http://192.168.4.1:82/stream`.
- Estado: `http://192.168.4.1:82/health`.

La sección “Solo cámara” inicia la petición y la cancela al salir del modo.

## Compilar y cargar

Desde la raíz del proyecto:

```sh
pio run
pio run -t upload
pio device monitor
```

Selecciona el puerto de la ESP32-CAM con `--upload-port` o `--port` si PlatformIO no lo detecta automáticamente.

## Prueba

1. Carga el firmware raíz en la ESP32-CAM y reinicia la placa.
2. Confirma por Serial que el AP inició y que `esp_camera` inicializó con PID OV3660 (`0x3660`).
3. Con el teléfono conectado al AP, abre `http://192.168.4.1:82/health`; debe responder con `"camera":"ready"` y el PID del sensor.
4. Abre `http://192.168.4.1:82/stream` y confirma que el video se actualice.
5. Entra a “Solo cámara” en `http://192.168.4.1`, cambia a otro modo y vuelve a entrar.

Si `/health` no responde, revisa el monitor serie y que estés conectado al AP de la ESP32-CAM. Si responde con `"camera":"unavailable"`, revisa el flex, el pinout y la alimentación; Serial muestra el error de inicialización.
