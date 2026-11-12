#include <Arduino.h>
#include "driver_joystick.h"
#include "driver_adc.h"

const uint32_t BUTTONS_COUNT = 4;
uint32_t old_bottoms_values[4] = {0, 0, 0, 0}; // Valores de los botones (RIGHT, UP, DOWN, LEFT)
uint32_t *actual_buttons_values;
button_cfg_t *button_values;


void joystick_init(joystick_cfg_t * cfg)
{
    adc_init();
    button_values = cfg->button;

}

void joystick_update()
{
    actual_buttons_values = adc_get_values();
    /*Serial.println("ADC Values: ");
    for (int i = 0; i < BUTTONS_COUNT; i++)
    {
        Serial.print(actual_buttons_values[i]);
        Serial.print(" ");
    }
    Serial.println();*/
    for (int i = KEY_RIGHT; i <= KEY_LEFT; i++)
    {
        // Detectar cambio de estado
        uint32_t currentValue = actual_buttons_values[i];
        if (currentValue != old_bottoms_values[i])
        {
            if (currentValue == 1023)
            {
                button_values[i].on_press(); // Llamar al callback de presionar
            }
            else if (currentValue == LOW)
            {
                button_values[i].on_release(); // Llamar al callback de soltar
            }

            old_bottoms_values[i] = currentValue; // Actualizar el valor almacenado
        }
    }
}