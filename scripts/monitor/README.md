# Monitor de disponibilidad en horario de atención

Desde la raíz, en un host de monitoreo con Bash, GNU date y curl, configura
`HEALTH_URL` con el endpoint `/actuator/health` del entorno que se evalúa.
Crea el directorio del CSV con permiso de escritura y usa un solo proceso
por archivo:

```bash
HEALTH_CSV=./health.csv ./scripts/monitor/health-monitor.sh "$HEALTH_URL"
./scripts/monitor/summary.sh ./health.csv
```

[`health-monitor.sh`](health-monitor.sh) toma muestras de lunes a sábado,
08:00–12:00 y 14:00–18:00 (America/Bogota; el final de cada franja se excluye).
El segundo argumento permite cambiar el intervalo predeterminado de 300
segundos. Solo HTTP 200 cuenta como disponible; los errores de transporte
se registran como HTTP 000.

[`summary.sh`](summary.sh) calcula disponibilidad sobre las muestras
registradas, no sobre el tiempo continuo. La recuperación se mide entre el
primer fallo observado y la primera respuesta exitosa del mismo turno y
proceso; no identifica por sí sola la causa del fallo.
