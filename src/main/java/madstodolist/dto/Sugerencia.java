package madstodolist.dto;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

// 024 · Una tarea pendiente con la puntuación que le da la heurística de "¿Qué hago ahora?".
// Guardamos los puntos de cada regla por separado y los motivos para poder explicar la sugerencia.
public class Sugerencia {

    private final TareaData tarea;
    private final int puntosUrgencia;
    private final int puntosPrioridad;
    private final int puntosMiDia;
    private final List<String> motivos;

    public Sugerencia(TareaData tarea, int puntosUrgencia, int puntosPrioridad, int puntosMiDia,
                      List<String> motivos) {
        this.tarea = tarea;
        this.puntosUrgencia = puntosUrgencia;
        this.puntosPrioridad = puntosPrioridad;
        this.puntosMiDia = puntosMiDia;
        this.motivos = Collections.unmodifiableList(new ArrayList<>(motivos));
    }

    public TareaData getTarea() { return tarea; }

    public int getPuntosUrgencia() { return puntosUrgencia; }

    public int getPuntosPrioridad() { return puntosPrioridad; }

    public int getPuntosMiDia() { return puntosMiDia; }

    public int getPuntos() { return puntosUrgencia + puntosPrioridad + puntosMiDia; }

    public List<String> getMotivos() { return motivos; }

    // "porque vence mañana, tiene prioridad alta y te llevará unos 25 min"
    public String getExplicacion() {
        if (motivos.isEmpty()) {
            // Ha ganado por el desempate: no hay nada más urgente entre las que quedan
            return "porque es la más antigua de las que quedan";
        }
        return "porque " + unir(motivos);
    }

    // "Te sugiero Entregar informe porque vence mañana, ..."
    public String getTexto() {
        return "Te sugiero " + tarea.getTitulo() + " " + getExplicacion();
    }

    // ["a"] -> "a"   ["a", "b", "c"] -> "a, b y c"
    private static String unir(List<String> partes) {
        if (partes.size() == 1) {
            return partes.get(0);
        }
        String menosLaUltima = String.join(", ", partes.subList(0, partes.size() - 1));
        return menosLaUltima + " y " + partes.get(partes.size() - 1);
    }
}