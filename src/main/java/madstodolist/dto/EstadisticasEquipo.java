package madstodolist.dto;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

// 033 · Lo que muestra la pestaña "Equipos" para el equipo elegido.
public class EstadisticasEquipo {

    private final Long equipoId;
    private final String nombre;
    private final long total;
    private final long completadas;
    private final List<Miembro> miembros;

    public EstadisticasEquipo(Long equipoId, String nombre, long total, long completadas,
                              List<Miembro> miembros) {
        this.equipoId = equipoId;
        this.nombre = nombre;
        this.total = total;
        this.completadas = completadas;
        this.miembros = Collections.unmodifiableList(new ArrayList<>(miembros));
    }

    public Long getEquipoId() { return equipoId; }

    public String getNombre() { return nombre; }

    public long getTotal() { return total; }

    public long getCompletadas() { return completadas; }

    public boolean isSinTareas() { return total == 0; }

    public int getPorcentajeCompletado() {
        return isSinTareas() ? 0 : (int) Math.round(completadas * 100.0 / total);
    }

    // Para el gráfico de barras: nombres y valores en el mismo orden
    public List<String> getNombresMiembros() {
        return miembros.stream().map(Miembro::getNombre).collect(Collectors.toList());
    }

    public List<Long> getCompletadasMiembros() {
        return miembros.stream().map(Miembro::getCompletadas).collect(Collectors.toList());
    }

    public static class Miembro {
        private final String nombre;
        private final long completadas;

        public Miembro(String nombre, long completadas) {
            this.nombre = nombre;
            this.completadas = completadas;
        }

        public String getNombre() { return nombre; }

        public long getCompletadas() { return completadas; }
    }
}