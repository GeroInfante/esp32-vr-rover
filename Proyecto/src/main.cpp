#include <Arduino.h>
#include "control.h"
#include "driver_car_actions.h"
#include "driver_control_giroscope.h"
#include "driver_control_keys.h"
#include "web_control_interface.h"

namespace {
DriverCarActions carActions;
GyroscopeDriver gyroscopeDriver(carActions);
KeysDriver keysDriver(carActions);
ControlRouter controlRouter;
} // namespace

void setup() {
  Serial.begin(115200);
  controlRouter.registerDriver(gyroscopeDriver);
  controlRouter.registerDriver(keysDriver);
  iniciarInterfazWeb(controlRouter);
}

void loop() {
  actualizarInterfazWeb();
}
