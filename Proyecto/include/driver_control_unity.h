#pragma once

#include "control.h"
#include "driver_car_actions.h"

class UnityDriver final : public ControlDriver {
public:
  explicit UnityDriver(CarActions &actions) : actions_(actions) {}

  const char *id() const override;
  bool process(const JsonVariantConst &data) override;

private:
  CarActions &actions_;
};