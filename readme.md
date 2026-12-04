# Autito: auto RC con ESP32, ESP32-CAM y control remoto

Proyecto final de Sistemas Embebidos 2026.

Autito es un auto a control remoto con dos placas ESP32 y video en vivo. El celular, o los lentes Meta Quest 2, se conectan por Wi-Fi solo a la ESP32-CAM. La CAM transmite el video y reenvía los comandos por UART a una ESP32 DevKit, que maneja el puente H y los cuatro motores.

| Proyecto | Carpeta | Corre en | Rol |
| --- | --- | --- | --- |
| App Android «Autito» | `AplicacionAndroid/` | Celular con Android 8.0 o superior | Control remoto y visor de video |
| Firmware de red y cámara | `Proyecto/`, entorno `esp32cam` | ESP32-CAM | Wi-Fi, WebSocket, video y reenvío por UART |
| Firmware de motores | `Proyecto/`, entorno `esp32dev` | ESP32 DevKit V1 | Interpreta los comandos y maneja el puente H |
| Demo VR (experimental) | `Proyecto/unity/` | Meta Quest 2 con Unity | Demo jugable: video en los lentes y volante/acelerador |

Hay además una página de prueba, `Proyecto/web/index.html`, que habla el mismo protocolo que la app.

## Cómo compilar y cargar

Los dos firmwares comparten el proyecto PlatformIO de `Proyecto/` y se cargan por separado:

```sh
cd Proyecto
pio run -e esp32cam -t upload   # ESP32-CAM
pio run -e esp32dev -t upload   # ESP32 DevKit
```

La app se abre con Android Studio desde `AplicacionAndroid/`. El proyecto Unity está explicado en [`Proyecto/unity/README.md`](Proyecto/unity/README.md).

## Arquitectura

```mermaid
flowchart LR
    subgraph Clientes
        APP[App Android]
        VR[Meta Quest 2 · Unity<br/>experimental]
        WEB[Página web de prueba]
    end
    subgraph Auto
        CAM[ESP32-CAM<br/>Wi-Fi + cámara]
        DEV[ESP32 DevKit V1<br/>motores]
        HB[Puente H<br/>2 canales]
        M[4 motores DC<br/>2 por lado en paralelo]
    end
    APP & VR & WEB -- "comandos JSON<br/>WebSocket :81" --> CAM
    CAM -- "video JPEG<br/>UDP :5005 / MJPEG :82" --> APP & VR
    CAM == "UART 115200<br/>GPIO13 → GPIO16" ==> DEV
    DEV -- "IN1 · IN2 · PWM<br/>por lado" --> HB
    HB --> M
```

## Diagramas UML

### Clases del firmware de motores (ESP32 DevKit)

El firmware separa tres capas: el enrutador que valida el JSON, los *drivers* de control (uno por forma de manejar) y las acciones sobre el auto. Cada driver se identifica por el `id()` que manda el cliente en `select`: `joystick`, `gyroscope`, `wasd` y `unity`. Para agregar una forma nueva de manejar alcanza con una clase que implemente `ControlDriver` y registrarla en el `ControlRouter`.

```mermaid
classDiagram
    direction LR

    class ControlRouter {
        +maxDrivers = 8
        +maxFrameSize = 512
        -drivers_ : ControlDriver[8]
        -driverCount_ : size_t
        -selectedDriver_ : ControlDriver
        +registerDriver(driver) bool
        +handleFrame(frame, length) bool
        +resetSelection()
        -findDriver(id) ControlDriver
    }

    class ControlDriver {
        <<interface>>
        +id() string
        +process(data) bool
    }

    class JoystickDriver {
        +id() string
        +process(data) bool
    }
    class GyroscopeDriver {
        +id() string
        +process(data) bool
    }
    class KeysDriver {
        +id() string
        +process(data) bool
    }
    class UnityDriver {
        +id() string
        +process(data) bool
    }

    class CarActions {
        <<interface>>
        +setThrottle(value)
        +setSteering(value)
        +brake()
        +setReverse(reverse)
    }

    class DriverCarActions {
        -reverse_ : bool
        +setThrottle(value)
        +setSteering(value)
        +brake()
        +setReverse(reverse)
    }

    class driver_car {
        <<módulo C>>
        +car_init()
        +accelerate(speed)
        +turn_wheels(angle)
        +brake()
        +shift_gear()
        +update_motors()
    }

    ControlRouter o-- "0..8" ControlDriver : registra
    ControlRouter --> "0..1" ControlDriver : seleccionado
    ControlDriver <|.. JoystickDriver
    ControlDriver <|.. GyroscopeDriver
    ControlDriver <|.. KeysDriver
    ControlDriver <|.. UnityDriver
    JoystickDriver --> CarActions
    GyroscopeDriver --> CarActions
    KeysDriver --> CarActions
    UnityDriver --> CarActions
    CarActions <|.. DriverCarActions
    DriverCarActions ..> driver_car : usa
```

