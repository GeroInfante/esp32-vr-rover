#include "driver_control_unity.h"

#include <Arduino.h>
#include <math.h>

const char *UnityDriver::id() const {
  return "unity";
}

bool UnityDriver::process(const JsonVariantConst &data) {
  if (data["gear"].is<const char *>()) {
    return processGearCommand(data, actions_);
  }

  if (!data.is<JsonObjectConst>() ||
      !(data["steering"].is<float>() || data["steering"].is<int>()) ||
      !(data["throttle"].is<float>() || data["throttle"].is<int>())) {
    return false;
  }

  const float steeringInput = data["steering"].as<float>();
  const float throttleInput = data["throttle"].as<float>();
  if (!isfinite(steeringInput) || !isfinite(throttleInput)) {
    return false;
  }

  const float steering = constrain(steeringInput, -1.0f, 1.0f);
  const float throttle = constrain(throttleInput, -1.0f, 1.0f);

  if (throttle < 0.0f) {
    actions_.brake();
  } else {
    actions_.setThrottle(throttle);
  }
  actions_.setSteering(steering);

  Serial.printf("[UnityDriver] -> Steering: %.2f | Throttle: %.2f\n",
                steering, throttle);
  return true;
}