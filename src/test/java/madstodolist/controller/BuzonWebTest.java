package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.EquipoData;
import madstodolist.dto.InvitacionEquipoData;
import madstodolist.dto.UsuarioData;
import madstodolist.service.EquipoService;
import madstodolist.service.EquipoServiceException;
import madstodolist.service.UsuarioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.Collections;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
public class BuzonWebTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private EquipoService equipoService;

    @MockBean
    private UsuarioService usuarioService;

    @MockBean
    private ManagerUserSession managerUserSession;

    @Test
    public void miembroPuedeInvitarDesdePaginaEquipo() throws Exception {
        UsuarioData miembro = new UsuarioData();
        miembro.setId(7L);
        when(managerUserSession.usuarioLogeado()).thenReturn(7L);
        when(usuarioService.findById(7L)).thenReturn(miembro);

        EquipoData equipo = new EquipoData();
        equipo.setId(5L);
        equipo.setNombre("Equipo MADS");
        when(equipoService.recuperarEquipo(5L)).thenReturn(equipo);
        when(equipoService.usuariosEquipo(5L)).thenReturn(Collections.singletonList(miembro));

        mockMvc.perform(post("/equipos/5/invitar")
                .param("email", "laura@ua"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/equipos/5/usuarios"))
                .andExpect(flash().attribute("mensaje", "Invitación enviada correctamente"));

        verify(equipoService).invitarUsuarioAEquipo(5L, 7L, "laura@ua");
    }

    @Test
    public void errorAlInvitarMuestraFlashEnPaginaEquipo() throws Exception {
        UsuarioData miembro = new UsuarioData();
        miembro.setId(7L);
        when(managerUserSession.usuarioLogeado()).thenReturn(7L);
        when(usuarioService.findById(7L)).thenReturn(miembro);

        when(equipoService.usuariosEquipo(5L)).thenReturn(Collections.singletonList(miembro));
        doThrow(new EquipoServiceException("No existe ningún usuario con el email nadie@ua"))
                .when(equipoService).invitarUsuarioAEquipo(5L, 7L, "nadie@ua");

        mockMvc.perform(post("/equipos/5/invitar")
                .param("email", "nadie@ua"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/equipos/5/usuarios"))
                .andExpect(flash().attribute("error", "No existe ningún usuario con el email nadie@ua"));
    }

    @Test
    public void buzonMuestraInvitacionesYContadorEnMenu() throws Exception {
        UsuarioData usuario = new UsuarioData();
        usuario.setId(8L);
        usuario.setNombre("Laura");
        when(managerUserSession.usuarioLogeado()).thenReturn(8L);
        when(usuarioService.findById(8L)).thenReturn(usuario);

        InvitacionEquipoData inv = new InvitacionEquipoData();
        inv.setId(12L);
        inv.setEquipoId(5L);
        inv.setEquipoNombre("Equipo Secreto");
        inv.setEmisorNombre("Carlos");
        inv.setEmisorEmail("carlos@ua");
        inv.setFechaCreacion(LocalDateTime.of(2026, 12, 10, 19, 30));

        when(equipoService.invitacionesPendientesUsuario(8L)).thenReturn(Collections.singletonList(inv));
        when(equipoService.contarInvitacionesPendientes(8L)).thenReturn(1L);

        mockMvc.perform(get("/buzon")
                .sessionAttr("idUsuarioLogeado", 8L))
                .andExpect(status().isOk())
                .andExpect(view().name("buzon"))
                .andExpect(content().string(containsString("Equipo Secreto")))
                .andExpect(content().string(containsString("Carlos")))
                .andExpect(content().string(containsString("10/12/2026 19:30")))
                .andExpect(content().string(containsString("/buzon/invitaciones/12/aceptar")))
                .andExpect(content().string(containsString("/buzon/invitaciones/12/rechazar")))
                .andExpect(content().string(containsString(">1</span>")));
    }

    @Test
    public void aceptarInvitacionPermaneceEnBuzon() throws Exception {
        UsuarioData usuario = new UsuarioData();
        usuario.setId(8L);
        when(managerUserSession.usuarioLogeado()).thenReturn(8L);
        when(usuarioService.findById(8L)).thenReturn(usuario);

        mockMvc.perform(post("/buzon/invitaciones/12/aceptar"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/buzon"))
                .andExpect(flash().attribute("mensaje", "Te has unido al equipo correctamente"));

        verify(equipoService).aceptarInvitacion(12L, 8L);
    }

    @Test
    public void aceptarInvitacionEnEquipoLlenoMuestraErrorEnBuzon() throws Exception {
        UsuarioData usuario = new UsuarioData();
        usuario.setId(8L);
        when(managerUserSession.usuarioLogeado()).thenReturn(8L);
        when(usuarioService.findById(8L)).thenReturn(usuario);

        doThrow(new EquipoServiceException("El equipo ya está lleno"))
                .when(equipoService).aceptarInvitacion(12L, 8L);

        mockMvc.perform(post("/buzon/invitaciones/12/aceptar"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/buzon"))
                .andExpect(flash().attribute("error", "El equipo ya está lleno"));
    }

    @Test
    public void rechazarInvitacionPermaneceEnBuzon() throws Exception {
        UsuarioData usuario = new UsuarioData();
        usuario.setId(8L);
        when(managerUserSession.usuarioLogeado()).thenReturn(8L);
        when(usuarioService.findById(8L)).thenReturn(usuario);

        mockMvc.perform(post("/buzon/invitaciones/12/rechazar"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/buzon"))
                .andExpect(flash().attribute("mensaje", "Invitación rechazada"));

        verify(equipoService).rechazarInvitacion(12L, 8L);
    }
}