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


uint32_t *adc_get_values()
{
    uint32_t *values = new uint32_t[ADC_CHANNEL_COUNT];
    for (int i = 0; i < ADC_CHANNEL_COUNT; i++)
    {
        values[i] = analogRead(chanels[i]);
    }
    return values;
}