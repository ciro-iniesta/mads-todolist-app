-- Migración parcial: estado de las tareas.
-- Pendiente de incorporar los demás cambios de la versión 1.3.0.

ALTER TABLE public.tareas
    ADD COLUMN completada boolean NOT NULL DEFAULT false;