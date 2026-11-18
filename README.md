# MADS ToDoList — versión 1.3.0

Aplicación de gestión de tareas de la asignatura **MADS**, implementada con **Spring Boot 2.7, Java 8, Thymeleaf y JPA/Hibernate**. Incluye autenticación, tareas, equipos y cuatro mejoras introducidas en la versión 1.3.0.

## Equipo

- Ciro Iniesta Formisano
- Antoni Javier Agama Marcillo
- Jorge Gálvez Corbacho
- Pablo Bejarano Escolano

## Funcionalidades 1.3.0

- Completar y reabrir tareas, separadas en pendientes y completadas.
- Buscar tareas propias por coincidencia parcial del título, sin distinguir mayúsculas/minúsculas.
- Añadir una descripción a los equipos.
- Crear, editar y eliminar notas asociadas a tareas.

## Requisitos

- Java 8 para ejecución local.
- Docker y Docker Compose para despliegues en contenedores.
- PostgreSQL 13 para el perfil PostgreSQL de producción.

## Compilación y pruebas

```bash
./mvnw -B clean package
```

La compilación genera `target/mads-todolist-app-1.3.0.jar`. Alternativamente, para pruebas locales con la configuración predeterminada:

```bash
./mvnw spring-boot:run
```

Abrir `http://localhost:8080/login`.

## Entorno de desarrollo con Docker Compose

`compose.yaml` levanta PostgreSQL y la aplicación con perfil `postgres` y creación/actualización automática del esquema para desarrollo. Hay que construir el JAR primero:

```bash
./mvnw -B clean package
docker compose up -d --build
docker compose ps
```

Abrir `http://localhost:8085/login`. Para detener sin eliminar los datos:

```bash
docker compose stop
```

No utilizar `docker compose down -v` si se quiere conservar el volumen PostgreSQL.

## Imagen Docker oficial — versión 1.3.0

La imagen Docker de la aplicación ToDoList 1.3.0 está publicada en Docker Hub:

**[Ver imagen en Docker Hub](## Imagen Docker oficial — versión 1.3.0

La imagen Docker de la aplicación ToDoList 1.3.0 está publicada en Docker Hub:

**[Ver imagen en Docker Hub]([https://hub.docker.com/r/ciroiniesta05/mads-todolist-app/tags](https://hub.docker.com/layers/ciroiniesta05/mads-todolist-app/1.3.0/images/sha256-5944e2c6e4db8360ac69af52d7ab0ac9fce2eb13142525c9b793e47da1875b73?utm_source=chatgpt.com))**

Para descargarla:

```bash
docker pull ciroiniesta05/mads-todolist-app:1.3.0
```

La imagen contiene la aplicación Spring Boot 1.3.0. Para ejecutarla es necesario configurar una base de datos PostgreSQL 13 y las variables de entorno correspondientes al perfil `postgres-prod`.)**

Para descargarla:

```bash
docker pull ciroiniesta05/mads-todolist-app:1.3.0
```

La imagen contiene la aplicación Spring Boot 1.3.0. Para ejecutarla es necesario configurar una base de datos PostgreSQL 13 y las variables de entorno correspondientes al perfil `postgres-prod`.

## Producción y migración de datos

La versión 1.3.0 utiliza el perfil `postgres-prod`, configurado con `spring.jpa.hibernate.ddl-auto=validate`. **Este perfil no crea ni actualiza tablas**: primero debe existir el esquema 1.3.0. En una actualización de una base 1.2.0 se restaura su copia de seguridad y se aplica `sql/schema-1.2.0-1.3.0.sql`.

Archivos relevantes:

- `sql/schema-1.2.0.sql`
- `sql/backup16112026.sql`
- `sql/schema-1.2.0-1.3.0.sql`
- `sql/schema-1.3.0.sql`
- `src/backup-17112026.sql` (backup posterior a la actualización)

Para reproducir la aplicación de producción con PostgreSQL migrado en una red Docker existente (`mads-release-net`, base con alias `postgres`):

```bash
./mvnw -B clean package
docker build -t mads-todolist:release-candidate .

docker run -d --name mads-release-app --network mads-release-net \
  -p 127.0.0.1:8086:8080 \
  -e SPRING_PROFILES_ACTIVE=postgres-prod \
  -e POSTGRES_HOST=postgres -e POSTGRES_PORT=5432 \
  -e DB_USER=mads -e DB_PASSWD=mads \
  -e SPRING_JPA_HIBERNATE_DDL_AUTO=validate \
  mads-todolist:release-candidate
```

Abrir `http://localhost:8086/login`. Las credenciales de PostgreSQL usadas son exclusivas de una demostración local, no seguras para internet.

## Docker Hub

Repositorio: https://hub.docker.com/r/ciroiniesta05/mads-todolist-app

Imagen definitiva que se publicará con la release: `ciroiniesta05/mads-todolist-app:1.3.0`.

## Documentación

El proceso de GitFlow, la migración del esquema, las pruebas y la demostración se describen en [`doc/practica4.md`](doc/practica4.md).
