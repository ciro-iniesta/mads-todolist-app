# Práctica 3 — Documentación técnica de HU009 y HU010

**Proyecto:** MADS ToDoList · **Release objetivo:** `1.2.0` (en desarrollo como `1.2.0-SNAPSHOT`) · **Tecnologías:** Java 8, Spring Boot 2.7.14, Spring Data JPA, Thymeleaf y PostgreSQL 13.

## 1. Persistencia y estructura de datos

La ampliación introduce la entidad JPA `Equipo`, persistida en `equipos`, y una relación bidireccional muchos a muchos con `Usuario`. `Equipo` es el lado propietario mediante `@ManyToMany` y `@JoinTable(name = "equipo_usuario")`; `Usuario` declara la relación inversa con `mappedBy = "usuarios"`. La tabla intermedia almacena las claves `fk_equipo` y `fk_usuario`. Los datos se exponen a la capa web mediante `EquipoData` y `UsuarioData`, evitando que los controllers gestionen directamente entidades JPA. `EquipoRepository` y `UsuarioRepository` encapsulan el acceso a datos, mientras `EquipoService` concentra las operaciones transaccionales.

La siguiente captura corresponde a la base de datos **PostgreSQL de desarrollo**, ejecutada en Docker Compose. Se comprueba la existencia de las tablas `equipos`, `equipo_usuario`, `usuarios` y `tareas` mediante `psql` y `\dt`.

![Tablas de la base de datos de desarrollo PostgreSQL](img/postgresql-tablas.png)

*Figura 1. Tablas PostgreSQL verificadas desde el contenedor `mads-p3-postgres-1`.*

## 2. HU009 — Crear equipos, unirse y abandonarlos

La funcionalidad se implementa en `EquipoController`, que delega las reglas en `EquipoService`. Los endpoints y sus vistas son:

| Endpoint | Método del controller | Resultado |
| --- | --- | --- |
| `GET /equipos/nuevo` | `formularioNuevoEquipo` | Muestra `formNuevoEquipo.html`. |
| `POST /equipos/nuevo` | `crearEquipo` | Valida y guarda el nombre; redirige a `/equipos` o devuelve el formulario con un error. |
| `POST /equipos/{id}/unirse` | `unirseAEquipo` | Añade al usuario autenticado al equipo. |
| `POST /equipos/{id}/abandonar` | `abandonarEquipo` | Elimina exclusivamente su pertenencia al equipo. |

La vista `listaEquipos.html`, incorporada inicialmente en HU008, presenta los equipos ordenados por nombre y muestra **Unirse** o **Abandonar** según los identificadores obtenidos mediante `equiposUsuario()`. El detalle de participantes sigue disponible en `usuariosEquipo.html`. Los endpoints de HU009 exigen una sesión válida a través de `ManagerUserSession`; los equipos inexistentes producen HTTP 404 y las validaciones de negocio se comunican mediante mensajes flash o formularios con error.

`EquipoService.crearEquipo()` rechaza nombres nulos, vacíos o formados por espacios; `añadirUsuarioAEquipo()` impide uniones duplicadas; `eliminarUsuarioDeEquipo()` rechaza abandonar un equipo al que no se pertenece. La relación se mantiene sincronizada en ambos sentidos mediante estos métodos de `Equipo`:

```java
public void addUsuario(Usuario usuario) {
    this.usuarios.add(usuario);
    usuario.getEquipos().add(this);
}

public void removeUsuario(Usuario usuario) {
    this.usuarios.remove(usuario);
    usuario.getEquipos().remove(this);
}
```

La sincronización evita que los conjuntos en memoria representen pertenencias diferentes durante una misma operación. `EquipoServiceTest` comprueba creación, validaciones, altas y bajas; `EquipoPertenenciaWebTest` verifica formularios, botones contextuales, redirecciones, errores y accesos sin sesión.

## 3. HU010 — Renombrar y eliminar equipos (opcional)

Solo el administrador puede ejecutar estas acciones. `EquipoController.exigirAdministrador()` comprueba la identidad y el rol mediante `ManagerUserSession` antes de acceder al servicio; las peticiones sin autorización responden con HTTP 401. La ocultación de botones en `listaEquipos.html` complementa este control, pero no lo sustituye.

| Endpoint | Método del controller | Resultado |
| --- | --- | --- |
| `GET /equipos/{id}/editar` | `formularioEditarEquipo` | Muestra `formEditarEquipo.html` con el nombre actual. |
| `POST /equipos/{id}/editar` | `editarEquipo` | Invoca `renombrarEquipo()`, valida el nombre y muestra el resultado. |
| `POST /equipos/{id}/eliminar` | `eliminarEquipo` | Invoca `eliminarEquipo()` y redirige al listado. |

`renombrarEquipo()` actualiza el nombre dentro de una transacción sin alterar la pertenencia de los usuarios. Se corrigió `Equipo.hashCode()` para evitar que un cambio de nombre alterase el hash de un objeto ya almacenado en un `HashSet`. Al borrar un equipo, el servicio **desvincula primero a sus participantes**, sin eliminar usuarios ni sus relaciones con otros equipos:

```java
for (Usuario usuario : new HashSet<>(equipo.getUsuarios())) {
    equipo.removeUsuario(usuario);
}
equipoRepository.delete(equipo);
```

La copia defensiva permite recorrer los participantes mientras se modifica el conjunto original. `EquipoServiceTest` valida el renombrado, los nombres e identificadores inválidos y la conservación de usuarios y otros equipos tras eliminar. `EquipoTest` cubre la estabilidad de las relaciones al cambiar el nombre. `EquipoAdministracionWebTest` verifica las rutas, las respuestas 401/404, la persistencia y la visibilidad de acciones según el rol.

## 4. Verificación e integración continua

El trabajo se organizó en issues de servicio/modelo y de controller/vistas, con incrementos TDD para la lógica de negocio y PRs independientes. Los tests del desarrollador usan H2; GitHub Actions ejecuta también pruebas de integración sobre PostgreSQL 13. El resultado final local comprobado es de **124 tests superados**, incluyendo las correcciones posteriores de página de error y registro con inicio de sesión automático. Docker Compose permite ejecutar la aplicación y PostgreSQL con un volumen de datos persistente; un workflow adicional publica la imagen de la aplicación tras cambios en `main`.
