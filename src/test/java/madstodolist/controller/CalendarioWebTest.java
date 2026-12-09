package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import madstodolist.service.TareaService;
import madstodolist.service.UsuarioService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;

import static org.hamcrest.Matchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// 025 · Vista de calendario mensual (capa web).
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class CalendarioWebTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TareaService tareaService;

    @Autowired
    private UsuarioService usuarioService;

    @MockBean
    private ManagerUserSession managerUserSession;

    // Igual que hace Toni en TareaServiceTest: "hoy" es siempre el 9/12/2026.
    @MockBean
    private Clock clock;

    private static final LocalDate HOY = LocalDate.of(2026, 12, 9);

    @BeforeEach
    public void fijarReloj() {
        ZoneId zona = ZoneId.of("Europe/Madrid");
        when(clock.getZone()).thenReturn(zona);
        when(clock.instant()).thenReturn(HOY.atStartOfDay(zona).toInstant());
    }

    private Long registrarYLogear(String email) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setPassword("123");
        Long id = usuarioService.registrar(usuario).getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(id);
        return id;
    }

    private String calendario(Long usuarioId) {
        return "/usuarios/" + usuarioId + "/tareas/calendario";
    }

    // COS C1
    @Test
    public void sinIndicarMesMuestraElMesActualConSusTareas() throws Exception {
        Long usuarioId = registrarYLogear("user@ua");
        tareaService.nuevaTareaUsuario(usuarioId, "Entregar práctica 5", LocalDate.of(2026, 12, 13), null);

        mockMvc.perform(get(calendario(usuarioId)))
                .andExpect(status().isOk())
                .andExpect(view().name("calendarioTareas"))
                .andExpect(model().attribute("calendario", hasProperty("mes", is(YearMonth.of(2026, 12)))))
                .andExpect(content().string(containsString("Diciembre 2026")))
                .andExpect(content().string(containsString("Entregar práctica 5")));
    }

    // COS C2
    @Test
    public void lasFlechasLlevanAlMesAnteriorYAlSiguiente() throws Exception {
        Long usuarioId = registrarYLogear("user@ua");

        mockMvc.perform(get(calendario(usuarioId)))
                .andExpect(content().string(containsString("tareas/calendario?mes=2026-11")))
                .andExpect(content().string(containsString("tareas/calendario?mes=2027-01")));
    }

    // COS C2
    @Test
    public void seMuestraElMesIndicadoSoloConSusTareas() throws Exception {
        Long usuarioId = registrarYLogear("user@ua");
        tareaService.nuevaTareaUsuario(usuarioId, "Entregar práctica 5", LocalDate.of(2026, 12, 13), null);
        tareaService.nuevaTareaUsuario(usuarioId, "Cuesta de enero", LocalDate.of(2027, 1, 15), null);

        mockMvc.perform(get(calendario(usuarioId)).param("mes", "2027-01"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Enero 2027")))
                .andExpect(content().string(containsString("Cuesta de enero")))
                .andExpect(content().string(not(containsString("Entregar práctica 5"))))
                // fuera del mes actual aparece el botón para volver a "Hoy"
                .andExpect(content().string(containsString("cal-hoy")));
    }

    // COS C3
    @Test
    public void lasCompletadasYLasVencidasSeDistinguen() throws Exception {
        Long usuarioId = registrarYLogear("user@ua");
        TareaData hecha = tareaService.nuevaTareaUsuario(usuarioId, "Entregar P4", LocalDate.of(2026, 12, 1), null);
        tareaService.completaTarea(usuarioId, hecha.getId());
        tareaService.nuevaTareaUsuario(usuarioId, "Renovar DNI", LocalDate.of(2026, 12, 5), null);

        mockMvc.perform(get(calendario(usuarioId)))
                .andExpect(content().string(containsString("cal-tarea--hecha")))
                .andExpect(content().string(containsString("cal-tarea--vencida")));
    }

    // COS C4
    // COS C4
    @Test
    public void lasTareasSinFechaLimiteNoAparecen() throws Exception {
        Long usuarioId = registrarYLogear("user@ua");
        tareaService.nuevaTareaUsuario(usuarioId, "Tarea sin plazo");

        mockMvc.perform(get(calendario(usuarioId)))
                // Primero, que el calendario se ha pintado de verdad
                // (si no, "no contiene" pasaría también con una página vacía)
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Diciembre 2026")))
                .andExpect(content().string(not(containsString("Tarea sin plazo"))));
    }

    // COS C5
    @Test
    public void cadaTareaEnlazaASuPantallaDeEdicion() throws Exception {
        Long usuarioId = registrarYLogear("user@ua");
        TareaData tarea = tareaService.nuevaTareaUsuario(
                usuarioId, "Entregar práctica 5", LocalDate.of(2026, 12, 13), null);

        mockMvc.perform(get(calendario(usuarioId)))
                .andExpect(content().string(containsString(
                        "href=\"/tareas/" + tarea.getId() + "/editar\"")));
    }

    @Test
    public void elCalendarioDeOtroUsuarioDevuelve401() throws Exception {
        Long usuarioId = registrarYLogear("user@ua");
        Long otroId = registrarYLogear("otro@ua");   // queda logeado el otro

        mockMvc.perform(get(calendario(usuarioId)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    public void unMesConFormatoIncorrectoDevuelve400() throws Exception {
        Long usuarioId = registrarYLogear("user@ua");

        mockMvc.perform(get(calendario(usuarioId)).param("mes", "2026-13"))
                .andExpect(status().isBadRequest());
    }
}