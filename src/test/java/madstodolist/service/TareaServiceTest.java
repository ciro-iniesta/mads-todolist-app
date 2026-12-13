package madstodolist.service;

import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import madstodolist.model.Equipo;
import madstodolist.model.EstadoTarea;
import madstodolist.model.Prioridad;
import madstodolist.model.Tarea;
import madstodolist.model.Usuario;
import madstodolist.repository.EquipoRepository;
import madstodolist.repository.TareaRepository;
import madstodolist.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

// Hemos eliminado todos los @Transactional de los tests
// y usado un script para limpiar la BD de test después de
// cada test
// https://dev.to/henrykeys/don-t-use-transactional-in-tests-40eb

@SpringBootTest
@Sql(scripts = "/clean-db.sql")
public class TareaServiceTest {

    @Autowired
    private UsuarioRepository usuarioRepository;
    @Autowired
    private TareaRepository tareaRepository;
    @Autowired
    private EquipoRepository equipoRepository;

    @Autowired
    UsuarioService usuarioService;

    @Autowired
    TareaService tareaService;

    @Autowired
    EquipoService equipoService;

    @MockBean
    Clock clock;

    @Autowired
    private EstadisticasService estadisticasService;

    @Autowired
    private SugerenciaService sugerenciaService;

    private static final LocalDate HOY = LocalDate.of(2026, 12, 9);

    @BeforeEach
    public void fijarReloj() {
        fijarFecha(HOY);
    }

    private void fijarFecha(LocalDate fecha) {
        ZoneId zona = ZoneId.of("Europe/Madrid");
        when(clock.getZone()).thenReturn(zona);
        when(clock.instant()).thenReturn(fecha.atStartOfDay(zona).toInstant());
    }

    // Método para inicializar los datos de prueba en la BD
    // Devuelve un mapa con los identificadores del usuario y de la primera tarea
    // añadida
    Map<String, Long> addUsuarioTareasBD() {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("user@ua");
        usuario.setPassword("123");

        // Añadimos un usuario a la base de datos
        UsuarioData usuarioNuevo = usuarioService.registrar(usuario);

        // Y añadimos dos tareas asociadas a ese usuario
        TareaData tarea1 = tareaService.nuevaTareaUsuario(usuarioNuevo.getId(), "Lavar coche");
        tareaService.nuevaTareaUsuario(usuarioNuevo.getId(), "Renovar DNI");

        // Devolvemos los ids del usuario y de la primera tarea añadida
        Map<String, Long> ids = new HashMap<>();
        ids.put("usuarioId", usuarioNuevo.getId());
        ids.put("tareaId", tarea1.getId());
        return ids;
    }

