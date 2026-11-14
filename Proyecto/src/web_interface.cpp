#include <Arduino.h>
#include <WiFi.h>
#include <WebServer.h>
#include <WebSocketsServer.h>

#include "control.h"
#include "web_interface.h"
#include "web_page.h"

namespace {
constexpr char WIFI_SSID[] = "Auto_ESP32";
constexpr char WIFI_PASSWORD[] = "12345678";
constexpr int HTTP_PORT = 80;
constexpr int WEBSOCKET_PORT = 81;

WebServer server(HTTP_PORT);
WebSocketsServer webSocket(WEBSOCKET_PORT);

void eventoWebSocket(uint8_t, WStype_t type, uint8_t* payload, size_t length) {
  if (type != WStype_TEXT || payload == nullptr || length == 0) {
    return;
  }

  String mensaje;
  mensaje.reserve(length);
  mensaje.concat(reinterpret_cast<const char*>(payload), length);

  const int coma = mensaje.indexOf(',');
  if (coma > 0) {
    const int beta = mensaje.substring(0, coma).toInt();
    const int gamma = mensaje.substring(coma + 1).toInt();
    procesarMovimiento(beta, gamma);
  }
}
}

void iniciarInterfazWeb() {
  WiFi.softAP(WIFI_SSID, WIFI_PASSWORD);
  Serial.print("IP del servidor: ");
  Serial.println(WiFi.softAPIP());

  server.on("/", []() {
    server.send_P(200, "text/html", paginaHTML);
  });
  server.begin();

  webSocket.begin();
  webSocket.onEvent(eventoWebSocket);
}

void actualizarInterfazWeb() {
  server.handleClient();
  webSocket.loop();
}
