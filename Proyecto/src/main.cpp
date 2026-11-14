#include <Arduino.h>

#include "web_interface.h"

void setup() {
  Serial.begin(115200);
  delay(500);
  iniciarInterfazWeb();
}

void loop() {
  actualizarInterfazWeb();
}
