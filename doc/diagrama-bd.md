# Diagrama de la base de datos (versión 1.4.0)

Esquema de PostgreSQL de la versión 1.4.0, obtenido de una base restaurada con el backup
de la 1.3.0 (`sql/backup17112026.sql`) y migrada con `sql/schema-1.3.0-1.4.0.sql`.
GitHub dibuja el diagrama automáticamente a partir del bloque `mermaid`.

```mermaid
erDiagram
    USUARIOS ||--o{ TAREAS : "crea (usuario_id)"
    USUARIOS |o--o{ TAREAS : "tiene asignada (asignado_id)"
    USUARIOS |o--o{ TAREAS : "completa (completada_por)"
    EQUIPOS  |o--o{ TAREAS : "agrupa (equipo_id)"
    USUARIOS ||--o{ EQUIPO_USUARIO : "es miembro"
    EQUIPOS  ||--o{ EQUIPO_USUARIO : "tiene miembros"
    USUARIOS |o--o{ EQUIPOS : "es propietario (fk_propietario)"
    TAREAS   ||--o{ NOTAS : "tiene"
    USUARIOS ||--o{ NOTAS : "escribe"
    EQUIPOS  ||--o{ INVITACIONES_EQUIPO : "recibe solicitudes"
    USUARIOS ||--o{ INVITACIONES_EQUIPO : "envía (fk_emisor)"
    USUARIOS ||--o{ INVITACIONES_EQUIPO : "recibe (fk_destinatario)"

    USUARIOS {
        bigint id PK
        varchar email
        varchar nombre
        varchar password
        date fecha_nacimiento
        boolean administrador
        integer administrador_unico UK
        boolean bloqueado
        boolean verificado "029"
        varchar codigo_verificacion "029"
        timestamp codigo_verificacion_expira "029"
    }

    TAREAS {
        bigint id PK
        varchar titulo
        bigint usuario_id FK
        bigint equipo_id FK "020, NULL = personal"
        bigint asignado_id FK "021, NULL = sin asignar"
        varchar estado "025: PENDIENTE, EN_CURSO, HECHA"
        date fecha_limite "019"
        varchar prioridad "019: ALTA, MEDIA, BAJA"
        date fecha_mi_dia "022"
        integer posicion "028"
        integer tiempo_estimado "023: 1-1440 min"
        timestamp fecha_borrado "026"
        date fecha_completada "033"
        bigint completada_por FK "033"
    }

    EQUIPOS {
        bigint id PK
        varchar nombre
        varchar descripcion
        boolean privado "031"
        varchar codigo_invitacion "031"
        integer capacidad_maxima "032"
        bigint fk_propietario FK "032"
    }

    EQUIPO_USUARIO {
        bigint fk_equipo PK, FK
        bigint fk_usuario PK, FK
    }

    NOTAS {
        bigint id PK
        varchar texto
        bigint tarea_id FK
        bigint usuario_id FK
    }

    INVITACIONES_EQUIPO {
        bigint id PK
        timestamp fecha_creacion "030"
        bigint fk_equipo FK
        bigint fk_emisor FK
        bigint fk_destinatario FK
    }
```

## Relaciones

| Relación                         | Tipo     | Columna                                     | Observaciones                                                                                   |
| -------------------------------- | -------- | ------------------------------------------- | ----------------------------------------------------------------------------------------------- |
| Usuario crea tareas              | 1 a N    | `tareas.usuario_id`                         | En una tarea de equipo es quien la creó.                                                        |
| Usuario tiene asignada tarea     | 0..1 a N | `tareas.asignado_id`                        | Miembro responsable de una tarea de equipo (021, `NULL` = sin asignar).                         |
| Usuario completa tareas          | 0..1 a N | `tareas.completada_por`                     | Solo tiene valor mientras la tarea está `HECHA` (033, estadísticas).                            |
| Equipo agrupa tareas             | 0..1 a N | `tareas.equipo_id`                          | `NULL` = tarea personal (020).                                                                  |
| Usuarios y equipos               | N a M    | `equipo_usuario`                            | Tabla intermedia de la pertenencia a equipos.                                                   |
| Usuario es propietario de equipo | 0..1 a N | `equipos.fk_propietario`                    | 032.                                                                                            |
| Tarea tiene notas                | 1 a N    | `notas.tarea_id`                            | `ON DELETE CASCADE`: al borrar la tarea se borran sus notas.                                    |
| Usuario escribe notas            | 1 a N    | `notas.usuario_id`                          | Autor de la nota.                                                                               |
| Invitaciones a equipos           | N a 1    | `fk_equipo`, `fk_emisor`, `fk_destinatario` | 030. `UNIQUE (fk_equipo, fk_destinatario)`: una sola invitación pendiente por persona y equipo. |

Las columnas marcadas con un número de historia (019, 020…) son las que añade la versión 1.4.0.
