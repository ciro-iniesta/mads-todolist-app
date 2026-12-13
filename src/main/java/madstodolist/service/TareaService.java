package madstodolist.service;

import madstodolist.model.Equipo;
import madstodolist.model.EstadoTarea;
import madstodolist.model.Tarea;
import madstodolist.repository.EquipoRepository;
import madstodolist.repository.TareaRepository;
import madstodolist.model.Usuario;
import madstodolist.repository.UsuarioRepository;
import madstodolist.dto.TareaData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.modelmapper.ModelMapper;
import madstodolist.model.Prioridad;
import java.time.LocalDate;
import java.time.Clock;
import java.time.YearMonth;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import java.util.Objects;
import java.util.stream.Collectors;

import java.time.LocalDateTime;

@Service
public class TareaService {

    Logger logger = LoggerFactory.getLogger(TareaService.class);

    @Autowired
    private UsuarioRepository usuarioRepository;
    @Autowired
    private TareaRepository tareaRepository;
    @Autowired
    private EquipoRepository equipoRepository;
    @Autowired
    private ModelMapper modelMapper;

    @Autowired
    private Clock clock;

    private void validarTiempoEstimado(Integer minutos) {
        if (minutos != null && (minutos < 1 || minutos > 1440)) {
            throw new TareaServiceException("El tiempo estimado debe estar entre 1 y 1440 minutos");
        }
    }

    @Transactional
    public TareaData nuevaTareaUsuario(Long idUsuario, String tituloTarea) {
        return nuevaTareaUsuario(idUsuario, tituloTarea, null, null);
    }

    @Transactional
    public TareaData nuevaTareaUsuario(Long idUsuario, String tituloTarea,
            LocalDate fechaLimite, Prioridad prioridad) {
        return nuevaTareaUsuario(idUsuario, tituloTarea, fechaLimite, prioridad, null);
    }

    @Transactional
    public TareaData nuevaTareaUsuario(Long idUsuario, String tituloTarea,
            LocalDate fechaLimite, Prioridad prioridad, Integer tiempoEstimado) {
        validarTiempoEstimado(tiempoEstimado);
        logger.debug("Añadiendo tarea " + tituloTarea + " al usuario " + idUsuario);
        Usuario usuario = usuarioRepository.findById(idUsuario).orElse(null);
        if (usuario == null) {
            throw new TareaServiceException("Usuario " + idUsuario + " no existe al crear tarea " + tituloTarea);
        }
        Tarea tarea = new Tarea(usuario, tituloTarea);
        tarea.setFechaLimite(fechaLimite);
        tarea.setPrioridad(prioridad);
        tarea.setTiempoEstimado(tiempoEstimado);
        tareaRepository.save(tarea);
        return modelMapper.map(tarea, TareaData.class);
    }

    @Transactional(readOnly = true)
    public List<TareaData> allTareasUsuario(Long idUsuario) {
        logger.debug("Devolviendo todas las tareas del usuario " + idUsuario);
        Usuario usuario = usuarioRepository.findById(idUsuario).orElse(null);
        if (usuario == null) {
            throw new TareaServiceException("Usuario " + idUsuario + " no existe al listar tareas ");
        }
        // Hacemos uso de Java Stream API para mapear la lista de entidades a DTOs.
        // Mis tareas = personales (sin equipo) + tareas de equipo que me han asignado
        List<Tarea> propias = new ArrayList<>(tareaRepository.findByAsignadoId(idUsuario));
        usuario.getTareas().stream()
                .filter(tarea -> tarea.getEquipo() == null && tarea.getFechaBorrado() == null)
                .forEach(propias::add);

        List<TareaData> tareas = propias.stream()
                .filter(tarea -> tarea.getFechaBorrado() == null)
                .map(tarea -> modelMapper.map(tarea, TareaData.class))
                .collect(Collectors.toList());
        // Ordenamos la lista por id de tarea
        Collections.sort(tareas, (a, b) -> a.getId() < b.getId() ? -1 : a.getId() == b.getId() ? 0 : 1);
        return tareas;
    }

