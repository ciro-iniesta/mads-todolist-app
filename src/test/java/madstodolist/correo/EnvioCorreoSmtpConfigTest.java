package madstodolist.correo;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

// Con spring.mail.host (Docker con Mailpit o producción): se envía por SMTP.
// Arrancar el contexto no conecta con el servidor; solo se conecta al enviar.
@SpringBootTest(properties = "spring.mail.host=localhost")
public class EnvioCorreoSmtpConfigTest {

    @Autowired
    private EnvioCorreo envioCorreo;

    @Test
    public void conServidorDeCorreoConfiguradoSeUsaSmtp() {
        assertThat(envioCorreo).isInstanceOf(EnvioCorreoSmtp.class);
    }
}