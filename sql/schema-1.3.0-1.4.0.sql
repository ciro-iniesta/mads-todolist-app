-- Migración de ToDoList 1.3.0 a 1.4.0
-- 019 · Fecha límite y prioridad en las tareas.
-- Las tareas existentes quedan sin fecha límite y con prioridad MEDIA.

ALTER TABLE public.tareas
    ADD COLUMN fecha_limite date;

ALTER TABLE public.tareas
    ADD COLUMN prioridad character varying(10) NOT NULL DEFAULT 'MEDIA';