### Secuencia de un comando de manejo

Muestra un comando desde que se mueve el joystick hasta que gira el motor, y el freno de seguridad cuando se corta el enlace.

```mermaid
sequenceDiagram
    autonumber
    actor U as Usuario
    participant APP as App Android
    participant CAM as ESP32-CAM
    participant DEV as ESP32 DevKit
    participant HB as Puente H

    APP->>CAM: WebSocket :81 conecta
    CAM->>DEV: "!" (latido)
    APP->>CAM: {"type":"select","driver":"joystick"}
    CAM->>DEV: misma línea JSON + \n por UART
    DEV->>DEV: ControlRouter elige JoystickDriver

    loop cada 200 ms mientras haya clientes
        CAM->>DEV: "!"
    end

    U->>APP: mueve el joystick
    APP->>CAM: {"type":"control","data":{"x":0.2,"y":-0.8}} (máx. 1 cada 80 ms)
    CAM->>DEV: reenvío por UART
    DEV->>DEV: JoystickDriver → DriverCarActions
    DEV->>HB: IN1/IN2 (sentido) + PWM (velocidad)

    alt se desconecta el último cliente
        CAM->>DEV: "!STOP"
        DEV->>HB: freno (IN1 = IN2 = LOW, PWM 0)
    else no llega "!" durante 750 ms
        DEV->>HB: freno y se borra el driver elegido
    end
```

## Aplicación Android

La app «Autito» muestra el video de la cámara a pantalla completa y manda los comandos de manejo por WebSocket a la ESP32-CAM. Nunca habla directo con la placa de motores.

- **Código:** `AplicacionAndroid/`, Kotlin con Jetpack Compose, minSdk 26 (Android 8.0), targetSdk 36, OkHttp para el WebSocket.
- **Módulos:** `core` tiene la lógica pura (mensajes, video, cálculo de inclinación); `app` tiene la interfaz, los sensores y el manejo del Wi-Fi.
- **Pantalla:** horizontal, con un HUD que muestra el estado del enlace y del video y barras de tracción y dirección.

| Canal | Destino por defecto | Funcionamiento |
| --- | --- | --- |
| Control | `ws://192.168.4.1:81` | WebSocket con ping cada 2 s; si se corta, reintenta cada 2 s |
| Video UDP (por defecto) | `192.168.4.1:5005` | Manda `START` y lo repite cada 2 s; rearma los JPEG del protocolo AEC1; manda `STOP` al salir |
| Video MJPEG (alternativa) | `http://192.168.4.1:82/stream` | Se elige en Ajustes |
| Estado de la cámara | `http://192.168.4.1:82/health` | Se consulta cada 3 s cuando dejan de llegar imágenes |

| Modo | `driver` | Entrada |
| --- | --- | --- |
| Joystick | `joystick` | Joystick táctil; máximo un mensaje cada 80 ms |
| Giroscopio | `gyroscope` | Inclinación del celular; la posición inicial es el cero |
| Botones | `wasd` | Botones en pantalla o teclado W/A/S/D y flechas |

En todos los modos hay botones de marcha D (adelante) y R (reversa).

**Seguridad en la app:** manda neutro antes de cambiar de modo o de marcha, y al pasar a segundo plano o perder el foco. Ata el proceso a la red del auto aunque no tenga internet (`bindProcessToNetwork`) y toma un WifiLock de baja latencia.

## Demo VR con Meta Quest 2 (experimental)

Es una demo jugable, pero una versión experimental. `Esp32UnityController.cs` se conecta al mismo WebSocket, elige el driver `unity` y manda `steering` y `throttle` entre −1 y 1. `Esp32CameraReceiver.cs` recibe el video por el mismo canal UDP y lo muestra como textura en la escena. El auto no distingue quién lo maneja: cualquier cliente que hable este protocolo sirve.

