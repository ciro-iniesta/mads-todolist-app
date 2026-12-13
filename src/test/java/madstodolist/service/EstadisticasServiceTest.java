package madstodolist.service;

import madstodolist.dto.EstadisticasPersonales;
import madstodolist.dto.UsuarioData;
import madstodolist.model.EstadoTarea;
import madstodolist.model.Prioridad;
import madstodolist.dto.EstadisticasEquipo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.jdbc.Sql;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

// 033 · Estadísticas personales y de equipo (capa de servicio).
@SpringBootTest
@Sql(scripts = "/clean-db.sql")
public class EstadisticasServiceTest {

    @Autowired
    private EstadisticasService estadisticasService;

    @Autowired
    private TareaService tareaService;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private EquipoService equipoService;

    @MockBean
    private Clock clock;

    // Miércoles 9 de diciembre de 2026
    private static final LocalDate HOY = LocalDate.of(2026, 12, 9);

    @BeforeEach
    public void fijarReloj() {
        fijarFecha(HOY);
    }

    // Cambiar la fecha "de hoy" nos permite completar tareas en días distintos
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

    private Long nuevaTarea(Long usuarioId, String titulo) {
        return tareaService.nuevaTareaUsuario(usuarioId, titulo).getId();
    }

    //
    // Personales
    //

    // COS 1
    @Test
    public void losContadoresCoincidenConMisTareasPersonales() {
        // GIVEN 4 tareas personales de Ana
        Long ana = registrar("ana@ua", "Ana");
        Long hecha = tareaService.nuevaTareaUsuario(ana, "Hecha", HOY.minusDays(5), null).getId();
        tareaService.completaTarea(ana, hecha);                              // completada (no vencida)
        tareaService.nuevaTareaUsuario(ana, "Vencida", HOY.minusDays(2), null); // pendiente y vencida
        tareaService.nuevaTareaUsuario(ana, "Vence hoy", HOY, null);            // pendiente, aún no vencida
        Long enCurso = nuevaTarea(ana, "En curso");
        tareaService.cambiarEstado(ana, enCurso, EstadoTarea.EN_CURSO);       // en curso cuenta como pendiente

        // y tareas que NO deben contar: una de otro usuario y una de equipo
        Long luis = registrar("luis@ua", "Luis");
        nuevaTarea(luis, "Ajena");
        Long equipo = equipoService.crearEquipo("MADS").getId();
        equipoService.añadirUsuarioAEquipo(equipo, ana);
        tareaService.nuevaTareaEquipo(equipo, ana, "De equipo");

        // WHEN
        EstadisticasPersonales estadisticas = estadisticasService.personales(ana);

        // THEN
        assertThat(estadisticas.getPendientes()).isEqualTo(3);
        assertThat(estadisticas.getCompletadas()).isEqualTo(1);
        assertThat(estadisticas.getVencidas()).isEqualTo(1);
        assertThat(estadisticas.getPorcentajeCompletado()).isEqualTo(25);
        assertThat(estadisticas.isSinTareas()).isFalse();
    }

    @Test
    public void sumaLosMinutosEstimadosSoloDeLasPendientes() {
        // GIVEN
        Long ana = registrar("ana@ua", "Ana");
        tareaService.nuevaTareaUsuario(ana, "Leer tema 5", null, null, 30);
        tareaService.nuevaTareaUsuario(ana, "Hacer test", null, null, 45);
        tareaService.nuevaTareaUsuario(ana, "Sin estimación", null, null, null);
        Long hecha = tareaService.nuevaTareaUsuario(ana, "Ya hecha", null, null, 60).getId();
        tareaService.completaTarea(ana, hecha);

        // WHEN / THEN 30 + 45 (la hecha no cuenta y la que no tiene estimación suma 0)
        assertThat(estadisticasService.personales(ana).getMinutosPendientes()).isEqualTo(75);
    }

