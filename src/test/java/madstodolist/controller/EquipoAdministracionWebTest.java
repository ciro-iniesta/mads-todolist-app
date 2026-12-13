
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

import madstodolist.service.EquipoServiceException;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.not;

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
        usuario.setAdministrador(administrador);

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

    @Test
    public void administradorPuedeEliminarEquipoConParticipantes()
            throws Exception {

        autenticar(true);

        UsuarioData participante = new UsuarioData();
        participante.setEmail("participante-hu010@ua");
        participante.setPassword("123");
        participante = usuarioService.registrar(participante);

        Long participanteId = participante.getId();

        EquipoData equipoEliminar =
                equipoService.crearEquipo("Equipo a eliminar");

        EquipoData equipoConservar =
                equipoService.crearEquipo("Equipo a conservar");

        Long eliminarId = equipoEliminar.getId();
        Long conservarId = equipoConservar.getId();

        equipoService.añadirUsuarioAEquipo(eliminarId, participanteId);
        equipoService.añadirUsuarioAEquipo(conservarId, participanteId);

        mockMvc.perform(post("/equipos/" + eliminarId + "/eliminar"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/equipos"))
                .andExpect(flash().attribute(
                        "mensaje", "Equipo eliminado correctamente"));

        assertThatThrownBy(() -> equipoService.recuperarEquipo(eliminarId))
                .isInstanceOf(EquipoServiceException.class);

        assertThat(equipoService.recuperarEquipo(conservarId)
                .getNombre())
                .isEqualTo("Equipo a conservar");

        assertThat(equipoService.equiposUsuario(participanteId))
                .extracting(EquipoData::getId)
                .containsExactly(conservarId);

        assertThat(usuarioService.findById(participanteId)).isNotNull();
    }

    @Test
    public void usuarioNormalNoPuedeEliminarEquipo() throws Exception {

        autenticar(false);

        EquipoData equipo =
                equipoService.crearEquipo("Equipo protegido");

        Long equipoId = equipo.getId();

        mockMvc.perform(post("/equipos/" + equipoId + "/eliminar"))
                .andExpect(status().isUnauthorized());

        assertThat(equipoService.recuperarEquipo(equipoId)
                .getNombre())
                .isEqualTo("Equipo protegido");
    }

    @Test
    public void visitanteNoPuedeEliminarEquipo() throws Exception {

        EquipoData equipo =
                equipoService.crearEquipo("Equipo protegido");

        Long equipoId = equipo.getId();

        mockMvc.perform(post("/equipos/" + equipoId + "/eliminar"))
                .andExpect(status().isUnauthorized());

        assertThat(equipoService.recuperarEquipo(equipoId))
                .isNotNull();
    }

    @Test
    public void eliminarEquipoInexistenteDevuelve404() throws Exception {

        autenticar(true);

        mockMvc.perform(post("/equipos/999999/eliminar"))
                .andExpect(status().isNotFound());
    }

    @Test
    public void administradorVeBotonEliminarEquipo() throws Exception {

        autenticar(true);

        EquipoData equipo =
                equipoService.crearEquipo("Equipo administrable");

        mockMvc.perform(get("/equipos"))
                .andExpect(status().isOk())
                .andExpect(content().string(
                        containsString(
                                "action=\"/equipos/"
                                        + equipo.getId()
                                        + "/eliminar\"")))
                .andExpect(content().string(
                        containsString("Eliminar")));
    }

    @Test
    public void usuarioNormalNoVeBotonEliminarEquipo()
            throws Exception {

        autenticar(false);

        EquipoData equipo =
                equipoService.crearEquipo("Equipo protegido");

        mockMvc.perform(get("/equipos"))
                .andExpect(status().isOk())
                .andExpect(content().string(
                        not(containsString(
                                "action=\"/equipos/"
                                        + equipo.getId()
                                        + "/eliminar\""))));
    }

    @Test
    public void usuarioNoAdministradorNoPuedeModificarDescripcion()
            throws Exception {

        // GIVEN: un usuario no administrador y un equipo con descripción
        autenticar(false);
        EquipoData equipo =
                equipoService.crearEquipo("Equipo", "Descripción original");

        // WHEN / THEN: se rechaza con 401
        mockMvc.perform(post(
                        "/equipos/" + equipo.getId() + "/descripcion")
                        .param("descripcion", "Descripción nueva"))
                .andExpect(status().isUnauthorized());

        // y la descripción no cambia
        assertThat(equipoService.recuperarEquipo(equipo.getId())
                .getDescripcion()).isEqualTo("Descripción original");
    }

    @Test
    public void administradorPuedeModificarDescripcion()
            throws Exception {

        // GIVEN: un administrador y un equipo con descripción
        autenticar(true);
        EquipoData equipo =
                equipoService.crearEquipo("Equipo", "Descripción original");

        // WHEN / THEN: se guarda y vuelve a la página del equipo
        mockMvc.perform(post(
                        "/equipos/" + equipo.getId() + "/descripcion")
                        .param("descripcion", "Descripción nueva"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(
                        "/equipos/" + equipo.getId() + "/usuarios"))
                .andExpect(flash().attribute(
                        "mensaje", "Descripción del equipo actualizada"));

        assertThat(equipoService.recuperarEquipo(equipo.getId())
                .getDescripcion()).isEqualTo("Descripción nueva");
    }

    @Test
    public void modificarDescripcionDemasiadoLargaMuestraErrorYNoCambia()
            throws Exception {

        // GIVEN: un administrador y una descripción de 256 caracteres
        autenticar(true);
        EquipoData equipo =
                equipoService.crearEquipo("Equipo", "Descripción original");
        String larga = new String(new char[256]).replace('\0', 'x');

        // WHEN / THEN: error en flash y la descripción no cambia
        mockMvc.perform(post(
                        "/equipos/" + equipo.getId() + "/descripcion")
                        .param("descripcion", larga))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(
                        "/equipos/" + equipo.getId() + "/usuarios"))
                .andExpect(flash().attributeExists("error"));

        assertThat(equipoService.recuperarEquipo(equipo.getId())
                .getDescripcion()).isEqualTo("Descripción original");
    }

    @Test
    public void modificarDescripcionDeEquipoInexistenteDevuelve404()
            throws Exception {

        // GIVEN: un administrador
        autenticar(true);

        // WHEN / THEN: un equipo que no existe devuelve 404
        mockMvc.perform(post("/equipos/999999/descripcion")
                        .param("descripcion", "Nueva"))
                .andExpect(status().isNotFound());
    }

    @Test
    public void paginaEquipoMuestraFormularioDeDescripcionAlAdministrador()
            throws Exception {

        // GIVEN: un administrador y un equipo con descripción
        autenticar(true);
        EquipoData equipo =
                equipoService.crearEquipo("Equipo", "Descripción original");

        // WHEN / THEN: ve el formulario, con la descripción actual
        mockMvc.perform(get(
                        "/equipos/" + equipo.getId() + "/usuarios"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(
                        "/equipos/" + equipo.getId() + "/descripcion")))
                .andExpect(content().string(containsString(
                        "name=\"descripcion\"")))
                .andExpect(content().string(containsString(
                        "Descripción original")));
    }

    @Test
    public void paginaEquipoOcultaFormularioDeDescripcionAlNoAdministrador()
            throws Exception {

        // GIVEN: un usuario no administrador
        autenticar(false);
        EquipoData equipo =
                equipoService.crearEquipo("Equipo", "Descripción original");

        // WHEN / THEN: la ve, pero sin el formulario de edición
        mockMvc.perform(get(
                        "/equipos/" + equipo.getId() + "/usuarios"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(
                        "Descripción original")))
                .andExpect(content().string(not(containsString(
                        "/equipos/" + equipo.getId() + "/descripcion"))));
    }
}
