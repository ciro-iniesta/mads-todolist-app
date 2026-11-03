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
import org.springframework.test.web.servlet.MockMvc;

import java.util.Arrays;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.*;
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
}