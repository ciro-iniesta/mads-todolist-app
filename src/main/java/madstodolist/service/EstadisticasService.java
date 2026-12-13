package madstodolist.service;

import madstodolist.dto.EstadisticasPersonales;
import madstodolist.model.EstadoTarea;
import madstodolist.model.Prioridad;
import madstodolist.repository.TareaRepository;
import madstodolist.repository.UsuarioRepository;
import madstodolist.dto.EstadisticasEquipo;
import madstodolist.model.Equipo;
import madstodolist.model.Usuario;
import madstodolist.repository.EquipoRepository;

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
import java.util.Comparator;
import java.util.stream.Collectors;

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
    private EquipoRepository equipoRepository;

    @Autowired
    private Clock clock;

    @Transactional(readOnly = true)
    public EstadisticasPersonales personales(Long usuarioId) {
        if (!usuarioRepository.existsById(usuarioId)) {
            throw new EstadisticasServiceException("El usuario " + usuarioId + " no existe");
        }
        LocalDate hoy = LocalDate.now(clock);
        EstadoTarea hecha = EstadoTarea.HECHA;

        long pendientes = tareaRepository.countByUsuarioIdAndEquipoIsNullAndFechaBorradoIsNullAndEstadoNot(usuarioId,
                hecha);
        long completadas = tareaRepository.countByUsuarioIdAndEquipoIsNullAndFechaBorradoIsNullAndEstado(usuarioId,
                hecha);
        long vencidas = tareaRepository
                .countByUsuarioIdAndEquipoIsNullAndFechaBorradoIsNullAndEstadoNotAndFechaLimiteBefore(usuarioId, hecha,
                        hoy);
        long minutos = tareaRepository.minutosPendientes(usuarioId, hecha);

        // Últimos 7 días (de hace 6 días a hoy). La consulta solo devuelve
        // los días con alguna tarea completada; el resto se rellena con 0.
        LocalDate desde = hoy.minusDays(DIAS_GRAFICO - 1);
        Map<LocalDate, Long> porDia = comoMapa(tareaRepository.completadasPorDia(usuarioId, hecha, desde, hoy));

        List<LocalDate> dias = new ArrayList<>();
        List<Long> completadasPorDia = new ArrayList<>();
        for (int i = 0; i < DIAS_GRAFICO; i++) {
            LocalDate dia = desde.plusDays(i);
            dias.add(dia);
            completadasPorDia.add(porDia.getOrDefault(dia, 0L));
        }

        // Pendientes por prioridad: EnumMap mantiene el orden del enum (Alta, Media,
        // Baja)
        Map<Prioridad, Long> porPrioridad = new EnumMap<>(Prioridad.class);
        for (Prioridad prioridad : Prioridad.values()) {
            porPrioridad.put(prioridad, 0L);
        }
        porPrioridad.putAll(comoMapa(tareaRepository.pendientesPorPrioridad(usuarioId, hecha)));

        return new EstadisticasPersonales(pendientes, completadas, vencidas, minutos,
                dias, completadasPorDia, porPrioridad);
    }

    @Transactional(readOnly = true)
    public EstadisticasEquipo deEquipo(Long equipoId, Long usuarioId) {
        Equipo equipo = equipoRepository.findById(equipoId)
                .orElseThrow(() -> new EstadisticasServiceException("El equipo " + equipoId + " no existe"));
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new EstadisticasServiceException("El usuario " + usuarioId + " no existe"));
        // COS 4: solo se pueden ver las estadísticas de mis equipos
        if (!equipo.getUsuarios().contains(usuario)) {
            throw new EstadisticasServiceException(
                    "El usuario " + usuarioId + " no pertenece al equipo " + equipoId);
        }

        EstadoTarea hecha = EstadoTarea.HECHA;
        long total = tareaRepository.countByEquipoIdAndFechaBorradoIsNull(equipoId);
        long completadas = tareaRepository.countByEquipoIdAndFechaBorradoIsNullAndEstado(equipoId, hecha);

        // La consulta solo devuelve a quien ha completado alguna; el resto de miembros
        // sale con 0
        Map<Long, Long> porMiembro = comoMapa(tareaRepository.completadasPorMiembro(equipoId, hecha));
        List<EstadisticasEquipo.Miembro> miembros = equipo.getUsuarios().stream()
                .map(miembro -> new EstadisticasEquipo.Miembro(
                        nombreVisible(miembro), porMiembro.getOrDefault(miembro.getId(), 0L)))
                .sorted(Comparator.comparing(EstadisticasEquipo.Miembro::getNombre,
                        String.CASE_INSENSITIVE_ORDER))
                .collect(Collectors.toList());

        return new EstadisticasEquipo(equipo.getId(), equipo.getNombre(), total, completadas, miembros);
    }

    // El nombre es opcional al registrarse: si no hay, mostramos el email
    private String nombreVisible(Usuario usuario) {
        String nombre = usuario.getNombre();
        return nombre != null && !nombre.trim().isEmpty() ? nombre : usuario.getEmail();
    }

    // Las consultas con GROUP BY devuelven filas [clave, número]. Las pasamos a un
    // mapa clave -> número.
    @SuppressWarnings("unchecked")
    private static <K> Map<K, Long> comoMapa(List<Object[]> filas) {
        Map<K, Long> mapa = new HashMap<>();
        for (Object[] fila : filas) {
            mapa.put((K) fila[0], (Long) fila[1]);
        }
        return mapa;
    }
}