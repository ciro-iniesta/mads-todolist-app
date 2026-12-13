package madstodolist.authentication;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.servlet.http.HttpSession;

@Component
public class ManagerUserSession {

    @Autowired
    HttpSession session;

    // Añadimos el id de usuario en la sesión HTTP para hacer
    // una autorización sencilla. En los métodos de controllers
    // comprobamos si el id del usuario logeado coincide con el obtenido
    // desde la URL
    public void logearUsuario(Long idUsuario, boolean administrador) {
        session.setAttribute("idUsuarioLogeado", idUsuario);
        session.setAttribute("usuarioAdministrador", administrador);
        session.removeAttribute("idUsuarioPendienteVerificacion");
    }

    public Long usuarioLogeado() {
        return (Long) session.getAttribute("idUsuarioLogeado");
    }

    public boolean usuarioAdministrador(){
        return Boolean.TRUE.equals(session.getAttribute("usuarioAdministrador"));
    }

    public void logout() {
        session.setAttribute("idUsuarioLogeado", null);
        session.setAttribute("usuarioAdministrador", null);
        session.removeAttribute("idUsuarioPendienteVerificacion");
    }

    // 029: usuario registrado (o que ha hecho login) que aún no ha
    // verificado su correo. NO está logeado: solo puede usar /verificacion.
    public void marcarPendienteVerificacion(Long idUsuario) {
        session.setAttribute("idUsuarioPendienteVerificacion", idUsuario);
    }

    public Long usuarioPendienteVerificacion() {
        return (Long) session.getAttribute("idUsuarioPendienteVerificacion");
    }
}
