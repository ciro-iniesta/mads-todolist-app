package madstodolist.repository;

import madstodolist.model.Equipo;
import madstodolist.model.EstadoTarea;
import madstodolist.model.Tarea;
import madstodolist.model.Usuario;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.annotation.Transactional;
import madstodolist.model.Prioridad;

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import java.time.LocalDate;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import java.time.LocalDateTime;

@SpringBootTest
@Sql(scripts = "/clean-db.sql")
public class TareaTest {

    @Autowired
    UsuarioRepository usuarioRepository;

    @Autowired
    TareaRepository tareaRepository;

    @Autowired
    EquipoRepository equipoRepository;

    @PersistenceContext
    private EntityManager entityManager;

    //
    // Tests modelo Tarea en memoria, sin la conexión con la BD
    //

    @Test
    public void crearTarea() {
        // GIVEN
        // Un usuario nuevo creado en memoria, sin conexión con la BD,

        Usuario usuario = new Usuario("juan.gutierrez@gmail.com");

        // WHEN
        // se crea una nueva tarea con ese usuario,

        Tarea tarea = new Tarea(usuario, "Práctica 1 de MADS");

        // THEN
        // el título y el usuario de la tarea son los correctos.

        assertThat(tarea.getTitulo()).isEqualTo("Práctica 1 de MADS");
        assertThat(tarea.getUsuario()).isEqualTo(usuario);
    }

    @Test
    public void laListaDeTareasDeUnUsuarioSeActualizaEnMemoriaConUnaNuevaTarea() {
        // GIVEN
        // Un usuario nuevo creado en memoria, sin conexión con la BD,

        Usuario usuario = new Usuario("juan.gutierrez@gmail.com");

        // WHEN
        // se crea una tarea de ese usuario,

        Set<Tarea> tareas = usuario.getTareas();
        Tarea tarea = new Tarea(usuario, "Práctica 1 de MADS");

        // THEN
        // la tarea creada se ha añadido a la lista de tareas del usuario.

        assertThat(usuario.getTareas()).contains(tarea);
        assertThat(tareas).contains(tarea);
    }

    @Test
    public void comprobarIgualdadTareasSinId() {
        // GIVEN
        // Creadas tres tareas sin identificador, y dos de ellas con
        // la misma descripción

        Usuario usuario = new Usuario("juan.gutierrez@gmail.com");
        Tarea tarea1 = new Tarea(usuario, "Práctica 1 de MADS");
        Tarea tarea2 = new Tarea(usuario, "Práctica 1 de MADS");
        Tarea tarea3 = new Tarea(usuario, "Pagar el alquiler");

        // THEN
        // son iguales (Equal) las tareas que tienen la misma descripción.

        assertThat(tarea1).isEqualTo(tarea2);
        assertThat(tarea1).isNotEqualTo(tarea3);
    }

    @Test
    public void comprobarIgualdadTareasConId() {
        // GIVEN
        // Creadas tres tareas con distintas descripciones y dos de ellas
        // con el mismo identificador,

        Usuario usuario = new Usuario("juan.gutierrez@gmail.com");
        Tarea tarea1 = new Tarea(usuario, "Práctica 1 de MADS");
        Tarea tarea2 = new Tarea(usuario, "Lavar la ropa");
        Tarea tarea3 = new Tarea(usuario, "Pagar el alquiler");
        tarea1.setId(1L);
        tarea2.setId(2L);
        tarea3.setId(1L);

        // THEN
        // son iguales (Equal) las tareas que tienen el mismo identificador.

        assertThat(tarea1).isEqualTo(tarea3);
        assertThat(tarea1).isNotEqualTo(tarea2);
    }

    //
    // Tests TareaRepository.
    // El código que trabaja con repositorios debe
    // estar en un entorno transactional, para que todas las peticiones
    // estén en la misma conexión a la base de datos, las entidades estén
    // conectadas y sea posible acceder a colecciones LAZY.
    //

