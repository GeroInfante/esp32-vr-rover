# Refactorización del control del auto ESP32

Se separó el firmware en módulos para que `src/main.cpp` quede como punto de
entrada y cada archivo tenga una responsabilidad concreta. La interfaz web, los
puertos y el protocolo de movimiento se mantienen.

## Cambios realizados

- `src/main.cpp`: arranque del dispositivo y ciclo principal.
- `src/control.cpp` y `include/control.h`: interpretación de inclinación,
  cálculo de intensidad y acciones de motor (actualmente simuladas por Serial).
- `src/web_interface.cpp` y `include/web_interface.h`: punto de acceso,
  servidor HTTP, WebSocket y despacho de comandos.
- `src/web_page.cpp` y `include/web_page.h`: página HTML servida por el ESP32.
- La zona muerta, el ángulo máximo y la intensidad máxima están agrupados en el
  módulo de control. La configuración Wi-Fi y los puertos están en el módulo de
  interfaz.
- El mensaje WebSocket se construye usando la longitud recibida y se ignoran
  eventos que no sean texto o mensajes vacíos.

## Comportamiento que se conserva

- La página ofrece control por giroscopio y por botones.
- Los comandos siguen usando el formato `beta,gamma` y se envían por WebSocket
  al puerto 81.
- El servidor HTTP continúa sirviendo la interfaz en `/` por el puerto 80.
- El motor se detiene cuando ambos valores se encuentran dentro de la zona
  muerta; fuera de ella se conservan las mismas direcciones y el mismo rango de
  intensidad.
- La configuración y el ciclo de ejecución ahora delegan en la interfaz web
  mediante `iniciarInterfazWeb()` y `actualizarInterfazWeb()`.

## Verificación

Se revisó el formato del diff. No se pudo compilar para la placa
`esp32doit-devkit-v1` porque PlatformIO no está instalado en este entorno.
