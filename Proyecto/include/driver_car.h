#include <Arduino.h>

void car_init();
void forward();
void backward();
void stop();
void inertial();
void car_set_forward(bool pressed);
void car_set_backward(bool pressed);
void car_set_turn_left(bool pressed);
void car_set_turn_right(bool pressed);
