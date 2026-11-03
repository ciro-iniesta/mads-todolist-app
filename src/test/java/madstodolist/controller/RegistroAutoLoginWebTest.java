
package madstodolist.controller;

import madstodolist.dto.UsuarioData;
import madstodolist.service.UsuarioService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class RegistroAutoLoginWebTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioService usuarioService;

    @Test
    public void registrarUsuarioIniciaSesionYPermiteVerSusTareas()
            throws Exception {

        MvcResult resultado = mockMvc.perform(
                        post("/registro")
                                .param("email", "nuevo-auto@ua.es")
                                .param("password", "12345678")
                                .param("nombre", "Usuario nuevo"))
                .andExpect(status().is3xxRedirection())
                .andExpect(request().sessionAttribute(
                        "usuarioAdministrador", false))
                .andReturn();

        MockHttpSession sesion = (MockHttpSession)
                resultado.getRequest().getSession(false);

        assertThat(sesion).isNotNull();

        Long usuarioId = (Long)
                sesion.getAttribute("idUsuarioLogeado");

        assertThat(usuarioId).isNotNull();

        UsuarioData guardado = usuarioService.findById(usuarioId);

        assertThat(guardado).isNotNull();
        assertThat(guardado.getEmail())
                .isEqualTo("nuevo-auto@ua.es");

        assertThat(resultado.getResponse().getRedirectedUrl())
                .isEqualTo("/usuarios/" + usuarioId + "/tareas");

        // Accede directamente a la página privada con la sesión
        // creada en el registro. No hace falta pasar por /login.
        mockMvc.perform(
                        get("/usuarios/" + usuarioId + "/tareas")
                                .session(sesion))
                .andExpect(status().isOk())
                .andExpect(view().name("listaTareas"));
    }

    @Test
    public void registrarAdministradorIniciaSesionYPermiteVerRegistrados()
            throws Exception {

        MvcResult resultado = mockMvc.perform(
                        post("/registro")
                                .param("email", "admin-auto@ua.es")
                                .param("password", "12345678")
                                .param("nombre", "Administrador nuevo")
                                .param("administrador", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/registrados"))
                .andExpect(request().sessionAttribute(
                        "usuarioAdministrador", true))
                .andReturn();

        MockHttpSession sesion = (MockHttpSession)
                resultado.getRequest().getSession(false);

        assertThat(sesion).isNotNull();

        Long usuarioId = (Long)
                sesion.getAttribute("idUsuarioLogeado");

        assertThat(usuarioId).isNotNull();

        UsuarioData guardado = usuarioService.findById(usuarioId);

        assertThat(guardado).isNotNull();
        assertThat(guardado.isAdministrador()).isTrue();

        // Comprueba que la sesión recién creada tiene permisos
        // para acceder a la página privada de administración.
        mockMvc.perform(
                        get("/registrados").session(sesion))
                .andExpect(status().isOk())
                .andExpect(view().name("registrados"));
    }
}
