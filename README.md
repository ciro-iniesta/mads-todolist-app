# MADS ToDoList — versión 1.4.0

Aplicación de gestión de tareas personales y de equipo de la asignatura **MADS** (equipo 5),
implementada con **Spring Boot 2.7, Java 8, Thymeleaf, JPA/Hibernate y PostgreSQL**.

## Enlaces del proyecto

- **Tablero Trello (backlog del producto, público):** https://trello.com/b/80dL5D5D/todolist-mads
- **Imagen Docker en Docker Hub:** https://hub.docker.com/r/ciroiniesta05/mads-todolist-app (etiqueta `1.4.0`)
- **Tablero GitHub Projects (backlog del sprint):** https://github.com/users/ciro-iniesta/projects/5/views/1
- **Memoria de la práctica 5:** [`doc/practica5.md`](doc/practica5.md)
- **Diagrama de la base de datos 1.4.0:** [`doc/diagrama-bd.md`](doc/diagrama-bd.md)

## Equipo

- Ciro Iniesta Formisano
- Antoni Javier Agama Marcillo
- Jorge Gálvez Corbacho
- Pablo Bejarano Escolano

## Funcionalidades nuevas en la 1.4.0

**Planificar el trabajo**

- Fecha límite y prioridad en las tareas, con estado Pendiente, En curso o Hecha.
- «Mi día»: lista de tareas para hoy, con tiempo estimado total y orden manual por arrastre.
- Tiempo estimado por tarea.
- Posponer una tarea de «Mi día» o mover su fecha límite.
- «¿Qué hago ahora?»: sugiere la siguiente tarea según vencimiento, prioridad y tiempo, y explica por qué.

**Ver las tareas**

- Vistas de lista, Kanban (arrastrar entre estados) y calendario.
- Estadísticas personales y de equipo con gráficos.
- Papelera personal y de equipo para recuperar tareas borradas.
- Interfaz rediseñada para escritorio y móvil.

**Trabajar en equipo**

- Tareas de equipo, asignables a un miembro y visibles en sus vistas.
- Equipos privados con código de acceso y buzón de invitaciones.
- Capacidad máxima y propietario del equipo.
- Edición de la descripción del equipo por el administrador.

**Cuenta**

- Verificación de la cuenta con un código enviado por correo.

El detalle de cada historia (para el usuario y técnico) está en [`doc/practica5.md`](doc/practica5.md).

## Requisitos

- Java 8 para compilar y ejecutar en local.
- Docker y Docker Compose para los despliegues en contenedores.
- PostgreSQL 13 para los perfiles `postgres` y `postgres-prod`.

## Compilación y pruebas

```bash
./mvnw -B clean package
```

Genera `target/mads-todolist-app-1.4.0.jar` después de ejecutar todas las pruebas.
Para arrancar en local con la base de datos en memoria H2:

```bash
./mvnw spring-boot:run
```

Abrir `http://localhost:8080/login`.

GitHub Actions ejecuta las pruebas en cada push, con H2 (*Developer tests*) y con PostgreSQL
(*Integration tests*).

## Entorno de desarrollo con Docker Compose

`compose.yaml` levanta PostgreSQL, Mailpit (servidor de correo falso para ver los códigos de
verificación) y la aplicación con el perfil `postgres`. Hay que generar el JAR antes:

```bash
./mvnw -B clean package
docker compose up -d --build
```

- Aplicación: `http://localhost:8085/login`
- Bandeja de correo de Mailpit: `http://localhost:8025`

Para parar sin borrar los datos: `docker compose stop`. No usar `docker compose down -v`
si se quiere conservar el volumen de PostgreSQL.

## Imagen Docker 1.4.0

```bash
docker pull ciroiniesta05/mads-todolist-app:1.4.0
```

Ejecución con el perfil de producción, sobre una base PostgreSQL ya migrada al esquema 1.4.0
(en este ejemplo, accesible en la red Docker `mads-release-net` con el alias `postgres`):

```bash
docker run -d --name mads-todolist-app --network mads-release-net \
  -p 127.0.0.1:8080:8080 \
  -e SPRING_PROFILES_ACTIVE=postgres-prod \
  -e POSTGRES_HOST=postgres -e POSTGRES_PORT=5432 \
  -e DB_USER=mads -e DB_PASSWD=mads \
  ciroiniesta05/mads-todolist-app:1.4.0
```

Si no se configura un servidor SMTP (`SPRING_MAIL_HOST`, `SPRING_MAIL_PORT`, etc.), el código de
verificación de cuenta se escribe en el log de la aplicación en lugar de enviarse por correo.
Las credenciales del ejemplo son solo para una demostración local.

## Producción y migración de la base de datos

El perfil `postgres-prod` usa `spring.jpa.hibernate.ddl-auto=validate`: **no crea ni modifica
tablas**, así que la base debe estar en el esquema 1.4.0 antes de arrancar la aplicación.
Para actualizar una base de la versión 1.3.0:

1. Hacer una copia de seguridad de la base de producción.
2. Aplicar `sql/schema-1.3.0-1.4.0.sql` en una única transacción:

   ```bash
   psql -U mads -d mads -v ON_ERROR_STOP=1 --single-transaction -f sql/schema-1.3.0-1.4.0.sql
   ```

3. Arrancar la imagen 1.4.0 con el perfil `postgres-prod`.

Ficheros del directorio `sql/`:

| Fichero | Contenido |
| --- | --- |
| `schema-1.3.0.sql` | Esquema completo de la versión 1.3.0 |
| `schema-1.3.0-1.4.0.sql` | Script de migración de la 1.3.0 a la 1.4.0 (un bloque comentado por historia) |
| `schema-1.4.0.sql` | Esquema completo de la versión 1.4.0 |
| `backup17112026.sql` | Copia de producción de la 1.3.0, tomada antes de migrar |
| `backup-ensayo-1.4.0-despues-20261213-164935.sql` | Copia tras el ensayo de migración |
| `backup13122026.sql` | Copia de producción tras desplegar la imagen 1.4.0 y añadir datos nuevos |

El proceso de migración y su validación se describen en la sección 4 de
[`doc/practica5.md`](doc/practica5.md).

## Documentación

- [`doc/practica5.md`](doc/practica5.md): sprint de la versión 1.4.0 (historias, puesta en
  producción, evolución de los tableros, pair programming y retrospectiva).
- [`doc/diagrama-bd.md`](doc/diagrama-bd.md): entidades y relaciones del esquema 1.4.0.
- Prácticas anteriores: [`doc/practica2.md`](doc/practica2.md), [`doc/practica3.md`](doc/practica3.md),
  [`doc/practica4.md`](doc/practica4.md).
