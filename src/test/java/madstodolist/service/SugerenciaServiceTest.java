package madstodolist.service;

import madstodolist.dto.TareaData;
import madstodolist.model.Prioridad;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

import static madstodolist.model.Prioridad.*;
import static org.assertj.core.api.Assertions.assertThat;

// 024 · ¿Qué hago ahora? Tests UNITARIOS de cada regla de la heurística.
// Sin @SpringBootTest: SugerenciaService.clasificar() es pura (recibe las tareas y
// la fecha de hoy), así que la creamos con new y los tests tardan milisegundos.
public class SugerenciaServiceTest {

    // Viernes 11 de diciembre de 2026
    private static final LocalDate HOY = LocalDate.of(2026, 12, 11);

    private final SugerenciaService sugerenciaService = new SugerenciaService();

    // Los ids crecen según se crean las tareas: id más bajo = tarea más antigua
    private long siguienteId = 1;

    private TareaData tarea(String titulo, LocalDate fechaLimite, Prioridad prioridad) {
        TareaData tarea = new TareaData();
        tarea.setId(siguienteId++);
        tarea.setTitulo(titulo);
        tarea.setFechaLimite(fechaLimite);
        tarea.setPrioridad(prioridad);
        return tarea;
    }

    // Títulos en el orden en que se sugerirían
    private List<String> orden(TareaData... tareas) {
        return sugerenciaService.clasificar(Arrays.asList(tareas), HOY).stream()
                .map(sugerencia -> sugerencia.getTarea().getTitulo())
                .collect(Collectors.toList());
    }

    //
    // Ciclo 1 · Urgencia por fecha límite
    //

    // COS 2
    @Test
    public void unaTareaVencidaVaAntesQueOtraQueVenceMasTardeAunqueTengaMenosPrioridad() {
        TareaData mañana = tarea("Vence mañana", HOY.plusDays(1), ALTA);
        TareaData vencida = tarea("Vencida", HOY.minusDays(3), BAJA);

        assertThat(orden(mañana, vencida)).containsExactly("Vencida", "Vence mañana");
    }

    @Test
    public void laUrgenciaVaDeVencidaHastaSinFecha() {
        // GIVEN una tarea de cada nivel, desordenadas (todas con la misma prioridad)
        TareaData sinFecha = tarea("Sin fecha", null, MEDIA);
        TareaData cincoDias = tarea("Dentro de 5 días", HOY.plusDays(5), MEDIA);
        TareaData hoy = tarea("Vence hoy", HOY, MEDIA);
        TareaData sieteDias = tarea("Dentro de 7 días", HOY.plusDays(7), MEDIA);
        TareaData vencida = tarea("Vencida", HOY.minusDays(1), MEDIA);
        TareaData ochoDias = tarea("Dentro de 8 días", HOY.plusDays(8), MEDIA);
        TareaData mañana = tarea("Vence mañana", HOY.plusDays(1), MEDIA);

        // WHEN / THEN vencida > hoy > mañana > próximos 7 días > más adelante > sin fecha
        assertThat(orden(sinFecha, cincoDias, hoy, sieteDias, vencida, ochoDias, mañana))
                .containsExactly("Vencida", "Vence hoy", "Vence mañana",
                        "Dentro de 5 días", "Dentro de 7 días", "Dentro de 8 días", "Sin fecha");
    }

    // COS 7
    @Test
    public void nuncaSugiereTareasCompletadas() {
        TareaData hecha = tarea("Ya hecha", HOY.minusDays(1), ALTA);
        hecha.setCompletada(true);
        TareaData pendiente = tarea("Pendiente", null, BAJA);

        assertThat(orden(hecha, pendiente)).containsExactly("Pendiente");
    }

    // COS 8
    @Test
    public void sinTareasPendientesNoHaySugerencias() {
        TareaData hecha = tarea("Ya hecha", HOY, ALTA);
        hecha.setCompletada(true);

        assertThat(sugerenciaService.clasificar(Arrays.asList(hecha), HOY)).isEmpty();
        assertThat(sugerenciaService.clasificar(Collections.emptyList(), HOY)).isEmpty();
    }
}