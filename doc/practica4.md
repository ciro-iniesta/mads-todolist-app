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

Verificación final del 09/12/2026, ejecutada en WSL con `./mvnw test`: **195 tests, 0 fallos, 0 errores y 0 omitidos**, `BUILD SUCCESS`. Usa H2 en memoria; este resultado no acredita una migración PostgreSQL ni la futura interfaz de #35.

### Coordinación de la migración

La release objetivo de estas issues es 1.4.0, aunque el `pom.xml` consultado todavía declara 1.3.0. Ya existe `sql/schema-1.3.0-1.4.0.sql`, con los cambios de fecha límite y prioridad. Antes de desplegar «Mi día», se debe coordinar con la release la incorporación de una columna `fecha_mi_dia DATE` que admita `NULL`. Las tareas preexistentes deben quedar con selección nula, conservando sus datos y plazos.

Este trabajo no modifica el script existente ni ejecuta migraciones. Queda pendiente comprobar el esquema real de origen y el estado de aplicación del script, preparar la migración correspondiente y probarla sobre una base PostgreSQL separada restaurada desde una copia. Se debe verificar conservación de datos y arranque con `postgres-prod` y `ddl-auto=validate`. El esquema anterior, sin la nueva columna, no basta para validar esta entidad. No se deben modificar ni eliminar las bases o los volúmenes existentes para esta comprobación.
