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
