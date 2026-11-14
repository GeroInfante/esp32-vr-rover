#include <Arduino.h>

#include "control.h"

namespace {
constexpr int ZONA_MUERTA = 10;
constexpr int ANGULO_MAXIMO = 45;
constexpr int INTENSIDAD_MAXIMA = 100;

int calcularIntensidad(int valor) {
  return constrain(
      map(abs(valor), ZONA_MUERTA, ANGULO_MAXIMO, 0, INTENSIDAD_MAXIMA),
      0,
      INTENSIDAD_MAXIMA);
}

void moverAdelante(int velocidad) {
  Serial.printf("[MOTOR DUMMY] -> ADELANTE  | Velocidad: %d%%\n", velocidad);
}

void moverAtras(int velocidad) {
  Serial.printf("[MOTOR DUMMY] -> ATRAS     | Velocidad: %d%%\n", velocidad);
}

void girarIzquierda(int intensidad) {
  Serial.printf("[MOTOR DUMMY] -> IZQUIERDA | Giro: %d%%\n", intensidad);
}

void girarDerecha(int intensidad) {
  Serial.printf("[MOTOR DUMMY] -> DERECHA   | Giro: %d%%\n", intensidad);
}

void detenerAuto() {
  Serial.println("[MOTOR DUMMY] -> DETENIDO");
}
}

void procesarMovimiento(int beta, int gamma) {
  if (abs(beta) < ZONA_MUERTA && abs(gamma) < ZONA_MUERTA) {
    detenerAuto();
    return;
  }

  if (beta < -ZONA_MUERTA) {
    moverAdelante(calcularIntensidad(beta));
  } else if (beta > ZONA_MUERTA) {
    moverAtras(calcularIntensidad(beta));
  }

  if (gamma < -ZONA_MUERTA) {
    girarIzquierda(calcularIntensidad(gamma));
  } else if (gamma > ZONA_MUERTA) {
    girarDerecha(calcularIntensidad(gamma));
  }
}
