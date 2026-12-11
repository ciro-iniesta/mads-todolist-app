## 025 · Vista Kanban: migración de `completada` a `estado`

El campo `estado` (`PENDIENTE`, `EN_CURSO`, `HECHA`) sustituye al booleano `completada`.
En Java, `isCompletada()` y `setCompletada()` se mantienen calculados a partir del estado,
así que completar y reabrir desde la lista y "Mi día" siguen funcionando sin cambios.

El bloque 025 de `sql/schema-1.3.0-1.4.0.sql` añade `estado` con `DEFAULT 'PENDIENTE'`,
pasa a `HECHA` las tareas con `completada = true` y después elimina `completada`.

Validación en PostgreSQL 13 (09/12/2026): se restauró `sql/backup17112026.sql` (1.3.0),
con 6 tareas de las que 2 estaban completadas (ids 4 y 6). Tras aplicar la migración con
`ON_ERROR_STOP=1` y `--single-transaction`, las tareas 4 y 6 quedaron en `HECHA` y las
otras 4 en `PENDIENTE`. La aplicación arrancó con el perfil `postgres-prod`
(`ddl-auto=validate`) sobre esa base sin errores de esquema.

## Posponer una tarea y mover su plazo (#54)

`TareaService.posponerTarea` guarda la fecha elegida en `fechaMiDia`. Admite
desde hoy en adelante para tareas propias pendientes o en curso. La sobrecarga
sin fecha usa el `Clock` del servicio para calcular mañana. Al cambiar el día,
la consulta de MiDía incluye las tareas programadas para esa fecha y suma sus
minutos estimados.

`TareaService.moverFechaLimite` permite al propietario cambiar únicamente el
vencimiento, incluso a una fecha pasada. La programación, el estado y la
estimación se conservan. Ambas operaciones usan columnas existentes y los
datos anteriores son compatibles sin migración.
