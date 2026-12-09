package madstodolist.service;

import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import madstodolist.model.Equipo;
import madstodolist.model.Usuario;
import madstodolist.repository.EquipoRepository;
import madstodolist.repository.TareaRepository;
import madstodolist.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import madstodolist.model.Prioridad;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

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

    // Método para inicializar los datos de prueba en la BD
    // Devuelve un mapa con los identificadores del usuario y de la primera tarea añadida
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
        List<TareaData> resultado =
                tareaService.buscarTareasUsuario(usuarioId, "lAV");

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
        // al buscar por el identificador en la base de datos se devuelve la tarea modificada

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
        // la tarea ya no está en la base de datos ni en las tareas del usuario.

        assertThat(tareaService.findById(tareaId)).isNull();

        List<TareaData> tareas = tareaService.allTareasUsuario(usuarioId);
        assertThat(tareas).hasSize(1);
    }

    @Test
    public void asignarEtiquetaATarea(){

        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");

        assertThat(tareaService.usuarioContieneTarea(usuarioId,tareaId)).isTrue();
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
        // al buscar por el identificador en la base de datos se devuelve la tarea completada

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
        // al buscar por el identificador en la base de datos se devuelve la tarea reabierta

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
        // intentamos completar la tarea correspondiente al identificador con otro usuario,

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
        // intentamos reabrir la tarea correspondiente al identificador con otro usuario,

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

        // THEN: ya no existe en BD ni aparece en las tareas del equipo
        assertThat(tareaService.findById(tarea.getId())).isNull();
        assertThat(tareaService.allTareasEquipo(equipoId, usuarioId)).isEmpty();
    }
}
