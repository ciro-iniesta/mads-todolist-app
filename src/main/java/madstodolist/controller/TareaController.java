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
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Las tareas de equipo se editan o borran desde el equipo");
        }
        comprobarUsuarioLogeado(tarea.getUsuarioId());
    }

    @GetMapping("/usuarios/{id}/tareas/nueva")
    public String formNuevaTarea(@PathVariable(value="id") Long idUsuario,
                                 @ModelAttribute TareaData tareaData, Model model,
                                 HttpSession session) {

        comprobarUsuarioLogeado(idUsuario);

        UsuarioData usuario = usuarioService.findById(idUsuario);
        model.addAttribute("usuario", usuario);
        model.addAttribute("prioridades", Prioridad.values());
        return "formNuevaTarea";
    }

    @PostMapping("/usuarios/{id}/tareas/nueva")
    public String nuevaTarea(@PathVariable(value="id") Long idUsuario, @Valid @ModelAttribute TareaData tareaData,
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
    public String listadoTareas(@PathVariable(value="id") Long idUsuario, @RequestParam(value = "q", required = false, defaultValue = "") String q, Model model, HttpSession session) {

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
    public String formEditaTarea(@PathVariable(value="id") Long idTarea, @ModelAttribute TareaData tareaData,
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
    public String grabaTareaModificada(@PathVariable(value="id") Long idTarea, @Valid @ModelAttribute TareaData tareaData,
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
    // La anotación @ResponseBody sirve para que la cadena devuelta sea la resupuesta
    // de la petición HTTP, en lugar de una plantilla thymeleaf
    public String borrarTarea(@PathVariable(value="id") Long idTarea, RedirectAttributes flash, HttpSession session) {
        TareaData tarea = tareaService.findById(idTarea);
        if (tarea == null) {
            throw new TareaNotFoundException();
        }

        comprobarTareaPersonalEditable(tarea);

        tareaService.borraTarea(idTarea);
        return "";
    }

    @PostMapping("/tareas/{id}/completar")
    public String completarTarea(@PathVariable(value="id") Long idTarea, RedirectAttributes flash, HttpSession session) {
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
    public String reabrirTarea(@PathVariable(value="id") Long idTarea, RedirectAttributes flash, HttpSession session) {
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
    public String listadoTareasMiDia(@PathVariable(value="id") Long idUsuario, Model model, HttpSession session) {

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

    @PostMapping("/tareas/{id}/mi-dia/añadir")
    public String añadirAMiDia(@PathVariable(value="id") Long idTarea, RedirectAttributes flash, HttpSession session) {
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
    public String quitarDeMiDia(@PathVariable(value="id") Long idTarea, RedirectAttributes flash, HttpSession session) {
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
}