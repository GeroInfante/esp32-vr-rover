#include <Arduino.h>
#include "driver_car.h"


// DRIVER DE MOTOR ÚNICO (puente H)
// Motor derecho: ambos motores delanteros/traseros conectados en paralelo
const int PIN_IN1_RIGHT = 12;
const int PIN_IN2_RIGHT = 13;
const int PIN_PWM_RIGHT = 14;

// Motor izquierdo: ambos motores delanteros/traseros conectados en paralelo
const int PIN_IN1_LEFT = 15;
const int PIN_IN2_LEFT = 2;
const int PIN_PWM_LEFT = 16;


static int signed_pwm_turn_wheels = 0;
static int pwm_accelerate = 0;
static const float turn_wheels_factor = 0.3;

enum direction {
    FORWARD,
    BACKWARD
};

direction current_direction = FORWARD;

void set_values_driver_right(int pwm, bool pin1, bool pin2);
void set_values_driver_left(int pwm, bool pin1, bool pin2);

void car_init()
{
    pinMode(PIN_IN1_RIGHT, OUTPUT);
    pinMode(PIN_IN2_RIGHT, OUTPUT);
    pinMode(PIN_PWM_RIGHT, OUTPUT);

    pinMode(PIN_IN1_LEFT, OUTPUT);
    pinMode(PIN_IN2_LEFT, OUTPUT);
    pinMode(PIN_PWM_LEFT, OUTPUT);

    brake();
}

void accelerate(float speed)
{
    pwm_accelerate = constrain((int)(speed * 255), 0, 255);
}
void shift_gear()
{
    current_direction = (current_direction == FORWARD) ? BACKWARD : FORWARD;
}
void brake()
{
    pwm_accelerate = 0;
    signed_pwm_turn_wheels = 0;

    digitalWrite(PIN_IN1_RIGHT, LOW);
    digitalWrite(PIN_IN2_RIGHT, LOW);
    analogWrite(PIN_PWM_RIGHT, 0);

    digitalWrite(PIN_IN1_LEFT, LOW);
    digitalWrite(PIN_IN2_LEFT, LOW);
    analogWrite(PIN_PWM_LEFT, 0);
}
void turn_wheels(float angle)
{
    signed_pwm_turn_wheels = constrain((int)(angle * 255), -255, 255);
}

void update_motors()
{
    if(abs(signed_pwm_turn_wheels) > 0)
    {
        int turn_pwm = abs(signed_pwm_turn_wheels);

        if(signed_pwm_turn_wheels > 0)
        {
            // Giro a la derecha: lado derecho reducido, lado izquierdo completo
            set_values_driver_right((int)(turn_pwm * turn_wheels_factor), HIGH, LOW);
            set_values_driver_left(turn_pwm, HIGH, LOW);
        }
        else
        {
            // Giro a la izquierda: lado izquierdo reducido, lado derecho completo
            set_values_driver_right(turn_pwm, HIGH, LOW);
            set_values_driver_left((int)(turn_pwm * turn_wheels_factor), HIGH, LOW);
        }
    }
    else if(pwm_accelerate > 0)
    {
        if(current_direction == FORWARD)
        {
            set_values_driver_right(pwm_accelerate, HIGH, LOW);
            set_values_driver_left(pwm_accelerate, HIGH, LOW);
        }
        else
        {
            set_values_driver_right(pwm_accelerate, LOW, HIGH);
            set_values_driver_left(pwm_accelerate, LOW, HIGH);
        }
    }
    else
    {
        brake();
    }
}

void set_values_driver_right(int pwm, bool pin1, bool pin2)
{
    digitalWrite(PIN_IN1_RIGHT, pin1);
    digitalWrite(PIN_IN2_RIGHT, pin2);
    analogWrite(PIN_PWM_RIGHT, constrain(pwm, 0, 255));
}

void set_values_driver_left(int pwm, bool pin1, bool pin2)
{
    digitalWrite(PIN_IN1_LEFT, pin1);
    digitalWrite(PIN_IN2_LEFT, pin2);
    analogWrite(PIN_PWM_LEFT, constrain(pwm, 0, 255));
}