    @Transactional(readOnly = true)
    public List<TareaData> buscarTareasUsuario(Long idUsuario, String texto) {
        List<TareaData> tareas = allTareasUsuario(idUsuario);

        if (texto == null || texto.trim().isEmpty()) {
            return tareas;
        }

        String filtro = texto.trim().toLowerCase(java.util.Locale.ROOT);

        return tareas.stream()
                .filter(tarea -> tarea.getTitulo()
                        .toLowerCase(java.util.Locale.ROOT)
                        .contains(filtro))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<TareaData> tareasMiDia(Long usuarioId) {
        LocalDate hoy = LocalDate.now(clock);
        if (!usuarioRepository.existsById(usuarioId)) {
            throw new TareaServiceException("Usuario " + usuarioId + " no existe al listar tareas ");
        }
        return tareaRepository.tareasDeMiDia(usuarioId, hoy).stream()
                .map(tarea -> modelMapper.map(tarea, TareaData.class))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public long totalPrevistoMiDia(Long usuarioId) {
        return tareasMiDia(usuarioId).stream()
                .filter(tarea -> !tarea.isCompletada() && tarea.getTiempoEstimado() != null)
                .mapToLong(TareaData::getTiempoEstimado)
                .sum();
    }

    // 025 · Calendario: tareas del usuario cuya fecha límite cae en el mes
    // indicado.
    // El filtro lo hace la base de datos; las tareas sin fecha nunca entran (NULL
    // BETWEEN = falso).
    @Transactional(readOnly = true)
    public List<TareaData> tareasDelMes(Long idUsuario, YearMonth mes) {
        if (!usuarioRepository.existsById(idUsuario)) {
            throw new TareaServiceException("Usuario " + idUsuario + " no existe al listar tareas");
        }
        return tareaRepository
                .tareasDelMes(idUsuario, mes.atDay(1), mes.atEndOfMonth())
                .stream()
                .map(tarea -> modelMapper.map(tarea, TareaData.class))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public TareaData findById(Long tareaId) {
        logger.debug("Buscando tarea " + tareaId);
        Tarea tarea = tareaRepository.findById(tareaId).orElse(null);
        if (tarea == null)
            return null;
        TareaData tareaData = modelMapper.map(tarea, TareaData.class);
        if (tarea.getEquipo() != null) {
            tareaData.setEquipoId(tarea.getEquipo().getId());
        }
        return tareaData;
    }

    @Transactional
    public TareaData modificaTarea(Long idTarea, String nuevoTitulo) {
        if (nuevoTitulo == null || nuevoTitulo.trim().isEmpty()) {
            throw new TareaServiceException("El título de la tarea no puede estar vacío");
        }

        Tarea tarea = tareaRepository.findById(idTarea)
                .orElseThrow(() -> new TareaServiceException("No existe tarea con id " + idTarea));

        tarea.setTitulo(nuevoTitulo.trim());
        tareaRepository.save(tarea);

        TareaData tareaData = modelMapper.map(tarea, TareaData.class);
        if (tarea.getEquipo() != null) {
            tareaData.setEquipoId(tarea.getEquipo().getId());
        }
        return tareaData;
    }

    @Transactional
    public TareaData modificaTarea(Long idTarea, String nuevoTitulo,
            LocalDate nuevaFechaLimite, Prioridad nuevaPrioridad) {
        logger.debug("Modificando tarea " + idTarea + " - " + nuevoTitulo);
        if (nuevoTitulo == null || nuevoTitulo.trim().isEmpty()) {
            throw new TareaServiceException("El título de la tarea no puede estar vacío");
        }
        Tarea tarea = tareaRepository.findById(idTarea)
                .orElseThrow(() -> new TareaServiceException("No existe tarea con id " + idTarea));

        tarea.setTitulo(nuevoTitulo.trim());
        tarea.setFechaLimite(nuevaFechaLimite);
        tarea.setPrioridad(nuevaPrioridad);
        tarea = tareaRepository.save(tarea);

        TareaData tareaData = modelMapper.map(tarea, TareaData.class);
        if (tarea.getEquipo() != null) {
            tareaData.setEquipoId(tarea.getEquipo().getId());
        }
        return tareaData;
    }

    @Transactional
    public TareaData modificaTarea(Long idTarea, String titulo, LocalDate fechaLimite,
            Prioridad prioridad, Integer tiempoEstimado) {
        validarTiempoEstimado(tiempoEstimado);
        modificaTarea(idTarea, titulo, fechaLimite, prioridad);
        Tarea tarea = tareaRepository.findById(idTarea).get();
        tarea.setTiempoEstimado(tiempoEstimado);
        return modelMapper.map(tarea, TareaData.class);
    }

    @Transactional
    public void borraTarea(Long idTarea) {
        logger.debug("Enviando tarea a la papelera " + idTarea);
        Tarea tarea = tareaRepository.findById(idTarea).orElse(null);
        if (tarea == null) {
            throw new TareaServiceException("No existe tarea con id " + idTarea);
        }
        tarea.setFechaBorrado(LocalDateTime.now(clock));
        tareaRepository.save(tarea);
    }

    @Transactional
    public boolean usuarioContieneTarea(Long usuarioId, Long tareaId) {
        Tarea tarea = tareaRepository.findById(tareaId).orElse(null);
        Usuario usuario = usuarioRepository.findById(usuarioId).orElse(null);
        if (tarea == null || usuario == null) {
            throw new TareaServiceException("No existe tarea o usuario id");
        }
        return usuario.getTareas().contains(tarea);
    }

    @Transactional
    public TareaData completaTarea(Long usuarioId, Long tareaId) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new TareaServiceException("Usuario no encontrado"));

        Tarea tarea = tareaRepository.findById(tareaId)
                .orElseThrow(() -> new TareaServiceException("La tarea no existe"));

        if (tarea.getEquipo() != null) {
            Equipo equipo = tarea.getEquipo();
            boolean esMiembro = equipo.getUsuarios().contains(usuario)
                    || usuario.getEquipos().contains(equipo);
            if (!esMiembro) {
                throw new TareaServiceException("El usuario no pertenece al equipo");
            }
        } else if (!tarea.getUsuario().getId().equals(usuarioId)) {
            throw new TareaServiceException("La tarea no pertenece al usuario");
        }

        // 033 · Hoy según el Clock (así los tests pueden fijar la fecha) y quién la
        // completa.
        tarea.registrarCompletado(usuario, LocalDate.now(clock));
        tareaRepository.save(tarea);

        TareaData tareaData = modelMapper.map(tarea, TareaData.class);
        if (tarea.getEquipo() != null) {
            tareaData.setEquipoId(tarea.getEquipo().getId());
        }
        return tareaData;
    }

    @Transactional
    public TareaData reabreTarea(Long usuarioId, Long tareaId) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new TareaServiceException("Usuario no encontrado"));

