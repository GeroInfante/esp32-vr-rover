# Diapos

## Motivo :
* Video de inspiracion de simulador de tanque WW2 e idea de tener proyecto doble.
* Estudio de factibilidad.

##Topologia
* Agregar dibujo que a medida que vamos explicando vayan apareciendo los dispocitivos y explicamos el por que de cada uno.
* Como se alimenta y conexiones.
* Tecnologias que usamos en esto

##Division de tareas entre microcontroladores
### Esp32 cam:
* Da puerto para comunicarse y FIWI
* Canal UDP para enviar streaming
* Enviar json por serial a Dev kit 1

### Dev kit 1: 
* Se encarga de procesar msg por Serial (JSON)--> mostrar ejemplos.
* Determina que driver de control se usa
* Comunica lo que indica el control al dirver car.

## Interaccion con el auto

*Apk andoroid
*Meta Quest 2/ proyecto Unity Realidad Virtual

##Dificultades
* Streaming y comunicacion por wifi para enviar datos. --> Solucion: Canal udp y puerto abierto para enviar comandos.
* Posbile problema con funtes inestables, como adaptador a pared y tierra comun en protoboard. --> Solucion: Soldar una placa experimental que comparta un nodo tierra y uso de unica bateria de 12V de notebook.
* Dificultad del movimiento del vahiculo con la desconexion constante debido a las misma.
* Necesidad de una segunda ESP32 debido a la falta de pines en la esp32 cam. ---> LED que quemaba por el pwm a 100.
* Conocer la arquitectura ESP32.
* Quemar una esp32 cam y salir corriendo a las 5 de la tarde en busqueda de otra.

