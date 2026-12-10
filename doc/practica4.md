# Práctica 4 — GitFlow, release 1.3.0 y despliegue PostgreSQL

## Equipo y alcance

Aplicación ToDoList (MADS) desarrollada por Ciro Iniesta Formisano, Antoni Javier Agama Marcillo, Jorge Gálvez Corbacho y Pablo Bejarano Escolano.

La versión **1.3.0** integra cuatro mejoras funcionales desarrolladas a través de ramas de trabajo y pull requests hacia `develop`:

1. **Completar y reabrir tareas:** se añade el estado `completada` a `Tarea`; la interfaz diferencia las tareas pendientes y completadas y permite cambiar su estado.
2. **Búsqueda de tareas por título:** filtrado parcial sin distinguir mayúsculas, limitado a las tareas del usuario autenticado; incluye formulario, limpieza del filtro y mensaje cuando no hay coincidencias.
3. **Descripción de equipos:** nuevo atributo `descripcion` en `Equipo`, incorporado a las operaciones del servicio y a los formularios y vistas correspondientes, con validación de longitud.
4. **Notas asociadas a tareas:** entidad `Nota` relacionada con `Tarea` y `Usuario`; operaciones para añadir, consultar, modificar y eliminar notas, con validaciones de autorización.

## Metodología y GitFlow

- `main` representa la versión publicada.
- `develop` concentra las funcionalidades aprobadas.
- Las funcionalidades se desarrollaron en ramas específicas, mediante commits de prueba e implementación (ciclos RED/GREEN) y pull requests revisados.
- Se emplearon GitHub Issues, proyecto/tablero, hito `1.3.0` y GitHub Actions.
- Referencias de integración: PR #16 (tareas completadas), #18 (búsqueda), #19 (script de migración inicial), #20 (descripción de equipos) y #22 (notas).
- La rama `release-1.3.0` se creó desde `develop`. Los cambios específicos de la release incluyen versión definitiva en `pom.xml` y `about.html`, test de Acerca de, migración, esquema 1.3.0 y documentación. La integración de la release debe efectuarse mediante PR hacia `main` y también hacia `develop`; posteriormente se crea el tag/GitHub Release `1.3.0` sobre `main`.

## Pruebas automatizadas y manuales

- Ejecución local de `./mvnw -B clean package` en la rama de release: **155 tests, 0 fallos, 0 errores, 0 omitidos**, `BUILD SUCCESS` (17/11/2026).
- La búsqueda se desarrolló mediante tres ciclos TDD RED/GREEN y se añadieron pruebas de regresión para búsqueda vacía, aislamiento entre usuarios y tareas completadas.
- Las cuatro funcionalidades se comprobaron manualmente en la aplicación 1.3.0 ejecutada en Docker sobre PostgreSQL migrado.
- La ejecución correcta de los GitHub Actions debe verificarse de nuevo en el PR definitivo y tras el merge a `main`.

## Persistencia PostgreSQL y migración de 1.2.0 a 1.3.0

### Archivos

- `sql/schema-1.2.0.sql`: esquema original PostgreSQL 1.2.0.
- `sql/backup16112026.sql`: copia de seguridad con datos iniciales de la versión 1.2.0.
- `sql/schema-1.2.0-1.3.0.sql`: script incremental de migración.
- `sql/schema-1.3.0.sql`: esquema resultante de PostgreSQL tras la migración (generado mediante `pg_dump --schema-only`).
- `src/backup-17112026.sql`: copia posterior a la migración con datos nuevos (generar y añadir al repositorio).

### Cambios de esquema

- `tareas`: columna `completada boolean NOT NULL DEFAULT false`.
- `equipos`: columna `descripcion varchar(255)`.
- Nueva tabla `notas`: `id` identidad, `texto varchar(500)` y claves foráneas a `tareas` y `usuarios`.

### Procedimiento de actualización probado

Se creó una base PostgreSQL 13 nueva y aislada en un contenedor `mads-release-db` conectado a la red Docker `mads-release-net` con alias `postgres`. Se restauró el backup antiguo sin precargar el esquema, y luego se ejecutó el script incremental:

