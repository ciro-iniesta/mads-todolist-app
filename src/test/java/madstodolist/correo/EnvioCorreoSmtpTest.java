package madstodolist.correo;

import org.junit.jupiter.api.Test;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;

import javax.mail.Session;
import javax.mail.internet.MimeMessage;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

// Test unitario puro: no arranca Spring ni base de datos.
// El servidor de correo (JavaMailSender) es un mock: no sale ningún correo.
public class EnvioCorreoSmtpTest {

    private final JavaMailSender mailSender = mock(JavaMailSender.class);
    private final EnvioCorreoSmtp envioCorreo =
            new EnvioCorreoSmtp(mailSender, "no-reply@todolist.es");

    // El mock devuelve un mensaje real y vacío que el servicio rellenará.
    private MimeMessage mensajeVacio() {
        MimeMessage mensaje = new MimeMessage(Session.getInstance(new Properties()));
        when(mailSender.createMimeMessage()).thenReturn(mensaje);
        return mensaje;
    }

    @Test
    public void enviaUnCorreoConElCodigoAlUsuario() throws Exception {
        MimeMessage mensaje = mensajeVacio();

        envioCorreo.enviarCodigoVerificacion("ana@ua.es", "042137");

        verify(mailSender).send(mensaje);
        assertThat(mensaje.getAllRecipients()[0].toString()).isEqualTo("ana@ua.es");
        assertThat(mensaje.getFrom()[0].toString()).isEqualTo("no-reply@todolist.es");
        // El código en el asunto: se ve en la notificación sin abrir el correo.
        assertThat(mensaje.getSubject()).contains("042137");
        assertThat((String) mensaje.getContent())
                .contains("042137")
                .contains("15 minutos");
    }

    @Test
    public void siFallaElServidorDeCorreoNoSeRompeElRegistro() {
        mensajeVacio();
        doThrow(new MailSendException("Servidor SMTP caído"))
                .when(mailSender).send(any(MimeMessage.class));

        // El usuario verá la pantalla de verificación y podrá pulsar "Reenviar".
        assertThatCode(() -> envioCorreo.enviarCodigoVerificacion("ana@ua.es", "042137"))
                .doesNotThrowAnyException();
    }
}