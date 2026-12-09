package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import madstodolist.model.EstadoTarea;
import madstodolist.service.TareaService;
import madstodolist.service.UsuarioService;
import madstodolist.model.Prioridad;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// 025 · Vista Kanban y cambio de estado por arrastrar y soltar (capa web).
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class KanbanWebTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TareaService tareaService;

    @Autowired
    private UsuarioService usuarioService;

    // Igual que en TareaWebTest: simulamos qué usuario tiene la sesión iniciada.
    // Usar los mismos @MockBean permite a Spring reutilizar el mismo contexto.
    @MockBean
    private ManagerUserSession managerUserSession;

    private Long registrarUsuario(String email) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setPassword("123");
        return usuarioService.registrar(usuario).getId();
    }

    private void logear(Long usuarioId) {
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);
    }

    // COS K1
    @Test
    public void elKanbanMuestraCadaTareaEnLaColumnaDeSuEstado() throws Exception {
        // GIVEN un usuario con una tarea en cada estado
        Long usuarioId = registrarUsuario("user@ua");
        tareaService.nuevaTareaUsuario(usuarioId, "Lavar coche");
        TareaData enCurso = tareaService.nuevaTareaUsuario(usuarioId, "Estudiar MADS");
        TareaData hecha = tareaService.nuevaTareaUsuario(usuarioId, "Renovar DNI");
        tareaService.cambiarEstado(usuarioId, enCurso.getId(), EstadoTarea.EN_CURSO);
        tareaService.cambiarEstado(usuarioId, hecha.getId(), EstadoTarea.HECHA);
        logear(usuarioId);

        // WHEN / THEN
        mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas/kanban"))
                .andExpect(status().isOk())
                .andExpect(view().name("kanbanTareas"))
                .andExpect(model().attribute("pendientes",
                        contains(hasProperty("titulo", is("Lavar coche")))))
                .andExpect(model().attribute("enCurso",
                        contains(hasProperty("titulo", is("Estudiar MADS")))))
                .andExpect(model().attribute("hechas",
                        contains(hasProperty("titulo", is("Renovar DNI")))))
                .andExpect(content().string(containsString("Pendiente")))
                .andExpect(content().string(containsString("En curso")))
                .andExpect(content().string(containsString("Hecha")));
    }

    @Test
    public void elKanbanDeOtroUsuarioDevuelve401() throws Exception {
        Long usuarioId = registrarUsuario("user@ua");
        Long otroId = registrarUsuario("otro@ua");
        logear(otroId);

        mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas/kanban"))
                .andExpect(status().isUnauthorized());
    }

    // COS K2
    @Test
    public void cambiarElEstadoDesdeElEndpointSeGuardaYSeMantieneAlRecargar() throws Exception {
        // GIVEN una tarea pendiente
        Long usuarioId = registrarUsuario("user@ua");
        TareaData tarea = tareaService.nuevaTareaUsuario(usuarioId, "Estudiar MADS");
        logear(usuarioId);

        // WHEN el JavaScript la mueve a "En curso"
        mockMvc.perform(post("/tareas/" + tarea.getId() + "/estado")
                        .param("estado", "EN_CURSO"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(tarea.getId().intValue())))
                .andExpect(jsonPath("$.estado", is("EN_CURSO")))
                .andExpect(jsonPath("$.completada", is(false)));

        // THEN al recargar el tablero sigue en "En curso"
        mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas/kanban"))
                .andExpect(model().attribute("enCurso",
                        contains(hasProperty("titulo", is("Estudiar MADS")))))
                .andExpect(model().attribute("pendientes", empty()));
    }

    // COS K3
    @Test
    public void moverAHechaLaMuestraComoCompletadaEnLaVistaDeLista() throws Exception {
        // GIVEN una tarea pendiente
        Long usuarioId = registrarUsuario("user@ua");
        TareaData tarea = tareaService.nuevaTareaUsuario(usuarioId, "Renovar DNI");
        logear(usuarioId);

        // WHEN se arrastra a "Hecha"
        mockMvc.perform(post("/tareas/" + tarea.getId() + "/estado")
                        .param("estado", "HECHA"))
                .andExpect(jsonPath("$.completada", is(true)));

        // THEN en la vista de lista aparece entre las completadas
        mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas"))
                .andExpect(model().attribute("completadas",
                        contains(hasProperty("titulo", is("Renovar DNI")))))
                .andExpect(model().attribute("pendientes", empty()));
    }

    // COS K5
    @Test
    public void noSePuedeCambiarElEstadoDeUnaTareaDeOtroUsuario() throws Exception {
        // GIVEN una tarea de un usuario y otro usuario logeado
        Long usuarioId = registrarUsuario("user@ua");
        TareaData tarea = tareaService.nuevaTareaUsuario(usuarioId, "Lavar coche");
        Long otroId = registrarUsuario("otro@ua");
        logear(otroId);

        // WHEN el otro usuario llama directamente al endpoint
        mockMvc.perform(post("/tareas/" + tarea.getId() + "/estado")
                        .param("estado", "HECHA"))
                .andExpect(status().isUnauthorized());

        // THEN la tarea no ha cambiado
        assertThat(tareaService.findById(tarea.getId()).getEstado())
                .isEqualTo(EstadoTarea.PENDIENTE);
    }

    @Test
    public void unEstadoQueNoExisteDevuelve400() throws Exception {
        Long usuarioId = registrarUsuario("user@ua");
        TareaData tarea = tareaService.nuevaTareaUsuario(usuarioId, "Lavar coche");
        logear(usuarioId);

        mockMvc.perform(post("/tareas/" + tarea.getId() + "/estado")
                        .param("estado", "VOLANDO"))
                .andExpect(status().isBadRequest());
        assertThat(tareaService.findById(tarea.getId()).getEstado())
                .isEqualTo(EstadoTarea.PENDIENTE);
    }

    @Test
    public void cambiarElEstadoDeUnaTareaQueNoExisteDevuelve404() throws Exception {
        Long usuarioId = registrarUsuario("user@ua");
        logear(usuarioId);

        mockMvc.perform(post("/tareas/999999/estado").param("estado", "HECHA"))
                .andExpect(status().isNotFound());
    }

    //
    // Ciclo 4 · Vista: selector de vista y tarjetas que se pueden arrastrar
    //

    @Test
    public void laListaDeTareasTieneElSelectorDeVista() throws Exception {
        Long usuarioId = registrarUsuario("user@ua");
        logear(usuarioId);

        mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas"))
                .andExpect(content().string(containsString("selector-vista")))
                .andExpect(content().string(containsString(
                        "href=\"/usuarios/" + usuarioId + "/tareas/kanban\"")))
                .andExpect(content().string(containsString(
                        "href=\"/usuarios/" + usuarioId + "/tareas/calendario\"")));
    }

    @Test
    public void elKanbanMarcaSuVistaComoActivaYCargaSuScript() throws Exception {
        Long usuarioId = registrarUsuario("user@ua");
        logear(usuarioId);

        mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas/kanban"))
                .andExpect(content().string(containsString("selector-vista__opcion--activa")))
                .andExpect(content().string(containsString("aria-current=\"page\"")))
                .andExpect(content().string(containsString("/js/kanban.js")));
    }

    @Test
    public void lasTarjetasSePuedenArrastrarYLlevanSuIdYSuEstado() throws Exception {
        Long usuarioId = registrarUsuario("user@ua");
        TareaData tarea = tareaService.nuevaTareaUsuario(usuarioId, "Estudiar MADS");
        tareaService.cambiarEstado(usuarioId, tarea.getId(), EstadoTarea.EN_CURSO);
        logear(usuarioId);

        mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas/kanban"))
                .andExpect(content().string(containsString("draggable=\"true\"")))
                .andExpect(content().string(containsString("data-id=\"" + tarea.getId() + "\"")))
                .andExpect(content().string(containsString("data-estado=\"EN_CURSO\"")));
    }

    @Test
    public void lasTarjetasMuestranLaPrioridadYLaFechaLimite() throws Exception {
        Long usuarioId = registrarUsuario("user@ua");
        tareaService.nuevaTareaUsuario(usuarioId, "Entregar práctica 5",
                LocalDate.of(2026, 12, 13), Prioridad.ALTA);
        logear(usuarioId);

        mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas/kanban"))
                .andExpect(content().string(containsString("13/12/2026")))
                .andExpect(content().string(containsString("Alta")));
    }
}