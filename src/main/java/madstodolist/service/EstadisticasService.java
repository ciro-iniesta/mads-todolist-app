package madstodolist.service;

import madstodolist.dto.EstadisticasPersonales;
import madstodolist.model.EstadoTarea;
import madstodolist.model.Prioridad;
import madstodolist.repository.TareaRepository;
import madstodolist.repository.UsuarioRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// 033 · Estadísticas personales y de equipo.
// Las cuentas las hace la base de datos (consultas de TareaRepository).
// Aquí solo se rellenan los huecos (días o prioridades sin tareas) y se monta el DTO.
@Service
public class EstadisticasService {

    private static final int DIAS_GRAFICO = 7;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private TareaRepository tareaRepository;

    @Autowired
    private Clock clock;

    @Transactional(readOnly = true)
    public EstadisticasPersonales personales(Long usuarioId) {
        if (!usuarioRepository.existsById(usuarioId)) {
            throw new EstadisticasServiceException("El usuario " + usuarioId + " no existe");
        }
        LocalDate hoy = LocalDate.now(clock);
        EstadoTarea hecha = EstadoTarea.HECHA;

        long pendientes = tareaRepository.countByUsuarioIdAndEquipoIsNullAndEstadoNot(usuarioId, hecha);
        long completadas = tareaRepository.countByUsuarioIdAndEquipoIsNullAndEstado(usuarioId, hecha);
        long vencidas = tareaRepository
                .countByUsuarioIdAndEquipoIsNullAndEstadoNotAndFechaLimiteBefore(usuarioId, hecha, hoy);
        long minutos = tareaRepository.minutosPendientes(usuarioId, hecha);

        // Últimos 7 días (de hace 6 días a hoy). La consulta solo devuelve
        // los días con alguna tarea completada; el resto se rellena con 0.
        LocalDate desde = hoy.minusDays(DIAS_GRAFICO - 1);
        Map<LocalDate, Long> porDia = new HashMap<>();
        for (Object[] fila : tareaRepository.completadasPorDia(usuarioId, hecha, desde, hoy)) {
            porDia.put((LocalDate) fila[0], (Long) fila[1]);
        }
        List<LocalDate> dias = new ArrayList<>();
        List<Long> completadasPorDia = new ArrayList<>();
        for (int i = 0; i < DIAS_GRAFICO; i++) {
            LocalDate dia = desde.plusDays(i);
            dias.add(dia);
            completadasPorDia.add(porDia.getOrDefault(dia, 0L));
        }

        // Pendientes por prioridad: EnumMap mantiene el orden del enum (Alta, Media, Baja)
        Map<Prioridad, Long> porPrioridad = new EnumMap<>(Prioridad.class);
        for (Prioridad prioridad : Prioridad.values()) {
            porPrioridad.put(prioridad, 0L);
        }
        for (Object[] fila : tareaRepository.pendientesPorPrioridad(usuarioId, hecha)) {
            porPrioridad.put((Prioridad) fila[0], (Long) fila[1]);
        }

        return new EstadisticasPersonales(pendientes, completadas, vencidas, minutos,
                dias, completadasPorDia, porPrioridad);
    }
}