    private Long registrarUsuario(String email) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setPassword("123");
        return usuarioService.registrar(usuario).getId();
    }

    private Map<String, Long> equipoConDosMiembrosYTarea() {
        Long anaId = registrarUsuario("ana@ua");
        Long luisId = registrarUsuario("luis@ua");
        Long equipoId = equipoService.crearEquipo("Proyecto P1").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        equipoService.añadirUsuarioAEquipo(equipoId, luisId);
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, anaId, "Preparar la demo").getId();

        Map<String, Long> ids = new HashMap<>();
        ids.put("anaId", anaId);
        ids.put("luisId", luisId);
        ids.put("equipoId", equipoId);
        ids.put("tareaId", tareaId);
        return ids;
    }

    @Test
    public void posponerTareaGuardaFechaProgramadaYConservaPlazo() {
        Long usuario = addUsuarioTareasBD().get("usuarioId");
        LocalDate plazo = HOY.plusDays(7);
        LocalDate fechaElegida = HOY.plusDays(3);
        TareaData tarea = tareaService.nuevaTareaUsuario(usuario, "Entregar práctica", plazo, Prioridad.ALTA);

        tareaService.posponerTarea(usuario, tarea.getId(), fechaElegida);

        TareaData guardada = tareaService.findById(tarea.getId());
        assertThat(guardada.getFechaMiDia()).isEqualTo(fechaElegida);
        assertThat(guardada.getFechaLimite()).isEqualTo(plazo);
    }

    @Test
    public void totalPrevistoSumaSoloPendientesSeleccionadasDeHoy() {
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuario = ids.get("usuarioId");
        Long leer = tareaService.nuevaTareaUsuario(usuario, "Leer", null, null, 90).getId();
        Long estudiar = tareaService.nuevaTareaUsuario(usuario, "Estudiar", null, null, 45).getId();
        tareaService.añadirAMiDia(usuario, ids.get("tareaId"));
        assertThat(tareaService.totalPrevistoMiDia(usuario)).isZero();
        tareaService.añadirAMiDia(usuario, leer);
        tareaService.añadirAMiDia(usuario, estudiar);
        assertThat(tareaService.totalPrevistoMiDia(usuario)).isEqualTo(135);
        tareaService.quitarDeMiDia(usuario, estudiar);
        assertThat(tareaService.totalPrevistoMiDia(usuario)).isEqualTo(90);
        tareaService.completaTarea(usuario, leer);
        assertThat(tareaService.totalPrevistoMiDia(usuario)).isZero();
        tareaService.añadirAMiDia(usuario, estudiar);
        fijarFecha(HOY.plusDays(1));
        assertThat(tareaService.totalPrevistoMiDia(usuario)).isZero();
    }

    @Test
    public void estimacionFueraDeRangoNoModificaTareas() {
        Map<String, Long> ids = addUsuarioTareasBD();
        for (int minutos : new int[] { -1, 0, 1441 }) {
            assertThatThrownBy(() -> tareaService.nuevaTareaUsuario(ids.get("usuarioId"), "Nueva", null, null, minutos))
                    .isInstanceOf(TareaServiceException.class);
            assertThatThrownBy(() -> tareaService.modificaTarea(ids.get("tareaId"), "Cambio", null, null, minutos))
                    .isInstanceOf(TareaServiceException.class);
        }
        assertThat(tareaService.allTareasUsuario(ids.get("usuarioId"))).hasSize(2);
        assertThat(tareaService.findById(ids.get("tareaId")).getTitulo()).isEqualTo("Lavar coche");
    }

    @Test
    public void crearEditarYBorrarEstimacion() {
        Long usuario = addUsuarioTareasBD().get("usuarioId");
        TareaData tarea = tareaService.nuevaTareaUsuario(usuario, "Estudiar", null, null, 1);
        assertThat(tarea.getTiempoEstimado()).isEqualTo(1);
        tareaService.modificaTarea(tarea.getId(), "Leer", null, null, 1440);
        tareaService.modificaTarea(tarea.getId(), "Leer más", null, null);
        assertThat(tareaService.findById(tarea.getId()).getTiempoEstimado()).isEqualTo(1440);
        tareaService.modificaTarea(tarea.getId(), "Leer", null, null, null);
        assertThat(tareaService.findById(tarea.getId()).getTiempoEstimado()).isNull();
    }

    @Test
    public void testNuevaTareaUsuario() {
        // GIVEN
        // Un usuario en la BD

        Long usuarioId = addUsuarioTareasBD().get("usuarioId");

        // WHEN
        // creamos una nueva tarea asociada al usuario,
        TareaData nuevaTarea = tareaService.nuevaTareaUsuario(usuarioId, "Práctica 1 de MADS");

        // THEN
        // al recuperar la lista de tareas del usuario, la nueva tarea
        // está en la lista de tareas del usuario.

        List<TareaData> tareas = tareaService.allTareasUsuario(usuarioId);

        assertThat(tareas).hasSize(3);
        assertThat(tareas).contains(nuevaTarea);
    }

    @Test
    public void testBuscarTarea() {
        // GIVEN
        // Una tarea en la BD

        Long tareaId = addUsuarioTareasBD().get("tareaId");

        // WHEN
        // recuperamos una tarea de la base de datos a partir de su ID,

        TareaData lavarCoche = tareaService.findById(tareaId);

        // THEN
        // los datos de la tarea recuperada son correctos.

        assertThat(lavarCoche).isNotNull();
        assertThat(lavarCoche.getTitulo()).isEqualTo("Lavar coche");
    }

    @Test
    public void buscarTareasPorTituloFiltraParcialSinDistinguirMayusculas() {
        // GIVEN: usuario con "Lavar coche" y "Renovar DNI"
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");

        // WHEN: buscamos "lAV" (coincidencia parcial)
        List<TareaData> resultado = tareaService.buscarTareasUsuario(usuarioId, "lAV");

        // THEN: solo aparece "Lavar coche"
        assertThat(resultado)
                .extracting(TareaData::getTitulo)
                .containsExactly("Lavar coche");
    }

    @Test
    public void testModificarTarea() {
        // GIVEN
        // Un usuario y una tarea en la BD

        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");

        // WHEN
        // modificamos la tarea correspondiente al identificador,

        tareaService.modificaTarea(tareaId, "Limpiar los cristales del coche");

        // THEN
        // al buscar por el identificador en la base de datos se devuelve la tarea
        // modificada

        TareaData tareaBD = tareaService.findById(tareaId);
        assertThat(tareaBD.getTitulo()).isEqualTo("Limpiar los cristales del coche");

        // y el usuario tiene también esa tarea modificada.
        List<TareaData> tareas = tareaService.allTareasUsuario(usuarioId);
        assertThat(tareas).contains(tareaBD);
    }

    @Test
    public void testBorrarTarea() {
        // GIVEN
        // Un usuario y una tarea en la BD

        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");

        // WHEN
        // borramos la tarea correspondiente al identificador,

        tareaService.borraTarea(tareaId);

        // THEN
        // la tarea queda marcada con fechaBorrado y ya no aparece en las tareas del
        // usuario.

        TareaData borrada = tareaService.findById(tareaId);
        assertThat(borrada).isNotNull();
        assertThat(borrada.getFechaBorrado()).isNotNull();

        List<TareaData> tareas = tareaService.allTareasUsuario(usuarioId);
        assertThat(tareas).hasSize(1);
    }

    @Test
    public void asignarEtiquetaATarea() {

        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");

        assertThat(tareaService.usuarioContieneTarea(usuarioId, tareaId)).isTrue();
    }

    @Test
    public void testCompletarTarea() {

        // GIVEN
        // Un usuario y una tarea en la BD

        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");

        // WHEN
        // completamos la tarea correspondiente al identificador,

        tareaService.completaTarea(usuarioId, tareaId);

        // THEN
        // al buscar por el identificador en la base de datos se devuelve la tarea
        // completada

        TareaData tareaBD = tareaService.findById(tareaId);
        assertThat(tareaBD.isCompletada()).isTrue();

    }

    @Test
    public void testReabrirTarea() {

        // GIVEN
        // Un usuario y una tarea en la BD

        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");
        tareaService.completaTarea(usuarioId, tareaId);
        TareaData tareaBD = tareaService.findById(tareaId);
        assertThat(tareaBD.isCompletada()).isTrue();

        // WHEN
        // reabrimos la tarea correspondiente al identificador,

        tareaService.reabreTarea(usuarioId, tareaId);

        // THEN
        // al buscar por el identificador en la base de datos se devuelve la tarea
        // reabierta

        TareaData tareaBDReabierta = tareaService.findById(tareaId);
        assertThat(tareaBDReabierta.isCompletada()).isFalse();
    }

    @Test
    public void testCompletarTareaDeOtroUsuario() {

        // GIVEN
        // Un usuario y una tarea en la BD

        Map<String, Long> ids = addUsuarioTareasBD();
        Long tareaId = ids.get("tareaId");

        UsuarioData otroUsuario = new UsuarioData();
        otroUsuario.setEmail("otro@ua");
        otroUsuario.setPassword("123");
        UsuarioData usuarioNuevo = usuarioService.registrar(otroUsuario);
        Long otroUsuarioId = usuarioNuevo.getId();

        // WHEN
        // intentamos completar la tarea correspondiente al identificador con otro
        // usuario,

        assertThatThrownBy(() -> tareaService.completaTarea(otroUsuarioId, tareaId))
                .isInstanceOf(TareaServiceException.class)
                .hasMessage("La tarea no pertenece al usuario");
        assertThat(tareaService.findById(tareaId).isCompletada()).isFalse();
    }

    @Test
    public void testReabrirTareaDeOtroUsuario() {

        // GIVEN
        // Un usuario y una tarea en la BD

        Map<String, Long> ids = addUsuarioTareasBD();
        Long tareaId = ids.get("tareaId");
        Long usuarioId = ids.get("usuarioId");
        tareaService.completaTarea(usuarioId, tareaId);
        TareaData tareaBD = tareaService.findById(tareaId);
        assertThat(tareaBD.isCompletada()).isTrue();

        UsuarioData otroUsuario = new UsuarioData();
        otroUsuario.setEmail("otro@ua");
        otroUsuario.setPassword("123");
        UsuarioData usuarioNuevo = usuarioService.registrar(otroUsuario);
        Long otroUsuarioId = usuarioNuevo.getId();

        // WHEN
        // intentamos reabrir la tarea correspondiente al identificador con otro
        // usuario,

        assertThatThrownBy(() -> tareaService.reabreTarea(otroUsuarioId, tareaId))
                .isInstanceOf(TareaServiceException.class)
                .hasMessage("La tarea no pertenece al usuario");
        assertThat(tareaService.findById(tareaId).isCompletada()).isTrue();
    }

    //
    // 019 · Fecha límite y prioridad
    //

    @Test
    public void nuevaTareaConFechaLimiteYPrioridad() {
        // GIVEN
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");

        // WHEN
        TareaData tarea = tareaService.nuevaTareaUsuario(usuarioId, "Entregar práctica 5",
                LocalDate.of(2026, 12, 13), Prioridad.ALTA);

        // THEN
        TareaData tareaBD = tareaService.findById(tarea.getId());
        assertThat(tareaBD.getFechaLimite()).isEqualTo(LocalDate.of(2026, 12, 13));
        assertThat(tareaBD.getPrioridad()).isEqualTo(Prioridad.ALTA);
    }

    @Test
    public void nuevaTareaSinFechaNiPrioridadSeGuardaSinFechaYConPrioridadMedia() {
        // GIVEN
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");

        // WHEN
        TareaData tarea = tareaService.nuevaTareaUsuario(usuarioId, "Leer apuntes", null, null);

        // THEN
        TareaData tareaBD = tareaService.findById(tarea.getId());
        assertThat(tareaBD.getFechaLimite()).isNull();
        assertThat(tareaBD.getPrioridad()).isEqualTo(Prioridad.MEDIA);
    }

    @Test
    public void modificarTareaCambiaFechaLimiteYPrioridad() {
        // GIVEN
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        TareaData tarea = tareaService.nuevaTareaUsuario(usuarioId, "Entregar práctica 5",
                LocalDate.of(2026, 12, 13), Prioridad.ALTA);

        // WHEN
        tareaService.modificaTarea(tarea.getId(), "Entregar práctica 5",
                LocalDate.of(2026, 12, 20), Prioridad.BAJA);

        // THEN
        TareaData tareaBD = tareaService.findById(tarea.getId());
        assertThat(tareaBD.getFechaLimite()).isEqualTo(LocalDate.of(2026, 12, 20));
        assertThat(tareaBD.getPrioridad()).isEqualTo(Prioridad.BAJA);
    }

    @Test
    public void modificarTareaPuedeQuitarLaFechaLimite() {
        // GIVEN
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        TareaData tarea = tareaService.nuevaTareaUsuario(usuarioId, "Entregar práctica 5",
                LocalDate.of(2026, 12, 13), Prioridad.ALTA);

        // WHEN
        tareaService.modificaTarea(tarea.getId(), "Entregar práctica 5", null, Prioridad.ALTA);

        // THEN
        assertThat(tareaService.findById(tarea.getId()).getFechaLimite()).isNull();
    }

    @Test
    public void nuevaTareaEquipo() {
        // GIVEN: un usuario que es miembro de un equipo
        Long usuarioId = registrarUsuario("ana@ua.es");
        Long equipoId = equipoService.crearEquipo("Proyecto MADS").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, usuarioId);

        // WHEN: crea una tarea dentro del equipo
        TareaData tarea = tareaService.nuevaTareaEquipo(equipoId, usuarioId, "Preparar entrega");

        // THEN: la tarea guarda título, creador y equipo
        assertThat(tarea).isNotNull();
        assertThat(tarea.getTitulo()).isEqualTo("Preparar entrega");
        assertThat(tarea.getUsuarioId()).isEqualTo(usuarioId);
        assertThat(tarea.getEquipoId()).isEqualTo(equipoId);
    }

    @Test
    public void nuevaTareaEquipoRechazaTituloVacio() {
        // GIVEN: un usuario que pertenece a un equipo
        Long usuarioId = registrarUsuario("miembro@ua");
        Long equipoId = equipoService.crearEquipo("Proyecto MADS").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, usuarioId);

        // WHEN / THEN: falla si el título solo tiene espacios
        assertThatThrownBy(() -> tareaService.nuevaTareaEquipo(equipoId, usuarioId, "   "))
                .isInstanceOf(TareaServiceException.class);
    }

    @Test
    public void nuevaTareaEquipoRechazaEquipoInexistente() {
        // GIVEN: un usuario registrado
        Long usuarioId = registrarUsuario("usuario@ua");

        // WHEN / THEN: falla si el equipo no existe
        assertThatThrownBy(() -> tareaService.nuevaTareaEquipo(999999L, usuarioId, "Tarea válida"))
                .isInstanceOf(TareaServiceException.class);
    }

    @Test
    public void nuevaTareaEquipoRechazaUsuarioInexistente() {
        // GIVEN: un equipo
        Long equipoId = equipoService.crearEquipo("Proyecto MADS").getId();

        // WHEN / THEN: falla si el usuario no existe
        assertThatThrownBy(() -> tareaService.nuevaTareaEquipo(equipoId, 999999L, "Tarea válida"))
                .isInstanceOf(TareaServiceException.class);
    }

    @Test
    public void nuevaTareaEquipoRechazaUsuarioNoMiembro() {
        // GIVEN: un usuario y un equipo al que NO pertenece
        Long usuarioId = registrarUsuario("no-miembro@ua");
        Long equipoId = equipoService.crearEquipo("Equipo ajeno").getId();

        // WHEN / THEN: falla porque no es miembro
        assertThatThrownBy(() -> tareaService.nuevaTareaEquipo(equipoId, usuarioId, "Tarea válida"))
                .isInstanceOf(TareaServiceException.class);
    }

    @Test
    public void allTareasEquipoDevuelveLasTareasDelEquipoOrdenadas() {
        // GIVEN: un equipo con dos miembros y dos tareas de equipo
        Long anaId = registrarUsuario("ana@ua");
        Long luisId = registrarUsuario("luis@ua");
        Long equipoId = equipoService.crearEquipo("Proyecto P1").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        equipoService.añadirUsuarioAEquipo(equipoId, luisId);
        TareaData tarea1 = tareaService.nuevaTareaEquipo(equipoId, anaId, "Preparar la demo");
        TareaData tarea2 = tareaService.nuevaTareaEquipo(equipoId, luisId, "Revisar la memoria");

        // WHEN: un miembro lista las tareas del equipo
        List<TareaData> tareas = tareaService.allTareasEquipo(equipoId, luisId);

        // THEN: ve las dos, ordenadas por id
        assertThat(tareas).containsExactly(tarea1, tarea2);
    }

    @Test
    public void allTareasEquipoRechazaAUnUsuarioQueNoEsMiembro() {
        // GIVEN: un equipo con una tarea y un usuario que no pertenece a él
        Long anaId = registrarUsuario("ana@ua");
        Long noMiembroId = registrarUsuario("noMiembro@ua");
        Long equipoId = equipoService.crearEquipo("Proyecto P1").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        tareaService.nuevaTareaEquipo(equipoId, anaId, "Preparar la demo");

        // WHEN / THEN: no puede listar las tareas del equipo
        assertThatThrownBy(() -> tareaService.allTareasEquipo(equipoId, noMiembroId))
                .isInstanceOf(TareaServiceException.class);
    }

    @Test
    public void allTareasUsuarioNoIncluyeLasTareasDeEquipo() {
        // GIVEN: un usuario con una tarea personal y una tarea de equipo
        Long usuarioId = registrarUsuario("ana@ua");
        Long equipoId = equipoService.crearEquipo("Proyecto MADS").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, usuarioId);
        TareaData personal = tareaService.nuevaTareaUsuario(usuarioId, "Lavar coche");
        tareaService.nuevaTareaEquipo(equipoId, usuarioId, "Preparar entrega");

        // WHEN: pedimos sus tareas personales
        List<TareaData> tareas = tareaService.allTareasUsuario(usuarioId);

        // THEN: solo aparece la personal
        assertThat(tareas).containsExactly(personal);
    }

    @Test
    public void buscarTareasUsuarioNoDevuelveTareasDeEquipo() {
        // GIVEN: una tarea de equipo creada por el usuario
        Long usuarioId = registrarUsuario("ana@ua");
        Long equipoId = equipoService.crearEquipo("Proyecto MADS").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, usuarioId);
        tareaService.nuevaTareaEquipo(equipoId, usuarioId, "Preparar entrega");

        // WHEN / THEN: la búsqueda personal no la encuentra
        assertThat(tareaService.buscarTareasUsuario(usuarioId, "Preparar")).isEmpty();
    }

    @Test
    public void completarYReabrirTareaDeEquipo() {
        // GIVEN: un usuario miembro de un equipo y una tarea creada en ese equipo
        Long usuarioId = registrarUsuario("ana@ua");
        Long equipoId = equipoService.crearEquipo("Proyecto MADS").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, usuarioId);
        TareaData tarea = tareaService.nuevaTareaEquipo(equipoId, usuarioId, "Preparar entrega");

        // WHEN: completamos reutilizando completaTarea
        tareaService.completaTarea(usuarioId, tarea.getId());

        // THEN: aparece completada y mantiene su equipoId
        TareaData tareaCompletada = tareaService.findById(tarea.getId());
        assertThat(tareaCompletada.isCompletada()).isTrue();
        assertThat(tareaCompletada.getEquipoId()).isEqualTo(equipoId);

        // WHEN: reabrimos reutilizando reabreTarea
        tareaService.reabreTarea(usuarioId, tarea.getId());

        // THEN: vuelve a estar pendiente y conserva su equipoId
        TareaData tareaReabierta = tareaService.findById(tarea.getId());
        assertThat(tareaReabierta.isCompletada()).isFalse();
        assertThat(tareaReabierta.getEquipoId()).isEqualTo(equipoId);
    }

    @Test
    public void modificarTareaDeEquipoActualizaTituloYConservaEquipo() {
        // GIVEN: un miembro en un equipo con una tarea creada
        Long usuarioId = registrarUsuario("ana@ua");
        Long equipoId = equipoService.crearEquipo("Proyecto MADS").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, usuarioId);
        TareaData tarea = tareaService.nuevaTareaEquipo(equipoId, usuarioId, "Borrador inicial");

        // WHEN: modificamos reutilizando modificaTarea
        tareaService.modificaTarea(tarea.getId(), "Título final");

        // THEN: se actualiza el título y mantiene el equipoId
        TareaData tareaBD = tareaService.findById(tarea.getId());
        assertThat(tareaBD.getTitulo()).isEqualTo("Título final");
        assertThat(tareaBD.getEquipoId()).isEqualTo(equipoId);
    }

    @Test
    public void borrarTareaDeEquipoLaEliminaDelEquipo() {
        // GIVEN: un miembro en un equipo con una tarea creada
        Long usuarioId = registrarUsuario("ana@ua");
        Long equipoId = equipoService.crearEquipo("Proyecto MADS").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, usuarioId);
        TareaData tarea = tareaService.nuevaTareaEquipo(equipoId, usuarioId, "Tarea temporal");

        // WHEN: borramos reutilizando borraTarea
        tareaService.borraTarea(tarea.getId());

        // THEN: queda marcada como borrada y ya no aparece en las tareas del equipo
        TareaData borrada = tareaService.findById(tarea.getId());
        assertThat(borrada).isNotNull();
        assertThat(borrada.getFechaBorrado()).isNotNull();
        assertThat(tareaService.allTareasEquipo(equipoId, usuarioId)).isEmpty();
    }

    @Test
    public void recuperarTareaIncluyendoFechaMiDia() {
        // GIVEN
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        TareaData tarea = tareaService.nuevaTareaUsuario(usuarioId, "Entregar práctica 5",
                LocalDate.of(2026, 12, 13), Prioridad.ALTA);
        Tarea tareaEntidad = tareaRepository.findById(tarea.getId()).orElse(null);
        assertThat(tareaEntidad).isNotNull();
        tareaEntidad.setFechaMiDia(LocalDate.of(2026, 12, 8));
        tareaRepository.save(tareaEntidad);

        // WHEN
        TareaData tareaBD = tareaService.findById(tarea.getId());

        // THEN
        assertThat(tareaBD.getFechaMiDia()).isEqualTo(LocalDate.of(2026, 12, 8));
    }

    @Test
    public void añadirTareaPropiaAMiDia() {

        // GIVEN
        // Un usuario y una tarea en la BD

        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");

        // WHEN
        // Añadir tarea a "MiDia" correspondiente al identificador,

        tareaService.añadirAMiDia(usuarioId, tareaId);

        // THEN
        // Recuperar fecha MiDia de la tarea y comprobar que es igual a la fecha actual

        TareaData tareaBD = tareaService.findById(tareaId);
        assertThat(tareaBD.getFechaMiDia()).isEqualTo(HOY);

    }

    @Test
    public void añadirTareaAjenaAMiDiaLanzaExcepcion() {

        // GIVEN
        // Un usuario y una tarea en la BD

        Map<String, Long> ids = addUsuarioTareasBD();
        Long tareaId = ids.get("tareaId");

        UsuarioData otroUsuario = new UsuarioData();
        otroUsuario.setEmail("otro@ua");
        otroUsuario.setPassword("123");
        UsuarioData usuarioNuevo = usuarioService.registrar(otroUsuario);
        Long otroUsuarioId = usuarioNuevo.getId();

        // WHEN
        // intentamos añadir la tarea correspondiente al identificador con otro usuario,

        assertThatThrownBy(() -> tareaService.añadirAMiDia(otroUsuarioId, tareaId))
                .isInstanceOf(TareaServiceException.class)
                .hasMessage("La tarea no pertenece al usuario");
        assertThat(tareaService.findById(tareaId).getFechaMiDia()).isNull();
    }

    @Test
    public void añadirTareaCompletadaAMiDiaLanzaExcepcion() {

        // GIVEN
        // Un usuario y una tarea en la BD

        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");

        // Completamos la tarea
        tareaService.completaTarea(usuarioId, tareaId);

        // WHEN
        // intentamos añadir la tarea correspondiente al identificador a "MiDia",

        assertThatThrownBy(() -> tareaService.añadirAMiDia(usuarioId, tareaId))
                .isInstanceOf(TareaServiceException.class)
                .hasMessage("No se puede añadir a MiDia una tarea completada");
        assertThat(tareaService.findById(tareaId).getFechaMiDia()).isNull();
        assertThat(tareaService.findById(tareaId).isCompletada()).isTrue();
    }

    @Test
    public void añadirTareaYaSeleccionadaAMiDiaLanzaExcepcion() {

        // GIVEN
        // Un usuario y una tarea en la BD

        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");

        // Añadimos la tarea a "MiDia"
        tareaService.añadirAMiDia(usuarioId, tareaId);
        LocalDate fechaSeleccionada = tareaService.findById(tareaId).getFechaMiDia();

        // WHEN
        // intentamos añadir la misma tarea correspondiente al identificador a "MiDia"
        // otra vez,

        assertThatThrownBy(() -> tareaService.añadirAMiDia(usuarioId, tareaId))
                .isInstanceOf(TareaServiceException.class)
                .hasMessage("La tarea ya está añadida a MiDia");
        assertThat(tareaService.findById(tareaId).getFechaMiDia()).isEqualTo(fechaSeleccionada);
    }

    @Test
    public void quitarTareaPropiaDeMiDia() {

        // GIVEN
        // Un usuario y una tarea en la BD

        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");

        // Añadimos la tarea a "MiDia"
        tareaService.añadirAMiDia(usuarioId, tareaId);
        LocalDate fechaSeleccionada = tareaService.findById(tareaId).getFechaMiDia();
        assertThat(fechaSeleccionada).isEqualTo(HOY);

        // WHEN
        // Quitamos la tarea de "MiDia"
        tareaService.quitarDeMiDia(usuarioId, tareaId);

        // THEN
        // Recuperar fecha MiDia de la tarea y comprobar que es null

        TareaData tareaBD = tareaService.findById(tareaId);
        assertThat(tareaBD).isNotNull();
        assertThat(tareaBD.getFechaMiDia()).isNull();
        assertThat(tareaService.allTareasUsuario(usuarioId)).contains(tareaBD);
    }

    @Test
    public void quitarTareaAjenaDeMiDiaLanzaExcepcion() {

        // GIVEN
        // Un usuario y una tarea en la BD

        Map<String, Long> ids = addUsuarioTareasBD();
        Long tareaId = ids.get("tareaId");
        Long usuarioId = ids.get("usuarioId");
        tareaService.añadirAMiDia(usuarioId, tareaId);
        LocalDate fechaSeleccionada = tareaService.findById(tareaId).getFechaMiDia();

        UsuarioData otroUsuario = new UsuarioData();
        otroUsuario.setEmail("otro@ua");
        otroUsuario.setPassword("123");
        UsuarioData usuarioNuevo = usuarioService.registrar(otroUsuario);
        Long otroUsuarioId = usuarioNuevo.getId();

        // WHEN
        // intentamos quitar la tarea correspondiente al identificador con otro usuario,

        assertThatThrownBy(() -> tareaService.quitarDeMiDia(otroUsuarioId, tareaId))
                .isInstanceOf(TareaServiceException.class)
                .hasMessage("La tarea no pertenece al usuario");
        assertThat(tareaService.findById(tareaId).getFechaMiDia()).isEqualTo(fechaSeleccionada);

    }

    @Test
    public void listarMiDiaVacioSinSelecciones() {

        // GIVEN
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");

        // WHEN / THEN
        assertThat(tareaService.tareasMiDia(usuarioId)).isEmpty();

    }

    @Test
    public void listarMiDiaExcluyeTareasDeOtroUsuario() {

        // GIVEN
        Map<String, Long> ids = addUsuarioTareasBD();
        tareaService.añadirAMiDia(ids.get("usuarioId"), ids.get("tareaId"));
        UsuarioData otro = new UsuarioData();
        otro.setEmail("otro-dia@ua");
        otro.setPassword("123");
        Long otroId = usuarioService.registrar(otro).getId();
        TareaData tareaAjena = tareaService.nuevaTareaUsuario(otroId, "Tarea ajena");
        tareaService.añadirAMiDia(otroId, tareaAjena.getId());

        // WHEN / THEN
        assertThat(tareaService.tareasMiDia(ids.get("usuarioId")))
                .extracting(TareaData::getId).containsExactly(ids.get("tareaId"));
        assertThat(tareaService.tareasMiDia(otroId))
                .extracting(TareaData::getId).containsExactly(tareaAjena.getId());

    }

    @Test
    public void listarMiDiaConservaCompletadasDeHoy() {

        // GIVEN
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");
        tareaService.añadirAMiDia(usuarioId, tareaId);

        // WHEN
        tareaService.completaTarea(usuarioId, tareaId);

        // THEN
        List<TareaData> tareas = tareaService.tareasMiDia(usuarioId);
        assertThat(tareas).extracting(TareaData::getId).containsExactly(tareaId);
        assertThat(tareas.get(0).isCompletada()).isTrue();
        assertThat(tareas.get(0).getFechaMiDia()).isEqualTo(HOY);

    }

    @Test
    public void alCambiarDeDiaNoAparecenPendientesNiCompletadasDeAyer() {

        // GIVEN
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long pendienteId = ids.get("tareaId");
        TareaData completada = tareaService.nuevaTareaUsuario(usuarioId, "Terminar informe");
        tareaService.añadirAMiDia(usuarioId, pendienteId);
        tareaService.añadirAMiDia(usuarioId, completada.getId());
        tareaService.completaTarea(usuarioId, completada.getId());
        assertThat(tareaService.tareasMiDia(usuarioId)).hasSize(2);

        // WHEN
        fijarFecha(HOY.plusDays(1));

        // THEN
        assertThat(tareaService.tareasMiDia(usuarioId)).isEmpty();
        assertThat(tareaService.findById(pendienteId).getFechaMiDia()).isEqualTo(HOY);
        assertThat(tareaService.findById(pendienteId).isCompletada()).isFalse();
        assertThat(tareaService.findById(completada.getId()).isCompletada()).isTrue();
        assertThat(tareaService.allTareasUsuario(usuarioId)).hasSize(3);

    }

    @Test
    public void volverASeleccionarPendienteDeAyer() {

        // GIVEN
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");
        tareaService.añadirAMiDia(usuarioId, tareaId);
        fijarFecha(HOY.plusDays(1));

        // WHEN
        tareaService.añadirAMiDia(usuarioId, tareaId);

        // THEN
        assertThat(tareaService.findById(tareaId).getFechaMiDia()).isEqualTo(HOY.plusDays(1));
        assertThat(tareaService.tareasMiDia(usuarioId))
                .extracting(TareaData::getId).containsExactly(tareaId);

    }

    @Test
    public void listarMiDiaExcluyeFechasFuturas() {

        // GIVEN
        Map<String, Long> ids = addUsuarioTareasBD();
        Tarea tarea = tareaRepository.findById(ids.get("tareaId")).orElse(null);
        assertThat(tarea).isNotNull();
        tarea.setFechaMiDia(HOY.plusDays(1));
        tareaRepository.save(tarea);

        // WHEN / THEN
        assertThat(tareaService.tareasMiDia(ids.get("usuarioId"))).isEmpty();

    }

    @Test
    public void quitarTareaCompletadaConservaSuEstado() {

        // GIVEN
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");
        tareaService.añadirAMiDia(usuarioId, tareaId);
        tareaService.completaTarea(usuarioId, tareaId);

        // WHEN
        tareaService.quitarDeMiDia(usuarioId, tareaId);

        // THEN
        TareaData tarea = tareaService.findById(tareaId);
        assertThat(tarea).isNotNull();
        assertThat(tarea.getFechaMiDia()).isNull();
        assertThat(tarea.isCompletada()).isTrue();
        assertThat(tareaService.tareasMiDia(usuarioId)).isEmpty();
        assertThat(tareaService.allTareasUsuario(usuarioId)).contains(tarea);

    }

    @Test
    public void seleccionarMiDiaConservaFechaLimite() {

        // GIVEN
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        LocalDate plazo = HOY.plusDays(5);
        TareaData tarea = tareaService.nuevaTareaUsuario(usuarioId, "Entregar informe",
                plazo, Prioridad.ALTA);

        // WHEN
        tareaService.añadirAMiDia(usuarioId, tarea.getId());

        // THEN
        TareaData guardada = tareaService.findById(tarea.getId());
        assertThat(guardada.getFechaMiDia()).isEqualTo(HOY);
        assertThat(guardada.getFechaLimite()).isEqualTo(plazo);
        assertThat(guardada.getPrioridad()).isEqualTo(Prioridad.ALTA);

    }

    @Test
    public void quitarDeMiDiaConservaFechaLimite() {

        // GIVEN
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        LocalDate plazo = HOY.plusDays(5);
        TareaData tarea = tareaService.nuevaTareaUsuario(usuarioId, "Entregar informe",
                plazo, Prioridad.ALTA);
        tareaService.añadirAMiDia(usuarioId, tarea.getId());

        // WHEN
        tareaService.quitarDeMiDia(usuarioId, tarea.getId());

        // THEN
        TareaData guardada = tareaService.findById(tarea.getId());
        assertThat(guardada.getFechaMiDia()).isNull();
        assertThat(guardada.getFechaLimite()).isEqualTo(plazo);
        assertThat(guardada.getPrioridad()).isEqualTo(Prioridad.ALTA);

    }

    @Test
    public void seleccionarYQuitarMiDiaConservaAusenciaDeFechaLimite() {

        // GIVEN
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");

        // WHEN / THEN
        tareaService.añadirAMiDia(usuarioId, tareaId);
        assertThat(tareaService.findById(tareaId).getFechaLimite()).isNull();
        tareaService.quitarDeMiDia(usuarioId, tareaId);
        assertThat(tareaService.findById(tareaId).getFechaLimite()).isNull();

    }

    @Test
    public void seleccionarTareaInexistenteLanzaExcepcion() {

        // GIVEN
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");

        // WHEN / THEN
        assertThatThrownBy(() -> tareaService.añadirAMiDia(usuarioId, -1L))
                .isInstanceOf(TareaServiceException.class)
                .hasMessage("No existe tarea o usuario id");
        assertThat(tareaService.allTareasUsuario(usuarioId)).hasSize(2);
        assertThat(tareaService.tareasMiDia(usuarioId)).isEmpty();

    }

    @Test
    public void seleccionarConUsuarioInexistenteNoModificaTarea() {

        // GIVEN
        Long tareaId = addUsuarioTareasBD().get("tareaId");

        // WHEN / THEN
        assertThatThrownBy(() -> tareaService.añadirAMiDia(-1L, tareaId))
                .isInstanceOf(TareaServiceException.class)
                .hasMessage("No existe tarea o usuario id");
        assertThat(tareaService.findById(tareaId).getFechaMiDia()).isNull();

    }

    @Test
    public void quitarTareaInexistenteLanzaExcepcion() {

        // GIVEN
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");

        // WHEN / THEN
        assertThatThrownBy(() -> tareaService.quitarDeMiDia(usuarioId, -1L))
                .isInstanceOf(TareaServiceException.class)
                .hasMessage("No existe tarea o usuario id");
        assertThat(tareaService.allTareasUsuario(usuarioId)).hasSize(2);

    }

    @Test
    public void quitarConUsuarioInexistenteConservaSeleccion() {

        // GIVEN
        Map<String, Long> ids = addUsuarioTareasBD();
        Long tareaId = ids.get("tareaId");
        tareaService.añadirAMiDia(ids.get("usuarioId"), tareaId);

        // WHEN / THEN
        assertThatThrownBy(() -> tareaService.quitarDeMiDia(-1L, tareaId))
                .isInstanceOf(TareaServiceException.class)
                .hasMessage("No existe tarea o usuario id");
        assertThat(tareaService.findById(tareaId).getFechaMiDia()).isEqualTo(HOY);

    }

    @Test
    public void listarMiDiaConUsuarioInexistenteLanzaExcepcion() {

        // GIVEN
        addUsuarioTareasBD();

        // WHEN / THEN
        assertThatThrownBy(() -> tareaService.tareasMiDia(-1L))
                .isInstanceOf(TareaServiceException.class)
                .hasMessageContaining("no existe");

    }

    @Test
    public void listarMiDiaIncluyeSoloTareasSeleccionadas() {
        // GIVEN
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");
        tareaService.añadirAMiDia(usuarioId, tareaId);

        // WHEN
        List<TareaData> tareas = tareaService.tareasMiDia(usuarioId);

        // THEN
        assertThat(tareas).extracting(TareaData::getId).containsExactly(tareaId);
    }
    //
    // 025 · Cambiar el estado desde el tablero Kanban
    //

    private Long registrarOtroUsuario() {
        UsuarioData otro = new UsuarioData();
        otro.setEmail("otro@ua");
        otro.setPassword("123");
        return usuarioService.registrar(otro).getId();
    }

    @Test
    public void cambiarEstadoDeTareaPropiaSeGuarda() {
        // GIVEN una tarea pendiente de un usuario
        Map<String, Long> ids = addUsuarioTareasBD();

        // WHEN la arrastra a "En curso"
        TareaData devuelta = tareaService.cambiarEstado(
                ids.get("usuarioId"), ids.get("tareaId"), EstadoTarea.EN_CURSO);

        // THEN se guarda (se mantiene al recargar) y sigue sin estar completada
        TareaData tareaBD = tareaService.findById(ids.get("tareaId"));
        assertThat(tareaBD.getEstado()).isEqualTo(EstadoTarea.EN_CURSO);
        assertThat(tareaBD.isCompletada()).isFalse();
        assertThat(devuelta.getEstado()).isEqualTo(EstadoTarea.EN_CURSO);
    }

    @Test
    public void moverUnaTareaAHechaLaCompleta() {
        // GIVEN una tarea pendiente
        Map<String, Long> ids = addUsuarioTareasBD();

        // WHEN se mueve a "Hecha"
        tareaService.cambiarEstado(ids.get("usuarioId"), ids.get("tareaId"), EstadoTarea.HECHA);

        // THEN cuenta como completada (en la vista de lista sale en "Completadas")
        assertThat(tareaService.findById(ids.get("tareaId")).isCompletada()).isTrue();
    }

    @Test
    public void sacarUnaTareaDeHechaLaReabre() {
        // GIVEN una tarea completada desde la lista
        Map<String, Long> ids = addUsuarioTareasBD();
        tareaService.completaTarea(ids.get("usuarioId"), ids.get("tareaId"));

        // WHEN se arrastra de "Hecha" a "En curso"
        tareaService.cambiarEstado(ids.get("usuarioId"), ids.get("tareaId"), EstadoTarea.EN_CURSO);

        // THEN queda reabierta y en curso
        TareaData tareaBD = tareaService.findById(ids.get("tareaId"));
        assertThat(tareaBD.isCompletada()).isFalse();
        assertThat(tareaBD.getEstado()).isEqualTo(EstadoTarea.EN_CURSO);
    }

    @Test
    public void completarDesdeLaListaLaPoneEnLaColumnaHecha() {
        // GIVEN una tarea pendiente
        Map<String, Long> ids = addUsuarioTareasBD();

        // WHEN se completa con el botón de la lista (como hasta ahora)
        tareaService.completaTarea(ids.get("usuarioId"), ids.get("tareaId"));

        // THEN en el tablero aparece en "Hecha"
        assertThat(tareaService.findById(ids.get("tareaId")).getEstado())
                .isEqualTo(EstadoTarea.HECHA);
    }

    @Test
    public void cambiarEstadoDeTareaAjenaLanzaExcepcionYNoLaCambia() {
        // GIVEN una tarea de un usuario y otro usuario distinto
        Map<String, Long> ids = addUsuarioTareasBD();
        Long otroUsuarioId = registrarOtroUsuario();

        // WHEN / THEN el otro usuario no puede moverla
        assertThatThrownBy(() -> tareaService.cambiarEstado(
                otroUsuarioId, ids.get("tareaId"), EstadoTarea.HECHA))
                .isInstanceOf(TareaServiceException.class)
                .hasMessage("La tarea no pertenece al usuario");
        assertThat(tareaService.findById(ids.get("tareaId")).getEstado())
                .isEqualTo(EstadoTarea.PENDIENTE);
    }

    @Test
    public void cambiarEstadoDeTareaInexistenteLanzaExcepcion() {
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");

        assertThatThrownBy(() -> tareaService.cambiarEstado(usuarioId, 999L, EstadoTarea.HECHA))
                .isInstanceOf(TareaServiceException.class);
    }

    //
    // 025 · Calendario: tareas de un mes
    //

    @Test
    public void tareasDelMesDevuelveSoloLasDeEseMesOrdenadasPorFecha() {
        // GIVEN tareas con fechas dentro y fuera de diciembre de 2026
        Long usuarioId = addUsuarioTareasBD().get("usuarioId"); // 2 tareas sin fecha
        tareaService.nuevaTareaUsuario(usuarioId, "Defensa MADS", LocalDate.of(2026, 12, 20), null);
        tareaService.nuevaTareaUsuario(usuarioId, "Entregar P5", LocalDate.of(2026, 12, 13), null);
        tareaService.nuevaTareaUsuario(usuarioId, "Examen noviembre", LocalDate.of(2026, 11, 30), null);
        tareaService.nuevaTareaUsuario(usuarioId, "Reyes", LocalDate.of(2027, 1, 6), null);

        // WHEN pedimos las de diciembre
        List<TareaData> tareas = tareaService.tareasDelMes(usuarioId, YearMonth.of(2026, 12));

        // THEN solo salen las dos de diciembre, de la más próxima a la más lejana
        assertThat(tareas).extracting(TareaData::getTitulo)
                .containsExactly("Entregar P5", "Defensa MADS");
    }

    @Test
    public void tareasDelMesIncluyeElPrimerYElUltimoDiaDelMes() {
        // GIVEN tareas justo en los bordes de febrero de 2028 (año bisiesto)
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        tareaService.nuevaTareaUsuario(usuarioId, "Día 1", LocalDate.of(2028, 2, 1), null);
        tareaService.nuevaTareaUsuario(usuarioId, "Día 29", LocalDate.of(2028, 2, 29), null);
        tareaService.nuevaTareaUsuario(usuarioId, "1 de marzo", LocalDate.of(2028, 3, 1), null);

        // WHEN
        List<TareaData> tareas = tareaService.tareasDelMes(usuarioId, YearMonth.of(2028, 2));

        // THEN los dos bordes entran y el día siguiente no
        assertThat(tareas).extracting(TareaData::getTitulo)
                .containsExactly("Día 1", "Día 29");
    }

    @Test
    public void tareasDelMesNoIncluyeTareasSinFechaLimite() {
        // GIVEN un usuario con tareas sin fecha
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");

        // WHEN / THEN el calendario no muestra ninguna (COS C4)
        assertThat(tareaService.tareasDelMes(usuarioId, YearMonth.of(2026, 12))).isEmpty();
    }

    @Test
    public void tareasDelMesIncluyeLasCompletadasConSuEstado() {
        // GIVEN una tarea completada con fecha en diciembre
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        TareaData tarea = tareaService.nuevaTareaUsuario(
                usuarioId, "Entregar P4", LocalDate.of(2026, 12, 1), null);
        tareaService.completaTarea(usuarioId, tarea.getId());

        // WHEN
        List<TareaData> tareas = tareaService.tareasDelMes(usuarioId, YearMonth.of(2026, 12));

        // THEN aparece, y sabemos que está completada para pintarla tachada (COS C3)
        assertThat(tareas).hasSize(1);
        assertThat(tareas.get(0).isCompletada()).isTrue();
    }

    @Test
    public void tareasDelMesNoIncluyeTareasDeOtroUsuario() {
        // GIVEN una tarea con fecha de otro usuario
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        Long otroId = registrarOtroUsuario();
        tareaService.nuevaTareaUsuario(otroId, "Tarea ajena", LocalDate.of(2026, 12, 13), null);

        // WHEN / THEN
        assertThat(tareaService.tareasDelMes(usuarioId, YearMonth.of(2026, 12))).isEmpty();
    }

    @Test
    public void tareasDelMesDeUsuarioInexistenteLanzaExcepcion() {
        assertThatThrownBy(() -> tareaService.tareasDelMes(999L, YearMonth.of(2026, 12)))
                .isInstanceOf(TareaServiceException.class);
    }

    @Test
    public void posponerTareaSinPlazoConservaFechaLimiteNula() {
        // GIVEN un usuario con una tarea sin fecha límite
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        LocalDate fechaElegida = HOY.plusDays(3);
        TareaData tarea = tareaService.nuevaTareaUsuario(usuarioId, "Tarea", null, null);

        // WHEN posponemos la tarea
        tareaService.posponerTarea(usuarioId, tarea.getId(), fechaElegida);

        // THEN sigue sin tener fecha límite
        TareaData tareaBD = tareaService.findById(tarea.getId());
        assertThat(tareaBD.getFechaMiDia()).isEqualTo(fechaElegida);
        assertThat(tareaBD.getFechaLimite()).isNull();
    }

    @Test
    public void posponerAMañanaTrasladaLaTareaYSusMinutos() {
        // GIVEN un usuario con una tarea con fecha límite y hora
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        TareaData tarea = tareaService.nuevaTareaUsuario(usuarioId, "Tarea", null, null, 45);
        tareaService.añadirAMiDia(usuarioId, tarea.getId());

        // WHEN posponemos la tarea a mañana
        tareaService.posponerTarea(usuarioId, tarea.getId());

        // THEN la fecha se traslada a mañana y conserva los minutos
        TareaData tareaBD = tareaService.findById(tarea.getId());
        assertThat(tareaBD.getFechaMiDia()).isEqualTo(HOY.plusDays(1));
        assertThat(tareaService.tareasMiDia(usuarioId)).isEmpty();
        assertThat(tareaService.totalPrevistoMiDia(usuarioId)).isEqualTo(0);
        // WHEN adelantamos el reloj a mañana
        fijarFecha(HOY.plusDays(1));

        // THEN
        assertThat(tareaService.tareasMiDia(usuarioId)).extracting(TareaData::getId).containsExactly(tarea.getId());
        assertThat(tareaService.totalPrevistoMiDia(usuarioId)).isEqualTo(45);
    }

    @Test
    public void posponerTareaRechazaAyerYConservaFechas() {

        // GIVEN
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        TareaData tarea = tareaService.nuevaTareaUsuario(usuarioId, "Tarea", HOY.plusDays(7), null);
        LocalDate fechaElegida = HOY.plusDays(3);
        tareaService.posponerTarea(usuarioId, tarea.getId(), fechaElegida);

        // WHEN - THEN
        TareaServiceException exception = assertThrows(TareaServiceException.class,
                () -> tareaService.posponerTarea(usuarioId, tarea.getId(), HOY.minusDays(1)));
        TareaData tareaBD = tareaService.findById(tarea.getId());
        assertThat(tareaBD.getFechaMiDia()).isEqualTo(fechaElegida);
        assertThat(tareaBD.getFechaLimite()).isEqualTo(HOY.plusDays(7));
        assertThat(exception.getMessage()).isEqualTo("No se puede posponer a una fecha pasada");
    }

    @Test
    public void posponerTareaRechazaFechaVacia() {

        // GIVEN
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        TareaData tarea = tareaService.nuevaTareaUsuario(usuarioId, "Tarea", HOY.plusDays(7), null);
        tareaService.posponerTarea(usuarioId, tarea.getId(), HOY.plusDays(3));

        // WHEN - THEN
        TareaServiceException exception = assertThrows(TareaServiceException.class,
                () -> tareaService.posponerTarea(usuarioId, tarea.getId(), null));
        TareaData tareaBD = tareaService.findById(tarea.getId());
        assertThat(tareaBD.getFechaMiDia()).isEqualTo(HOY.plusDays(3));
        assertThat(tareaBD.getFechaLimite()).isEqualTo(HOY.plusDays(7));
        assertThat(exception.getMessage()).isEqualTo("La fecha programada no puede ser nula");

    }

    @Test
    public void posponerTareaParaHoySustituyeLaFechaProgramada() {
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        LocalDate plazo = HOY.plusDays(7);
        TareaData tarea = tareaService.nuevaTareaUsuario(usuarioId, "Entregar práctica", plazo, null);
        tareaService.posponerTarea(usuarioId, tarea.getId(), HOY.plusDays(3));

        tareaService.posponerTarea(usuarioId, tarea.getId(), HOY);

        TareaData guardada = tareaService.findById(tarea.getId());
        assertThat(guardada.getFechaMiDia()).isEqualTo(HOY);
        assertThat(guardada.getFechaLimite()).isEqualTo(plazo);
    }

    @Test
    public void posponerTareaRechazaCompletadaYConservaFechas() {
        Long usuario = registrarUsuario("propietario@ua");
        LocalDate plazo = HOY.plusDays(5);
        Long tarea = tareaService.nuevaTareaUsuario(usuario, "Entregar práctica", plazo, null).getId();
        tareaService.añadirAMiDia(usuario, tarea);
        tareaService.completaTarea(usuario, tarea);

        assertThrows(TareaServiceException.class, () -> tareaService.posponerTarea(usuario, tarea));

        TareaData guardada = tareaService.findById(tarea);
        assertThat(guardada.getFechaMiDia()).isEqualTo(HOY);
        assertThat(guardada.getFechaLimite()).isEqualTo(plazo);
        assertThat(guardada.getEstado()).isEqualTo(EstadoTarea.HECHA);
    }

    @Test
    public void posponerTareaAjenaConservaSuProgramacion() {
        Long propietario = registrarUsuario("propietario@ua");
        Long otro = registrarOtroUsuario();
        LocalDate plazo = HOY.plusDays(7);
        Long tarea = tareaService.nuevaTareaUsuario(propietario, "Entregar práctica", plazo, null).getId();
        tareaService.añadirAMiDia(propietario, tarea);

        assertThrows(TareaServiceException.class, () -> tareaService.posponerTarea(otro, tarea, HOY.plusDays(3)));

        TareaData guardada = tareaService.findById(tarea);
        assertThat(guardada.getFechaMiDia()).isEqualTo(HOY);
        assertThat(guardada.getFechaLimite()).isEqualTo(plazo);
        assertThat(guardada.getEstado()).isEqualTo(EstadoTarea.PENDIENTE);
    }

    @Test
    public void posponerTareaInexistenteLanzaExcepcion() {
        Long usuario = registrarUsuario("propietario@ua");
        assertThrows(TareaServiceException.class, () -> tareaService.posponerTarea(usuario, -1L));
        assertThat(tareaRepository.findById(-1L)).isEmpty();
    }

    @Test
    public void posponerTareaEnCursoConservaSuEstado() {
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuario = ids.get("usuarioId");
        Long tarea = ids.get("tareaId");
        tareaService.cambiarEstado(usuario, tarea, EstadoTarea.EN_CURSO);

        tareaService.posponerTarea(usuario, tarea, HOY.plusDays(2));

        TareaData guardada = tareaService.findById(tarea);
        assertThat(guardada.getFechaMiDia()).isEqualTo(HOY.plusDays(2));
        assertThat(guardada.getEstado()).isEqualTo(EstadoTarea.EN_CURSO);
    }

    @Test
    public void moverFechaLimiteAlPasadoConservaProgramacionEstadoYEstimacion() {
        Long usuario = registrarUsuario("propietario@ua");
        Long tarea = tareaService.nuevaTareaUsuario(usuario, "Entregar práctica", HOY.plusDays(7), Prioridad.ALTA, 45)
                .getId();
        LocalDate programada = HOY.plusDays(2);
        tareaService.posponerTarea(usuario, tarea, programada);
        tareaService.cambiarEstado(usuario, tarea, EstadoTarea.EN_CURSO);

        tareaService.moverFechaLimite(usuario, tarea, HOY.minusDays(1));

        TareaData guardada = tareaService.findById(tarea);
        assertThat(guardada.getFechaLimite()).isEqualTo(HOY.minusDays(1));
        assertThat(guardada.getFechaMiDia()).isEqualTo(programada);
        assertThat(guardada.getEstado()).isEqualTo(EstadoTarea.EN_CURSO);
        assertThat(guardada.getTiempoEstimado()).isEqualTo(45);
        assertThat(guardada.getPrioridad()).isEqualTo(Prioridad.ALTA);
    }

    @Test
    public void moverFechaLimiteDeTareaAjenaConservaElPlazo() {
        Long propietario = registrarUsuario("propietario@ua");
        Long otro = registrarOtroUsuario();
        LocalDate plazo = HOY.plusDays(7);
        Long tarea = tareaService.nuevaTareaUsuario(propietario, "Entregar práctica", plazo, null).getId();

        assertThrows(TareaServiceException.class, () -> tareaService.moverFechaLimite(otro, tarea, HOY));

        assertThat(tareaService.findById(tarea).getFechaLimite()).isEqualTo(plazo);
    }

    //
    // 033 · Al completar queda registrado cuándo y quién
    //

    @Test
    public void completarTareaGuardaLaFechaDeHoyYQuienLaCompleta() {
        // GIVEN
        Map<String, Long> ids = addUsuarioTareasBD();

        // WHEN
        tareaService.completaTarea(ids.get("usuarioId"), ids.get("tareaId"));

        // THEN (HOY es el 9/12/2026 por el Clock simulado)
        Tarea tarea = tareaRepository.findById(ids.get("tareaId")).orElse(null);
        assertThat(tarea.getFechaCompletada()).isEqualTo(HOY);
        assertThat(tarea.getCompletadaPor().getId()).isEqualTo(ids.get("usuarioId"));
    }

    @Test
    public void moverAHechaEnElKanbanTambienGuardaFechaYAutor() {
        // GIVEN
        Map<String, Long> ids = addUsuarioTareasBD();

        // WHEN
        tareaService.cambiarEstado(ids.get("usuarioId"), ids.get("tareaId"), EstadoTarea.HECHA);

        // THEN
        Tarea tarea = tareaRepository.findById(ids.get("tareaId")).orElse(null);
        assertThat(tarea.getFechaCompletada()).isEqualTo(HOY);
        assertThat(tarea.getCompletadaPor().getId()).isEqualTo(ids.get("usuarioId"));
    }

    @Test
    public void enUnEquipoQuedaRegistradoElMiembroQueLaCompletaNoElCreador() {
        // GIVEN Ana crea una tarea en un equipo del que también es miembro Luis
        Long ana = registrarUsuario("ana@ua.es");
        Long luis = registrarUsuario("luis@ua.es");
        Long equipoId = equipoService.crearEquipo("Proyecto MADS").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, ana);
        equipoService.añadirUsuarioAEquipo(equipoId, luis);
        TareaData tarea = tareaService.nuevaTareaEquipo(equipoId, ana, "Preparar entrega");

        // WHEN la completa Luis
        tareaService.completaTarea(luis, tarea.getId());

        // THEN cuenta para Luis
        Tarea tareaBD = tareaRepository.findById(tarea.getId()).orElse(null);
        assertThat(tareaBD.getCompletadaPor().getId()).isEqualTo(luis);
        assertThat(tareaBD.getFechaCompletada()).isEqualTo(HOY);
    }

    @Test
    public void asignarTareaDeEquipoAUnMiembro() {
        // GIVEN: un equipo con dos miembros y una tarea de equipo sin asignar
        Long anaId = registrarUsuario("ana@ua");
        Long luisId = registrarUsuario("luis@ua");
        Long equipoId = equipoService.crearEquipo("Proyecto P1").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        equipoService.añadirUsuarioAEquipo(equipoId, luisId);
        TareaData tarea = tareaService.nuevaTareaEquipo(equipoId, anaId, "Preparar la demo");

        // WHEN: Ana asigna la tarea a Luis
        TareaData asignada = tareaService.asignarTarea(equipoId, tarea.getId(), anaId, luisId);

        // THEN: la tarea queda asignada a Luis y se conserva al recuperarla
        assertThat(asignada.getAsignadoId()).isEqualTo(luisId);
        assertThat(tareaService.findById(tarea.getId()).getAsignadoId()).isEqualTo(luisId);
    }

    @Test
    public void asignarTareaRechazaSolicitanteQueNoEsMiembro() {
        // GIVEN: un equipo con una tarea y un usuario ajeno al equipo
        Map<String, Long> ids = equipoConDosMiembrosYTarea();
        Long extranoId = registrarUsuario("extrano@ua");

        // WHEN / THEN: el ajeno no puede asignarla y la tarea sigue sin asignar
        assertThatThrownBy(() -> tareaService.asignarTarea(
                ids.get("equipoId"), ids.get("tareaId"), extranoId, ids.get("luisId")))
                .isInstanceOf(TareaServiceException.class);
        assertThat(tareaService.findById(ids.get("tareaId")).getAsignadoId()).isNull();
    }

    @Test
    public void asignarTareaRechazaAsignadoQueNoEsMiembro() {
        // GIVEN: un equipo con una tarea y un usuario ajeno al equipo
        Map<String, Long> ids = equipoConDosMiembrosYTarea();
        Long extranoId = registrarUsuario("extrano@ua");

        // WHEN / THEN: no se puede asignar a alguien que no es miembro
        assertThatThrownBy(() -> tareaService.asignarTarea(
                ids.get("equipoId"), ids.get("tareaId"), ids.get("anaId"), extranoId))
                .isInstanceOf(TareaServiceException.class);
    }

    @Test
    public void asignarTareaRechazaUnaTareaQueNoEsDelEquipo() {
        // GIVEN: un equipo y una tarea personal de Ana
        Map<String, Long> ids = equipoConDosMiembrosYTarea();
        Long personalId = tareaService.nuevaTareaUsuario(ids.get("anaId"), "Tarea personal").getId();

        // WHEN / THEN: una tarea personal no se puede asignar a través del equipo
        assertThatThrownBy(() -> tareaService.asignarTarea(
                ids.get("equipoId"), personalId, ids.get("anaId"), ids.get("luisId")))
                .isInstanceOf(TareaServiceException.class);
    }

    @Test
    public void asignarSinResponsableQuitaLaAsignacion() {
        // GIVEN: una tarea asignada a Luis
        Map<String, Long> ids = equipoConDosMiembrosYTarea();
        tareaService.asignarTarea(
                ids.get("equipoId"), ids.get("tareaId"), ids.get("anaId"), ids.get("luisId"));

        // WHEN: se vuelve a asignar sin responsable (null)
        tareaService.asignarTarea(
                ids.get("equipoId"), ids.get("tareaId"), ids.get("anaId"), null);

        // THEN: la tarea queda sin asignar
        assertThat(tareaService.findById(ids.get("tareaId")).getAsignadoId()).isNull();
    }

    @Test
    public void abandonarEquipoDejaSinAsignarSusTareas() {
        // GIVEN: una tarea de equipo asignada a Luis
        Map<String, Long> ids = equipoConDosMiembrosYTarea();
        tareaService.asignarTarea(
                ids.get("equipoId"), ids.get("tareaId"), ids.get("anaId"), ids.get("luisId"));

        // WHEN: Luis abandona el equipo
        equipoService.eliminarUsuarioDeEquipo(ids.get("equipoId"), ids.get("luisId"));

        // THEN: la tarea sigue en el equipo pero sin asignar
        TareaData tarea = tareaService.findById(ids.get("tareaId"));
        assertThat(tarea).isNotNull();
        assertThat(tarea.getAsignadoId()).isNull();
    }

    @Test
    public void allTareasUsuarioIncluyeLasAsignadasYNoLasDeEquipoSinAsignar() {
        // GIVEN: Ana crea dos tareas de equipo y asigna una a Luis; Luis tiene una
        // personal
        Map<String, Long> ids = equipoConDosMiembrosYTarea(); // tarea creada por Ana
        Long equipoId = ids.get("equipoId");
        Long anaId = ids.get("anaId");
        Long luisId = ids.get("luisId");
        tareaService.nuevaTareaEquipo(equipoId, anaId, "Sin asignar");
        Long personalId = tareaService.nuevaTareaUsuario(luisId, "Personal de Luis").getId();
        tareaService.asignarTarea(equipoId, ids.get("tareaId"), anaId, luisId);

        // WHEN / THEN: Luis ve la asignada y la suya; Ana no ve ninguna de equipo
        assertThat(tareaService.allTareasUsuario(luisId))
                .extracting(TareaData::getId)
                .containsExactly(ids.get("tareaId"), personalId);
        assertThat(tareaService.allTareasUsuario(anaId)).isEmpty();
    }

    @Test
    public void tareasDelMesIncluyeLasAsignadasYNoLasDeEquipoSinAsignar() {
        // GIVEN: dos tareas de equipo con fecha límite, una asignada a Luis
        Map<String, Long> ids = equipoConDosMiembrosYTarea();
        Long equipoId = ids.get("equipoId");
        Long anaId = ids.get("anaId");
        Long luisId = ids.get("luisId");
        Long sinAsignarId = tareaService.nuevaTareaEquipo(equipoId, anaId, "Sin asignar").getId();
        LocalDate fecha = LocalDate.of(2026, 12, 20);
        tareaService.modificaTarea(ids.get("tareaId"), "Preparar la demo", fecha, Prioridad.MEDIA);
        tareaService.modificaTarea(sinAsignarId, "Sin asignar", fecha, Prioridad.MEDIA);
        tareaService.asignarTarea(equipoId, ids.get("tareaId"), anaId, luisId);

        // WHEN / THEN: solo Luis la ve en su calendario de diciembre
        YearMonth mes = YearMonth.of(2026, 12);
        assertThat(tareaService.tareasDelMes(luisId, mes))
                .extracting(TareaData::getId)
                .containsExactly(ids.get("tareaId"));
        assertThat(tareaService.tareasDelMes(anaId, mes)).isEmpty();
    }

    @Test
    public void asignadoAnadeLaTareaDeEquipoAMiDia() {
        // GIVEN: una tarea de equipo asignada a Luis
        Map<String, Long> ids = equipoConDosMiembrosYTarea();
        tareaService.asignarTarea(ids.get("equipoId"), ids.get("tareaId"), ids.get("anaId"), ids.get("luisId"));

        // WHEN: Luis la añade a su Mi día
        tareaService.añadirAMiDia(ids.get("luisId"), ids.get("tareaId"));

        // THEN: aparece en su Mi día
        assertThat(tareaService.tareasMiDia(ids.get("luisId")))
                .extracting(TareaData::getId)
                .containsExactly(ids.get("tareaId"));
    }

    @Test
    public void asignadoCompletaDesdeElKanbanYQuedaComoQuienLaCompleta() {
        // GIVEN: una tarea de equipo creada por Ana y asignada a Luis
        Map<String, Long> ids = equipoConDosMiembrosYTarea();
        tareaService.asignarTarea(ids.get("equipoId"), ids.get("tareaId"), ids.get("anaId"), ids.get("luisId"));

        // WHEN: Luis la mueve a Hecha
        tareaService.cambiarEstado(ids.get("luisId"), ids.get("tareaId"), EstadoTarea.HECHA);

        // THEN: queda hecha y consta Luis (no el creador) como quien la completó
        Tarea tarea = tareaRepository.findById(ids.get("tareaId")).orElse(null);
        assertThat(tarea.getEstado()).isEqualTo(EstadoTarea.HECHA);
        assertThat(tarea.getCompletadaPor().getId()).isEqualTo(ids.get("luisId"));
    }

    @Test
    public void soloElAsignadoPuedeUsarLaTareaDeEquipoEnSusVistas() {
        // GIVEN: una tarea de equipo creada por Ana y sin asignar
        Map<String, Long> ids = equipoConDosMiembrosYTarea();
        Long anaId = ids.get("anaId");
        Long tareaId = ids.get("tareaId");

        // WHEN / THEN: sin asignar, ni siquiera su creadora puede usarla en sus vistas
        assertThatThrownBy(() -> tareaService.añadirAMiDia(anaId, tareaId))
                .isInstanceOf(TareaServiceException.class);

        // y asignada a Luis, tampoco Ana
        tareaService.asignarTarea(ids.get("equipoId"), tareaId, anaId, ids.get("luisId"));
        assertThatThrownBy(() -> tareaService.cambiarEstado(anaId, tareaId, EstadoTarea.EN_CURSO))
                .isInstanceOf(TareaServiceException.class);
    }

    @Test
    public void reasignarUnaTareaLaQuitaDeMiDiaDelAnteriorAsignado() {
        // GIVEN: una tarea asignada a Luis y añadida a su Mi día
        Map<String, Long> ids = equipoConDosMiembrosYTarea();
        Long anaId = ids.get("anaId");
        Long luisId = ids.get("luisId");
        tareaService.asignarTarea(ids.get("equipoId"), ids.get("tareaId"), anaId, luisId);
        tareaService.añadirAMiDia(luisId, ids.get("tareaId"));

        // WHEN: Ana se la reasigna a ella misma
        tareaService.asignarTarea(ids.get("equipoId"), ids.get("tareaId"), anaId, anaId);

        // THEN: no queda en el Mi día de nadie
        assertThat(tareaService.tareasMiDia(luisId)).isEmpty();
        assertThat(tareaService.tareasMiDia(anaId)).isEmpty();
    }

    @Test
    public void abandonarEquipoQuitaLaTareaAsignadaDeMiDia() {
        // GIVEN: una tarea asignada a Luis y añadida a su Mi día
        Map<String, Long> ids = equipoConDosMiembrosYTarea();
        tareaService.asignarTarea(ids.get("equipoId"), ids.get("tareaId"), ids.get("anaId"), ids.get("luisId"));
        tareaService.añadirAMiDia(ids.get("luisId"), ids.get("tareaId"));

        // WHEN: Luis abandona el equipo
        equipoService.eliminarUsuarioDeEquipo(ids.get("equipoId"), ids.get("luisId"));

        // THEN: la tarea ya no está en ningún Mi día
        assertThat(tareaService.findById(ids.get("tareaId")).getFechaMiDia()).isNull();
    }

    @Test
    public void moverTareaAntesDeOtraGuardaElNuevoOrdenEnMiDia() {

        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        TareaData tarea1 = tareaService.nuevaTareaUsuario(usuarioId, "A", null, null);
        TareaData tarea2 = tareaService.nuevaTareaUsuario(usuarioId, "B ", null, null);
        TareaData tarea3 = tareaService.nuevaTareaUsuario(usuarioId, "C ", null, null);
        tareaService.añadirAMiDia(usuarioId, tarea1.getId());
        tareaService.añadirAMiDia(usuarioId, tarea2.getId());
        tareaService.añadirAMiDia(usuarioId, tarea3.getId());
        assertThat(tareaService.tareasMiDia(usuarioId)).extracting(TareaData::getId)
                .containsExactly(tarea1.getId(), tarea2.getId(), tarea3.getId());
        // WHEN: se mueve la tarea 3 antes de la tarea 1
        tareaService.moverTareaMiDia(usuarioId, tarea3.getId(), tarea1.getId());

        // THEN: el orden queda actualizado
        assertThat(tareaService.tareasMiDia(usuarioId)).extracting(TareaData::getId)
                .containsExactly(tarea3.getId(), tarea1.getId(), tarea2.getId());

    }

    private Long crearTareaDeHoy(Long usuarioId, String titulo) {
        Long tareaId = tareaService.nuevaTareaUsuario(usuarioId, titulo).getId();
        tareaService.añadirAMiDia(usuarioId, tareaId);
        return tareaId;
    }

    @Test
    public void soltarAlFinalYRepetirConservaElOrden() {
        Long usuario = registrarUsuario("orden@ua");
        Long a = crearTareaDeHoy(usuario, "A");
        Long b = crearTareaDeHoy(usuario, "B");
        Long c = crearTareaDeHoy(usuario, "C");

        tareaService.moverTareaMiDia(usuario, a, null);
        tareaService.moverTareaMiDia(usuario, a, null);
        tareaService.moverTareaMiDia(usuario, b, b);

        assertThat(tareaService.tareasMiDia(usuario)).extracting(TareaData::getId)
                .containsExactly(b, c, a);
    }

    @Test
    public void moverSoloAdmiteOrigenYReferenciaDelMiDiaPropioDeHoy() {
        Long usuario = registrarUsuario("orden@ua");
        Long a = crearTareaDeHoy(usuario, "A");
        Long b = crearTareaDeHoy(usuario, "B");
        Long otro = registrarUsuario("otro@ua");
        Long ajena = crearTareaDeHoy(otro, "Ajena");
        Long futura = tareaService.nuevaTareaUsuario(usuario, "Mañana").getId();
        tareaService.posponerTarea(usuario, futura);

        for (Long invalida : new Long[] { ajena, futura, -1L }) {
            assertThatThrownBy(() -> tareaService.moverTareaMiDia(usuario, a, invalida))
                    .isInstanceOf(TareaServiceException.class);
            assertThatThrownBy(() -> tareaService.moverTareaMiDia(usuario, invalida, b))
                    .isInstanceOf(TareaServiceException.class);
        }
        assertThat(tareaService.tareasMiDia(usuario)).extracting(TareaData::getId)
                .containsExactly(a, b);
        assertThat(tareaService.tareasMiDia(otro)).extracting(TareaData::getId)
                .containsExactly(ajena);
    }

    @Test
    public void incorporarYReincorporarAlFinalRespetaElOrdenDeLasDemas() {
        Long usuario = registrarUsuario("orden@ua");
        Long antigua = tareaService.nuevaTareaUsuario(usuario, "Creada antes").getId();
        Long a = crearTareaDeHoy(usuario, "A");
        Long b = crearTareaDeHoy(usuario, "B");
        tareaService.añadirAMiDia(usuario, antigua);
        assertThat(tareaService.tareasMiDia(usuario)).extracting(TareaData::getId)
                .containsExactly(a, b, antigua);

        tareaService.moverTareaMiDia(usuario, antigua, a);
        tareaService.quitarDeMiDia(usuario, a);
        assertThat(tareaService.tareasMiDia(usuario)).extracting(TareaData::getId)
                .containsExactly(antigua, b);
        tareaService.añadirAMiDia(usuario, a);
        assertThat(tareaService.tareasMiDia(usuario)).extracting(TareaData::getId)
                .containsExactly(antigua, b, a);
    }

    @Test
    public void programarParaOtroDiaColocaAlFinalDelDiaDeDestino() {
        Long usuario = registrarUsuario("orden@ua");
        Long a = crearTareaDeHoy(usuario, "A");
        Long b = crearTareaDeHoy(usuario, "B");
        tareaService.moverTareaMiDia(usuario, b, a);
        tareaService.posponerTarea(usuario, a);
        tareaService.posponerTarea(usuario, b);
        fijarFecha(HOY.plusDays(1));
        assertThat(tareaService.tareasMiDia(usuario)).extracting(TareaData::getId)
                .containsExactly(a, b);
    }

    @Test
    @Transactional
    public void borrarTareaAplicaBorradoLogicoYLaOcultaDeLasTareasDelUsuario() {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("papelera-test@ua.es");
        usuario.setPassword("12345678");
        usuario.setNombre("Usuario Papelera");
        usuario = usuarioService.registrar(usuario);

        TareaData tarea = tareaService.nuevaTareaUsuario(usuario.getId(), "Tarea a papelera");
        assertThat(tareaService.allTareasUsuario(usuario.getId())).hasSize(1);

        tareaService.borraTarea(tarea.getId());

        TareaData borrada = tareaService.findById(tarea.getId());
        assertThat(borrada).isNotNull();
        assertThat(borrada.getFechaBorrado()).isNotNull();
        assertThat(tareaService.allTareasUsuario(usuario.getId())).isEmpty();
    }

    @Test
    public void tareaEnPapeleraNoApareceEnMiDia() {
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");
        tareaService.añadirAMiDia(usuarioId, tareaId);

        tareaService.borraTarea(tareaId);

        assertThat(tareaService.tareasMiDia(usuarioId)).isEmpty();
    }

    @Test
    public void tareaEnPapeleraNoApareceEnElCalendario() {
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        TareaData tarea = tareaService.nuevaTareaUsuario(
                usuarioId, "Entrega en diciembre", LocalDate.of(2026, 12, 15), null);

        tareaService.borraTarea(tarea.getId());

        assertThat(tareaService.tareasDelMes(usuarioId, YearMonth.of(2026, 12))).isEmpty();
    }

    @Test
    public void tareaEnPapeleraNoCuentaEnEstadisticasPersonales() {
        Long usuarioId = registrarUsuario("est-personal@ua");
        TareaData pendiente = tareaService.nuevaTareaUsuario(
                usuarioId, "Pendiente", HOY.minusDays(1), Prioridad.ALTA, 30);
        TareaData completada = tareaService.nuevaTareaUsuario(usuarioId, "Completada");
        tareaService.completaTarea(usuarioId, completada.getId());

        tareaService.borraTarea(pendiente.getId());
        tareaService.borraTarea(completada.getId());

        madstodolist.dto.EstadisticasPersonales stats = estadisticasService.personales(usuarioId);
        assertThat(stats.getPendientes()).isZero();
        assertThat(stats.getCompletadas()).isZero();
        assertThat(stats.getVencidas()).isZero();
        assertThat(stats.getMinutosPendientes()).isZero();
    }

    @Test
    public void tareaEnPapeleraNoCuentaEnEstadisticasDeEquipo() {
        Map<String, Long> ids = equipoConDosMiembrosYTarea();
        Long equipoId = ids.get("equipoId");
        Long anaId = ids.get("anaId");
        Long tareaId = ids.get("tareaId");
        tareaService.completaTarea(anaId, tareaId);

        tareaService.borraTarea(tareaId);

        madstodolist.dto.EstadisticasEquipo stats = estadisticasService.deEquipo(equipoId, anaId);
        assertThat(stats.getTotal()).isZero();
        assertThat(stats.getCompletadas()).isZero();
        assertThat(stats.getCompletadasMiembros()).containsOnly(0L);
    }

    @Test
    public void tareaEnPapeleraNoApareceEnSugerencias() {
        Long usuarioId = registrarUsuario("sugerencias-papelera@ua");
        TareaData tarea = tareaService.nuevaTareaUsuario(
                usuarioId, "Urgente", HOY, Prioridad.ALTA, 15);

        tareaService.borraTarea(tarea.getId());

        assertThat(sugerenciaService.sugerencias(usuarioId)).isEmpty();
    }

    @Test
    public void tareasEnPapeleraUsuarioDevuelveSoloLasBorradasDelUsuario() {
        Long usuarioId = registrarUsuario("papelera-lista@ua");
        Long otroId = registrarUsuario("otro-papelera@ua");
        TareaData activa = tareaService.nuevaTareaUsuario(usuarioId, "Activa");
        TareaData borrada = tareaService.nuevaTareaUsuario(usuarioId, "Borrada");
        TareaData ajena = tareaService.nuevaTareaUsuario(otroId, "Ajena");

        tareaService.borraTarea(borrada.getId());
        tareaService.borraTarea(ajena.getId());

        List<TareaData> papelera = tareaService.tareasEnPapeleraUsuario(usuarioId);
        assertThat(papelera).extracting(TareaData::getId).containsExactly(borrada.getId());
        assertThat(papelera.get(0).getFechaBorrado()).isNotNull();
        assertThat(activa.getFechaBorrado()).isNull();
    }

    @Test
    public void restaurarTareaLaSacaDeLaPapeleraYLaDevuelveASuLista() {
        Long usuarioId = registrarUsuario("restaurar@ua");
        TareaData tarea = tareaService.nuevaTareaUsuario(
                usuarioId, "Recuperable", HOY.plusDays(3), Prioridad.ALTA, 45);
        tareaService.borraTarea(tarea.getId());

        TareaData restaurada = tareaService.restaurarTarea(usuarioId, tarea.getId());

        assertThat(restaurada.getFechaBorrado()).isNull();
        assertThat(tareaService.tareasEnPapeleraUsuario(usuarioId)).isEmpty();
        assertThat(tareaService.allTareasUsuario(usuarioId))
                .extracting(TareaData::getId)
                .containsExactly(tarea.getId());
    }

    @Test
    public void eliminarDefinitivamenteBorraLaTareaDeLaBaseDeDatos() {
        Long usuarioId = registrarUsuario("eliminar-def@ua");
        TareaData activa = tareaService.nuevaTareaUsuario(usuarioId, "Activa");
        TareaData enPapelera = tareaService.nuevaTareaUsuario(usuarioId, "En papelera");
        tareaService.borraTarea(enPapelera.getId());

        assertThatThrownBy(() -> tareaService.eliminarDefinitivamente(usuarioId, activa.getId()))
                .isInstanceOf(TareaServiceException.class);

        tareaService.eliminarDefinitivamente(usuarioId, enPapelera.getId());

        assertThat(tareaService.findById(enPapelera.getId())).isNull();
        assertThat(tareaService.tareasEnPapeleraUsuario(usuarioId)).isEmpty();
    }

    @Test
    public void vaciarPapeleraUsuarioEliminaTodasLasTareasBorradasDelUsuario() {
        Long usuarioId = registrarUsuario("vaciar-papelera@ua");
        Long otroId = registrarUsuario("otro-vaciar@ua");

        TareaData activa = tareaService.nuevaTareaUsuario(usuarioId, "Activa");
        TareaData borrada1 = tareaService.nuevaTareaUsuario(usuarioId, "Borrada 1");
        TareaData borrada2 = tareaService.nuevaTareaUsuario(usuarioId, "Borrada 2");
        TareaData ajenaBorrada = tareaService.nuevaTareaUsuario(otroId, "Ajena borrada");

        tareaService.borraTarea(borrada1.getId());
        tareaService.borraTarea(borrada2.getId());
        tareaService.borraTarea(ajenaBorrada.getId());

        tareaService.vaciarPapeleraUsuario(usuarioId);

        assertThat(tareaService.tareasEnPapeleraUsuario(usuarioId)).isEmpty();
        assertThat(tareaService.findById(borrada1.getId())).isNull();
        assertThat(tareaService.findById(borrada2.getId())).isNull();
        assertThat(tareaService.allTareasUsuario(usuarioId))
                .extracting(TareaData::getId)
                .containsExactly(activa.getId());
        assertThat(tareaService.tareasEnPapeleraUsuario(otroId))
                .extracting(TareaData::getId)
                .containsExactly(ajenaBorrada.getId());
    }

    @Test
    public void tareasEnPapeleraEquipoDevuelveSoloLasBorradasDelEquipoAMiembros() {
        Map<String, Long> ids = equipoConDosMiembrosYTarea();
        Long equipoId = ids.get("equipoId");
        Long anaId = ids.get("anaId");
        Long luisId = ids.get("luisId");
        Long tareaBorradaId = ids.get("tareaId");
        TareaData activa = tareaService.nuevaTareaEquipo(equipoId, anaId, "Activa equipo");
        Long extranoId = registrarUsuario("extrano-papelera-eq@ua");

        tareaService.borraTarea(tareaBorradaId);

        assertThatThrownBy(() -> tareaService.tareasEnPapeleraEquipo(equipoId, extranoId))
                .isInstanceOf(TareaServiceException.class);

        List<TareaData> papelera = tareaService.tareasEnPapeleraEquipo(equipoId, luisId);
        assertThat(papelera).extracting(TareaData::getId).containsExactly(tareaBorradaId);
        assertThat(papelera.get(0).getFechaBorrado()).isNotNull();
        assertThat(activa.getFechaBorrado()).isNull();
    }

    @Test
    public void restaurarTareaEquipoLaSacaDeLaPapeleraYLaDevuelveAlEquipo() {
        Map<String, Long> ids = equipoConDosMiembrosYTarea();
        Long equipoId = ids.get("equipoId");
        Long anaId = ids.get("anaId");
        Long luisId = ids.get("luisId");
        Long tareaId = ids.get("tareaId");
        Long extranoId = registrarUsuario("extrano-restaurar-eq@ua");

        tareaService.borraTarea(tareaId);

        assertThatThrownBy(() -> tareaService.restaurarTareaEquipo(equipoId, tareaId, extranoId))
                .isInstanceOf(TareaServiceException.class);

        TareaData restaurada = tareaService.restaurarTareaEquipo(equipoId, tareaId, luisId);

        assertThat(restaurada.getFechaBorrado()).isNull();
        assertThat(restaurada.getEquipoId()).isEqualTo(equipoId);
        assertThat(tareaService.tareasEnPapeleraEquipo(equipoId, anaId)).isEmpty();
        assertThat(tareaService.allTareasEquipo(equipoId, anaId))
                .extracting(TareaData::getId)
                .containsExactly(tareaId);
    }

    @Test
    public void eliminarTareaEquipoDefinitivamenteBorraLaTareaDeLaBaseDeDatos() {
        Map<String, Long> ids = equipoConDosMiembrosYTarea();
        Long equipoId = ids.get("equipoId");
        Long anaId = ids.get("anaId");
        Long luisId = ids.get("luisId");
        Long tareaBorradaId = ids.get("tareaId");
        TareaData activa = tareaService.nuevaTareaEquipo(equipoId, anaId, "Activa equipo");
        Long extranoId = registrarUsuario("extrano-eliminar-eq@ua");

        tareaService.borraTarea(tareaBorradaId);

        assertThatThrownBy(() -> tareaService.eliminarTareaEquipoDefinitivamente(equipoId, tareaBorradaId, extranoId))
                .isInstanceOf(TareaServiceException.class);
        assertThatThrownBy(() -> tareaService.eliminarTareaEquipoDefinitivamente(equipoId, activa.getId(), anaId))
                .isInstanceOf(TareaServiceException.class);

        tareaService.eliminarTareaEquipoDefinitivamente(equipoId, tareaBorradaId, luisId);

        assertThat(tareaService.findById(tareaBorradaId)).isNull();
        assertThat(tareaService.tareasEnPapeleraEquipo(equipoId, anaId)).isEmpty();
    }

    @Test
    public void vaciarPapeleraEquipoEliminaTodasLasTareasBorradasDelEquipo() {
        Map<String, Long> ids = equipoConDosMiembrosYTarea();
        Long equipoId = ids.get("equipoId");
        Long anaId = ids.get("anaId");
        Long luisId = ids.get("luisId");
        Long borrada1Id = ids.get("tareaId");
        Long borrada2Id = tareaService.nuevaTareaEquipo(equipoId, luisId, "Borrada 2").getId();
        Long activaId = tareaService.nuevaTareaEquipo(equipoId, anaId, "Activa equipo").getId();

        Long otroEquipoId = equipoService.crearEquipo("Otro Equipo").getId();
        equipoService.añadirUsuarioAEquipo(otroEquipoId, anaId);
        Long otroEquipoBorradaId = tareaService.nuevaTareaEquipo(otroEquipoId, anaId, "Otro equipo borrada").getId();

        Long extranoId = registrarUsuario("extrano-vaciar-eq@ua");

        tareaService.borraTarea(borrada1Id);
        tareaService.borraTarea(borrada2Id);
        tareaService.borraTarea(otroEquipoBorradaId);

        assertThatThrownBy(() -> tareaService.vaciarPapeleraEquipo(equipoId, extranoId))
                .isInstanceOf(TareaServiceException.class);

        tareaService.vaciarPapeleraEquipo(equipoId, luisId);

        assertThat(tareaService.tareasEnPapeleraEquipo(equipoId, anaId)).isEmpty();
        assertThat(tareaService.findById(borrada1Id)).isNull();
        assertThat(tareaService.findById(borrada2Id)).isNull();
        assertThat(tareaService.allTareasEquipo(equipoId, anaId))
                .extracting(TareaData::getId)
                .containsExactly(activaId);
        assertThat(tareaService.tareasEnPapeleraEquipo(otroEquipoId, anaId))
                .extracting(TareaData::getId)
                .containsExactly(otroEquipoBorradaId);
    }

    @Test
    public void tareaRestauradaVuelveAMiDiaSiEstabaProgramadaParaHoy() {
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");
        tareaService.añadirAMiDia(usuarioId, tareaId);
        tareaService.borraTarea(tareaId);

        tareaService.restaurarTarea(usuarioId, tareaId);

        assertThat(tareaService.tareasMiDia(usuarioId))
                .extracting(TareaData::getId)
                .containsExactly(tareaId);
    }

    @Test
    public void tareaRestauradaVuelveAlCalendario() {
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        TareaData tarea = tareaService.nuevaTareaUsuario(
                usuarioId, "Entrega en diciembre", LocalDate.of(2026, 12, 15), null);
        tareaService.borraTarea(tarea.getId());

        tareaService.restaurarTarea(usuarioId, tarea.getId());

        assertThat(tareaService.tareasDelMes(usuarioId, YearMonth.of(2026, 12)))
                .extracting(TareaData::getId)
                .containsExactly(tarea.getId());
    }

    @Test
    public void tareaRestauradaVuelveAContarEnEstadisticasPersonales() {
        Long usuarioId = registrarUsuario("restaurar-est-personal@ua");
        TareaData pendiente = tareaService.nuevaTareaUsuario(
                usuarioId, "Pendiente", HOY.minusDays(1), Prioridad.ALTA, 30);
        TareaData completada = tareaService.nuevaTareaUsuario(usuarioId, "Completada");
        tareaService.completaTarea(usuarioId, completada.getId());

        tareaService.borraTarea(pendiente.getId());
        tareaService.borraTarea(completada.getId());

        tareaService.restaurarTarea(usuarioId, pendiente.getId());
        tareaService.restaurarTarea(usuarioId, completada.getId());

        madstodolist.dto.EstadisticasPersonales stats = estadisticasService.personales(usuarioId);
        assertThat(stats.getPendientes()).isEqualTo(1L);
        assertThat(stats.getCompletadas()).isEqualTo(1L);
        assertThat(stats.getVencidas()).isEqualTo(1L);
        assertThat(stats.getMinutosPendientes()).isEqualTo(30L);
    }

    @Test
    public void tareaRestauradaVuelveAContarEnEstadisticasDeEquipo() {
        Map<String, Long> ids = equipoConDosMiembrosYTarea();
        Long equipoId = ids.get("equipoId");
        Long anaId = ids.get("anaId");
        Long tareaId = ids.get("tareaId");
        tareaService.completaTarea(anaId, tareaId);
        tareaService.borraTarea(tareaId);

        tareaService.restaurarTareaEquipo(equipoId, tareaId, anaId);

        madstodolist.dto.EstadisticasEquipo stats = estadisticasService.deEquipo(equipoId, anaId);
        assertThat(stats.getTotal()).isEqualTo(1L);
        assertThat(stats.getCompletadas()).isEqualTo(1L);
        assertThat(stats.getCompletadasMiembros()).containsExactly(1L, 0L);
    }

    @Test
    public void tareaRestauradaVuelveASugerencias() {
        Long usuarioId = registrarUsuario("restaurar-sugerencias@ua");
        TareaData tarea = tareaService.nuevaTareaUsuario(
                usuarioId, "Urgente", HOY, Prioridad.ALTA, 15);
        tareaService.borraTarea(tarea.getId());

        tareaService.restaurarTarea(usuarioId, tarea.getId());

        assertThat(sugerenciaService.sugerencias(usuarioId))
                .extracting(s -> s.getTarea().getId())
                .containsExactly(tarea.getId());
    }
}
