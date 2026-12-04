
#pragma once

#include <ArduinoJson.h>
#include <stddef.h>
#include <stdint.h>

class ControlDriver {
public:
	virtual ~ControlDriver() = default;
	virtual const char *id() const = 0;
	virtual bool process(const JsonVariantConst &data) = 0;
};

class ControlRouter {
public:
	static constexpr size_t maxDrivers = 8;
	static constexpr size_t maxFrameSize = 512;

	bool registerDriver(ControlDriver &driver);
	bool handleFrame(const uint8_t *frame, size_t length);
	void resetSelection();

private:
	ControlDriver *findDriver(const char *id) const;

	ControlDriver *drivers_[maxDrivers] = {};
	size_t driverCount_ = 0;
	ControlDriver *selectedDriver_ = nullptr;
};