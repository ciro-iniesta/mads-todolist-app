-- Migración de ToDoList 1.3.0 a 1.4.0
-- 019 · Fecha límite y prioridad en las tareas.
-- Las tareas existentes quedan sin fecha límite y con prioridad MEDIA.

ALTER TABLE public.tareas
    ADD COLUMN fecha_limite date;

ALTER TABLE public.tareas
    ADD COLUMN prioridad character varying(10) NOT NULL DEFAULT 'MEDIA';


-- 029 · Verificación de cuenta con código por correo.
-- Los usuarios que ya existían quedan verificados (DEFAULT true) y pueden seguir entrando.
ALTER TABLE public.usuarios
    ADD COLUMN verificado boolean NOT NULL DEFAULT true;

ALTER TABLE public.usuarios
    ADD COLUMN codigo_verificacion character varying(6);

ALTER TABLE public.usuarios
    ADD COLUMN codigo_verificacion_expira timestamp without time zone;

-- 022 · Mi día.
-- Las tareas existentes quedan sin selección.
ALTER TABLE public.tareas
    ADD COLUMN fecha_mi_dia date;



-- 025 · Estado de la tarea para el tablero Kanban. Sustituye a "completada".
-- Las tareas completadas pasan a HECHA y el resto a PENDIENTE.
ALTER TABLE public.tareas
    ADD COLUMN estado character varying(10) NOT NULL DEFAULT 'PENDIENTE';

UPDATE public.tareas
SET estado = 'HECHA'
WHERE completada = true;

ALTER TABLE public.tareas
DROP COLUMN completada;

-- 031 · Equipos privados y código de acceso.
-- Los equipos existentes quedan como públicos (DEFAULT false) y sin código de acceso hasta que se hagan privados.
ALTER TABLE public.equipos
    ADD COLUMN privado boolean NOT NULL DEFAULT false;

ALTER TABLE public.equipos
    ADD COLUMN codigo_invitacion character varying(5);
    
-- 032 · Capacidad máxima y propietario en los equipos.
-- Los equipos existentes quedan sin límite (NULL) y sin propietario asignado (NULL).
ALTER TABLE public.equipos
    ADD COLUMN capacidad_maxima integer;

ALTER TABLE public.equipos
    ADD COLUMN fk_propietario bigint;

ALTER TABLE public.equipos
    ADD CONSTRAINT fk_equipo_propietario FOREIGN KEY (fk_propietario) REFERENCES public.usuarios(id);

-- 023: tiempo estimado opcional en minutos.
ALTER TABLE public.tareas
    ADD COLUMN tiempo_estimado integer CHECK (tiempo_estimado BETWEEN 1 AND 1440);


-- 033 · Estadísticas: cuándo y quién completó cada tarea.
-- Las tareas que ya estaban hechas no tienen fecha conocida (quedan a NULL,
-- no salen en el gráfico de los últimos 7 días) y se atribuyen a su usuario.
ALTER TABLE public.tareas
    ADD COLUMN fecha_completada date;

ALTER TABLE public.tareas
    ADD COLUMN completada_por bigint;

ALTER TABLE public.tareas
    ADD CONSTRAINT fk_tarea_completada_por FOREIGN KEY (completada_por) REFERENCES public.usuarios(id);

UPDATE public.tareas
SET completada_por = usuario_id
WHERE estado = 'HECHA';
