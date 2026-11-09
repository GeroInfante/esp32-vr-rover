#include "driver_adc.h"

//pin de  entrada
const uint32_t ADC_CHANNEL_COUNT = 4;
uint8_t chanels[] = {32, 33, 34, 35};

void adc_init()
{
    for (int i = 0; i < ADC_CHANNEL_COUNT; i++)
    {
        pinMode(chanels[i], INPUT);
    }

    analogReadResolution(10);
    analogSetAttenuation(ADC_11db);
}

uint32_t adc_get_cant_chanels()
{
    return ADC_CHANNEL_COUNT;
}

uint32_t adc_get_value(uint8_t chanel)
{
    return analogRead(chanels[chanel]);
}