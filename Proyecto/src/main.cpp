#include <Arduino.h>
#include "driver_car.h"
#include "driver_adc.h"

void task_control(void * pvParameters);
void task_adc(void * pvParameters);
void task_monitor(void * pvParameters);
uint32_t cant_chanels;
uint32_t * last_value_adc;
bool flag_read;

void setup()
{
    Serial.begin(115200);
    flag_read = false;

    car_init();
    xTaskCreate(task_control,"CAR_CONTROL",1024,nullptr,3,nullptr);
    xTaskCreate(task_adc,"ADC_SENSOR",1024,nullptr,4,nullptr);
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

void task_control(void * pvParameters)
{ 
    while(1)
    {   
        for(int i = 0; i < cant_chanels; i++)
            car_set_value(last_value_adc[i]);

        car_set_action();
        vTaskDelay(pdMS_TO_TICKS(50));
    }
}

void task_adc(void * pvParameters)
{
    cant_chanels = adc_get_cant_chanels();
    last_value_adc = new uint32_t[cant_chanels];
    
    for(int i = 0; i < cant_chanels; i++)
        last_value_adc[i] = 0;

    while(1)
    {
        for(int  i = 0; i < cant_chanels;i++)
        {
            last_value_adc[i] = adc_get_value(i);
        }
            
        vTaskDelay(pdMS_TO_TICKS(15));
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