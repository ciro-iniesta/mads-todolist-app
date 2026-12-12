package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import madstodolist.service.EquipoService;
import madstodolist.service.TareaService;
import madstodolist.service.UsuarioService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;

@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class EquipoTareasWebTest {

        @Autowired
        private MockMvc mockMvc;

        @Autowired
        private EquipoService equipoService;

        @Autowired
        private UsuarioService usuarioService;

        @Autowired
        private TareaService tareaService;

        @MockBean
        private ManagerUserSession managerUserSession;

        // Registra un usuario y lo deja logueado en la sesión simulada
        private Long autenticarUsuario(String email) {
                UsuarioData usuario = new UsuarioData();
                usuario.setEmail(email);
                usuario.setPassword("123");
                usuario.setNombre("Usuario " + email);

                usuario = usuarioService.registrar(usuario);
                when(managerUserSession.usuarioLogeado()).thenReturn(usuario.getId());
                return usuario.getId();
        }

        // Crea un equipo del que el usuario es miembro
        private Long crearEquipoConMiembro(Long usuarioId) {
                Long equipoId = equipoService.crearEquipo("Proyecto P1").getId();
                equipoService.añadirUsuarioAEquipo(equipoId, usuarioId);
                return equipoId;
        }

        @Test
        public void miembroCreaTareaDeEquipo() throws Exception {
                // GIVEN: un usuario logueado que es miembro de un equipo
                Long usuarioId = autenticarUsuario("ana@ua");
                Long equipoId = crearEquipoConMiembro(usuarioId);

                // WHEN: envía el formulario de nueva tarea del equipo
                mockMvc.perform(post("/equipos/" + equipoId + "/tareas")
                                .param("titulo", "Preparar entrega"))
                                // THEN: vuelve a la página del equipo con un mensaje
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/equipos/" + equipoId + "/usuarios"))
                                .andExpect(flash().attribute("mensaje", "Tarea creada correctamente"));

                // y la tarea queda guardada en el equipo
                assertThat(tareaService.allTareasEquipo(equipoId, usuarioId))
                                .extracting(TareaData::getTitulo)
                                .containsExactly("Preparar entrega");
        }

        @Test
        public void tituloVacioMuestraErrorSinCrearTarea() throws Exception {
                // GIVEN: un miembro de un equipo
                Long usuarioId = autenticarUsuario("ana@ua");
                Long equipoId = crearEquipoConMiembro(usuarioId);

                // WHEN: envía un título en blanco
                mockMvc.perform(post("/equipos/" + equipoId + "/tareas")
                                .param("titulo", "   "))
                                // THEN: vuelve a la página del equipo con el error
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/equipos/" + equipoId + "/usuarios"))
                                .andExpect(flash().attribute("error",
                                                "El título de la tarea no puede estar vacío"));

                // y no se crea ninguna tarea
                assertThat(tareaService.allTareasEquipo(equipoId, usuarioId)).isEmpty();
        }

        @Test
        public void noMiembroNoPuedeCrearTareaDeEquipo() throws Exception {
                // GIVEN: un equipo con un miembro y otro usuario logueado que no pertenece a él
                Long anaId = autenticarUsuario("ana@ua");
                Long equipoId = crearEquipoConMiembro(anaId);
                autenticarUsuario("extrano@ua");

                // WHEN / THEN: no puede crear tareas (403) y no se crea ninguna
                mockMvc.perform(post("/equipos/" + equipoId + "/tareas")
                                .param("titulo", "Intruso"))
                                .andExpect(status().isForbidden());

                assertThat(tareaService.allTareasEquipo(equipoId, anaId)).isEmpty();
        }

        @Test
        public void crearTareaEnEquipoInexistenteDevuelve404() throws Exception {
                // GIVEN: un usuario logueado
                autenticarUsuario("ana@ua");

                // WHEN / THEN: el equipo no existe
                mockMvc.perform(post("/equipos/999999/tareas")
                                .param("titulo", "Tarea"))
                                .andExpect(status().isNotFound());
        }

        @Test
        public void visitanteNoPuedeCrearTareaDeEquipo() throws Exception {
                // GIVEN: nadie logueado (el mock devuelve null)
                // WHEN / THEN: 401
                mockMvc.perform(post("/equipos/1/tareas")
                                .param("titulo", "Tarea"))
                                .andExpect(status().isUnauthorized());
        }

        @Test
        public void paginaDelEquipoMuestraLasTareasYElCreadorAlMiembro() throws Exception {
                // GIVEN: un miembro y una tarea de equipo creada por él
                Long usuarioId = autenticarUsuario("ana@ua");
                Long equipoId = crearEquipoConMiembro(usuarioId);
                tareaService.nuevaTareaEquipo(equipoId, usuarioId, "Preparar entrega");

                // WHEN / THEN: la página muestra la sección, el formulario, la tarea y su
                // creador
                mockMvc.perform(get("/equipos/" + equipoId + "/usuarios"))
                                .andExpect(status().isOk())
                                .andExpect(content().string(containsString("Tareas del equipo")))
                                .andExpect(content().string(containsString("name=\"titulo\"")))
                                .andExpect(content().string(containsString("Preparar entrega")))
                                .andExpect(content().string(containsString("Usuario ana@ua")));
        }

        @Test
        public void paginaDelEquipoNoMuestraLasTareasAUnNoMiembro() throws Exception {
                // GIVEN: un equipo con una tarea y un usuario logueado que no es miembro
                Long anaId = autenticarUsuario("ana@ua");
                Long equipoId = crearEquipoConMiembro(anaId);
                tareaService.nuevaTareaEquipo(equipoId, anaId, "Preparar entrega");
                autenticarUsuario("extrano@ua");

                // WHEN / THEN: ve la página, pero no la sección ni las tareas
                mockMvc.perform(get("/equipos/" + equipoId + "/usuarios"))
                                .andExpect(status().isOk())
                                .andExpect(content().string(not(containsString("Tareas del equipo"))))
                                .andExpect(content().string(not(containsString("Preparar entrega"))));
        }

        @Test
        public void paginaDelEquipoMuestraMensajeYError() throws Exception {
                // GIVEN: un miembro y mensajes flash de una redirección anterior
                Long usuarioId = autenticarUsuario("ana@ua");
                Long equipoId = crearEquipoConMiembro(usuarioId);

                // WHEN / THEN: la página los muestra
                mockMvc.perform(get("/equipos/" + equipoId + "/usuarios")
                                .flashAttr("mensaje", "Tarea creada correctamente")
                                .flashAttr("error", "El título de la tarea no puede estar vacío"))
                                .andExpect(content().string(containsString("Tarea creada correctamente")))
                                .andExpect(content().string(
                                                containsString("El título de la tarea no puede estar vacío")));
        }

        @Test
        public void miembroPuedeCompletarYReabrirTareaDeEquipo() throws Exception {
                // GIVEN: un miembro y una tarea de equipo
                Long usuarioId = autenticarUsuario("ana@ua");
                Long equipoId = crearEquipoConMiembro(usuarioId);
                Long tareaId = tareaService.nuevaTareaEquipo(equipoId, usuarioId, "Preparar entrega").getId();

                // WHEN: completa la tarea
                mockMvc.perform(post("/equipos/" + equipoId + "/tareas/" + tareaId + "/completar"))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/equipos/" + equipoId + "/usuarios"));

                assertThat(tareaService.findById(tareaId).isCompletada()).isTrue();

                // WHEN: reabre la tarea
                mockMvc.perform(post("/equipos/" + equipoId + "/tareas/" + tareaId + "/reabrir"))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/equipos/" + equipoId + "/usuarios"));

                assertThat(tareaService.findById(tareaId).isCompletada()).isFalse();
        }

        @Test
        public void miembroPuedeEditarTareaDeEquipo() throws Exception {
                // GIVEN: un miembro y una tarea de equipo
                Long usuarioId = autenticarUsuario("ana@ua");
                Long equipoId = crearEquipoConMiembro(usuarioId);
                Long tareaId = tareaService.nuevaTareaEquipo(equipoId, usuarioId, "Borrador").getId();

                // WHEN: envía el formulario de edición
                mockMvc.perform(post("/equipos/" + equipoId + "/tareas/" + tareaId + "/editar")
                                .param("titulo", "Título editado"))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/equipos/" + equipoId + "/usuarios"));

                assertThat(tareaService.findById(tareaId).getTitulo()).isEqualTo("Título editado");
        }

        @Test
        public void miembroPuedeBorrarTareaDeEquipo() throws Exception {
                // GIVEN: un miembro y una tarea de equipo
                Long usuarioId = autenticarUsuario("ana@ua");
                Long equipoId = crearEquipoConMiembro(usuarioId);
                Long tareaId = tareaService.nuevaTareaEquipo(equipoId, usuarioId, "Tarea a borrar").getId();

                // WHEN: borra la tarea
                mockMvc.perform(post("/equipos/" + equipoId + "/tareas/" + tareaId + "/borrar"))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/equipos/" + equipoId + "/usuarios"));

                TareaData borrada = tareaService.findById(tareaId);
                assertThat(borrada).isNotNull();
                assertThat(borrada.getFechaBorrado()).isNotNull();
        }

        @Test
        public void miembroPuedeAsignarYQuitarAsignacionDeTareaDeEquipo() throws Exception {
                // GIVEN: Ana y Luis en un equipo, con una tarea creada por Ana
                Long anaId = autenticarUsuario("ana@ua");
                Long equipoId = crearEquipoConMiembro(anaId);

                UsuarioData luis = new UsuarioData();
                luis.setEmail("luis@ua");
                luis.setPassword("123");
                luis.setNombre("Usuario luis@ua");
                luis = usuarioService.registrar(luis);
                equipoService.añadirUsuarioAEquipo(equipoId, luis.getId());

                Long tareaId = tareaService.nuevaTareaEquipo(equipoId, anaId, "Preparar demo").getId();

                // WHEN: Ana asigna la tarea a Luis
                mockMvc.perform(post("/equipos/" + equipoId + "/tareas/" + tareaId + "/asignar")
                                .param("asignadoId", String.valueOf(luis.getId())))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/equipos/" + equipoId + "/usuarios"))
                                .andExpect(flash().attribute("mensaje", "Asignación actualizada correctamente"));

                // THEN: queda asignada a Luis
                assertThat(tareaService.findById(tareaId).getAsignadoId()).isEqualTo(luis.getId());

                // WHEN: la deja sin asignar (parámetro vacío)
                mockMvc.perform(post("/equipos/" + equipoId + "/tareas/" + tareaId + "/asignar")
                                .param("asignadoId", ""))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/equipos/" + equipoId + "/usuarios"));

                // THEN: queda sin asignar
                assertThat(tareaService.findById(tareaId).getAsignadoId()).isNull();
        }

        @Test
        public void asignarTareaDeEquipoPorNoMiembroDevuelve403() throws Exception {
                // GIVEN: un equipo de Ana con una tarea, y un usuario ajeno logueado
                Long anaId = autenticarUsuario("ana@ua");
                Long equipoId = crearEquipoConMiembro(anaId);
                Long tareaId = tareaService.nuevaTareaEquipo(equipoId, anaId, "Preparar demo").getId();
                autenticarUsuario("extrano@ua");

                // WHEN / THEN: 403 Forbidden
                mockMvc.perform(post("/equipos/" + equipoId + "/tareas/" + tareaId + "/asignar")
                                .param("asignadoId", String.valueOf(anaId)))
                                .andExpect(status().isForbidden());
        }

        @Test
        public void asignarTareaInexistenteDevuelve404() throws Exception {
                // GIVEN: un miembro de equipo logueado
                Long anaId = autenticarUsuario("ana@ua");
                Long equipoId = crearEquipoConMiembro(anaId);

                // WHEN / THEN: 404 Not Found
                mockMvc.perform(post("/equipos/" + equipoId + "/tareas/999999/asignar")
                                .param("asignadoId", String.valueOf(anaId)))
                                .andExpect(status().isNotFound());
        }

        @Test
        public void paginaDelEquipoMuestraAsignadoYDesplegableAlMiembro() throws Exception {
                // GIVEN: Ana y Luis en un equipo, con una tarea asignada a Luis
                Long anaId = autenticarUsuario("ana@ua");
                Long equipoId = crearEquipoConMiembro(anaId);

                UsuarioData luis = new UsuarioData();
                luis.setEmail("luis@ua");
                luis.setPassword("123");
                luis.setNombre("Usuario luis@ua");
                luis = usuarioService.registrar(luis);
                equipoService.añadirUsuarioAEquipo(equipoId, luis.getId());

                Long tareaId = tareaService.nuevaTareaEquipo(equipoId, anaId, "Preparar demo").getId();
                tareaService.asignarTarea(equipoId, tareaId, anaId, luis.getId());

                // WHEN / THEN: se ve la tarea, el responsable y la opción "Sin asignar"
                mockMvc.perform(get("/equipos/" + equipoId + "/usuarios"))
                                .andExpect(status().isOk())
                                .andExpect(content().string(containsString("Preparar demo")))
                                .andExpect(content().string(containsString("Usuario luis@ua")))
                                .andExpect(content().string(containsString("Sin asignar")))
                                .andExpect(content().string(containsString("name=\"asignadoId\"")));
        }

        @Test
        public void asignadoPuedeCompletarReabrirYUsarMiDiaEnTareaAsignada() throws Exception {
                // GIVEN: Ana crea una tarea de equipo y la asigna a Luis; Luis inicia sesión
                Long anaId = autenticarUsuario("ana@ua");
                Long equipoId = crearEquipoConMiembro(anaId);

                UsuarioData luis = new UsuarioData();
                luis.setEmail("luis@ua");
                luis.setPassword("123");
                luis.setNombre("Usuario luis@ua");
                luis = usuarioService.registrar(luis);
                equipoService.añadirUsuarioAEquipo(equipoId, luis.getId());

                Long tareaId = tareaService.nuevaTareaEquipo(equipoId, anaId, "Preparar demo").getId();
                tareaService.asignarTarea(equipoId, tareaId, anaId, luis.getId());

                when(managerUserSession.usuarioLogeado()).thenReturn(luis.getId());

                // WHEN: Luis la añade a su Mi día
                mockMvc.perform(post("/tareas/" + tareaId + "/mi-dia/añadir"))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/usuarios/" + luis.getId() + "/mi-dia"));

                assertThat(tareaService.tareasMiDia(luis.getId()))
                                .extracting(TareaData::getId)
                                .containsExactly(tareaId);

                // WHEN: Luis la completa desde su lista personal
                mockMvc.perform(post("/tareas/" + tareaId + "/completar"))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/usuarios/" + luis.getId() + "/tareas"));

                assertThat(tareaService.findById(tareaId).isCompletada()).isTrue();

                // WHEN: Luis la reabre desde su lista personal
                mockMvc.perform(post("/tareas/" + tareaId + "/reabrir"))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl("/usuarios/" + luis.getId() + "/tareas"));

                assertThat(tareaService.findById(tareaId).isCompletada()).isFalse();

                mockMvc.perform(post("/tareas/" + tareaId + "/posponer/manana").param("origen", "mi-dia"))
                                .andExpect(redirectedUrl("/usuarios/" + luis.getId() + "/mi-dia"));
                assertThat(tareaService.tareasMiDia(luis.getId())).extracting(TareaData::getId).doesNotContain(tareaId);
                mockMvc.perform(get("/usuarios/" + luis.getId() + "/tareas"))
                                .andExpect(content().string(containsString("Programada para mañana")))
                                .andExpect(content().string(not(containsString("/tareas/" + tareaId + "/plazo"))));
                mockMvc.perform(post("/tareas/" + tareaId + "/plazo").param("confirmar", "si").param("fecha",
                                "2030-01-01"))
                                .andExpect(status().isForbidden());
        }

        @Test
        public void noAsignadoNoPuedeCompletarTareaDeEquipoDesdeVistaPersonal() throws Exception {
                // GIVEN: tarea de equipo creada por Ana y asignada a Luis; Ana intenta
                // completarla en ruta personal
                Long anaId = autenticarUsuario("ana@ua");
                Long equipoId = crearEquipoConMiembro(anaId);

                UsuarioData luis = new UsuarioData();
                luis.setEmail("luis@ua");
                luis.setPassword("123");
                luis.setNombre("Usuario luis@ua");
                luis = usuarioService.registrar(luis);
                equipoService.añadirUsuarioAEquipo(equipoId, luis.getId());

                Long tareaId = tareaService.nuevaTareaEquipo(equipoId, anaId, "Preparar demo").getId();
                tareaService.asignarTarea(equipoId, tareaId, anaId, luis.getId());

                // Ana sigue logueada (creadora, pero no asignada)
                mockMvc.perform(post("/tareas/" + tareaId + "/completar"))
                                .andExpect(status().isUnauthorized());
        }

        @Test
        public void vistasPersonalesMuestranEtiquetaDelEquipoYNoMuestranEditarNiBorrar() throws Exception {
                // GIVEN: una tarea del equipo "Proyecto P1" asignada a Luis, y una tarea
                // personal de Luis
                Long anaId = autenticarUsuario("ana@ua");
                Long equipoId = crearEquipoConMiembro(anaId);

                UsuarioData luis = new UsuarioData();
                luis.setEmail("luis@ua");
                luis.setPassword("123");
                luis.setNombre("Usuario luis@ua");
                luis = usuarioService.registrar(luis);
                equipoService.añadirUsuarioAEquipo(equipoId, luis.getId());

                Long tareaEquipoId = tareaService.nuevaTareaEquipo(equipoId, anaId, "Tarea compartida").getId();
                tareaService.asignarTarea(equipoId, tareaEquipoId, anaId, luis.getId());
                tareaService.añadirAMiDia(luis.getId(), tareaEquipoId);

                when(managerUserSession.usuarioLogeado()).thenReturn(luis.getId());

                // WHEN / THEN: en la lista de tareas aparece la etiqueta "Proyecto P1" y no el
                // enlace de editar
                mockMvc.perform(get("/usuarios/" + luis.getId() + "/tareas"))
                                .andExpect(status().isOk())
                                .andExpect(content().string(containsString("Tarea compartida")))
                                .andExpect(content().string(containsString("Proyecto P1")))
                                .andExpect(content()
                                                .string(not(containsString("/tareas/" + tareaEquipoId + "/editar"))));

                // WHEN / THEN: en MiDia también aparece la etiqueta "Proyecto P1"
                mockMvc.perform(get("/usuarios/" + luis.getId() + "/mi-dia"))
                                .andExpect(status().isOk())
                                .andExpect(content().string(containsString("Tarea compartida")))
                                .andExpect(content().string(containsString("Proyecto P1")));
        }

        //
        // HU026 · Papelera de tareas de equipo
        //

        @Test
        public void paginaDelEquipoMuestraAccesoYZonaDropDePapeleraAlMiembro() throws Exception {
                Long usuarioId = autenticarUsuario("ana@ua");
                Long equipoId = crearEquipoConMiembro(usuarioId);

                String html = mockMvc.perform(get("/equipos/" + equipoId + "/usuarios"))
                                .andExpect(status().isOk())
                                .andReturn().getResponse().getContentAsString();

                assertThat(html).contains(
                                "id=\"zona-papelera-equipo\"",
                                "href=\"/equipos/" + equipoId + "/papelera\"",
                                "zonaPapelera.addEventListener('drop'");
        }

        @Test
        public void papeleraEquipoMuestraSoloBorradasYPermiteRestaurarYEliminar() throws Exception {
                Long anaId = autenticarUsuario("ana@ua");
                Long equipoId = crearEquipoConMiembro(anaId);
                Long borradaId = tareaService.nuevaTareaEquipo(equipoId, anaId, "Tarea borrada equipo").getId();
                tareaService.nuevaTareaEquipo(equipoId, anaId, "Tarea activa equipo");
                tareaService.borraTarea(borradaId);

                String urlPapelera = "/equipos/" + equipoId + "/papelera";
                mockMvc.perform(get(urlPapelera))
                                .andExpect(status().isOk())
                                .andExpect(view().name("papeleraEquipo"))
                                .andExpect(content().string(containsString("Tarea borrada equipo")))
                                .andExpect(content().string(not(containsString("Tarea activa equipo"))))
                                .andExpect(content().string(containsString(
                                                "action=\"/equipos/" + equipoId + "/tareas/" + borradaId
                                                                + "/restaurar\"")))
                                .andExpect(content().string(containsString(
                                                "action=\"/equipos/" + equipoId + "/tareas/" + borradaId
                                                                + "/eliminar-definitivamente\"")));

                // Restaurar devuelve la tarea al equipo
                mockMvc.perform(post("/equipos/" + equipoId + "/tareas/" + borradaId + "/restaurar"))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl(urlPapelera));

                assertThat(tareaService.findById(borradaId).getFechaBorrado()).isNull();
                mockMvc.perform(get(urlPapelera))
                                .andExpect(content().string(containsString("La papelera del equipo está vacía.")));

                // Volver a borrar y eliminar definitivamente
                tareaService.borraTarea(borradaId);
                mockMvc.perform(post("/equipos/" + equipoId + "/tareas/" + borradaId + "/eliminar-definitivamente"))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl(urlPapelera));

                assertThat(tareaService.findById(borradaId)).isNull();
        }

        @Test
        public void vaciarPapeleraEquipoEliminaTodasLasTareasBorradasDelEquipo() throws Exception {
                Long anaId = autenticarUsuario("ana@ua");
                Long equipoId = crearEquipoConMiembro(anaId);
                Long borrada1Id = tareaService.nuevaTareaEquipo(equipoId, anaId, "Borrada 1").getId();
                Long borrada2Id = tareaService.nuevaTareaEquipo(equipoId, anaId, "Borrada 2").getId();
                tareaService.nuevaTareaEquipo(equipoId, anaId, "Activa equipo");
                tareaService.borraTarea(borrada1Id);
                tareaService.borraTarea(borrada2Id);

                String urlPapelera = "/equipos/" + equipoId + "/papelera";
                mockMvc.perform(post("/equipos/" + equipoId + "/papelera/vaciar"))
                                .andExpect(status().is3xxRedirection())
                                .andExpect(redirectedUrl(urlPapelera));

                assertThat(tareaService.tareasEnPapeleraEquipo(equipoId, anaId)).isEmpty();
                assertThat(tareaService.allTareasEquipo(equipoId, anaId))
                                .extracting(TareaData::getTitulo)
                                .containsExactly("Activa equipo");
        }

        @Test
        public void endpointsPapeleraEquipoProtegidosContraVisitantesYNoMiembros() throws Exception {
                Long anaId = autenticarUsuario("ana@ua");
                Long equipoId = crearEquipoConMiembro(anaId);
                Long tareaId = tareaService.nuevaTareaEquipo(equipoId, anaId, "Tarea protegida").getId();
                tareaService.borraTarea(tareaId);

                // Sin sesión -> 401 Unauthorized
                when(managerUserSession.usuarioLogeado()).thenReturn(null);
                mockMvc.perform(get("/equipos/" + equipoId + "/papelera")).andExpect(status().isUnauthorized());
                mockMvc.perform(post("/equipos/" + equipoId + "/tareas/" + tareaId + "/restaurar"))
                                .andExpect(status().isUnauthorized());
                mockMvc.perform(post("/equipos/" + equipoId + "/tareas/" + tareaId + "/eliminar-definitivamente"))
                                .andExpect(status().isUnauthorized());
                mockMvc.perform(post("/equipos/" + equipoId + "/papelera/vaciar")).andExpect(status().isUnauthorized());

                // Usuario logeado no miembro -> 403 Forbidden
                autenticarUsuario("intruso-equipo@ua");
                mockMvc.perform(get("/equipos/" + equipoId + "/papelera")).andExpect(status().isForbidden());
                mockMvc.perform(post("/equipos/" + equipoId + "/tareas/" + tareaId + "/restaurar"))
                                .andExpect(status().isForbidden());
                mockMvc.perform(post("/equipos/" + equipoId + "/tareas/" + tareaId + "/eliminar-definitivamente"))
                                .andExpect(status().isForbidden());
                mockMvc.perform(post("/equipos/" + equipoId + "/papelera/vaciar")).andExpect(status().isForbidden());

                // Miembro con tarea inexistente o de otro equipo -> 404 Not Found
                when(managerUserSession.usuarioLogeado()).thenReturn(anaId);
                mockMvc.perform(post("/equipos/" + equipoId + "/tareas/999999/restaurar"))
                                .andExpect(status().isNotFound());
                mockMvc.perform(post("/equipos/" + equipoId + "/tareas/999999/eliminar-definitivamente"))
                                .andExpect(status().isNotFound());
        }
}
