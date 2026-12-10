package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.EquipoData;
import madstodolist.dto.UsuarioData;
import madstodolist.service.EquipoService;
import madstodolist.service.UsuarioService;
import madstodolist.service.EquipoServiceException;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Arrays;
import java.util.Collections;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.*;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
public class EquipoWebTest {

        @Autowired
        private MockMvc mockMvc;

        @MockBean
        private EquipoService equipoService;

        @MockBean
        private UsuarioService usuarioService;

        @MockBean
        private ManagerUserSession managerUserSession;

        @Test
        public void listadoEquiposMuestraEquiposOrdenados() throws Exception {
                // GIVEN: un usuario autenticado
                UsuarioData usuario = new UsuarioData();
                usuario.setId(7L);
                usuario.setNombre("Ciro");

                when(managerUserSession.usuarioLogeado()).thenReturn(7L);
                when(usuarioService.findById(7L)).thenReturn(usuario);

                EquipoData equipo1 = new EquipoData();
                equipo1.setId(1L);
                equipo1.setNombre("Proyecto AAA");

                EquipoData equipo2 = new EquipoData();
                equipo2.setId(2L);
                equipo2.setNombre("Proyecto BBB");

                when(equipoService.findAllOrdenadoPorNombre())
                                .thenReturn(Arrays.asList(equipo1, equipo2));
                when(equipoService.equiposUsuario(7L))
                                .thenReturn(Collections.emptyList());

                // WHEN / THEN: el HTML muestra ambos equipos
                mockMvc.perform(get("/equipos"))
                                .andExpect(status().isOk())
                                .andExpect(view().name("listaEquipos"))
                                .andExpect(model().attributeExists("equipos"))
                                .andExpect(content().string(
                                                containsString("Proyecto AAA")))
                                .andExpect(content().string(
                                                containsString("Proyecto BBB")));

                verify(equipoService).findAllOrdenadoPorNombre();
        }

        @Test
        public void visitanteNoPuedeConsultarEquipos() throws Exception {
                // GIVEN: no hay usuario autenticado
                when(managerUserSession.usuarioLogeado()).thenReturn(null);

                // WHEN / THEN: se rechaza el acceso
                mockMvc.perform(get("/equipos"))
                                .andExpect(status().isUnauthorized());

                verify(equipoService, never())
                                .findAllOrdenadoPorNombre();
        }

        @Test
        public void mostrarParticipantesDeEquipo() throws Exception {

                UsuarioData usuarioActual = new UsuarioData();
                usuarioActual.setId(7L);
                usuarioActual.setNombre("Ciro");

                when(managerUserSession.usuarioLogeado()).thenReturn(7L);
                when(usuarioService.findById(7L)).thenReturn(usuarioActual);

                EquipoData equipo = new EquipoData();
                equipo.setId(5L);
                equipo.setNombre("Proyecto AAA");

                UsuarioData ana = new UsuarioData();
                ana.setId(11L);
                ana.setNombre("Ana");
                ana.setPassword("clave-privada");

                UsuarioData luis = new UsuarioData();
                luis.setId(12L);
                luis.setNombre("Luis");

                when(equipoService.recuperarEquipo(5L)).thenReturn(equipo);

                when(equipoService.usuariosEquipo(5L))
                                .thenReturn(Arrays.asList(ana, luis));

                mockMvc.perform(get("/equipos/5/usuarios"))
                                .andExpect(status().isOk())
                                .andExpect(view().name("usuariosEquipo"))
                                .andExpect(model().attribute("miembros", hasSize(2)))
                                .andExpect(content().string(containsString("Proyecto AAA")))
                                .andExpect(content().string(containsString("Ana")))
                                .andExpect(content().string(containsString("Luis")))
                                .andExpect(content().string(containsString("Volver")))
                                .andExpect(content().string(
                                                not(containsString("clave-privada"))));
        }

