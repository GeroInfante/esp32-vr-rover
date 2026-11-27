#include <Arduino.h>
#include "web_control_interface.h"

namespace {
constexpr int controlLinkTxPin = 13; // GPIO13: microSD D3; microSD no se utiliza.
constexpr int memoryWarningLedPin = 4; // LED blanco de la ESP32-CAM.
constexpr uint32_t controlLinkBaud = 115200;
constexpr uint32_t memoryCheckIntervalMs = 1000;

bool isMemoryUsageHigh(uint32_t total, uint32_t free) {
  return total > 0 && free <= total &&
         static_cast<uint64_t>(total - free) * 100 >=
             static_cast<uint64_t>(total) * 90;
}
} // namespace

void setup() {
  Serial.begin(115200);
  pinMode(memoryWarningLedPin, OUTPUT);
  digitalWrite(memoryWarningLedPin, LOW);
  // TX-only UART1 hacia el ESP32 DevKit; UART0 queda disponible para depuracion.
  Serial1.begin(controlLinkBaud, SERIAL_8N1, -1, controlLinkTxPin);
  iniciarInterfazWeb();
  iniciarStreamCamara();
}

void loop() {
  actualizarInterfazWeb();

  static uint32_t lastMemoryCheckMs = 0;
  const uint32_t now = millis();
  if (now - lastMemoryCheckMs >= memoryCheckIntervalMs) {
    lastMemoryCheckMs = now;

    const uint32_t heapTotal = ESP.getHeapSize();
    const uint32_t heapFree = ESP.getFreeHeap();
    const uint32_t psramTotal = ESP.getPsramSize();
    const uint32_t psramFree = ESP.getFreePsram();
    const bool heapHigh = isMemoryUsageHigh(heapTotal, heapFree);
    const bool psramHigh = isMemoryUsageHigh(psramTotal, psramFree);
    const uint32_t heapUsed = heapFree <= heapTotal ? heapTotal - heapFree : 0;
    const uint32_t psramUsed = psramFree <= psramTotal ? psramTotal - psramFree : 0;

    digitalWrite(memoryWarningLedPin, heapHigh || psramHigh ? HIGH : LOW);
    Serial.printf("[RAM] Heap: %u/%u bytes usados; PSRAM: %u/%u bytes usados; GPIO4=%s\n",
          static_cast<unsigned int>(heapUsed),
                  static_cast<unsigned int>(heapTotal),
          static_cast<unsigned int>(psramUsed),
                  static_cast<unsigned int>(psramTotal),
          heapHigh || psramHigh ? "ALTO" : "normal");
  }
}
