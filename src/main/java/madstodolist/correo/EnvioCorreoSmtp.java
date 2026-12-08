package madstodolist.correo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

import javax.mail.MessagingException;
import javax.mail.internet.MimeMessage;

// Envío real del código por SMTP (Mailpit en Docker, o un servidor real
// en producción). Solo se activa si hay un servidor configurado.
@ConditionalOnExpression("!'${spring.mail.host:}'.isEmpty()")
@Component
public class EnvioCorreoSmtp implements EnvioCorreo {

    private static final Logger logger = LoggerFactory.getLogger(EnvioCorreoSmtp.class);

    private final JavaMailSender mailSender;
    private final String remitente;

    // Inyección por constructor: con un único constructor Spring no necesita
    // @Autowired, y en el test unitario podemos pasar un mock sin Spring.
    @SuppressWarnings("SpringJavaInjectionPointsAutowiringInspection")
    public EnvioCorreoSmtp(JavaMailSender mailSender,
                           @Value("${app.correo.remitente:no-reply@todolist.local}") String remitente) {
        this.mailSender = mailSender;
        this.remitente = remitente;
    }

    @Override
    public void enviarCodigoVerificacion(String email, String codigo) {
        try {
            MimeMessage mensaje = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mensaje, "UTF-8");
            helper.setFrom(remitente);
            helper.setTo(email);
            helper.setSubject(codigo + " es tu código de verificación de ToDoList");
            helper.setText(cuerpoHtml(codigo), true);
            mailSender.send(mensaje);
        } catch (MessagingException | MailException e) {
            // No propagamos el error: el registro debe completarse y el usuario
            // puede pedir otro código con "Reenviar código".
            logger.error("No se pudo enviar el código de verificación a {}: {}",
                    email, e.getMessage());
        }
    }

    // Correo HTML con estilos en línea (los clientes de correo ignoran el CSS externo).
    private String cuerpoHtml(String codigo) {
        return "<div style=\"font-family:Arial,Helvetica,sans-serif;background:#f5f3ff;padding:32px 16px\">"
                + "<div style=\"max-width:440px;margin:0 auto;background:#ffffff;border-radius:16px;"
                + "padding:32px;text-align:center;color:#1e293b\">"
                + "<p style=\"font-weight:bold;font-size:18px;margin:0 0 24px\">&#10003; ToDoList</p>"
                + "<h1 style=\"font-size:22px;margin:0 0 8px\">Verifica tu correo</h1>"
                + "<p style=\"color:#64748b;margin:0 0 24px\">Introduce este código en la aplicación:</p>"
                + "<p style=\"font-size:34px;font-weight:bold;letter-spacing:10px;color:#4f46e5;"
                + "background:#eef2ff;border-radius:12px;padding:16px;margin:0 0 24px\">" + codigo + "</p>"
                + "<p style=\"color:#64748b;font-size:14px;margin:0\">El código caduca en 15 minutos. "
                + "Si no has creado una cuenta en ToDoList, ignora este correo.</p>"
                + "</div></div>";
    }
}