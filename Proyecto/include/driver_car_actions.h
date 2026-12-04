#pragma once

#include <ArduinoJson.h>

class CarActions {
public:
  virtual ~CarActions() = default;
  virtual void setThrottle(float value) = 0;
  virtual void setSteering(float value) = 0;
  virtual void brake() = 0;
  virtual void setReverse(bool reverse) = 0;
};

class DriverCarActions final : public CarActions {
public:
  void setThrottle(float value) override;
  void setSteering(float value) override;
  void brake() override;
  void setReverse(bool reverse) override;

private:
  bool reverse_ = false; // driver_car arranca en FORWARD
};

// Cambio de marcha comun a todos los controles: data = {"gear":"D"} o {"gear":"R"}.
// Devuelve false si el valor de la marcha no es valido.
bool processGearCommand(const JsonVariantConst &data, CarActions &actions);
