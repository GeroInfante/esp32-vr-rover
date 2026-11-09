#include "driver_car.h"

//pines para el motor derecho
const int PIN_IN1 = 18;
const int PIN_IN2 = 19;
//pines para el motor izquierdo
const int PIN_IN3 = 21;
const int PIN_IN4 = 22; 

int PIN_ENA = 0; //pnw para el primer motor
int PIN_ENB = 0; //pnw para el segundo motor

uint32_t array_values[] = {0,0,0,0}; 
int current_index_values; 

/*        tabla

in1     |  in2  |   efecto
--------------------------
low     | low   |   parado  
low     | high  |   gira en un sentido
high    | low   |   gira en el otro
high    | high  |   frenado
*/ 


void car_init()
{
     pinMode(PIN_IN1,OUTPUT);
     pinMode(PIN_IN2,OUTPUT);
     pinMode(PIN_IN3,OUTPUT);
     pinMode(PIN_IN4,OUTPUT);
     pinMode(PIN_ENA,OUTPUT);
     pinMode(PIN_ENB,OUTPUT);
     current_index_values = 0;
}

// esto está fuertemente acoplado al main pero ni ganas de pensar...
void car_set_value(uint32_t value)
{  
     array_values[current_index_values] = value;
     current_index_values++;
     if(current_index_values == 4)
          current_index_values = 0;
}

void car_set_action()
{
     //acá debería ir un buen debouncing
     if(array_values[0] != 0) // adelante
     {
          // motor 1 hacia delante
          digitalWrite(PIN_IN1,true);
          digitalWrite(PIN_IN2,false);
          
          //motor 2 hacia delante
          digitalWrite(PIN_IN3,true);
          digitalWrite(PIN_IN4,false);
     }
     else if(array_values[3] != 0) // atras
     {
          //motor 1 hacia atras
          digitalWrite(PIN_IN1,false);
          digitalWrite(PIN_IN2,true);

          //motor 2 hacia atras
          digitalWrite(PIN_IN3,false);
          digitalWrite(PIN_IN4,true);
     } 
     else if(array_values[1] != 0) // derecha
     {
          // no va else porque deberías poder doblar mientras vas hacia adelante  o detras
          // mejor opcion es jugar con el pwm y las potencias a cada motor
          // para testear asumimos que no se puede hacer 2 acciones a la vez
          // primeramente deberíamos discriminar entre adelante y atras y darle mas o menos potencia a los lados
          digitalWrite(PIN_IN1,true);
          digitalWrite(PIN_IN2,false);

          digitalWrite(PIN_IN3,false);
          digitalWrite(PIN_IN4,false);

     } else if(array_values[2] != 0) // izquierda
     {
          digitalWrite(PIN_IN1,false);
          digitalWrite(PIN_IN2,false);

          digitalWrite(PIN_IN3,true);
          digitalWrite(PIN_IN4,false);
     }
     else  // apagamos todo
     {
          digitalWrite(PIN_IN1,false);
          digitalWrite(PIN_IN2,false);

          digitalWrite(PIN_IN3,false);
          digitalWrite(PIN_IN4,false);
     }

}