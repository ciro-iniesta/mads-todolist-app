package madstodolist.service;

import madstodolist.correo.EnvioCorreo;
import madstodolist.model.Usuario;
import madstodolist.repository.UsuarioRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;

// 029 · Verificación de la cuenta con un código enviado por correo.
@Service
public class VerificacionService {

    public static final int MINUTOS_VALIDEZ_CODIGO = 15;

    // SecureRandom y no Random: el código protege una cuenta,
    // no debe poder adivinarse a partir de códigos anteriores.
    private final SecureRandom random = new SecureRandom();

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private EnvioCorreo envioCorreo;

    @Transactional
    public void iniciarVerificacion(Long idUsuario) {
        iniciarVerificacion(idUsuario, LocalDateTime.now());
    }

    // Recibe "ahora" como parámetro para que los tests no dependan del reloj.
    @Transactional
    public void iniciarVerificacion(Long idUsuario, LocalDateTime ahora) {
        Usuario usuario = usuarioRepository.findById(idUsuario)
                .orElseThrow(() -> new UsuarioServiceException(
                        "El usuario " + idUsuario + " no existe"));

        String codigo = generarCodigo();
        usuario.setVerificado(false);
        usuario.setCodigoVerificacion(codigo);
        usuario.setCodigoVerificacionExpira(ahora.plusMinutes(MINUTOS_VALIDEZ_CODIGO));
        usuarioRepository.save(usuario);

        envioCorreo.enviarCodigoVerificacion(usuario.getEmail(), codigo);
    }

    // Número entre 000000 y 999999, siempre con 6 cifras.
    private String generarCodigo() {
        return String.format("%06d", random.nextInt(1_000_000));
    }
}