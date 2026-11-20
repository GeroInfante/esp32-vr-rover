# Arquitectura de control ESP32

## Responsabilidades

- `src/main.cpp` compone el router, registra los drivers y arranca la interfaz.
- `src/web_control_interface.cpp` crea el Access Point y recibe mensajes de texto por WebSocket. Solo pasa la trama y su longitud al router.
- `src/control.cpp` valida el sobre JSON, conserva el driver seleccionado y entrega el campo `data` al driver. No conoce los formatos específicos.
- `src/driver_control_giroscope.cpp` y `src/driver_control_keys.cpp` validan sus propios payloads y solicitan acciones mediante `CarActions`.
- `src/driver_car_actions.cpp` adapta las acciones a las funciones declaradas por `include/driver_car.h`. No implementa la lógica del vehículo.
- `web/index.html` es una página estática externa que selecciona Gyroscope o Keys y envía los mensajes de control.

Para agregar otro control se implementa un `ControlDriver` y se registra en el punto de composición. El receptor WebSocket y el router no necesitan lógica específica para el driver nuevo.

## Transporte y protocolo

La ESP32 crea el AP `Proyecto-Autito` con contraseña configurable en `src/web_control_interface.cpp`; el servidor WebSocket escucha en el puerto 81. La página externa permite configurar la URL, cuyo valor inicial es `ws://192.168.4.1:81`.

Seleccionar un driver:

```json
{"type":"select","driver":"gyroscope"}
```

Enviar datos al driver seleccionado:

```json
{"type":"control","data":{"beta":0,"gamma":0}}
```

Identificadores y payloads iniciales:

- `gyroscope`: `data` contiene `beta` y `gamma` numéricos.
- `keys`: `data` contiene `forward`, `backward`, `left` y `right` booleanos.

El router limita los frames a 512 bytes, rechaza JSON inválido, selección de driver desconocida, control previo a la selección y payloads inválidos. Si se desconecta el cliente, no se emite una acción de parada automáticamente.

## Límites actuales

Los valores de `beta`/`gamma` se validan como finitos y se pasan a la interfaz de acciones sin calibración. Keys usa valores direccionales básicos: `1` para acelerar, `-1`/`1` para dirección y freno para retroceso. Estos valores no definen límites físicos ni la calibración del auto; deben verificarse antes de conectar o accionar el vehículo.

`include/driver_car.h` contiene declaraciones, pero no se encontraron implementaciones activas para las funciones del vehículo. El firmware no podrá enlazarse hasta que estén disponibles esas implementaciones. No se agregan stubs ni lógica de motor en esta refactorización.

El navegador debe poder cargar la página externa y conectarse al AP al mismo tiempo. DeviceOrientation puede requerir HTTPS, permiso explícito o un contexto seguro según el navegador y el dispositivo.
