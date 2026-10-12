# Documentación técnica - Práctica 2 ToDoList

## 1. Evolución general de la aplicación

Durante la práctica se ha ampliado la aplicación Spring Boot inicial mediante siete historias de usuario, manteniendo la separación entre presentación, lógica de negocio y persistencia. El desarrollo comenzó con la página **Acerca de**, incorporando `HomeController`, la ruta `GET /about`, la plantilla `about.html` y el enlace correspondiente desde el formulario de login. También se actualizó la identificación y versión del proyecto en `pom.xml`.

Posteriormente se creó una barra de navegación común como fragmento Thymeleaf en `fragments.html`. El fragmento se reutiliza en las distintas vistas y adapta su contenido al estado de sesión: cuando no existe usuario autenticado muestra Login y Registro; cuando existe, muestra las opciones asociadas al usuario conectado, incluyendo tareas y cierre de sesión. `HomeController` obtiene el usuario actual a través de `ManagerUserSession` y `UsuarioService` para proporcionar a la plantilla el contexto necesario.

## 2. Listado y descripción de usuarios

Para la consulta de usuarios se añadió `RegistradosController`. El método `listadoUsuarios()` atiende `GET /registrados` y utiliza `UsuarioService.allUsuarios()`, que recupera las entidades desde `UsuarioRepository` y las transforma a `UsuarioData` mediante `ModelMapper`. La nueva plantilla `registrados.html` renderiza la colección recibida.

La descripción individual se implementó mediante `GET /registrados/{id}` y la plantilla `usuarioDesc.html`. El controlador obtiene el DTO con `UsuarioService.findById()`. Antes de añadirlo al modelo establece su contraseña a `null`; al trabajar sobre un DTO desacoplado de la entidad persistente, este cambio evita exponer el dato sensible en la vista sin modificar la base de datos.

## 3. Usuario administrador y control de acceso

La entidad `Usuario` y los objetos de datos `UsuarioData` y `RegistroData` incorporaron el atributo `administrador`. En `formRegistro.html` la casilla para registrar un administrador sólo se muestra cuando `UsuarioService.existeAdministrador()` indica que todavía no existe uno. `UsuarioRepository.existsByAdministradorTrue()` permite realizar esta comprobación y `UsuarioService.registrar()` vuelve a validarla antes de persistir. Además, `Usuario` incorpora `administradorUnico`, una restricción de unicidad a nivel de base de datos que refuerza la regla frente a posibles altas concurrentes.

Tras un login correcto, un administrador es redirigido directamente a `/registrados`. Para implementar autorización, `ManagerUserSession` fue ampliado para guardar tanto `idUsuarioLogeado` como `usuarioAdministrador` en la sesión HTTP. `RegistradosController.comprobarAdministrador()` se ejecuta antes del listado y del detalle. Si no existe sesión válida o el rol no es administrador, se lanza `UsuarioNoAdministradorException`, anotada con `HttpStatus.UNAUTHORIZED` y un mensaje de permisos insuficientes.

## 4. Bloqueo y habilitación

La última funcionalidad añade `bloqueado` a `Usuario` y `UsuarioData`. `registrados.html` muestra el estado y ofrece botones Bloquear/Habilitar mediante `POST /registrados/{id}/bloqueo`, excepto en la fila del propio administrador. La protección no depende sólo de la interfaz: el endpoint exige rol administrador y la capa de servicio impide bloquear a un usuario administrador.

La lógica principal se concentra en `UsuarioService.cambiarBloqueo()`:

```java
@Transactional
public UsuarioData cambiarBloqueo(Long usuarioId) {
    Usuario usuario = usuarioRepository.findById(usuarioId)
            .orElseThrow(() ->
                    new UsuarioServiceException(
                            "El usuario " + usuarioId + " no existe"
                    )
            );

    if (usuario.isAdministrador()) {
        throw new UsuarioServiceException(
                "No se puede bloquear al administrador"
        );
    }

    usuario.setBloqueado(!usuario.isBloqueado());
    usuario = usuarioRepository.save(usuario);

    return modelMapper.map(usuario, UsuarioData.class);
}
```

El método ejecuta el cambio dentro de una transacción, valida la existencia del usuario y centraliza la regla de negocio. Además, `UsuarioService.login()` incorpora el estado `USER_BLOCKED`; `LoginController` lo transforma en un mensaje explicativo y no crea sesión para ese usuario.

## 5. Plantillas y pruebas

Las principales plantillas añadidas son `about.html`, `registrados.html` y `usuarioDesc.html`; además se modificaron `fragments.html` y `formRegistro.html` para la navegación y el rol administrador.

Las funcionalidades se verifican con pruebas de servicio y presentación. `AcercaDeWebTest` cubre la información de la página y los estados de la barra. `RegistradosWebTest` valida listado, detalle, ausencia de contraseña, autorización y acciones de bloqueo. `UsuarioWebTest` comprueba registro, login, redirecciones, comportamiento del administrador y rechazo del usuario bloqueado. `UsuarioServiceTest` verifica listado, unicidad y persistencia del administrador y el ciclo bloquear-habilitar. La suite final ejecuta 66 tests sin fallos ni errores.

## 6. Metodología de desarrollo

El desarrollo se realizó de forma incremental mediante commits asociados a las historias de usuario y, para las funcionalidades posteriores, ramas específicas y Pull Requests que se integraron en `main`. Los cambios se asociaron a historias de usuario y se acompañaron de pruebas automáticas antes de su integración. Este flujo permitió mantener `main` estable y revisar por separado la evolución de cada funcionalidad. La aplicación final conserva la arquitectura original de Spring Boot: los controllers coordinan las peticiones HTTP, `UsuarioService` concentra las reglas de negocio, los repositories gestionan la persistencia y las vistas Thymeleaf se limitan a la presentación.
