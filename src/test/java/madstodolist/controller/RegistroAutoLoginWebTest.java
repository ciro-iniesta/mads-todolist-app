package madstodolist.controller;

import madstodolist.model.Usuario;
import madstodolist.repository.UsuarioRepository;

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

// Desde la 029, el inicio de sesión automático ocurre al verificar
// el correo con el código, no justo después de registrarse.
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class RegistroAutoLoginWebTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Test
    public void registrarYVerificarIniciaSesionYPermiteVerSusTareas()
            throws Exception {

        MvcResult registro = mockMvc.perform(
                        post("/registro")
                                .param("email", "nuevo-auto@ua.es")
                                .param("password", "12345678")
                                .param("nombre", "Usuario nuevo"))
                .andExpect(redirectedUrl("/verificacion"))
                .andReturn();

        MockHttpSession sesion = (MockHttpSession)
                registro.getRequest().getSession(false);
        assertThat(sesion).isNotNull();

        Usuario guardado = usuarioRepository.findByEmail("nuevo-auto@ua.es")
                .orElseThrow(IllegalStateException::new);

        mockMvc.perform(
                        post("/verificacion")
                                .param("codigo", guardado.getCodigoVerificacion())
                                .session(sesion))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/usuarios/" + guardado.getId() + "/tareas"))
                .andExpect(request().sessionAttribute("idUsuarioLogeado", guardado.getId()))
                .andExpect(request().sessionAttribute("usuarioAdministrador", false));

        // Con la sesión iniciada al verificar, ya puede ver su página privada.
        mockMvc.perform(
                        get("/usuarios/" + guardado.getId() + "/tareas")
                                .session(sesion))
                .andExpect(status().isOk())
                .andExpect(view().name("listaTareas"));
    }

    @Test
    public void registrarYVerificarAdministradorIniciaSesionYPermiteVerRegistrados()
            throws Exception {

        MvcResult registro = mockMvc.perform(
                        post("/registro")
                                .param("email", "admin-auto@ua.es")
                                .param("password", "12345678")
                                .param("nombre", "Administrador nuevo")
                                .param("administrador", "true"))
                .andExpect(redirectedUrl("/verificacion"))
                .andReturn();

        MockHttpSession sesion = (MockHttpSession)
                registro.getRequest().getSession(false);
        assertThat(sesion).isNotNull();

        Usuario guardado = usuarioRepository.findByEmail("admin-auto@ua.es")
                .orElseThrow(IllegalStateException::new);

        mockMvc.perform(
                        post("/verificacion")
                                .param("codigo", guardado.getCodigoVerificacion())
                                .session(sesion))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/registrados"))
                .andExpect(request().sessionAttribute("usuarioAdministrador", true));

        mockMvc.perform(get("/registrados").session(sesion))
                .andExpect(status().isOk())
                .andExpect(view().name("registrados"));
    }
}