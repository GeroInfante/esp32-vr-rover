#include "driver_control_joystick.h"

#include <Arduino.h>
#include <math.h>

const char *JoystickDriver::id() const {
  return "joystick";
}

bool JoystickDriver::process(const JsonVariantConst &data) {
  if (data["gear"].is<const char *>()) {
    return processGearCommand(data, actions_);
  }

  if (!data.is<JsonObjectConst>() ||
      !(data["x"].is<float>() || data["x"].is<int>()) ||
      !(data["y"].is<float>() || data["y"].is<int>())) {
    return false;
  }

  const float x = data["x"].as<float>();
  const float y = data["y"].as<float>();
  if (!isfinite(x) || !isfinite(y)) {
    return false;
  }

  const float steering = constrain(x, -1.0f, 1.0f);
  const float throttle = constrain(-y, -1.0f, 1.0f);

  Serial.printf("[JoystickDriver] -> Input x: %.2f | y: %.2f\n", x, y);
  if (throttle < 0.0f) {
    Serial.printf("[JoystickDriver] -> Frenar (brake) | Throttle: %.2f\n", throttle);
    actions_.brake();
  } else {
    Serial.printf("[JoystickDriver] -> Throttle: %.2f\n", throttle);
    actions_.setThrottle(throttle);
  }

  Serial.printf("[JoystickDriver] -> Steering: %.2f\n", steering);
  actions_.setSteering(steering);
  return true;
}