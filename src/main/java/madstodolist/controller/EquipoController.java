package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.controller.exception.UsuarioNoLogeadoException;
import madstodolist.dto.UsuarioData;
import madstodolist.service.EquipoService;
import madstodolist.service.UsuarioService;
import madstodolist.service.TareaService;
import madstodolist.dto.EquipoData;
import madstodolist.dto.TareaData;
import madstodolist.service.EquipoServiceException;
import madstodolist.service.TareaServiceException;
import madstodolist.controller.exception.UsuarioNoAdministradorException;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.server.ResponseStatusException;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;
import java.util.stream.Collectors;

@Controller
public class EquipoController {

    @Autowired
    private EquipoService equipoService;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private TareaService tareaService;

    @Autowired
    private ManagerUserSession managerUserSession;

    private UsuarioData exigirAdministrador() {
        Long usuarioId = managerUserSession.usuarioLogeado();

        if (usuarioId == null ||
                !managerUserSession.usuarioAdministrador()) {
            throw new UsuarioNoAdministradorException();
        }

        UsuarioData usuario = usuarioService.findById(usuarioId);

        if (usuario == null) {
            throw new UsuarioNoAdministradorException();
        }

        return usuario;
    }

    private void exigirMiembro(Long equipoId, Long usuarioId) {
        List<UsuarioData> miembros;

        try {
            miembros = equipoService.usuariosEquipo(equipoId);
        } catch (EquipoServiceException e) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Equipo no encontrado", e);
        }

