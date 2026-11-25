#include <Arduino.h>
#include "driver_car.h"


// DRIVER DE MOTOR ÚNICO (puente H)
// Motor derecho: ambos motores delanteros/traseros conectados en paralelo
const int PIN_IN1_RIGHT = 25;
const int PIN_IN2_RIGHT = 26;
const int PIN_PWM_RIGHT = 27;

// Motor izquierdo: ambos motores delanteros/traseros conectados en paralelo
const int PIN_IN1_LEFT = 32;
const int PIN_IN2_LEFT = 33;
const int PIN_PWM_LEFT = 23;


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
    if (pwm_accelerate == 0)
    {
        // Detener sin borrar el estado de direccion
        set_values_driver_right(0, LOW, LOW);
        set_values_driver_left(0, LOW, LOW);
        return;
    }

    // Giro diferencial: la rueda interior baja hasta turn_wheels_factor * pwm_accelerate
    const float turn = abs(signed_pwm_turn_wheels) / 255.0f;
    const int inner = (int)(pwm_accelerate * (1.0f - turn * (1.0f - turn_wheels_factor)));

    int pwm_right = pwm_accelerate;
    int pwm_left = pwm_accelerate;
    if (signed_pwm_turn_wheels > 0)
    {
        pwm_right = inner; // Giro a la derecha: lado derecho reducido
    }
    else if (signed_pwm_turn_wheels < 0)
    {
        pwm_left = inner; // Giro a la izquierda: lado izquierdo reducido
    }

    const bool in1 = (current_direction == FORWARD) ? HIGH : LOW;
    const bool in2 = !in1;
    set_values_driver_right(pwm_right, in1, in2);
    set_values_driver_left(pwm_left, in1, in2);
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