```bash
docker exec -i mads-release-db psql -X -U mads -d mads \
  -v ON_ERROR_STOP=1 --single-transaction < sql/backup16112026.sql

docker exec -i mads-release-db psql -X -U mads -d mads \
  -v ON_ERROR_STOP=1 --single-transaction < sql/schema-1.2.0-1.3.0.sql

docker exec mads-release-db pg_dump -U mads -d mads \
  --schema-only --no-owner --no-privileges > sql/schema-1.3.0.sql
```

**Comprobación de conservación:** antes de la migración existían 3 usuarios, 3 tareas, 1 equipo y 2 relaciones de pertenencia; la migración finalizó sin errores y mantuvo estos registros. Después de las pruebas manuales se observaron 5 usuarios, 5 tareas, 2 equipos y 4 relaciones de pertenencia, mostrando que la base admite nuevos datos. Esta comprobación corresponde a la base aislada restaurada y migrada, no al volumen del entorno de desarrollo anterior.

### Nueva copia de seguridad posterior a la migración

Después de añadir datos desde la interfaz, ejecutar y versionar:

```bash
mkdir -p src
docker exec mads-release-db pg_dump -U mads -d mads \
  --no-owner --no-privileges > src/backup-17112026.sql
```

## Despliegue Docker en modo producción

La imagen se construyó desde el JAR de Spring Boot 1.3.0 (`./mvnw -B clean package`, seguido de `docker build`). La aplicación se ejecutó separadamente del PostgreSQL 13 aislado:

```bash
docker run -d \
  --name mads-release-app \
  --network mads-release-net \
  -p 127.0.0.1:8086:8080 \
  -e SPRING_PROFILES_ACTIVE=postgres-prod \
  -e POSTGRES_HOST=postgres \
  -e POSTGRES_PORT=5432 \
  -e DB_USER=mads \
  -e DB_PASSWD=mads \
  -e SPRING_JPA_HIBERNATE_DDL_AUTO=validate \
  mads-todolist:release-candidate
```

La aplicación estuvo disponible en `http://localhost:8086`. El perfil `postgres-prod` configura `spring.jpa.hibernate.ddl-auto=validate`, por lo que Hibernate comprueba el esquema sin modificarlo. Los valores de usuario y contraseña indicados son solo de un entorno de demostración local; en un despliegue público deben proporcionarse credenciales propias de manera segura.

`compose.yaml` corresponde al entorno de desarrollo (perfil `postgres`, `ddl-auto=update`); **no es el procedimiento de validación de producción**.

## Distribución de la imagen

- Repositorio Docker Hub: https://hub.docker.com/r/ciroiniesta05/mads-todolist-app
- Etiqueta de la versión definitiva: `ciroiniesta05/mads-todolist-app:1.3.0` (publicar al completar la release).
- El workflow `.github/workflows/publish-docker.yml` publica también imágenes en **GitHub Container Registry (`ghcr.io`)** al actualizar `main`; no sustituye la subida manual requerida a Docker Hub.

## Guion de demostración

1. Enseñar PRs, revisiones, hito `1.3.0`, tablero y ejecución de GitHub Actions.
2. Mostrar los archivos `schema-1.2.0.sql`, `schema-1.2.0-1.3.0.sql`, `schema-1.3.0.sql` y ambos backups.
3. Mostrar `docker ps` y los logs de `mads-release-app`, verificando el perfil `postgres-prod` y la ausencia de errores de validación.
4. Iniciar sesión y demostrar búsqueda, completar/reabrir, descripción de equipos y notas.
5. Consultar los recuentos de PostgreSQL y comprobar la persistencia de los datos originales.
6. Enseñar el tag/GitHub Release `1.3.0` y la imagen de Docker Hub.

**Nota:** no eliminar contenedores ni volúmenes del entorno de demostración antes de la evaluación. La versión final del documento debe reflejar el resultado de los PR y publicaciones realmente completados.

## Ampliación para 1.4.0: servicio de «Mi día» (#30 y #34)

Esta ampliación corresponde a la capa de servicio y persistencia de #34. La interfaz se desarrolla en #35, desde `develop` después de integrar el servicio mediante un PR revisado. Los resultados de la release 1.3.0 descritos anteriormente se mantienen como registro histórico.

### Persistencia y operaciones

`Tarea.fechaMiDia` es un `LocalDate` opcional, persistido por JPA en la columna `tareas.fecha_mi_dia`. `TareaData` expone el mismo atributo y ModelMapper lo copia al recuperar la tarea. La ausencia de fecha representa una tarea sin selección.