        Tarea tarea = tareaRepository.findById(tareaId)
                .orElseThrow(() -> new TareaServiceException("La tarea no existe"));

        if (tarea.getEquipo() != null) {
            Equipo equipo = tarea.getEquipo();
            boolean esMiembro = equipo.getUsuarios().contains(usuario)
                    || usuario.getEquipos().contains(equipo);
            if (!esMiembro) {
                throw new TareaServiceException("El usuario no pertenece al equipo");
            }
        } else if (!tarea.getUsuario().getId().equals(usuarioId)) {
            throw new TareaServiceException("La tarea no pertenece al usuario");
        }

        tarea.setCompletada(false);
        tareaRepository.save(tarea);

        TareaData tareaData = modelMapper.map(tarea, TareaData.class);
        if (tarea.getEquipo() != null) {
            tareaData.setEquipoId(tarea.getEquipo().getId());
        }
        return tareaData;
    }

    @Transactional
    public TareaData nuevaTareaEquipo(Long equipoId, Long usuarioId, String titulo) {
        if (titulo == null || titulo.trim().isEmpty()) {
            throw new TareaServiceException("El título de la tarea no puede estar vacío");
        }

        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new TareaServiceException("Usuario no encontrado"));

        Equipo equipo = equipoRepository.findById(equipoId)
                .orElseThrow(() -> new TareaServiceException("Equipo no encontrado"));

        if (!equipo.getUsuarios().contains(usuario)) {
            throw new TareaServiceException("El usuario no pertenece al equipo");
        }

        Tarea tarea = new Tarea(usuario, titulo.trim());
        tarea.setEquipo(equipo);
        tareaRepository.save(tarea);

        TareaData tareaData = modelMapper.map(tarea, TareaData.class);
        tareaData.setEquipoId(equipo.getId());
        return tareaData;
    }

    @Transactional(readOnly = true)
    public List<TareaData> allTareasEquipo(Long equipoId, Long usuarioId) {
        Equipo equipo = equipoRepository.findById(equipoId)
                .orElseThrow(() -> new TareaServiceException(
                        "El equipo " + equipoId + " no existe al listar tareas"));
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new TareaServiceException(
                        "Usuario " + usuarioId + " no existe al listar tareas del equipo"));

        if (!equipo.getUsuarios().contains(usuario)) {
            throw new TareaServiceException(
                    "El usuario " + usuarioId + " no pertenece al equipo " + equipoId);
        }

        return tareaRepository.findByEquipoIdOrderByIdAsc(equipoId).stream()
                .filter(tarea -> tarea.getFechaBorrado() == null)
                .map(tarea -> {
                    TareaData data = modelMapper.map(tarea, TareaData.class);
                    data.setEquipoId(equipo.getId());
                    return data;
                })
                .collect(Collectors.toList());
    }

    // 025 · Mover una tarea de columna en el tablero Kanban.
    // Mover a HECHA la completa y sacarla de HECHA la reabre (ver Tarea.setEstado).
    @Transactional
    public TareaData cambiarEstado(Long usuarioId, Long tareaId, EstadoTarea estado) {
        Tarea tarea = buscarTareaDelUsuario(usuarioId, tareaId);
        if (estado == EstadoTarea.HECHA) {
            // 033 · Soltarla en "Hecha" es completarla: guardamos fecha y autor.
            Usuario quienCompleta = usuarioRepository.findById(usuarioId)
                    .orElseThrow(() -> new TareaServiceException("Usuario no encontrado"));
            tarea.registrarCompletado(quienCompleta, LocalDate.now(clock));
        } else {
            tarea.setEstado(estado);
        }
        tareaRepository.save(tarea);
        return modelMapper.map(tarea, TareaData.class);
    }

    @Transactional
    public void añadirAMiDia(Long usuarioId, Long tareaId) {
        bloquearMiDia(usuarioId);
        Tarea tarea = buscarTareaDelUsuario(usuarioId, tareaId);

        if (tarea.isCompletada()) {
            throw new TareaServiceException("No se puede añadir a MiDia una tarea completada");
        }

        LocalDate hoy = LocalDate.now(clock);
        if (hoy.equals(tarea.getFechaMiDia())) {
            throw new TareaServiceException("La tarea ya está añadida a MiDia");
        }

        incorporarAlFinal(usuarioId, tarea, hoy);
    }

    @Transactional
    public void posponerTarea(Long usuarioId, Long tareaId, LocalDate fechaProgramada) {
        bloquearMiDia(usuarioId);
        Tarea tarea = buscarTareaDelUsuario(usuarioId, tareaId);

        if (tarea.isCompletada()) {
            throw new TareaServiceException("No se puede posponer una tarea completada");
        }

        if (fechaProgramada == null) {
            throw new TareaServiceException("La fecha programada no puede ser nula");
        }

        if (fechaProgramada.isBefore(LocalDate.now(clock))) {
            throw new TareaServiceException("No se puede posponer a una fecha pasada");
        }

        if (!fechaProgramada.equals(tarea.getFechaMiDia())) {
            incorporarAlFinal(usuarioId, tarea, fechaProgramada);
        }
    }

    @Transactional
    public void posponerTarea(Long usuarioId, Long tareaId) {
        posponerTarea(usuarioId, tareaId, LocalDate.now(clock).plusDays(1));
    }

    @Transactional
    public void moverFechaLimite(Long usuarioId, Long tareaId, LocalDate nuevaFechaLimite) {
        Tarea tarea = buscarTareaDelUsuario(usuarioId, tareaId);
        tarea.setFechaLimite(nuevaFechaLimite);
        tareaRepository.save(tarea);
    }

    @Transactional
    public void quitarDeMiDia(Long usuarioId, Long tareaId) {
        bloquearMiDia(usuarioId);
        Tarea tarea = buscarTareaDelUsuario(usuarioId, tareaId);

        tarea.setFechaMiDia(null);
        tareaRepository.save(tarea);
    }

    // Devuelve la tarea si existe y pertenece al usuario; si no, lanza excepción.
    // Extraído de añadirAMiDia, quitarDeMiDia y cambiarEstado.
    private Tarea buscarTareaDelUsuario(Long usuarioId, Long tareaId) {
        Tarea tarea = tareaRepository.findById(tareaId).orElse(null);
        Usuario usuario = usuarioRepository.findById(usuarioId).orElse(null);
        if (tarea == null || usuario == null) {
            throw new TareaServiceException("No existe tarea o usuario id");
        }

        boolean esPersonal = tarea.getEquipo() == null && usuario.getTareas().contains(tarea);
        boolean esAsignada = tarea.getAsignado() != null
                && tarea.getAsignado().getId().equals(usuarioId);
        if (!esPersonal && !esAsignada) {
            throw new TareaServiceException("La tarea no pertenece al usuario");
        }
        return tarea;
    }

    @Transactional
    public TareaData asignarTarea(Long equipoId, Long tareaId, Long solicitanteId, Long asignadoId) {
        Tarea tarea = tareaRepository.findById(tareaId)
                .orElseThrow(() -> new TareaServiceException("La tarea no existe"));

        Equipo equipo = tarea.getEquipo();
        if (equipo == null || !equipo.getId().equals(equipoId)) {
            throw new TareaServiceException("La tarea no pertenece a este equipo");
        }
        if (!esMiembro(equipo, solicitanteId)) {
            throw new TareaServiceException("El usuario no pertenece al equipo");
        }

        Usuario asignado = null;
        if (asignadoId != null) {
            if (!esMiembro(equipo, asignadoId)) {
                throw new TareaServiceException("Solo se puede asignar a miembros del equipo");
            }
            asignado = usuarioRepository.findById(asignadoId)
                    .orElseThrow(() -> new TareaServiceException("Usuario no encontrado"));
        }

        Long anteriorId = tarea.getAsignado() != null ? tarea.getAsignado().getId() : null;
        if (!Objects.equals(anteriorId, asignadoId)) {
            tarea.setFechaMiDia(null);
        }

        tarea.setAsignado(asignado);
        tareaRepository.save(tarea);

        return modelMapper.map(tarea, TareaData.class);
    }

    private boolean esMiembro(Equipo equipo, Long usuarioId) {
        return equipo.getUsuarios().stream().anyMatch(u -> u.getId().equals(usuarioId));
    }

    @Transactional
    public void moverTareaMiDia(Long usuarioId, Long tareaId, Long antesDeId) {
        bloquearMiDia(usuarioId);
        List<Tarea> tareas = tareaRepository.tareasDeMiDia(usuarioId, LocalDate.now(clock));
        Tarea origen = tareaEnLista(tareas, tareaId);
        Tarea destino = antesDeId == null ? null : tareaEnLista(tareas, antesDeId);
        if (origen.equals(destino)) {
            return;
        }
        tareas.remove(origen);
        int indice = destino == null ? tareas.size() : tareas.indexOf(destino);
        tareas.add(indice, origen);
        guardarPosiciones(tareas);
    }

    private void guardarPosiciones(List<Tarea> tareas) {
        for (int i = 0; i < tareas.size(); i++) {
            tareas.get(i).setPosicion(i);
        }
    }

    private void bloquearMiDia(Long usuarioId) {
        usuarioRepository.bloquearParaOrdenarMiDia(usuarioId)
                .orElseThrow(() -> new TareaServiceException("No existe tarea o usuario id"));
    }

    private void incorporarAlFinal(Long usuarioId, Tarea tarea, LocalDate fecha) {
        List<Tarea> tareas = tareaRepository.tareasDeMiDia(usuarioId, fecha);
        tarea.setFechaMiDia(fecha);
        tareas.add(tarea);
        guardarPosiciones(tareas);
    }

    private Tarea tareaEnLista(List<Tarea> tareas, Long tareaId) {
        return tareas.stream()
                .filter(tarea -> tarea.getId().equals(tareaId))
                .findFirst()
                .orElseThrow(() -> new TareaServiceException("La tarea no está en MiDia"));
    }

    @Transactional(readOnly = true)
    public List<TareaData> tareasEnPapeleraUsuario(Long idUsuario) {
        if (!usuarioRepository.existsById(idUsuario)) {
            throw new TareaServiceException("Usuario " + idUsuario + " no existe al listar la papelera");
        }
        return tareaRepository
                .findByUsuarioIdAndEquipoIsNullAndFechaBorradoIsNotNullOrderByFechaBorradoDescIdDesc(idUsuario)
                .stream()
                .map(tarea -> modelMapper.map(tarea, TareaData.class))
                .collect(Collectors.toList());
    }

    @Transactional
    public TareaData restaurarTarea(Long usuarioId, Long tareaId) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new TareaServiceException("Usuario no encontrado"));

        Tarea tarea = tareaRepository.findById(tareaId)
                .orElseThrow(() -> new TareaServiceException("La tarea no existe"));

        if (tarea.getEquipo() != null) {
            throw new TareaServiceException("Las tareas de equipo no se restauran desde la papelera personal");
        }
        if (!tarea.getUsuario().getId().equals(usuario.getId())) {
            throw new TareaServiceException("La tarea no pertenece al usuario");
        }

        tarea.setFechaBorrado(null);
        tareaRepository.save(tarea);
        return modelMapper.map(tarea, TareaData.class);
    }

    @Transactional
    public void eliminarDefinitivamente(Long usuarioId, Long tareaId) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new TareaServiceException("Usuario no encontrado"));

        Tarea tarea = tareaRepository.findById(tareaId)
                .orElseThrow(() -> new TareaServiceException("La tarea no existe"));

        if (tarea.getEquipo() != null) {
            throw new TareaServiceException("Las tareas de equipo no se eliminan desde la papelera personal");
        }
        if (!tarea.getUsuario().getId().equals(usuario.getId())) {
            throw new TareaServiceException("La tarea no pertenece al usuario");
        }
        if (tarea.getFechaBorrado() == null) {
            throw new TareaServiceException("La tarea no está en la papelera");
        }

        tareaRepository.delete(tarea);
    }

    @Transactional
    public void vaciarPapeleraUsuario(Long usuarioId) {
        if (!usuarioRepository.existsById(usuarioId)) {
            throw new TareaServiceException("Usuario " + usuarioId + " no existe al vaciar la papelera");
        }
        List<Tarea> borradas = tareaRepository
                .findByUsuarioIdAndEquipoIsNullAndFechaBorradoIsNotNullOrderByFechaBorradoDescIdDesc(usuarioId);
        tareaRepository.deleteAll(borradas);
    }

    @Transactional(readOnly = true)
    public List<TareaData> tareasEnPapeleraEquipo(Long equipoId, Long usuarioId) {
        Equipo equipo = equipoRepository.findById(equipoId)
                .orElseThrow(() -> new TareaServiceException(
                        "El equipo " + equipoId + " no existe al listar la papelera"));
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new TareaServiceException(
                        "Usuario " + usuarioId + " no existe al listar la papelera del equipo"));

        if (!equipo.getUsuarios().contains(usuario)) {
            throw new TareaServiceException(
                    "El usuario " + usuarioId + " no pertenece al equipo " + equipoId);
        }

        return tareaRepository
                .findByEquipoIdAndFechaBorradoIsNotNullOrderByFechaBorradoDescIdDesc(equipoId)
                .stream()
                .map(tarea -> {
                    TareaData data = modelMapper.map(tarea, TareaData.class);
                    data.setEquipoId(equipo.getId());
                    return data;
                })
                .collect(Collectors.toList());
    }

    @Transactional
    public TareaData restaurarTareaEquipo(Long equipoId, Long tareaId, Long usuarioId) {
        Equipo equipo = equipoRepository.findById(equipoId)
                .orElseThrow(() -> new TareaServiceException("Equipo no encontrado"));
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new TareaServiceException("Usuario no encontrado"));
        if (!equipo.getUsuarios().contains(usuario)) {
            throw new TareaServiceException("El usuario no pertenece al equipo");
        }

        Tarea tarea = tareaRepository.findById(tareaId)
                .orElseThrow(() -> new TareaServiceException("La tarea no existe"));
        if (tarea.getEquipo() == null || !tarea.getEquipo().getId().equals(equipoId)) {
            throw new TareaServiceException("La tarea no pertenece a este equipo");
        }

        tarea.setFechaBorrado(null);
        tareaRepository.save(tarea);

        TareaData data = modelMapper.map(tarea, TareaData.class);
        data.setEquipoId(equipo.getId());
        return data;
    }

    @Transactional
    public void eliminarTareaEquipoDefinitivamente(Long equipoId, Long tareaId, Long usuarioId) {
        Equipo equipo = equipoRepository.findById(equipoId)
                .orElseThrow(() -> new TareaServiceException("Equipo no encontrado"));
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new TareaServiceException("Usuario no encontrado"));
        if (!equipo.getUsuarios().contains(usuario)) {
            throw new TareaServiceException("El usuario no pertenece al equipo");
        }

        Tarea tarea = tareaRepository.findById(tareaId)
                .orElseThrow(() -> new TareaServiceException("La tarea no existe"));
        if (tarea.getEquipo() == null || !tarea.getEquipo().getId().equals(equipoId)) {
            throw new TareaServiceException("La tarea no pertenece a este equipo");
        }
        if (tarea.getFechaBorrado() == null) {
            throw new TareaServiceException("La tarea no está en la papelera");
        }

        tareaRepository.delete(tarea);
    }

    @Transactional
    public void vaciarPapeleraEquipo(Long equipoId, Long usuarioId) {
        Equipo equipo = equipoRepository.findById(equipoId)
                .orElseThrow(() -> new TareaServiceException("Equipo no encontrado"));
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new TareaServiceException("Usuario no encontrado"));
        if (!equipo.getUsuarios().contains(usuario)) {
            throw new TareaServiceException("El usuario no pertenece al equipo");
        }

        List<Tarea> borradas = tareaRepository
                .findByEquipoIdAndFechaBorradoIsNotNullOrderByFechaBorradoDescIdDesc(equipoId);
        tareaRepository.deleteAll(borradas);
    }
}
