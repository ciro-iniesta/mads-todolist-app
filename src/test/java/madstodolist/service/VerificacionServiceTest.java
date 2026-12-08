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

    //
    // verificar(): COS 2, 3 y 4
    //

    private String codigoActual(Long id) {
        return usuarioRepository.findById(id)
                .orElseThrow(IllegalStateException::new)
                .getCodigoVerificacion();
    }

    // Un código distinto del real (si por casualidad el real es 000000, usamos 111111).
    private String codigoDistintoDe(String codigo) {
        return codigo.equals("000000") ? "111111" : "000000";
    }

    @Test
    public void verificarConCodigoCorrectoMarcaLaCuentaComoVerificada() {
        // GIVEN un usuario con verificación iniciada a las 12:00
        Long id = registrarUsuario("nuevo@ua.es");
        verificacionService.iniciarVerificacion(id, AHORA);
        String codigo = codigoActual(id);

        // WHEN introduce el código correcto a las 12:10
        VerificacionService.ResultadoVerificacion resultado =
                verificacionService.verificar(id, codigo, AHORA.plusMinutes(10));

        // THEN la cuenta queda verificada y el código ya no se guarda
        assertThat(resultado).isEqualTo(VerificacionService.ResultadoVerificacion.OK);
        Usuario usuario = usuarioRepository.findById(id).orElseThrow(IllegalStateException::new);
        assertThat(usuario.isVerificado()).isTrue();
        assertThat(usuario.getCodigoVerificacion()).isNull();
        assertThat(usuario.getCodigoVerificacionExpira()).isNull();
    }

    @Test
    public void verificarConCodigoIncorrectoNoVerificaLaCuenta() {
        // GIVEN un usuario con verificación iniciada
        Long id = registrarUsuario("nuevo@ua.es");
        verificacionService.iniciarVerificacion(id, AHORA);
        String codigo = codigoActual(id);

        // WHEN introduce un código que no es el suyo
        VerificacionService.ResultadoVerificacion resultado =
                verificacionService.verificar(id, codigoDistintoDe(codigo), AHORA.plusMinutes(1));

        // THEN se rechaza, sigue sin verificar y conserva su código
        assertThat(resultado).isEqualTo(VerificacionService.ResultadoVerificacion.INCORRECTO);
        Usuario usuario = usuarioRepository.findById(id).orElseThrow(IllegalStateException::new);
        assertThat(usuario.isVerificado()).isFalse();
        assertThat(usuario.getCodigoVerificacion()).isEqualTo(codigo);
    }

    @Test
    public void verificarConCodigoDeHaceMasDe15MinutosDevuelveCaducado() {
        // GIVEN un código generado a las 12:00
        Long id = registrarUsuario("nuevo@ua.es");
        verificacionService.iniciarVerificacion(id, AHORA);
        String codigo = codigoActual(id);

        // WHEN se introduce bien, pero a las 12:16
        VerificacionService.ResultadoVerificacion resultado =
                verificacionService.verificar(id, codigo, AHORA.plusMinutes(16));

        // THEN está caducado y la cuenta sigue sin verificar
        assertThat(resultado).isEqualTo(VerificacionService.ResultadoVerificacion.CADUCADO);
        assertThat(usuarioRepository.findById(id).orElseThrow(IllegalStateException::new)
                .isVerificado()).isFalse();
    }

    @Test
    public void elCodigoSigueSiendoValidoJustoALos15Minutos() {
        // GIVEN un código generado a las 12:00
        Long id = registrarUsuario("nuevo@ua.es");
        verificacionService.iniciarVerificacion(id, AHORA);

        // WHEN se introduce a las 12:15 en punto (caso límite)
        VerificacionService.ResultadoVerificacion resultado =
                verificacionService.verificar(id, codigoActual(id), AHORA.plusMinutes(15));

        // THEN todavía es válido: solo caduca "pasados" 15 minutos
        assertThat(resultado).isEqualTo(VerificacionService.ResultadoVerificacion.OK);
    }

    @Test
    public void verificarUsuarioInexistenteLanzaExcepcion() {
        assertThatThrownBy(() -> verificacionService.verificar(999L, "123456", AHORA))
                .isInstanceOf(UsuarioServiceException.class);
    }
}