package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.controller.exception.UsuarioNoAdministradorException;
import madstodolist.controller.exception.UsuarioNoLogeadoException;
import madstodolist.dto.EquipoData;
import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import madstodolist.model.Prioridad;
import madstodolist.service.EquipoService;
import madstodolist.service.EquipoServiceException;
import madstodolist.service.TareaService;
import madstodolist.service.TareaServiceException;
import madstodolist.service.UsuarioService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

import madstodolist.dto.InvitacionEquipoData;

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
                    e);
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
        model.addAttribute("capacidadMaxima", null);
        model.addAttribute("privado", false);

        return "formNuevoEquipo";
    }

    @PostMapping("/equipos/nuevo")
    public String crearEquipo(@RequestParam("nombre") String nombre,
            @RequestParam(value = "descripcion", required = false) String descripcion,
            @RequestParam(value = "capacidadMaxima", required = false) Integer capacidadMaxima,
            @RequestParam(value = "privado", defaultValue = "false") boolean privado,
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
            equipoService.crearEquipo(nombre, descripcion, idUsuario, capacidadMaxima, privado);

            flash.addFlashAttribute(
                    "mensaje", "Equipo creado correctamente");

            return "redirect:/equipos";

        } catch (EquipoServiceException e) {
            model.addAttribute("usuario", usuario);
            model.addAttribute("nombre", nombre);
            model.addAttribute("descripcion", descripcion);
            model.addAttribute("capacidadMaxima", capacidadMaxima);
            model.addAttribute("privado", privado);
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

        try {
            equipoService.recuperarEquipo(id);

        } catch (EquipoServiceException e) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Equipo no encontrado",
                    e);
        }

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

        try {
            equipoService.recuperarEquipo(id);

        } catch (EquipoServiceException e) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Equipo no encontrado",
                    e);
        }

        try {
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
        exigirMiembro(equipoId, usuarioId);

        TareaData tarea = tareaService.findById(tareaId);
        if (tarea == null || tarea.getEquipoId() == null || !tarea.getEquipoId().equals(equipoId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Tarea no encontrada");
        }

        model.addAttribute("tarea", tarea);
        model.addAttribute("tareaData", tarea);
        model.addAttribute("prioridades", Prioridad.values());
        model.addAttribute("equipoId", equipoId);
        return "formEditarTarea";
    }

    @PostMapping("/equipos/{equipoId}/tareas/{tareaId}/editar")
    public String editarTareaEquipo(@PathVariable Long equipoId,
            @PathVariable Long tareaId,
            @RequestParam("titulo") String titulo,
            @RequestParam(value = "fechaLimite", required = false) String fechaLimite,
            @RequestParam(value = "prioridad", required = false) Prioridad prioridad,
            Model model,
            RedirectAttributes redirectAttributes) {
        Long usuarioId = managerUserSession.usuarioLogeado();
        if (usuarioId == null) {
            throw new UsuarioNoLogeadoException();
        }
        exigirMiembro(equipoId, usuarioId);

        TareaData existente = tareaService.findById(tareaId);
        if (existente == null || existente.getEquipoId() == null || !existente.getEquipoId().equals(equipoId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Tarea no encontrada");
        }

        LocalDate fechaParseada = (fechaLimite != null && !fechaLimite.trim().isEmpty())
                ? LocalDate.parse(fechaLimite)
                : null;
        Prioridad prioridadFinal = prioridad != null ? prioridad : existente.getPrioridad();

        try {
            tareaService.modificaTarea(tareaId, titulo, fechaParseada, prioridadFinal);
            redirectAttributes.addFlashAttribute("mensaje", "Tarea modificada correctamente");
            return "redirect:/equipos/" + equipoId + "/usuarios";
        } catch (TareaServiceException ex) {
            TareaData tareaForm = new TareaData();
            tareaForm.setId(tareaId);
            tareaForm.setTitulo(titulo);
            tareaForm.setFechaLimite(fechaParseada);
            tareaForm.setPrioridad(prioridadFinal);
            model.addAttribute("tarea", existente);
            model.addAttribute("tareaData", tareaForm);
            model.addAttribute("prioridades", Prioridad.values());
            model.addAttribute("equipoId", equipoId);
            model.addAttribute("error", ex.getMessage());
            return "formEditarTarea";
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

    @PostMapping("/equipos/{equipoId}/tareas/{tareaId}/asignar")
    public String asignarTareaEquipo(@PathVariable Long equipoId,
            @PathVariable Long tareaId,
            @RequestParam(value = "asignadoId", required = false) Long asignadoId,
            RedirectAttributes redirectAttributes) {
        Long idUsuario = managerUserSession.usuarioLogeado();
        if (idUsuario == null || usuarioService.findById(idUsuario) == null) {
            throw new UsuarioNoLogeadoException();
        }

        exigirMiembro(equipoId, idUsuario);

        TareaData existente = tareaService.findById(tareaId);
        if (existente == null || existente.getEquipoId() == null || !existente.getEquipoId().equals(equipoId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Tarea no encontrada");
        }

        try {
            tareaService.asignarTarea(equipoId, tareaId, idUsuario, asignadoId);
            redirectAttributes.addFlashAttribute("mensaje", "Asignación actualizada correctamente");
        } catch (TareaServiceException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }

        return "redirect:/equipos/" + equipoId + "/usuarios";
    }

    @GetMapping("/equipos/{id}/capacidad")
    public String formularioCapacidadEquipo(@PathVariable("id") Long id,
            Model model) {
        Long idUsuario = managerUserSession.usuarioLogeado();
        if (idUsuario == null) {
            throw new UsuarioNoLogeadoException();
        }

        UsuarioData usuario = usuarioService.findById(idUsuario);
        if (usuario == null) {
            throw new UsuarioNoLogeadoException();
        }

        EquipoData equipo;
        try {
            equipo = equipoService.recuperarEquipo(id);
        } catch (EquipoServiceException e) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Equipo no encontrado", e);
        }

        boolean esPropietario = equipo.getPropietarioId() != null
                && equipo.getPropietarioId().equals(idUsuario);
        if (!usuario.isAdministrador() && !esPropietario) {
            throw new UsuarioNoAdministradorException();
        }

        model.addAttribute("usuario", usuario);
        model.addAttribute("equipo", equipo);
        return "formCapacidadEquipo";
    }

    @PostMapping("/equipos/{id}/capacidad")
    public String actualizarCapacidadEquipo(@PathVariable("id") Long id,
            @RequestParam(value = "capacidadMaxima", required = false) Integer capacidadMaxima,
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

        EquipoData equipo;
        try {
            equipo = equipoService.recuperarEquipo(id);
        } catch (EquipoServiceException e) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Equipo no encontrado", e);
        }

        try {
            equipoService.actualizarCapacidadMaxima(id, idUsuario, capacidadMaxima);
            flash.addFlashAttribute("mensaje", "Capacidad máxima actualizada correctamente");
            return "redirect:/equipos";
        } catch (EquipoServiceException e) {
            model.addAttribute("usuario", usuario);
            model.addAttribute("equipo", equipo);
            model.addAttribute("error", e.getMessage());
            return "formCapacidadEquipo";
        }
    }

    @PostMapping("/equipos/{id}/unirse-codigo")
    public String unirseAEquipoConCodigo(@PathVariable("id") Long id,
            @RequestParam(value = "codigo", required = false) String codigo,
            RedirectAttributes flash) {
        Long idUsuario = managerUserSession.usuarioLogeado();

        if (idUsuario == null || usuarioService.findById(idUsuario) == null) {
            throw new UsuarioNoLogeadoException();
        }

        try {
            equipoService.recuperarEquipo(id);
        } catch (EquipoServiceException e) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Equipo no encontrado",
                    e);
        }

        try {
            equipoService.unirseAEquipoConCodigo(id, idUsuario, codigo);
            flash.addFlashAttribute("mensaje", "Te has unido al equipo correctamente");
        } catch (EquipoServiceException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }

        return "redirect:/equipos";
    }

    @GetMapping("/equipos/{id}/privacidad")
    public String formularioPrivacidadEquipo(@PathVariable("id") Long id,
            Model model) {
        Long idUsuario = managerUserSession.usuarioLogeado();
        if (idUsuario == null) {
            throw new UsuarioNoLogeadoException();
        }

        UsuarioData usuario = usuarioService.findById(idUsuario);
        if (usuario == null) {
            throw new UsuarioNoLogeadoException();
        }

        EquipoData equipo;
        try {
            equipo = equipoService.recuperarEquipo(id);
        } catch (EquipoServiceException e) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Equipo no encontrado", e);
        }

        boolean esPropietario = equipo.getPropietarioId() != null
                && equipo.getPropietarioId().equals(idUsuario);
        if (!usuario.isAdministrador() && !esPropietario) {
            throw new UsuarioNoAdministradorException();
        }

        model.addAttribute("usuario", usuario);
        model.addAttribute("equipo", equipo);
        return "formPrivacidadEquipo";
    }

    @PostMapping("/equipos/{id}/privacidad")
    public String actualizarPrivacidadEquipo(@PathVariable("id") Long id,
            @RequestParam(value = "privado", defaultValue = "false") boolean privado,
            RedirectAttributes flash) {
        Long idUsuario = managerUserSession.usuarioLogeado();
        if (idUsuario == null) {
            throw new UsuarioNoLogeadoException();
        }

        UsuarioData usuario = usuarioService.findById(idUsuario);
        if (usuario == null) {
            throw new UsuarioNoLogeadoException();
        }

        EquipoData equipo;
        try {
            equipo = equipoService.recuperarEquipo(id);
        } catch (EquipoServiceException e) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Equipo no encontrado", e);
        }

        boolean esPropietario = equipo.getPropietarioId() != null
                && equipo.getPropietarioId().equals(idUsuario);
        if (!usuario.isAdministrador() && !esPropietario) {
            throw new UsuarioNoAdministradorException();
        }

        try {
            equipoService.actualizarPrivacidadEquipo(id, idUsuario, privado);
            flash.addFlashAttribute("mensaje", "Privacidad del equipo actualizada correctamente");
        } catch (EquipoServiceException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }

        return "redirect:/equipos";
    }

    @PostMapping("/equipos/{id}/regenerar-codigo")
    public String regenerarCodigoInvitacion(@PathVariable("id") Long id,
            RedirectAttributes flash) {
        Long idUsuario = managerUserSession.usuarioLogeado();
        if (idUsuario == null) {
            throw new UsuarioNoLogeadoException();
        }

        UsuarioData usuario = usuarioService.findById(idUsuario);
        if (usuario == null) {
            throw new UsuarioNoLogeadoException();
        }

        EquipoData equipo;
        try {
            equipo = equipoService.recuperarEquipo(id);
        } catch (EquipoServiceException e) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Equipo no encontrado", e);
        }

        boolean esPropietario = equipo.getPropietarioId() != null
                && equipo.getPropietarioId().equals(idUsuario);
        if (!usuario.isAdministrador() && !esPropietario) {
            throw new UsuarioNoAdministradorException();
        }

        try {
            equipoService.regenerarCodigoInvitacion(id, idUsuario);
            flash.addFlashAttribute("mensaje", "Código de invitación regenerado correctamente");
        } catch (EquipoServiceException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }

        return "redirect:/equipos";
    }

    @PostMapping("/equipos/{id}/invitar")
    public String invitarUsuarioAEquipo(@PathVariable("id") Long id,
            @RequestParam("email") String email,
            RedirectAttributes flash) {
        Long idUsuario = managerUserSession.usuarioLogeado();

        if (idUsuario == null || usuarioService.findById(idUsuario) == null) {
            throw new UsuarioNoLogeadoException();
        }

        exigirMiembro(id, idUsuario);

        try {
            equipoService.invitarUsuarioAEquipo(id, idUsuario, email);
            flash.addFlashAttribute("mensaje", "Invitación enviada correctamente");
        } catch (EquipoServiceException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }

        return "redirect:/equipos/" + id + "/usuarios";
    }

    @GetMapping("/buzon")
    public String verBuzon(Model model) {
        Long idUsuario = managerUserSession.usuarioLogeado();

        if (idUsuario == null) {
            throw new UsuarioNoLogeadoException();
        }

        UsuarioData usuario = usuarioService.findById(idUsuario);
        if (usuario == null) {
            throw new UsuarioNoLogeadoException();
        }

        List<InvitacionEquipoData> invitaciones = equipoService.invitacionesPendientesUsuario(idUsuario);

        model.addAttribute("usuario", usuario);
        model.addAttribute("invitaciones", invitaciones);

        return "buzon";
    }

    @PostMapping("/buzon/invitaciones/{id}/aceptar")
    public String aceptarInvitacionBuzon(@PathVariable("id") Long id,
            RedirectAttributes flash) {
        Long idUsuario = managerUserSession.usuarioLogeado();

        if (idUsuario == null || usuarioService.findById(idUsuario) == null) {
            throw new UsuarioNoLogeadoException();
        }

        try {
            equipoService.aceptarInvitacion(id, idUsuario);
            flash.addFlashAttribute("mensaje", "Te has unido al equipo correctamente");
        } catch (EquipoServiceException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }

        return "redirect:/buzon";
    }

    @PostMapping("/buzon/invitaciones/{id}/rechazar")
    public String rechazarInvitacionBuzon(@PathVariable("id") Long id,
            RedirectAttributes flash) {
        Long idUsuario = managerUserSession.usuarioLogeado();

        if (idUsuario == null || usuarioService.findById(idUsuario) == null) {
            throw new UsuarioNoLogeadoException();
        }

        try {
            equipoService.rechazarInvitacion(id, idUsuario);
            flash.addFlashAttribute("mensaje", "Invitación rechazada");
        } catch (EquipoServiceException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }

        return "redirect:/buzon";
    }

    @GetMapping("/equipos/{id}/papelera")
    public String papeleraEquipo(@PathVariable("id") Long id, Model model) {
        Long idUsuario = managerUserSession.usuarioLogeado();
        if (idUsuario == null) {
            throw new UsuarioNoLogeadoException();
        }
        UsuarioData usuario = usuarioService.findById(idUsuario);
        if (usuario == null) {
            throw new UsuarioNoLogeadoException();
        }

        exigirMiembro(id, idUsuario);

        EquipoData equipo = equipoService.recuperarEquipo(id);
        List<TareaData> tareasPapelera = tareaService.tareasEnPapeleraEquipo(id, idUsuario);

        model.addAttribute("usuario", usuario);
        model.addAttribute("equipo", equipo);
        model.addAttribute("tareas", tareasPapelera);
        return "papeleraEquipo";
    }

    @PostMapping("/equipos/{equipoId}/tareas/{tareaId}/restaurar")
    public String restaurarTareaEquipo(@PathVariable Long equipoId,
            @PathVariable Long tareaId,
            RedirectAttributes flash) {
        Long idUsuario = managerUserSession.usuarioLogeado();
        if (idUsuario == null || usuarioService.findById(idUsuario) == null) {
            throw new UsuarioNoLogeadoException();
        }

        exigirMiembro(equipoId, idUsuario);

        TareaData existente = tareaService.findById(tareaId);
        if (existente == null || existente.getEquipoId() == null || !existente.getEquipoId().equals(equipoId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Tarea no encontrada");
        }

        try {
            tareaService.restaurarTareaEquipo(equipoId, tareaId, idUsuario);
            flash.addFlashAttribute("mensaje", "Tarea restaurada correctamente");
        } catch (TareaServiceException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/equipos/" + equipoId + "/papelera";
    }

    @PostMapping("/equipos/{equipoId}/tareas/{tareaId}/eliminar-definitivamente")
    public String eliminarTareaEquipoDefinitivamente(@PathVariable Long equipoId,
            @PathVariable Long tareaId,
            RedirectAttributes flash) {
        Long idUsuario = managerUserSession.usuarioLogeado();
        if (idUsuario == null || usuarioService.findById(idUsuario) == null) {
            throw new UsuarioNoLogeadoException();
        }

        exigirMiembro(equipoId, idUsuario);

        TareaData existente = tareaService.findById(tareaId);
        if (existente == null || existente.getEquipoId() == null || !existente.getEquipoId().equals(equipoId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Tarea no encontrada");
        }

        try {
            tareaService.eliminarTareaEquipoDefinitivamente(equipoId, tareaId, idUsuario);
            flash.addFlashAttribute("mensaje", "Tarea eliminada definitivamente");
        } catch (TareaServiceException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/equipos/" + equipoId + "/papelera";
    }

    @PostMapping("/equipos/{id}/papelera/vaciar")
    public String vaciarPapeleraEquipo(@PathVariable("id") Long id, RedirectAttributes flash) {
        Long idUsuario = managerUserSession.usuarioLogeado();
        if (idUsuario == null || usuarioService.findById(idUsuario) == null) {
            throw new UsuarioNoLogeadoException();
        }

        exigirMiembro(id, idUsuario);

        try {
            tareaService.vaciarPapeleraEquipo(id, idUsuario);
            flash.addFlashAttribute("mensaje", "Papelera del equipo vaciada correctamente");
        } catch (TareaServiceException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/equipos/" + id + "/papelera";
    }

    @PostMapping("/equipos/{id}/descripcion")
    public String modificarDescripcion(@PathVariable("id") Long id,
                                       @RequestParam(value = "descripcion", defaultValue = "") String descripcion,
                                       RedirectAttributes flash) {

        exigirAdministrador();

        try {
            equipoService.recuperarEquipo(id);
        } catch (EquipoServiceException e) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Equipo no encontrado", e);
        }

        try {
            equipoService.modificarDescripcionEquipo(id, descripcion);

            flash.addFlashAttribute(
                    "mensaje", "Descripción del equipo actualizada");

        } catch (EquipoServiceException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }

        return "redirect:/equipos/" + id + "/usuarios";
    }
}