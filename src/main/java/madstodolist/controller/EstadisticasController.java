package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.controller.exception.EquipoNoPermitidoException;
import madstodolist.controller.exception.UsuarioNoLogeadoException;
import madstodolist.dto.EquipoData;
import madstodolist.service.EquipoService;
import madstodolist.service.EstadisticasService;
import madstodolist.service.EstadisticasServiceException;
import madstodolist.service.UsuarioService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

// 033 · Página de estadísticas con dos pestañas: Personal y Equipos.
@Controller
public class EstadisticasController {

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private EstadisticasService estadisticasService;

    @Autowired
    private EquipoService equipoService;

    @Autowired
    private ManagerUserSession managerUserSession;

    private void comprobarUsuarioLogeado(Long idUsuario) {
        Long idUsuarioLogeado = managerUserSession.usuarioLogeado();
        if (!idUsuario.equals(idUsuarioLogeado)) {
            throw new UsuarioNoLogeadoException();
        }
    }

    @GetMapping("/usuarios/{id}/estadisticas")
    public String estadisticas(@PathVariable(value = "id") Long idUsuario,
                               @RequestParam(value = "pestana", defaultValue = "personal") String pestana,
                               @RequestParam(value = "equipo", required = false) Long idEquipo,
                               Model model) {
        comprobarUsuarioLogeado(idUsuario);
        model.addAttribute("usuario", usuarioService.findById(idUsuario));

        boolean verEquipos = "equipos".equals(pestana);
        model.addAttribute("pestana", verEquipos ? "equipos" : "personal");

        if (!verEquipos) {
            model.addAttribute("estadisticas", estadisticasService.personales(idUsuario));
            return "estadisticas";
        }

        // Pestaña Equipos. El desplegable solo ofrece mis equipos (COS 4)...
        List<EquipoData> misEquipos = equipoService.equiposUsuario(idUsuario);
        model.addAttribute("misEquipos", misEquipos);
        if (idEquipo == null && !misEquipos.isEmpty()) {
            idEquipo = misEquipos.get(0).getId();   // si no se elige ninguno, el primero
        }
        if (idEquipo != null) {
            try {
                model.addAttribute("estadisticasEquipo",
                        estadisticasService.deEquipo(idEquipo, idUsuario));
            } catch (EstadisticasServiceException e) {
                // ...y aunque se escriba en la URL el id de otro equipo, el servicio lo impide
                throw new EquipoNoPermitidoException();
            }
        }
        return "estadisticas";
    }
}