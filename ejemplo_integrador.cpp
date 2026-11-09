#include <Arduino.h>

//señal de reloj base: 80 MHz
//ESP32 tiene 4 timers de 64 bits
hw_timer_t * timer = NULL; // puntero al timer

/* ADC
(1)resolución de 12 bits (0-4095)
(2) voltaje máximo: 3.3 V
(3) conectar algo que entregue mayor voltaje quemará los pines del ESP32
(4) tiene dos modulos independientes de ADC, cada uno con 8 canales (0-7 y 0-7)
    ADC1 (pines del GPIO 32-39) y ADC2 (pines del GPIO 0,2,4,12-15,25-27)

(5)si se prende Wi-Fi o Bluetooth, no se puede usar ADC2

(6) a diferencia de arduino se puede tener como referencia voltaje menor a 5v y definir la ATENUACION
    // ADC_11db  -> Rango 0V a ~3.3V (Predeterminado)
    // ADC_6db   -> Rango 0V a ~2.2V
    // ADC_2_5db -> Rango 0V a ~1.5V
    // ADC_0db   -> Rango 0V a ~1.1V
*/

//para ir seguros -> ADC1, GPIO 32-39
const int pin_sensor = 34; // pin del sensor de luz (ADC1_CH6) ya con el dedo detecta señal analógica 

/* PWM
    (1) gestionado por hardware dedicado (LED Control) controla motores, brillos o señales
    (2) cualquier pin DIGITAL de salida puede ser de PWM
    (3) frecuencia y resolución variable 
    (4) se le da el Duty Cycle al hardware LEDC y lo mantiene en segundo plano sin consumir recursos de CPU
*/

const int pin_back_light = 18;
int current_percent = 0;


volatile bool led_state = false;

void read_adc(void * pvParameter);
void changed_pwm(void *pvParameter);
void conf_timer();
void conf_adc();
void conf_pwm();

void IRAM_ATTR onTimer() // ISR del timer
{
    led_state = !led_state;
    digitalWrite(2,led_state);
}

void change_brightness(int step)
{
    int next_percent = current_percent + step;
    
    if (next_percent > 100)
            next_percent = 0;
        else if (next_percent < 0)
            next_percent = 100;
    

    // Aplicamos el cambio si el valor es distinto
    if (next_percent != current_percent)
    {
        current_percent = next_percent;
        
        // Regla de 3 simple: 100% es 1023, entonces current_percent es 'X'
        uint32_t duty_cycle = (current_percent * 1023) / 100;
        
        ledcWrite(pin_back_light, duty_cycle);
    }
}

void setup()
{
    Serial.begin(115200); 
    pinMode(2,OUTPUT); // pin 2 de salida (LED)
    
    conf_timer();
    conf_adc();
    conf_pwm();

    //tareas
    xTaskCreate(read_adc,"adc_lecture",1024,nullptr,3,nullptr);
    xTaskCreate(changed_pwm,"pwm",1024,nullptr,2,nullptr);
}

void conf_timer()
{

    timer = timerBegin(1000000); // iniciar timer con frecuencia de 1 MHz (1 tick = 1 us)
    timerAttachInterrupt(timer,&onTimer); // adjuntar ISR al timer
    timerAlarm(timer,1000000,true,0);  // configurar alarma para que se dispare cada 1 segundo y se reinicie automáticamente
    timerStart(timer); // inicio del timer
}

void conf_adc()
{
    analogReadResolution(12); // opc: 9-12
    analogSetAttenuation(ADC_11db); // resolucion estandar
}

void conf_pwm()
{
    //pin pwm , frecuencia , resolución 10 = (0 - 1023)
    ledcAttach(pin_back_light,5000,10);
}

void read_adc(void * pvParameter)
{
    int value = 0;
    while(1)
    {
        value = analogRead(pin_sensor); // lee y bloquea (apaga) al ADC
        Serial.println(value);
        vTaskDelay(pdMS_TO_TICKS(1000));
    }    
}

void changed_pwm(void * pvParameter)
{
    while(1)
    {
        change_brightness(10);

        vTaskDelay(pdMS_TO_TICKS(100));
    }
}


// internamente freeRTOS interpreta esta función como una task
void loop()
{
    vTaskDelete(NULL); //deletea esta task ni bien comienza el programa
}
