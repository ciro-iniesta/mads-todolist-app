package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.controller.exception.TareaNotFoundException;
import madstodolist.controller.exception.UsuarioNoLogeadoException;
import madstodolist.dto.TareaData;
import madstodolist.model.EstadoTarea;
import madstodolist.service.TareaService;
import madstodolist.service.UsuarioService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

// 025 · Otras formas de ver las tareas: tablero Kanban (y calendario).
@Controller
public class VistaTareasController {

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private TareaService tareaService;

    @Autowired
    private ManagerUserSession managerUserSession;

    private void comprobarUsuarioLogeado(Long idUsuario) {
        Long idUsuarioLogeado = managerUserSession.usuarioLogeado();
        if (!idUsuario.equals(idUsuarioLogeado)) {
            throw new UsuarioNoLogeadoException();
        }
    }

    @GetMapping("/usuarios/{id}/tareas/kanban")
    public String kanban(@PathVariable(value = "id") Long idUsuario, Model model) {
        comprobarUsuarioLogeado(idUsuario);

        List<TareaData> tareas = tareaService.allTareasUsuario(idUsuario);
        model.addAttribute("usuario", usuarioService.findById(idUsuario));
        model.addAttribute("pendientes", conEstado(tareas, EstadoTarea.PENDIENTE));
        model.addAttribute("enCurso", conEstado(tareas, EstadoTarea.EN_CURSO));
        model.addAttribute("hechas", conEstado(tareas, EstadoTarea.HECHA));
        return "kanbanTareas";
    }

    // Lo llama el JavaScript del tablero al soltar una tarjeta en otra columna.
    // @ResponseBody: la respuesta es JSON (Jackson convierte el Map), no una plantilla.
    @PostMapping("/tareas/{id}/estado")
    @ResponseBody
    public Map<String, Object> cambiarEstado(@PathVariable(value = "id") Long idTarea,
                                             @RequestParam EstadoTarea estado) {
        TareaData tarea = tareaService.findById(idTarea);
        if (tarea == null) {
            throw new TareaNotFoundException();
        }
        // Primera barrera: la tarea tiene que ser del usuario logeado (401 si no).
        comprobarUsuarioLogeado(tarea.getUsuarioId());

        // Segunda barrera: el servicio vuelve a comprobar el propietario.
        TareaData actualizada = tareaService.cambiarEstado(
                managerUserSession.usuarioLogeado(), idTarea, estado);

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("id", actualizada.getId());
        respuesta.put("estado", actualizada.getEstado().name());
        respuesta.put("completada", actualizada.isCompletada());
        return respuesta;
    }

    private List<TareaData> conEstado(List<TareaData> tareas, EstadoTarea estado) {
        return tareas.stream()
                .filter(tarea -> tarea.getEstado() == estado)
                .collect(Collectors.toList());
    }
}