    // COS 2
    @Test
    public void cuentaLasCompletadasEnCadaUnoDeLosUltimos7Dias() {
        // GIVEN 5 tareas completadas en días distintos
        Long ana = registrar("ana@ua", "Ana");
        Long t1 = nuevaTarea(ana, "T1");
        Long t2 = nuevaTarea(ana, "T2");
        Long t3 = nuevaTarea(ana, "T3");
        Long t4 = nuevaTarea(ana, "T4");
        Long t5 = nuevaTarea(ana, "T5");

        fijarFecha(HOY.minusDays(7));   // 2/12: fuera de los últimos 7 días
        tareaService.completaTarea(ana, t1);
        fijarFecha(HOY.minusDays(6));   // 3/12: primer día del gráfico
        tareaService.completaTarea(ana, t2);
        fijarFecha(HOY.minusDays(2));   // 7/12: dos tareas
        tareaService.completaTarea(ana, t3);
        tareaService.completaTarea(ana, t4);
        fijarFecha(HOY);                // 9/12: hoy
        tareaService.completaTarea(ana, t5);

        // WHEN
        EstadisticasPersonales estadisticas = estadisticasService.personales(ana);

        // THEN de hace 6 días a hoy, con 0 en los días sin tareas
        assertThat(estadisticas.getEtiquetasDias())
                .containsExactly("Jue 3", "Vie 4", "Sáb 5", "Dom 6", "Lun 7", "Mar 8", "Mié 9");
        assertThat(estadisticas.getCompletadasUltimosDias())
                .containsExactly(1L, 0L, 0L, 0L, 2L, 0L, 1L);
    }

    // COS 3
    @Test
    public void agrupaLasPendientesPorPrioridad() {
        // GIVEN
        Long ana = registrar("ana@ua", "Ana");
        tareaService.nuevaTareaUsuario(ana, "Urgente 1", null, Prioridad.ALTA);
        tareaService.nuevaTareaUsuario(ana, "Urgente 2", null, Prioridad.ALTA);
        tareaService.nuevaTareaUsuario(ana, "Cuando pueda", null, Prioridad.BAJA);
        Long hecha = tareaService.nuevaTareaUsuario(ana, "Urgente hecha", null, Prioridad.ALTA).getId();
        tareaService.completaTarea(ana, hecha);

        // WHEN
        EstadisticasPersonales estadisticas = estadisticasService.personales(ana);

        // THEN siempre las tres prioridades, en orden, con 0 si no hay
        assertThat(estadisticas.getEtiquetasPrioridad()).containsExactly("Alta", "Media", "Baja");
        assertThat(estadisticas.getPendientesPorPrioridad()).containsExactly(2L, 0L, 1L);
    }

    // COS 6
    @Test
    public void unUsuarioSinTareasTieneTodoACero() {
        // GIVEN
        Long ana = registrar("ana@ua", "Ana");

        // WHEN
        EstadisticasPersonales estadisticas = estadisticasService.personales(ana);

        // THEN sin dividir entre 0 ni fallar
        assertThat(estadisticas.isSinTareas()).isTrue();
        assertThat(estadisticas.getPendientes()).isZero();
        assertThat(estadisticas.getCompletadas()).isZero();
        assertThat(estadisticas.getVencidas()).isZero();
        assertThat(estadisticas.getMinutosPendientes()).isZero();
        assertThat(estadisticas.getPorcentajeCompletado()).isZero();
        assertThat(estadisticas.getCompletadasUltimosDias()).hasSize(7).containsOnly(0L);
        assertThat(estadisticas.getPendientesPorPrioridad()).containsOnly(0L);
    }

    @Test
    public void lasEstadisticasDeUnUsuarioInexistenteLanzanExcepcion() {
        assertThatThrownBy(() -> estadisticasService.personales(999L))
                .isInstanceOf(EstadisticasServiceException.class);
    }

        //
    // Equipo
    //

