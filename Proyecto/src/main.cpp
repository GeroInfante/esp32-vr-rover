#include <Arduino.h>
#include "web_control_interface.h"

namespace {
constexpr int controlLinkTxPin = 13; // GPIO13: microSD D3; microSD no se utiliza.
constexpr uint32_t controlLinkBaud = 115200;
} // namespace

void setup() {
  Serial.begin(115200);
  delay(100);
  Serial.println("[BOOT] ESP32-CAM iniciando");
  Serial.printf("[BOOT] Chip: %s | PSRAM: %s\n",
                ESP.getChipModel(), psramFound() ? "detectada" : "no detectada");

  // TX-only UART1 hacia el ESP32 DevKit; UART0 queda disponible para depuracion.
  Serial1.begin(controlLinkBaud, SERIAL_8N1, -1, controlLinkTxPin);
  Serial.printf("[UART] TX GPIO%d a %lu baudios\n",
                controlLinkTxPin, static_cast<unsigned long>(controlLinkBaud));

  Serial.println("[BOOT] Iniciando interfaz web...");
  iniciarInterfazWeb();
  Serial.println("[BOOT] Iniciando camara...");
  iniciarStreamCamara();
  Serial.println("[BOOT] Setup de ESP32-CAM finalizado");
}

void loop() {
  actualizarInterfazWeb();
  actualizarStreamCamara();
}
