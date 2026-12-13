# Práctica 5 · Sprint de la versión 1.4.0 (equipo 5)

- **Tablero Trello (backlog del producto):** https://trello.com/b/80dL5D5D/todolist-mads
- **Tablero GitHub Projects (backlog del sprint):** https://github.com/users/ciro-iniesta/projects/5/views/1
- **Imagen Docker Hub:** https://hub.docker.com/r/ciroiniesta05/mads-todolist-app (etiqueta `1.4.0`)
- **Diagrama de la base de datos:** [diagrama-bd.md](diagrama-bd.md)

## Índice

1. [Historias del sprint](#1-historias-del-sprint)
2. [Funcionalidades implementadas](#2-funcionalidades-implementadas)
3. [Base de datos](#3-base-de-datos)
4. [Puesta en producción](#4-puesta-en-producción)
   · [Guion de la revisión](#guion-de-la-revisión)
5. [Evolución del desarrollo](#5-evolución-del-desarrollo)
6. [Pair programming](#6-pair-programming)
7. [Retrospectiva](#7-retrospectiva)

---

## 1. Historias del sprint

Los puntos y las condiciones de satisfacción (COS) completas están en las tarjetas de Trello.

| Historia | Título                                          | Responsable | Puntos | PR       |
| -------- | ----------------------------------------------- | ----------- | ------ | -------- |
| 017      | Modificar la descripción del equipo (admin)     | Gálvez      | 1      | #72      |
| 019      | Fecha límite y prioridad                        | Ciro        | 2      | #28      |
| 020      | Tareas de equipo                                | Gálvez      | 3      | #49      |
| 021      | Asignar tareas de equipo y verlas en mis vistas | Gálvez      | 3      | #65      |
| 022      | Mi día                                          | Antoni      | 2      | #41, #46 |
| 023      | Tiempo estimado                                 | Antoni      | 1      | #51, #53 |
| 024      | ¿Qué hago ahora?                                | Ciro        | 3      | #61      |
| 025      | Vista Kanban y calendario                       | Ciro        | 3      | #45      |
| 026      | Papelera de tareas                              | Pablo       | 2      | #70      |
| 027      | Posponer tarea                                  | Antoni      | 1      | #64, #66 |
| 028      | Reordenación manual de Mi día                   | Antoni      | 2      | #67, #68 |
| 029      | Verificación de cuenta con código por correo    | Ciro        | 2      | #39      |
| 030      | Buzón de invitaciones a equipos                 | Pablo       | 2      | #57      |
| 031      | Equipos privados con código de acceso           | Pablo       | 1      | #52      |
| 032      | Capacidad máxima y propietario de equipo        | Pablo       | 1      | #43      |
| 033      | Estadísticas personales y de equipo             | Ciro        | 2      | #59      |

| Responsable | Historias                    | Puntos |
| ----------- | ---------------------------- | ------ |
| Ciro        | 019, 024, 025, 029, 033      | 12     |
| Antoni      | 022, 023, 027, 028           | 6      |
| Pablo       | 026, 030, 031, 032           | 6      |
| Gálvez      | 017, 020, 021                | 7      |
| **Total**   | 16 historias                 | **31** |

Además, Antoni se encargó del rediseño de la interfaz (#71), que no se estimó como historia de usuario.

Todas las historias se han desarrollado con TDD (un commit por ciclo rojo-verde-refactor),
en ramas `feature/*` desde `develop`, integradas con pull request revisado y con GitHub Actions
(tests con H2 y con PostgreSQL) en verde.

Estimamos los puntos con el power-up Scrum Poker de Trello:

![Scrum Poker en Trello](img/scrum-poker-trello.jpg)
---

## 2. Funcionalidades implementadas

### 019 · Fecha límite y prioridad

**Para el usuario.** Al crear o editar una tarea se puede indicar una fecha límite (opcional) y una
prioridad (Alta, Media o Baja). En la lista, las tareas pendientes con la fecha pasada aparecen en
rojo con la etiqueta «Vencida».

**Técnica.** Nuevos campos `fechaLimite` (`LocalDate`, opcional) y `prioridad` (enum `Prioridad`,
por defecto `MEDIA`) en `Tarea` y `TareaData`. Una tarea está vencida si no está completada y su
fecha límite es anterior a hoy. Migración: columnas `fecha_limite` y `prioridad` (las tareas
existentes quedan sin fecha y con prioridad `MEDIA`).

### 029 · Verificación de cuenta con código por correo

**Para el usuario.** Al registrarse llega al correo un código de 6 dígitos que hay que introducir
para activar la cuenta. El código caduca a los 15 minutos y se puede pedir otro. Mientras la
cuenta no está verificada, al iniciar sesión se vuelve a pedir el código. La pantalla tiene 6 cajas
para el código y una cuenta atrás.

**Técnica.**

- `VerificacionService` genera el código con `SecureRandom`, guarda su caducidad y comprueba el
  código (resultado `OK`, `INCORRECTO` o `CADUCADO`).
- El envío se hace a través de la interfaz `EnvioCorreo` (principios de inversión de dependencias
  y abierto/cerrado), con dos implementaciones que se eligen por configuración:
  - `EnvioCorreoSmtp` envía el correo real por SMTP.
  - `EnvioCorreoLog` escribe el código en el log si no hay servidor configurado.
- En Docker se usa **Mailpit** como servidor de correo de desarrollo, en `http://localhost:8025`.
- Las fechas usan un `Clock` inyectado, para poder fijarlas en los tests.
- Migración: `verificado` (los usuarios existentes quedan verificados), `codigo_verificacion` y
  `codigo_verificacion_expira`.

### 025 · Vista Kanban y calendario

**Para el usuario.** Las tareas se pueden ver de tres formas, con un selector **Lista · Kanban ·
Calendario**:

- **Kanban:** columnas Pendiente, En curso y Hecha. Las tarjetas se mueven arrastrándolas o con
  sus botones, y el cambio se guarda al momento.
- **Calendario mensual:** cada tarea aparece en el día de su fecha límite. Se puede navegar entre
  meses y volver a «Hoy». Las tareas completadas salen tachadas y las vencidas en rojo, y en móvil
  se muestra como una agenda.

**Técnica.**

- El booleano `completada` se sustituye por el enum `EstadoTarea` (`PENDIENTE`, `EN_CURSO`,
  `HECHA`). `isCompletada()` y `setCompletada()` se mantienen calculados a partir del estado, así
  que el código existente sigue funcionando.
- El tablero llama por `fetch` a `POST /tareas/{id}/estado`, que responde en JSON. La interfaz es
  optimista: la tarjeta se mueve al instante y vuelve a su sitio si el servidor falla.
- Seguridad en dos capas: el controlador devuelve 401 y el servicio comprueba el propietario.
- El calendario se calcula en la clase pura `CalendarioMes`, con tests unitarios, y las tareas
  del mes se piden con una consulta derivada de Spring Data.

**Migración.** El campo `estado` (`PENDIENTE`, `EN_CURSO`, `HECHA`) sustituye al booleano
`completada`. El bloque 025 de `sql/schema-1.3.0-1.4.0.sql` añade `estado` con
`DEFAULT 'PENDIENTE'`, pasa a `HECHA` las tareas con `completada = true` y después elimina
`completada`.

Validación en PostgreSQL 13 (09/12/2026): se restauró `sql/backup17112026.sql` (1.3.0), con 6
tareas de las que 2 estaban completadas (ids 4 y 6). Tras aplicar la migración con
`ON_ERROR_STOP=1` y `--single-transaction`, las tareas 4 y 6 quedaron en `HECHA` y las otras 4 en
`PENDIENTE`. La aplicación arrancó sin errores de esquema con el perfil `postgres-prod`
(`ddl-auto=validate`) sobre esa base.

### 033 · Estadísticas personales y de equipo

**Para el usuario.** Nueva página **Estadísticas** en el menú, con dos pestañas:

- **Personal:**
  - Tarjetas con las tareas pendientes, completadas y vencidas, el porcentaje completado y el
    tiempo estimado pendiente.
  - Gráfico de barras con las tareas completadas en cada uno de los últimos 7 días.
  - Gráfico circular con las pendientes por prioridad.
- **Equipos:** se elige uno de mis equipos y se ven sus tareas, su porcentaje completado y un
  gráfico con las tareas que ha completado cada miembro.

Si no hay datos, se muestra un mensaje en vez de los gráficos vacíos.

**Técnica.**

- Los cálculos los hace la base de datos con consultas `COUNT`, `SUM` y `GROUP BY` en
  `TareaRepository`. `EstadisticasService` solo completa los huecos (días o prioridades sin
  tareas) y construye los DTO.
- Para saber qué día y quién completó cada tarea, `Tarea` guarda `fechaCompletada` y
  `completadaPor`. Se rellenan juntos al completar y se borran al reabrir. En una tarea de equipo
  cuenta quien la completa, no quien la creó.
- Los gráficos se dibujan con **Chart.js**, servido en local. Los datos se escriben en el HTML
  (una tabla accesible o la leyenda) y el JavaScript los lee desde ahí, así que los números se ven
  aunque falle el script.
- Pedir un equipo ajeno por la URL devuelve un **403**.
- Migración: `fecha_completada` y `completada_por`. Las tareas ya hechas se atribuyen a su usuario
  y quedan sin fecha.

### 024 · ¿Qué hago ahora?

**Para el usuario.** El botón **✨ ¿Qué hago ahora?** de la lista y de Mi día propone una única
tarea pendiente y explica por qué, por ejemplo: «Te sugiero Entregar informe porque vence mañana,
tiene prioridad alta y te llevará unos 25 min».

- Con **Otra sugerencia** se pasa a la siguiente de la clasificación hasta que se acaban.
- Un desplegable enseña cómo se han calculado los puntos.
- Si no quedan tareas pendientes, se muestra «No tienes tareas pendientes 🎉».

**Técnica.** Heurística explicable, sin IA, en `SugerenciaService`. Cada tarea suma puntos:

| Regla                                                               | Puntos                          |
| ------------------------------------------------------------------- | ------------------------------- |
| Vencida / hoy / mañana / próximos 7 días / más adelante / sin fecha | 500 / 400 / 300 / 200 / 100 / 0 |
| Prioridad alta / media / baja                                       | 30 / 20 / 10                    |
| Está en Mi día hoy                                                  | +5                              |

- A igualdad de puntos gana la de menor tiempo estimado (las que no lo tienen van detrás) y
  después la más antigua.
- Los pesos garantizan que la fecha mande siempre sobre la prioridad, y la prioridad sobre Mi día.
- `clasificar(tareas, hoy)` es una función pura, así que cada regla tiene su **test unitario**
  sin Spring.
- La regla de los días está en un único sitio (`enum Urgencia`), del que salen tanto los puntos
  como el texto de la explicación. Así no pueden contradecirse; fue un refactor del ciclo 4.
- No necesita cambios en la base de datos.

### 020 · Tareas de equipo

**Para el usuario.** En la página de cada equipo hay una sección **Tareas del equipo**, con un
formulario para crear tareas y la lista de las tareas del equipo, con quién las creó y su estado.

- Solo los miembros del equipo pueden ver y crear tareas de equipo. Cualquier miembro puede
  completarlas, reabrirlas, editarlas y borrarlas (al borrarlas pasan a la papelera del equipo, 026).
- Las tareas de equipo no se mezclan con las personales: no salen en «Mis tareas» salvo que se
  asignen a un usuario (historia 021).
- Quien no es miembro recibe un error 403 al intentar abrirlas por la URL, y un equipo que no
  existe devuelve 404.

**Técnica.**

- `Tarea` tiene una relación `@ManyToOne` opcional con `Equipo` (`equipo_id`). Si es `null`, la
  tarea es personal. `Tarea.usuario` pasa a ser quien la creó. En `Equipo`, la relación inversa
  `tareas` se borra en cascada: al eliminar un equipo desaparecen sus tareas.
- `TareaData` incorpora `equipoId` y `equipoNombre` (los rellena ModelMapper).
- `TareaService.nuevaTareaEquipo` y `allTareasEquipo` comprueban que el usuario sea miembro. La
  lista personal (`allTareasUsuario`) excluye las tareas de equipo.
- En `EquipoController`, `exigirMiembro(equipoId, usuarioId)` devuelve 404 si el equipo no existe y
  403 si el usuario no es miembro, y lo usan los endpoints de las tareas de equipo.
- Tests: repositorio (persistencia de la relación y borrado en cascada), servicio y web con
  MockMvc (permisos y redirecciones). Los tests de servicio no son `@Transactional`, para
  comprobar lo que de verdad queda guardado.
- Migración: bloque 020 (`tareas.equipo_id` con clave foránea a `equipos`; las tareas existentes
  quedan como personales).

### 021 · Asignar tareas de equipo y verlas en mis vistas (#65)

**Para el usuario.** En la lista de tareas del equipo, cada tarea tiene un desplegable para asignarla
a uno de los miembros o dejarla sin asignar.

- La persona asignada ve la tarea en **Mis tareas**, en **Kanban**, en el **Calendario** y en
  **Mi día**, con una etiqueta con el nombre del equipo. Puede completarla, reabrirla, moverla de
  columna y añadirla a Mi día.
- Editar o borrar una tarea de equipo se sigue haciendo desde la página del equipo.
- Si quien la creó no es el asignado, la tarea no aparece en sus vistas personales.
- Si la tarea se reasigna, o si el asignado sale del equipo, deja de estar en su Mi día. Al salir
  del equipo queda además sin asignar.
- Al completar una tarea de equipo cuenta quien la completa, no quien la creó, y así lo reflejan
  las estadísticas (033).

**Técnica.**

- `Tarea.asignado`: `@ManyToOne` opcional (`asignado_id`). `TareaData` incorpora `asignadoId` y
  `asignadoNombre`.
- `TareaService.asignarTarea(equipoId, tareaId, solicitanteId, asignadoId)` exige que el solicitante
  y el asignado sean miembros del equipo y que la tarea pertenezca a ese equipo. Un `asignadoId`
  nulo quita la asignación. Al cambiar de responsable se borra `fechaMiDia`.
- `allTareasUsuario` devuelve las tareas personales más las asignadas al usuario. La consulta
  `tareasDelMes` del calendario (`@Query`) hace lo mismo.
- `buscarTareaDelUsuario` unifica el permiso para las acciones de las vistas personales (cambiar
  estado, completar, reabrir, mover en el Kanban y Mi día): vale si la tarea es personal o está
  asignada al usuario. `cambiarEstado` guarda como `completadaPor` al usuario que actúa.
- `EquipoService.eliminarUsuarioDeEquipo` desasigna las tareas que tenía asignadas el usuario.
- Endpoint: `POST /equipos/{equipoId}/tareas/{tareaId}/asignar`.
- Tests de servicio (permisos, asignar, quitar, reasignar, salir del equipo) y web.
- Migración: bloque 021 (`tareas.asignado_id` con clave foránea a `usuarios`; las tareas existentes
  quedan sin asignar).

### 017 · Modificar la descripción del equipo (admin) (#72)

**Para el usuario.** El administrador puede cambiar la descripción de un equipo en cualquier momento
desde la página del equipo. Si guarda el campo en blanco, el equipo se queda sin descripción. Los
usuarios que no son administradores ven la descripción, pero no el formulario. La descripción nueva
tiene la misma longitud máxima que al crear el equipo (255 caracteres).

**Técnica.**

- `EquipoService.modificarDescripcionEquipo(equipoId, descripcion)`: comprueba que el equipo existe,
  recorta los espacios, guarda `null` si queda vacía y rechaza más de 255 caracteres con un
  `EquipoServiceException`. Si se rechaza, la descripción anterior se conserva.
- `POST /equipos/{id}/descripcion` en `EquipoController`: lo protege `exigirAdministrador()` (401 si
  el usuario no es administrador), devuelve 404 si el equipo no existe y redirige a la página del
  equipo con un mensaje de éxito o de error.
- Formulario en `usuariosEquipo.html`, visible solo si `usuario.administrador`.
- Tests (TDD en 5 ciclos): servicio (persistencia, descripción en blanco, equipo inexistente, límite
  de 255 aceptado y 256 rechazado) y web con MockMvc (401, éxito, error, 404 y visibilidad del
  formulario según el rol).
- No necesita migración: `equipos.descripcion` existe desde la 1.3.0.

### 022 · Mi día

**Para el usuario.** Desde «Mis tareas» puedes añadir a «Mi día» una tarea pendiente o en curso,
incluidas las tareas de equipo que tengas asignadas. Si la completas, sigue visible ese día.
Quitarla de «Mi día» conserva la tarea en el listado general. Al día siguiente puedes volver
a seleccionar las que quedaron pendientes.

**Técnica.** `TareaService.añadirAMiDia` guarda la fecha de hoy en `fechaMiDia` y rechaza las
tareas completadas o ya seleccionadas para hoy. `quitarDeMiDia` vacía el campo y conserva el
estado y el plazo. `tareasMiDia` filtra por usuario y por la fecha del `Clock`, de modo que
las selecciones de ayer dejan de aparecer al cambiar el día. La migración añade la columna
opcional `tareas.fecha_mi_dia`. Las tareas existentes quedan sin programar.

### 023 · Tiempo estimado

**Para el usuario.** Al crear o editar una tarea personal puedes indicar entre 1 y 1440 minutos.
La estimación aparece en «Mis tareas». Para borrarla, deja el campo vacío al editar. En «Mi día»,
el «Total previsto» muestra cuánto trabajo queda. Por ejemplo, dos tareas de 90 y 45 minutos
suman 2 h 15 min. Al completar la primera quedan 45 min.

**Técnica.** `Tarea` y `TareaData` guardan los minutos en el campo opcional `tiempoEstimado`.
El formulario muestra un error si el valor introducido no es un entero dentro del rango.
El servicio valida los límites antes de guardar. `TareaService.totalPrevistoMiDia` suma los
minutos de las tareas del día que tienen estimación y siguen pendientes o en curso.
La migración añade `tareas.tiempo_estimado` con una restricción `CHECK`. Las tareas existentes
quedan sin estimación.

### 027 · Posponer tarea

**Para el usuario.** Desde el listado o MiDía puedes posponer una tarea pendiente
o en curso a mañana o elegir una fecha a partir de hoy. El aviso confirma el título
y la fecha guardada, que también aparece bajo el título en Mis tareas al recargar.
Si se rechaza la programación, ambas vistas muestran el motivo en rojo.
Para cambiar el vencimiento,
abre «Mover fecha límite» en la fila de la tarea, revisa el plazo actual, introduce
la fecha nueva y confirma. «Cancelar» vuelve a la vista de origen y conserva el plazo.

**Web (#56).** Los formularios de programación envían por POST el ID de la fila.
El controlador comprueba la sesión y el propietario, comunica los errores de fecha
y limita el retorno al listado o a MiDía. La pantalla de vencimiento se abre con GET
y solo guarda mediante un POST confirmado. Las pruebas MockMvc cubren los formularios,
los permisos, las redirecciones y los datos persistidos.

**Técnica (servicio, #54).** `TareaService.posponerTarea` guarda la fecha elegida en `fechaMiDia`. Admite
desde hoy en adelante para tareas propias pendientes o en curso. La sobrecarga
sin fecha usa el `Clock` del servicio para calcular mañana. Al cambiar el día,
la consulta de MiDía incluye las tareas programadas para esa fecha y suma sus
minutos estimados.

`TareaService.moverFechaLimite` permite al propietario cambiar únicamente el
vencimiento, incluso a una fecha pasada. La programación, el estado y la
estimación se conservan. Ambas operaciones usan columnas existentes y los
datos anteriores son compatibles sin migración.

### 028 · Reordenación manual de Mi día (#33)

En «Mi día», arrastra el asa de una fila. Una línea marca dónde quedará la
tarea al soltarla. Los botones Subir y Bajar permiten moverla con el teclado o
desde un dispositivo táctil. La primera fila tiene Subir desactivado y la
última tiene Bajar desactivado.

El servicio guarda el orden en `tareas.posicion`. La operación
`moverTareaMiDia(usuarioId, tareaId, antesDeId)` coloca la tarea delante de
la referencia. Una referencia nula la coloca al final. Ambas tareas deben
pertenecer al Mi día del usuario para la fecha del reloj. La operación escribe
las posiciones en una transacción.

El Kanban y Mi día comparten el inicio y fin del arrastre HTML. En Mi día,
la mitad superior de una fila indica que la tarea se insertará antes de ella
y la inferior, después. Arrastre y botones envían el mismo formulario a
`POST /tareas/{id}/mi-dia/mover`. El controlador comprueba la sesión y la
pertenencia, delega en el servicio y redirige al listado con un mensaje.

Las tareas que entran en un día se incorporan al final. Al quitar una tarea,
las demás conservan su orden. La migración 1.3.0 a 1.4.0 añade una columna
entera opcional. En instalaciones que ya aplicaron la migración anterior,
basta ejecutar el nuevo `ALTER TABLE public.tareas ADD COLUMN posicion integer`.
Las filas anteriores mantienen su orden por ID hasta que se les asigna posición.

### 026 · Papelera de tareas (#70)

**Para el usuario.** Al borrar una tarea personal o de equipo (pulsando su botón de borrar o
arrastrándola directamente sobre el botón de papelera), no se pierde de inmediato sino que pasa
a una papelera propia (personal o compartida del equipo). Mientras está en la papelera deja de
aparecer en el resto de vistas de la aplicación (lista, Kanban, calendario, Mi día, sugerencias,
estadísticas y buscador). Desde la papelera se puede consultar cuándo se borró cada tarea,
**restaurarla** para devolverla a su estado y ubicación originales, **eliminarla definitivamente**
de una en una o **vaciar la papelera** completa con confirmación.

**Técnica.**

- Borrado lógico mediante el campo `fechaBorrado` (`LocalDateTime`, opcional) en `Tarea` y
  `TareaData`, fijado con el `Clock` inyectado al ejecutar `TareaService.borraTarea(id)`. Las
  consultas activas filtran `fechaBorrado IS NULL`, mientras que las de papelera ordenan por
  `fechaBorrado DESC, id DESC`.
- Separación estricta de ámbitos en `TareaService`, `TareaController` y `EquipoController`:
  - **Papelera personal:** `GET /usuarios/{id}/tareas/papelera` y acciones `POST` para
    `/tareas/{id}/restaurar`, `/tareas/{id}/eliminar-definitivamente` y
    `/usuarios/{id}/tareas/papelera/vaciar` (solo para tareas sin equipo del usuario logeado;
    las tareas de equipo devuelven 403/excepción).
  - **Papelera de equipo:** `GET /equipos/{id}/papelera` y acciones `POST` para
    `/equipos/{equipoId}/tareas/{tareaId}/restaurar`,
    `/equipos/{equipoId}/tareas/{tareaId}/eliminar-definitivamente` y
    `/equipos/{id}/papelera/vaciar`, protegidas con `exigirMiembro` (403 si no pertenece al
    equipo, 404 si la tarea no es de ese equipo).
- En las vistas (`listaTareas.html` y `usuariosEquipo.html`), el fragmento compartido
  `arrastrarAPapelera` (`fragments.html`) permite arrastrar las tareas sobre las zonas
  `#zona-papelera-usuario` y `#zona-papelera-equipo`, reutilizando los endpoints de borrado
  `DELETE /tareas/{id}` y `POST /equipos/{equipoId}/tareas/{tareaId}/borrar`.
- Migración: bloque 026 en `sql/schema-1.3.0-1.4.0.sql` (`ALTER TABLE public.tareas ADD COLUMN fecha_borrado timestamp without time zone`).

### 030 · Buzón de invitaciones a equipos (#57)

**Para el usuario.** Desde la ficha de un equipo (`usuariosEquipo`), cualquier miembro puede
invitar a otro usuario registrado introduciendo su correo electrónico. El usuario invitado ve en
la barra de navegación el enlace **Buzón** acompañado de un contador con sus invitaciones
pendientes. En `/buzon` consulta el equipo, quién le invitó y la fecha de envío, y puede
**Aceptar** (incorporándose al equipo al instante, siempre que no esté lleno) o **Rechazar** la
invitación.

**Técnica.**

- Nueva entidad `InvitacionEquipo` (`invitaciones_equipo`) con relaciones `@ManyToOne` a
  `Equipo`, `Usuario` emisor y `Usuario` destinatario, fecha de creación (`fechaCreacion`) y
  restricción de unicidad `uk_invitacion_equipo_destinatario` sobre `(fk_equipo, fk_destinatario)`
  para evitar invitaciones duplicadas al mismo equipo.
- En `EquipoService`, `invitarUsuarioAEquipo` valida que el emisor pertenezca al equipo, que el
  destinatario exista, que no sea ya miembro y que no tenga otra invitación pendiente para ese
  equipo. `aceptarInvitacion` y `rechazarInvitacion` comprueban que el usuario logeado sea el
  destinatario, verifican la capacidad máxima del equipo al aceptar y eliminan la invitación de
  la tabla tras procesarla.
- `GlobalControllerAdvice` inyecta globalmente `@ModelAttribute("contadorInvitaciones")` en todas
  las vistas autenticadas sin crear sesión si no existe, mostrando el número actualizado en el
  badge de `fragments.html`.
- Endpoints en `EquipoController`: `POST /equipos/{id}/invitar`, `GET /buzon`,
  `POST /buzon/invitaciones/{id}/aceptar` y `POST /buzon/invitaciones/{id}/rechazar`.
- Migración: bloque 030 en `sql/schema-1.3.0-1.4.0.sql` (`CREATE TABLE public.invitaciones_equipo`
  con claves foráneas `ON DELETE CASCADE`).

### 031 · Equipos privados con código de acceso (#52)

**Para el usuario.** Al crear un equipo se puede marcar como **privado**, o bien cambiar su
visibilidad más tarde desde el botón **Privacidad** del listado (disponible para el propietario
del equipo y el administrador). En `/equipos`, los equipos privados muestran un candado (`🔒`) y
sustituyen el botón «Unirse» por un acceso con candado que abre un diálogo modal para introducir
un código de invitación de 5 caracteres (también se puede entrar mediante una invitación al buzón).
Los miembros del equipo ven el código activo en la tabla, y el propietario o el administrador
pueden **regenerarlo** al instante con el botón de refresco para invalidar el anterior.

**Técnica.**

- Nuevos atributos `privado` (`boolean`, por defecto `false`) y `codigoInvitacion` (`String` de
  5 caracteres alfanuméricos generado con `SecureRandom` en `EquipoService`) en `Equipo` y
  `EquipoData`.
- `EquipoService.añadirUsuarioAEquipo` bloquea el acceso directo (`POST /equipos/{id}/unirse`)
  si el equipo es privado; para entrar por código se emplea `unirseAEquipoConCodigo`
  (`POST /equipos/{id}/unirse-codigo`), que valida el código sin distinguir mayúsculas/minúsculas
  y comprueba que el equipo no esté lleno.
- `actualizarPrivacidadEquipo` (`GET/POST /equipos/{id}/privacidad`) y
  `regenerarCodigoInvitacion` (`POST /equipos/{id}/regenerar-codigo`) comprueban que el
  usuario logeado sea el propietario del equipo o administrador (devolviendo 401 en caso
  contrario). Al pasar un equipo de privado a público se limpia `codigoInvitacion` a `null`.
- Migración: bloque 031 en `sql/schema-1.3.0-1.4.0.sql` (`equipos.privado` con `DEFAULT false` y
  `equipos.codigo_invitacion` `varchar(5)`).

### 032 · Capacidad máxima y propietario de equipo (#43)

**Para el usuario.** Al crear un equipo se puede definir opcionalmente una **capacidad máxima**
de miembros (mínimo 2) o dejarlo sin límite, y el usuario que lo crea queda registrado como su
**propietario**. Tanto en `/equipos` como en la ficha del equipo se muestra la ocupación actual
(`miembros / capacidad`, por ejemplo `2 / 4`) y, cuando se alcanza el límite, aparece la etiqueta
**Completo** y se deshabilitan los botones para unirse. El propietario del equipo (además del
administrador global) dispone del botón **Capacidad** en el listado para ampliar el límite,
reducirlo (siempre que no quede por debajo de los miembros actuales) o quitarlo.

**Técnica.**

- Nuevos atributos `capacidadMaxima` (`Integer`, opcional) y `propietario` (`@ManyToOne` a
  `Usuario` en `fk_propietario`) en `Equipo` y `EquipoData`. La sobrecarga
  `EquipoService.crearEquipo(nombre, descripcion, propietarioId, capacidadMaxima, privado)`
  asigna el propietario y valida que `capacidadMaxima >= 2` si no es nula.
- Validación de cupo en `añadirUsuarioAEquipo`, `unirseAEquipoConCodigo` y
  `aceptarInvitacion`: si `capacidadMaxima != null` y `usuarios.size() >= capacidadMaxima`, se
  rechaza la incorporación con `"El equipo ya está lleno"`.
- `EquipoService.actualizarCapacidadMaxima` (`GET/POST /equipos/{id}/capacidad`) comprueba que
  el usuario logeado sea propietario del equipo o administrador (devolviendo 401 si no lo es) y
  exige que la nueva capacidad sea `>= 2` y `>= usuarios.size()`.
- Migración: bloque 032 en `sql/schema-1.3.0-1.4.0.sql` (`equipos.capacidad_maxima` `integer` y
  `equipos.fk_propietario` con clave foránea a `usuarios(id)`; los equipos existentes quedan sin
  límite y sin propietario).

### Rediseño de la interfaz web (#71)

**Para el usuario.** Las pantallas de ToDoList comparten los controles y la navegación en
escritorio y móvil. La barra indica la sección activa y muestra los accesos según los permisos
del usuario. [Diseño de referencia](rediseño.pdf) · [Issue #71](https://github.com/ciro-iniesta/mads-todolist-app/issues/71).

- **Tareas.** Se puede cambiar entre Lista, Kanban y Calendario. «Nueva tarea» abre su propio
  formulario. La lista permite buscar por título, muestra el número de pendientes y agrupa las
  acciones de cada tarjeta. En «Completadas», las tareas aparecen con borde verde y título
  tachado. Se ven el ID, las notas y las acciones Editar, Eliminar y Reabrir según los permisos.
  El apartado se abre cuando contiene tareas e indica cuántas hay. «Planificación» reúne el
  plazo, la prioridad y las opciones para cambiar la programación.
- **Mi día.** La cabecera muestra el tiempo total previsto y el acceso a «¿Qué hago ahora?».
  Cada tarjeta destaca el título y el estado. En móvil, los controles de orden y planificación
  quedan debajo. Se puede mover la tarea por el asa o con los botones Subir y Bajar.
- **Equipos.** El listado agrupa las acciones de participación y administración. La ficha muestra
  el nombre y la descripción en la cabecera. Bajo los participantes, el administrador puede
  editar la descripción. El buzón, los formularios y las papeleras personal y de equipo
  comparten los estilos de la aplicación. Arrastrar una tarea personal completada a la papelera
  abre la confirmación de Eliminar. Cancelar conserva la tarea.
- **Resto de pantallas.** Acceso, registro, verificación, Acerca de, sugerencias, estadísticas,
  administración de usuarios y páginas de error reutilizan los estilos compartidos. Los botones
  responden al pasar el puntero y al pulsarlos. El foco de teclado es visible y los efectos
  respetan la preferencia de movimiento reducido.

**Técnica.**

- En `src/main/resources/`, `static/css/app.css` define los colores, tarjetas, campos, alertas
  y botones. La fuente Inter se sirve desde `static/fonts/`. Las vistas Thymeleaf reutilizan la
  cabecera, la navegación, el selector de vistas y los diálogos de `templates/fragments.html`.
  `static/js/dialogos.js` gestiona los formularios en diálogo y las confirmaciones.
- La rama `feature/rediseno-frontend-web` incorporó las papeleras de `develop` y la edición de
  la descripción del equipo (merge `30b176d`). El formulario envía la descripción a
  `POST /equipos/{id}/descripcion`. El servidor comprueba que el usuario sea administrador
  y admite hasta 255 caracteres. Guardar el campo en blanco elimina la descripción anterior.

**Verificación.** La suite completa pasó con 501 pruebas al ejecutar `./mvnw test` desde la
raíz en WSL. En Chromium se comprobaron 16 rutas a 1440 y 390 px sin desbordamiento horizontal
de página. Se probó guardar la descripción del equipo, reabrir una tarea, reordenar Mi día y
cancelar el envío a la papelera por arrastre. También se comprobó que el botón Reabrir se eleva
al pasar el puntero y permanece quieto con la preferencia de movimiento reducido.

---

## 3. Base de datos

El diagrama de entidades y relaciones de la versión 1.4.0 está en
[`diagrama-bd.md`](diagrama-bd.md).

---

## 4. Puesta en producción

### Script de migración

`sql/schema-1.3.0-1.4.0.sql` contiene un bloque por historia, cada uno con un comentario que
explica cómo quedan los datos existentes:

| Bloque | Cambio                                                                                       |
| ------ | -------------------------------------------------------------------------------------------- |
| 019    | `tareas.fecha_limite`, `tareas.prioridad` (por defecto `MEDIA`)                              |
| 020    | `tareas.equipo_id` con clave foránea a `equipos`                                             |
| 021    | `tareas.asignado_id` con clave foránea a `usuarios` para identificar al responsable de una tarea de equipo |
| 022    | `tareas.fecha_mi_dia`                                                                        |
| 023    | `tareas.tiempo_estimado` (`CHECK` entre 1 y 1440)                                            |
| 025    | `tareas.estado` (`completada = true` pasa a `HECHA`) y borrado de `completada`               |
| 026    | `tareas.fecha_borrado` (borrado lógico para papelera personal y de equipo)                   |
| 028    | `tareas.posicion` (opcional, las filas anteriores conservan el orden por ID)                 |
| 029    | `usuarios.verificado` (los existentes quedan verificados), código y caducidad                |
| 030    | nueva tabla `invitaciones_equipo`                                                            |
| 031    | `equipos.privado`, `equipos.codigo_invitacion`                                               |
| 032    | `equipos.capacidad_maxima`, `equipos.fk_propietario`                                         |
| 033    | `tareas.fecha_completada`, `tareas.completada_por` (las ya hechas se atribuyen a su usuario) |

La historia 027 reutiliza `tareas.fecha_mi_dia` para posponer y `tareas.fecha_limite` para mover el vencimiento.

### Validación previa del script (11/12/2026)

Se restauró el backup de producción de la 1.3.0 (`sql/backup17112026.sql`) en un PostgreSQL limpio
y se aplicó el script completo con `ON_ERROR_STOP=1` y `--single-transaction`.

- **Todo el script se aplica sin errores.**
- **Datos:** de las 6 tareas, las 2 completadas (ids 4 y 6) quedan en `HECHA` con `completada_por`
  igual a su usuario. Las otras 4 quedan en `PENDIENTE`, con prioridad `MEDIA` y sin fecha límite.
- **Problema encontrado y corregido:** al script le faltaba la columna `tareas.equipo_id` de la
  020 (tareas de equipo). Sin ella, la aplicación no arrancaría en producción, porque el perfil
  `postgres-prod` valida el esquema (`ddl-auto=validate`). Se añade el bloque 020 al script.

### Ensayo de despliegue y recuperación (13/12/2026)

Probamos la candidata `1.4.0-SNAPSHOT` en el proyecto Docker Compose `mads140-ensayo`,
con PostgreSQL 13 en un volumen nuevo. Con la aplicación parada, restauramos
`sql/backup17112026.sql` y comprobamos que contenía seis tareas (ID 1 a 6).
Solo las tareas 4 y 6 tenían `completada = true`.

Aplicamos `sql/schema-1.3.0-1.4.0.sql` en una transacción. La consulta posterior devolvió
los mismos seis ID. Las tareas 4 y 6 pasaron a `HECHA`, con `completada_por` igual a
`usuario_id`, y las otras cuatro quedaron en `PENDIENTE`. Todas tenían prioridad
`MEDIA` y la fecha límite vacía.

Arrancamos la aplicación con el perfil `postgres-prod` y `ddl-auto=validate` sobre la
base migrada. El registro de Spring confirmó la conexión a PostgreSQL y el arranque en
8,058 segundos. Tras probar la aplicación y añadir la tarea «Demo revision 1.4.0»,
generamos la copia `sql/backup-ensayo-1.4.0-despues-20261213-164935.sql` con `pg_dump`.

Restauramos esa copia en otra base de datos. La consulta
`SELECT id, titulo, estado FROM public.tareas ORDER BY id` devolvió siete filas.
La tarea nueva (ID 7) figuraba como `HECHA`. Entre las anteriores, las tareas 1, 2,
4 y 6 figuraban como `HECHA` y las tareas 3 y 5 como `PENDIENTE`.

### Verificación de la versión final en el ensayo (13/12/2026)

En la rama `release-1.4.0` actualizamos la versión en Maven y en «Acerca de».
La prueba web de esa página todavía esperaba `1.4.0-SNAPSHOT`. Tras ajustar la
comprobación a la versión publicada en la página, ejecutamos `./mvnw clean package`.
Las 501 pruebas pasaron, sin errores ni omisiones, y Maven generó
`target/mads-todolist-app-1.4.0.jar`.

Reconstruimos el contenedor de la aplicación con ese JAR y reutilizamos la base
migrada del ensayo. Comprobamos desde la interfaz que los datos seguían disponibles
después de sustituir el contenedor.

| Evidencia | Archivo |
| --- | --- |
| Copia de la 1.3.0 restaurada al inicio del ensayo | [backup17112026.sql](../sql/backup17112026.sql) |
| Migración aplicada sobre las seis tareas originales | [schema-1.3.0-1.4.0.sql](../sql/schema-1.3.0-1.4.0.sql) |
| Esquema completo de la base migrada | [schema-1.4.0.sql](../sql/schema-1.4.0.sql) |
| Copia posterior al ensayo, restaurada y comprobada con siete tareas | [backup-ensayo-1.4.0-despues-20261213-164935.sql](../sql/backup-ensayo-1.4.0-despues-20261213-164935.sql) |

### Publicación de la imagen en Docker Hub (13/12/2026)

Desde `main`, con la versión 1.4.0, ejecutamos `./mvnw -B clean package`: 501 pruebas, sin
fallos, errores ni omisiones. Construimos la imagen con el `Dockerfile` del repositorio y la
publicamos como `ciroiniesta05/mads-todolist-app:1.4.0`
(digest `sha256:1c11e0b947746894c99c6adc90d33dcd57173134387e63f729a0f7162fd5a16b`).

### Puesta en producción (13/12/2026)

El contenedor de producción de la práctica 4 ya no existía en el equipo desde el que se hizo
el despliegue. Por eso recreamos la base de producción 1.3.0 a partir de su última copia,
`sql/backup17112026.sql`, que es la copia de seguridad previa a la migración.

1. **Base de producción.** PostgreSQL 13 en el contenedor `mads-release-db`, en la red Docker
   `mads-release-net` con el alias `postgres` y un volumen nuevo.
2. **Restauración de la 1.3.0.** Se restauró `sql/backup17112026.sql` con `ON_ERROR_STOP=1` y
   `--single-transaction`. La tabla `tareas` contenía 6 filas, con las tareas 4 y 6 completadas.
3. **Migración.** Se aplicó `sql/schema-1.3.0-1.4.0.sql` en una transacción, sin errores. Se
   conservaron los mismos 6 ID: las tareas 4 y 6 pasaron a `HECHA` y las demás a `PENDIENTE`,
   todas con prioridad `MEDIA`.
4. **Imagen publicada.** Borramos la imagen local y la descargamos de Docker Hub (mismo digest).
   La arrancamos con el perfil `postgres-prod` (`ddl-auto=validate`) sobre la base migrada.
5. **Prueba con datos nuevos.** El log confirmó el arranque sin errores de validación del
   esquema («Started Application in 8.168 seconds»). Desde la interfaz creamos una tarea nueva
   (ID 7) con prioridad `ALTA` y fecha límite 14/12/2026, que usa los campos de la historia 019.
   La consulta de `tareas` devolvió 7 filas: las 6 migradas sin cambios y la nueva.
6. **Copia posterior.** Con `pg_dump` generamos `sql/backup13122026.sql`, con los datos de las
   seis tablas de la aplicación, incluida la tarea 7.

| Copia | Momento |
| --- | --- |
| [backup17112026.sql](../sql/backup17112026.sql) | Producción 1.3.0, antes de migrar |
| [backup13122026.sql](../sql/backup13122026.sql) | Producción 1.4.0, después de migrar y probar con datos nuevos |

La versión publicada corresponde a la etiqueta y la release `1.4.0` de `main`.

### Guion de la revisión

**Preparación antes de clase.** Desde la raíz en WSL, ejecutar `./mvnw clean package`
para generar el JAR 1.4.0. En PowerShell, desde la misma carpeta, usar los tres pasos
siguientes con el `compose.yaml` del repositorio. Usa los puertos 5433, 8025 y 8085.
Si el ensayo anterior está activo, liberar esos puertos con
`docker compose -p mads140-ensayo stop`. Su volumen se conserva.

**1. Levantar PostgreSQL y Mailpit.** Elegir un nombre de proyecto nuevo para que
Compose cree una red y un volumen vacío. Abrir la consola de PostgreSQL cuando esté listo.

```powershell
$proyecto = 'revision-' + (Get-Date -Format 'yyyyMMddHHmmss')
docker compose -p $proyecto up -d --wait postgres mailpit
docker compose -p $proyecto cp ./sql postgres:/tmp/revision-sql
docker compose -p $proyecto exec postgres psql -X -U mads -d mads -v ON_ERROR_STOP=1
```

**2. Enseñar la migración.** En el prompt `mads=#`, ejecutar las líneas una por una
para mostrar cada resultado. Si alguna sentencia da error, detenerse y revisarla.

```sql
SELECT count(*) AS tablas_publicas FROM pg_tables WHERE schemaname = 'public';
\i /tmp/revision-sql/backup17112026.sql
SELECT id, completada FROM tareas ORDER BY id;
BEGIN;
\i /tmp/revision-sql/schema-1.3.0-1.4.0.sql
COMMIT;
SELECT id, estado FROM tareas ORDER BY id;
\q
```

El primer resultado debe ser **0 tablas**. Tras restaurar aparecen **6 tareas**,
con los ID 4 y 6 completados. Tras migrar siguen los **mismos 6 ID**, con 4 y 6 en
`HECHA` y los demás en `PENDIENTE`.

**3. Arrancar la app.** De vuelta en la misma ventana de PowerShell:

```powershell
docker compose -p $proyecto run -d --build --no-deps --service-ports --name "$proyecto-app" -e SPRING_PROFILES_ACTIVE=postgres-prod -e SPRING_JPA_HIBERNATE_DDL_AUTO=validate app
docker logs -f "$proyecto-app"
```

Esperar a `Started Application`, pulsar Ctrl+C y abrir [Acerca de](http://localhost:8085/about)
y [el login](http://localhost:8085/login). Mostrar una tarea migrada y crear otra.
El comando `run` usa el servicio `app` del Compose y ajusta el perfil y la validación para esta ejecución.
Al terminar, ejecutar `docker stop "$proyecto-app"` y `docker compose -p $proyecto stop` en PowerShell para detener el ensayo y conservar sus datos.

**Si piden recuperar la última copia:** sobre otro proyecto vacío, en el paso 2 ejecutar
`\i /tmp/revision-sql/backup-ensayo-1.4.0-despues-20261213-164935.sql` y consultar directamente
`SELECT id, titulo, estado FROM tareas ORDER BY id;`. La copia ya contiene el esquema 1.4.0
y las siete tareas, incluida «Demo revision 1.4.0». Salir con `\q` y continuar en el paso 3.

---

## 5. Evolución del desarrollo

### Capturas de los tableros

**Trello (backlog del producto)**

#### 06/12/2026

![Trello 06/12/2026](img/trello-1.jpeg)

#### 09/12/2026

![Trello 09/12/2026](img/trello-2.jpeg)

#### 11/12/2026

![Trello 11/12/2026](img/trello-3.jpeg)

#### 13/12/2026 (cierre del sprint)

![Trello 13/12/2026](img/trello-4.png)

**GitHub Projects (backlog del sprint)**

Solo guardamos dos capturas del tablero de GitHub: una a mitad del sprint y otra al cierre.
Olvidamos hacer las otras dos; lo recogemos en la retrospectiva.

#### 06/12/2026

![GitHub Projects 06/12/2026](img/github-1.png)

#### 13/12/2026 (cierre del sprint)

![GitHub Projects 13/12/2026](img/github-2.png)

### Métrica: pull requests integrados en `develop`

Datos del historial de integraciones en `develop` desde la release 1.3.0 hasta la PR #78
(13/12/2026). La release se integró en `main` con la PR #79.

| Día   | PR integrados | PR                                |
| ----- | ------------- | --------------------------------- |
| 07/12 | 1             | #28                               |
| 08/12 | 3             | #37, #38, #39                     |
| 09/12 | 4             | #41, #43, #45, #46                |
| 10/12 | 6             | #49, #51, #52, #53, #57, #59      |
| 11/12 | 7             | #61, #63, #64, #65, #66, #67, #68 |
| 12/12 | 1             | #70                               |
| 13/12 | 5             | #72, #73, #75, #76, #78           |

Por semanas: ninguna PR se integró en la semana del 30/11 al 06/12, y las 27 se integraron
entre el 07/12 y el 13/12.

| Autor  | PR integrados                                        |
| ------ | ---------------------------------------------------- |
| Ciro   | 8 (#28, #37, #38, #39, #45, #59, #61, #63)           |
| Antoni | 10 (#41, #46, #51, #53, #64, #66, #67, #68, #73, #76) |
| Pablo  | 6 (#43, #52, #57, #70, #75, #78)                     |
| Gálvez | 3 (#49, #65, #72)                                    |

La integración se concentró en la última semana del sprint. Lo comentamos en la retrospectiva.

---

## 6. Pair programming

Se realizaron las dos sesiones de "pair programming" planificadas durante el sprint, organizadas
en 4 turnos rotativos de 20 minutos cada una (80 minutos por sesión), alternando los roles de
"driver" y navegador "navigator" aplicando TDD.

- **Sesión 1 (09/12/2026 · 80 min · Presencial en clase de prácticas):**
  - 4 turnos de 20 minutos trabajando por parejas en el laboratorio sobre el desarrollo y las
    pruebas del sprint.
- **Sesión 2 (11/12/2026 · 80 min · Online):**
  - 4 turnos de 20 minutos mediante llamada compartiendo pantalla para avanzar en el desarrollo
    y la revisión conjunta de código.

## 7. Retrospectiva

### Lo que ha ido bien

- **TDD:**
  - Ver cada test en rojo antes de programar descubrió un test que pasaba por error: comprobaba
    que algo **no** aparecía en una página que devolvía 404. Se corrigió para comprobar primero que
    la página carga.
  - Los tests de la heurística de «¿Qué hago ahora?» son unitarios y tardan milisegundos.
- **Integración continua con PostgreSQL:** detectó un fallo que con H2 no salía (demasiadas
  conexiones abiertas por los contextos de test) y se corrigió limitando el pool en los tests.
- **Migración probada con datos reales:** restaurar el backup de la 1.3.0 y aplicar el script
  detectó que faltaba una columna antes de llegar a producción.
- **Docker Compose con Mailpit:** cualquier miembro puede probar el envío de correos sin una
  cuenta real.

### Lo que hay que mejorar

- **Integración más continua:** la mayoría de los PR llegaron en los últimos días (ver métrica).
  Deberíamos integrar historias pequeñas desde la primera semana.
- **Script de migración compartido:** todos editamos el mismo fichero SQL, lo que provocó
  conflictos y que se olvidara un bloque. Propuesta: que cada PR que cambie entidades incluya su
  bloque de migración y que el revisor lo pruebe con el backup.
- **Estimación:** cuatro historias (020, 021, 024 y 025) se estimaron en 3 puntos. Habría que descomponerlas en otras de
  1 o 2 puntos.
- **Pull requests en borrador:** en la práctica 4 un PR se integró antes de tiempo y hubo que
  rehacer la rama. Desde entonces abrimos los PR en borrador (*draft*) y solo se marcan como
  listos cuando el revisor y los tests lo permiten.
- **Capturas del tablero de GitHub:** solo hicimos dos de las cuatro capturas que pedía el
  sprint. Propuesta: fijar un día de la semana para capturar los dos tableros a la vez.
- **Disciplina antes de cada commit:** guardar los ficheros y comprobar el verde **antes** de
  hacer commit. En un ciclo se subió un commit con los tests en rojo.