        if (miembros.stream().noneMatch(m -> usuarioId.equals(m.getId()))) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "No perteneces a este equipo");
        }
    }

    @GetMapping("/equipos")
    public String listadoEquipos(Model model) {
        Long idUsuario = managerUserSession.usuarioLogeado();

        if (idUsuario == null) {
            throw new UsuarioNoLogeadoException();
        }

        UsuarioData usuario = usuarioService.findById(idUsuario);

        if (usuario == null) {
            throw new UsuarioNoLogeadoException();
        }

        model.addAttribute("usuario", usuario);

        model.addAttribute("equipos",
                equipoService.findAllOrdenadoPorNombre());

        model.addAttribute("idsEquiposUsuario",
                equipoService.equiposUsuario(idUsuario)
                        .stream()
                        .map(EquipoData::getId)
                        .collect(Collectors.toSet()));

        return "listaEquipos";
    }

    @GetMapping("/equipos/{id}/usuarios")
    public String usuariosEquipo(@PathVariable("id") Long id,
                                 Model model) {

        Long idUsuario = managerUserSession.usuarioLogeado();

        if (idUsuario == null) {
            throw new UsuarioNoLogeadoException();
        }

        UsuarioData usuario = usuarioService.findById(idUsuario);

        if (usuario == null) {
            throw new UsuarioNoLogeadoException();
        }

        try {
            EquipoData equipo = equipoService.recuperarEquipo(id);
            List<UsuarioData> miembros = equipoService.usuariosEquipo(id);

            model.addAttribute("usuario", usuario);
            model.addAttribute("equipo", equipo);
            model.addAttribute("miembros", miembros);

            boolean esMiembro = miembros.stream()
                    .anyMatch(m -> idUsuario.equals(m.getId()));
            model.addAttribute("esMiembro", esMiembro);

            if (esMiembro) {
                model.addAttribute("tareas",
                        tareaService.allTareasEquipo(id, idUsuario));
            }

            return "usuariosEquipo";

        } catch (EquipoServiceException e) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Equipo no encontrado",
                    e
            );
        }
    }

    @GetMapping("/equipos/nuevo")
    public String formularioNuevoEquipo(Model model) {
        Long idUsuario = managerUserSession.usuarioLogeado();

        if (idUsuario == null) {
            throw new UsuarioNoLogeadoException();
        }

        UsuarioData usuario = usuarioService.findById(idUsuario);

        if (usuario == null) {
            throw new UsuarioNoLogeadoException();
        }

        model.addAttribute("usuario", usuario);
        model.addAttribute("nombre", "");
        model.addAttribute("descripcion", "");

        return "formNuevoEquipo";
    }

    @PostMapping("/equipos/nuevo")
    public String crearEquipo(@RequestParam("nombre") String nombre,
                              @RequestParam(value = "descripcion", required = false) String descripcion,
                              Model model,
                              RedirectAttributes flash) {

        Long idUsuario = managerUserSession.usuarioLogeado();

        if (idUsuario == null) {
            throw new UsuarioNoLogeadoException();
        }

        UsuarioData usuario = usuarioService.findById(idUsuario);

        if (usuario == null) {
            throw new UsuarioNoLogeadoException();
        }

        try {
            equipoService.crearEquipo(nombre, descripcion);

            flash.addFlashAttribute(
                    "mensaje", "Equipo creado correctamente");

            return "redirect:/equipos";

        } catch (EquipoServiceException e) {
            model.addAttribute("usuario", usuario);
            model.addAttribute("nombre", nombre);
            model.addAttribute("descripcion", descripcion);
            model.addAttribute("error", e.getMessage());

            return "formNuevoEquipo";
        }
    }

    @PostMapping("/equipos/{id}/unirse")
    public String unirseAEquipo(@PathVariable("id") Long id,
                                RedirectAttributes flash) {

        Long idUsuario = managerUserSession.usuarioLogeado();

        if (idUsuario == null ||
                usuarioService.findById(idUsuario) == null) {
            throw new UsuarioNoLogeadoException();
        }

        // Comprobamos que el equipo solicitado existe.
        try {
            equipoService.recuperarEquipo(id);

        } catch (EquipoServiceException e) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Equipo no encontrado",
                    e);
        }

        // El servicio gestiona la pertenencia y sus validaciones.
        try {
            equipoService.añadirUsuarioAEquipo(id, idUsuario);

            flash.addFlashAttribute(
                    "mensaje",
                    "Te has unido al equipo correctamente");

        } catch (EquipoServiceException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }

        return "redirect:/equipos";
    }

    @PostMapping("/equipos/{id}/abandonar")
    public String abandonarEquipo(@PathVariable("id") Long id,
                                  RedirectAttributes flash) {

        Long idUsuario = managerUserSession.usuarioLogeado();

        if (idUsuario == null ||
                usuarioService.findById(idUsuario) == null) {
            throw new UsuarioNoLogeadoException();
        }

        // Traducir equipo inexistente a HTTP 404.
        try {
            equipoService.recuperarEquipo(id);

        } catch (EquipoServiceException e) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Equipo no encontrado",
                    e);
        }

        try {
            // Toda la lógica de eliminación pertenece al servicio.
            equipoService.eliminarUsuarioDeEquipo(id, idUsuario);

            flash.addFlashAttribute(
                    "mensaje",
                    "Has abandonado el equipo correctamente");

        } catch (EquipoServiceException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }

        return "redirect:/equipos";
    }

    @GetMapping("/equipos/{id}/editar")
    public String formularioEditarEquipo(@PathVariable("id") Long id,
                                         Model model) {

        UsuarioData usuario = exigirAdministrador();

        try {
            EquipoData equipo = equipoService.recuperarEquipo(id);

            model.addAttribute("usuario", usuario);
            model.addAttribute("equipo", equipo);

            return "formEditarEquipo";

        } catch (EquipoServiceException e) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Equipo no encontrado", e);
        }
    }

    @PostMapping("/equipos/{id}/editar")
    public String editarEquipo(@PathVariable("id") Long id,
                               @RequestParam("nombre") String nombre,
                               Model model,
                               RedirectAttributes flash) {

        UsuarioData usuario = exigirAdministrador();

        EquipoData equipo;

        try {
            equipo = equipoService.recuperarEquipo(id);
        } catch (EquipoServiceException e) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Equipo no encontrado", e);
        }

        try {
            equipoService.renombrarEquipo(id, nombre);

            flash.addFlashAttribute(
                    "mensaje", "Nombre del equipo actualizado");

            return "redirect:/equipos";

        } catch (EquipoServiceException e) {
            model.addAttribute("usuario", usuario);
            model.addAttribute("equipo", equipo);
            model.addAttribute("error", e.getMessage());

            return "formEditarEquipo";
        }
    }

    @PostMapping("/equipos/{id}/eliminar")
    public String eliminarEquipo(@PathVariable("id") Long id,
                                 RedirectAttributes flash) {

        // Autorización obligatoria antes de eliminar.
        exigirAdministrador();

        try {
            equipoService.eliminarEquipo(id);

        } catch (EquipoServiceException e) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Equipo no encontrado",
                    e);
        }

        flash.addFlashAttribute(
                "mensaje", "Equipo eliminado correctamente");

        return "redirect:/equipos";
    }

    @PostMapping("/equipos/{id}/tareas")
    public String nuevaTareaEquipo(@PathVariable("id") Long id,
                                   @RequestParam("titulo") String titulo,
                                   RedirectAttributes flash) {

        Long idUsuario = managerUserSession.usuarioLogeado();

        if (idUsuario == null ||
                usuarioService.findById(idUsuario) == null) {
            throw new UsuarioNoLogeadoException();
        }

        exigirMiembro(id, idUsuario);
        try {
            tareaService.nuevaTareaEquipo(id, idUsuario, titulo);
            flash.addFlashAttribute("mensaje", "Tarea creada correctamente");

        } catch (TareaServiceException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }

        return "redirect:/equipos/" + id + "/usuarios";
    }

    @PostMapping("/equipos/{equipoId}/tareas/{tareaId}/completar")
    public String completarTareaEquipo(@PathVariable Long equipoId,
                                       @PathVariable Long tareaId,
                                       RedirectAttributes redirectAttributes) {
        Long usuarioId = managerUserSession.usuarioLogeado();
        if (usuarioId == null) {
            throw new UsuarioNoLogeadoException();
        }
        try {
            tareaService.completaTarea(usuarioId, tareaId);
            redirectAttributes.addFlashAttribute("mensaje", "Tarea completada");
        } catch (TareaServiceException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/equipos/" + equipoId + "/usuarios";
    }

    @PostMapping("/equipos/{equipoId}/tareas/{tareaId}/reabrir")
    public String reabrirTareaEquipo(@PathVariable Long equipoId,
                                     @PathVariable Long tareaId,
                                     RedirectAttributes redirectAttributes) {
        Long usuarioId = managerUserSession.usuarioLogeado();
        if (usuarioId == null) {
            throw new UsuarioNoLogeadoException();
        }
        try {
            tareaService.reabreTarea(usuarioId, tareaId);
            redirectAttributes.addFlashAttribute("mensaje", "Tarea reabierta");
        } catch (TareaServiceException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/equipos/" + equipoId + "/usuarios";
    }

    @GetMapping("/equipos/{equipoId}/tareas/{tareaId}/editar")
    public String formEditarTareaEquipo(@PathVariable Long equipoId,
                                        @PathVariable Long tareaId,
                                        Model model) {
        Long usuarioId = managerUserSession.usuarioLogeado();
        if (usuarioId == null) {
            throw new UsuarioNoLogeadoException();
        }
        TareaData tarea = tareaService.findById(tareaId);
        if (tarea == null || tarea.getEquipoId() == null || !tarea.getEquipoId().equals(equipoId)) {
            throw new TareaServiceException("No se encuentra esa tarea");
        }
        model.addAttribute("tarea", tarea);
        model.addAttribute("equipoId", equipoId);
        return "formEditarTareaEquipo";
    }

    @PostMapping("/equipos/{equipoId}/tareas/{tareaId}/editar")
    public String editarTareaEquipo(@PathVariable Long equipoId,
                                    @PathVariable Long tareaId,
                                    @RequestParam("titulo") String titulo,
                                    Model model,
                                    RedirectAttributes redirectAttributes) {
        Long usuarioId = managerUserSession.usuarioLogeado();
        if (usuarioId == null) {
            throw new UsuarioNoLogeadoException();
        }
        try {
            tareaService.modificaTarea(tareaId, titulo);
            redirectAttributes.addFlashAttribute("mensaje", "Tarea modificada correctamente");
            return "redirect:/equipos/" + equipoId + "/usuarios";
        } catch (TareaServiceException ex) {
            TareaData tarea = new TareaData();
            tarea.setId(tareaId);
            tarea.setTitulo(titulo);
            tarea.setEquipoId(equipoId);
            model.addAttribute("tarea", tarea);
            model.addAttribute("equipoId", equipoId);
            model.addAttribute("error", ex.getMessage());
            return "formEditarTareaEquipo";
        }
    }

    @PostMapping("/equipos/{equipoId}/tareas/{tareaId}/borrar")
    public String borrarTareaEquipo(@PathVariable Long equipoId,
                                    @PathVariable Long tareaId,
                                    RedirectAttributes redirectAttributes) {
        Long usuarioId = managerUserSession.usuarioLogeado();
        if (usuarioId == null) {
            throw new UsuarioNoLogeadoException();
        }
        try {
            tareaService.borraTarea(tareaId);
            redirectAttributes.addFlashAttribute("mensaje", "Tarea eliminada correctamente");
        } catch (TareaServiceException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/equipos/" + equipoId + "/usuarios";
    }
}