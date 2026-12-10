package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.service.EquipoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import javax.servlet.http.HttpServletRequest;

@ControllerAdvice
public class GlobalControllerAdvice {

    @Autowired
    private ManagerUserSession managerUserSession;

    @Autowired
    private EquipoService equipoService;

    @ModelAttribute("contadorInvitaciones")
    public long contadorInvitaciones(HttpServletRequest request) {
        if (request.getSession(false) == null) {
            return 0L;
        }
        Long idUsuario = managerUserSession.usuarioLogeado();
        if (idUsuario == null) {
            return 0L;
        }
        return equipoService.contarInvitacionesPendientes(idUsuario);
    }
}