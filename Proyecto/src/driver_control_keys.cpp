#include "driver_control_keys.h"

#include <Arduino.h>

const char *KeysDriver::id() const {
	return "wasd";
}

bool KeysDriver::process(const JsonVariantConst &data) {
	if (data["gear"].is<const char *>()) {
		return processGearCommand(data, actions_);
	}

	if (!data.is<JsonObjectConst>() || !data["forward"].is<bool>() ||
			!data["backward"].is<bool>() || !data["left"].is<bool>() ||
			!data["right"].is<bool>()) {
		return false;
	}

	const bool forward = data["forward"].as<bool>();
	const bool backward = data["backward"].as<bool>();
	const bool left = data["left"].as<bool>();
	const bool right = data["right"].as<bool>();

	if (backward && !forward) {
		Serial.println("[KeysDriver] -> Frenar (brake)");
		actions_.brake();
	} else {
		const float throttle = forward ? 1.0f : 0.0f;
		Serial.printf("[KeysDriver] -> Throttle: %.2f\n", throttle);
		actions_.setThrottle(throttle);
	}

	const float steering = left == right ? 0.0f : (left ? -1.0f : 1.0f);
	Serial.printf("[KeysDriver] -> Steering: %.2f\n", steering);
	actions_.setSteering(steering);
	return true;
}