        @Test
        public void equipoSinParticipantes() throws Exception {

                UsuarioData usuarioActual = new UsuarioData();
                usuarioActual.setId(7L);

                when(managerUserSession.usuarioLogeado()).thenReturn(7L);
                when(usuarioService.findById(7L)).thenReturn(usuarioActual);

                EquipoData equipo = new EquipoData();
                equipo.setId(5L);
                equipo.setNombre("Proyecto vacío");

                when(equipoService.recuperarEquipo(5L)).thenReturn(equipo);
                when(equipoService.usuariosEquipo(5L))
                                .thenReturn(Collections.emptyList());

                mockMvc.perform(get("/equipos/5/usuarios"))
                                .andExpect(status().isOk())
                                .andExpect(content().string(
                                                containsString("Todavía no hay integrantes")));
        }

        @Test
        public void visitanteNoPuedeConsultarParticipantes() throws Exception {

                when(managerUserSession.usuarioLogeado()).thenReturn(null);

                mockMvc.perform(get("/equipos/5/usuarios"))
                                .andExpect(status().isUnauthorized());
        }

        @Test
        public void consultarEquipoInexistenteDevuelve404() throws Exception {

                UsuarioData usuarioActual = new UsuarioData();
                usuarioActual.setId(7L);

                when(managerUserSession.usuarioLogeado()).thenReturn(7L);
                when(usuarioService.findById(7L)).thenReturn(usuarioActual);

                when(equipoService.recuperarEquipo(999L))
                                .thenThrow(new EquipoServiceException("El equipo no existe"));

                mockMvc.perform(get("/equipos/999/usuarios"))
                                .andExpect(status().isNotFound());
        }

        @Test
        public void crearEquipoConDescripcionLaGuarda() throws Exception {
                // GIVEN: un usuario logueado y existente
                when(managerUserSession.usuarioLogeado()).thenReturn(1L);
                UsuarioData usuario = new UsuarioData();
                usuario.setId(1L);
                when(usuarioService.findById(1L)).thenReturn(usuario);

                // Simulamos que el servicio devuelve el equipo creado al listar
                EquipoData equipoCreado = new EquipoData();
                equipoCreado.setNombre("Proyecto P1");
                equipoCreado.setDescripcion("Equipo de desarrollo");
                when(equipoService.findAllOrdenadoPorNombre()).thenReturn(Collections.singletonList(equipoCreado));

                // WHEN: enviamos el formulario con nombre y descripción
                mockMvc.perform(post("/equipos/nuevo")
                                .param("nombre", "Proyecto P1")
                                .param("descripcion", "Equipo de desarrollo"))
                                .andExpect(status().is3xxRedirection());

                // THEN: el equipo se guarda con su descripción
                EquipoData equipo = equipoService.findAllOrdenadoPorNombre().get(0);
                assertThat(equipo.getDescripcion()).isEqualTo("Equipo de desarrollo");
        }

        @Test
        public void crearEquipoConDescripcionLargaMuestraErrorYConservaDatos() throws Exception {
                // GIVEN: usuario logueado y existente, y una descripción de 256 caracteres
                when(managerUserSession.usuarioLogeado()).thenReturn(1L);
                UsuarioData usuario = new UsuarioData();
                usuario.setId(1L);
                when(usuarioService.findById(1L)).thenReturn(usuario);

                String larga = new String(new char[256]).replace('\0', 'x');

                // Simulamos que el servicio lanza la excepción al recibir una descripción larga
                doThrow(new EquipoServiceException("Descripción demasiado larga"))
                                .when(equipoService)
                                .crearEquipo(eq("Proyecto P1"), eq(larga), eq(1L), isNull(), eq(false));

                // WHEN / THEN: vuelve al formulario con el error y los datos escritos
                mockMvc.perform(post("/equipos/nuevo")
                                .param("nombre", "Proyecto P1")
                                .param("descripcion", larga))
                                .andExpect(status().isOk())
                                .andExpect(view().name("formNuevoEquipo"))
                                .andExpect(model().attributeExists("error"))
                                .andExpect(model().attribute("descripcion", larga));
        }

