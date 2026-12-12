package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.controller.exception.UsuarioNoLogeadoException;
import madstodolist.controller.exception.TareaNotFoundException;
import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import madstodolist.model.Prioridad;
import madstodolist.service.TareaService;
import madstodolist.service.UsuarioService;
import madstodolist.service.TareaServiceException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import javax.validation.Valid;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import javax.servlet.http.HttpSession;
import java.util.List;
import java.util.stream.Collectors;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.format.DateTimeFormatter;

@Controller
public class TareaController {

    @Autowired
    UsuarioService usuarioService;

    @Autowired
    TareaService tareaService;

    @Autowired
    ManagerUserSession managerUserSession;

    @Autowired
    Clock clock;

    private void comprobarUsuarioLogeado(Long idUsuario) {
        Long idUsuarioLogeado = managerUserSession.usuarioLogeado();
        if (!idUsuario.equals(idUsuarioLogeado))
            throw new UsuarioNoLogeadoException();
    }

    private Long comprobarPropietarioOAsignado(TareaData tarea) {
        Long idUsuarioLogeado = managerUserSession.usuarioLogeado();
        if (idUsuarioLogeado == null) {
            throw new UsuarioNoLogeadoException();
        }
        boolean esPersonal = tarea.getEquipoId() == null && idUsuarioLogeado.equals(tarea.getUsuarioId());
        boolean esAsignada = tarea.getEquipoId() != null && idUsuarioLogeado.equals(tarea.getAsignadoId());
        if (!esPersonal && !esAsignada) {
            throw new UsuarioNoLogeadoException();
        }
        return idUsuarioLogeado;
    }

    private void comprobarTareaPersonalEditable(TareaData tarea) {
        if (tarea.getEquipoId() != null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Las tareas de equipo se editan o borran desde el equipo");
        }
        comprobarUsuarioLogeado(tarea.getUsuarioId());
    }

    @GetMapping("/usuarios/{id}/tareas/nueva")
    public String formNuevaTarea(@PathVariable(value = "id") Long idUsuario,
            @ModelAttribute TareaData tareaData, Model model,
            HttpSession session) {

        comprobarUsuarioLogeado(idUsuario);

        UsuarioData usuario = usuarioService.findById(idUsuario);
        model.addAttribute("usuario", usuario);
        model.addAttribute("prioridades", Prioridad.values());
        return "formNuevaTarea";
    }

    @PostMapping("/usuarios/{id}/tareas/nueva")
    public String nuevaTarea(@PathVariable(value = "id") Long idUsuario, @Valid @ModelAttribute TareaData tareaData,
            BindingResult errores, Model model, RedirectAttributes flash,
            HttpSession session) {

        comprobarUsuarioLogeado(idUsuario);

        if (errores.hasErrors()) {
            return formNuevaTarea(idUsuario, tareaData, model, session);
        }
        tareaService.nuevaTareaUsuario(idUsuario, tareaData.getTitulo(),
                tareaData.getFechaLimite(), tareaData.getPrioridad(), tareaData.getTiempoEstimado());
        flash.addFlashAttribute("mensaje", "Tarea creada correctamente");
        return "redirect:/usuarios/" + idUsuario + "/tareas";
    }

    @GetMapping("/usuarios/{id}/tareas")
    public String listadoTareas(@PathVariable(value = "id") Long idUsuario,
            @RequestParam(value = "q", required = false, defaultValue = "") String q, Model model,
            HttpSession session) {

        comprobarUsuarioLogeado(idUsuario);

        UsuarioData usuario = usuarioService.findById(idUsuario);
        List<TareaData> tareas = tareaService.buscarTareasUsuario(idUsuario, q);
        List<TareaData> pendientes = tareas.stream()
                .filter(tarea -> !tarea.isCompletada())
                .collect(Collectors.toList());
        List<TareaData> completadas = tareas.stream()
                .filter(TareaData::isCompletada)
                .collect(Collectors.toList());
        model.addAttribute("usuario", usuario);
        model.addAttribute("tareas", tareas);
        model.addAttribute("pendientes", pendientes);
        model.addAttribute("completadas", completadas);

        model.addAttribute("q", q);
        model.addAttribute("hoy", LocalDate.now(clock));

        return "listaTareas";
    }

