#include "web_page.h"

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
    /* Pad direccional */
    .dpad {
      display: grid; grid-template-columns: repeat(3, 1fr); gap: 10px;
      max-width: 260px; margin: 10px auto;
    }
    .dpad button {
      background: #333; color: #fff; border: none; border-radius: 12px;
      padding: 22px 0; font-size: 24px; cursor: pointer;
      touch-action: manipulation;
    }
    .dpad button:active {
      background: #00e5ff; color: #000;
    }
    .btn-stop { background: #d50000 !important; }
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
      <button id="tabBotones" class="modo-btn" onclick="cambiarModo('botones')">Botones</button>
    </div>

    <div class="dato">Adelante / Atrás: <span id="valBeta">0</span>°</div>
    <div class="dato">Izquierda / Derecha: <span id="valGamma">0</span>°</div>

    <!-- Contenedor Modo Giroscopio -->
    <div id="vistaGyro">
      <button id="btnActivar" class="btn-accion" onclick="activarSensores()">Activar Sensores</button>
      <button id="btnCalibrar" class="btn-accion" onclick="calibrarCero()">Calibrar (Reiniciar a 0°)</button>
    </div>

    <!-- Contenedor Modo Botones -->
    <div id="vistaBotones" class="oculto">
      <div class="dpad">
        <div></div>
        <button onpointerdown="enviarBoton(-35, 0)" onpointerup="enviarBoton(0, 0)" onpointerleave="enviarBoton(0, 0)">▲</button>
        <div></div>

        <button onpointerdown="enviarBoton(0, -35)" onpointerup="enviarBoton(0, 0)" onpointerleave="enviarBoton(0, 0)">◀</button>
        <button class="btn-stop" onpointerdown="enviarBoton(0, 0)">■</button>
        <button onpointerdown="enviarBoton(0, 35)" onpointerup="enviarBoton(0, 0)" onpointerleave="enviarBoton(0, 0)">▶</button>

        <div></div>
        <button onpointerdown="enviarBoton(35, 0)" onpointerup="enviarBoton(0, 0)" onpointerleave="enviarBoton(0, 0)">▼</button>
        <div></div>
      </div>
    </div>
  </div>

  <script>
    let ws;
    let modoActual = 'gyro'; // 'gyro' o 'botones'
    let sensorActivo = false;
    let listenerRegistrado = false;
    let ultimoEnvio = 0;

    let calibrado = false;
    let ceroX = 0, ceroY = 0, ceroZ = 0;

    function conectarWS() {
      ws = new WebSocket('ws://' + window.location.hostname + ':81/');
      ws.onopen = () => {
        document.getElementById('estado').innerText = 'Conectado a ESP32';
        document.getElementById('estado').style.color = '#00e676';
      };
      ws.onclose = () => {
        document.getElementById('estado').innerText = 'Desconectado. Reintentando...';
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

    // Alternar entre Giroscopio y Botones
    function cambiarModo(nuevoModo) {
      modoActual = nuevoModo;

      // Detiene el auto inmediatamente al cambiar de modo
      enviarDatos(0, 0);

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

    // Envío desde los botones táctiles
    function enviarBoton(beta, gamma) {
      if (modoActual !== 'botones') return;
      enviarDatos(beta, gamma);
    }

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
        // Ignora el sensor si el usuario eligió el modo botones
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
