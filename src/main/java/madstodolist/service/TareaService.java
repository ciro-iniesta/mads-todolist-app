package madstodolist.service;

import madstodolist.model.Tarea;
import madstodolist.model.EstadoTarea;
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

import java.util.Collections;
import java.util.List;

import java.util.stream.Collectors;


@Service
public class TareaService {

    Logger logger = LoggerFactory.getLogger(TareaService.class);

    @Autowired
    private UsuarioRepository usuarioRepository;
    @Autowired
    private TareaRepository tareaRepository;
    @Autowired
    private ModelMapper modelMapper;

    @Autowired
    private Clock clock;

    @Transactional
    public TareaData nuevaTareaUsuario(Long idUsuario, String tituloTarea) {
        return nuevaTareaUsuario(idUsuario, tituloTarea, null, null);
    }

    @Transactional
    public TareaData nuevaTareaUsuario(Long idUsuario, String tituloTarea,
                                       LocalDate fechaLimite, Prioridad prioridad) {
        logger.debug("Añadiendo tarea " + tituloTarea + " al usuario " + idUsuario);
        Usuario usuario = usuarioRepository.findById(idUsuario).orElse(null);
        if (usuario == null) {
            throw new TareaServiceException("Usuario " + idUsuario + " no existe al crear tarea " + tituloTarea);
        }
        Tarea tarea = new Tarea(usuario, tituloTarea);
        tarea.setFechaLimite(fechaLimite);
        tarea.setPrioridad(prioridad);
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
        List<TareaData> tareas = usuario.getTareas().stream()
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
        return allTareasUsuario(usuarioId).stream()
                .filter(tarea -> hoy.equals(tarea.getFechaMiDia()))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public TareaData findById(Long tareaId) {
        logger.debug("Buscando tarea " + tareaId);
        Tarea tarea = tareaRepository.findById(tareaId).orElse(null);
        if (tarea == null) return null;
        else return modelMapper.map(tarea, TareaData.class);
    }

    @Transactional
    public TareaData modificaTarea(Long idTarea, String nuevoTitulo) {
        logger.debug("Modificando tarea " + idTarea + " - " + nuevoTitulo);
        Tarea tarea = tareaRepository.findById(idTarea).orElse(null);
        if (tarea == null) {
            throw new TareaServiceException("No existe tarea con id " + idTarea);
        }
        tarea.setTitulo(nuevoTitulo);
        tarea = tareaRepository.save(tarea);
        return modelMapper.map(tarea, TareaData.class);
    }

    @Transactional
    public TareaData modificaTarea(Long idTarea, String nuevoTitulo,
                                   LocalDate nuevaFechaLimite, Prioridad nuevaPrioridad) {
        logger.debug("Modificando tarea " + idTarea + " - " + nuevoTitulo);
        Tarea tarea = tareaRepository.findById(idTarea).orElse(null);
        if (tarea == null) {
            throw new TareaServiceException("No existe tarea con id " + idTarea);
        }
        tarea.setTitulo(nuevoTitulo);
        tarea.setFechaLimite(nuevaFechaLimite);
        tarea.setPrioridad(nuevaPrioridad);
        tarea = tareaRepository.save(tarea);
        return modelMapper.map(tarea, TareaData.class);
    }


    @Transactional
    public void borraTarea(Long idTarea) {
        logger.debug("Borrando tarea " + idTarea);
        Tarea tarea = tareaRepository.findById(idTarea).orElse(null);
        if (tarea == null) {
            throw new TareaServiceException("No existe tarea con id " + idTarea);
        }
        tareaRepository.delete(tarea);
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
    public void completaTarea(Long usuarioId, Long tareaId) {
        Tarea tarea = tareaRepository.findById(tareaId).orElse(null);
        Usuario usuario = usuarioRepository.findById(usuarioId).orElse(null);
        if (tarea == null || usuario == null) {
            throw new TareaServiceException("No existe tarea o usuario id");
        }
        if (!usuario.getTareas().contains(tarea)) {
            throw new TareaServiceException("La tarea no pertenece al usuario");
        }
        tarea.setCompletada(true);
        tareaRepository.save(tarea);
    }

    @Transactional
    public void reabreTarea(Long usuarioId, Long tareaId) {
        Tarea tarea = tareaRepository.findById(tareaId).orElse(null);
        Usuario usuario = usuarioRepository.findById(usuarioId).orElse(null);
        if (tarea == null || usuario == null) {
            throw new TareaServiceException("No existe tarea o usuario id");
        }
        if (!usuario.getTareas().contains(tarea)) {
            throw new TareaServiceException("La tarea no pertenece al usuario");
        }
        tarea.setCompletada(false);
        tareaRepository.save(tarea);
    }

    // 025 · Mover una tarea de columna en el tablero Kanban.
    // Mover a HECHA la completa y sacarla de HECHA la reabre (ver Tarea.setEstado).
    @Transactional
    public TareaData cambiarEstado(Long usuarioId, Long tareaId, EstadoTarea estado) {
        Tarea tarea = tareaRepository.findById(tareaId).orElse(null);
        Usuario usuario = usuarioRepository.findById(usuarioId).orElse(null);
        if (tarea == null || usuario == null) {
            throw new TareaServiceException("No existe tarea o usuario id");
        }
        if (!usuario.getTareas().contains(tarea)) {
            throw new TareaServiceException("La tarea no pertenece al usuario");
        }
        tarea.setEstado(estado);
        tareaRepository.save(tarea);
        return modelMapper.map(tarea, TareaData.class);
    }

    @Transactional
    public void añadirAMiDia(Long usuarioId, Long tareaId) {
        Tarea tarea = tareaRepository.findById(tareaId).orElse(null);
        Usuario usuario = usuarioRepository.findById(usuarioId).orElse(null);
        if (tarea == null || usuario == null) {
            throw new TareaServiceException("No existe tarea o usuario id");
        }
        if (!usuario.getTareas().contains(tarea)) {
            throw new TareaServiceException("La tarea no pertenece al usuario");
        }

        if (tarea.isCompletada()) {
            throw new TareaServiceException("No se puede añadir a Mi Día una tarea completada");
        }

        LocalDate hoy = LocalDate.now(clock);
        if (hoy.equals(tarea.getFechaMiDia())) {
            throw new TareaServiceException("La tarea ya está añadida a Mi Día");
        }

        tarea.setFechaMiDia(hoy);
        tareaRepository.save(tarea);
    }

    @Transactional
    public void quitarDeMiDia(Long usuarioId, Long tareaId) {
        Tarea tarea = tareaRepository.findById(tareaId).orElse(null);
        Usuario usuario = usuarioRepository.findById(usuarioId).orElse(null);
        if (tarea == null || usuario == null) {
            throw new TareaServiceException("No existe tarea o usuario id");
        }
        if (!usuario.getTareas().contains(tarea)) {
            throw new TareaServiceException("La tarea no pertenece al usuario");
        }

        tarea.setFechaMiDia(null);
        tareaRepository.save(tarea);
    }

}
