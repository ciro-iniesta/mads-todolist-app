package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.controller.exception.TareaNotFoundException;
import madstodolist.controller.exception.UsuarioNoAdministradorException;
import madstodolist.controller.exception.UsuarioNoLogeadoException;
import madstodolist.dto.NotaData;
import madstodolist.dto.UsuarioData;
import madstodolist.service.NotaService;
import madstodolist.service.TareaService;
import madstodolist.service.UsuarioService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class NotaController {

    @Autowired
    private NotaService notaService;

    @Autowired
    private TareaService tareaService;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private ManagerUserSession managerUserSession;

    @PostMapping("/tareas/{id}/notas")
    public String anyadirNota(@PathVariable("id") Long idTarea, @RequestParam("texto") String texto) {
        Long idUsuarioLogeado = comprobarLogeado();
        UsuarioData usuario = usuarioService.findById(idUsuarioLogeado);

        // Seguridad: Debe ser el dueño de la tarea O un administrador
        if (!tareaService.usuarioContieneTarea(idUsuarioLogeado, idTarea) && !usuario.isAdministrador()) {
            throw new UsuarioNoAdministradorException();
        }

        notaService.nuevaNota(idTarea, idUsuarioLogeado, texto);
        return "redirect:/usuarios/" + idUsuarioLogeado + "/tareas";
    }

    @PostMapping("/notas/{id}/editar")
    public String editarNota(@PathVariable("id") Long idNota, @RequestParam("texto") String texto) {
        Long idUsuarioLogeado = comprobarLogeado();
        UsuarioData usuario = usuarioService.findById(idUsuarioLogeado);
        NotaData nota = notaService.findById(idNota);

        if (nota == null)
            throw new TareaNotFoundException();

        // Seguridad: Debe ser el autor de la nota O un administrador
        if (!nota.getAutorId().equals(idUsuarioLogeado) && !usuario.isAdministrador()) {
            throw new UsuarioNoAdministradorException();
        }

        notaService.modificarNota(idNota, idUsuarioLogeado, texto);
        return "redirect:/usuarios/" + idUsuarioLogeado + "/tareas";
    }

    @PostMapping("/notas/{id}/borrar")
    public String borrarNota(@PathVariable("id") Long idNota) {
        Long idUsuarioLogeado = comprobarLogeado();
        UsuarioData usuario = usuarioService.findById(idUsuarioLogeado);
        NotaData nota = notaService.findById(idNota);

        if (nota == null)
            throw new TareaNotFoundException();

        // Seguridad: Debe ser el autor de la nota O un administrador
        if (!nota.getAutorId().equals(idUsuarioLogeado) && !usuario.isAdministrador()) {
            throw new UsuarioNoAdministradorException();
        }

        notaService.borrarNota(idNota, idUsuarioLogeado);
        return "redirect:/usuarios/" + idUsuarioLogeado + "/tareas";
    }

    // Método helper para no repetir código
    private Long comprobarLogeado() {
        Long idUsuarioLogeado = managerUserSession.usuarioLogeado();
        if (idUsuarioLogeado == null) {
            throw new UsuarioNoLogeadoException();
        }
        return idUsuarioLogeado;
    }
}