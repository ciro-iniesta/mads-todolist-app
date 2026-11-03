
package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.EquipoData;
import madstodolist.dto.UsuarioData;
import madstodolist.service.EquipoService;
import madstodolist.service.UsuarioService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class EquipoAdministracionWebTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EquipoService equipoService;

    @Autowired
    private UsuarioService usuarioService;

    @MockBean
    private ManagerUserSession managerUserSession;

    private void autenticar(boolean administrador) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("usuario-admin-test@ua");
        usuario.setPassword("123");
        usuario.setNombre("Usuario de prueba");

        usuario = usuarioService.registrar(usuario);

        when(managerUserSession.usuarioLogeado())
                .thenReturn(usuario.getId());

        when(managerUserSession.usuarioAdministrador())
                .thenReturn(administrador);
    }

    @Test
    public void administradorPuedeVerFormularioEdicion()
            throws Exception {

        autenticar(true);

        EquipoData equipo =
                equipoService.crearEquipo("Nombre original");

        mockMvc.perform(get(
                        "/equipos/" + equipo.getId() + "/editar"))
                .andExpect(status().isOk())
                .andExpect(view().name("formEditarEquipo"))
                .andExpect(content().string(
                        containsString("Nombre original")))
                .andExpect(content().string(
                        containsString("name=\"nombre\"")));
    }

    @Test
    public void administradorPuedeRenombrarEquipo()
            throws Exception {

        autenticar(true);

        EquipoData equipo =
                equipoService.crearEquipo("Nombre original");

        mockMvc.perform(post(
                        "/equipos/" + equipo.getId() + "/editar")
                        .param("nombre", "Nombre actualizado"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/equipos"))
                .andExpect(flash().attribute(
                        "mensaje",
                        "Nombre del equipo actualizado"));

        assertThat(equipoService.recuperarEquipo(equipo.getId())
                .getNombre())
                .isEqualTo("Nombre actualizado");
    }

    @Test
    public void nombreInvalidoNoModificaEquipo()
            throws Exception {

        autenticar(true);

        EquipoData equipo =
                equipoService.crearEquipo("Nombre original");

        mockMvc.perform(post(
                        "/equipos/" + equipo.getId() + "/editar")
                        .param("nombre", "   "))
                .andExpect(status().isOk())
                .andExpect(view().name("formEditarEquipo"))
                .andExpect(model().attribute(
                        "error",
                        "El nombre del equipo no puede estar vacío"));

        assertThat(equipoService.recuperarEquipo(equipo.getId())
                .getNombre())
                .isEqualTo("Nombre original");
    }

    @Test
    public void usuarioNormalNoPuedeAdministrarEquipos()
            throws Exception {

        autenticar(false);

        EquipoData equipo =
                equipoService.crearEquipo("Equipo protegido");

        String ruta = "/equipos/" + equipo.getId() + "/editar";

        mockMvc.perform(get(ruta))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post(ruta)
                        .param("nombre", "Nombre alterado"))
                .andExpect(status().isUnauthorized());

        assertThat(equipoService.recuperarEquipo(equipo.getId())
                .getNombre())
                .isEqualTo("Equipo protegido");
    }

    @Test
    public void visitanteNoPuedeAdministrarEquipos()
            throws Exception {

        EquipoData equipo =
                equipoService.crearEquipo("Equipo protegido");

        String ruta = "/equipos/" + equipo.getId() + "/editar";

        mockMvc.perform(get(ruta))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post(ruta)
                        .param("nombre", "Nombre alterado"))
                .andExpect(status().isUnauthorized());
    }
}
