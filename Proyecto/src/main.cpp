#include <Arduino.h>
#include "driver_car.h"

#include "web_interface.h"

void setup() {
  Serial.begin(115200);
  delay(500);
  car_init();

  //iniciarInterfazWeb();
}

void loop() {
  //actualizarInterfazWeb();
  turn_wheels(1);
  update_motors();
}
