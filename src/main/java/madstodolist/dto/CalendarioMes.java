package madstodolist.dto;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

// 025 · Rejilla de un mes para la vista de calendario.
// Clase Java pura (sin Spring): calcula las semanas de lunes a domingo, incluidos
// los días del mes anterior y del siguiente que completan la primera y la última
// semana, y coloca cada tarea en el día de su fecha límite. La plantilla solo pinta.
public class CalendarioMes {

    private static final Locale ESPAÑOL = new Locale("es", "ES");

    private final YearMonth mes;
    private final LocalDate hoy;
    private final List<List<DiaCalendario>> semanas;
    private final int totalTareas;

    private CalendarioMes(YearMonth mes, LocalDate hoy, List<List<DiaCalendario>> semanas, int totalTareas) {
        this.mes = mes;
        this.hoy = hoy;
        this.semanas = semanas;
        this.totalTareas = totalTareas;
    }

    // "hoy" se recibe como parámetro para que los tests no dependan del reloj.
    public static CalendarioMes de(YearMonth mes, List<TareaData> tareas, LocalDate hoy) {
        // Tareas agrupadas por día (las que no tienen fecha no pueden estar en el calendario).
        Map<LocalDate, List<TareaData>> tareasPorDia = tareas.stream()
                .filter(tarea -> tarea.getFechaLimite() != null)
                .collect(Collectors.groupingBy(TareaData::getFechaLimite));

        // Del lunes de la primera semana al domingo de la última.
        LocalDate inicio = mes.atDay(1).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate fin = mes.atEndOfMonth().with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY));

        List<List<DiaCalendario>> semanas = new ArrayList<>();
        List<DiaCalendario> semana = new ArrayList<>();
        for (LocalDate fecha = inicio; !fecha.isAfter(fin); fecha = fecha.plusDays(1)) {
            semana.add(new DiaCalendario(
                    fecha,
                    YearMonth.from(fecha).equals(mes),
                    fecha.equals(hoy),
                    tareasPorDia.getOrDefault(fecha, Collections.emptyList())));
            if (semana.size() == 7) {
                semanas.add(semana);
                semana = new ArrayList<>();
            }
        }

        int totalTareas = tareasPorDia.values().stream().mapToInt(List::size).sum();
        return new CalendarioMes(mes, hoy, semanas, totalTareas);
    }

    public YearMonth getMes() {
        return mes;
    }

    public LocalDate getHoy() {
        return hoy;
    }

    public YearMonth getMesAnterior() {
        return mes.minusMonths(1);
    }

    public YearMonth getMesSiguiente() {
        return mes.plusMonths(1);
    }

    public boolean isMesActual() {
        return mes.equals(YearMonth.from(hoy));
    }

    // "Diciembre 2026"
    public String getTitulo() {
        String nombre = mes.getMonth().getDisplayName(TextStyle.FULL, ESPAÑOL);
        return nombre.substring(0, 1).toUpperCase(ESPAÑOL) + nombre.substring(1) + " " + mes.getYear();
    }

    public List<List<DiaCalendario>> getSemanas() {
        return semanas;
    }

    public int getTotalTareas() {
        return totalTareas;
    }

    // Una casilla del calendario.
    public static class DiaCalendario {

        private final LocalDate fecha;
        private final boolean delMes;
        private final boolean hoy;
        private final List<TareaData> tareas;

        DiaCalendario(LocalDate fecha, boolean delMes, boolean hoy, List<TareaData> tareas) {
            this.fecha = fecha;
            this.delMes = delMes;
            this.hoy = hoy;
            this.tareas = tareas;
        }

        public LocalDate getFecha() {
            return fecha;
        }

        public int getNumero() {
            return fecha.getDayOfMonth();
        }

        public boolean isDelMes() {
            return delMes;
        }

        public boolean isHoy() {
            return hoy;
        }

        public boolean isFinDeSemana() {
            DayOfWeek diaSemana = fecha.getDayOfWeek();
            return diaSemana == DayOfWeek.SATURDAY || diaSemana == DayOfWeek.SUNDAY;
        }

        public List<TareaData> getTareas() {
            return tareas;
        }
    }
}