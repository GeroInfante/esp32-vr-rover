#include <Arduino.h>
#include "driver_joystick.h"
#include "driver_car.h"

void task_joystick(void * pvParameters);
void task_monitor(void * pvParameters);
uint32_t cant_chanels;
uint32_t * last_value_adc;
bool flag_read;

//CALLBACKS

void forward_pressed_callback()
{
    car_set_forward(true);
}

void forward_released_callback()
{
    car_set_forward(false);
}

void backward_pressed_callback()
{
    car_set_backward(true);
}

void backward_released_callback()
{
    car_set_backward(false);
}

void turn_left_pressed_callback()
{
    car_set_turn_left(true);
}

void turn_left_released_callback()
{
    car_set_turn_left(false);
}

void turn_right_pressed_callback()
{
    car_set_turn_right(true);
}

void turn_right_released_callback()
{
    car_set_turn_right(false);
}

void none_callback()
{
    // No hacer nada
}

//ESP32 FUNCIONAMIENTO



void setup()
{
    Serial.begin(115200);
    flag_read = false;

    car_init();
    xTaskCreate(task_joystick,"CAR_CONTROL",2048,nullptr,3,nullptr);
    //xTaskCreate(task_monitor,"MONITOR",1024,nullptr,0,nullptr);
}

void loop()
{
    if(flag_read)
    {
        for (int i = 0; i < cant_chanels; i++)
        {
            Serial.print(last_value_adc[i]);
            Serial.print(" ");
        }
        
        Serial.println();
        flag_read = false;
    }
}

void task_joystick(void * pvParameters)
{ 
    joystick_cfg_t joystick_cfg = {
        .button = new button_cfg_t[5]{
            {KEY_RIGHT, turn_right_pressed_callback, turn_right_released_callback},
            {KEY_UP, forward_pressed_callback, forward_released_callback},
            {KEY_DOWN, backward_pressed_callback, backward_released_callback},
            {KEY_LEFT, turn_left_pressed_callback, turn_left_released_callback},
            {KEY_NONE, none_callback, none_callback}
        }
    };
    joystick_init(&joystick_cfg);
    while(1)
    {   
        joystick_update();
        vTaskDelay(pdMS_TO_TICKS(50));
    }
}


void task_monitor(void * pvParameters)
{
    while(1)
    {
        vTaskDelay(pdMS_TO_TICKS(1000));
        flag_read = true;
    }
}