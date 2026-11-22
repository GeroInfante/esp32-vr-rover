#include "driver_car_actions.h"
#include "driver_car.h"

#include <Arduino.h>
#include <string.h>

void DriverCarActions::setThrottle(float value) {
  accelerate(value);
}

void DriverCarActions::setSteering(float value) {
  turn_wheels(value);
}

void DriverCarActions::brake() {
  ::brake();
}

void DriverCarActions::setReverse(bool reverse) {
  if (reverse == reverse_) {
    return;
  }
  // Frenar antes de invertir el sentido del puente H para evitar el pico de corriente
  ::brake();
  shift_gear();
  reverse_ = reverse;
}

bool processGearCommand(const JsonVariantConst &data, CarActions &actions) {
  const char *gear = data["gear"] | "";
  if (strcmp(gear, "R") == 0) {
    actions.setReverse(true);
  } else if (strcmp(gear, "D") == 0) {
    actions.setReverse(false);
  } else {
    return false;
  }
  Serial.printf("[Gear] -> Marcha: %s\n", gear);
  return true;
}