        @Test
        public void paginaUsuariosEquipoMuestraDescripcion() throws Exception {
                // GIVEN: un equipo con descripción simulado y un usuario logueado existente
                when(managerUserSession.usuarioLogeado()).thenReturn(1L);
                UsuarioData usuario = new UsuarioData();
                usuario.setId(1L);
                when(usuarioService.findById(1L)).thenReturn(usuario);

                EquipoData equipo = new EquipoData();
                equipo.setId(5L);
                equipo.setNombre("Proyecto P1");
                equipo.setDescripcion("Equipo de desarrollo");

                when(equipoService.recuperarEquipo(5L)).thenReturn(equipo);
                when(equipoService.usuariosEquipo(5L)).thenReturn(Collections.emptyList());

                // WHEN / THEN: la página lista la descripción
                mockMvc.perform(get("/equipos/5/usuarios"))
                                .andExpect(status().isOk())
                                .andExpect(content().string(containsString("Equipo de desarrollo")));
        }

        @Test
        public void crearEquipoConCapacidadMaximaLaGuarda() throws Exception {
                // GIVEN: un usuario logueado
                when(managerUserSession.usuarioLogeado()).thenReturn(1L);
                UsuarioData usuario = new UsuarioData();
                usuario.setId(1L);
                when(usuarioService.findById(1L)).thenReturn(usuario);

                EquipoData equipoCreado = new EquipoData();
                equipoCreado.setId(10L);
                equipoCreado.setNombre("Equipo Limitado");
                equipoCreado.setDescripcion("Con límite");
                equipoCreado.setPropietarioId(1L);
                equipoCreado.setCapacidadMaxima(4);
                equipoCreado.setNumeroMiembros(0);

                when(equipoService.crearEquipo("Equipo Limitado", "Con límite", 1L, 4))
                                .thenReturn(equipoCreado);
                when(equipoService.findAllOrdenadoPorNombre())
                                .thenReturn(Collections.singletonList(equipoCreado));
                when(equipoService.equiposUsuario(1L))
                                .thenReturn(Collections.emptyList());

                // WHEN: enviamos el formulario con capacidad máxima 4
                mockMvc.perform(post("/equipos/nuevo")
                                .param("nombre", "Equipo Limitado")
                                .param("descripcion", "Con límite")
                                .param("capacidadMaxima", "4"))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/equipos"))
                                .andExpect(flash().attribute("mensaje", "Equipo creado correctamente"));

                // THEN: al consultar el listado se muestra el equipo con su capacidad 0 / 4
                String htmlListado = mockMvc.perform(get("/equipos"))
                                .andExpect(status().isOk())
                                .andReturn()
                                .getResponse()
                                .getContentAsString();

                assertThat(htmlListado).contains("Equipo Limitado");
                assertThat(htmlListado).contains(">0</span>");
                assertThat(htmlListado).contains(">4</span>");
        }

        @Test
        public void crearEquipoConCapacidadInvalidaMuestraErrorYConservaDatos() throws Exception {
                // GIVEN: un usuario logueado
                when(managerUserSession.usuarioLogeado()).thenReturn(1L);
                UsuarioData usuario = new UsuarioData();
                usuario.setId(1L);
                when(usuarioService.findById(1L)).thenReturn(usuario);

                doThrow(new EquipoServiceException("La capacidad máxima debe ser mayor o igual que 2"))
                                .when(equipoService)
                                .crearEquipo(eq("Equipo Inválido"), eq("Desc"), eq(1L), eq(1), eq(false));

                // WHEN: enviamos una capacidad máxima inválida (1)
                String htmlFormulario = mockMvc.perform(post("/equipos/nuevo")
                                .param("nombre", "Equipo Inválido")
                                .param("descripcion", "Desc")
                                .param("capacidadMaxima", "1"))
                                .andExpect(status().isOk())
                                .andExpect(view().name("formNuevoEquipo"))
                                .andExpect(model().attributeExists("error"))
                                .andExpect(model().attribute("capacidadMaxima", 1))
                                .andReturn()
                                .getResponse()
                                .getContentAsString();

                // THEN: el formulario muestra el mensaje de error y conserva los valores
                // introducidos
                assertThat(htmlFormulario).contains("La capacidad máxima debe ser mayor o igual que 2");
                assertThat(htmlFormulario).contains("Equipo Inválido");
                assertThat(htmlFormulario).contains("value=\"1\"");
        }

