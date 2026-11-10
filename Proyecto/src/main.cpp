#include <Arduino.h>
#include "driver_joystick.h"
#include "driver_car.h"

void task_joystick(void * pvParameters);
void task_monitor(void * pvParameters);
uint32_t cant_chanels;
uint32_t * last_value_adc;
bool flag_read;

//CALLBACKS

void fordward_callback()
{
    forward();
}

void backward_callback()
{
    backward();
}

void stop_callback()
{
    stop();
}

void turn_left_callback()
{
    turn_left();
}

void turn_right_callback()
{
    turn_right();
}

void inertial_callback()
{
    inertial();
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
    xTaskCreate(task_joystick,"CAR_CONTROL",1024,nullptr,3,nullptr);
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
            {KEY_RIGHT, fordward_callback, inertial_callback},
            {KEY_UP, turn_left_callback, inertial_callback},
            {KEY_DOWN, turn_right_callback, inertial_callback},
            {KEY_LEFT, backward_callback, inertial_callback},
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