## Placa 1: ESP32-CAM (red, control y video)

Crea la red Wi-Fi, recibe los comandos por WebSocket, los reenvía por UART a la placa de motores y transmite el video.

- **Hardware:** ESP32-CAM DFR0602 con pinout AI Thinker, sensor OV3660, PSRAM.
- **Firmware:** `Proyecto/src/main.cpp`, `web_control_interface.cpp`, `camera_stream.cpp`.

| Servicio | Puerto | Protocolo | Uso |
| --- | --- | --- | --- |
| Punto de acceso | — | SSID `Proyecto-Autito`, clave `autito1234`, IP `192.168.4.1` | Red a la que se conecta el cliente |
| Control | 81 | WebSocket, texto JSON (máx. 512 bytes) | Recibe comandos y los reenvía por UART |
| `/stream` | 82 | HTTP MJPEG | Video para navegador o app |
| `/health` | 82 | HTTP JSON | Estado de la cámara |
| Video UDP | 5005 | UDP con encabezado propio AEC1 | Video de baja latencia para la app y Unity |

**Video UDP:** el cliente envía `START` al puerto 5005 y la CAM le manda un cuadro cada 100 ms (unos 10 fps como máximo); `STOP` corta el envío. Cada JPEG se parte en datagramas de hasta 1384 bytes de datos con este encabezado little-endian de 16 bytes:

| Offset | Tamaño | Campo |
| --- | --- | --- |
| 0 | 4 bytes | Magic `AEC1` |
| 4 | uint32 | ID del cuadro |
| 8 | uint32 | Largo total del JPEG |
| 12 | uint16 | Índice de parte |
| 14 | uint16 | Cantidad de partes |
| 16 | hasta 1384 bytes | Datos JPEG |

El receptor descarta los cuadros incompletos: si se pierde uno, llega el siguiente.

## Placa 2: ESP32 DevKit V1 (motores)

No usa Wi-Fi: escucha la UART que viene de la CAM, interpreta el JSON y maneja un puente H de dos canales con giro diferencial.

- **Firmware:** `Proyecto/src/motor_main.cpp`, `control.cpp`, `driver_car.cpp`, `driver_car_actions.cpp` y los `driver_control_*.cpp`.
- **Bucle principal:** arma líneas desde la UART2, frena si se pierde el latido y aplica el PWM en cada vuelta.

| Modo (`driver`) | Campos de `data` | Traducción |
| --- | --- | --- |
| `joystick` | `x`, `y` en −1…1 | Dirección = `x`; acelerador = −`y` |
| `gyroscope` | `beta`, `gamma` en grados | Acelerador = −`beta`/45, dirección = `gamma`/45, zona muerta 0,1 |
| `wasd` | `forward`, `backward`, `left`, `right` | Adelante = acelerador 1; atrás = freno; izquierda/derecha = dirección |
| `unity` | `steering`, `throttle` en −1…1 | Directo; `throttle` negativo frena |
| Todos | `gear`: `"D"` o `"R"` | Marcha adelante o reversa |

**Control de motores:** el acelerador se convierte a PWM 0–255. En las curvas, la rueda de adentro baja hasta el 30 % (`turn_wheels_factor = 0.3`) del PWM de la de afuera. Antes de invertir el sentido frena, para evitar el pico de corriente en el puente H.

## Comunicación entre las placas

Las dos ESP32 se comunican por **UART a 115200 baudios, 8N1, en un solo sentido**: la CAM transmite y la DevKit solo recibe. Las dos trabajan a 3,3 V, así que se conectan directo.

| ESP32-CAM | ESP32 DevKit V1 | Función |
| --- | --- | --- |
| GPIO13 (UART1 TX) | GPIO16 (UART2 RX) | Tramas JSON y latido |
| GND | GND | Referencia común |

En el código: `Serial1.begin(115200, SERIAL_8N1, -1, 13)` en la CAM y `Serial2.begin(115200, SERIAL_8N1, 16, -1)` en la DevKit.

Una trama por línea, terminada en `\n`:

| Trama | Quién la genera | Efecto en la DevKit |
| --- | --- | --- |
| `!` | La CAM, cada 200 ms mientras haya al menos un cliente | Marca el enlace como activo |
| `!STOP` | La CAM, cuando se desconecta el último cliente | Frena y borra el modo de manejo |
| `{"type":"select","driver":"joystick"}` | El cliente; la CAM la reenvía sin cambios | Elige el modo de manejo |
| `{"type":"control","data":{"x":0.2,"y":-0.8}}` | El cliente | El modo elegido la traduce a acciones |
| `{"type":"control","data":{"gear":"R"}}` | El cliente | Cambia la marcha |

**Reglas de seguridad:**

- Si la DevKit no recibe `!` durante 750 ms, frena, borra el modo seleccionado e ignora el JSON hasta el próximo latido.
- Se descartan las tramas de más de 512 bytes, y una línea incompleta se abandona a los 250 ms.

## Conexionado y alimentación

Una sola batería de 12 V de notebook alimenta todo. Entra al puente H, y la salida de 5 V del puente H alimenta en paralelo a las dos ESP32. Todas las GND se juntan en un nodo de una placa experimental soldada.

```mermaid
flowchart LR
    BAT["Batería 12 V"] -- "12 V" --> HB
    HB["Puente H"] -- "5 V" --> CAM["ESP32-CAM"]
    HB -- "5 V" --> DEV["ESP32 DevKit"]
    CAM -- "GPIO13 → GPIO16 (UART)" --> DEV
    DEV -- "GPIO25 IN1 · GPIO26 IN2 · GPIO27 PWM" --> A["Canal A: motores derechos"]
    DEV -- "GPIO32 IN1 · GPIO33 IN2 · GPIO23 PWM" --> B["Canal B: motores izquierdos"]
    HB --- A
    HB --- B
```

| Placa | Pin | Conectado a | Función |
| --- | --- | --- | --- |
| ESP32-CAM | GPIO13 | DevKit GPIO16 | UART: comandos y latido |
| ESP32-CAM | 5V | Salida 5 V del puente H | Alimentación |
| ESP32-CAM | GND | GND común | Referencia |
| DevKit V1 | GPIO16 | CAM GPIO13 | UART2 RX |
| DevKit V1 | GPIO25 | Puente H, IN1 lado derecho | Sentido |
| DevKit V1 | GPIO26 | Puente H, IN2 lado derecho | Sentido |
| DevKit V1 | GPIO27 | Puente H, PWM lado derecho | Velocidad |
| DevKit V1 | GPIO32 | Puente H, IN1 lado izquierdo | Sentido |
| DevKit V1 | GPIO33 | Puente H, IN2 lado izquierdo | Sentido |
| DevKit V1 | GPIO23 | Puente H, PWM lado izquierdo | Velocidad |
| DevKit V1 | 5V | Salida 5 V del puente H | Alimentación |
| DevKit V1 | GND | GND común | Referencia |

Cada canal del puente H mueve los dos motores de un lado conectados en paralelo. La cámara va por el flex del módulo y no se cablea a mano.

## Dificultades y soluciones

| Dificultad | Solución |
| --- | --- |
| Video y comandos compartiendo el Wi-Fi | Video por UDP y un WebSocket aparte para los comandos |
| Fuentes inestables y GND común en la protoboard | Placa experimental soldada con un nodo de GND y una sola batería de 12 V |
| Desconexiones que volvían errático el movimiento | Alimentación estable y latido cada 200 ms: sin latido, el auto frena |
| Pocos pines libres en la ESP32-CAM | Una segunda ESP32 dedicada a los motores |

## Puntos pendientes

- [ ] La página web selecciona el driver `keys`, pero el firmware lo registra como `wasd`.
- [ ] La página web no envía `gear`, así que desde ahí no hay reversa.
- [ ] La CAM no activa el heartbeat del WebSocket (`enableHeartbeat`): si el celular sale de rango sin cerrar la conexión, el auto puede mantener el último comando hasta que expire el TCP.
- [ ] Mientras alguien mira `/stream`, el servidor del puerto 82 no atiende `/health`. El video UDP no tiene este problema.
- [ ] `brake()` pone IN1 = IN2 = LOW, que en la mayoría de los puentes H deja el motor en rueda libre; para freno activo se usa IN1 = IN2 = HIGH.
