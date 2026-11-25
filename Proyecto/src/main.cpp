#include <Arduino.h>
#include "web_control_interface.h"

namespace {
constexpr int controlLinkTxPin = 13; // GPIO13: microSD D3; microSD no se utiliza.
constexpr uint32_t controlLinkBaud = 115200;
} // namespace

void setup() {
  Serial.begin(115200);
  // TX-only UART1 hacia el ESP32 DevKit; UART0 queda disponible para depuracion.
  Serial1.begin(controlLinkBaud, SERIAL_8N1, -1, controlLinkTxPin);
  iniciarInterfazWeb();
  iniciarStreamCamara();
}

void loop() {
  actualizarInterfazWeb();
}
