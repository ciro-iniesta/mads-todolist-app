package madstodolist.controller;

import madstodolist.correo.EnvioCorreo;
import madstodolist.dto.UsuarioData;
import madstodolist.model.Usuario;
import madstodolist.repository.UsuarioRepository;
import madstodolist.service.UsuarioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// 029 · Verificación de cuenta con código por correo (capa web).
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class VerificacionWebTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private UsuarioService usuarioService;

    @MockBean
    private EnvioCorreo envioCorreo;

    // Se registra por la web y devuelve la sesión del usuario pendiente de verificar.
    private MockHttpSession registrar(String email) throws Exception {
        MvcResult resultado = mockMvc.perform(post("/registro")
                        .param("email", email)
                        .param("password", "12345678")
                        .param("nombre", "Usuario Nuevo"))
                .andReturn();
        return (MockHttpSession) resultado.getRequest().getSession(false);
    }

    private Usuario usuario(String email) {
        return usuarioRepository.findByEmail(email).orElseThrow(IllegalStateException::new);
    }

    // COS 1
    @Test
    public void registrarseLlevaALaVerificacionSinIniciarSesionYEnviaElCodigo() throws Exception {
        mockMvc.perform(post("/registro")
                        .param("email", "nuevo@ua.es")
                        .param("password", "12345678")
                        .param("nombre", "Usuario Nuevo"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/verificacion"))
                .andExpect(request().sessionAttribute("idUsuarioLogeado", nullValue()))
                .andExpect(request().sessionAttribute("idUsuarioPendienteVerificacion", notNullValue()));

        Usuario guardado = usuario("nuevo@ua.es");
        assertThat(guardado.isVerificado()).isFalse();
        verify(envioCorreo).enviarCodigoVerificacion("nuevo@ua.es", guardado.getCodigoVerificacion());
    }

    @Test
    public void laPantallaDeVerificacionMuestraAQueCorreoSeHaEnviado() throws Exception {
        MockHttpSession sesion = registrar("nuevo@ua.es");

        mockMvc.perform(get("/verificacion").session(sesion))
                .andExpect(status().isOk())
                .andExpect(view().name("formVerificacion"))
                .andExpect(content().string(containsString("Verifica tu correo")))
                .andExpect(content().string(containsString("nuevo@ua.es")));
    }

    @Test
    public void sinUsuarioPendienteLaVerificacionRedirigeAlLogin() throws Exception {
        mockMvc.perform(get("/verificacion"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    // COS 2
    @Test
    public void codigoCorrectoVerificaLaCuentaYEntraEnSusTareas() throws Exception {
        MockHttpSession sesion = registrar("nuevo@ua.es");
        Usuario guardado = usuario("nuevo@ua.es");

        mockMvc.perform(post("/verificacion")
                        .param("codigo", guardado.getCodigoVerificacion())
                        .session(sesion))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/usuarios/" + guardado.getId() + "/tareas"))
                .andExpect(request().sessionAttribute("idUsuarioLogeado", guardado.getId()));

        assertThat(usuario("nuevo@ua.es").isVerificado()).isTrue();
        mockMvc.perform(get("/usuarios/" + guardado.getId() + "/tareas").session(sesion))
                .andExpect(status().isOk());
    }

    // COS 3
    @Test
    public void codigoIncorrectoMuestraErrorYNoVerificaLaCuenta() throws Exception {
        MockHttpSession sesion = registrar("nuevo@ua.es");
        String codigo = usuario("nuevo@ua.es").getCodigoVerificacion();
        String incorrecto = codigo.equals("000000") ? "111111" : "000000";

        mockMvc.perform(post("/verificacion").param("codigo", incorrecto).session(sesion))
                .andExpect(status().isOk())
                .andExpect(view().name("formVerificacion"))
                .andExpect(content().string(containsString("no es correcto")))
                .andExpect(request().sessionAttribute("idUsuarioLogeado", nullValue()));

        assertThat(usuario("nuevo@ua.es").isVerificado()).isFalse();
    }

    // COS 4
    @Test
    public void codigoCaducadoPideQueSeSoliciteOtro() throws Exception {
        MockHttpSession sesion = registrar("nuevo@ua.es");
        // Simulamos que el código se generó hace más de 15 minutos.
        Usuario guardado = usuario("nuevo@ua.es");
        guardado.setCodigoVerificacionExpira(LocalDateTime.now().minusMinutes(1));
        usuarioRepository.save(guardado);

        mockMvc.perform(post("/verificacion")
                        .param("codigo", guardado.getCodigoVerificacion())
                        .session(sesion))
                .andExpect(status().isOk())
                .andExpect(view().name("formVerificacion"))
                .andExpect(content().string(containsString("ha caducado")));

        assertThat(usuario("nuevo@ua.es").isVerificado()).isFalse();
    }

    // COS 5
    @Test
    public void reenviarCodigoEnviaUnoNuevoYAvisaAlUsuario() throws Exception {
        MockHttpSession sesion = registrar("nuevo@ua.es");
        String anterior = usuario("nuevo@ua.es").getCodigoVerificacion();

        mockMvc.perform(post("/verificacion/reenviar").session(sesion))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/verificacion"))
                .andExpect(flash().attributeExists("mensaje"));

        String nuevo = usuario("nuevo@ua.es").getCodigoVerificacion();
        assertThat(nuevo).isNotEqualTo(anterior);
        verify(envioCorreo).enviarCodigoVerificacion("nuevo@ua.es", nuevo);
    }

    // COS 6
    @Test
    public void loginDeUsuarioNoVerificadoLlevaALaVerificacionYNoPuedeVerSusTareas() throws Exception {
        registrar("nuevo@ua.es");
        Long id = usuario("nuevo@ua.es").getId();

        MvcResult resultado = mockMvc.perform(post("/login")
                        .param("eMail", "nuevo@ua.es")
                        .param("password", "12345678"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/verificacion"))
                .andExpect(request().sessionAttribute("idUsuarioLogeado", nullValue()))
                .andReturn();
        MockHttpSession sesion = (MockHttpSession) resultado.getRequest().getSession(false);

        mockMvc.perform(get("/usuarios/" + id + "/tareas").session(sesion))
                .andExpect(status().isUnauthorized());
    }

    // COS 7
    @Test
    public void usuarioAnteriorALaVersionEntraSinVerificar() throws Exception {
        // Registrado sin pasar por la verificación: como los usuarios
        // que ya existían antes de la migración (verificado = true).
        UsuarioData antiguo = new UsuarioData();
        antiguo.setEmail("antiguo@ua.es");
        antiguo.setPassword("12345678");
        Long id = usuarioService.registrar(antiguo).getId();

        mockMvc.perform(post("/login")
                        .param("eMail", "antiguo@ua.es")
                        .param("password", "12345678"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/usuarios/" + id + "/tareas"));
    }
    //
    // 6b · Vista: cuenta atrás y aviso de código caducado
    //

    @Test
    public void laPantallaMuestraLaCuentaAtrasDelCodigo() throws Exception {
        MockHttpSession sesion = registrar("nuevo@ua.es");

        mockMvc.perform(get("/verificacion").session(sesion))
                .andExpect(content().string(containsString("El código caduca en")))
                .andExpect(content().string(containsString("data-segundos=")))
                .andExpect(content().string(containsString("/js/verificacion.js")));
    }

    @Test
    public void conElCodigoCaducadoSeDestacaReenviarCodigo() throws Exception {
        MockHttpSession sesion = registrar("nuevo@ua.es");
        Usuario guardado = usuario("nuevo@ua.es");
        guardado.setCodigoVerificacionExpira(LocalDateTime.now().minusMinutes(1));
        usuarioRepository.save(guardado);

        mockMvc.perform(get("/verificacion").session(sesion))
                .andExpect(content().string(containsString("btn-auth-secundario--destacado")));
    }
}