        @Test
        public void listadoEquiposMuestraOcupacionYDeshabilitaUnirseCuandoEstaLleno() throws Exception {
                // GIVEN: un usuario autenticado y un equipo lleno (2/2)
                UsuarioData usuario = new UsuarioData();
                usuario.setId(7L);
                usuario.setNombre("Usuario");

                when(managerUserSession.usuarioLogeado()).thenReturn(7L);
                when(usuarioService.findById(7L)).thenReturn(usuario);

                EquipoData equipoLleno = new EquipoData();
                equipoLleno.setId(1L);
                equipoLleno.setNombre("Equipo Completo");
                equipoLleno.setCapacidadMaxima(2);
                equipoLleno.setNumeroMiembros(2);

                when(equipoService.findAllOrdenadoPorNombre())
                                .thenReturn(Collections.singletonList(equipoLleno));
                when(equipoService.equiposUsuario(7L))
                                .thenReturn(Collections.emptyList());

                // WHEN: consultamos el listado de equipos
                String htmlListado = mockMvc.perform(get("/equipos"))
                                .andExpect(status().isOk())
                                .andExpect(view().name("listaEquipos"))
                                .andReturn()
                                .getResponse()
                                .getContentAsString();

                // THEN: muestra la ocupación 2/2, el distintivo Completo y el botón Unirse
                // deshabilitado
                assertThat(htmlListado).contains("Equipo Completo");
                assertThat(htmlListado).contains(">2</span>");
                assertThat(htmlListado).contains("Completo");
                assertThat(htmlListado).contains("disabled=\"disabled\"");
        }

        @Test
        public void propietarioPuedeEditarCapacidadMaximaDeSuEquipo() throws Exception {
                // GIVEN: el propietario del equipo logueado
                UsuarioData propietario = new UsuarioData();
                propietario.setId(7L);
                propietario.setAdministrador(false);

                when(managerUserSession.usuarioLogeado()).thenReturn(7L);
                when(usuarioService.findById(7L)).thenReturn(propietario);

                EquipoData equipo = new EquipoData();
                equipo.setId(10L);
                equipo.setNombre("Mi Equipo");
                equipo.setPropietarioId(7L);
                equipo.setCapacidadMaxima(4);
                equipo.setNumeroMiembros(2);

                EquipoData equipoActualizado = new EquipoData();
                equipoActualizado.setId(10L);
                equipoActualizado.setNombre("Mi Equipo");
                equipoActualizado.setPropietarioId(7L);
                equipoActualizado.setCapacidadMaxima(6);
                equipoActualizado.setNumeroMiembros(2);

                when(equipoService.recuperarEquipo(10L)).thenReturn(equipo);
                when(equipoService.actualizarCapacidadMaxima(10L, 7L, 6))
                                .thenReturn(equipoActualizado);
                when(equipoService.findAllOrdenadoPorNombre())
                                .thenReturn(Collections.singletonList(equipoActualizado));
                when(equipoService.equiposUsuario(7L))
                                .thenReturn(Collections.emptyList());

                // WHEN / THEN: el GET muestra el formulario con la capacidad actual (4)
                String htmlForm = mockMvc.perform(get("/equipos/10/capacidad"))
                                .andExpect(status().isOk())
                                .andExpect(view().name("formCapacidadEquipo"))
                                .andReturn()
                                .getResponse()
                                .getContentAsString();

                assertThat(htmlForm).contains("Mi Equipo");
                assertThat(htmlForm).contains("value=\"4\"");

                // WHEN / THEN: el POST actualiza la capacidad y redirige con mensaje flash
                mockMvc.perform(post("/equipos/10/capacidad")
                                .param("capacidadMaxima", "6"))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/equipos"))
                                .andExpect(flash().attribute("mensaje", "Capacidad máxima actualizada correctamente"));

                // THEN: el listado refleja la nueva ocupación 2 / 6
                String htmlListado = mockMvc.perform(get("/equipos"))
                                .andExpect(status().isOk())
                                .andReturn()
                                .getResponse()
                                .getContentAsString();

                assertThat(htmlListado).contains(">2</span>");
                assertThat(htmlListado).contains(">6</span>");
        }

