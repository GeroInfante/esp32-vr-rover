#pragma once

class CarActions {
public:
  virtual ~CarActions() = default;
  virtual void setThrottle(float value) = 0;
  virtual void setSteering(float value) = 0;
  virtual void brake() = 0;
};

class DriverCarActions final : public CarActions {
public:
  void setThrottle(float value) override;
  void setSteering(float value) override;
  void brake() override;
};