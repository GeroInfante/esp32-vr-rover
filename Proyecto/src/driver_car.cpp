#include <Arduino.h>
#include "driver_car.h"


// DRIVER DELANTERO
// Pines para el motor derecho
const int PIN_IN1_FRONT_RIGHT = 18;
const int PIN_IN2_FRONT_RIGHT = 19;
// Pines para el motor izquierdo
const int PIN_IN1_FRONT_LEFT = 21;
const int PIN_IN2_FRONT_LEFT = 22; 
// ENA y ENB (PWM)
const int PIN_PWM_FRONT_RIGHT = 14; // PWM para el motor derecho
const int PIN_PWM_FRONT_LEFT = 27; // PWM para el motor izquierdo


// DRIVER TRASERO
// Pines para el motor derecho
const int PIN_IN1_REAR_RIGHT = 25;
const int PIN_IN2_REAR_RIGHT = 26;
// Pines para el motor izquierdo
const int PIN_IN1_REAR_LEFT = 32;
const int PIN_IN2_REAR_LEFT = 33; 
// ENA y ENB (PWM)
const int PIN_PWM_REAR_RIGHT = 23; // PWM para el motor derecho
const int PIN_PWM_REAR_LEFT = 13; // PWM para el motor izquierdo


static int signed_pwm_turn_wheels = 0; // Variable para almacenar el valor PWM de las ruedas
static int pwm_accelerate = 0; // Variable para almacenar el valor PWM de la aceleración
static float turn_wheels_factor = 0.3; // Factor de ajuste para el giro de las ruedas

enum direction {
    FORWARD,
    BACKWARD
};

direction current_direction;

void set_values_driver_front(int pwm_right, int pwm_left, bool pin1_right, bool pin2_right, bool pin1_left, bool pin2_left);
void set_values_driver_rear(int pwm_right, int pwm_left, bool pin1_right, bool pin2_right, bool pin1_left, bool pin2_left);
void car_init()
{
    //DRIVER FRONT
    pinMode(PIN_IN1_FRONT_RIGHT, OUTPUT);
    pinMode(PIN_IN2_FRONT_RIGHT, OUTPUT);
    pinMode(PIN_IN1_FRONT_LEFT, OUTPUT);
    pinMode(PIN_IN2_FRONT_LEFT, OUTPUT);
    pinMode(PIN_PWM_FRONT_RIGHT, OUTPUT);
    pinMode(PIN_PWM_FRONT_LEFT, OUTPUT);

    //DRIVER REAR
    pinMode(PIN_IN1_REAR_RIGHT, OUTPUT);
    pinMode(PIN_IN2_REAR_RIGHT, OUTPUT);
    pinMode(PIN_IN1_REAR_LEFT, OUTPUT);
    pinMode(PIN_IN2_REAR_LEFT, OUTPUT);
    pinMode(PIN_PWM_REAR_RIGHT, OUTPUT);
    pinMode(PIN_PWM_REAR_LEFT, OUTPUT);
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

void accelerate(float speed)
{
    pwm_accelerate = speed*255;
}
void shift_gear()
{
    current_direction = (current_direction == FORWARD) ? BACKWARD : FORWARD;
}
void brake();
void turn_wheels(float angle)
{
    // Convertir el ángulo a un valor PWM
    signed_pwm_turn_wheels = angle*255; // Ajusta según el rango de ángulo que desees
}

void update_motors()
{
    if(abs(signed_pwm_turn_wheels) > 0)
    {
        // Girar las ruedas
        if(signed_pwm_turn_wheels > 0)
        {
            // Girar a la derecha
            set_values_driver_front(abs(signed_pwm_turn_wheels)*turn_wheels_factor, abs(signed_pwm_turn_wheels), HIGH, LOW, HIGH, LOW);
            set_values_driver_rear(abs(signed_pwm_turn_wheels)*turn_wheels_factor, abs(signed_pwm_turn_wheels), HIGH, LOW, HIGH, LOW);
        }
        else
        {
            // Girar a la izquierda
            set_values_driver_front(abs(signed_pwm_turn_wheels), abs(signed_pwm_turn_wheels)*turn_wheels_factor, HIGH, LOW, HIGH, LOW);
            set_values_driver_rear(abs(signed_pwm_turn_wheels), abs(signed_pwm_turn_wheels)*turn_wheels_factor, HIGH, LOW, HIGH, LOW);
        }
    }
    else
    {
        
        if(pwm_accelerate > 0)
        {
            if(current_direction == FORWARD)
            {
                // Mover hacia adelante
                set_values_driver_front(pwm_accelerate, pwm_accelerate, HIGH, LOW, HIGH, LOW);
                set_values_driver_rear(pwm_accelerate, pwm_accelerate, HIGH, LOW, HIGH, LOW);
            }
            else
            {
                // Mover hacia atrás
                set_values_driver_front(pwm_accelerate, pwm_accelerate, LOW, HIGH, LOW, HIGH);
                set_values_driver_rear(pwm_accelerate, pwm_accelerate, LOW, HIGH, LOW, HIGH);
            }
        }
    }
}

void set_values_driver_front(int pwm_right, int pwm_left, bool pin1_right, bool pin2_right, bool pin1_left, bool pin2_left)
{
    digitalWrite(PIN_IN1_FRONT_RIGHT, pin1_right);
    digitalWrite(PIN_IN2_FRONT_RIGHT, pin2_right);
    analogWrite(PIN_PWM_FRONT_RIGHT, pwm_right);

    digitalWrite(PIN_IN1_FRONT_LEFT, pin1_left);
    digitalWrite(PIN_IN2_FRONT_LEFT, pin2_left);
    analogWrite(PIN_PWM_FRONT_LEFT, pwm_left);
}

void set_values_driver_rear(int pwm_right, int pwm_left, bool pin1_right, bool pin2_right, bool pin1_left, bool pin2_left)
{
    digitalWrite(PIN_IN1_REAR_RIGHT, pin1_right);
    digitalWrite(PIN_IN2_REAR_RIGHT, pin2_right);
    analogWrite(PIN_PWM_REAR_RIGHT, pwm_right);

    digitalWrite(PIN_IN1_REAR_LEFT, pin1_left);
    digitalWrite(PIN_IN2_REAR_LEFT, pin2_left);
    analogWrite(PIN_PWM_REAR_LEFT, pwm_left);
}