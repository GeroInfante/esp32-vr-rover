#include "web_page_deprecated.h"

const char paginaHTML[] PROGMEM = R"rawliteral(
<!DOCTYPE html>
<html lang="es">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0, user-scalable=no">
  <title>Control Auto ESP32</title>
  <style>
    body {
      font-family: sans-serif; background: #121212; color: #fff;
      text-align: center; margin: 0; padding: 15px; user-select: none;
    }
    .panel {
      background: #1e1e1e; border-radius: 12px; padding: 15px;
      margin: 10px auto; max-width: 400px; box-shadow: 0 4px 10px rgba(0,0,0,0.5);
    }
    /* Selector de modo */
    .modo-selector {
      display: flex; gap: 8px; margin-bottom: 12px;
    }
    .modo-btn {
      flex: 1; padding: 12px; border: none; border-radius: 8px;
      font-size: 15px; font-weight: bold; cursor: pointer;
      background: #2c2c2c; color: #aaa; transition: 0.2s;
    }
    .modo-btn.activo {
      background: #2979ff; color: #fff;
    }
    /* Botones de acción */
    .btn-accion {
      border: none; padding: 14px; font-size: 16px; font-weight: bold;
      border-radius: 8px; cursor: pointer; width: 100%; margin-top: 10px;
    }
    #btnActivar { background: #00c853; color: #000; }
    #btnCalibrar { background: #ff9100; color: #000; display: none; }

    .dato { font-size: 18px; font-family: monospace; color: #00e5ff; margin: 6px 0; }
    #estado { font-size: 14px; color: #ffab00; margin-bottom: 8px; }
    #camara-box {
      width: 100%; height: 170px; background: #000; border: 2px dashed #444;
      border-radius: 8px; display: flex; align-items: center; justify-content: center;
      color: #777; margin-bottom: 10px;
    }
    .joystick {
      position: relative; width: 240px; height: 240px; max-width: 80vw;
      max-height: 80vw; margin: 18px auto; border-radius: 50%;
      background: radial-gradient(circle, #292929 0 42%, #222 43% 100%);
      border: 2px solid #444; touch-action: none; user-select: none;
    }
    .joystick::before, .joystick::after {
      content: ""; position: absolute; background: #444;
    }
    .joystick::before { width: 1px; height: 100%; left: 50%; }
    .joystick::after { height: 1px; width: 100%; top: 50%; }
    .joystick-stick {
      position: absolute; z-index: 1; left: 50%; top: 50%; width: 76px; height: 76px;
      border-radius: 50%; background: #2979ff; border: 3px solid #90caf9;
      box-shadow: 0 3px 10px rgba(0,0,0,.5); transform: translate(-50%, -50%);
      pointer-events: none;
    }
    .ayuda { color: #aaa; font-size: 13px; line-height: 1.5; }
    .oculto { display: none; }
  </style>
</head>
<body>
  <h3>Control FPV - Auto ESP32</h3>
  <div id="estado">Conectando WebSocket...</div>

  <div class="panel">
    <div id="camara-box">[ Aquí irá el video de la cámara ]</div>

    <!-- Selector para elegir el modo de control -->
    <div class="modo-selector">
      <button id="tabGyro" class="modo-btn activo" onclick="cambiarModo('gyro')">Giroscopio</button>
      <button id="tabBotones" class="modo-btn" onclick="cambiarModo('joystick')">Joystick</button>
    </div>

    <div class="dato">Eje adelante / atrás: <span id="valBeta">0</span></div>
    <div class="dato">Eje izquierda / derecha: <span id="valGamma">0</span></div>

    <!-- Contenedor Modo Giroscopio -->
    <div id="vistaGyro">
      <button id="btnActivar" class="btn-accion" onclick="activarSensores()">Activar Sensores</button>
      <button id="btnCalibrar" class="btn-accion" onclick="calibrarCero()">Calibrar (Reiniciar a 0°)</button>
    </div>

    <!-- Joystick táctil y control por teclado -->
    <div id="vistaBotones" class="oculto">
      <div id="joystick" class="joystick"
           onpointerdown="iniciarJoystick(event)"
           onpointermove="moverJoystick(event)"
           onpointerup="soltarJoystick(event)"
           onpointercancel="soltarJoystick(event)">
        <div id="joystickStick" class="joystick-stick"></div>
      </div>
      <div class="ayuda">Arrastrá el joystick o usá las flechas / WASD.<br>
        En teclado, mantené la tecla para aumentar la velocidad; al soltar, se detiene.</div>
    </div>
  </div>

  <script>
    let ws;
    let modoActual = 'gyro'; // 'gyro' o 'joystick'
    let sensorActivo = false;
    let listenerRegistrado = false;
    let ultimoEnvio = 0;
    const teclasPresionadas = new Set();
    let velocidadTeclado = 0;
    let joystickActivo = false;
    let ultimaMuestraJoystick = 0;
    const VELOCIDAD_MAXIMA = 45;

    let calibrado = false;
    let ceroX = 0, ceroY = 0, ceroZ = 0;

    function conectarWS() {
      ws = new WebSocket('ws://' + window.location.hostname + ':81/');
      ws.onopen = () => {
        document.getElementById('estado').innerText = 'Conectado a ESP32';
        document.getElementById('estado').style.color = '#00e676';
      };
      ws.onclose = () => {
        document.getElementById('estado').innerText = 'Conexión ocupada o perdida. Reintentando...';
        document.getElementById('estado').style.color = '#ff5252';
        setTimeout(conectarWS, 2000);
      };
    }

    function enviarDatos(beta, gamma) {
      document.getElementById('valBeta').innerText = beta;
      document.getElementById('valGamma').innerText = gamma;
      if (ws && ws.readyState === WebSocket.OPEN) {
        ws.send(beta + ',' + gamma);
      }
    }

    // Alternar entre giroscopio y joystick
    function cambiarModo(nuevoModo) {
      modoActual = nuevoModo;

      // Detiene el auto inmediatamente al cambiar de modo
      enviarDatos(0, 0);

      detenerControlAlternativo();
      if (nuevoModo === 'gyro') {
        document.getElementById('tabGyro').classList.add('activo');
        document.getElementById('tabBotones').classList.remove('activo');
        document.getElementById('vistaGyro').classList.remove('oculto');
        document.getElementById('vistaBotones').classList.add('oculto');
        if (sensorActivo) calibrarCero();
      } else {
        document.getElementById('tabBotones').classList.add('activo');
        document.getElementById('tabGyro').classList.remove('activo');
        document.getElementById('vistaBotones').classList.remove('oculto');
        document.getElementById('vistaGyro').classList.add('oculto');
      }
    }

    function actualizarJoystick(x, y, forzarEnvio = false) {
      const radioMaximo = obtenerRadioMaximo();
      const distancia = Math.hypot(x, y);
      if (distancia > radioMaximo) {
        x = x * radioMaximo / distancia;
        y = y * radioMaximo / distancia;
      }

      document.getElementById('joystickStick').style.transform =
        `translate(calc(-50% + ${x}px), calc(-50% + ${y}px))`;

      const ahora = Date.now();
      if (forzarEnvio || ahora - ultimaMuestraJoystick >= 80) {
        const gamma = Math.round(x / radioMaximo * VELOCIDAD_MAXIMA);
        const beta = Math.round(y / radioMaximo * VELOCIDAD_MAXIMA);
        enviarDatos(beta, gamma);
        ultimaMuestraJoystick = ahora;
      }
    }

    function obtenerRadioMaximo() {
      const rect = document.getElementById('joystick').getBoundingClientRect();
      return Math.max(1, Math.min(rect.width, rect.height) / 2 - 42);
    }

    function iniciarJoystick(evento) {
      if (modoActual !== 'joystick') return;
      joystickActivo = true;
      evento.currentTarget.setPointerCapture(evento.pointerId);
      moverJoystick(evento);
    }

    function moverJoystick(evento) {
      if (!joystickActivo || modoActual !== 'joystick') return;
      const rect = evento.currentTarget.getBoundingClientRect();
      actualizarJoystick(
        evento.clientX - (rect.left + rect.width / 2),
        evento.clientY - (rect.top + rect.height / 2)
      );
    }

    function soltarJoystick() {
      if (!joystickActivo) return;
      joystickActivo = false;
      actualizarJoystick(0, 0, true);
    }

    function esTeclaDeControl(tecla) {
      tecla = tecla.toLowerCase();
      return ['arrowup', 'arrowdown', 'arrowleft', 'arrowright',
              'w', 'a', 's', 'd'].includes(tecla);
    }

    function manejarTeclaPresionada(evento) {
      if (modoActual !== 'joystick' || !esTeclaDeControl(evento.key)) return;
      evento.preventDefault();
      teclasPresionadas.add(evento.key.toLowerCase());
    }

    function manejarTeclaSoltada(evento) {
      if (!esTeclaDeControl(evento.key)) return;
      teclasPresionadas.delete(evento.key.toLowerCase());
      if (modoActual === 'joystick' && teclasPresionadas.size === 0) {
        velocidadTeclado = 0;
        actualizarJoystick(0, 0, true);
      }
    }

    function actualizarControlTeclado() {
      if (modoActual !== 'joystick' || teclasPresionadas.size === 0 || joystickActivo) {
        return;
      }

      velocidadTeclado = Math.min(VELOCIDAD_MAXIMA, velocidadTeclado + 3);
      const izquierda = teclasPresionadas.has('arrowleft') || teclasPresionadas.has('a');
      const derecha = teclasPresionadas.has('arrowright') || teclasPresionadas.has('d');
      const adelante = teclasPresionadas.has('arrowup') || teclasPresionadas.has('w');
      const atras = teclasPresionadas.has('arrowdown') || teclasPresionadas.has('s');
      let x = Number(derecha) - Number(izquierda);
      let y = Number(atras) - Number(adelante);
      const magnitud = Math.hypot(x, y);

      if (magnitud > 0) {
        const radioMaximo = obtenerRadioMaximo();
        x = x / magnitud * radioMaximo * velocidadTeclado / VELOCIDAD_MAXIMA;
        y = y / magnitud * radioMaximo * velocidadTeclado / VELOCIDAD_MAXIMA;
        actualizarJoystick(x, y, true);
      } else {
        velocidadTeclado = 0;
        actualizarJoystick(0, 0, true);
      }
    }

    function detenerControlAlternativo() {
      teclasPresionadas.clear();
      velocidadTeclado = 0;
      joystickActivo = false;
      const stick = document.getElementById('joystickStick');
      if (stick) stick.style.transform = 'translate(-50%, -50%)';
    }

    document.addEventListener('keydown', manejarTeclaPresionada);
    document.addEventListener('keyup', manejarTeclaSoltada);
    window.addEventListener('blur', () => {
      detenerControlAlternativo();
      if (modoActual === 'joystick') actualizarJoystick(0, 0, true);
    });
    setInterval(actualizarControlTeclado, 80);

    function calibrarCero() {
      calibrado = false;
      enviarDatos(0, 0);

      const btn = document.getElementById('btnCalibrar');
      btn.innerText = '¡Punto Cero Reiniciado! ✓';
      btn.style.background = '#00e676';
      setTimeout(() => {
        btn.innerText = 'Calibrar (Reiniciar a 0°)';
        btn.style.background = '#ff9100';
      }, 900);
    }

    function activarSensores() {
      if (typeof DeviceMotionEvent !== 'undefined' && typeof DeviceMotionEvent.requestPermission === 'function') {
        DeviceMotionEvent.requestPermission()
          .then(res => { if (res === 'granted') iniciarEscucha(); })
          .catch(console.error);
      } else {
        iniciarEscucha();
      }
    }

    function iniciarEscucha() {
      sensorActivo = true;
      document.getElementById('btnActivar').style.display = 'none';
      document.getElementById('btnCalibrar').style.display = 'block';
      calibrarCero();

      if (listenerRegistrado) return;
      listenerRegistrado = true;

      window.addEventListener('devicemotion', (e) => {
        // Ignora el sensor si el usuario eligió el joystick.
        if (!sensorActivo || modoActual !== 'gyro') return;

        let acc = e.accelerationIncludingGravity;
        if (!acc || acc.x === null || acc.y === null || acc.z === null) return;

        if (!calibrado) {
          ceroX = acc.x;
          ceroY = acc.y;
          ceroZ = acc.z;
          calibrado = true;
        }

        let deltaLateral = acc.x - ceroX;
        let deltaFrontal = (Math.abs(ceroZ) > Math.abs(ceroY))
                           ? (acc.y - ceroY)
                           : -(acc.z - ceroZ);

        let beta = Math.round(deltaFrontal * 6);
        let gamma = Math.round(-deltaLateral * 6);

        let ahora = Date.now();
        if (ahora - ultimoEnvio > 80) {
          enviarDatos(beta, gamma);
          ultimoEnvio = ahora;
        }
      });
    }

    conectarWS();
  </script>
</body>
</html>
)rawliteral";
