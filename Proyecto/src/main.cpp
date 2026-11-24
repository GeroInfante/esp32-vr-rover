#include <Arduino.h>
#include "control.h"
#include "driver_car_actions.h"
#include "driver_control_giroscope.h"
#include "driver_control_joystick.h"
#include "driver_control_keys.h"
#include "driver_control_unity.h"
#include "web_control_interface.h"
#include "driver_car.h"

// GPIO16 (PWM del motor izquierdo) es tambien el CS de la PSRAM de la ESP32-CAM.
// Cuando car_init() toma ese pin, la PSRAM deja de responder y cualquier malloc
// que caiga ahi lee basura y reinicia la placa. Al fallar este test, el core de
// Arduino no agrega la PSRAM al heap y toda la memoria sale de la RAM interna.
extern "C" bool testSPIRAM(void) {
  return false;
}

namespace {
DriverCarActions carActions;
GyroscopeDriver gyroscopeDriver(carActions);
JoystickDriver joystickDriver(carActions);
KeysDriver wasdDriver(carActions);
UnityDriver unityDriver(carActions);
ControlRouter controlRouter;
} // namespace

void setup() {
  Serial.begin(115200);
  controlRouter.registerDriver(gyroscopeDriver);
  controlRouter.registerDriver(joystickDriver);
  controlRouter.registerDriver(wasdDriver);
  controlRouter.registerDriver(unityDriver);
  iniciarInterfazWeb(controlRouter);
  iniciarStreamCamara();
  car_init();
}

void loop() {
  actualizarInterfazWeb();
  update_motors();
}
