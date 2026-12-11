package madstodolist.service;

import madstodolist.dto.Sugerencia;
import madstodolist.dto.UsuarioData;
import madstodolist.model.Prioridad;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.jdbc.Sql;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

// 024 · ¿Qué hago ahora? con las tareas reales de la base de datos y la fecha del Clock.
@SpringBootTest
@Sql(scripts = "/clean-db.sql")
public class SugerenciaServiceBDTest {

    @Autowired
    private SugerenciaService sugerenciaService;

    @Autowired
    private TareaService tareaService;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private EquipoService equipoService;

    @MockBean
    private Clock clock;

    // A propósito NO es la fecha real de hoy: si el servicio usara LocalDate.now()
    // en vez del Clock, el test de "vence hoy" fallaría.
    private static final LocalDate HOY = LocalDate.of(2026, 12, 20);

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

    private List<String> titulos(List<Sugerencia> sugerencias) {
        return sugerencias.stream()
                .map(sugerencia -> sugerencia.getTarea().getTitulo())
                .collect(Collectors.toList());
    }

    // COS 7
    @Test
    public void soloSugiereMisTareasPersonalesPendientes() {
        // GIVEN una tarea pendiente de Ana y otras que NO deben salir
        Long ana = registrar("ana@ua");
        tareaService.nuevaTareaUsuario(ana, "Mía");
        Long hecha = tareaService.nuevaTareaUsuario(ana, "Ya hecha").getId();
        tareaService.completaTarea(ana, hecha);
        Long luis = registrar("luis@ua");
        tareaService.nuevaTareaUsuario(luis, "De Luis");
        Long equipo = equipoService.crearEquipo("MADS").getId();
        equipoService.añadirUsuarioAEquipo(equipo, ana);
        tareaService.nuevaTareaEquipo(equipo, ana, "Del equipo");

        // WHEN / THEN
        assertThat(titulos(sugerenciaService.sugerencias(ana))).containsExactly("Mía");
    }

    @Test
    public void usaLaFechaDeHoyDelReloj() {
        Long ana = registrar("ana@ua");
        tareaService.nuevaTareaUsuario(ana, "Para hoy", HOY, Prioridad.BAJA);

        Sugerencia sugerencia = sugerenciaService.sugerencias(ana).get(0);

        assertThat(sugerencia.getExplicacion()).isEqualTo("porque vence hoy");
    }

    // COS 1: la clasificación completa sale de las tareas de la BD
    @Test
    public void ordenaMisTareasConLaHeuristica() {
        Long ana = registrar("ana@ua");
        tareaService.nuevaTareaUsuario(ana, "Sin fecha", null, Prioridad.ALTA);
        tareaService.nuevaTareaUsuario(ana, "Vencida", HOY.minusDays(2), Prioridad.BAJA);
        tareaService.nuevaTareaUsuario(ana, "Mañana", HOY.plusDays(1), Prioridad.MEDIA);

        assertThat(titulos(sugerenciaService.sugerencias(ana)))
                .containsExactly("Vencida", "Mañana", "Sin fecha");
    }

    @Test
    public void lasSugerenciasDeUnUsuarioInexistenteLanzanExcepcion() {
        assertThatThrownBy(() -> sugerenciaService.sugerencias(999L))
                .isInstanceOf(TareaServiceException.class);
    }
}