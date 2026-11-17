package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.EquipoData;
import madstodolist.dto.UsuarioData;
import madstodolist.service.EquipoService;
import madstodolist.service.UsuarioService;
import madstodolist.service.EquipoServiceException;


import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Arrays;
import java.util.Collections;


import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.*;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
public class EquipoWebTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private EquipoService equipoService;

    @MockBean
    private UsuarioService usuarioService;

    @MockBean
    private ManagerUserSession managerUserSession;

    @Test
    public void listadoEquiposMuestraEquiposOrdenados() throws Exception {
        // GIVEN: un usuario autenticado
        UsuarioData usuario = new UsuarioData();
        usuario.setId(7L);
        usuario.setNombre("Ciro");

        when(managerUserSession.usuarioLogeado()).thenReturn(7L);
        when(usuarioService.findById(7L)).thenReturn(usuario);

        EquipoData equipo1 = new EquipoData();
        equipo1.setId(1L);
        equipo1.setNombre("Proyecto AAA");

        EquipoData equipo2 = new EquipoData();
        equipo2.setId(2L);
        equipo2.setNombre("Proyecto BBB");

        when(equipoService.findAllOrdenadoPorNombre())
                .thenReturn(Arrays.asList(equipo1, equipo2));
        when(equipoService.equiposUsuario(7L))
                .thenReturn(Collections.emptyList());

        // WHEN / THEN: el HTML muestra ambos equipos
        mockMvc.perform(get("/equipos"))
                .andExpect(status().isOk())
                .andExpect(view().name("listaEquipos"))
                .andExpect(model().attributeExists("equipos"))
                .andExpect(content().string(
                        containsString("Proyecto AAA")))
                .andExpect(content().string(
                        containsString("Proyecto BBB")));

        verify(equipoService).findAllOrdenadoPorNombre();
    }

    @Test
    public void visitanteNoPuedeConsultarEquipos() throws Exception {
        // GIVEN: no hay usuario autenticado
        when(managerUserSession.usuarioLogeado()).thenReturn(null);

        // WHEN / THEN: se rechaza el acceso
        mockMvc.perform(get("/equipos"))
                .andExpect(status().isUnauthorized());

        verify(equipoService, never())
                .findAllOrdenadoPorNombre();
    }

    @Test
    public void mostrarParticipantesDeEquipo() throws Exception {

        UsuarioData usuarioActual = new UsuarioData();
        usuarioActual.setId(7L);
        usuarioActual.setNombre("Ciro");

        when(managerUserSession.usuarioLogeado()).thenReturn(7L);
        when(usuarioService.findById(7L)).thenReturn(usuarioActual);

        EquipoData equipo = new EquipoData();
        equipo.setId(5L);
        equipo.setNombre("Proyecto AAA");

        UsuarioData ana = new UsuarioData();
        ana.setId(11L);
        ana.setNombre("Ana");
        ana.setPassword("clave-privada");

        UsuarioData luis = new UsuarioData();
        luis.setId(12L);
        luis.setNombre("Luis");

        when(equipoService.recuperarEquipo(5L)).thenReturn(equipo);

        when(equipoService.usuariosEquipo(5L))
                .thenReturn(Arrays.asList(ana, luis));

        mockMvc.perform(get("/equipos/5/usuarios"))
                .andExpect(status().isOk())
                .andExpect(view().name("usuariosEquipo"))
                .andExpect(model().attribute("miembros", hasSize(2)))
                .andExpect(content().string(containsString("Proyecto AAA")))
                .andExpect(content().string(containsString("Ana")))
                .andExpect(content().string(containsString("Luis")))
                .andExpect(content().string(containsString("Volver")))
                .andExpect(content().string(
                        not(containsString("clave-privada"))));
    }

    @Test
    public void equipoSinParticipantes() throws Exception {

        UsuarioData usuarioActual = new UsuarioData();
        usuarioActual.setId(7L);

        when(managerUserSession.usuarioLogeado()).thenReturn(7L);
        when(usuarioService.findById(7L)).thenReturn(usuarioActual);

        EquipoData equipo = new EquipoData();
        equipo.setId(5L);
        equipo.setNombre("Proyecto vacío");

        when(equipoService.recuperarEquipo(5L)).thenReturn(equipo);
        when(equipoService.usuariosEquipo(5L))
                .thenReturn(Collections.emptyList());

        mockMvc.perform(get("/equipos/5/usuarios"))
                .andExpect(status().isOk())
                .andExpect(content().string(
                        containsString("Todavía no hay integrantes")));
    }

    @Test
    public void visitanteNoPuedeConsultarParticipantes() throws Exception {

        when(managerUserSession.usuarioLogeado()).thenReturn(null);

        mockMvc.perform(get("/equipos/5/usuarios"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    public void consultarEquipoInexistenteDevuelve404() throws Exception {

        UsuarioData usuarioActual = new UsuarioData();
        usuarioActual.setId(7L);

        when(managerUserSession.usuarioLogeado()).thenReturn(7L);
        when(usuarioService.findById(7L)).thenReturn(usuarioActual);

        when(equipoService.recuperarEquipo(999L))
                .thenThrow(new EquipoServiceException("El equipo no existe"));

        mockMvc.perform(get("/equipos/999/usuarios"))
                .andExpect(status().isNotFound());
    }
    @Test
    public void crearEquipoConDescripcionLaGuarda() throws Exception {
        // GIVEN: un usuario logueado
        when(managerUserSession.usuarioLogeado()).thenReturn(1L);

        // WHEN: enviamos el formulario con nombre y descripción
        mockMvc.perform(post("/equipos/nuevo")
                    .param("nombre", "Proyecto P1")
                    .param("descripcion", "Equipo de desarrollo"))
               .andExpect(status().is3xxRedirection());

        // THEN: el equipo se guarda con su descripción
        EquipoData equipo = equipoService.findAllOrdenadoPorNombre().get(0);
        assertThat(equipo.getDescripcion()).isEqualTo("Equipo de desarrollo");
    }

    @Test
    public void crearEquipoConDescripcionLargaMuestraErrorYConservaDatos() throws Exception {
        // GIVEN: usuario logueado y una descripción de 256 caracteres
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);
        String larga = new String(new char[256]).replace('\0', 'x');

        // WHEN / THEN: vuelve al formulario con el error y los datos escritos
        mockMvc.perform(post("/equipos/nuevo")
                    .param("nombre", "Proyecto P1")
                    .param("descripcion", larga))
                .andExpect(status().isOk())
                .andExpect(view().name("formNuevoEquipo"))
                .andExpect(model().attributeExists("error"))
                .andExpect(model().attribute("descripcion", larga));
    }

    @Test
    public void paginaUsuariosEquipoMuestraDescripcion() throws Exception {
        // GIVEN: un equipo con descripción y un usuario logueado
        EquipoData equipo = equipoService.crearEquipo("Proyecto P1", "Equipo de desarrollo");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN / THEN: la página lista la descripción
        mockMvc.perform(get("/equipos/" + equipo.getId() + "/usuarios"))
        .andExpect(content().string(containsString("Equipo de desarrollo")));
    }
}