    // COS 5
    @Test
    public void cuentaLasTareasCompletadasPorCadaMiembroDelEquipo() {
        // GIVEN un equipo con Ana, Luis y Marta
        Long ana = registrar("ana@ua", "Ana");
        Long luis = registrar("luis@ua", "Luis");
        Long marta = registrar("marta@ua", "Marta");
        Long equipo = equipoService.crearEquipo("MADS").getId();
        equipoService.añadirUsuarioAEquipo(equipo, ana);
        equipoService.añadirUsuarioAEquipo(equipo, luis);
        equipoService.añadirUsuarioAEquipo(equipo, marta);

        Long diseño = tareaService.nuevaTareaEquipo(equipo, ana, "Diseño").getId();
        Long tests = tareaService.nuevaTareaEquipo(equipo, ana, "Tests").getId();
        Long docker = tareaService.nuevaTareaEquipo(equipo, luis, "Docker").getId();
        tareaService.nuevaTareaEquipo(equipo, marta, "Memoria");      // pendiente
        tareaService.completaTarea(luis, diseño);   // la creó Ana pero la completa Luis
        tareaService.completaTarea(ana, tests);
        tareaService.completaTarea(luis, docker);

        // y tareas que NO deben contar: otro equipo y tareas personales
        Long otro = equipoService.crearEquipo("Otro").getId();
        equipoService.añadirUsuarioAEquipo(otro, ana);
        Long ajena = tareaService.nuevaTareaEquipo(otro, ana, "Ajena").getId();
        tareaService.completaTarea(ana, ajena);
        Long personal = nuevaTarea(ana, "Personal");
        tareaService.completaTarea(ana, personal);

        // WHEN
        EstadisticasEquipo estadisticas = estadisticasService.deEquipo(equipo, ana);

        // THEN
        assertThat(estadisticas.getNombre()).isEqualTo("MADS");
        assertThat(estadisticas.getTotal()).isEqualTo(4);
        assertThat(estadisticas.getCompletadas()).isEqualTo(3);
        assertThat(estadisticas.getPorcentajeCompletado()).isEqualTo(75);
        // todos los miembros (también quien lleva 0), ordenados por nombre
        assertThat(estadisticas.getNombresMiembros()).containsExactly("Ana", "Luis", "Marta");
        assertThat(estadisticas.getCompletadasMiembros()).containsExactly(1L, 2L, 0L);
    }

    // COS 4
    @Test
    public void noPuedoVerLasEstadisticasDeUnEquipoDelQueNoSoyMiembro() {
        // GIVEN
        Long ana = registrar("ana@ua", "Ana");
        Long luis = registrar("luis@ua", "Luis");
        Long equipo = equipoService.crearEquipo("MADS").getId();
        equipoService.añadirUsuarioAEquipo(equipo, luis);

        // WHEN / THEN
        assertThatThrownBy(() -> estadisticasService.deEquipo(equipo, ana))
                .isInstanceOf(EstadisticasServiceException.class);
    }

    @Test
    public void lasEstadisticasDeUnEquipoInexistenteLanzanExcepcion() {
        Long ana = registrar("ana@ua", "Ana");

        assertThatThrownBy(() -> estadisticasService.deEquipo(999L, ana))
                .isInstanceOf(EstadisticasServiceException.class);
    }

    // COS 6 (en equipo)
    @Test
    public void unEquipoSinTareasTieneTodoACero() {
        // GIVEN
        Long ana = registrar("ana@ua", "Ana");
        Long equipo = equipoService.crearEquipo("MADS").getId();
        equipoService.añadirUsuarioAEquipo(equipo, ana);

        // WHEN
        EstadisticasEquipo estadisticas = estadisticasService.deEquipo(equipo, ana);

        // THEN
        assertThat(estadisticas.isSinTareas()).isTrue();
        assertThat(estadisticas.getTotal()).isZero();
        assertThat(estadisticas.getPorcentajeCompletado()).isZero();
        assertThat(estadisticas.getNombresMiembros()).containsExactly("Ana");
        assertThat(estadisticas.getCompletadasMiembros()).containsExactly(0L);
    }
}