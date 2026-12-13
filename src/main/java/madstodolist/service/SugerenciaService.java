package madstodolist.service;

import madstodolist.dto.Sugerencia;
import madstodolist.dto.TareaData;
import madstodolist.model.Prioridad;

import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;

// 024 · ¿Qué hago ahora? Heurística explicable (sin IA): cada tarea pendiente
// recibe puntos por cada regla y se sugieren de más a menos puntos.
@Service
public class SugerenciaService {

    // Inyectados por Spring. En los tests unitarios (new SugerenciaService()) quedan a null,
    // y no pasa nada porque clasificar() no los usa.
    @Autowired
    private TareaService tareaService;

    @Autowired
    private Clock clock;

    // Niveles de urgencia según la fecha límite. Van de 100 en 100 para que la fecha
    // pese siempre más que la prioridad, que suma como mucho 30 (COS 2).
    enum Urgencia {
        VENCIDA(500), HOY(400), MANANA(300), PROXIMOS_7_DIAS(200), MAS_ADELANTE(100), SIN_FECHA(0);

        private final int puntos;

        Urgencia(int puntos) {
            this.puntos = puntos;
        }

        int getPuntos() {
            return puntos;
        }

        static Urgencia de(LocalDate fechaLimite, LocalDate hoy) {
            if (fechaLimite == null) {
                return SIN_FECHA;
            }
            long dias = ChronoUnit.DAYS.between(hoy, fechaLimite);
            if (dias < 0) return VENCIDA;
            if (dias == 0) return HOY;
            if (dias == 1) return MANANA;
            if (dias <= 7) return PROXIMOS_7_DIAS;
            return MAS_ADELANTE;
        }
    }
    
    // Extra por estar en Mi día. Menor que el salto entre prioridades (10):
    // desempata, pero no pasa por delante de una tarea más prioritaria.
    static final int PUNTOS_MI_DIA = 5;

    private static final DateTimeFormatter DIA_MES = DateTimeFormatter.ofPattern("dd/MM");

    // 1º más puntos.
    // 2º a igualdad, la más corta ("victoria rápida"); las que no tienen estimación
    //    no suman este punto, así que van detrás.
    // 3º desempate: la más antigua (id más bajo = se creó antes).
    private static final Comparator<Sugerencia> ORDEN =
            Comparator.comparingInt(Sugerencia::getPuntos).reversed()
                    .thenComparing((Sugerencia s) -> s.getTarea().getTiempoEstimado(),
                            Comparator.nullsLast(Comparator.<Integer>naturalOrder()))
                    .thenComparing((Sugerencia s) -> s.getTarea().getId());
    
    // Lo que usa la página: mis tareas personales (allTareasUsuario ya excluye las de
    // equipo y las de otros usuarios) clasificadas con la fecha de hoy según el Clock.
    public List<Sugerencia> sugerencias(Long usuarioId) {
        return clasificar(tareaService.allTareasUsuario(usuarioId), LocalDate.now(clock));
    }

    // Pura: no lee la base de datos ni el reloj (recibe "hoy").
    // Por eso sus reglas se prueban con tests unitarios.
    public List<Sugerencia> clasificar(List<TareaData> tareas, LocalDate hoy) {
        return tareas.stream()
                .filter(tarea -> !tarea.isCompletada())
                .map(tarea -> puntuar(tarea, hoy))
                .sorted(ORDEN)
                .collect(Collectors.toList());
    }

    private Sugerencia puntuar(TareaData tarea, LocalDate hoy) {
        Urgencia urgencia = Urgencia.de(tarea.getFechaLimite(), hoy);
        int prioridad = puntosPrioridad(tarea.getPrioridad());
        // Solo cuenta si está en Mi día HOY (igual que la página Mi día de Toni)
        int miDia = hoy.equals(tarea.getFechaMiDia()) ? PUNTOS_MI_DIA : 0;
        return new Sugerencia(tarea, urgencia.getPuntos(), prioridad, miDia,
                motivos(tarea, urgencia, hoy));
    }

    // Alta > Media > Baja, de 10 en 10. El máximo (30) no llega al salto entre dos urgencias (100).
    private static int puntosPrioridad(Prioridad prioridad) {
        if (prioridad == null) {
            return 0;
        }
        switch (prioridad) {
            case ALTA:  return 30;
            case MEDIA: return 20;
            default:    return 10;
        }
    }

        // Los motivos, en el mismo orden que pesan: fecha, prioridad, Mi día y tiempo.
    // La prioridad baja no se menciona: no es un motivo para hacer la tarea ahora.
    private static List<String> motivos(TareaData tarea, Urgencia urgencia, LocalDate hoy) {
        List<String> motivos = new ArrayList<>();
        String fecha = motivoFecha(urgencia, tarea.getFechaLimite(), hoy);
        if (fecha != null) {
            motivos.add(fecha);
        }
        if (tarea.getPrioridad() == Prioridad.ALTA) {
            motivos.add("tiene prioridad alta");
        } else if (tarea.getPrioridad() == Prioridad.MEDIA) {
            motivos.add("tiene prioridad media");
        }
        if (hoy.equals(tarea.getFechaMiDia())) {
            motivos.add("la tienes en Mi día");
        }
        if (tarea.getTiempoEstimado() != null) {
            motivos.add("te llevará " + duracion(tarea.getTiempoEstimado()));
        }
        return motivos;
    }

        // El nivel lo decide Urgencia.de() (un único sitio con la regla de los días);
    // aquí solo se pone en palabras.
    private static String motivoFecha(Urgencia urgencia, LocalDate fechaLimite, LocalDate hoy) {
        if (urgencia == Urgencia.SIN_FECHA) {
            return null;
        }
        long dias = ChronoUnit.DAYS.between(hoy, fechaLimite);
        switch (urgencia) {
            case VENCIDA:         return dias == -1 ? "venció ayer" : "lleva " + (-dias) + " días vencida";
            case HOY:             return "vence hoy";
            case MANANA:          return "vence mañana";
            case PROXIMOS_7_DIAS: return "vence en " + dias + " días";
            default:              return "vence el " + fechaLimite.format(DIA_MES);
        }
    }

    // 25 -> "unos 25 min"   90 -> "1 h 30 min"   120 -> "2 h"
    private static String duracion(int minutos) {
        if (minutos < 60) {
            return "unos " + minutos + " min";
        }
        int horas = minutos / 60;
        int resto = minutos % 60;
        return resto == 0 ? horas + " h" : horas + " h " + resto + " min";
    }
}