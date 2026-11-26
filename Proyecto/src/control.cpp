#include "control.h"

#include <Arduino.h>
#include <string.h>

bool ControlRouter::registerDriver(ControlDriver &driver) {
  if (driverCount_ >= maxDrivers || findDriver(driver.id()) != nullptr) {
    return false;
  }

  drivers_[driverCount_++] = &driver;
  return true;
}

bool ControlRouter::handleFrame(const uint8_t *frame, size_t length) {
  if (frame == nullptr || length == 0 || length > maxFrameSize) {
    return false;
  }

  JsonDocument document;
  DeserializationError error = deserializeJson(document, frame, length);
  if (error != DeserializationError::Ok || !document.is<JsonObject>()) {
    Serial.printf("[ControlRouter] JSON invalido: %s\n", error.c_str());
    return false;
  }

  Serial.printf("[ControlRouter] JSON valido, type=%s\n",
                document["type"] | "<ausente>");

  const char *type = document["type"] | "";
  if (strcmp(type, "select") == 0) {
    const char *driverId = document["driver"] | "";
    ControlDriver *driver = findDriver(driverId);
    if (driver == nullptr) {
      Serial.printf("[ControlRouter] Driver desconocido: %s\n", driverId);
      return false;
    }

    selectedDriver_ = driver;
    Serial.printf("[ControlRouter] Driver activo seleccionado: %s\n", driverId);
    return true;
  }

  if (strcmp(type, "control") != 0) {
    Serial.printf("[ControlRouter] type no reconocido: %s\n", type);
    return false;
  }
  if (selectedDriver_ == nullptr) {
    Serial.println("[ControlRouter] Control recibido sin driver seleccionado");
    return false;
  }
  if (!document["data"].is<JsonVariantConst>()) {
    Serial.println("[ControlRouter] Control sin campo data");
    return false;
  }

  Serial.printf("[ControlRouter] Enviando control a: %s\n", selectedDriver_->id());
  return selectedDriver_->process(document["data"].as<JsonVariantConst>());
}

void ControlRouter::resetSelection() {
  selectedDriver_ = nullptr;
}

ControlDriver *ControlRouter::findDriver(const char *id) const {
  if (id == nullptr || id[0] == '\0') {
    return nullptr;
  }

  for (size_t index = 0; index < driverCount_; ++index) {
    if (strcmp(drivers_[index]->id(), id) == 0) {
      return drivers_[index];
    }
  }

  return nullptr;
}