| Método de `TareaService` | Comportamiento |
| --- | --- |
| `añadirAMiDia(usuarioId, tareaId)` | Comprueba existencia y propietario; rechaza tareas completadas o ya seleccionadas para hoy. Guarda la fecha de hoy. |
| `quitarDeMiDia(usuarioId, tareaId)` | Comprueba existencia y propietario y asigna `null` a la selección, conservando la tarea y su estado. |
| `tareasMiDia(usuarioId)` | Consulta las tareas del usuario y devuelve las seleccionadas para hoy, incluidas las completadas durante el día. Rechaza usuarios inexistentes. |

Las escrituras son transaccionales y el listado usa `@Transactional(readOnly = true)`. Ninguna operación modifica la fecha límite ni la prioridad. No se necesita un borrado nocturno: al cambiar el día, las selecciones anteriores quedan fuera del filtro y las tareas permanecen en la lista normal. Una pendiente de ayer puede volver a seleccionarse.

### Reloj y pruebas

`ClockConfig` proporciona un `Clock.systemDefaultZone()` y el servicio obtiene hoy con `LocalDate.now(clock)`. Al añadir se calcula la fecha una sola vez. Esta refactorización permite controlar el tiempo en pruebas sin cambiar el comportamiento de producción. La zona de producción es la del sistema; las pruebas fijan explícitamente `Europe/Madrid`.

`TareaServiceTest` sustituye el reloj con `@MockBean` y lo restablece antes de cada test al 9 de diciembre de 2026. Para comprobar el cambio de día adelanta ese reloj. Se mantiene la limpieza con `@Sql`, los bloques GIVEN/WHEN/THEN y los tests de servicio sin `@Transactional`, comprobando los resultados con nuevas lecturas.

El listado se desarrolló con un ciclo rojo-verde: primero falló la compilación por la ausencia de `tareasMiDia()` y después pasó con la consulta mínima. La refactorización del reloj se verificó con las pruebas en verde y se guardó en un commit separado. Las pruebas siguientes se añadieron y ejecutaron una a una como regresión: listado vacío, aislamiento por usuario, completadas de hoy, cambio de día, nueva selección de pendientes de ayer, exclusión de fechas futuras, conservación de plazos y estado y rechazo de identificadores inexistentes. No se atribuye una fase roja a comportamientos que ya estaban implementados.

El 09/12/2026 pasaron 195 pruebas en H2. Tras incorporar `develop`, la suite completa ejecutada en WSL con `./mvnw test` terminó con 228 pruebas, 0 fallos, 0 errores y 0 omitidas.

### Validación de la migración en PostgreSQL 13

Se restauró `sql/backup17112026.sql` (versión 1.3.0) en la base aislada `mads_migracion_prueba`. Se aplicó `sql/schema-1.3.0-1.4.0.sql` con `ON_ERROR_STOP=1` y una única transacción. El bloque de «Mi día» añade la columna `public.tareas.fecha_mi_dia DATE`, que admite valores nulos.

Antes y después de migrar se contaron 5 usuarios, 6 tareas, 2 equipos, 1 nota y 4 pertenencias. En las seis tareas preexistentes, tanto `fecha_mi_dia` como `fecha_limite` quedaron en `NULL` y la prioridad quedó en `MEDIA`.

La aplicación `1.4.0-SNAPSHOT` arrancó contra esa base con el perfil `postgres-prod` y `SPRING_JPA_HIBERNATE_DDL_AUTO=validate`. Hibernate inicializó JPA y Spring Boot confirmó el arranque en 6,589 segundos.

## Interfaz web de MiDia (#30 y #35)

El enlace **MiDia** del menú abre la selección del usuario conectado. `TareaController` delega en los métodos de `TareaService` descritos en el apartado de persistencia.

| Petición | Resultado |
| --- | --- |
| `GET /usuarios/{id}/mi-dia` | Comprueba que el ID corresponde al usuario de la sesión. Pasa `usuario` y `tareasMiDia` a la plantilla `miDia.html`, que muestra la selección de hoy. |
| `POST /tareas/{id}/mi-dia/añadir` | Selecciona la tarea propia para hoy y redirige a MiDia con un mensaje de confirmación. |
| `POST /tareas/{id}/mi-dia/quitar` | Retira la selección, conserva la tarea y su estado, y redirige a MiDia con la confirmación. |

