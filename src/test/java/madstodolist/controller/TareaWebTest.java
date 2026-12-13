package madstodolist.controller;

import java.time.LocalDate;
import madstodolist.model.Prioridad;
import madstodolist.model.Tarea;
import madstodolist.repository.TareaRepository;
import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import madstodolist.service.TareaService;
import madstodolist.service.UsuarioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.mock.web.MockHttpSession;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
//import java.util.List;
import java.util.Arrays;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.time.Clock;

import static org.hamcrest.Matchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class TareaWebTest {

        @Autowired
        private MockMvc mockMvc;

        // Declaramos los servicios como Autowired
        @Autowired
        private TareaService tareaService;

        @Autowired
        private UsuarioService usuarioService;

        @Autowired
        private Clock clock;

        @Autowired
        private TareaRepository tareaRepository;

        // Moqueamos el managerUserSession para poder moquear el usuario logeado
        @MockBean
        private ManagerUserSession managerUserSession;

        // Método para inicializar los datos de prueba en la BD
        // Devuelve un mapa con los identificadores del usuario y de la primera tarea
        // añadida

        Map<String, Long> addUsuarioTareasBD() {
                // Añadimos un usuario a la base de datos
                UsuarioData usuario = new UsuarioData();
                usuario.setEmail("user@ua");
                usuario.setPassword("123");
                usuario = usuarioService.registrar(usuario);

                // Y añadimos dos tareas asociadas a ese usuario
                TareaData tarea1 = tareaService.nuevaTareaUsuario(usuario.getId(), "Lavar coche");
                tareaService.nuevaTareaUsuario(usuario.getId(), "Renovar DNI");

                // Devolvemos los ids del usuario y de la primera tarea añadida
                Map<String, Long> ids = new HashMap<>();
                ids.put("usuarioId", usuario.getId());
                ids.put("tareaId", tarea1.getId());
                return ids;

        }

        @Test
        public void listaTareas() throws Exception {
                // GIVEN
                // Un usuario con dos tareas en la BD
                Long usuarioId = addUsuarioTareasBD().get("usuarioId");

                // Moqueamos el método usuarioLogeado para que devuelva el usuario 1L,
                // el mismo que se está usando en la petición. De esta forma evitamos
                // que salte la excepción de que el usuario que está haciendo la
                // petición no está logeado.
                when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

                // WHEN, THEN
                // se realiza la petición GET al listado de tareas del usuario,
                // el HTML devuelto contiene las descripciones de sus tareas.

                String url = "/usuarios/" + usuarioId.toString() + "/tareas";

                this.mockMvc.perform(get(url))
                                .andExpect((content().string(allOf(
                                                containsString("Lavar coche"),
                                                containsString("Renovar DNI")))));
        }

        @Test
        public void getNuevaTareaDevuelveForm() throws Exception {
                // GIVEN
                // Un usuario con dos tareas en la BD
                Long usuarioId = addUsuarioTareasBD().get("usuarioId");

                // Ver el comentario en el primer test
                when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

                // WHEN, THEN
                // si ejecutamos una petición GET para crear una nueva tarea de un usuario,
                // el HTML resultante contiene un formulario y la ruta con
                // la acción para crear la nueva tarea.

                String urlPeticion = "/usuarios/" + usuarioId.toString() + "/tareas/nueva";
                String urlAction = "action=\"/usuarios/" + usuarioId.toString() + "/tareas/nueva\"";

                this.mockMvc.perform(get(urlPeticion))
                                .andExpect((content().string(allOf(
                                                containsString("form method=\"post\""),
                                                containsString(urlAction)))));
        }

        @Test
        public void postNuevaTareaDevuelveRedirectYAñadeTarea() throws Exception {
                // GIVEN
                // Un usuario con dos tareas en la BD
                Long usuarioId = addUsuarioTareasBD().get("usuarioId");

                // Ver el comentario en el primer test
                when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

                // WHEN, THEN
                // realizamos la petición POST para añadir una nueva tarea,
                // el estado HTTP que se devuelve es un REDIRECT al listado
                // de tareas.

                String urlPost = "/usuarios/" + usuarioId.toString() + "/tareas/nueva";
                String urlRedirect = "/usuarios/" + usuarioId.toString() + "/tareas";

                this.mockMvc.perform(post(urlPost)
                                .param("titulo", "Estudiar examen MADS"))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl(urlRedirect));

                // y si después consultamos el listado de tareas con una petición
                // GET el HTML contiene la tarea añadida.

                this.mockMvc.perform(get(urlRedirect))
                                .andExpect((content().string(containsString("Estudiar examen MADS"))));
        }

        @Test
        public void deleteTareaDevuelveOKyBorraTarea() throws Exception {
                // GIVEN
                // Un usuario con dos tareas en la BD
                Map<String, Long> ids = addUsuarioTareasBD();
                Long usuarioId = ids.get("usuarioId");
                Long tareaLavarCocheId = ids.get("tareaId");

                // Ver el comentario en el primer test
                when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

                // WHEN, THEN
                // realizamos la petición DELETE para borrar una tarea,
                // se devuelve el estado HTTP que se devuelve es OK,

                String urlDelete = "/tareas/" + tareaLavarCocheId.toString();

                this.mockMvc.perform(delete(urlDelete))
                                .andExpect(status().isOk());

                // y cuando se pide un listado de tareas del usuario, la tarea borrada ya no
                // aparece.

                String urlListado = "/usuarios/" + usuarioId + "/tareas";

                this.mockMvc.perform(get(urlListado))
                                .andExpect(content().string(
                                                allOf(not(containsString("Lavar coche")),
                                                                containsString("Renovar DNI"))));
        }

        @Test
        public void editarTareaActualizaLaTarea() throws Exception {
                // GIVEN
                // Un usuario con dos tareas en la BD
                Map<String, Long> ids = addUsuarioTareasBD();
                Long usuarioId = ids.get("usuarioId");
                Long tareaLavarCocheId = ids.get("tareaId");

                // Ver el comentario en el primer test
                when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

                // WHEN, THEN
                // realizamos una petición POST al endpoint para editar una tarea

                String urlEditar = "/tareas/" + tareaLavarCocheId + "/editar";
                String urlRedirect = "/usuarios/" + usuarioId + "/tareas";

                this.mockMvc.perform(post(urlEditar)
                                .param("titulo", "Limpiar cristales coche"))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl(urlRedirect));

                // Y si realizamos un listado de las tareas del usuario
                // ha cambiado el título de la tarea modificada

                String urlListado = "/usuarios/" + usuarioId + "/tareas";

                this.mockMvc.perform(get(urlListado))
                                .andExpect(content().string(containsString("Limpiar cristales coche")));
        }

        @Test
        public void completarTareaActualizaLaTarea() throws Exception {
                // GIVEN
                // Un usuario con dos tareas en la BD
                Map<String, Long> ids = addUsuarioTareasBD();
                Long usuarioId = ids.get("usuarioId");
                Long tareaLavarCocheId = ids.get("tareaId");

                // Ver el comentario en el primer test
                when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

                // WHEN, THEN
                // realizamos una petición POST al endpoint para completar una tarea

                String urlCompletar = "/tareas/" + tareaLavarCocheId + "/completar";
                String urlRedirect = "/usuarios/" + usuarioId + "/tareas";

                this.mockMvc.perform(post(urlCompletar))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl(urlRedirect));

                // Y si realizamos un listado de las tareas del usuario
                // la tarea modificada aparece como completada

                TareaData tareaBD = tareaService.findById(tareaLavarCocheId);
                assertThat(tareaBD.isCompletada()).isTrue();
        }

        @Test
        public void completarTareaDeOtroUsuarioDevuelveUnauthorized() throws Exception {
                // GIVEN
                // Una tarea pendiente y una sesión de otro usuario
                Map<String, Long> ids = addUsuarioTareasBD();
                Long tareaId = ids.get("tareaId");

                UsuarioData otroUsuario = new UsuarioData();
                otroUsuario.setEmail("otro@ua");
                otroUsuario.setPassword("123");
                otroUsuario = usuarioService.registrar(otroUsuario);

                when(managerUserSession.usuarioLogeado()).thenReturn(otroUsuario.getId());

                // WHEN, THEN
                // El POST para completar una tarea ajena devuelve acceso no autorizado
                this.mockMvc.perform(post("/tareas/" + tareaId + "/completar"))
                                .andExpect(status().isUnauthorized());

                // La tarea continúa pendiente en la base de datos
                TareaData tareaBD = tareaService.findById(tareaId);
                assertThat(tareaBD.isCompletada()).isFalse();
        }

        @Test
        public void reabrirTareaActualizaLaTarea() throws Exception {
                // GIVEN
                // Una tarea completada y una sesión de su propietario
                Map<String, Long> ids = addUsuarioTareasBD();
                Long usuarioId = ids.get("usuarioId");
                Long tareaId = ids.get("tareaId");
                tareaService.completaTarea(usuarioId, tareaId);
                assertThat(tareaService.findById(tareaId).isCompletada()).isTrue();

                when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

                // WHEN, THEN
                // El POST para reabrir la tarea redirige al listado del propietario
                String urlReabrir = "/tareas/" + tareaId + "/reabrir";
                String urlRedirect = "/usuarios/" + usuarioId + "/tareas";

                this.mockMvc.perform(post(urlReabrir))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl(urlRedirect));

                // Al consultar de nuevo la tarea en la BD, está pendiente
                TareaData tareaBD = tareaService.findById(tareaId);
                assertThat(tareaBD.isCompletada()).isFalse();
        }

        @Test
        public void reabrirTareaDeOtroUsuarioDevuelveUnauthorized() throws Exception {
                // GIVEN
                // Una tarea completada y una sesión de otro usuario
                Map<String, Long> ids = addUsuarioTareasBD();
                Long usuarioId = ids.get("usuarioId");
                Long tareaId = ids.get("tareaId");
                tareaService.completaTarea(usuarioId, tareaId);
                assertThat(tareaService.findById(tareaId).isCompletada()).isTrue();

                UsuarioData otroUsuario = new UsuarioData();
                otroUsuario.setEmail("otro@ua");
                otroUsuario.setPassword("123");
                otroUsuario = usuarioService.registrar(otroUsuario);

                when(managerUserSession.usuarioLogeado()).thenReturn(otroUsuario.getId());

                // WHEN, THEN
                // El POST para reabrir una tarea ajena devuelve acceso no autorizado
                this.mockMvc.perform(post("/tareas/" + tareaId + "/reabrir"))
                                .andExpect(status().isUnauthorized());

                // La tarea continúa completada en la base de datos
                TareaData tareaBD = tareaService.findById(tareaId);
                assertThat(tareaBD.isCompletada()).isTrue();
        }

        @Test
        public void listaTareasMuestraFormularioCompletar() throws Exception {
                // GIVEN
                // Una tarea pendiente y una sesión de su propietario
                Map<String, Long> ids = addUsuarioTareasBD();
                Long usuarioId = ids.get("usuarioId");
                Long tareaId = ids.get("tareaId");

                when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

                // WHEN, THEN
                // El listado contiene un formulario POST para completar la tarea
                String urlListado = "/usuarios/" + usuarioId + "/tareas";
                String urlAction = "action=\"/tareas/" + tareaId + "/completar\"";

                this.mockMvc.perform(get(urlListado))
                                .andExpect(status().isOk())
                                .andExpect(content().string(allOf(
                                                containsString("form method=\"post\""),
                                                containsString(urlAction))));
        }

        @Test
        public void listaTareasSeparaPendientesYCompletadas() throws Exception {
                // GIVEN
                // Un usuario con una tarea completada y otra pendiente
                Map<String, Long> ids = addUsuarioTareasBD();
                Long usuarioId = ids.get("usuarioId");
                Long tareaId = ids.get("tareaId");
                tareaService.completaTarea(usuarioId, tareaId);

                when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

                // WHEN, THEN
                // El listado incluye cada tarea únicamente en la lista de su estado
                String urlListado = "/usuarios/" + usuarioId + "/tareas";

                String html = this.mockMvc.perform(get(urlListado))
                                .andExpect(status().isOk())
                                .andExpect(view().name("listaTareas"))
                                .andExpect(model().attribute("pendientes",
                                                contains(hasProperty("titulo", is("Renovar DNI")))))
                                .andExpect(model().attribute("completadas",
                                                contains(hasProperty("titulo", is("Lavar coche")))))
                                .andReturn().getResponse().getContentAsString();

                // Cada apartado del HTML muestra únicamente las tareas de su estado
                Matcher pendientes = Pattern.compile(
                                "<section id=\"pendientes\">(.*?)</section>", Pattern.DOTALL).matcher(html);
                assertThat(pendientes.find()).isTrue();
                assertThat(pendientes.group(1))
                                .contains("Pendientes", "Renovar DNI", "/completar")
                                .doesNotContain("Lavar coche", "/reabrir");

                // Extraemos desde el inicio de la sección completadas hasta el final de la
                // página.
                // Así evitamos el problema de la expresión regular al tener etiquetas <details>
                // anidadas.
                String bloqueCompletadas = html.substring(html.indexOf("<details id=\"completadas\""));

                assertThat(bloqueCompletadas)
                                .containsPattern("<summary\\b[^>]*>Completadas <small>1</small></summary>")
                                .contains("Completadas", "Lavar coche", "form method=\"post\"",
                                                "action=\"/tareas/" + tareaId + "/reabrir\"", "Reabrir")
                                .doesNotContain("Renovar DNI", "/completar");
        }

        @Test
        public void busquedaWebFiltraTareasPorTitulo() throws Exception {
                // GIVEN: usuario con "Lavar coche" y "Renovar DNI"
                Long usuarioId = addUsuarioTareasBD().get("usuarioId");
                when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

                // WHEN: buscamos "lAV"
                String url = "/usuarios/" + usuarioId + "/tareas";

                // THEN: solo aparece la tarea coincidente
                this.mockMvc.perform(get(url).param("q", "lAV"))
                                .andExpect(status().isOk())
                                .andExpect(content().string(allOf(
                                                containsString("Lavar coche"),
                                                not(containsString("Renovar DNI")))));
        }

        @Test
        public void listadoMuestraBuscadorYMensajeSinCoincidencias() throws Exception {
                // GIVEN: un usuario con dos tareas
                Long usuarioId = addUsuarioTareasBD().get("usuarioId");
                when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

                String url = "/usuarios/" + usuarioId + "/tareas";

                // WHEN: busca un texto que no coincide con ninguna tarea
                // THEN: aparecen el formulario y el mensaje informativo
                this.mockMvc.perform(get(url).param("q", "imposible"))
                                .andExpect(status().isOk())
                                .andExpect(content().string(allOf(
                                                containsString("name=\"q\""),
                                                containsString("value=\"imposible\""),
                                                containsString("Limpiar"),
                                                containsString("No se encontraron tareas"),
                                                not(containsString("Lavar coche")),
                                                not(containsString("Renovar DNI")))));
        }

        @Test
        public void busquedaVaciaMuestraTodasLasTareas() throws Exception {
                Long usuarioId = addUsuarioTareasBD().get("usuarioId");
                when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

                this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas")
                                .param("q", "   "))
                                .andExpect(status().isOk())
                                .andExpect(content().string(allOf(
                                                containsString("Lavar coche"),
                                                containsString("Renovar DNI"),
                                                not(containsString("No se encontraron tareas")))));
        }

        @Test
        public void busquedaRespetaUsuarioYEstadoCompletado() throws Exception {
                // GIVEN: usuario con dos tareas, una completada
                Map<String, Long> ids = addUsuarioTareasBD();
                Long usuarioId = ids.get("usuarioId");

                tareaService.completaTarea(usuarioId, ids.get("tareaId"));

                // Otro usuario tiene una tarea que también coincide
                UsuarioData otro = new UsuarioData();
                otro.setEmail("otro@ua");
                otro.setPassword("123");
                otro = usuarioService.registrar(otro);

                tareaService.nuevaTareaUsuario(otro.getId(), "Lavar moto");

                when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

                // WHEN: el primer usuario busca "lav"
                this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas")
                                .param("q", "lav"))
                                .andExpect(status().isOk())

                                // THEN: su tarea aparece como completada
                                .andExpect(model().attribute("pendientes", empty()))
                                .andExpect(model().attribute("completadas",
                                                contains(hasProperty("titulo", is("Lavar coche")))))

                                // Nunca aparecen tareas ajenas ni otras sin coincidencia (quitamos los <td> del
                                // test)
                                .andExpect(content().string(allOf(
                                                containsString("Lavar coche"),
                                                not(containsString("Lavar moto")),
                                                not(containsString("Renovar DNI")))));
        }

        //
        // HU011 · Fecha límite y prioridad
        //

        @Test
        public void postNuevaTareaConFechaYPrioridadSeMuestraEnElListado() throws Exception {
                // GIVEN
                Long usuarioId = addUsuarioTareasBD().get("usuarioId");
                when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

                // WHEN
                // creamos una tarea indicando fecha límite y prioridad
                String urlPost = "/usuarios/" + usuarioId + "/tareas/nueva";
                this.mockMvc.perform(post(urlPost)
                                .param("titulo", "Entregar práctica 5")
                                .param("fechaLimite", "2099-12-13")
                                .param("prioridad", "ALTA"))
                                .andExpect(status().is3xxRedirection());

                // THEN
                // el listado muestra su fecha (dd/MM/yyyy) y su prioridad
                this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas"))
                                .andExpect(content().string(allOf(
                                                containsString("Entregar práctica 5"),
                                                containsString("13/12/2099"),
                                                containsString("Alta"))));
        }

        @Test
        public void formularioNuevaTareaTieneFechaLimiteYPrioridad() throws Exception {
                Long usuarioId = addUsuarioTareasBD().get("usuarioId");
                when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

                this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas/nueva"))
                                .andExpect(content().string(allOf(
                                                containsString("name=\"fechaLimite\""),
                                                containsString("name=\"prioridad\""))));
        }

        @Test
        public void editarTareaCambiaFechaLimiteYPrioridad() throws Exception {
                // GIVEN
                Map<String, Long> ids = addUsuarioTareasBD();
                Long usuarioId = ids.get("usuarioId");
                Long tareaId = ids.get("tareaId");
                when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

                // WHEN
                this.mockMvc.perform(post("/tareas/" + tareaId + "/editar")
                                .param("titulo", "Lavar coche")
                                .param("fechaLimite", "2099-01-31")
                                .param("prioridad", "BAJA"))
                                .andExpect(status().is3xxRedirection());

                // THEN
                TareaData tarea = tareaService.findById(tareaId);
                assertThat(tarea.getFechaLimite()).isEqualTo(LocalDate.of(2099, 1, 31));
                assertThat(tarea.getPrioridad()).isEqualTo(Prioridad.BAJA);
        }

        @Test
        public void unaTareaPendienteConFechaPasadaApareceComoVencida() throws Exception {
                // GIVEN
                // una tarea pendiente cuya fecha límite fue ayer
                Long usuarioId = addUsuarioTareasBD().get("usuarioId");
                when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);
                tareaService.nuevaTareaUsuario(usuarioId, "Pagar matrícula",
                                LocalDate.now().minusDays(1), Prioridad.ALTA);

                // WHEN, THEN
                this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas"))
                                .andExpect(content().string(containsString("Vencida")));
        }

        @Test
        public void unaTareaCompletadaConFechaPasadaNoApareceComoVencida() throws Exception {
                // GIVEN
                Long usuarioId = addUsuarioTareasBD().get("usuarioId");
                when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);
                TareaData tarea = tareaService.nuevaTareaUsuario(usuarioId, "Pagar matrícula",
                                LocalDate.now().minusDays(1), Prioridad.ALTA);
                tareaService.completaTarea(usuarioId, tarea.getId());

                // WHEN, THEN
                this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas"))
                                .andExpect(content().string(not(containsString("Vencida"))));
        }

        @Test
        public void miDiaMuestraSoloLaTareaSeleccionada() throws Exception {
                // GIVEN
                Long usuarioId = addUsuarioTareasBD().get("usuarioId");
                when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);
                TareaData tarea1 = tareaService.nuevaTareaUsuario(usuarioId, "Tarea 1");
                TareaData tarea2 = tareaService.nuevaTareaUsuario(usuarioId, "Tarea 2");

                // Seleccionamos la primera tarea para "MiDia"
                tareaService.añadirAMiDia(usuarioId, tarea1.getId());

                // WHEN, THEN
                this.mockMvc.perform(get("/usuarios/" + usuarioId + "/mi-dia")
                                .param("q", ""))
                                .andExpect(content().string(allOf(
                                                containsString(tarea1.getTitulo()),
                                                not(containsString(tarea2.getTitulo())))));
        }

        @Test
        public void listaTareasMuestraFormularioParaAñadirAMiDia() throws Exception {
                // GIVEN
                Map<String, Long> ids = addUsuarioTareasBD();
                Long usuarioId = ids.get("usuarioId");
                Long pendienteId = ids.get("tareaId");
                TareaData seleccionada = tareaService.nuevaTareaUsuario(usuarioId, "Preparar reunión");
                TareaData completada = tareaService.nuevaTareaUsuario(usuarioId, "Recoger paquete");
                tareaService.añadirAMiDia(usuarioId, seleccionada.getId());
                tareaService.completaTarea(usuarioId, completada.getId());
                when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

                // WHEN
                String html = this.mockMvc.perform(get("/usuarios/{id}/tareas", usuarioId))
                                .andExpect(status().isOk())
                                .andReturn().getResponse().getContentAsString();

                // THEN
                Matcher menu = Pattern.compile("<nav\\b[^>]*>(.*?)</nav>", Pattern.DOTALL).matcher(html);
                assertThat(menu.find()).as("Barra de navegación").isTrue();
                assertThat(menu.group(1)).containsPattern("<a\\b[^>]*href=\"/usuarios/" + usuarioId
                                + "/mi-dia\"[^>]*>\\s*MiDia\\s*</a>");

                String accion = "/tareas/" + pendienteId + "/mi-dia/a(?:ñ|%C3%B1)adir";
                assertThat(filaDeTarea(html, pendienteId)).containsPattern(
                                "<form\\b(?=[^>]*method=\"post\")(?=[^>]*action=\"" + accion + "\")[^>]*>\\s*"
                                                + "<button\\b[^>]*>\\s*Añadir a MiDia\\s*</button>");
                assertThat(filaDeTarea(html, seleccionada.getId()))
                                .contains("action=\"/tareas/" + seleccionada.getId() + "/mi-dia/quitar\"",
                                                ">Quitar</button>");
                assertThat(filaDeTarea(html, pendienteId)).doesNotContain("/mi-dia/quitar");
                assertThat(filaDeTarea(html, completada.getId())).doesNotContain("/mi-dia/quitar");
                for (TareaData tarea : new TareaData[] { seleccionada, completada }) {
                        assertThat(filaDeTarea(html, tarea.getId())).doesNotContain("Añadir a MiDia")
                                        .doesNotContain("/mi-dia/añadir", "/mi-dia/a%C3%B1adir");
                }
        }

        private String filaDeTarea(String html, Long tareaId) {
                Matcher fila = Pattern.compile("<tr>\\s*<td>" + tareaId + "</td>.*?</tr>|<article class=\"tarea-completada\" data-id=\""
                                + tareaId + "\">.*?</article>", Pattern.DOTALL)
                                .matcher(html);
                assertThat(fila.find()).as("Fila de la tarea %s", tareaId).isTrue();
                return fila.group();
        }

        @Test
        public void añadirAMiDiaSeleccionaLaTareaYRedirigeAMiDia() throws Exception {
                // GIVEN
                Map<String, Long> ids = addUsuarioTareasBD();
                Long usuarioId = ids.get("usuarioId");
                Long tareaId = ids.get("tareaId");
                when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

                // WHEN, THEN
                MvcResult resultado = this.mockMvc.perform(post("/tareas/{id}/mi-dia/añadir", tareaId))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/usuarios/" + usuarioId + "/mi-dia"))
                                .andReturn();
                MockHttpSession sesion = (MockHttpSession) resultado.getRequest().getSession(false);
                this.mockMvc.perform(get(resultado.getResponse().getRedirectedUrl()).session(sesion))
                                .andExpect(status().isOk())
                                .andExpect(content().string(containsString("Tarea añadida a MiDia correctamente")));

                assertThat(tareaService.tareasMiDia(usuarioId)).extracting(TareaData::getId)
                                .containsExactly(tareaId);
        }

        @Test
        public void miDiaMuestraFormularioParaQuitarDeMiDia() throws Exception {
                // GIVEN
                Map<String, Long> ids = addUsuarioTareasBD();
                Long usuarioId = ids.get("usuarioId");
                Long tareaId = ids.get("tareaId");
                when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);
                tareaService.añadirAMiDia(usuarioId, tareaId);

                // WHEN
                String html = this.mockMvc.perform(get("/usuarios/{id}/mi-dia", usuarioId))
                                .andExpect(status().isOk())
                                .andReturn().getResponse().getContentAsString();

                // THEN
                Matcher fila = Pattern.compile(
                                "<tr data-id=\"" + tareaId + "\"[^>]*>.*?</tr>",
                                Pattern.DOTALL).matcher(html);
                assertThat(fila.find()).as("Fila de MiDia de la tarea %s", tareaId).isTrue();
                assertThat(fila.group()).containsPattern(
                                "<form\\b(?=[^>]*method=\"post\")(?=[^>]*action=\"/tareas/" + tareaId
                                                + "/mi-dia/quitar\")[^>]*>\\s*"
                                                + "<button\\b[^>]*>\\s*Quitar de MiDia\\s*</button>");
        }

        @Test
        public void quitarDeMiDiaDesseleccionaLaTareaSinBorrarla() throws Exception {
                // GIVEN
                Map<String, Long> ids = addUsuarioTareasBD();
                Long usuarioId = ids.get("usuarioId");
                Long tareaId = ids.get("tareaId");
                when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);
                tareaService.añadirAMiDia(usuarioId, tareaId);

                // WHEN, THEN
                MvcResult resultado = this.mockMvc.perform(post("/tareas/{id}/mi-dia/quitar", tareaId))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/usuarios/" + usuarioId + "/mi-dia"))
                                .andReturn();
                MockHttpSession sesion = (MockHttpSession) resultado.getRequest().getSession(false);
                this.mockMvc.perform(get(resultado.getResponse().getRedirectedUrl()).session(sesion))
                                .andExpect(status().isOk())
                                .andExpect(content().string(containsString("Tarea quitada de MiDia correctamente")));

                assertThat(tareaService.tareasMiDia(usuarioId)).extracting(TareaData::getId)
                                .doesNotContain(tareaId);
                assertThat(tareaService.findById(tareaId)).isNotNull();
        }

        @Test
        public void listaTareasPermiteAñadirUnaTareaSeleccionadaAyer() throws Exception {
                // GIVEN
                Map<String, Long> ids = addUsuarioTareasBD();
                Long usuarioId = ids.get("usuarioId");
                Long tareaId = ids.get("tareaId");

                Tarea tarea = tareaRepository.findById(tareaId)
                                .orElseThrow(() -> new RuntimeException("Tarea no encontrada"));
                tarea.setFechaMiDia(LocalDate.now(clock).minusDays(1));
                tareaRepository.save(tarea);

                when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

                // WHEN
                String html = this.mockMvc.perform(get("/usuarios/{id}/tareas", usuarioId))
                                .andExpect(status().isOk())
                                .andReturn().getResponse().getContentAsString();

                // THEN
                String accion = "/tareas/" + tareaId + "/mi-dia/a(?:ñ|%C3%B1)adir";
                assertThat(filaDeTarea(html, tareaId)).containsPattern(
                                "<form\\b(?=[^>]*method=\"post\")(?=[^>]*action=\"" + accion
                                                + "\")[^>]*>\\s*"
                                                + "<button\\b[^>]*>\\s*Añadir a MiDia\\s*</button>");
        }

        @Test
        public void quitarTareaPropiaSinSeleccionMantieneMiDiaVacio() throws Exception {
                Map<String, Long> ids = addUsuarioTareasBD();
                Long usuarioId = ids.get("usuarioId");
                Long tareaId = ids.get("tareaId");
                when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

                this.mockMvc.perform(post("/tareas/{id}/mi-dia/quitar", tareaId))
                                .andExpect(redirectedUrl("/usuarios/" + usuarioId + "/mi-dia"));
                assertThat(tareaService.findById(tareaId).getFechaMiDia()).isNull();
                this.mockMvc.perform(get("/usuarios/{id}/mi-dia", usuarioId))
                                .andExpect(status().isOk())
                                .andExpect(content().string(
                                                allOf(containsString("No tienes tareas seleccionadas para hoy."),
                                                                containsString("pulsa «Añadir a MiDia»"))));
        }

        @Test
        public void miDiaMuestraTachadaLaTareaCompletadaTrasSeleccionarla() throws Exception {
                Map<String, Long> ids = addUsuarioTareasBD();
                Long usuarioId = ids.get("usuarioId");
                Long tareaId = ids.get("tareaId");
                when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);
                tareaService.añadirAMiDia(usuarioId, tareaId);
                tareaService.completaTarea(usuarioId, tareaId);

                this.mockMvc.perform(get("/usuarios/{id}/mi-dia", usuarioId))
                                .andExpect(status().isOk())
                                .andExpect(content().string(containsString("<s>Lavar coche</s>")));
        }

        @Test
        public void listadoMiDiaDeOtroUsuarioDevuelveUnauthorized() throws Exception {
                // GIVEN
                Map<String, Long> ids = addUsuarioTareasBD();
                Long usuarioId = ids.get("usuarioId");

                UsuarioData otroUsuario = new UsuarioData();
                otroUsuario.setEmail("otro-mi-dia@ua");
                otroUsuario.setPassword("123");
                otroUsuario = usuarioService.registrar(otroUsuario);

                when(managerUserSession.usuarioLogeado()).thenReturn(otroUsuario.getId());

                // WHEN, THEN
                this.mockMvc.perform(get("/usuarios/{id}/mi-dia", usuarioId))
                                .andExpect(status().isUnauthorized());
        }

        @Test
        public void quitarDeMiDiaDeOtroUsuarioDevuelveUnauthorized() throws Exception {
                // GIVEN
                Map<String, Long> ids = addUsuarioTareasBD();
                Long usuarioId = ids.get("usuarioId");
                Long tareaId = ids.get("tareaId");
                tareaService.añadirAMiDia(usuarioId, tareaId);

                UsuarioData otroUsuario = new UsuarioData();
                otroUsuario.setEmail("otro-quitar-mi-dia@ua");
                otroUsuario.setPassword("123");
                otroUsuario = usuarioService.registrar(otroUsuario);

                when(managerUserSession.usuarioLogeado()).thenReturn(otroUsuario.getId());

                // WHEN, THEN
                this.mockMvc.perform(post("/tareas/{id}/mi-dia/quitar", tareaId))
                                .andExpect(status().isUnauthorized());

                assertThat(tareaService.tareasMiDia(usuarioId)).extracting(TareaData::getId)
                                .containsExactly(tareaId);
                assertThat(tareaService.findById(tareaId).getFechaMiDia()).isNotNull();
        }

        @Test
        public void quitarDeMiDiaNoSeleccionadaDeOtroUsuarioDevuelveUnauthorized() throws Exception {
                // GIVEN
                Map<String, Long> ids = addUsuarioTareasBD();
                Long usuarioId = ids.get("usuarioId");
                Long tareaId = ids.get("tareaId");

                UsuarioData otroUsuario = new UsuarioData();
                otroUsuario.setEmail("otro-quitar-no-seleccionada@ua");
                otroUsuario.setPassword("123");
                otroUsuario = usuarioService.registrar(otroUsuario);

                when(managerUserSession.usuarioLogeado()).thenReturn(otroUsuario.getId());

                // WHEN, THEN
                this.mockMvc.perform(post("/tareas/{id}/mi-dia/quitar", tareaId))
                                .andExpect(status().isUnauthorized());

                assertThat(tareaService.tareasMiDia(usuarioId)).isEmpty();
                assertThat(tareaService.findById(tareaId).getFechaMiDia()).isNull();
        }

        @Test
        public void añadirAMiDiaDeOtroUsuarioDevuelveUnauthorized() throws Exception {
                // GIVEN
                Map<String, Long> ids = addUsuarioTareasBD();
                Long usuarioId = ids.get("usuarioId");
                Long tareaId = ids.get("tareaId");

                UsuarioData otroUsuario = new UsuarioData();
                otroUsuario.setEmail("otro@ua");
                otroUsuario.setPassword("123");
                otroUsuario = usuarioService.registrar(otroUsuario);

                when(managerUserSession.usuarioLogeado()).thenReturn(otroUsuario.getId());

                // WHEN, THEN
                this.mockMvc.perform(post("/tareas/{id}/mi-dia/añadir", tareaId))
                                .andExpect(status().isUnauthorized());

                assertThat(tareaService.findById(tareaId).getFechaMiDia()).isNull();
                assertThat(tareaService.tareasMiDia(usuarioId)).isEmpty();
        }

        @Test
        public void añadirAMiDiaSinSesionDevuelveUnauthorized() throws Exception {
                // GIVEN
                Map<String, Long> ids = addUsuarioTareasBD();
                Long tareaId = ids.get("tareaId");
                when(managerUserSession.usuarioLogeado()).thenReturn(null);

                // WHEN, THEN
                this.mockMvc.perform(post("/tareas/{id}/mi-dia/añadir", tareaId))
                                .andExpect(status().isUnauthorized());

                assertThat(tareaService.findById(tareaId).getFechaMiDia()).isNull();
        }

        @Test
        public void añadirAMiDiaTareaInexistenteDevuelveNotFound() throws Exception {
                // GIVEN
                Map<String, Long> ids = addUsuarioTareasBD();
                Long usuarioId = ids.get("usuarioId");
                Long tareaId = ids.get("tareaId");
                tareaRepository.deleteById(tareaId);

                when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

                // WHEN, THEN
                this.mockMvc.perform(post("/tareas/{id}/mi-dia/añadir", tareaId))
                                .andExpect(status().isNotFound());

                assertThat(tareaService.findById(tareaId)).isNull();
                assertThat(tareaService.tareasMiDia(usuarioId)).isEmpty();
        }

        @Test
        public void añadirAMiDiaTareaCompletadaComunicaElError() throws Exception {
                // GIVEN
                Map<String, Long> ids = addUsuarioTareasBD();
                Long usuarioId = ids.get("usuarioId");
                Long tareaId = ids.get("tareaId");
                tareaService.completaTarea(usuarioId, tareaId);

                when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

                // WHEN, THEN
                this.mockMvc.perform(post("/tareas/{id}/mi-dia/añadir", tareaId))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/usuarios/" + usuarioId + "/tareas"))
                                .andExpect(flash().attribute("mensaje",
                                                "No se puede añadir a MiDia una tarea completada"));

                TareaData tarea = tareaService.findById(tareaId);
                assertThat(tarea.isCompletada()).isTrue();
                assertThat(tarea.getFechaMiDia()).isNull();
                assertThat(tareaService.tareasMiDia(usuarioId)).isEmpty();
        }

        @Test
        public void añadirAMiDiaTareaYaSeleccionadaComunicaElError() throws Exception {
                // GIVEN
                Map<String, Long> ids = addUsuarioTareasBD();
                Long usuarioId = ids.get("usuarioId");
                Long tareaId = ids.get("tareaId");
                tareaService.añadirAMiDia(usuarioId, tareaId);
                LocalDate fechaInicial = tareaService.findById(tareaId).getFechaMiDia();

                when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

                // WHEN, THEN
                this.mockMvc.perform(post("/tareas/{id}/mi-dia/añadir", tareaId))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/usuarios/" + usuarioId + "/tareas"))
                                .andExpect(flash().attribute("mensaje",
                                                "La tarea ya está añadida a MiDia"));

                assertThat(tareaService.findById(tareaId).getFechaMiDia())
                                .isEqualTo(fechaInicial);
                assertThat(tareaService.tareasMiDia(usuarioId))
                                .extracting(TareaData::getId)
                                .containsExactly(tareaId);
        }

        @Test
        public void altaValidaTiempoEstimadoAntesDeGuardar() throws Exception {
                Long usuario = addUsuarioTareasBD().get("usuarioId");
                when(managerUserSession.usuarioLogeado()).thenReturn(usuario);
                String url = "/usuarios/" + usuario + "/tareas/nueva";
                mockMvc.perform(get(url)).andExpect(content().string(containsString("Tiempo estimado (min)")));
                for (String valor : new String[] { "0", "-1", "1441", "1.5", "abc" }) {
                        mockMvc.perform(post(url).param("titulo", "Inválida").param("tiempoEstimado", valor))
                                        .andExpect(view().name("formNuevaTarea"))
                                        .andExpect(model().attributeHasFieldErrors("tareaData", "tiempoEstimado"))
                                        .andExpect(content().string(containsString("Introduce un número entero")));
                }
                assertThat(tareaService.buscarTareasUsuario(usuario, "Inválida")).isEmpty();
                for (String valor : new String[] { "", "1", "1440" }) {
                        String titulo = "Estimación " + valor;
                        mockMvc.perform(post(url).param("titulo", titulo).param("tiempoEstimado", valor))
                                        .andExpect(status().is3xxRedirection());
                        assertThat(tareaService.buscarTareasUsuario(usuario, titulo).get(0).getTiempoEstimado())
                                        .isEqualTo(valor.isEmpty() ? null : Integer.valueOf(valor));
                }
        }

        @Test
        public void editarTiempoEstimadoPermiteCambiarloYVaciarlo() throws Exception {
                Long usuario = addUsuarioTareasBD().get("usuarioId");
                when(managerUserSession.usuarioLogeado()).thenReturn(usuario);
                Long id = tareaService.nuevaTareaUsuario(usuario, "Estudiar", null, null, 30).getId();
                String url = "/tareas/" + id + "/editar";
                mockMvc.perform(get(url)).andExpect(model().attribute("tareaData",
                                hasProperty("tiempoEstimado", is(30))));
                for (String valor : new String[] { "0", "-1", "1441", "1.5", "abc" }) {
                        mockMvc.perform(post(url).param("titulo", "Otro").param("tiempoEstimado", valor))
                                        .andExpect(view().name("formEditarTarea"))
                                        .andExpect(model().attributeHasFieldErrors("tareaData", "tiempoEstimado"))
                                        .andExpect(content().string(containsString("Introduce un número entero")));
                        assertThat(tareaService.findById(id).getTitulo()).isEqualTo("Estudiar");
                        assertThat(tareaService.findById(id).getTiempoEstimado()).isEqualTo(30);
                }
                mockMvc.perform(post(url).param("titulo", "Estudiar").param("tiempoEstimado", "45"))
                                .andExpect(status().is3xxRedirection());
                assertThat(tareaService.findById(id).getTiempoEstimado()).isEqualTo(45);
                mockMvc.perform(post(url).param("titulo", "Estudiar").param("tiempoEstimado", ""))
                                .andExpect(status().is3xxRedirection());
                assertThat(tareaService.findById(id).getTiempoEstimado()).isNull();
        }

        @Test
        public void listadoMuestraMinutosSoloEnLasTareasEstimadas() throws Exception {
                Map<String, Long> ids = addUsuarioTareasBD();
                Long usuario = ids.get("usuarioId");
                when(managerUserSession.usuarioLogeado()).thenReturn(usuario);
                Long pendiente = tareaService.nuevaTareaUsuario(usuario, "Leer", null, null, 30).getId();
                Long hecha = tareaService.nuevaTareaUsuario(usuario, "Escribir", null, null, 45).getId();
                tareaService.completaTarea(usuario, hecha);
                String html = mockMvc.perform(get("/usuarios/{id}/tareas", usuario))
                                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
                assertThat(filaDeTarea(html, pendiente)).contains("30 min");
                assertThat(filaDeTarea(html, hecha)).contains("45 min");
                assertThat(filaDeTarea(html, ids.get("tareaId"))).doesNotContain(" min");
        }

        @Test
        public void miDiaConUnaTareaDesactivaLosDosMovimientos() throws Exception {
                Map<String, Long> ids = addUsuarioTareasBD();
                Long usuario = ids.get("usuarioId");
                tareaService.añadirAMiDia(usuario, ids.get("tareaId"));
                when(managerUserSession.usuarioLogeado()).thenReturn(usuario);
                String html = mockMvc.perform(get("/usuarios/{id}/mi-dia", usuario))
                        .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
                assertThat(html).contains("/tareas/" + ids.get("tareaId") + "/mi-dia/mover")
                        .containsPattern("<button[^>]*disabled[^>]*>Subir</button>")
                        .containsPattern("<button[^>]*disabled[^>]*>Bajar</button>")
                        .doesNotContain("class=\"mi-dia-asa\"");
        }

        @Test
        public void moverEnMiDiaGuardaAntesDeLaReferenciaOAlFinal() throws Exception {
                Map<String, Long> ids = addUsuarioTareasBD();
                Long usuario = ids.get("usuarioId");
                Long a = ids.get("tareaId");
                Long b = tareaService.nuevaTareaUsuario(usuario, "B").getId();
                tareaService.añadirAMiDia(usuario, a);
                tareaService.añadirAMiDia(usuario, b);
                when(managerUserSession.usuarioLogeado()).thenReturn(usuario);
                String url = "/usuarios/" + usuario + "/mi-dia";

                mockMvc.perform(post("/tareas/{id}/mi-dia/mover", b).param("antesDeId", a.toString()))
                        .andExpect(redirectedUrl(url)).andExpect(flash().attributeExists("mensaje"));
                assertThat(tareaService.tareasMiDia(usuario)).extracting(TareaData::getId).containsExactly(b, a);
                mockMvc.perform(post("/tareas/{id}/mi-dia/mover", b)).andExpect(redirectedUrl(url));
                assertThat(tareaService.tareasMiDia(usuario)).extracting(TareaData::getId).containsExactly(a, b);
        }

        @Test
        public void moverEnMiDiaCompruebaSesionPropietarioYReferencia() throws Exception {
                Map<String, Long> ids = addUsuarioTareasBD();
                Long usuario = ids.get("usuarioId");
                Long tarea = ids.get("tareaId");
                tareaService.añadirAMiDia(usuario, tarea);
                String accion = "/tareas/" + tarea + "/mi-dia/mover";
                mockMvc.perform(post(accion)).andExpect(status().isUnauthorized());
                when(managerUserSession.usuarioLogeado()).thenReturn(usuario + 1);
                mockMvc.perform(post(accion)).andExpect(status().isUnauthorized());
                when(managerUserSession.usuarioLogeado()).thenReturn(usuario);
                mockMvc.perform(post(accion).param("antesDeId", "-1"))
                        .andExpect(redirectedUrl("/usuarios/" + usuario + "/mi-dia"))
                        .andExpect(flash().attribute("errorProgramacion", true));
                mockMvc.perform(post(accion).param("antesDeId", "abc")).andExpect(status().isBadRequest());
                assertThat(tareaService.tareasMiDia(usuario)).extracting(TareaData::getId).containsExactly(tarea);
        }

        @Test
        public void miDiaActualizaElTotalPrevistoTrasCadaAccion() throws Exception {
                Map<String, Long> ids = addUsuarioTareasBD();
                Long usuario = ids.get("usuarioId");
                when(managerUserSession.usuarioLogeado()).thenReturn(usuario);
                String url = "/usuarios/" + usuario + "/mi-dia";
                mockMvc.perform(get(url)).andExpect(content().string(containsString("Total previsto: 0 h 0 min")));
                Long leer = tareaService.nuevaTareaUsuario(usuario, "Leer", null, null, 90).getId();
                Long escribir = tareaService.nuevaTareaUsuario(usuario, "Escribir", null, null, 45).getId();
                for (Long id : new Long[] { leer, escribir, ids.get("tareaId") }) {
                        mockMvc.perform(post("/tareas/{id}/mi-dia/añadir", id)).andExpect(redirectedUrl(url));
                }
                mockMvc.perform(get(url)).andExpect(content().string(containsString("Total previsto: 2 h 15 min")));
                mockMvc.perform(post("/tareas/{id}/completar", leer)).andExpect(status().is3xxRedirection());
                String html = mockMvc.perform(get(url))
                                .andExpect(content().string(containsString("Total previsto: 0 h 45 min")))
                                .andReturn().getResponse().getContentAsString();
                assertThat(html).containsPattern("<s>Leer</s>\\s*<small[^>]*>90 min</small>");
                assertThat(html).containsPattern("<span>Escribir</span>\\s*<small[^>]*>45 min</small>");
                assertThat(html).containsPattern("<span>Lavar coche</span>\\s*</td>");
                mockMvc.perform(post("/tareas/{id}/mi-dia/quitar", escribir)).andExpect(redirectedUrl(url));
                mockMvc.perform(get(url)).andExpect(content().string(containsString("Total previsto: 0 h 0 min")));
        }

        @Test
        public void posponerAMañanaDesdeListadoYMiDiaUsaLaTareaDeLaFila() throws Exception {
                Map<String, Long> ids = addUsuarioTareasBD();
                Long usuario = ids.get("usuarioId");
                Long tarea = ids.get("tareaId");
                when(managerUserSession.usuarioLogeado()).thenReturn(usuario);
                String accion = "/tareas/" + tarea + "/posponer/manana";

                for (String origen : Arrays.asList("tareas", "mi-dia")) {
                        tareaService.añadirAMiDia(usuario, tarea);
                        String url = "/usuarios/" + usuario + "/" + origen;
                        String html = mockMvc.perform(get(url)).andExpect(status().isOk())
                                        .andReturn().getResponse().getContentAsString();
                        String titulo = tareaService.findById(tarea).getTitulo();
                        String fila = filaConTitulo(html, titulo);
                        assertThat(fila).containsPattern("<form\\b(?=[^>]*method=\"post\")(?=[^>]*action=\"" + accion
                                        + "\")[^>]*>[^<]*<input[^>]*name=\"origen\"[^>]*value=\"" + origen + "\"");
                        mockMvc.perform(post(accion).param("origen", origen))
                                        .andExpect(redirectedUrl(url));
                        assertThat(tareaService.findById(tarea).getFechaMiDia())
                                        .isEqualTo(LocalDate.now(clock).plusDays(1));
                        assertThat(tareaService.tareasMiDia(usuario)).extracting(TareaData::getId)
                                        .doesNotContain(tarea);
                }
        }

        @Test
        public void elegirDiaDesdeMiDiaValidaAntesDeGuardar() throws Exception {
                Long usuario = addUsuarioTareasBD().get("usuarioId");
                LocalDate hoy = LocalDate.now(clock);
                LocalDate plazo = hoy.plusDays(7);
                Long tarea = tareaService.nuevaTareaUsuario(usuario, "Estudiar", plazo, null).getId();
                tareaService.añadirAMiDia(usuario, tarea);
                when(managerUserSession.usuarioLogeado()).thenReturn(usuario);
                String accion = "/tareas/" + tarea + "/posponer/dia";
                String origen = "/usuarios/" + usuario + "/mi-dia";
                Map<String, String> errores = new HashMap<>();
                errores.put("", "Elige una fecha");
                errores.put("2026-02-30", "La fecha introducida no es válida");
                errores.put(hoy.minusDays(1).toString(), "No se puede posponer a una fecha pasada");
                for (String fecha : errores.keySet()) {
                        mockMvc.perform(post(accion).param("origen", "mi-dia").param("fecha", fecha))
                                        .andExpect(redirectedUrl(origen))
                                        .andExpect(flash().attribute("mensaje", errores.get(fecha)));
                        TareaData guardada = tareaService.findById(tarea);
                        assertThat(guardada.getFechaMiDia()).isEqualTo(hoy);
                        assertThat(guardada.getFechaLimite()).isEqualTo(plazo);
                }
                mockMvc.perform(post(accion).param("origen", "mi-dia").param("fecha", hoy.plusDays(2).toString()))
                                .andExpect(redirectedUrl(origen));
                assertThat(tareaService.findById(tarea).getFechaMiDia()).isEqualTo(hoy.plusDays(2));
        }

        @Test
        public void moverPlazoSoloGuardaTrasConfirmar() throws Exception {
                Long usuario = addUsuarioTareasBD().get("usuarioId");
                LocalDate plazo = LocalDate.of(2026, 12, 21);
                Long tarea = tareaService.nuevaTareaUsuario(usuario, "Entregar", plazo, null).getId();
                tareaService.añadirAMiDia(usuario, tarea);
                when(managerUserSession.usuarioLogeado()).thenReturn(usuario);
                String accion = "/tareas/" + tarea + "/plazo";
                String origen = "/usuarios/" + usuario + "/mi-dia";

                mockMvc.perform(get(accion).param("origen", "mi-dia"))
                                .andExpect(status().isOk())
                                .andExpect(content().string(containsString("21/12/2026")))
                                .andExpect(content().string(containsString("Vas a cambiar el plazo de la tarea")))
                                .andExpect(content().string(containsString("href=\"" + origen + "\">Cancelar")));
                mockMvc.perform(get(origen)).andExpect(status().isOk());
                assertThat(tareaService.findById(tarea).getFechaLimite()).isEqualTo(plazo);

                String nueva = plazo.minusDays(2).toString();
                mockMvc.perform(post(accion).param("fecha", nueva).param("origen", "mi-dia"))
                                .andExpect(redirectedUrl(origen));
                assertThat(tareaService.findById(tarea).getFechaLimite()).isEqualTo(plazo);

                mockMvc.perform(post(accion).param("fecha", nueva).param("confirmar", "si").param("origen", "mi-dia"))
                                .andExpect(redirectedUrl(origen));
                TareaData guardada = tareaService.findById(tarea);
                assertThat(guardada.getFechaLimite()).isEqualTo(plazo.minusDays(2));
                assertThat(guardada.getFechaMiDia()).isEqualTo(LocalDate.now(clock));
        }

        private String filaConTitulo(String html, String titulo) {
                Matcher filas = Pattern.compile("<tr\\b[^>]*>.*?</tr>|<article\\b[^>]*>.*?</article>", Pattern.DOTALL).matcher(html);
                while (filas.find()) {
                        if (filas.group().contains(">" + titulo + "<")) {
                                return filas.group();
                        }
                }
                throw new AssertionError("Falta la fila de " + titulo);
        }

        @Test
        public void cadaFilaOfreceLasAccionesPermitidasEnAmbasVistas() throws Exception {
                Map<String, Long> ids = addUsuarioTareasBD();
                Long usuario = ids.get("usuarioId");
                Long pendiente = ids.get("tareaId");
                Long hecha = tareaService.nuevaTareaUsuario(usuario, "Ya entregada").getId();
                tareaService.añadirAMiDia(usuario, pendiente);
                tareaService.añadirAMiDia(usuario, hecha);
                tareaService.completaTarea(usuario, hecha);
                when(managerUserSession.usuarioLogeado()).thenReturn(usuario);
                for (String origen : Arrays.asList("tareas", "mi-dia")) {
                        String html = mockMvc.perform(get("/usuarios/" + usuario + "/" + origen))
                                        .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
                        assertThat(filaConTitulo(html, "Lavar coche")).contains(
                                        "/tareas/" + pendiente + "/posponer/dia",
                                        "/tareas/" + pendiente + "/plazo?origen=" + origen);
                        assertThat(filaConTitulo(html, "Ya entregada")).doesNotContain("/posponer/")
                                        .contains("/tareas/" + hecha + "/plazo?origen=" + origen);
                }
                for (String accion : Arrays.asList("posponer/manana", "posponer/dia")) {
                        mockMvc.perform(post("/tareas/" + hecha + "/" + accion).param("fecha",
                                        LocalDate.now(clock).plusDays(2).toString()))
                                        .andExpect(flash().attribute("mensaje",
                                                        "No se puede posponer una tarea completada"));
                        assertThat(tareaService.findById(hecha).getFechaMiDia()).isEqualTo(LocalDate.now(clock));
                }
        }

        @Test
        public void programacionYPlazoCompruebanSesionPropietarioYExistencia() throws Exception {
                Map<String, Long> ids = addUsuarioTareasBD();
                Long usuario = ids.get("usuarioId");
                Long tarea = ids.get("tareaId");
                UsuarioData otro = new UsuarioData();
                otro.setEmail("otra-persona@ua");
                otro.setPassword("123");
                Long ajeno = usuarioService.registrar(otro).getId();
                for (String accion : Arrays.asList("posponer/manana", "posponer/dia", "plazo")) {
                        String ruta = "/tareas/{id}/" + accion;
                        when(managerUserSession.usuarioLogeado()).thenReturn(null);
                        mockMvc.perform(post(ruta, tarea)).andExpect(status().isUnauthorized());
                        when(managerUserSession.usuarioLogeado()).thenReturn(ajeno);
                        mockMvc.perform(post(ruta, tarea)).andExpect(status().isUnauthorized());
                        when(managerUserSession.usuarioLogeado()).thenReturn(usuario);
                        mockMvc.perform(post(ruta, -1)).andExpect(status().isNotFound());
                }
                when(managerUserSession.usuarioLogeado()).thenReturn(null);
                mockMvc.perform(get("/tareas/{id}/plazo", tarea)).andExpect(status().isUnauthorized());
                when(managerUserSession.usuarioLogeado()).thenReturn(ajeno);
                mockMvc.perform(get("/tareas/{id}/plazo", tarea)).andExpect(status().isUnauthorized());
                when(managerUserSession.usuarioLogeado()).thenReturn(usuario);
                mockMvc.perform(get("/tareas/-1/plazo")).andExpect(status().isNotFound());
                mockMvc.perform(post("/tareas/{id}/plazo", tarea).param("origen", "//example.test"))
                                .andExpect(redirectedUrl("/usuarios/" + usuario + "/tareas"));
                TareaData guardada = tareaService.findById(tarea);
                assertThat(guardada.getFechaMiDia()).isNull();
                assertThat(guardada.getFechaLimite()).isNull();
        }

        @Test
        public void listadoConservaLaFechaProgramadaDespuesDelAviso() throws Exception {
                Map<String, Long> ids = addUsuarioTareasBD();
                Long usuario = ids.get("usuarioId");
                Long tarea = ids.get("tareaId");
                when(managerUserSession.usuarioLogeado()).thenReturn(usuario);
                LocalDate hoy = LocalDate.now(clock);
                String listado = "/usuarios/" + usuario + "/tareas";
                for (int dias : new int[] { 0, 1, 4 }) {
                        LocalDate fecha = hoy.plusDays(dias);
                        String visible = fecha.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"));
                        String accion = dias == 1 ? "/posponer/manana" : "/posponer/dia";
                        MvcResult resultado = mockMvc.perform(post("/tareas/" + tarea + accion)
                                        .param("fecha", fecha.toString()))
                                        .andExpect(redirectedUrl(listado))
                                        .andExpect(flash().attribute("mensaje",
                                                        "«Lavar coche» se ha programado para el " + visible))
                                        .andReturn();
                        MockHttpSession sesion = (MockHttpSession) resultado.getRequest().getSession(false);
                        mockMvc.perform(get(listado).session(sesion))
                                        .andExpect(content().string(containsString("alert-success")));
                        String html = mockMvc.perform(get(listado).session(sesion)).andExpect(status().isOk())
                                        .andReturn().getResponse().getContentAsString();
                        String prefijo = dias == 0 ? "hoy · " : dias == 1 ? "mañana · " : "el ";
                        assertThat(filaConTitulo(html, "Lavar coche")).contains("Programada para " + prefijo + visible);
                        assertThat(filaConTitulo(html, "Renovar DNI")).doesNotContain("Programada para");
                }
        }

        @Test
        public void fechaPasadaSeMuestraComoErrorEnLaVistaDeOrigen() throws Exception {
                Map<String, Long> ids = addUsuarioTareasBD();
                Long usuario = ids.get("usuarioId");
                Long tarea = ids.get("tareaId");
                when(managerUserSession.usuarioLogeado()).thenReturn(usuario);
                tareaService.añadirAMiDia(usuario, tarea);
                for (String origen : new String[] { "mi-dia", "tareas" }) {
                        String url = "/usuarios/" + usuario + "/" + origen;
                        MvcResult resultado = mockMvc.perform(post("/tareas/" + tarea + "/posponer/dia")
                                        .param("origen", origen)
                                        .param("fecha", LocalDate.now(clock).minusDays(1).toString()))
                                        .andExpect(redirectedUrl(url)).andReturn();
                        MockHttpSession sesion = (MockHttpSession) resultado.getRequest().getSession(false);
                        String html = mockMvc.perform(get(url).session(sesion)).andExpect(status().isOk())
                                        .andReturn().getResponse().getContentAsString();
                        assertThat(html).containsPattern(
                                        "(?s)<(?:p|div) [^>]*class=\"[^\"]*alert-danger[^\"]*\"[^>]*>\\s*(?:<span>)?No se puede posponer a una fecha pasada");
                        assertThat(tareaService.findById(tarea).getFechaMiDia()).isEqualTo(LocalDate.now(clock));
                }
        }

        //
        // HU026 · Papelera de tareas personales
        //

        @Test
        public void listaTareasMuestraAccesoYZonaDropDePapelera() throws Exception {
                Map<String, Long> ids = addUsuarioTareasBD();
                Long usuarioId = ids.get("usuarioId");
                when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

                String html = mockMvc.perform(get("/usuarios/{id}/tareas", usuarioId))
                                .andExpect(status().isOk())
                                .andReturn().getResponse().getContentAsString();

                assertThat(html).contains(
                                "id=\"zona-papelera-usuario\"",
                                "href=\"/usuarios/" + usuarioId + "/tareas/papelera\"",
                                "zonaPapelera.addEventListener('drop'");
        }

        @Test
        public void papeleraUsuarioMuestraSoloTareasBorradasYPermiteRestaurarYEliminar() throws Exception {
                Map<String, Long> ids = addUsuarioTareasBD();
                Long usuarioId = ids.get("usuarioId");
                Long borradaId = ids.get("tareaId");
                tareaService.borraTarea(borradaId);
                when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

                String urlPapelera = "/usuarios/" + usuarioId + "/tareas/papelera";
                mockMvc.perform(get(urlPapelera))
                                .andExpect(status().isOk())
                                .andExpect(view().name("papeleraTareas"))
                                .andExpect(content().string(allOf(
                                                containsString("Lavar coche"),
                                                not(containsString("Renovar DNI")),
                                                containsString("action=\"/tareas/" + borradaId + "/restaurar\""),
                                                containsString("action=\"/tareas/" + borradaId
                                                                + "/eliminar-definitivamente\""))));

                // Restaurar devuelve la tarea al listado activo
                mockMvc.perform(post("/tareas/{id}/restaurar", borradaId))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl(urlPapelera));

                assertThat(tareaService.findById(borradaId).getFechaBorrado()).isNull();
                mockMvc.perform(get(urlPapelera))
                                .andExpect(content().string(containsString("La papelera está vacía.")));

                // Volver a borrar y eliminar definitivamente
                tareaService.borraTarea(borradaId);
                mockMvc.perform(post("/tareas/{id}/eliminar-definitivamente", borradaId))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl(urlPapelera));

                assertThat(tareaService.findById(borradaId)).isNull();
        }

        @Test
        public void vaciarPapeleraUsuarioEliminaTodasLasTareasBorradas() throws Exception {
                Map<String, Long> ids = addUsuarioTareasBD();
                Long usuarioId = ids.get("usuarioId");
                Long tarea1Id = ids.get("tareaId");
                Long tarea2Id = tareaService.nuevaTareaUsuario(usuarioId, "Otra borrada").getId();
                tareaService.borraTarea(tarea1Id);
                tareaService.borraTarea(tarea2Id);
                when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

                String urlPapelera = "/usuarios/" + usuarioId + "/tareas/papelera";
                mockMvc.perform(post("/usuarios/{id}/tareas/papelera/vaciar", usuarioId))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl(urlPapelera));

                assertThat(tareaService.tareasEnPapeleraUsuario(usuarioId)).isEmpty();
                assertThat(tareaService.allTareasUsuario(usuarioId))
                                .extracting(TareaData::getTitulo)
                                .containsExactly("Renovar DNI");
        }

        @Test
        public void endpointsPapeleraPersonalProtegidosContraNoLogeadosYOtroUsuario() throws Exception {
                Map<String, Long> ids = addUsuarioTareasBD();
                Long usuarioId = ids.get("usuarioId");
                Long tareaId = ids.get("tareaId");
                tareaService.borraTarea(tareaId);

                UsuarioData otro = new UsuarioData();
                otro.setEmail("intruso-papelera@ua");
                otro.setPassword("123");
                Long ajenoId = usuarioService.registrar(otro).getId();

                // Sin sesión -> 401 Unauthorized
                when(managerUserSession.usuarioLogeado()).thenReturn(null);
                mockMvc.perform(get("/usuarios/{id}/tareas/papelera", usuarioId)).andExpect(status().isUnauthorized());
                mockMvc.perform(post("/tareas/{id}/restaurar", tareaId)).andExpect(status().isUnauthorized());
                mockMvc.perform(post("/tareas/{id}/eliminar-definitivamente", tareaId))
                                .andExpect(status().isUnauthorized());
                mockMvc.perform(post("/usuarios/{id}/tareas/papelera/vaciar", usuarioId))
                                .andExpect(status().isUnauthorized());

                // Otro usuario -> 401 Unauthorized
                when(managerUserSession.usuarioLogeado()).thenReturn(ajenoId);
                mockMvc.perform(get("/usuarios/{id}/tareas/papelera", usuarioId)).andExpect(status().isUnauthorized());
                mockMvc.perform(post("/tareas/{id}/restaurar", tareaId)).andExpect(status().isUnauthorized());
                mockMvc.perform(post("/tareas/{id}/eliminar-definitivamente", tareaId))
                                .andExpect(status().isUnauthorized());
                mockMvc.perform(post("/usuarios/{id}/tareas/papelera/vaciar", usuarioId))
                                .andExpect(status().isUnauthorized());

                // Tarea inexistente -> 404 Not Found
                when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);
                mockMvc.perform(post("/tareas/-1/restaurar")).andExpect(status().isNotFound());
                mockMvc.perform(post("/tareas/-1/eliminar-definitivamente")).andExpect(status().isNotFound());
        }
}
