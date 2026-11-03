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
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class EquipoPertenenciaWebTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EquipoService equipoService;

    @Autowired
    private UsuarioService usuarioService;

    @MockBean
    private ManagerUserSession managerUserSession;

    private Long autenticarUsuario() {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("miembro@ua");
        usuario.setPassword("123");
        usuario.setNombre("Usuario prueba");

        usuario = usuarioService.registrar(usuario);

        when(managerUserSession.usuarioLogeado())
                .thenReturn(usuario.getId());

        return usuario.getId();
    }

    @Test
    public void mostrarFormularioNuevoEquipo() throws Exception {
        autenticarUsuario();

        mockMvc.perform(get("/equipos/nuevo"))
                .andExpect(status().isOk())
                .andExpect(view().name("formNuevoEquipo"))
                .andExpect(content().string(
                        containsString("Crear equipo")))
                .andExpect(content().string(
                        containsString("name=\"nombre\"")));
    }

    @Test
    public void crearEquipoDesdeFormulario() throws Exception {
        autenticarUsuario();

        mockMvc.perform(post("/equipos/nuevo")
                        .param("nombre", "Proyecto P3"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/equipos"))
                .andExpect(flash().attribute(
                        "mensaje", "Equipo creado correctamente"));

        assertThat(equipoService.findAllOrdenadoPorNombre())
                .extracting(EquipoData::getNombre)
                .containsExactly("Proyecto P3");
    }

    @Test
    public void nombreVacioMuestraErrorSinCrearEquipo()
            throws Exception {
        autenticarUsuario();

        mockMvc.perform(post("/equipos/nuevo")
                        .param("nombre", "   "))
                .andExpect(status().isOk())
                .andExpect(view().name("formNuevoEquipo"))
                .andExpect(model().attribute(
                        "error", "El nombre del equipo no puede estar vacío"))
                .andExpect(content().string(
                        containsString("El nombre del equipo no puede estar vacío")));

        assertThat(equipoService.findAllOrdenadoPorNombre())
                .isEmpty();
    }

    @Test
    public void visitanteNoPuedeVerFormulario() throws Exception {
        mockMvc.perform(get("/equipos/nuevo"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    public void visitanteNoPuedeCrearEquipo() throws Exception {
        mockMvc.perform(post("/equipos/nuevo")
                        .param("nombre", "Equipo no autorizado"))
                .andExpect(status().isUnauthorized());

        assertThat(equipoService.findAllOrdenadoPorNombre())
                .isEmpty();
    }

    @Test
    public void usuarioPuedeUnirseAEquipo() throws Exception {
        Long usuarioId = autenticarUsuario();

        EquipoData equipo = equipoService.crearEquipo("Equipo MADS");
        Long equipoId = equipo.getId();

        mockMvc.perform(post("/equipos/" + equipoId + "/unirse"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/equipos"))
                .andExpect(flash().attribute(
                        "mensaje", "Te has unido al equipo correctamente"));

        // Comprobamos las dos direcciones de la relación.
        assertThat(equipoService.usuariosEquipo(equipoId))
                .extracting(UsuarioData::getId)
                .containsExactly(usuarioId);

        assertThat(equipoService.equiposUsuario(usuarioId))
                .extracting(EquipoData::getId)
                .containsExactly(equipoId);
    }

    @Test
    public void listadoOfreceUnirseSoloEnEquiposAjenos()
            throws Exception {

        Long usuarioId = autenticarUsuario();

        EquipoData equipoPropio =
                equipoService.crearEquipo("Equipo propio");

        EquipoData equipoAjeno =
                equipoService.crearEquipo("Equipo ajeno");

        equipoService.añadirUsuarioAEquipo(
                equipoPropio.getId(), usuarioId);

        mockMvc.perform(get("/equipos"))
                .andExpect(status().isOk())
                .andExpect(content().string(
                        containsString(
                                "action=\"/equipos/"
                                        + equipoAjeno.getId()
                                        + "/unirse\"")))
                .andExpect(content().string(
                        not(containsString(
                                "action=\"/equipos/"
                                        + equipoPropio.getId()
                                        + "/unirse\""))))
                .andExpect(content().string(
                        containsString("Miembro")));
    }

    @Test
    public void unionDuplicadaMuestraMensajeDeError()
            throws Exception {

        Long usuarioId = autenticarUsuario();

        EquipoData equipo =
                equipoService.crearEquipo("Equipo existente");

        Long equipoId = equipo.getId();

        equipoService.añadirUsuarioAEquipo(
                equipoId, usuarioId);

        mockMvc.perform(post("/equipos/" + equipoId + "/unirse"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/equipos"))
                .andExpect(flash().attribute(
                        "error", containsString("ya pertenece")));

        assertThat(equipoService.usuariosEquipo(equipoId))
                .extracting(UsuarioData::getId)
                .containsExactly(usuarioId);
    }

    @Test
    public void visitanteNoPuedeUnirseAEquipo()
            throws Exception {

        EquipoData equipo =
                equipoService.crearEquipo("Equipo protegido");

        mockMvc.perform(post(
                        "/equipos/" + equipo.getId() + "/unirse"))
                .andExpect(status().isUnauthorized());

        assertThat(equipoService.usuariosEquipo(equipo.getId()))
                .isEmpty();
    }

    @Test
    public void noPuedeUnirseAEquipoInexistente()
            throws Exception {

        Long usuarioId = autenticarUsuario();

        mockMvc.perform(post("/equipos/999999/unirse"))
                .andExpect(status().isNotFound());

        assertThat(equipoService.equiposUsuario(usuarioId))
                .isEmpty();
    }

    @Test
    public void usuarioPuedeAbandonarEquipo() throws Exception {
        Long usuarioId = autenticarUsuario();

        EquipoData equipo = equipoService.crearEquipo("Equipo MADS");
        Long equipoId = equipo.getId();

        equipoService.añadirUsuarioAEquipo(equipoId, usuarioId);

        assertThat(equipoService.usuariosEquipo(equipoId))
                .extracting(UsuarioData::getId)
                .containsExactly(usuarioId);

        mockMvc.perform(post("/equipos/" + equipoId + "/abandonar"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/equipos"))
                .andExpect(flash().attribute(
                        "mensaje", "Has abandonado el equipo correctamente"));

        // Comprobar ambos lados de la relación muchos-a-muchos
        assertThat(equipoService.usuariosEquipo(equipoId)).isEmpty();
        assertThat(equipoService.equiposUsuario(usuarioId)).isEmpty();
    }

    @Test
    public void listadoOfreceAbandonarSoloParaEquiposPropios()
            throws Exception {

        Long usuarioId = autenticarUsuario();

        EquipoData equipoPropio =
                equipoService.crearEquipo("Equipo propio");

        EquipoData equipoAjeno =
                equipoService.crearEquipo("Equipo ajeno");

        equipoService.añadirUsuarioAEquipo(
                equipoPropio.getId(), usuarioId);

        mockMvc.perform(get("/equipos"))
                .andExpect(status().isOk())
                .andExpect(content().string(
                        containsString(
                                "action=\"/equipos/"
                                        + equipoPropio.getId()
                                        + "/abandonar\"")))
                .andExpect(content().string(
                        not(containsString(
                                "action=\"/equipos/"
                                        + equipoAjeno.getId()
                                        + "/abandonar\""))))
                .andExpect(content().string(
                        containsString("Abandonar")));
    }

    @Test
    public void abandonarEquipoAjenoMuestraError() throws Exception {
        Long usuarioId = autenticarUsuario();

        EquipoData equipo =
                equipoService.crearEquipo("Equipo ajeno");

        mockMvc.perform(post(
                        "/equipos/" + equipo.getId() + "/abandonar"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/equipos"))
                .andExpect(flash().attribute(
                        "error", containsString("no pertenece")));

        assertThat(equipoService.usuariosEquipo(equipo.getId()))
                .isEmpty();

        assertThat(equipoService.equiposUsuario(usuarioId))
                .isEmpty();
    }

    @Test
    public void visitanteNoPuedeAbandonarEquipo() throws Exception {
        EquipoData equipo =
                equipoService.crearEquipo("Equipo protegido");

        mockMvc.perform(post(
                        "/equipos/" + equipo.getId() + "/abandonar"))
                .andExpect(status().isUnauthorized());

        assertThat(equipoService.usuariosEquipo(equipo.getId()))
                .isEmpty();
    }

    @Test
    public void abandonarEquipoInexistenteDevuelve404()
            throws Exception {

        Long usuarioId = autenticarUsuario();

        mockMvc.perform(post("/equipos/999999/abandonar"))
                .andExpect(status().isNotFound());

        assertThat(equipoService.equiposUsuario(usuarioId))
                .isEmpty();
    }

    @Test
    public void usuarioPuedeVolverAUnirseTrasAbandonar()
            throws Exception {

        Long usuarioId = autenticarUsuario();

        EquipoData equipo =
                equipoService.crearEquipo("Equipo temporal");

        Long equipoId = equipo.getId();

        equipoService.añadirUsuarioAEquipo(equipoId, usuarioId);

        mockMvc.perform(post("/equipos/" + equipoId + "/abandonar"))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(get("/equipos"))
                .andExpect(status().isOk())
                .andExpect(content().string(
                        containsString(
                                "action=\"/equipos/"
                                        + equipoId
                                        + "/unirse\"")));

        mockMvc.perform(post("/equipos/" + equipoId + "/unirse"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute(
                        "mensaje",
                        "Te has unido al equipo correctamente"));

        assertThat(equipoService.usuariosEquipo(equipoId))
                .extracting(UsuarioData::getId)
                .containsExactly(usuarioId);

        assertThat(equipoService.equiposUsuario(usuarioId))
                .extracting(EquipoData::getId)
                .containsExactly(equipoId);
    }
}