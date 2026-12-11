package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.controller.exception.UsuarioNoLogeadoException;
import madstodolist.dto.Sugerencia;
import madstodolist.service.SugerenciaService;
import madstodolist.service.UsuarioService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

// 024 · Página "¿Qué hago ahora?".
@Controller
public class SugerenciaController {

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private SugerenciaService sugerenciaService;

    @Autowired
    private ManagerUserSession managerUserSession;

    private void comprobarUsuarioLogeado(Long idUsuario) {
        Long idUsuarioLogeado = managerUserSession.usuarioLogeado();
        if (!idUsuario.equals(idUsuarioLogeado)) {
            throw new UsuarioNoLogeadoException();
        }
    }

    // "Otra sugerencia" no guarda nada en sesión: pide la siguiente posición de la
    // clasificación (?posicion=1, 2...). Al pasarse del final se avisa de que se acabaron.
    @GetMapping("/usuarios/{id}/que-hago-ahora")
    public String queHagoAhora(@PathVariable(value = "id") Long idUsuario,
                               @RequestParam(value = "posicion", defaultValue = "0") int posicion,
                               Model model) {
        comprobarUsuarioLogeado(idUsuario);

        List<Sugerencia> sugerencias = sugerenciaService.sugerencias(idUsuario);
        int actual = Math.max(posicion, 0);

        model.addAttribute("usuario", usuarioService.findById(idUsuario));
        model.addAttribute("total", sugerencias.size());
        model.addAttribute("posicion", actual);
        if (actual < sugerencias.size()) {
            model.addAttribute("sugerencia", sugerencias.get(actual));
        }
        return "queHagoAhora";
    }
}