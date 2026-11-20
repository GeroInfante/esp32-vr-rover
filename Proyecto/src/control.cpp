// #include <Arduino.h>
// #include "control.h"
// #include "driver_car.h"

// namespace {
// constexpr int ZONA_MUERTA = 10;
// constexpr int ANGULO_MAXIMO = 45;
// constexpr int INTENSIDAD_MAXIMA = 100;

// int calcularIntensidad(int valor) {
//   return constrain(
//       map(abs(valor), ZONA_MUERTA, ANGULO_MAXIMO, 0, INTENSIDAD_MAXIMA),
//       0,
//       INTENSIDAD_MAXIMA);
// }

// void moverAdelante(int velocidad) {
//   Serial.printf("[CONTROL] Adelante | Velocidad: %d%%\n", velocidad);
//   car_set_forward(true);
// }

// void moverAtras(int velocidad) {
//   Serial.printf("[CONTROL] Atras | Velocidad: %d%%\n", velocidad);
//   car_set_backward(true);
// }

// void girarIzquierda(int intensidad) {
//   Serial.printf("[CONTROL] Izquierda | Giro: %d%%\n", intensidad);
//   car_set_turn_left(true);
// }

// void girarDerecha(int intensidad) {
//   Serial.printf("[CONTROL] Derecha | Giro: %d%%\n", intensidad);
//   car_set_turn_right(true);
// }

// void detenerAuto() {
//   Serial.println("[CONTROL] Detenido");
//   car_set_forward(false);
//   car_set_backward(false);
//   car_set_turn_left(false);
//   car_set_turn_right(false);
// }
// }

// void procesarMovimiento(int beta, int gamma) {
//   if (abs(beta) < ZONA_MUERTA) {
//     detenerAuto();
//     return;
//   }

//   if (beta < -ZONA_MUERTA) {
//     moverAdelante(calcularIntensidad(beta));
//   } else if (beta > ZONA_MUERTA) {
//     moverAtras(calcularIntensidad(beta));
//   }

//   if (gamma < -ZONA_MUERTA) {
//     girarIzquierda(calcularIntensidad(gamma));
//   } else if (gamma > ZONA_MUERTA) {
//     girarDerecha(calcularIntensidad(gamma));
//   }
// }
