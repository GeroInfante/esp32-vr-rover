#include <Arduino.h>
#include "driver_car.h"

// Pines para el motor derecho
const int PIN_IN1 = 18;
const int PIN_IN2 = 19;
// Pines para el motor izquierdo
const int PIN_IN3 = 21;
const int PIN_IN4 = 22; 

// ENA y ENB (Cambiados del pin 0 a pines seguros para PWM)
const int PIN_ENA = 14; // PWM para el motor derecho
const int PIN_ENB = 27; // PWM para el motor izquierdo

// Variables para controlar la velocidad (0 a 255)
const int SPEED_MAX = 255;       // Velocidad máxima
const int SPEED_TURN = 10;      // Velocidad reducida para la rueda interna de la curva
const int SPEED_STOP = 0;

void car_init()
{
    pinMode(PIN_IN1, OUTPUT);
    pinMode(PIN_IN2, OUTPUT);
    pinMode(PIN_IN3, OUTPUT);
    pinMode(PIN_IN4, OUTPUT);
    pinMode(PIN_ENA, OUTPUT);
    pinMode(PIN_ENB, OUTPUT);
    
    stop(); // Asegurarnos de que arranque detenido
}

// Función auxiliar para no repetir tanto código
void set_motors(bool in1, bool in2, int pwm_a, bool in3, bool in4, int pwm_b) 
{
    digitalWrite(PIN_IN1, in1);
    digitalWrite(PIN_IN2, in2);
    analogWrite(PIN_ENA, pwm_a); // Ajusta la velocidad derecha

    digitalWrite(PIN_IN3, in3);
    digitalWrite(PIN_IN4, in4);
    analogWrite(PIN_ENB, pwm_b); // Ajusta la velocidad izquierda
}

void forward()
{
    // Ambos adelante a máxima velocidad
    set_motors(HIGH, LOW, SPEED_MAX, HIGH, LOW, SPEED_MAX);
}

void backward()
{
    // Ambos atrás a máxima velocidad
    set_motors(LOW, HIGH, SPEED_MAX, LOW, HIGH, SPEED_MAX);
}

void stop()
{
    // Freno lógico (HIGH/HIGH) y PWM a 0
    set_motors(HIGH, HIGH, SPEED_STOP, HIGH, HIGH, SPEED_STOP);
}

void turn_left()
{
    // Para girar a la izq: ambos van para adelante, pero el motor izquierdo va más despacio.
    // El motor derecho empuja con fuerza, cerrando la curva hacia la izquierda.
    set_motors(HIGH, LOW, SPEED_MAX, HIGH, LOW, SPEED_TURN);
}

void turn_right()
{
    // Para girar a la der: ambos van para adelante, pero el motor derecho va más despacio.
    set_motors(HIGH, LOW, SPEED_TURN, HIGH, LOW, SPEED_MAX);
}
void inertial()
{
    // Ambos motores en se dejan con el rotor libre (LOW/LOW)
    set_motors(LOW, LOW, SPEED_STOP, LOW, LOW, SPEED_STOP);
}