    @Test
    @Transactional
    public void guardarTareaEnBaseDatos() {
        // GIVEN
        // Un usuario en la base de datos.

        Usuario usuario = new Usuario("user@ua");
        usuarioRepository.save(usuario);

        Tarea tarea = new Tarea(usuario, "Práctica 1 de MADS");

        // WHEN
        // salvamos la tarea en la BD,

        tareaRepository.save(tarea);

        // THEN
        // se actualiza el id de la tarea,

        assertThat(tarea.getId()).isNotNull();

        // y con ese identificador se recupera de la base de datos la tarea
        // con los valores correctos de las propiedades y la relación con
        // el usuario actualizado también correctamente (la relación entre tarea
        // y usuario es EAGER).

        Tarea tareaBD = tareaRepository.findById(tarea.getId()).orElse(null);
        assertThat(tareaBD.getTitulo()).isEqualTo(tarea.getTitulo());
        assertThat(tareaBD.getUsuario()).isEqualTo(usuario);
    }

    @Test
    @Transactional
    public void salvarTareaEnBaseDatosConUsuarioNoBDLanzaExcepcion() {
        // GIVEN
        // Un usuario nuevo que no está en la BD
        // y una tarea asociada a ese usuario,

        Usuario usuario = new Usuario("juan.gutierrez@gmail.com");
        Tarea tarea = new Tarea(usuario, "Práctica 1 de MADS");

        // WHEN // THEN
        // se lanza una excepción al intentar salvar la tarea en la BD

        Assertions.assertThrows(Exception.class, () -> {
            tareaRepository.save(tarea);
        });
    }

    @Test
    @Transactional
    public void unUsuarioTieneUnaListaDeTareas() {
        // GIVEN
        // Un usuario con 2 tareas en la base de datos
        Usuario usuario = new Usuario("user@ua");
        usuarioRepository.save(usuario);
        Long usuarioId = usuario.getId();

        Tarea tarea1 = new Tarea(usuario, "Práctica 1 de MADS");
        Tarea tarea2 = new Tarea(usuario, "Renovar el DNI");
        tareaRepository.save(tarea1);
        tareaRepository.save(tarea2);

        // WHEN
        // recuperamos el ususario de la base de datos,

        Usuario usuarioRecuperado = usuarioRepository.findById(usuarioId).orElse(null);

        // THEN
        // su lista de tareas también se recupera, porque se ha
        // definido la relación de usuario y tareas como EAGER.

        assertThat(usuarioRecuperado.getTareas()).hasSize(2);
    }

    @Test
    @Transactional
    public void añadirUnaTareaAUnUsuarioEnBD() {
        // GIVEN
        // Un usuario en la base de datos
        Usuario usuario = new Usuario("user@ua");
        usuarioRepository.save(usuario);
        Long usuarioId = usuario.getId();

        // WHEN
        // Creamos una nueva tarea con el usuario recuperado de la BD
        // y la salvamos,

        Usuario usuarioBD = usuarioRepository.findById(usuarioId).orElse(null);
        Tarea tarea = new Tarea(usuarioBD, "Práctica 1 de MADS");
        tareaRepository.save(tarea);
        Long tareaId = tarea.getId();

        // THEN
        // la tarea queda guardada en la BD asociada al usuario

        Tarea tareaBD = tareaRepository.findById(tareaId).orElse(null);
        assertThat(tareaBD).isEqualTo(tarea);
        assertThat(tarea.getUsuario()).isEqualTo(usuarioBD);

        // y si recuperamos el usuario se obtiene la nueva tarea
        usuarioBD = usuarioRepository.findById(usuarioId).orElse(null);
        assertThat(usuarioBD.getTareas()).contains(tareaBD);
    }

    @Test
    @Transactional
    public void cambioEnLaEntidadEnTransactionalModificaLaBD() {
        // GIVEN
        // Un usuario y una tarea en la base de datos
        Usuario usuario = new Usuario("user@ua");
        usuarioRepository.save(usuario);
        Tarea tarea = new Tarea(usuario, "Práctica 1 de MADS");
        tareaRepository.save(tarea);

        // Recuperamos la tarea
        Long tareaId = tarea.getId();
        tarea = tareaRepository.findById(tareaId).orElse(null);

        // WHEN
        // modificamos la descripción de la tarea

        tarea.setTitulo("Esto es una prueba");

        // THEN
        // la descripción queda actualizada en la BD.

        Tarea tareaBD = tareaRepository.findById(tareaId).orElse(null);
        assertThat(tareaBD.getTitulo()).isEqualTo(tarea.getTitulo());
    }

