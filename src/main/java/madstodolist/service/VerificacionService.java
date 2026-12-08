package madstodolist.service;

import madstodolist.correo.EnvioCorreo;
import madstodolist.model.Usuario;
import madstodolist.repository.UsuarioRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.Duration;

// 029 · Verificación de la cuenta con un código enviado por correo.
@Service
public class VerificacionService {

    public static final int MINUTOS_VALIDEZ_CODIGO = 15;

    public enum ResultadoVerificacion {
        OK,
        INCORRECTO,
        CADUCADO
    }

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
        Usuario usuario = buscarUsuario(idUsuario);

        // El código nuevo nunca coincide con el anterior,
        // así el que se reenvía siempre invalida al viejo (COS 5).
        String codigo;
        do {
            codigo = generarCodigo();
        } while (codigo.equals(usuario.getCodigoVerificacion()));
        usuario.setVerificado(false);
        usuario.setCodigoVerificacion(codigo);
        usuario.setCodigoVerificacionExpira(ahora.plusMinutes(MINUTOS_VALIDEZ_CODIGO));
        usuarioRepository.save(usuario);

        envioCorreo.enviarCodigoVerificacion(usuario.getEmail(), codigo);
    }

    @Transactional
    public ResultadoVerificacion verificar(Long idUsuario, String codigo) {
        return verificar(idUsuario, codigo, LocalDateTime.now());
    }

    @Transactional
    public ResultadoVerificacion verificar(Long idUsuario, String codigo, LocalDateTime ahora) {
        Usuario usuario = buscarUsuario(idUsuario);
        // Primero el código: si no coincide (o no hay ninguno pendiente)
        // no revelamos si había uno caducado.
        String codigoGuardado = usuario.getCodigoVerificacion();
        if (codigoGuardado == null || !codigoGuardado.equals(codigo)) {
            return ResultadoVerificacion.INCORRECTO;
        }
        // "Más de 15 minutos": a los 15 justos todavía vale.
        if (ahora.isAfter(usuario.getCodigoVerificacionExpira())) {
            return ResultadoVerificacion.CADUCADO;
        }

        usuario.setVerificado(true);
        // Un código usado no debe poder reutilizarse.
        usuario.setCodigoVerificacion(null);
        usuario.setCodigoVerificacionExpira(null);
        usuarioRepository.save(usuario);
        return ResultadoVerificacion.OK;
    }

    @Transactional
    public void reenviarCodigo(Long idUsuario) {
        reenviarCodigo(idUsuario, LocalDateTime.now());
    }

    @Transactional
    public void reenviarCodigo(Long idUsuario, LocalDateTime ahora) {
        Usuario usuario = buscarUsuario(idUsuario);
        // Reenviar a una cuenta ya verificada la volvería a bloquear.
        if (usuario.isVerificado()) {
            throw new UsuarioServiceException("La cuenta ya está verificada");
        }
        // Mismo proceso que al registrarse: código nuevo, 15 min y correo.
        iniciarVerificacion(idUsuario, ahora);
    }

    // Número entre 000000 y 999999, siempre con 6 cifras.
    private String generarCodigo() {
        return String.format("%06d", random.nextInt(1_000_000));
    }

    private Usuario buscarUsuario(Long idUsuario) {
        return usuarioRepository.findById(idUsuario)
                .orElseThrow(() -> new UsuarioServiceException(
                        "El usuario " + idUsuario + " no existe"));
    }

    @Transactional(readOnly = true)
    public long segundosRestantes(Long idUsuario) {
        return segundosRestantes(idUsuario, LocalDateTime.now());
    }

    // Segundos hasta que caduque el código (0 si ya caducó o no hay ninguno).
    @Transactional(readOnly = true)
    public long segundosRestantes(Long idUsuario, LocalDateTime ahora) {
        LocalDateTime expira = buscarUsuario(idUsuario).getCodigoVerificacionExpira();
        if (expira == null || !ahora.isBefore(expira)) {
            return 0;
        }
        return Duration.between(ahora, expira).getSeconds();
    }
}