        @Test
        public void usuarioNoPropietarioNiAdminNoPuedeAbrirFormularioCapacidad() throws Exception {
                // GIVEN: un usuario que no es ni propietario ni administrador
                UsuarioData otroUsuario = new UsuarioData();
                otroUsuario.setId(99L);
                otroUsuario.setAdministrador(false);

                when(managerUserSession.usuarioLogeado()).thenReturn(99L);
                when(usuarioService.findById(99L)).thenReturn(otroUsuario);

                EquipoData equipo = new EquipoData();
                equipo.setId(10L);
                equipo.setNombre("Equipo Ajeno");
                equipo.setPropietarioId(7L);

                when(equipoService.recuperarEquipo(10L)).thenReturn(equipo);

                // WHEN: intenta acceder al formulario de edición de capacidad
                int status = mockMvc.perform(get("/equipos/10/capacidad"))
                                .andReturn()
                                .getResponse()
                                .getStatus();

                // THEN: se rechaza con HTTP 401 Unauthorized
                assertThat(status).isEqualTo(401);
        }

        @Test
        public void crearEquipoPrivadoDesdeFormulario() throws Exception {
                // GIVEN: un usuario logueado
                when(managerUserSession.usuarioLogeado()).thenReturn(1L);
                UsuarioData usuario = new UsuarioData();
                usuario.setId(1L);
                when(usuarioService.findById(1L)).thenReturn(usuario);

                EquipoData equipoPrivado = new EquipoData();
                equipoPrivado.setId(20L);
                equipoPrivado.setNombre("Club Privado");
                equipoPrivado.setPropietarioId(1L);
                equipoPrivado.setPrivado(true);
                equipoPrivado.setCodigoInvitacion("K7M2P");

                when(equipoService.crearEquipo("Club Privado", "Solo invitados", 1L, null, true))
                                .thenReturn(equipoPrivado);
                when(equipoService.findAllOrdenadoPorNombre())
                                .thenReturn(Collections.singletonList(equipoPrivado));
                when(equipoService.equiposUsuario(1L))
                                .thenReturn(Collections.emptyList());

                // WHEN: enviamos el formulario marcando privado=true
                mockMvc.perform(post("/equipos/nuevo")
                                .param("nombre", "Club Privado")
                                .param("descripcion", "Solo invitados")
                                .param("privado", "true"))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/equipos"))
                                .andExpect(flash().attribute("mensaje", "Equipo creado correctamente"));

                // THEN: en el listado aparece con candado, sin botón Unirse y con el modal para
                // el código
                String htmlListado = mockMvc.perform(get("/equipos"))
                                .andExpect(status().isOk())
                                .andReturn()
                                .getResponse()
                                .getContentAsString();

                assertThat(htmlListado).contains("Club Privado");
                assertThat(htmlListado).contains("🔒");
                assertThat(htmlListado).contains("data-target=\"#modalCodigoEquipo\"");
                assertThat(htmlListado).doesNotContain("action=\"/equipos/20/unirse\"");
        }

        @Test
        public void unirseAEquipoPrivadoConCodigoYBloqueoPorUrlDirecta() throws Exception {
                // GIVEN: un usuario logueado y un equipo privado
                when(managerUserSession.usuarioLogeado()).thenReturn(5L);
                UsuarioData usuario = new UsuarioData();
                usuario.setId(5L);
                when(usuarioService.findById(5L)).thenReturn(usuario);

                EquipoData equipoPrivado = new EquipoData();
                equipoPrivado.setId(30L);
                equipoPrivado.setNombre("Equipo Secreto");
                equipoPrivado.setPrivado(true);
                equipoPrivado.setCodigoInvitacion("Z9A1B");

                when(equipoService.recuperarEquipo(30L)).thenReturn(equipoPrivado);
                doThrow(new EquipoServiceException(
                                "No puedes unirte directamente a un equipo privado sin invitación o código"))
                                .when(equipoService).añadirUsuarioAEquipo(30L, 5L);

                // WHEN / THEN: si llama directamente a /unirse recibe flash de error
                mockMvc.perform(post("/equipos/30/unirse"))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/equipos"))
                                .andExpect(flash().attribute("error",
                                                "No puedes unirte directamente a un equipo privado sin invitación o código"));

                // WHEN / THEN: si envía el código correcto a /unirse-codigo se une con éxito
                mockMvc.perform(post("/equipos/30/unirse-codigo")
                                .param("codigo", "Z9A1B"))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/equipos"))
                                .andExpect(flash().attribute("mensaje", "Te has unido al equipo correctamente"));
        }

