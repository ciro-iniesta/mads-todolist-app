package madstodolist.correo;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

// Sin spring.mail.host (desarrollo y tests): el código va al log.
@SpringBootTest
public class EnvioCorreoConfigTest {

    @Autowired
    private EnvioCorreo envioCorreo;

    @Test
    public void sinServidorDeCorreoConfiguradoSeUsaElLog() {
        assertThat(envioCorreo).isInstanceOf(EnvioCorreoLog.class);
    }
}