    @GetMapping("/tareas/{id}/editar")
    public String formEditaTarea(@PathVariable(value = "id") Long idTarea, @ModelAttribute TareaData tareaData,
            Model model, HttpSession session) {

        TareaData tarea = tareaService.findById(idTarea);
        if (tarea == null) {
            throw new TareaNotFoundException();
        }

        comprobarTareaPersonalEditable(tarea);

        model.addAttribute("tarea", tarea);
        tareaData.setTitulo(tarea.getTitulo());
        tareaData.setFechaLimite(tarea.getFechaLimite());
        tareaData.setPrioridad(tarea.getPrioridad());
        tareaData.setTiempoEstimado(tarea.getTiempoEstimado());
        model.addAttribute("prioridades", Prioridad.values());
        return "formEditarTarea";
    }

    @PostMapping("/tareas/{id}/editar")
    public String grabaTareaModificada(@PathVariable(value = "id") Long idTarea,
            @Valid @ModelAttribute TareaData tareaData,
            BindingResult errores, Model model, RedirectAttributes flash, HttpSession session) {
        TareaData tarea = tareaService.findById(idTarea);
        if (tarea == null) {
            throw new TareaNotFoundException();
        }

        comprobarTareaPersonalEditable(tarea);

        if (errores.hasErrors()) {
            model.addAttribute("tarea", tarea);
            model.addAttribute("prioridades", Prioridad.values());
            return "formEditarTarea";
        }
        tareaService.modificaTarea(idTarea, tareaData.getTitulo(),
                tareaData.getFechaLimite(), tareaData.getPrioridad(), tareaData.getTiempoEstimado());
        flash.addFlashAttribute("mensaje", "Tarea modificada correctamente");
        return "redirect:/usuarios/" + tarea.getUsuarioId() + "/tareas";
    }

    @DeleteMapping("/tareas/{id}")
    @ResponseBody
    // La anotación @ResponseBody sirve para que la cadena devuelta sea la
    // resupuesta
    // de la petición HTTP, en lugar de una plantilla thymeleaf
    public String borrarTarea(@PathVariable(value = "id") Long idTarea, RedirectAttributes flash, HttpSession session) {
        TareaData tarea = tareaService.findById(idTarea);
        if (tarea == null) {
            throw new TareaNotFoundException();
        }

        comprobarTareaPersonalEditable(tarea);

        tareaService.borraTarea(idTarea);
        return "";
    }

    @PostMapping("/tareas/{id}/completar")
    public String completarTarea(@PathVariable(value = "id") Long idTarea, RedirectAttributes flash,
            HttpSession session) {
        TareaData tarea = tareaService.findById(idTarea);
        if (tarea == null) {
            throw new TareaNotFoundException();
        }

        Long idUsuarioLogeado = comprobarPropietarioOAsignado(tarea);
        tareaService.completaTarea(idUsuarioLogeado, idTarea);
        flash.addFlashAttribute("mensaje", "Tarea completada correctamente");
        return "redirect:/usuarios/" + idUsuarioLogeado + "/tareas";
    }

    @PostMapping("/tareas/{id}/reabrir")
    public String reabrirTarea(@PathVariable(value = "id") Long idTarea, RedirectAttributes flash,
            HttpSession session) {
        TareaData tarea = tareaService.findById(idTarea);
        if (tarea == null) {
            throw new TareaNotFoundException();
        }

        Long idUsuarioLogeado = comprobarPropietarioOAsignado(tarea);
        tareaService.reabreTarea(idUsuarioLogeado, idTarea);
        flash.addFlashAttribute("mensaje", "Tarea reabierta correctamente");
        return "redirect:/usuarios/" + idUsuarioLogeado + "/tareas";
    }

    @GetMapping("/usuarios/{id}/mi-dia")
    public String listadoTareasMiDia(@PathVariable(value = "id") Long idUsuario, Model model, HttpSession session) {

        comprobarUsuarioLogeado(idUsuario);

        UsuarioData usuario = usuarioService.findById(idUsuario);
        List<TareaData> tareasMiDia = tareaService.tareasMiDia(idUsuario);
        model.addAttribute("usuario", usuario);
        model.addAttribute("tareasMiDia", tareasMiDia);
        long totalMinutos = tareaService.totalPrevistoMiDia(idUsuario);
        model.addAttribute("horasPrevistas", totalMinutos / 60);
        model.addAttribute("minutosPrevistos", totalMinutos % 60);

        return "miDia";
    }

