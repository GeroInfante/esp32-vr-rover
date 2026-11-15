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
const int SPEED_TURN = 100;      // Velocidad reducida para la rueda interna de la curva
const int SPEED_STOP = 0;

static bool forward_pressed = false;
static bool backward_pressed = false;
static bool turn_left_pressed = false;
static bool turn_right_pressed = false;

static void set_motors(bool in1, bool in2, int pwm_a, bool in3, bool in4, int pwm_b);

static void apply_control_state()
{
    Serial.printf("llegaaaaa");
    const bool moving_forward = forward_pressed && !backward_pressed;
    const bool moving_backward = backward_pressed && !forward_pressed;

    if (!moving_forward && !moving_backward)
    {
        set_motors(LOW, LOW, SPEED_STOP, LOW, LOW, SPEED_STOP);
        return;
    }

    const bool steering_left = turn_left_pressed && !turn_right_pressed;
    const bool steering_right = turn_right_pressed && !turn_left_pressed;
    int right_pwm = SPEED_MAX;
    int left_pwm = SPEED_MAX;

    if (steering_left)
    {
        if (moving_forward)
        {
            right_pwm = SPEED_MAX;
            left_pwm = SPEED_TURN;
        }
        else
        {
            right_pwm = SPEED_TURN;
            left_pwm = SPEED_MAX;
        }
    }
    else if (steering_right)
    {
        if (moving_forward)
        {
            right_pwm = SPEED_TURN;
            left_pwm = SPEED_MAX;
        }
        else
        {
            right_pwm = SPEED_MAX;
            left_pwm = SPEED_TURN;
        }
    }

    bool in1;
    bool in2;
    if (moving_forward)
    {
        in1 = HIGH;
        in2 = LOW;
    }
    else
    {
        in1 = LOW;
        in2 = HIGH;
    }
    set_motors(in1, in2, right_pwm, in1, in2, left_pwm);
}

void car_init()
{
    pinMode(PIN_IN1, OUTPUT);
    pinMode(PIN_IN2, OUTPUT);
    pinMode(PIN_IN3, OUTPUT);
    pinMode(PIN_IN4, OUTPUT);
    pinMode(PIN_ENA, OUTPUT);
    pinMode(PIN_ENB, OUTPUT);

    forward_pressed = false;
    backward_pressed = false;
    turn_left_pressed = false;
    turn_right_pressed = false;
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

   /* Serial.printf("IN1 (GPIO %d): %d | IN2 (GPIO %d): %d | ENA (GPIO %d, PWM): %d\n",
                  PIN_IN1, in1, PIN_IN2, in2, PIN_ENA, pwm_a);
    Serial.printf("IN3 (GPIO %d): %d | IN4 (GPIO %d): %d | ENB (GPIO %d, PWM): %d\n",
                  PIN_IN3, in3, PIN_IN4, in4, PIN_ENB, pwm_b);*/
}

void forward()
{
    forward_pressed = true;
    backward_pressed = false;
    turn_left_pressed = false;
    turn_right_pressed = false;
    apply_control_state();
}

void backward()
{
    backward_pressed = true;
    forward_pressed = false;
    turn_left_pressed = false;
    turn_right_pressed = false;
    apply_control_state();
}

void stop()
{
    forward_pressed = false;
    backward_pressed = false;
    turn_left_pressed = false;
    turn_right_pressed = false;
    // Freno lógico (HIGH/HIGH) y PWM a 0
    set_motors(HIGH, HIGH, SPEED_STOP, HIGH, HIGH, SPEED_STOP);
}

void inertial()
{
    forward_pressed = false;
    backward_pressed = false;
    turn_left_pressed = false;
    turn_right_pressed = false;
    set_motors(LOW, LOW, SPEED_STOP, LOW, LOW, SPEED_STOP);
}

void car_set_forward(bool pressed)
{
    Serial.printf("car_set_forward: %d\n", pressed);
    forward_pressed = pressed;
    apply_control_state();
}

void car_set_backward(bool pressed)
{
    backward_pressed = pressed;
    apply_control_state();
}

void car_set_turn_left(bool pressed)
{
    turn_left_pressed = pressed;
    apply_control_state();
}

void car_set_turn_right(bool pressed)
{
    turn_right_pressed = pressed;
    apply_control_state();
}