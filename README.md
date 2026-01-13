# INGSync Baliza

APK para control de baliza (torre de luz) via GPIO del U300.

## Funcion

1. Obtiene IP del dispositivo
2. Consulta /api/maestros/terminal/ip/{ip}
3. Recibe config: id_equipo, nombre
4. Hace polling a /api/baliza/poll/{id_equipo}
5. Recibe instrucciones: GREEN, RED, YELLOW, OFF
6. Controla GPIO del U300 para encender/apagar luces

## Flujo

API IIS --instruccion--> U300 --GPIO--> Baliza fisica

## Colores

- GREEN/VERDE/OK: Luz verde
- RED/ROJO/ERROR: Luz roja
- YELLOW/AMARILLO/WARNING: Luz amarilla
- OFF: Apagado

## Autor

Pedro Pena Villar - Depto. Informatica
