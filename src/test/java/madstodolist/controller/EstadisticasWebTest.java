package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.UsuarioData;
import madstodolist.model.Prioridad;
import madstodolist.service.EquipoService;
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

// 033 · Página de estadísticas (capa web).
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class EstadisticasWebTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TareaService tareaService;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private EquipoService equipoService;

    @MockBean
    private ManagerUserSession managerUserSession;

    @MockBean
    private Clock clock;

    // Miércoles 9 de diciembre de 2026
    private static final LocalDate HOY = LocalDate.of(2026, 12, 9);

    @BeforeEach
    public void fijarReloj() {
        fijarFecha(HOY);
    }

    private void fijarFecha(LocalDate fecha) {
        ZoneId zona = ZoneId.of("Europe/Madrid");
        when(clock.getZone()).thenReturn(zona);
        when(clock.instant()).thenReturn(fecha.atStartOfDay(zona).toInstant());
    }

    private Long registrar(String email, String nombre) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setNombre(nombre);
        usuario.setPassword("123");
        return usuarioService.registrar(usuario).getId();
    }

    private Long registrarYLogear(String email, String nombre) {
        Long id = registrar(email, nombre);
        when(managerUserSession.usuarioLogeado()).thenReturn(id);
        return id;
    }

    private String estadisticas(Long usuarioId) {
        return "/usuarios/" + usuarioId + "/estadisticas";
    }

    @Test
    public void elMenuTieneUnEnlaceAEstadisticas() throws Exception {
        Long ana = registrarYLogear("ana@ua", "Ana");

        mockMvc.perform(get("/usuarios/" + ana + "/tareas"))
                .andExpect(content().string(containsString("href=\"" + estadisticas(ana) + "\"")));
    }

    @Test
    public void sinIniciarSesionNoSePuedenVerLasEstadisticas() throws Exception {
        Long ana = registrar("ana@ua", "Ana");
        when(managerUserSession.usuarioLogeado()).thenReturn(null);

        mockMvc.perform(get(estadisticas(ana)))
                .andExpect(status().isUnauthorized());
    }

    // COS 1
    @Test
    public void laPestanaPersonalMuestraMisContadores() throws Exception {
        // GIVEN 1 completada, 1 vencida y 1 pendiente sin fecha
        Long ana = registrarYLogear("ana@ua", "Ana");
        Long hecha = tareaService.nuevaTareaUsuario(ana, "Hecha").getId();
        tareaService.completaTarea(ana, hecha);
        tareaService.nuevaTareaUsuario(ana, "Vencida", HOY.minusDays(2), null);
        tareaService.nuevaTareaUsuario(ana, "Sin fecha");

        // WHEN / THEN (1 de 3 = 33 %)
        mockMvc.perform(get(estadisticas(ana)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-kpi=\"pendientes\">2</strong>")))
                .andExpect(content().string(containsString("data-kpi=\"completadas\">1</strong>")))
                .andExpect(content().string(containsString("data-kpi=\"vencidas\">1</strong>")))
                .andExpect(content().string(containsString("data-kpi=\"porcentaje\">33%</strong>")));
    }

    @Test
    public void muestraElTiempoEstimadoPendienteEnHorasYMinutos() throws Exception {
        Long ana = registrarYLogear("ana@ua", "Ana");
        tareaService.nuevaTareaUsuario(ana, "Estudiar", null, null, 75);

        mockMvc.perform(get(estadisticas(ana)))
                .andExpect(content().string(containsString("data-kpi=\"tiempo\">1 h 15 min</strong>")));
    }

    // COS 2
    @Test
    public void elGraficoDeBarrasTieneLasCompletadasDeCadaDia() throws Exception {
        // GIVEN 2 tareas completadas el lunes 7
        Long ana = registrarYLogear("ana@ua", "Ana");
        Long t1 = tareaService.nuevaTareaUsuario(ana, "T1").getId();
        Long t2 = tareaService.nuevaTareaUsuario(ana, "T2").getId();
        fijarFecha(HOY.minusDays(2));
        tareaService.completaTarea(ana, t1);
        tareaService.completaTarea(ana, t2);
        fijarFecha(HOY);

        // WHEN / THEN
        mockMvc.perform(get(estadisticas(ana)))
                .andExpect(content().string(containsString("id=\"grafico-dias\"")))
                .andExpect(content().string(containsString("data-etiqueta=\"Lun 7\" data-valor=\"2\"")))
                .andExpect(content().string(containsString("data-etiqueta=\"Dom 6\" data-valor=\"0\"")));
    }

    // COS 3
    @Test
    public void elGraficoCircularTieneLasPendientesPorPrioridad() throws Exception {
        Long ana = registrarYLogear("ana@ua", "Ana");
        tareaService.nuevaTareaUsuario(ana, "Urgente 1", null, Prioridad.ALTA);
        tareaService.nuevaTareaUsuario(ana, "Urgente 2", null, Prioridad.ALTA);
        tareaService.nuevaTareaUsuario(ana, "Tranquila", null, Prioridad.BAJA);

        mockMvc.perform(get(estadisticas(ana)))
                .andExpect(content().string(containsString("id=\"grafico-prioridad\"")))
                .andExpect(content().string(containsString("data-etiqueta=\"Alta\" data-valor=\"2\"")))
                .andExpect(content().string(containsString("data-etiqueta=\"Media\" data-valor=\"0\"")))
                .andExpect(content().string(containsString("data-etiqueta=\"Baja\" data-valor=\"1\"")));
    }

    // COS 6
    @Test
    public void unUsuarioSinTareasVeTodoACeroYUnMensaje() throws Exception {
        Long ana = registrarYLogear("ana@ua", "Ana");

        mockMvc.perform(get(estadisticas(ana)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Todavía no tienes tareas")))
                .andExpect(content().string(containsString("data-kpi=\"pendientes\">0</strong>")))
                .andExpect(content().string(containsString("data-kpi=\"porcentaje\">0%</strong>")));
    }

    // COS 4
    @Test
    public void laPestanaEquiposSoloOfreceMisEquipos() throws Exception {
        Long ana = registrarYLogear("ana@ua", "Ana");
        Long luis = registrar("luis@ua", "Luis");
        Long mads = equipoService.crearEquipo("MADS").getId();
        equipoService.añadirUsuarioAEquipo(mads, ana);
        Long ajeno = equipoService.crearEquipo("Ajeno").getId();
        equipoService.añadirUsuarioAEquipo(ajeno, luis);

        mockMvc.perform(get(estadisticas(ana) + "?pestana=equipos"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("MADS")))
                .andExpect(content().string(not(containsString("Ajeno"))));
    }

    // COS 4
    @Test
    public void noPuedoVerUnEquipoAjenoAunqueEscribaSuIdEnLaUrl() throws Exception {
        Long ana = registrarYLogear("ana@ua", "Ana");
        Long luis = registrar("luis@ua", "Luis");
        Long ajeno = equipoService.crearEquipo("Ajeno").getId();
        equipoService.añadirUsuarioAEquipo(ajeno, luis);

        mockMvc.perform(get(estadisticas(ana) + "?pestana=equipos&equipo=" + ajeno))
                .andExpect(status().isForbidden());
    }

    // COS 5
    @Test
    public void laPestanaEquiposMuestraLasCompletadasDeCadaMiembro() throws Exception {
        Long ana = registrarYLogear("ana@ua", "Ana");
        Long luis = registrar("luis@ua", "Luis");
        Long mads = equipoService.crearEquipo("MADS").getId();
        equipoService.añadirUsuarioAEquipo(mads, ana);
        equipoService.añadirUsuarioAEquipo(mads, luis);
        Long t1 = tareaService.nuevaTareaEquipo(mads, ana, "Diseño").getId();
        Long t2 = tareaService.nuevaTareaEquipo(mads, ana, "Docker").getId();
        Long t3 = tareaService.nuevaTareaEquipo(mads, luis, "Tests").getId();
        tareaService.nuevaTareaEquipo(mads, luis, "Memoria");
        tareaService.completaTarea(luis, t1);
        tareaService.completaTarea(luis, t2);
        tareaService.completaTarea(ana, t3);

        mockMvc.perform(get(estadisticas(ana) + "?pestana=equipos&equipo=" + mads))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"grafico-miembros\"")))
                .andExpect(content().string(containsString("data-kpi=\"equipo-total\">4</strong>")))
                .andExpect(content().string(containsString("data-kpi=\"equipo-porcentaje\">75%</strong>")))
                .andExpect(content().string(containsString("data-etiqueta=\"Ana\" data-valor=\"1\"")))
                .andExpect(content().string(containsString("data-etiqueta=\"Luis\" data-valor=\"2\"")));
    }

    @Test
    public void sinEquiposLaPestanaEquiposMuestraUnMensaje() throws Exception {
        Long ana = registrarYLogear("ana@ua", "Ana");

        mockMvc.perform(get(estadisticas(ana) + "?pestana=equipos"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Aún no perteneces a ningún equipo")));
    }
}