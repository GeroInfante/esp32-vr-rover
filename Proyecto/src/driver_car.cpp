#include <Arduino.h>
#include "driver_car.h"


// DRIVER DELANTERO
// Pines para el motor derecho
const int PIN_IN1_FRONT = 18;
const int PIN_IN2_FRONT = 19;
// Pines para el motor izquierdo
const int PIN_IN3_FRONT = 21;
const int PIN_IN4_FRONT = 22; 
// ENA y ENB (PWM)
const int PIN_ENA_FRONT = 14; // PWM para el motor derecho
const int PIN_ENB_FRONT = 27; // PWM para el motor izquierdo


// DRIVER TRASERO
// Pines para el motor derecho
const int PIN_IN1_REAR = 18;
const int PIN_IN2_REAR = 19;
// Pines para el motor izquierdo
const int PIN_IN3_REAR = 21;
const int PIN_IN4_REAR = 22; 
// ENA y ENB (PWM)
const int PIN_ENA_REAR = 14; // PWM para el motor derecho
const int PIN_ENB_REAR = 27; // PWM para el motor izquierdo



// Variables para controlar la velocidad (0 a 255)
const int SPEED_MAX = 255;       // Velocidad máxima
const int SPEED_TURN = 100;      // Velocidad reducida para la rueda interna de la curva
const int SPEED_STOP = 0;

static void set_motors(bool in1, bool in2, int pwm_a, bool in3, bool in4, int pwm_b);


void car_init()
{
    //DRIVER FRONT
    pinMode(PIN_IN1_FRONT, OUTPUT);
    pinMode(PIN_IN2_FRONT, OUTPUT);
    pinMode(PIN_IN3_FRONT, OUTPUT);
    pinMode(PIN_IN4_FRONT, OUTPUT);
    pinMode(PIN_ENA_FRONT, OUTPUT);
    pinMode(PIN_ENB_FRONT, OUTPUT);

    //DRIVER REAR


    pinMode(PIN_IN1_REAR, OUTPUT);
    pinMode(PIN_IN2_REAR, OUTPUT);
    pinMode(PIN_IN3_REAR, OUTPUT);
    pinMode(PIN_IN4_REAR, OUTPUT);
    pinMode(PIN_ENA_REAR, OUTPUT);
    pinMode(PIN_ENB_REAR, OUTPUT);
}

// Función auxiliar para no repetir tanto código
/*void set_motors(bool in1, bool in2, int pwm_a, bool in3, bool in4, int pwm_b) 
{
    digitalWrite(PIN_IN1, in1);
    digitalWrite(PIN_IN2, in2);
    analogWrite(PIN_ENA, pwm_a); // Ajusta la velocidad derecha

    digitalWrite(PIN_IN3, in3);
    digitalWrite(PIN_IN4, in4);
    analogWrite(PIN_ENB, pwm_b); // Ajusta la velocidad izquierda

   /* Serial.printf("IN1 (GPIO %d): %d | IN2 (GPIO %d): %d | ENA (GPIO %d, PWM): %d\n",
                  PIN_IN1, in1, PIN_IN2, in2, PIN_ENA, pwm_a);
    Serial.printf("IN3 (GPIO %d): %d | IN4 (GPIO %d): %d | ENB (GPIO %d, PWM): %d\n",
                  PIN_IN3, in3, PIN_IN4, in4, PIN_ENB, pwm_b);
}*/

void set_values_driver_front()
{

}


void set_values_driver_rear()
{
    
}

void set_directions_value(float forward, float backward,float left, float right)
{
    
}