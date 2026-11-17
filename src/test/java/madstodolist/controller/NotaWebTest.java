package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.NotaData;
import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import madstodolist.service.NotaService;
import madstodolist.service.TareaService;
import madstodolist.service.UsuarioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@SpringBootTest
@AutoConfigureMockMvc
public class NotaWebTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ManagerUserSession managerUserSession;
    @MockBean
    private NotaService notaService;
    @MockBean
    private TareaService tareaService;
    @MockBean
    private UsuarioService usuarioService;

    @Test
    public void anyadirNotaPropietarioRedirigeOk() throws Exception {
        Long idUsuario = 1L;
        Long idTarea = 10L;
        when(managerUserSession.usuarioLogeado()).thenReturn(idUsuario);

        UsuarioData usuario = new UsuarioData();
        usuario.setAdministrador(false);
        when(usuarioService.findById(idUsuario)).thenReturn(usuario);

        // Es propietario
        when(tareaService.usuarioContieneTarea(idUsuario, idTarea)).thenReturn(true);

        MvcResult result = this.mockMvc.perform(post("/tareas/" + idTarea + "/notas")
                .param("texto", "Nota OK"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
        verify(notaService).nuevaNota(idTarea, idUsuario, "Nota OK");
    }

    @Test
    public void anyadirNotaIntrusoDevuelveUnauthorized() throws Exception {
        Long idIntruso = 2L;
        Long idTarea = 10L;
        when(managerUserSession.usuarioLogeado()).thenReturn(idIntruso);

        UsuarioData intruso = new UsuarioData();
        intruso.setAdministrador(false);
        when(usuarioService.findById(idIntruso)).thenReturn(intruso);

        // NO es propietario
        when(tareaService.usuarioContieneTarea(idIntruso, idTarea)).thenReturn(false);

        MvcResult result = this.mockMvc.perform(post("/tareas/" + idTarea + "/notas")
                .param("texto", "Hack"))
                .andReturn();

        // 401 indica Unauthorized (nuestra excepción)
        assertThat(result.getResponse().getStatus()).isEqualTo(401);
    }

    @Test
    public void editarNotaAdminRedirigeOk() throws Exception {
        Long idAdmin = 99L;
        Long idNota = 100L;
        when(managerUserSession.usuarioLogeado()).thenReturn(idAdmin);

        UsuarioData admin = new UsuarioData();
        admin.setAdministrador(true); // ES ADMIN
        when(usuarioService.findById(idAdmin)).thenReturn(admin);

        NotaData nota = new NotaData();
        nota.setId(idNota);
        nota.setAutorId(5L); // Nota de otro usuario
        when(notaService.findById(idNota)).thenReturn(nota);

        MvcResult result = this.mockMvc.perform(post("/notas/" + idNota + "/editar")
                .param("texto", "Editado por admin"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
        verify(notaService).modificarNota(idNota, idAdmin, "Editado por admin");
    }

    @Test
    public void borrarNotaIntrusoDevuelveUnauthorized() throws Exception {
        Long idIntruso = 2L;
        Long idNota = 100L;
        when(managerUserSession.usuarioLogeado()).thenReturn(idIntruso);

        UsuarioData intruso = new UsuarioData();
        intruso.setAdministrador(false);
        when(usuarioService.findById(idIntruso)).thenReturn(intruso);

        NotaData nota = new NotaData();
        nota.setId(idNota);
        nota.setAutorId(1L); // La nota es de otro
        when(notaService.findById(idNota)).thenReturn(nota);

        MvcResult result = this.mockMvc.perform(post("/notas/" + idNota + "/borrar"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(401);
    }
}