    /* 019 Fecha Limite y prioridad en lass tareas */
    @Test
    public void unaTareaNuevaNoTieneFechaLimiteYTienePrioridadMedia() {
        Usuario usuario = new Usuario("juan.gutierrez@gmail.com");

        Tarea tarea = new Tarea(usuario, "Práctica 1 de MADS");

        assertThat(tarea.getFechaLimite()).isNull();
        assertThat(tarea.getPrioridad()).isEqualTo(Prioridad.MEDIA);
    }

    @Test
    @Transactional
    public void guardarTareaConFechaLimiteYPrioridadEnBaseDatos() {
        // GIVEN
        // Un usuario en la BD y una tarea suya con fecha límite y prioridad alta
        Usuario usuario = new Usuario("user@ua");
        usuarioRepository.save(usuario);
        Tarea tarea = new Tarea(usuario, "Entregar práctica 5");
        tarea.setFechaLimite(LocalDate.of(2026, 12, 13));
        tarea.setPrioridad(Prioridad.ALTA);

        // WHEN
        tareaRepository.save(tarea);

        // THEN
        // al recuperarla de la BD conserva la fecha y la prioridad
        Tarea tareaBD = tareaRepository.findById(tarea.getId()).orElse(null);
        assertThat(tareaBD.getFechaLimite()).isEqualTo(LocalDate.of(2026, 12, 13));
        assertThat(tareaBD.getPrioridad()).isEqualTo(Prioridad.ALTA);
    }

    @Test
    @Transactional
    public void guardarTareaDeEquipoEnBaseDatos() {
        // GIVEN: un usuario y un equipo guardados
        Usuario usuario = new Usuario("user@ua");
        usuarioRepository.save(usuario);
        Equipo equipo = new Equipo("Proyecto P1");
        equipoRepository.save(equipo);

        // WHEN: guardamos una tarea del usuario asociada al equipo
        Tarea tarea = new Tarea(usuario, "Preparar la demo");
        tarea.setEquipo(equipo);
        tareaRepository.save(tarea);

        // THEN: al recuperarla conserva el equipo
        Tarea tareaBD = tareaRepository.findById(tarea.getId()).orElse(null);
        assertThat(tareaBD).isNotNull();
        assertThat(tareaBD.getEquipo()).isEqualTo(equipo);
    }

    @Test
    @Transactional
    public void tiempoEstimadoOpcionalSeConservaAlRecargar() {
        Usuario usuario = usuarioRepository.save(new Usuario("tiempo@ua"));
        Tarea tarea = new Tarea(usuario, "Estudiar");
        assertThat(tarea.getTiempoEstimado()).isNull();
        tarea.setTiempoEstimado(45);
        tareaRepository.save(tarea);
        entityManager.flush();
        entityManager.clear();
        assertThat(tareaRepository.findById(tarea.getId()).get().getTiempoEstimado()).isEqualTo(45);
    }

    @Test
    public void unaTareaNuevaNoTieneFechaMiDia() {
        Usuario usuario = new Usuario("juan.gutierrez@gmail.com");

        Tarea tarea = new Tarea(usuario, "Práctica 1 de MADS");

        assertThat(tarea.getFechaMiDia()).isNull();
    }

    @Test
    @Transactional
    public void guardarYRecuperarFechaMiDia() {
        // GIVEN
        // Un usuario en la BD y una tarea suya con fecha MiDia
        Usuario usuario = new Usuario("user@ua");
        usuarioRepository.save(usuario);
        Tarea tarea = new Tarea(usuario, "Entregar práctica 5");
        tarea.setFechaMiDia(LocalDate.of(2026, 12, 8));

        // WHEN
        tareaRepository.save(tarea);
        entityManager.flush();
        entityManager.clear();

        // THEN
        // al recuperarla de la BD conserva la fecha MiDia
        Tarea tareaBD = tareaRepository.findById(tarea.getId()).orElse(null);
        assertThat(tareaBD.getFechaMiDia()).isEqualTo(LocalDate.of(2026, 12, 8));

    }
    //
    // 025 · Estado de la tarea (Kanban)
    //

    @Test
    public void unaTareaNuevaEstaPendiente() {
        // GIVEN / WHEN
        Usuario usuario = new Usuario("juan.gutierrez@gmail.com");
        Tarea tarea = new Tarea(usuario, "Práctica 1 de MADS");

        // THEN
        assertThat(tarea.getEstado()).isEqualTo(EstadoTarea.PENDIENTE);
        assertThat(tarea.isCompletada()).isFalse();
    }

