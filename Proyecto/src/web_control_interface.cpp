#include "web_control_interface.h"
#include "web_page.h"

#include <Arduino.h>
#include <WiFi.h>
#include <WebServer.h>
#include <WebSocketsServer.h>

namespace {
constexpr char accessPointName[] = "Proyecto-Autito";
constexpr char accessPointPassword[] = "autito1234";
constexpr uint16_t webSocketPort = 81;
constexpr size_t maxControlFrameSize = 512;
constexpr uint32_t heartbeatIntervalMs = 200;

WebServer httpServer(80);
WebSocketsServer webSocketServer(webSocketPort);
bool connectedClients[256] = {};
uint32_t lastHeartbeatMs = 0;

bool hasConnectedClients() {
  for (const bool connected : connectedClients) {
    if (connected) return true;
  }
  return false;
}

void sendHeartbeat() {
  Serial1.write("!\n", 2);
  lastHeartbeatMs = millis();
  Serial.println("[UART] Heartbeat enviado: !");
}

void handleWebSocketEvent(uint8_t clientId, WStype_t eventType,
                          uint8_t *payload, size_t length) {
  switch (eventType) {
    case WStype_CONNECTED:
      connectedClients[clientId] = true;
      sendHeartbeat();
      Serial.printf("[WebSocket] Cliente #%u conectado\n", clientId);
      break;
    case WStype_DISCONNECTED:
      connectedClients[clientId] = false;
      Serial.printf("[WebSocket] Cliente #%u desconectado\n", clientId);
      if (!hasConnectedClients()) {
        Serial1.write("!STOP\n", 6);
        Serial.println("[UART] Enviado !STOP al ESP32 de motores");
      }
      break;
    case WStype_TEXT:
      Serial.printf("[WebSocket] Texto recibido #%u: %u bytes\n",
                    clientId, static_cast<unsigned int>(length));
      if (length == 0 || length > maxControlFrameSize) {
        Serial.printf("[UART] Trama rechazada por longitud: %u\n",
                      static_cast<unsigned int>(length));
        break;
      }

      // El formato JSON actual (JSON.stringify) no contiene saltos de linea
      // literales. Se rechazan para preservar el encuadre UART por linea.
      for (size_t index = 0; index < length; ++index) {
        if (payload[index] == '\n' || payload[index] == '\r') {
          Serial.println("[UART] Trama rechazada: contiene CR/LF literal");
          return;
        }
      }

      Serial1.write(payload, length);
      Serial1.write('\n');
      Serial.printf("[UART] Trama enviada (%u bytes): %.*s\n",
                    static_cast<unsigned int>(length),
                    static_cast<int>(length), payload);
      break;
    default:
      break;
  }
}
} // namespace

void iniciarInterfazWeb() {
  WiFi.mode(WIFI_AP);
  WiFi.softAP(accessPointName, accessPointPassword);
  // Video mas estable: sin ahorro de energia y canal de 20 MHz, que sufre
  // menos interferencia que el de 40 MHz en la banda de 2.4 GHz.
  WiFi.setSleep(false);
  WiFi.softAPbandwidth(WIFI_BW_HT20);
  Serial.printf("[WiFi] AP iniciado: %s (IP: %s)\n", accessPointName, WiFi.softAPIP().toString().c_str());
  httpServer.on("/", HTTP_GET, []() {
    httpServer.send_P(200, "text/html", paginaHTML);
  });
  httpServer.begin();

  webSocketServer.begin();
  webSocketServer.onEvent(handleWebSocketEvent);
  Serial.printf("[WebSocket] Servidor iniciado en puerto %u\n", webSocketPort);
  Serial.println("[HTTP] Servidor iniciado en puerto 80");
}

void actualizarInterfazWeb() {
  httpServer.handleClient();
  webSocketServer.loop();

  if (hasConnectedClients() && millis() - lastHeartbeatMs >= heartbeatIntervalMs) {
    sendHeartbeat();
  }
}