        @Test
        public void miembroVeCodigoYPropietarioOAdminPuedenRefrescarYCambiarPrivacidad() throws Exception {
                // GIVEN: propietario miembro del equipo y otro miembro normal
                UsuarioData propietario = new UsuarioData();
                propietario.setId(7L);
                propietario.setAdministrador(false);

                UsuarioData miembroNormal = new UsuarioData();
                miembroNormal.setId(8L);
                miembroNormal.setAdministrador(false);

                EquipoData equipoPrivado = new EquipoData();
                equipoPrivado.setId(40L);
                equipoPrivado.setNombre("Equipo VIP");
                equipoPrivado.setPropietarioId(7L);
                equipoPrivado.setPrivado(true);
                equipoPrivado.setCodigoInvitacion("Q1W2E");

                when(equipoService.recuperarEquipo(40L)).thenReturn(equipoPrivado);
                when(equipoService.findAllOrdenadoPorNombre())
                                .thenReturn(Collections.singletonList(equipoPrivado));
                when(equipoService.equiposUsuario(7L))
                                .thenReturn(Collections.singletonList(equipoPrivado));
                when(equipoService.equiposUsuario(8L))
                                .thenReturn(Collections.singletonList(equipoPrivado));

                // 1) Miembro normal ve el código pero NO ve botón de refrescar ni puede llamar
                // a las URLs protegidas
                when(managerUserSession.usuarioLogeado()).thenReturn(8L);
                when(usuarioService.findById(8L)).thenReturn(miembroNormal);

                String htmlMiembro = mockMvc.perform(get("/equipos"))
                                .andExpect(status().isOk())
                                .andReturn()
                                .getResponse()
                                .getContentAsString();

                assertThat(htmlMiembro).contains("Q1W2E");
                assertThat(htmlMiembro).doesNotContain("/equipos/40/regenerar-codigo");
                assertThat(htmlMiembro).doesNotContain("/equipos/40/privacidad");

                int statusRegenerarNoPermiso = mockMvc.perform(post("/equipos/40/regenerar-codigo"))
                                .andReturn().getResponse().getStatus();
                int statusPrivacidadNoPermiso = mockMvc
                                .perform(post("/equipos/40/privacidad").param("privado", "false"))
                                .andReturn().getResponse().getStatus();
                assertThat(statusRegenerarNoPermiso).isEqualTo(401);
                assertThat(statusPrivacidadNoPermiso).isEqualTo(401);

                // 2) Propietario SÍ ve botón de refrescar y puede regenerar código y cambiar
                // privacidad
                when(managerUserSession.usuarioLogeado()).thenReturn(7L);
                when(usuarioService.findById(7L)).thenReturn(propietario);

                String htmlPropietario = mockMvc.perform(get("/equipos"))
                                .andExpect(status().isOk())
                                .andReturn()
                                .getResponse()
                                .getContentAsString();

                assertThat(htmlPropietario).contains("Q1W2E");
                assertThat(htmlPropietario).contains("/equipos/40/regenerar-codigo");
                assertThat(htmlPropietario).contains("/equipos/40/privacidad");

                mockMvc.perform(post("/equipos/40/regenerar-codigo"))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/equipos"))
                                .andExpect(flash().attribute("mensaje",
                                                "Código de invitación regenerado correctamente"));

                mockMvc.perform(post("/equipos/40/privacidad")
                                .param("privado", "false"))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/equipos"))
                                .andExpect(flash().attribute("mensaje",
                                                "Privacidad del equipo actualizada correctamente"));
        }
}