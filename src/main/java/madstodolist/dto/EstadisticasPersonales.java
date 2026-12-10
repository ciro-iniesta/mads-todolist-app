package madstodolist.dto;

import madstodolist.model.Prioridad;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

// 033 · Lo que muestra la pestaña "Personal" de la página de estadísticas.
// Inmutable: el servicio lo crea ya calculado y la vista solo lo lee.
public class EstadisticasPersonales {

    private static final String[] DIAS_SEMANA = {"Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom"};

    private final long pendientes;
    private final long completadas;
    private final long vencidas;
    private final long minutosPendientes;
    private final List<LocalDate> ultimosDias;
    private final List<Long> completadasUltimosDias;
    private final Map<Prioridad, Long> pendientesPorPrioridad;

    public EstadisticasPersonales(long pendientes, long completadas, long vencidas,
                                  long minutosPendientes,
                                  List<LocalDate> ultimosDias, List<Long> completadasUltimosDias,
                                  Map<Prioridad, Long> pendientesPorPrioridad) {
        this.pendientes = pendientes;
        this.completadas = completadas;
        this.vencidas = vencidas;
        this.minutosPendientes = minutosPendientes;
        this.ultimosDias = Collections.unmodifiableList(new ArrayList<>(ultimosDias));
        this.completadasUltimosDias = Collections.unmodifiableList(new ArrayList<>(completadasUltimosDias));
        this.pendientesPorPrioridad = Collections.unmodifiableMap(new EnumMap<>(pendientesPorPrioridad));
    }

    public long getPendientes() { return pendientes; }

    public long getCompletadas() { return completadas; }

    public long getVencidas() { return vencidas; }

    public long getMinutosPendientes() { return minutosPendientes; }

    public long getTotal() { return pendientes + completadas; }

    public boolean isSinTareas() { return getTotal() == 0; }

    // Redondeado a entero. Sin tareas es 0 (y así no dividimos entre 0).
    public int getPorcentajeCompletado() {
        return isSinTareas() ? 0 : (int) Math.round(completadas * 100.0 / getTotal());
    }

    // Para el gráfico de barras: "Lun 7", "Mar 8"...
    public List<String> getEtiquetasDias() {
        return ultimosDias.stream()
                .map(dia -> DIAS_SEMANA[dia.getDayOfWeek().getValue() - 1] + " " + dia.getDayOfMonth())
                .collect(Collectors.toList());
    }

    public List<Long> getCompletadasUltimosDias() { return completadasUltimosDias; }

    // Para el gráfico circular: etiquetas y valores en el mismo orden (Alta, Media, Baja)
    public List<String> getEtiquetasPrioridad() {
        return pendientesPorPrioridad.keySet().stream()
                .map(Prioridad::getEtiqueta)
                .collect(Collectors.toList());
    }

    public List<Long> getPendientesPorPrioridad() {
        return new ArrayList<>(pendientesPorPrioridad.values());
    }

    // "1 h 15 min", o solo "45 min" si es menos de una hora
    public String getTiempoPendiente() {
        long horas = minutosPendientes / 60;
        long minutos = minutosPendientes % 60;
        return horas == 0 ? minutos + " min" : horas + " h " + minutos + " min";
    }
}