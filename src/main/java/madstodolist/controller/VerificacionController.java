package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.UsuarioData;
import madstodolist.service.UsuarioService;
import madstodolist.service.UsuarioServiceException;
import madstodolist.service.VerificacionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

// 029 · Pantalla "Verifica tu correo".
// Solo la puede usar quien está pendiente de verificar (tras registrarse
// o tras hacer login sin haber verificado); nadie más.
@Controller
public class VerificacionController {

    @Autowired
    private VerificacionService verificacionService;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private ManagerUserSession managerUserSession;

    @GetMapping("/verificacion")
    public String formVerificacion(Model model) {
        Long idUsuario = managerUserSession.usuarioPendienteVerificacion();
        if (idUsuario == null) {
            return "redirect:/login";
        }
        return prepararFormulario(idUsuario, model);
    }

    @PostMapping("/verificacion")
    public String verificar(@RequestParam(defaultValue = "") String codigo, Model model) {
        Long idUsuario = managerUserSession.usuarioPendienteVerificacion();
        if (idUsuario == null) {
            return "redirect:/login";
        }

        // Quitamos espacios por si el usuario pega "123 456".
        String codigoLimpio = codigo.replaceAll("\\s", "");

        switch (verificacionService.verificar(idUsuario, codigoLimpio)) {
            case OK:
                UsuarioData usuario = usuarioService.findById(idUsuario);
                managerUserSession.logearUsuario(idUsuario, usuario.isAdministrador());
                return usuario.isAdministrador()
                        ? "redirect:/registrados"
                        : "redirect:/usuarios/" + idUsuario + "/tareas";
            case CADUCADO:
                model.addAttribute("error",
                        "El código ha caducado. Pide uno nuevo con «Reenviar código».");
                model.addAttribute("caducado", true);
                break;
            default:
                model.addAttribute("error",
                        "El código no es correcto. Revísalo e inténtalo de nuevo.");
        }
        return prepararFormulario(idUsuario, model);
    }

    @PostMapping("/verificacion/reenviar")
    public String reenviar(RedirectAttributes redirectAttributes) {
        Long idUsuario = managerUserSession.usuarioPendienteVerificacion();
        if (idUsuario == null) {
            return "redirect:/login";
        }
        try {
            verificacionService.reenviarCodigo(idUsuario);
        } catch (UsuarioServiceException e) {
            // La cuenta ya estaba verificada: que haga login normal.
            return "redirect:/login";
        }
        // Flash: el mensaje sobrevive a la redirección y se muestra una sola vez.
        redirectAttributes.addFlashAttribute("mensaje",
                "Te hemos enviado un código nuevo. El anterior ya no sirve.");
        return "redirect:/verificacion";
    }

    private String prepararFormulario(Long idUsuario, Model model) {
        UsuarioData usuario = usuarioService.findById(idUsuario);
        model.addAttribute("email", usuario.getEmail());
        model.addAttribute("segundosRestantes", verificacionService.segundosRestantes(idUsuario));
        return "formVerificacion";
    }
}