    @Test
    public void soloElEstadoHechaCuentaComoCompletada() {
        // GIVEN
        Usuario usuario = new Usuario("juan.gutierrez@gmail.com");
        Tarea tarea = new Tarea(usuario, "Práctica 1 de MADS");

        // WHEN / THEN
        tarea.setEstado(EstadoTarea.EN_CURSO);
        assertThat(tarea.isCompletada()).isFalse();

        tarea.setEstado(EstadoTarea.HECHA);
        assertThat(tarea.isCompletada()).isTrue();
    }

    @Test
    public void completarYReabrirCambianElEstado() {
        // GIVEN
        Usuario usuario = new Usuario("juan.gutierrez@gmail.com");
        Tarea tarea = new Tarea(usuario, "Práctica 1 de MADS");

        // WHEN completamos (como hasta ahora desde la lista)
        tarea.setCompletada(true);
        // THEN pasa a la columna "Hecha"
        assertThat(tarea.getEstado()).isEqualTo(EstadoTarea.HECHA);

        // WHEN la reabrimos
        tarea.setCompletada(false);
        // THEN vuelve a "Pendiente"
        assertThat(tarea.getEstado()).isEqualTo(EstadoTarea.PENDIENTE);
    }

    @Test
    public void reabrirNoCambiaUnaTareaQueEstaEnCurso() {
        // GIVEN una tarea en curso (no completada)
        Usuario usuario = new Usuario("juan.gutierrez@gmail.com");
        Tarea tarea = new Tarea(usuario, "Práctica 1 de MADS");
        tarea.setEstado(EstadoTarea.EN_CURSO);

        // WHEN se marca como no completada
        tarea.setCompletada(false);

        // THEN sigue en curso: "no completada" no significa "pendiente"
        assertThat(tarea.getEstado()).isEqualTo(EstadoTarea.EN_CURSO);
    }

    @Test
    public void elEstadoNuncaQuedaANull() {
        // GIVEN
        Usuario usuario = new Usuario("juan.gutierrez@gmail.com");
        Tarea tarea = new Tarea(usuario, "Práctica 1 de MADS");

        // WHEN
        tarea.setEstado(null);

        // THEN igual que la prioridad: un valor nulo se convierte en el valor por
        // defecto
        assertThat(tarea.getEstado()).isEqualTo(EstadoTarea.PENDIENTE);
    }

    @Test
    @Transactional
    public void guardarYRecuperarElEstado() {
        // GIVEN una tarea en curso de un usuario de la BD
        Usuario usuario = new Usuario("user@ua");
        usuarioRepository.save(usuario);
        Tarea tarea = new Tarea(usuario, "Entregar práctica 5");
        tarea.setEstado(EstadoTarea.EN_CURSO);

        // WHEN la guardamos y vaciamos la caché de JPA
        tareaRepository.save(tarea);
        entityManager.flush();
        entityManager.clear();

        // THEN al leerla de la BD conserva su estado
        Tarea tareaBD = tareaRepository.findById(tarea.getId()).orElse(null);
        assertThat(tareaBD.getEstado()).isEqualTo(EstadoTarea.EN_CURSO);
        assertThat(tareaBD.isCompletada()).isFalse();
    }
    //
    // 033 · Fecha y autor del completado (para las estadísticas)
    //

    @Test
    public void unaTareaNuevaNoTieneFechaNiAutorDeCompletado() {
        // GIVEN / WHEN
        Usuario usuario = new Usuario("juan.gutierrez@gmail.com");
        Tarea tarea = new Tarea(usuario, "Práctica 1 de MADS");

        // THEN
        assertThat(tarea.getFechaCompletada()).isNull();
        assertThat(tarea.getCompletadaPor()).isNull();
    }

    @Test
    public void registrarCompletadoGuardaFechaYAutorYLaPasaAHecha() {
        // GIVEN
        Usuario usuario = new Usuario("juan.gutierrez@gmail.com");
        Tarea tarea = new Tarea(usuario, "Práctica 1 de MADS");

        // WHEN
        tarea.registrarCompletado(usuario, LocalDate.of(2026, 12, 10));

        // THEN
        assertThat(tarea.getEstado()).isEqualTo(EstadoTarea.HECHA);
        assertThat(tarea.getFechaCompletada()).isEqualTo(LocalDate.of(2026, 12, 10));
        assertThat(tarea.getCompletadaPor()).isSameAs(usuario);
    }

