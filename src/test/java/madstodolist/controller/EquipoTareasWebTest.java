package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import madstodolist.service.EquipoService;
import madstodolist.service.TareaService;
import madstodolist.service.UsuarioService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class EquipoTareasWebTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EquipoService equipoService;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private TareaService tareaService;

    @MockBean
    private ManagerUserSession managerUserSession;

    // Registra un usuario y lo deja logueado en la sesión simulada
    private Long autenticarUsuario(String email) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setPassword("123");
        usuario.setNombre("Usuario " + email);

        usuario = usuarioService.registrar(usuario);
        when(managerUserSession.usuarioLogeado()).thenReturn(usuario.getId());
        return usuario.getId();
    }

    // Crea un equipo del que el usuario es miembro
    private Long crearEquipoConMiembro(Long usuarioId) {
        Long equipoId = equipoService.crearEquipo("Proyecto P1").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, usuarioId);
        return equipoId;
    }

    @Test
    public void miembroCreaTareaDeEquipo() throws Exception {
        // GIVEN: un usuario logueado que es miembro de un equipo
        Long usuarioId = autenticarUsuario("ana@ua");
        Long equipoId = crearEquipoConMiembro(usuarioId);

        // WHEN: envía el formulario de nueva tarea del equipo
        mockMvc.perform(post("/equipos/" + equipoId + "/tareas")
                        .param("titulo", "Preparar entrega"))
                // THEN: vuelve a la página del equipo con un mensaje
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/equipos/" + equipoId + "/usuarios"))
                .andExpect(flash().attribute("mensaje", "Tarea creada correctamente"));

        // y la tarea queda guardada en el equipo
        assertThat(tareaService.allTareasEquipo(equipoId, usuarioId))
                .extracting(TareaData::getTitulo)
                .containsExactly("Preparar entrega");
    }

    @Test
    public void tituloVacioMuestraErrorSinCrearTarea() throws Exception {
        // GIVEN: un miembro de un equipo
        Long usuarioId = autenticarUsuario("ana@ua");
        Long equipoId = crearEquipoConMiembro(usuarioId);

        // WHEN: envía un título en blanco
        mockMvc.perform(post("/equipos/" + equipoId + "/tareas")
                        .param("titulo", "   "))
                // THEN: vuelve a la página del equipo con el error
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/equipos/" + equipoId + "/usuarios"))
                .andExpect(flash().attribute("error",
                        "El título de la tarea no puede estar vacío"));

        // y no se crea ninguna tarea
        assertThat(tareaService.allTareasEquipo(equipoId, usuarioId)).isEmpty();
    }

    @Test
    public void noMiembroNoPuedeCrearTareaDeEquipo() throws Exception {
        // GIVEN: un equipo con un miembro y otro usuario logueado que no pertenece a él
        Long anaId = autenticarUsuario("ana@ua");
        Long equipoId = crearEquipoConMiembro(anaId);
        autenticarUsuario("extrano@ua");

        // WHEN / THEN: no puede crear tareas (403) y no se crea ninguna
        mockMvc.perform(post("/equipos/" + equipoId + "/tareas")
                        .param("titulo", "Intruso"))
                .andExpect(status().isForbidden());

        assertThat(tareaService.allTareasEquipo(equipoId, anaId)).isEmpty();
    }

    @Test
    public void crearTareaEnEquipoInexistenteDevuelve404() throws Exception {
        // GIVEN: un usuario logueado
        autenticarUsuario("ana@ua");

        // WHEN / THEN: el equipo no existe
        mockMvc.perform(post("/equipos/999999/tareas")
                        .param("titulo", "Tarea"))
                .andExpect(status().isNotFound());
    }

    @Test
    public void visitanteNoPuedeCrearTareaDeEquipo() throws Exception {
        // GIVEN: nadie logueado (el mock devuelve null)
        // WHEN / THEN: 401
        mockMvc.perform(post("/equipos/1/tareas")
                        .param("titulo", "Tarea"))
                .andExpect(status().isUnauthorized());
    }
}