    @PostMapping("/tareas/{id}/posponer/manana")
    public String posponerAMañana(@PathVariable("id") Long tareaId,
            @RequestParam(defaultValue = "tareas") String origen,
            RedirectAttributes flash) {
        Long usuarioId = comprobarPropietarioOAsignado(buscarTarea(tareaId));
        try {
            tareaService.posponerTarea(usuarioId, tareaId);
            confirmarProgramacion(tareaId, flash);
        } catch (TareaServiceException exception) {
            flash.addFlashAttribute("mensaje", exception.getMessage());
            flash.addFlashAttribute("errorProgramacion", true);
        }
        return volverAlOrigen(usuarioId, origen);
    }

    private void confirmarProgramacion(Long tareaId, RedirectAttributes flash) {
        TareaData guardada = tareaService.findById(tareaId);
        String fecha = guardada.getFechaMiDia().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        flash.addFlashAttribute("mensaje", "«" + guardada.getTitulo() + "» se ha programado para el " + fecha);
    }

    private TareaData buscarTarea(Long tareaId) {
        TareaData tarea = tareaService.findById(tareaId);
        if (tarea == null) {
            throw new TareaNotFoundException();
        }
        return tarea;
    }

    private String volverAlOrigen(Long usuarioId, String origen) {
        return "redirect:/usuarios/" + usuarioId + ("mi-dia".equals(origen) ? "/mi-dia" : "/tareas");
    }

    @PostMapping("/tareas/{id}/posponer/dia")
    public String elegirDia(@PathVariable("id") Long tareaId,
            @RequestParam(defaultValue = "") String fecha,
            @RequestParam(defaultValue = "tareas") String origen,
            RedirectAttributes flash) {
        Long usuarioId = comprobarPropietarioOAsignado(buscarTarea(tareaId));
        try {
            tareaService.posponerTarea(usuarioId, tareaId, leerFecha(fecha));
            confirmarProgramacion(tareaId, flash);
        } catch (TareaServiceException exception) {
            flash.addFlashAttribute("mensaje", exception.getMessage());
            flash.addFlashAttribute("errorProgramacion", true);
        }
        return volverAlOrigen(usuarioId, origen);
    }

    private LocalDate leerFecha(String fecha) {
        if (fecha.trim().isEmpty()) {
            throw new TareaServiceException("Elige una fecha");
        }
        try {
            return LocalDate.parse(fecha);
        } catch (DateTimeParseException exception) {
            throw new TareaServiceException("La fecha introducida no es válida");
        }
    }

    @GetMapping("/tareas/{id}/plazo")
    public String formularioPlazo(@PathVariable("id") Long tareaId,
            @RequestParam(defaultValue = "tareas") String origen, Model model) {
        TareaData tarea = buscarTarea(tareaId);
        comprobarTareaPersonalEditable(tarea);
        model.addAttribute("tarea", tarea);
        model.addAttribute("usuario", usuarioService.findById(tarea.getUsuarioId()));
        model.addAttribute("origen", "mi-dia".equals(origen) ? "mi-dia" : "tareas");
        return "moverPlazo";
    }

    @PostMapping("/tareas/{id}/plazo")
    public String confirmarPlazo(@PathVariable("id") Long tareaId,
            @RequestParam(defaultValue = "") String fecha,
            @RequestParam(defaultValue = "") String confirmar,
            @RequestParam(defaultValue = "tareas") String origen,
            RedirectAttributes flash) {
        TareaData tarea = buscarTarea(tareaId);
        comprobarTareaPersonalEditable(tarea);
        Long usuarioId = tarea.getUsuarioId();
        if ("si".equals(confirmar)) {
            try {
                tareaService.moverFechaLimite(usuarioId, tareaId, leerFecha(fecha));
                flash.addFlashAttribute("mensaje", "Fecha límite actualizada");
            } catch (TareaServiceException exception) {
                flash.addFlashAttribute("mensaje", exception.getMessage());
            }
        } else {
            flash.addFlashAttribute("mensaje", "El plazo se ha conservado");
        }
        return volverAlOrigen(usuarioId, origen);
    }

    @PostMapping("/tareas/{id}/mi-dia/mover")
    public String moverEnMiDia(@PathVariable("id") Long tareaId,
            @RequestParam(required = false) Long antesDeId,
            RedirectAttributes flash) {
        Long usuarioId = comprobarPropietarioOAsignado(buscarTarea(tareaId));
        try {
            tareaService.moverTareaMiDia(usuarioId, tareaId, antesDeId);
            flash.addFlashAttribute("mensaje", "Orden de Mi día guardado");
        } catch (TareaServiceException exception) {
            flash.addFlashAttribute("mensaje", exception.getMessage());
            flash.addFlashAttribute("errorProgramacion", true);
        }
        return "redirect:/usuarios/" + usuarioId + "/mi-dia";
    }

