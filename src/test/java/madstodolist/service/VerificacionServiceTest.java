package madstodolist.service;

import madstodolist.correo.EnvioCorreo;
import madstodolist.dto.UsuarioData;
import madstodolist.model.Usuario;
import madstodolist.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.jdbc.Sql;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@SpringBootTest
@Sql(scripts = "/clean-db.sql")
public class VerificacionServiceTest {

    @Autowired
    private VerificacionService verificacionService;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private UsuarioRepository usuarioRepository;

    // Sustituye el envío real por un mock: no sale ningún correo
    // y podemos comprobar con qué datos se ha llamado.
    @MockBean
    private EnvioCorreo envioCorreo;

    private static final LocalDateTime AHORA = LocalDateTime.of(2026, 12, 8, 12, 0);

    private Long registrarUsuario(String email) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setPassword("12345678");
        usuario.setNombre("Usuario Prueba");
        return usuarioService.registrar(usuario).getId();
    }

    @Test
    public void iniciarVerificacionGeneraCodigoDeSeisDigitosQueCaducaEn15Minutos() {
        // GIVEN un usuario recién registrado
        Long id = registrarUsuario("nuevo@ua.es");

        // WHEN iniciamos su verificación a las 12:00
        verificacionService.iniciarVerificacion(id, AHORA);

        // THEN queda sin verificar, con un código de 6 dígitos
        // que caduca a las 12:15
        Usuario usuario = usuarioRepository.findById(id).orElseThrow(IllegalStateException::new);
        assertThat(usuario.isVerificado()).isFalse();
        assertThat(usuario.getCodigoVerificacion()).matches("\\d{6}");
        assertThat(usuario.getCodigoVerificacionExpira()).isEqualTo(AHORA.plusMinutes(15));
    }

    @Test
    public void iniciarVerificacionEnviaElCodigoAlCorreoDelUsuario() {
        // GIVEN un usuario recién registrado
        Long id = registrarUsuario("nuevo@ua.es");

        // WHEN iniciamos su verificación
        verificacionService.iniciarVerificacion(id, AHORA);

        // THEN se envía a su correo exactamente el código guardado
        String codigo = usuarioRepository.findById(id)
                .orElseThrow(IllegalStateException::new)
                .getCodigoVerificacion();
        verify(envioCorreo).enviarCodigoVerificacion("nuevo@ua.es", codigo);
    }

    @Test
    public void iniciarVerificacionDeUsuarioInexistenteLanzaExcepcionYNoEnviaNada() {
        // WHEN / THEN
        assertThatThrownBy(() -> verificacionService.iniciarVerificacion(999L, AHORA))
                .isInstanceOf(UsuarioServiceException.class);
        verify(envioCorreo, never()).enviarCodigoVerificacion(anyString(), anyString());
    }
}