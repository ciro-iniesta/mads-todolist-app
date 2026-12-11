package madstodolist.service;

import madstodolist.dto.Sugerencia;
import madstodolist.dto.TareaData;
import madstodolist.model.Prioridad;
import madstodolist.dto.Sugerencia;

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

        //
    // Ciclo 2 · Prioridad y Mi día
    //

    // COS 3
    @Test
    public void conLaMismaFechaVaAntesLaDePrioridadMasAlta() {
        LocalDate fecha = HOY.plusDays(4);
        TareaData baja = tarea("Baja", fecha, BAJA);
        TareaData media = tarea("Media", fecha, MEDIA);
        TareaData alta = tarea("Alta", fecha, ALTA);

        assertThat(orden(baja, media, alta)).containsExactly("Alta", "Media", "Baja");
    }

    @Test
    public void estarEnMiDiaSumaUnExtra() {
        TareaData normal = tarea("Normal", null, MEDIA);
        TareaData miDia = tarea("En Mi día", null, MEDIA);
        miDia.setFechaMiDia(HOY);

        assertThat(orden(normal, miDia)).containsExactly("En Mi día", "Normal");
    }

    @Test
    public void unaTareaQueEstuvoEnMiDiaOtroDiaNoSumaElExtra() {
        TareaData ayer = tarea("Mi día de ayer", null, MEDIA);
        ayer.setFechaMiDia(HOY.minusDays(1));
        TareaData hoy = tarea("Mi día de hoy", null, MEDIA);
        hoy.setFechaMiDia(HOY);

        assertThat(orden(ayer, hoy)).containsExactly("Mi día de hoy", "Mi día de ayer");
    }

    @Test
    public void elExtraDeMiDiaNoSuperaUnaPrioridadMasAlta() {
        TareaData media = tarea("Media en Mi día", null, MEDIA);
        media.setFechaMiDia(HOY);
        TareaData alta = tarea("Alta", null, ALTA);

        assertThat(orden(media, alta)).containsExactly("Alta", "Media en Mi día");
    }

    @Test
    public void laPuntuacionSumaUrgenciaPrioridadYMiDia() {
        TareaData tarea = tarea("Entregar informe", HOY.plusDays(1), ALTA);
        tarea.setFechaMiDia(HOY);

        Sugerencia sugerencia = sugerenciaService.clasificar(Arrays.asList(tarea), HOY).get(0);

        assertThat(sugerencia.getPuntosUrgencia()).isEqualTo(300);   // vence mañana
        assertThat(sugerencia.getPuntosPrioridad()).isEqualTo(30);   // alta
        assertThat(sugerencia.getPuntosMiDia()).isEqualTo(5);        // está en Mi día
        assertThat(sugerencia.getPuntos()).isEqualTo(335);
    }

        //
    // Ciclo 3 · Tiempo estimado y desempate
    //

    // COS 4
    @Test
    public void conLaMismaFechaYPrioridadVaAntesLaMasCorta() {
        TareaData larga = tarea("Larga", HOY, ALTA);
        larga.setTiempoEstimado(45);
        TareaData corta = tarea("Corta", HOY, ALTA);
        corta.setTiempoEstimado(20);

        assertThat(orden(larga, corta)).containsExactly("Corta", "Larga");
    }

    @Test
    public void lasTareasSinTiempoEstimadoVanDetrasDeLasQueLoTienen() {
        TareaData sinEstimar = tarea("Sin estimar", HOY, ALTA);
        TareaData estimada = tarea("Estimada", HOY, ALTA);
        estimada.setTiempoEstimado(120);

        assertThat(orden(sinEstimar, estimada)).containsExactly("Estimada", "Sin estimar");
    }

    @Test
    public void aIgualdadDeTodoSeSugiereLaMasAntigua() {
        TareaData antigua = tarea("Antigua", null, MEDIA);   // se crea antes: id más bajo
        TareaData nueva = tarea("Nueva", null, MEDIA);

        assertThat(orden(nueva, antigua)).containsExactly("Antigua", "Nueva");
    }

        //
    // Ciclo 4 · Motivos en lenguaje natural
    //

    private Sugerencia primera(TareaData tarea) {
        return sugerenciaService.clasificar(Arrays.asList(tarea), HOY).get(0);
    }

    // COS 5 (el ejemplo de la historia de usuario)
    @Test
    public void laSugerenciaExplicaPorQueEnLenguajeNatural() {
        TareaData tarea = tarea("Entregar informe", HOY.plusDays(1), ALTA);
        tarea.setTiempoEstimado(25);

        assertThat(primera(tarea).getTexto()).isEqualTo(
                "Te sugiero Entregar informe porque vence mañana, tiene prioridad alta y te llevará unos 25 min");
    }

    @Test
    public void elMotivoDeLaFechaDependeDeLaUrgencia() {
        // Con prioridad baja, sin tiempo ni Mi día, solo queda el motivo de la fecha
        assertThat(primera(tarea("A", HOY.minusDays(1), BAJA)).getExplicacion()).isEqualTo("porque venció ayer");
        assertThat(primera(tarea("B", HOY.minusDays(3), BAJA)).getExplicacion()).isEqualTo("porque lleva 3 días vencida");
        assertThat(primera(tarea("C", HOY, BAJA)).getExplicacion()).isEqualTo("porque vence hoy");
        assertThat(primera(tarea("D", HOY.plusDays(5), BAJA)).getExplicacion()).isEqualTo("porque vence en 5 días");
        assertThat(primera(tarea("E", HOY.plusDays(20), BAJA)).getExplicacion()).isEqualTo("porque vence el 31/12");
    }

    @Test
    public void explicaLaPrioridadYQueEstaEnMiDia() {
        TareaData tarea = tarea("Repasar", null, MEDIA);
        tarea.setFechaMiDia(HOY);

        assertThat(primera(tarea).getExplicacion())
                .isEqualTo("porque tiene prioridad media y la tienes en Mi día");
    }

    @Test
    public void elTiempoDeMasDeUnaHoraSeExpresaEnHoras() {
        TareaData horaYMedia = tarea("Hora y media", null, BAJA);
        horaYMedia.setTiempoEstimado(90);
        TareaData dosHoras = tarea("Dos horas", null, BAJA);
        dosHoras.setTiempoEstimado(120);

        assertThat(primera(horaYMedia).getExplicacion()).isEqualTo("porque te llevará 1 h 30 min");
        assertThat(primera(dosHoras).getExplicacion()).isEqualTo("porque te llevará 2 h");
    }

    @Test
    public void sinNingunMotivoDestacadoSeExplicaPorAntiguedad() {
        // Prioridad baja, sin fecha, sin tiempo y fuera de Mi día:
        // gana por el desempate (es la más antigua de las que quedan)
        assertThat(primera(tarea("Ordenar apuntes", null, BAJA)).getExplicacion())
                .isEqualTo("porque es la más antigua de las que quedan");
    }
}