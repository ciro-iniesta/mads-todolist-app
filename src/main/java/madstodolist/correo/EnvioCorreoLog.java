package madstodolist.correo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;


// Implementación de desarrollo: en vez de enviar el correo,
// escribe el código en el log de la aplicación.
@ConditionalOnExpression("'${spring.mail.host:}'.isEmpty()")
@Component
public class EnvioCorreoLog implements EnvioCorreo {

    private static final Logger logger = LoggerFactory.getLogger(EnvioCorreoLog.class);

    @Override
    public void enviarCodigoVerificacion(String email, String codigo) {
        logger.info("Código de verificación para {}: {}", email, codigo);
    }
}