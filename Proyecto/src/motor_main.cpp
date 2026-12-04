#include <Arduino.h>

#include "control.h"
#include "driver_car.h"
#include "driver_car_actions.h"
#include "driver_control_giroscope.h"
#include "driver_control_joystick.h"
#include "driver_control_keys.h"
#include "driver_control_unity.h"

#include <string.h>

namespace {
constexpr uint32_t controlLinkBaud = 115200;
constexpr int controlLinkRxPin = 16;
constexpr uint32_t heartbeatTimeoutMs = 750;
constexpr uint32_t partialFrameTimeoutMs = 250;
constexpr char heartbeatFrame[] = "!";
constexpr char stopFrame[] = "!STOP";

DriverCarActions carActions;
GyroscopeDriver gyroscopeDriver(carActions);
JoystickDriver joystickDriver(carActions);
KeysDriver wasdDriver(carActions);
UnityDriver unityDriver(carActions);
ControlRouter controlRouter;

uint8_t frameBuffer[ControlRouter::maxFrameSize + 1] = {};
size_t frameLength = 0;
uint32_t frameStartedMs = 0;
bool discardingFrame = false;
bool controlLinkActive = false;
uint32_t lastHeartbeatMs = 0;

void resetPartialFrame() {
  frameLength = 0;
  frameStartedMs = 0;
  discardingFrame = false;
}

void handleCompleteFrame() {
  if (frameLength > 0 && frameBuffer[frameLength - 1] == '\r') {
    --frameLength;
  }

  if (frameLength == sizeof(heartbeatFrame) - 1 &&
      memcmp(frameBuffer, heartbeatFrame, sizeof(heartbeatFrame) - 1) == 0) {
    if (!controlLinkActive) {
      Serial.println("[UART] Primer heartbeat recibido: enlace activo");
    }
    controlLinkActive = true;
    lastHeartbeatMs = millis();
  } else if (frameLength == sizeof(stopFrame) - 1 &&
             memcmp(frameBuffer, stopFrame, sizeof(stopFrame) - 1) == 0) {
    carActions.brake();
    controlRouter.resetSelection();
    controlLinkActive = false;
    Serial.println("[UART] CAM desconectada: freno aplicado");
  } else if (frameLength > 0 && controlLinkActive) {
    Serial.printf("[UART] Trama completa recibida (%u bytes): %.*s\n",
                  static_cast<unsigned int>(frameLength),
                  static_cast<int>(frameLength), frameBuffer);
    if (!controlRouter.handleFrame(frameBuffer, frameLength)) {
      Serial.println("[UART] JSON rechazado por ControlRouter");
    }
  }

  resetPartialFrame();
}

void receiveControlFrames() {
  while (Serial2.available() > 0) {
    const int incoming = Serial2.read();
    if (incoming < 0) continue;
    const char value = static_cast<char>(incoming);

    if (value == '\n') {
      if (!discardingFrame) {
        handleCompleteFrame();
      } else {
        resetPartialFrame();
      }
      continue;
    }

    if (discardingFrame) continue;
    if (frameLength == 0) frameStartedMs = millis();

    if (frameLength >= ControlRouter::maxFrameSize) {
      Serial.println("[UART] Trama excede 512 bytes; descartando hasta fin de linea");
      frameLength = 0;
      discardingFrame = true;
      continue;
    }

    frameBuffer[frameLength++] = static_cast<uint8_t>(value);
  }

  if (frameLength > 0 && millis() - frameStartedMs > partialFrameTimeoutMs) {
    Serial.println("[UART] Trama incompleta expirada");
    resetPartialFrame();
  }
}

void enforceHeartbeatTimeout() {
  if (controlLinkActive && millis() - lastHeartbeatMs > heartbeatTimeoutMs) {
    carActions.brake();
    controlRouter.resetSelection();
    controlLinkActive = false;
    Serial.println("[UART] Heartbeat perdido: freno aplicado");
  }
}
} // namespace

void setup() {
  Serial.begin(115200);
  delay(100);
  Serial.println("[BOOT] ESP32 de motores iniciando");
  Serial2.begin(controlLinkBaud, SERIAL_8N1, controlLinkRxPin, -1);

  Serial.println("[BOOT] Registrando drivers de control...");
  controlRouter.registerDriver(gyroscopeDriver);
  controlRouter.registerDriver(joystickDriver);
  controlRouter.registerDriver(wasdDriver);
  controlRouter.registerDriver(unityDriver);
  car_init();

  Serial.printf("[BOOT] ESP32 de motores listo | UART2 RX GPIO%d a %lu baudios\n",
                controlLinkRxPin, static_cast<unsigned long>(controlLinkBaud));
}

void loop() {
  receiveControlFrames();
  enforceHeartbeatTimeout();
  update_motors();
}