En los POST, el ID identifica la tarea. Si la tarea no existe, el controlador responde con 404. Para una tarea existente, exige que el propietario coincida con el usuario de la sesión. El acceso sin sesión o con una sesión ajena devuelve 401. Si se intenta añadir directamente una tarea completada o ya seleccionada para hoy, el servicio rechaza la operación y el controlador redirige al listado general con el motivo en el atributo flash `mensaje`.

En `listaTareas.html`, una tarea pendiente ofrece **Añadir a MiDia**. Cuando su fecha de selección coincide con la fecha de hoy calculada con el reloj de la aplicación, la fila ofrece **Quitar**. Una tarea que se completa después de seleccionarla sigue visible en MiDia con el título tachado. Desde ahí también se puede quitar. Cuando la selección está vacía, la vista invita a volver al listado para elegir una tarea.

### Verificación de la interfaz

`TareaWebTest` comprueba con MockMvc el enlace del menú, los formularios, los permisos, las redirecciones y sus mensajes. También comprueba que quitar una tarea la conserva en el listado general. Tras integrar `develop` y restaurar el enlace del menú, la suite completa ejecutada en WSL con `./mvnw test` el 09/12/2026 terminó con 301 pruebas, 0 fallos, 0 errores y 0 omitidas.

Para comprobar el recorrido en el navegador, iniciar sesión y abrir MiDia con una selección vacía. Añadir una tarea pendiente desde el listado general y comprobar la confirmación. Volver al listado, comprobar que la fila ofrece **Quitar** y completar la tarea. Abrir MiDia desde el menú, verificar que el título aparece tachado y retirar la selección. La tarea debe seguir en **Completadas** al volver al listado general.

## Tiempo estimado de una tarea (#31 y #47)

La aplicación guarda el tiempo estimado en minutos en `tareas.tiempo_estimado`. El valor es opcional: `NULL` indica que el usuario todavía no ha estimado la tarea. El servicio acepta enteros entre 1 y 1440, incluidos ambos extremos. Las variantes de `nuevaTareaUsuario` y `modificaTarea` con estimación permiten asignarla o vaciarla. Una edición con la firma anterior conserva los minutos existentes. El servicio valida el rango antes de modificar la tarea.

`totalPrevistoMiDia(usuarioId)` devuelve minutos y reutiliza el listado de MiDia del propietario para la fecha del reloj de la aplicación. Suma las estimaciones de las tareas seleccionadas sin completar. Al quitar o completar una tarea, su tiempo deja de contar. Una lista sin estimaciones pendientes suma cero.

La migración `sql/schema-1.3.0-1.4.0.sql` añade una columna entera opcional con una restricción de rango. Se restauró `sql/backup17112026.sql` en una instancia aislada de PostgreSQL 16 y se aplicó el script completo en una transacción. Las 6 tareas anteriores seguían presentes y las 6 tenían estimación nula.

Los ciclos de TDD cubrieron la persistencia tras vaciar el contexto JPA, la creación y edición (incluido borrar la estimación), el rechazo de valores fuera de rango y la actualización del total al cambiar la selección, el estado o el día.

El 10/12/2026 la suite completa en WSL terminó con 305 pruebas, 0 fallos, 0 errores y 0 omitidas.

### Interfaz de tiempo estimado (#48)

Los formularios personales de alta y edición de tareas muestran «Tiempo estimado (min)». El GET de edición precarga los minutos guardados. Al enviar el formulario vacío en ese campo se borra la estimación. Los POST comprueban los permisos antes de guardar y usan `BindingResult` para devolver el formulario con un error de campo si la conversión a entero falla o si el valor queda fuera de 1–1440.

El listado general muestra los minutos junto al título en las filas de tareas estimadas. MiDia muestra «Total previsto» en horas y minutos a partir de `totalPrevistoMiDia`. La división entera entre 60 da las horas y el resto da los minutos.

El 10/12/2026 se ejecutó en WSL la suite completa con `./mvnw test`: 334 pruebas, 0 fallos, 0 errores y 0 omitidas. En Chromium se comprobó el recorrido con una cuenta verificada y una base H2 en memoria. Al seleccionar tareas de 90 min, 45 min y una sin estimación, el total fue 2 h 15 min. Tras completar la de 90 min pasó a 0 h 45 min, y al quitar la de 45 min pasó a cero. También se comprobó que borrar una estimación desde el formulario de edición se conserva al recargar el listado.
