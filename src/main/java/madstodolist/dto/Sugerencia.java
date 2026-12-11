package madstodolist.dto;

// 024 · Una tarea pendiente con la puntuación que le da la heurística de "¿Qué hago ahora?".
// Guardamos los puntos de cada regla por separado para poder explicar la sugerencia.
public class Sugerencia {

    private final TareaData tarea;
    private final int puntosUrgencia;
    private final int puntosPrioridad;
    private final int puntosMiDia;

    public Sugerencia(TareaData tarea, int puntosUrgencia, int puntosPrioridad, int puntosMiDia) {
        this.tarea = tarea;
        this.puntosUrgencia = puntosUrgencia;
        this.puntosPrioridad = puntosPrioridad;
        this.puntosMiDia = puntosMiDia;
    }

    public TareaData getTarea() { return tarea; }

    public int getPuntosUrgencia() { return puntosUrgencia; }

    public int getPuntosPrioridad() { return puntosPrioridad; }

    public int getPuntosMiDia() { return puntosMiDia; }

    public int getPuntos() { return puntosUrgencia + puntosPrioridad + puntosMiDia; }
}