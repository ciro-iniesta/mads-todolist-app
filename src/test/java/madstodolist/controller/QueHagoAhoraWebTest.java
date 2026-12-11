package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.UsuarioData;
import madstodolist.model.Prioridad;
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
import java.time.ZoneId;

import static org.hamcrest.Matchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// 024 · Página "¿Qué hago ahora?" (capa web).
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class QueHagoAhoraWebTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TareaService tareaService;

    @Autowired
    private UsuarioService usuarioService;

    @MockBean
    private ManagerUserSession managerUserSession;

    @MockBean
    private Clock clock;

    // Viernes 11 de diciembre de 2026
    private static final LocalDate HOY = LocalDate.of(2026, 12, 11);

    @BeforeEach
    public void fijarReloj() {
        ZoneId zona = ZoneId.of("Europe/Madrid");
        when(clock.getZone()).thenReturn(zona);
        when(clock.instant()).thenReturn(HOY.atStartOfDay(zona).toInstant());
    }

    private Long registrar(String email) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setPassword("123");
        return usuarioService.registrar(usuario).getId();
    }

    private Long registrarYLogear(String email) {
        Long id = registrar(email);
        when(managerUserSession.usuarioLogeado()).thenReturn(id);
        return id;
    }

    private String queHago(Long usuarioId) {
        return "/usuarios/" + usuarioId + "/que-hago-ahora";
    }

    // Dos tareas: la vencida gana a la que no tiene fecha
    private void dosTareas(Long usuarioId) {
        tareaService.nuevaTareaUsuario(usuarioId, "Ordenar apuntes", null, Prioridad.MEDIA);
        tareaService.nuevaTareaUsuario(usuarioId, "Entregar informe", HOY.minusDays(2), Prioridad.BAJA);
    }

    @Test
    public void laListaDeTareasTieneElBoton() throws Exception {
        Long ana = registrarYLogear("ana@ua");

        mockMvc.perform(get("/usuarios/" + ana + "/tareas"))
                .andExpect(content().string(containsString("href=\"" + queHago(ana) + "\"")));
    }

    @Test
    public void miDiaTieneElBoton() throws Exception {
        Long ana = registrarYLogear("ana@ua");

        mockMvc.perform(get("/usuarios/" + ana + "/mi-dia"))
                .andExpect(content().string(containsString("href=\"" + queHago(ana) + "\"")));
    }

    @Test
    public void sinIniciarSesionNoSePuedeVer() throws Exception {
        Long ana = registrar("ana@ua");
        when(managerUserSession.usuarioLogeado()).thenReturn(null);

        mockMvc.perform(get(queHago(ana)))
                .andExpect(status().isUnauthorized());
    }

    // COS 1
    @Test
    public void muestraUnaUnicaTareaPendiente() throws Exception {
        Long ana = registrarYLogear("ana@ua");
        dosTareas(ana);

        mockMvc.perform(get(queHago(ana)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Entregar informe")))
                .andExpect(content().string(containsString("Sugerencia 1 de 2")))
                .andExpect(content().string(not(containsString("Ordenar apuntes"))));
    }

    // COS 5
    @Test
    public void muestraLosMotivosDeLaSugerencia() throws Exception {
        Long ana = registrarYLogear("ana@ua");
        tareaService.nuevaTareaUsuario(ana, "Entregar informe", HOY.plusDays(1), Prioridad.ALTA, 25);

        mockMvc.perform(get(queHago(ana)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Te sugiero")))
                .andExpect(content().string(containsString(
                        "porque vence mañana, tiene prioridad alta y te llevará unos 25 min")));
    }

    // COS 6
    @Test
    public void otraSugerenciaMuestraLaSiguienteDeLaClasificacion() throws Exception {
        Long ana = registrarYLogear("ana@ua");
        dosTareas(ana);

        // La primera tiene el enlace a la siguiente
        mockMvc.perform(get(queHago(ana)))
                .andExpect(content().string(containsString("href=\"" + queHago(ana) + "?posicion=1\"")));

        // Y la siguiente es la otra tarea, sin repetir la primera
        mockMvc.perform(get(queHago(ana) + "?posicion=1"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Ordenar apuntes")))
                .andExpect(content().string(containsString("Sugerencia 2 de 2")))
                .andExpect(content().string(not(containsString("Entregar informe"))));
    }

    // COS 6
    @Test
    public void cuandoSeAcabanLasSugerenciasSeAvisa() throws Exception {
        Long ana = registrarYLogear("ana@ua");
        dosTareas(ana);

        mockMvc.perform(get(queHago(ana) + "?posicion=2"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Ya no quedan más sugerencias")))
                .andExpect(content().string(containsString("Volver a empezar")))
                .andExpect(content().string(not(containsString("Entregar informe"))))
                .andExpect(content().string(not(containsString("Ordenar apuntes"))));
    }

    // COS 7
    @Test
    public void nuncaSugiereTareasCompletadasNiDeOtrosUsuarios() throws Exception {
        Long ana = registrarYLogear("ana@ua");
        Long hecha = tareaService.nuevaTareaUsuario(ana, "Ya hecha").getId();
        tareaService.completaTarea(ana, hecha);
        Long luis = registrar("luis@ua");
        tareaService.nuevaTareaUsuario(luis, "De Luis");

        mockMvc.perform(get(queHago(ana)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("No tienes tareas pendientes")))
                .andExpect(content().string(not(containsString("Ya hecha"))))
                .andExpect(content().string(not(containsString("De Luis"))));
    }

    // COS 8
    @Test
    public void sinTareasPendientesMuestraElMensaje() throws Exception {
        Long ana = registrarYLogear("ana@ua");

        mockMvc.perform(get(queHago(ana)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("No tienes tareas pendientes 🎉")));
    }

    @Test
    public void unaPosicionNegativaMuestraLaPrimera() throws Exception {
        Long ana = registrarYLogear("ana@ua");
        dosTareas(ana);

        mockMvc.perform(get(queHago(ana) + "?posicion=-3"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Sugerencia 1 de 2")));
    }
}