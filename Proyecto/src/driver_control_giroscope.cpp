#include "driver_control_giroscope.h"

#include <Arduino.h>
#include <math.h>

const char *GyroscopeDriver::id() const {
	return "gyroscope";
}

bool GyroscopeDriver::process(const JsonVariantConst &data) {
	if (data["gear"].is<const char *>()) {
		return processGearCommand(data, actions_);
	}

	if (!data.is<JsonObjectConst>() || !data["beta"].is<float>() ||
			!data["gamma"].is<float>()) {
		return false;
	}

	const float beta = data["beta"].as<float>();
	const float gamma = data["gamma"].as<float>();
	if (!isfinite(beta) || !isfinite(gamma)) {
		return false;
	}

	// Mismo mapeo que la web: GYRO_RANGE = 45 grados, GYRO_FORWARD_SIGN = -1
	constexpr float range = 45.0f;
	constexpr float deadzone = 0.1f;
	const float throttle = constrain(-beta / range, -1.0f, 1.0f);
	float steering = constrain(gamma / range, -1.0f, 1.0f);
	if (fabsf(steering) < deadzone) {
		steering = 0.0f;
	}

	Serial.printf("[GyroscopeDriver] -> Input beta: %.2f | gamma: %.2f\n", beta, gamma);
	if (throttle < deadzone) {
		Serial.printf("[GyroscopeDriver] -> Frenar (brake) | Throttle: %.2f\n", throttle);
		actions_.brake();
	} else {
		Serial.printf("[GyroscopeDriver] -> Throttle: %.2f\n", throttle);
		actions_.setThrottle(throttle);
	}

	Serial.printf("[GyroscopeDriver] -> Steering: %.2f\n", steering);
	actions_.setSteering(steering);
	return true;
}