    @Test
    public void alSalirDeHechaSeBorranLaFechaYElAutor() {
        // GIVEN una tarea completada
        Usuario usuario = new Usuario("juan.gutierrez@gmail.com");
        Tarea tarea = new Tarea(usuario, "Práctica 1 de MADS");
        tarea.registrarCompletado(usuario, LocalDate.of(2026, 12, 10));

        // WHEN se reabre desde la lista
        tarea.setCompletada(false);

        // THEN ya no cuenta como completada ningún día
        assertThat(tarea.getFechaCompletada()).isNull();
        assertThat(tarea.getCompletadaPor()).isNull();

        // Y lo mismo si se mueve a "En curso" en el Kanban
        tarea.registrarCompletado(usuario, LocalDate.of(2026, 12, 10));
        tarea.setEstado(EstadoTarea.EN_CURSO);
        assertThat(tarea.getFechaCompletada()).isNull();
        assertThat(tarea.getCompletadaPor()).isNull();
    }

    @Test
    @Transactional
    public void guardarYRecuperarLaFechaYElAutorDelCompletado() {
        // GIVEN una tarea completada de un usuario de la BD
        Usuario usuario = new Usuario("user@ua");
        usuarioRepository.save(usuario);
        Tarea tarea = new Tarea(usuario, "Entregar práctica 5");
        tarea.registrarCompletado(usuario, LocalDate.of(2026, 12, 10));

        // WHEN la guardamos y vaciamos la caché de JPA
        tareaRepository.save(tarea);
        entityManager.flush();
        entityManager.clear();

        // THEN al leerla de la BD conserva fecha y autor
        Tarea tareaBD = tareaRepository.findById(tarea.getId()).orElse(null);
        assertThat(tareaBD.getFechaCompletada()).isEqualTo(LocalDate.of(2026, 12, 10));
        assertThat(tareaBD.getCompletadaPor().getId()).isEqualTo(usuario.getId());
    }

    @Test
    @Transactional
    public void guardarTareaDeEquipoAsignadaAUnUsuario() {
        // GIVEN: un creador, un compañero y un equipo guardados
        Usuario creador = new Usuario("ana@ua");
        usuarioRepository.save(creador);
        Usuario companero = new Usuario("luis@ua");
        usuarioRepository.save(companero);
        Equipo equipo = new Equipo("Proyecto P1");
        equipoRepository.save(equipo);

        // WHEN: guardamos una tarea de equipo asignada al compañero
        Tarea tarea = new Tarea(creador, "Preparar la demo");
        tarea.setEquipo(equipo);
        tarea.setAsignado(companero);
        tareaRepository.save(tarea);
        entityManager.flush();
        entityManager.clear();

        // THEN: al recuperarla desde la BD conserva el asignado
        Tarea tareaBD = tareaRepository.findById(tarea.getId()).orElse(null);
        assertThat(tareaBD).isNotNull();
        assertThat(tareaBD.getAsignado().getId()).isEqualTo(companero.getId());
    }

    @Test
    public void unaTareaNuevaNoTieneFechaDeBorrado() {
        Usuario usuario = new Usuario("juan.gutierrez@gmail.com");

        Tarea tarea = new Tarea(usuario, "Práctica 1 de MADS");

        assertThat(tarea.getFechaBorrado()).isNull();
    }

    @Test
    @Transactional
    public void guardarYRecuperarFechaDeBorrado() {
        // GIVEN
        Usuario usuario = new Usuario("user@ua");
        usuarioRepository.save(usuario);
        Tarea tarea = new Tarea(usuario, "Entregar práctica 5");
        LocalDateTime fechaBorrado = LocalDateTime.of(2026, 12, 12, 10, 30);
        tarea.setFechaBorrado(fechaBorrado);

        // WHEN
        tareaRepository.save(tarea);
        entityManager.flush();
        entityManager.clear();

        // THEN
        Tarea tareaBD = tareaRepository.findById(tarea.getId()).orElse(null);
        assertThat(tareaBD).isNotNull();
        assertThat(tareaBD.getFechaBorrado()).isEqualTo(fechaBorrado);
    }
}