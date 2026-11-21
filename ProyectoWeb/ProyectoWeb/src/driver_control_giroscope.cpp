#include "driver_control_giroscope.h"

#include <Arduino.h>
#include <math.h>

const char *GyroscopeDriver::id() const {
	return "gyroscope";
}

bool GyroscopeDriver::process(const JsonVariantConst &data) {
	if (!data.is<JsonObjectConst>() || !data["beta"].is<float>() ||
			!data["gamma"].is<float>()) {
		return false;
	}

	const float beta = data["beta"].as<float>();
	const float gamma = data["gamma"].as<float>();
	if (!isfinite(beta) || !isfinite(gamma)) {
		return false;
	}

	Serial.printf("[GyroscopeDriver] -> Input beta: %.2f | gamma: %.2f\n", beta, gamma);
	Serial.printf("[GyroscopeDriver] -> Throttle (beta): %.2f\n", beta);
	Serial.printf("[GyroscopeDriver] -> Steering (gamma): %.2f\n", gamma);
	actions_.setThrottle(beta);
	actions_.setSteering(gamma);
	return true;
}