    @PostMapping("/tareas/{id}/mi-dia/añadir")
    public String añadirAMiDia(@PathVariable(value = "id") Long idTarea, RedirectAttributes flash,
            HttpSession session) {
        TareaData tarea = tareaService.findById(idTarea);
        if (tarea == null) {
            throw new TareaNotFoundException();
        }

        Long idUsuarioLogeado = comprobarPropietarioOAsignado(tarea);
        try {
            tareaService.añadirAMiDia(idUsuarioLogeado, idTarea);
        } catch (TareaServiceException exception) {
            flash.addFlashAttribute("mensaje", exception.getMessage());
            return "redirect:/usuarios/" + idUsuarioLogeado + "/tareas";
        }

        flash.addFlashAttribute("mensaje", "Tarea añadida a MiDia correctamente");
        return "redirect:/usuarios/" + idUsuarioLogeado + "/mi-dia";
    }

    @PostMapping("/tareas/{id}/mi-dia/quitar")
    public String quitarDeMiDia(@PathVariable(value = "id") Long idTarea, RedirectAttributes flash,
            HttpSession session) {
        TareaData tarea = tareaService.findById(idTarea);
        if (tarea == null) {
            throw new TareaNotFoundException();
        }

        Long idUsuarioLogeado = comprobarPropietarioOAsignado(tarea);

        try {
            tareaService.quitarDeMiDia(idUsuarioLogeado, idTarea);
        } catch (TareaServiceException exception) {
            flash.addFlashAttribute("mensaje", exception.getMessage());
            return "redirect:/usuarios/" + idUsuarioLogeado + "/tareas";
        }

        flash.addFlashAttribute("mensaje", "Tarea quitada de MiDia correctamente");
        return "redirect:/usuarios/" + idUsuarioLogeado + "/mi-dia";
    }

    @GetMapping("/usuarios/{id}/tareas/papelera")
    public String papeleraUsuario(@PathVariable(value = "id") Long idUsuario, Model model) {
        comprobarUsuarioLogeado(idUsuario);

        UsuarioData usuario = usuarioService.findById(idUsuario);
        List<TareaData> tareasPapelera = tareaService.tareasEnPapeleraUsuario(idUsuario);
        model.addAttribute("usuario", usuario);
        model.addAttribute("tareas", tareasPapelera);
        return "papeleraTareas";
    }

    @PostMapping("/tareas/{id}/restaurar")
    public String restaurarTarea(@PathVariable(value = "id") Long idTarea, RedirectAttributes flash) {
        Long idUsuarioLogeado = managerUserSession.usuarioLogeado();
        if (idUsuarioLogeado == null) {
            throw new UsuarioNoLogeadoException();
        }
        TareaData tarea = tareaService.findById(idTarea);
        if (tarea == null) {
            throw new TareaNotFoundException();
        }
        comprobarTareaPersonalEditable(tarea);

        tareaService.restaurarTarea(idUsuarioLogeado, idTarea);
        flash.addFlashAttribute("mensaje", "Tarea restaurada correctamente");
        return "redirect:/usuarios/" + idUsuarioLogeado + "/tareas/papelera";
    }

    @PostMapping("/tareas/{id}/eliminar-definitivamente")
    public String eliminarDefinitivamente(@PathVariable(value = "id") Long idTarea, RedirectAttributes flash) {
        Long idUsuarioLogeado = managerUserSession.usuarioLogeado();
        if (idUsuarioLogeado == null) {
            throw new UsuarioNoLogeadoException();
        }
        TareaData tarea = tareaService.findById(idTarea);
        if (tarea == null) {
            throw new TareaNotFoundException();
        }
        comprobarTareaPersonalEditable(tarea);

        tareaService.eliminarDefinitivamente(idUsuarioLogeado, idTarea);
        flash.addFlashAttribute("mensaje", "Tarea eliminada definitivamente");
        return "redirect:/usuarios/" + idUsuarioLogeado + "/tareas/papelera";
    }

    @PostMapping("/usuarios/{id}/tareas/papelera/vaciar")
    public String vaciarPapeleraUsuario(@PathVariable(value = "id") Long idUsuario, RedirectAttributes flash) {
        comprobarUsuarioLogeado(idUsuario);

        tareaService.vaciarPapeleraUsuario(idUsuario);
        flash.addFlashAttribute("mensaje", "Papelera vaciada correctamente");
        return "redirect:/usuarios/" + idUsuario + "/tareas/papelera";
    }
}