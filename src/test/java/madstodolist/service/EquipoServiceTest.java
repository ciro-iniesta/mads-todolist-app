package madstodolist.service;

import madstodolist.dto.EquipoData;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.assertj.core.api.Assertions.assertThat;
import java.util.List;

import madstodolist.dto.UsuarioData;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;
import madstodolist.dto.InvitacionEquipoData;

@SpringBootTest
@Sql(scripts = "/clean-db.sql")
public class    EquipoServiceTest {

        @Autowired
        EquipoService equipoService;

        @Autowired
        private UsuarioService usuarioService;

        @Autowired
        private JdbcTemplate jdbcTemplate;

        @Autowired
        private TareaService tareaService;

        @Test
        public void crearRecuperarEquipo() {
                // GIVEN / WHEN: creamos un equipo
                EquipoData equipo = equipoService.crearEquipo("Proyecto 1");

                // THEN: se ha generado su identificador
                assertThat(equipo.getId()).isNotNull();

                // WHEN: recuperamos el equipo
                EquipoData equipoBD = equipoService.recuperarEquipo(equipo.getId());

                // THEN: tiene el nombre correcto
                assertThat(equipoBD).isNotNull();
                assertThat(equipoBD.getNombre()).isEqualTo("Proyecto 1");
        }

        @Test
        public void crearEquipoConDescripcion() {
                // GIVEN: un nombre y una descripción
                // WHEN: creamos el equipo con descripción
                EquipoData equipo = equipoService.crearEquipo("Proyecto P1", "Equipo de desarrollo del proyecto");

                // THEN: la descripción queda guardada y se recupera
                assertThat(equipo.getId()).isNotNull();
                EquipoData equipoBD = equipoService.recuperarEquipo(equipo.getId());
                assertThat(equipoBD.getNombre()).isEqualTo("Proyecto P1");
                assertThat(equipoBD.getDescripcion()).isEqualTo("Equipo de desarrollo del proyecto");
        }

        @Test
        public void crearEquipoSinDescripcionDejaDescripcionVacia() {
                // GIVEN / WHEN: creamos el equipo sin descripción
                EquipoData equipo = equipoService.crearEquipo("Proyecto P2");

                // THEN: la descripción es null
                assertThat(equipo.getDescripcion()).isNull();
        }

        @Test
        public void crearEquipoRechazaDescripcionDemasiadoLarga() {
                // GIVEN: una descripción de 256 caracteres
                String descripcionLarga = new String(new char[256]).replace('\0', 'x');

                // WHEN / THEN: se rechaza con un mensaje que menciona la descripción
                EquipoServiceException ex = assertThrows(EquipoServiceException.class,
                                () -> equipoService.crearEquipo("Proyecto P1", descripcionLarga));
                assertThat(ex.getMessage()).contains("descripción");
        }

        @Test
        public void crearEquipoAceptaDescripcionDeLongitudMaxima() {
                // GIVEN: una descripción de exactamente 255 caracteres
                String descripcionLimite = new String(new char[255]).replace('\0', 'x');

                // WHEN: creamos el equipo
                EquipoData equipo = equipoService.crearEquipo("Proyecto P1", descripcionLimite);

                // THEN: se guarda completa
                assertThat(equipoService.recuperarEquipo(equipo.getId()).getDescripcion()).hasSize(255);
        }

        @Test
        public void listadoEquiposOrdenAlfabetico() {
                // GIVEN: dos equipos creados en orden inverso
                equipoService.crearEquipo("Proyecto BBB");
                equipoService.crearEquipo("Proyecto AAA");

                // WHEN: recuperamos el listado
                List<EquipoData> equipos = equipoService.findAllOrdenadoPorNombre();

                // THEN: aparecen ordenados alfabéticamente
                assertThat(equipos).hasSize(2);
                assertThat(equipos.get(0).getNombre()).isEqualTo("Proyecto AAA");
                assertThat(equipos.get(1).getNombre()).isEqualTo("Proyecto BBB");
        }

        @Test
        public void añadirUsuarioAEquipo() {
                // GIVEN: un usuario y un equipo en la base de datos
                UsuarioData usuario = new UsuarioData();
                usuario.setEmail("user@ua");
                usuario.setPassword("123");
                usuario = usuarioService.registrar(usuario);

                EquipoData equipo = equipoService.crearEquipo("Proyecto 1");

                // WHEN: añadimos el usuario al equipo
                equipoService.añadirUsuarioAEquipo(equipo.getId(), usuario.getId());

                // THEN: el usuario pertenece al equipo
                List<UsuarioData> usuarios = equipoService.usuariosEquipo(equipo.getId());

                assertThat(usuarios).hasSize(1);
                assertThat(usuarios.get(0).getEmail()).isEqualTo("user@ua");
        }

        @Test
        public void recuperarEquiposDeUsuario() {
                // GIVEN: un usuario y dos equipos
                UsuarioData usuario = new UsuarioData();
                usuario.setEmail("user@ua");
                usuario.setPassword("123");
                usuario = usuarioService.registrar(usuario);

                EquipoData equipo1 = equipoService.crearEquipo("Proyecto 1");
                EquipoData equipo2 = equipoService.crearEquipo("Proyecto 2");

                equipoService.añadirUsuarioAEquipo(equipo1.getId(), usuario.getId());
                equipoService.añadirUsuarioAEquipo(equipo2.getId(), usuario.getId());

                // WHEN: recuperamos todos los equipos del usuario
                List<EquipoData> equipos = equipoService.equiposUsuario(usuario.getId());

                // THEN: pertenece a los dos equipos
                assertThat(equipos).hasSize(2);
                assertThat(equipos.get(0).getNombre()).isEqualTo("Proyecto 1");
                assertThat(equipos.get(1).getNombre()).isEqualTo("Proyecto 2");
        }

        @Test
        public void comprobarExcepciones() {
                // Comprobamos las excepciones de los métodos del servicio
                assertThatThrownBy(() -> equipoService.recuperarEquipo(1L))
                                .isInstanceOf(EquipoServiceException.class);

                assertThatThrownBy(() -> equipoService.añadirUsuarioAEquipo(1L, 1L))
                                .isInstanceOf(EquipoServiceException.class);

                assertThatThrownBy(() -> equipoService.usuariosEquipo(1L))
                                .isInstanceOf(EquipoServiceException.class);

                assertThatThrownBy(() -> equipoService.equiposUsuario(1L))
                                .isInstanceOf(EquipoServiceException.class);

                // Creamos un equipo sin crear ningún usuario
                EquipoData equipo = equipoService.crearEquipo("Proyecto 1");

                assertThatThrownBy(() -> equipoService.añadirUsuarioAEquipo(equipo.getId(), 1L))
                                .isInstanceOf(EquipoServiceException.class);
        }

        @Test
        public void eliminarUsuarioDeEquipo() {
                // GIVEN: usuario perteneciente a un equipo
                UsuarioData usuario = new UsuarioData();
                usuario.setEmail("miembro@ua");
                usuario.setPassword("123");
                usuario = usuarioService.registrar(usuario);

                EquipoData equipo = equipoService.crearEquipo("Proyecto P3");

                equipoService.añadirUsuarioAEquipo(
                                equipo.getId(), usuario.getId());

                Long equipoId = equipo.getId();
                Long usuarioId = usuario.getId();

                assertThat(equipoService.usuariosEquipo(equipoId)).hasSize(1);
                assertThat(equipoService.equiposUsuario(usuarioId)).hasSize(1);

                // WHEN: abandonamos el equipo
                equipoService.eliminarUsuarioDeEquipo(equipoId, usuarioId);

                // THEN: desaparece de ambos lados de la relación
                assertThat(equipoService.usuariosEquipo(equipoId)).isEmpty();
                assertThat(equipoService.equiposUsuario(usuarioId)).isEmpty();
        }

        @Test
        public void impedirUsuarioDuplicadoEnEquipo() {
                // GIVEN: un usuario y un equipo existentes
                UsuarioData usuario = new UsuarioData();
                usuario.setEmail("duplicado@ua");
                usuario.setPassword("123");
                usuario = usuarioService.registrar(usuario);

                EquipoData equipo = equipoService.crearEquipo("Proyecto P3");

                Long usuarioId = usuario.getId();
                Long equipoId = equipo.getId();

                // El usuario se incorpora por primera vez
                equipoService.añadirUsuarioAEquipo(equipoId, usuarioId);

                assertThat(equipoService.usuariosEquipo(equipoId)).hasSize(1);

                // WHEN / THEN: intenta incorporarse por segunda vez
                assertThatThrownBy(() -> equipoService.añadirUsuarioAEquipo(equipoId, usuarioId))
                                .isInstanceOf(EquipoServiceException.class)
                                .hasMessageContaining("ya pertenece");

                // La relación continúa siendo válida y sin duplicados
                assertThat(equipoService.usuariosEquipo(equipoId)).hasSize(1);
                assertThat(equipoService.equiposUsuario(usuarioId)).hasSize(1);
        }

        @Test
        public void impedirAbandonarEquipoAjeno() {
                // GIVEN: un usuario y dos equipos
                UsuarioData usuario = new UsuarioData();
                usuario.setEmail("miembro-ajeno@ua");
                usuario.setPassword("123");
                usuario = usuarioService.registrar(usuario);

                EquipoData equipoPropio = equipoService.crearEquipo("Proyecto Propio");

                EquipoData equipoAjeno = equipoService.crearEquipo("Proyecto Ajeno");

                Long usuarioId = usuario.getId();
                Long equipoAjenoId = equipoAjeno.getId();

                // El usuario solo pertenece al primer equipo
                equipoService.añadirUsuarioAEquipo(
                                equipoPropio.getId(), usuarioId);

                // WHEN / THEN: intenta abandonar un equipo ajeno
                assertThatThrownBy(() -> equipoService.eliminarUsuarioDeEquipo(
                                equipoAjenoId, usuarioId))
                                .isInstanceOf(EquipoServiceException.class)
                                .hasMessageContaining("no pertenece");

                // Comprobamos que el equipo ajeno sigue vacío
                assertThat(equipoService.usuariosEquipo(equipoAjenoId))
                                .isEmpty();

                // Comprobamos que conserva su pertenencia original
                assertThat(equipoService.usuariosEquipo(equipoPropio.getId()))
                                .extracting(UsuarioData::getId)
                                .containsExactly(usuarioId);

                assertThat(equipoService.equiposUsuario(usuarioId))
                                .extracting(EquipoData::getId)
                                .containsExactly(equipoPropio.getId());
        }

        @Test
        public void impedirCrearEquipoSinNombre() {
                // Nombre completamente vacío
                assertThatThrownBy(() -> equipoService.crearEquipo(""))
                                .isInstanceOf(EquipoServiceException.class)
                                .hasMessageContaining("nombre");

                // Nombre formado únicamente por espacios
                assertThatThrownBy(() -> equipoService.crearEquipo("   "))
                                .isInstanceOf(EquipoServiceException.class)
                                .hasMessageContaining("nombre");

                // Nombre nulo
                assertThatThrownBy(() -> equipoService.crearEquipo(null))
                                .isInstanceOf(EquipoServiceException.class)
                                .hasMessageContaining("nombre");

                // Ninguno de los intentos debe crear un equipo
                assertThat(equipoService.findAllOrdenadoPorNombre())
                                .isEmpty();
        }

        @Test
        public void renombrarEquipoActualizaNombrePersistido() {
                // GIVEN: dos equipos existentes
                EquipoData equipo = equipoService.crearEquipo("Proyecto Zeta");
                equipoService.crearEquipo("Proyecto Beta");

                // WHEN: cambiamos el nombre del primero
                EquipoData actualizado = equipoService.renombrarEquipo(
                                equipo.getId(), "Proyecto Alfa");

                // THEN: conserva su identidad y cambia su nombre
                assertThat(actualizado.getId()).isEqualTo(equipo.getId());
                assertThat(actualizado.getNombre())
                                .isEqualTo("Proyecto Alfa");

                // El cambio se ha persistido
                assertThat(equipoService.recuperarEquipo(equipo.getId())
                                .getNombre())
                                .isEqualTo("Proyecto Alfa");

                // El listado sigue respetando el orden alfabético
                assertThat(equipoService.findAllOrdenadoPorNombre())
                                .extracting(EquipoData::getNombre)
                                .containsExactly("Proyecto Alfa", "Proyecto Beta");
        }

        @Test
        public void renombrarEquipoRechazaNombresInvalidos() {
                // GIVEN: un equipo existente
                EquipoData equipo = equipoService.crearEquipo("Proyecto Original");

                Long equipoId = equipo.getId();

                // Nombre vacío
                assertThatThrownBy(() -> equipoService.renombrarEquipo(equipoId, ""))
                                .isInstanceOf(EquipoServiceException.class)
                                .hasMessageContaining("nombre");

                // Solo espacios
                assertThatThrownBy(() -> equipoService.renombrarEquipo(equipoId, "   "))
                                .isInstanceOf(EquipoServiceException.class)
                                .hasMessageContaining("nombre");

                // Nombre nulo
                assertThatThrownBy(() -> equipoService.renombrarEquipo(equipoId, null))
                                .isInstanceOf(EquipoServiceException.class)
                                .hasMessageContaining("nombre");

                // El nombre original debe conservarse
                assertThat(equipoService.recuperarEquipo(equipoId).getNombre())
                                .isEqualTo("Proyecto Original");
        }

        @Test
        public void eliminarEquipoConUsuariosConservaRestoDeDatos() {

                // GIVEN: dos usuarios y dos equipos
                UsuarioData ana = new UsuarioData();
                ana.setEmail("ana-hu010@ua");
                ana.setPassword("123");
                ana = usuarioService.registrar(ana);

                UsuarioData luis = new UsuarioData();
                luis.setEmail("luis-hu010@ua");
                luis.setPassword("123");
                luis = usuarioService.registrar(luis);

                EquipoData equipoEliminar = equipoService.crearEquipo("Proyecto a eliminar");

                EquipoData equipoConservar = equipoService.crearEquipo("Proyecto a conservar");

                Long anaId = ana.getId();
                Long luisId = luis.getId();
                Long eliminarId = equipoEliminar.getId();
                Long conservarId = equipoConservar.getId();

                // Ana participa en los dos equipos.
                equipoService.añadirUsuarioAEquipo(eliminarId, anaId);
                equipoService.añadirUsuarioAEquipo(conservarId, anaId);

                // Luis solo participa en el equipo que eliminaremos.
                equipoService.añadirUsuarioAEquipo(eliminarId, luisId);

                assertThat(equipoService.usuariosEquipo(eliminarId))
                                .hasSize(2);

                // WHEN: eliminamos el primer equipo
                equipoService.eliminarEquipo(eliminarId);

                // THEN: el equipo eliminado ya no existe
                assertThatThrownBy(() -> equipoService.recuperarEquipo(eliminarId))
                                .isInstanceOf(EquipoServiceException.class)
                                .hasMessageContaining("no existe");

                // El otro equipo permanece intacto
                assertThat(equipoService.findAllOrdenadoPorNombre())
                                .extracting(EquipoData::getNombre)
                                .containsExactly("Proyecto a conservar");

                // Ana conserva su pertenencia al otro equipo
                assertThat(equipoService.equiposUsuario(anaId))
                                .extracting(EquipoData::getId)
                                .containsExactly(conservarId);

                // Luis ya no pertenece a ningún equipo
                assertThat(equipoService.equiposUsuario(luisId))
                                .isEmpty();

                // El otro equipo sigue teniendo a Ana
                assertThat(equipoService.usuariosEquipo(conservarId))
                                .extracting(UsuarioData::getId)
                                .containsExactly(anaId);

                // Ninguno de los dos usuarios ha sido eliminado
                assertThat(usuarioService.findById(anaId)).isNotNull();
                assertThat(usuarioService.findById(luisId)).isNotNull();

                // No quedan registros huérfanos en la tabla intermedia
                Integer relacionesRestantes = jdbcTemplate.queryForObject(
                                "SELECT COUNT(*) FROM equipo_usuario WHERE fk_equipo = ?",
                                Integer.class,
                                eliminarId);

                assertThat(relacionesRestantes).isZero();
        }

        @Test
        public void eliminarEquipoRechazaIdentificadoresInvalidos() {

                EquipoData equipo = equipoService.crearEquipo("Proyecto válido");

                assertThatThrownBy(() -> equipoService.eliminarEquipo(999999L))
                                .isInstanceOf(EquipoServiceException.class)
                                .hasMessageContaining("no existe");

                assertThatThrownBy(() -> equipoService.eliminarEquipo(null))
                                .isInstanceOf(EquipoServiceException.class)
                                .hasMessageContaining("identificador");

                assertThat(equipoService.recuperarEquipo(equipo.getId())
                                .getNombre())
                                .isEqualTo("Proyecto válido");
        }

        @Test
        public void eliminarEquipoConTareasEliminaLasTareasDelEquipoYConservaLasPersonales() {
                // GIVEN: un usuario miembro con una tarea personal y una tarea de equipo
                UsuarioData usuario = new UsuarioData();
                usuario.setEmail("ana@ua");
                usuario.setPassword("123");
                Long usuarioId = usuarioService.registrar(usuario).getId();

                Long equipoId = equipoService.crearEquipo("Proyecto P1").getId();
                equipoService.añadirUsuarioAEquipo(equipoId, usuarioId);
                tareaService.nuevaTareaUsuario(usuarioId, "Lavar coche");
                tareaService.nuevaTareaEquipo(equipoId, usuarioId, "Preparar entrega");

                // WHEN: se elimina el equipo
                equipoService.eliminarEquipo(equipoId);

                // THEN: la tarea del equipo desaparece y la personal se conserva
                Integer tareas = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM tareas", Integer.class);
                assertThat(tareas).isEqualTo(1);
                assertThat(tareaService.allTareasUsuario(usuarioId)).hasSize(1);
        }

        @Test
        public void crearEquipoConPropietarioYCapacidadMaxima() {
                // GIVEN
                UsuarioData creador = new UsuarioData();
                creador.setEmail("creador-equipo@ua");
                creador.setPassword("123");
                creador = usuarioService.registrar(creador);

                // WHEN
                EquipoData equipo = equipoService.crearEquipo(
                                "Equipo Con Límite", "Descripción", creador.getId(), 5);

                // THEN
                assertThat(equipo.getId()).isNotNull();
                assertThat(equipo.getPropietarioId()).isEqualTo(creador.getId());
                assertThat(equipo.getCapacidadMaxima()).isEqualTo(5);

                EquipoData equipoBD = equipoService.recuperarEquipo(equipo.getId());
                assertThat(equipoBD.getPropietarioId()).isEqualTo(creador.getId());
                assertThat(equipoBD.getCapacidadMaxima()).isEqualTo(5);
        }

        @Test
        public void crearEquipoRechazaCapacidadMaximaMenorQueDos() {
                // GIVEN:
                UsuarioData creador = new UsuarioData();
                creador.setEmail("creador-invalido@ua");
                creador.setPassword("123");
                creador = usuarioService.registrar(creador);

                Long creadorId = creador.getId();

                // WHEN / THEN: capacidad 1, 0 o negativa lanzan excepción
                assertThatThrownBy(() -> equipoService.crearEquipo("Equipo 1", null, creadorId, 1))
                                .isInstanceOf(EquipoServiceException.class)
                                .hasMessageContaining("capacidad");

                assertThatThrownBy(() -> equipoService.crearEquipo("Equipo 0", null, creadorId, 0))
                                .isInstanceOf(EquipoServiceException.class)
                                .hasMessageContaining("capacidad");

                assertThatThrownBy(() -> equipoService.crearEquipo("Equipo -3", null, creadorId, -3))
                                .isInstanceOf(EquipoServiceException.class)
                                .hasMessageContaining("capacidad");
        }

        @Test
        public void impedirUnirseAEquipoLlenoYLiberarPlazaAlAbandonar() {
                // GIVEN: tres usuarios y un equipo con capacidad máxima de 2
                UsuarioData u1 = new UsuarioData();
                u1.setEmail("u1-capacidad@ua");
                u1.setPassword("123");
                u1 = usuarioService.registrar(u1);

                UsuarioData u2 = new UsuarioData();
                u2.setEmail("u2-capacidad@ua");
                u2.setPassword("123");
                u2 = usuarioService.registrar(u2);

                UsuarioData u3 = new UsuarioData();
                u3.setEmail("u3-capacidad@ua");
                u3.setPassword("123");
                u3 = usuarioService.registrar(u3);

                EquipoData equipo = equipoService.crearEquipo(
                                "Equipo De Dos", null, u1.getId(), 2);

                // Llenamos el equipo con u1 y u2
                equipoService.añadirUsuarioAEquipo(equipo.getId(), u1.getId());
                equipoService.añadirUsuarioAEquipo(equipo.getId(), u2.getId());

                Long equipoId = equipo.getId();
                Long u3Id = u3.getId();

                // WHEN / THEN: u3 intenta unirse estando lleno y lanza excepción
                assertThatThrownBy(() -> equipoService.añadirUsuarioAEquipo(equipoId, u3Id))
                                .isInstanceOf(EquipoServiceException.class)
                                .hasMessageContaining("lleno");

                assertThat(equipoService.usuariosEquipo(equipoId)).hasSize(2);

                // WHEN: u1 abandona el equipo, liberando una plaza
                equipoService.eliminarUsuarioDeEquipo(equipoId, u1.getId());

                // THEN: u3 ya puede unirse correctamente
                equipoService.añadirUsuarioAEquipo(equipoId, u3Id);
                assertThat(equipoService.usuariosEquipo(equipoId))
                                .extracting(UsuarioData::getId)
                                .containsExactlyInAnyOrder(u2.getId(), u3Id);
        }

        @Test
        public void actualizarCapacidadMaximaValidaPermisosYLimites() {
                // GIVEN: un creador, un administrador, otro usuario y un equipo con 3 miembros
                UsuarioData creador = new UsuarioData();
                creador.setEmail("creador-edit@ua");
                creador.setPassword("123");
                creador = usuarioService.registrar(creador);

                UsuarioData admin = new UsuarioData();
                admin.setEmail("admin-edit@ua");
                admin.setPassword("123");
                admin.setAdministrador(true);
                admin = usuarioService.registrar(admin);

                UsuarioData intruso = new UsuarioData();
                intruso.setEmail("intruso-edit@ua");
                intruso.setPassword("123");
                intruso = usuarioService.registrar(intruso);

                EquipoData equipo = equipoService.crearEquipo(
                                "Equipo Editable", null, creador.getId(), 5);

                equipoService.añadirUsuarioAEquipo(equipo.getId(), creador.getId());
                equipoService.añadirUsuarioAEquipo(equipo.getId(), admin.getId());
                equipoService.añadirUsuarioAEquipo(equipo.getId(), intruso.getId());

                Long equipoId = equipo.getId();
                Long creadorId = creador.getId();
                Long adminId = admin.getId();
                Long intrusoId = intruso.getId();

                // WHEN / THEN: un usuario que no es propietario ni admin no puede editar
                assertThatThrownBy(() -> equipoService.actualizarCapacidadMaxima(equipoId, intrusoId, 4))
                                .isInstanceOf(EquipoServiceException.class)
                                .hasMessageContaining("permiso");

                // WHEN / THEN: no se puede poner capacidad menor que 2
                assertThatThrownBy(() -> equipoService.actualizarCapacidadMaxima(equipoId, creadorId, 1))
                                .isInstanceOf(EquipoServiceException.class)
                                .hasMessageContaining("capacidad");

                // WHEN / THEN: no se puede poner capacidad menor que los 3 miembros actuales
                assertThatThrownBy(() -> equipoService.actualizarCapacidadMaxima(equipoId, creadorId, 2))
                                .isInstanceOf(EquipoServiceException.class)
                                .hasMessageContaining("miembros");

                // WHEN: el propietario actualiza a 3 (igual al número actual de miembros)
                EquipoData actualizadoPropietario = equipoService.actualizarCapacidadMaxima(equipoId, creadorId, 3);
                assertThat(actualizadoPropietario.getCapacidadMaxima()).isEqualTo(3);

                // WHEN: el admin quita el límite (null)
                EquipoData actualizadoAdmin = equipoService.actualizarCapacidadMaxima(equipoId, adminId, null);
                assertThat(actualizadoAdmin.getCapacidadMaxima()).isNull();
        }

        @Test
        public void crearEquipoPrivadoGeneraCodigoInvitacionAlfanumerico() {
                // GIVEN: un usuario creador
                UsuarioData creador = new UsuarioData();
                creador.setEmail("creador-privado@ua");
                creador.setPassword("123");
                creador = usuarioService.registrar(creador);

                // WHEN: creamos un equipo privado y otro público
                EquipoData equipoPrivado = equipoService.crearEquipo(
                                "Equipo Privado", "Solo con invitación", creador.getId(), 4, true);
                EquipoData equipoPublico = equipoService.crearEquipo(
                                "Equipo Público", "Abierto", creador.getId(), 4, false);

                // THEN: el privado tiene flag true y código alfanumérico de 5 caracteres
                assertThat(equipoPrivado.isPrivado()).isTrue();
                assertThat(equipoPrivado.getCodigoInvitacion())
                                .isNotNull()
                                .hasSize(5)
                                .matches("[A-Z0-9]{5}");

                EquipoData equipoPrivadoBD = equipoService.recuperarEquipo(equipoPrivado.getId());
                assertThat(equipoPrivadoBD.isPrivado()).isTrue();
                assertThat(equipoPrivadoBD.getCodigoInvitacion())
                                .isEqualTo(equipoPrivado.getCodigoInvitacion());

                // Y el público tiene flag false y sin código de invitación
                assertThat(equipoPublico.isPrivado()).isFalse();
                assertThat(equipoPublico.getCodigoInvitacion()).isNull();
        }

        @Test
        public void unirseAEquipoPrivadoRequiereCodigoValidoYRespetaCapacidad() {
                // GIVEN: tres usuarios y un equipo privado con capacidad máxima de 2
                UsuarioData creador = new UsuarioData();
                creador.setEmail("creador-cod@ua");
                creador.setPassword("123");
                creador = usuarioService.registrar(creador);

                UsuarioData invitado1 = new UsuarioData();
                invitado1.setEmail("inv1-cod@ua");
                invitado1.setPassword("123");
                invitado1 = usuarioService.registrar(invitado1);

                UsuarioData invitado2 = new UsuarioData();
                invitado2.setEmail("inv2-cod@ua");
                invitado2.setPassword("123");
                invitado2 = usuarioService.registrar(invitado2);

                EquipoData equipoPrivado = equipoService.crearEquipo(
                                "Equipo Privado Cap 2", null, creador.getId(), 2, true);
                Long equipoId = equipoPrivado.getId();
                String codigoValido = equipoPrivado.getCodigoInvitacion();
                Long creadorId = creador.getId();
                Long inv1Id = invitado1.getId();
                Long inv2Id = invitado2.getId();

                // WHEN / THEN: intentar unirse directamente sin código falla
                assertThatThrownBy(() -> equipoService.añadirUsuarioAEquipo(equipoId, creadorId))
                                .isInstanceOf(EquipoServiceException.class)
                                .hasMessageContaining("privado");

                // WHEN / THEN: intentar unirse con código erróneo o vacío falla
                assertThatThrownBy(() -> equipoService.unirseAEquipoConCodigo(equipoId, creadorId, "00000"))
                                .isInstanceOf(EquipoServiceException.class)
                                .hasMessageContaining("código");

                assertThatThrownBy(() -> equipoService.unirseAEquipoConCodigo(equipoId, creadorId, ""))
                                .isInstanceOf(EquipoServiceException.class)
                                .hasMessageContaining("código");

                // WHEN: creador e invitado1 se unen con el código válido
                equipoService.unirseAEquipoConCodigo(equipoId, creadorId, codigoValido);
                equipoService.unirseAEquipoConCodigo(equipoId, inv1Id, codigoValido.toLowerCase());

                assertThat(equipoService.usuariosEquipo(equipoId))
                                .extracting(UsuarioData::getId)
                                .containsExactlyInAnyOrder(creadorId, inv1Id);

                // WHEN / THEN: invitado2 intenta unirse con código válido pero el equipo ya
                // está lleno
                assertThatThrownBy(() -> equipoService.unirseAEquipoConCodigo(equipoId, inv2Id, codigoValido))
                                .isInstanceOf(EquipoServiceException.class)
                                .hasMessageContaining("lleno");
        }

        @Test
        public void cambiarPrivacidadYRefrescarCodigoValidaPermisosEInvalidaCodigoAnterior() {
                // GIVEN: un propietario, un administrador, otro usuario y un equipo público
                UsuarioData propietario = new UsuarioData();
                propietario.setEmail("prop-priv@ua");
                propietario.setPassword("123");
                propietario = usuarioService.registrar(propietario);

                UsuarioData admin = new UsuarioData();
                admin.setEmail("admin-priv@ua");
                admin.setPassword("123");
                admin.setAdministrador(true);
                admin = usuarioService.registrar(admin);

                UsuarioData otro = new UsuarioData();
                otro.setEmail("otro-priv@ua");
                otro.setPassword("123");
                otro = usuarioService.registrar(otro);

                EquipoData equipo = equipoService.crearEquipo(
                                "Equipo Cambiable", null, propietario.getId(), null, false);
                Long equipoId = equipo.getId();
                Long propId = propietario.getId();
                Long adminId = admin.getId();
                Long otroId = otro.getId();

                // WHEN / THEN: otro usuario no puede cambiar privacidad ni regenerar código
                assertThatThrownBy(() -> equipoService.actualizarPrivacidadEquipo(equipoId, otroId, true))
                                .isInstanceOf(EquipoServiceException.class)
                                .hasMessageContaining("permiso");

                // WHEN: el propietario lo convierte a privado -> genera código de 5 caracteres
                EquipoData privado = equipoService.actualizarPrivacidadEquipo(equipoId, propId, true);
                assertThat(privado.isPrivado()).isTrue();
                String primerCodigo = privado.getCodigoInvitacion();
                assertThat(primerCodigo).isNotNull().hasSize(5).matches("[A-Z0-9]{5}");

                // WHEN / THEN: otro usuario (ni propietario ni admin) no puede refrescar el
                // código
                assertThatThrownBy(() -> equipoService.regenerarCodigoInvitacion(equipoId, otroId))
                                .isInstanceOf(EquipoServiceException.class)
                                .hasMessageContaining("permiso");

                // WHEN: el propietario refresca el código -> cambia y el anterior deja de
                // servir
                EquipoData refrescadoProp = equipoService.regenerarCodigoInvitacion(equipoId, propId);
                String segundoCodigo = refrescadoProp.getCodigoInvitacion();
                assertThat(segundoCodigo)
                                .isNotNull()
                                .hasSize(5)
                                .matches("[A-Z0-9]{5}")
                                .isNotEqualTo(primerCodigo);

                // WHEN: el administrador también puede refrescar el código -> vuelve a cambiar
                EquipoData refrescadoAdmin = equipoService.regenerarCodigoInvitacion(equipoId, adminId);
                String tercerCodigo = refrescadoAdmin.getCodigoInvitacion();
                assertThat(tercerCodigo)
                                .isNotNull()
                                .hasSize(5)
                                .matches("[A-Z0-9]{5}")
                                .isNotEqualTo(segundoCodigo);

                assertThatThrownBy(() -> equipoService.unirseAEquipoConCodigo(equipoId, otroId, segundoCodigo))
                                .isInstanceOf(EquipoServiceException.class)
                                .hasMessageContaining("código");

                equipoService.unirseAEquipoConCodigo(equipoId, otroId, tercerCodigo);
                assertThat(equipoService.usuariosEquipo(equipoId))
                                .extracting(UsuarioData::getId)
                                .containsExactly(otroId);

                // WHEN: el administrador lo vuelve a poner público -> privado=false y
                // código=null
                EquipoData publicoDeNuevo = equipoService.actualizarPrivacidadEquipo(equipoId, adminId, false);
                assertThat(publicoDeNuevo.isPrivado()).isFalse();
                assertThat(publicoDeNuevo.getCodigoInvitacion()).isNull();
        }

        @Test
        public void invitarUsuarioAEquipoApareceEnSuBuzon() {
                // GIVEN: un miembro de un equipo y otro usuario registrado
                UsuarioData miembro = new UsuarioData();
                miembro.setEmail("miembro-inv@ua");
                miembro.setPassword("123");
                miembro.setNombre("Carlos");
                miembro = usuarioService.registrar(miembro);

                UsuarioData invitado = new UsuarioData();
                invitado.setEmail("invitado-inv@ua");
                invitado.setPassword("123");
                invitado.setNombre("Laura");
                invitado = usuarioService.registrar(invitado);

                EquipoData equipo = equipoService.crearEquipo("Equipo MADS");
                equipoService.añadirUsuarioAEquipo(equipo.getId(), miembro.getId());

                // WHEN: el miembro invita al usuario por su email
                InvitacionEquipoData invitacion = equipoService.invitarUsuarioAEquipo(
                                equipo.getId(), miembro.getId(), "invitado-inv@ua");

                // THEN: la invitación se guarda y aparece en el buzón y contador del invitado
                assertThat(invitacion.getId()).isNotNull();
                assertThat(invitacion.getEquipoId()).isEqualTo(equipo.getId());
                assertThat(invitacion.getEquipoNombre()).isEqualTo("Equipo MADS");
                assertThat(invitacion.getEmisorNombre()).isEqualTo("Carlos");
                assertThat(invitacion.getFechaCreacion()).isBeforeOrEqualTo(LocalDateTime.now());

                List<InvitacionEquipoData> buzon = equipoService.invitacionesPendientesUsuario(invitado.getId());
                assertThat(buzon).hasSize(1);
                assertThat(buzon.get(0).getId()).isEqualTo(invitacion.getId());
                assertThat(equipoService.contarInvitacionesPendientes(invitado.getId())).isEqualTo(1L);
        }

        @Test
        public void invitarUsuarioAEquipoValidaPermisosYDuplicados() {
                // GIVEN: un miembro, un ajeno y un invitado
                UsuarioData miembro = new UsuarioData();
                miembro.setEmail("miembro-val@ua");
                miembro.setPassword("123");
                miembro = usuarioService.registrar(miembro);

                UsuarioData ajeno = new UsuarioData();
                ajeno.setEmail("ajeno-val@ua");
                ajeno.setPassword("123");
                ajeno = usuarioService.registrar(ajeno);

                UsuarioData invitado = new UsuarioData();
                invitado.setEmail("invitado-val@ua");
                invitado.setPassword("123");
                invitado = usuarioService.registrar(invitado);

                EquipoData equipo = equipoService.crearEquipo("Equipo Validaciones");
                equipoService.añadirUsuarioAEquipo(equipo.getId(), miembro.getId());

                Long equipoId = equipo.getId();
                Long miembroId = miembro.getId();
                Long ajenoId = ajeno.getId();

                // WHEN / THEN: alguien que no es miembro no puede invitar
                assertThatThrownBy(() -> equipoService.invitarUsuarioAEquipo(equipoId, ajenoId, "invitado-val@ua"))
                                .isInstanceOf(EquipoServiceException.class)
                                .hasMessageContaining("miembro");

                // WHEN / THEN: no se puede invitar a quien ya es miembro
                assertThatThrownBy(() -> equipoService.invitarUsuarioAEquipo(equipoId, miembroId, "miembro-val@ua"))
                                .isInstanceOf(EquipoServiceException.class)
                                .hasMessageContaining("pertenece");

                // WHEN / THEN: no se puede invitar dos veces al mismo usuario pendiente
                equipoService.invitarUsuarioAEquipo(equipoId, miembroId, "invitado-val@ua");
                assertThatThrownBy(() -> equipoService.invitarUsuarioAEquipo(equipoId, miembroId, "invitado-val@ua"))
                                .isInstanceOf(EquipoServiceException.class)
                                .hasMessageContaining("pendiente");
        }

        @Test
        public void aceptarInvitacionUneAlUsuarioAEquipoPrivadoYEliminaInvitacion() {
                // GIVEN: un equipo privado, un miembro y un invitado con invitación pendiente
                UsuarioData miembro = new UsuarioData();
                miembro.setEmail("miembro-acep@ua");
                miembro.setPassword("123");
                miembro = usuarioService.registrar(miembro);

                UsuarioData invitado = new UsuarioData();
                invitado.setEmail("invitado-acep@ua");
                invitado.setPassword("123");
                invitado = usuarioService.registrar(invitado);

                EquipoData equipoPrivado = equipoService.crearEquipo(
                                "Privado Invitación", null, miembro.getId(), 5, true);
                equipoService.unirseAEquipoConCodigo(
                                equipoPrivado.getId(), miembro.getId(), equipoPrivado.getCodigoInvitacion());

                InvitacionEquipoData invitacion = equipoService.invitarUsuarioAEquipo(
                                equipoPrivado.getId(), miembro.getId(), "invitado-acep@ua");

                // WHEN: el invitado acepta la invitación
                equipoService.aceptarInvitacion(invitacion.getId(), invitado.getId());

                // THEN: pasa a ser miembro del equipo privado y desaparece del buzón
                assertThat(equipoService.usuariosEquipo(equipoPrivado.getId()))
                                .extracting(UsuarioData::getId)
                                .containsExactlyInAnyOrder(miembro.getId(), invitado.getId());
                assertThat(equipoService.invitacionesPendientesUsuario(invitado.getId())).isEmpty();
                assertThat(equipoService.contarInvitacionesPendientes(invitado.getId())).isZero();
        }

        @Test
        public void rechazarInvitacionEliminaDelBuzonSinUnirAlEquipo() {
                // GIVEN: un equipo, un miembro y un invitado con invitación pendiente
                UsuarioData miembro = new UsuarioData();
                miembro.setEmail("miembro-rech@ua");
                miembro.setPassword("123");
                miembro = usuarioService.registrar(miembro);

                UsuarioData invitado = new UsuarioData();
                invitado.setEmail("invitado-rech@ua");
                invitado.setPassword("123");
                invitado = usuarioService.registrar(invitado);

                EquipoData equipo = equipoService.crearEquipo("Equipo Rechazo");
                equipoService.añadirUsuarioAEquipo(equipo.getId(), miembro.getId());

                InvitacionEquipoData invitacion = equipoService.invitarUsuarioAEquipo(
                                equipo.getId(), miembro.getId(), "invitado-rech@ua");

                // WHEN: el invitado rechaza la invitación
                equipoService.rechazarInvitacion(invitacion.getId(), invitado.getId());

                // THEN: la invitación desaparece y el usuario sigue sin pertenecer al equipo
                assertThat(equipoService.usuariosEquipo(equipo.getId()))
                                .extracting(UsuarioData::getId)
                                .containsExactly(miembro.getId());
                assertThat(equipoService.invitacionesPendientesUsuario(invitado.getId())).isEmpty();
                assertThat(equipoService.contarInvitacionesPendientes(invitado.getId())).isZero();
        }

        @Test
        public void soloElDestinatarioPuedeAceptarORechazarInvitacion() {
                // GIVEN: un equipo, un miembro con invitación enviada y otro usuario ajeno
                UsuarioData miembro = new UsuarioData();
                miembro.setEmail("miembro-dest@ua");
                miembro.setPassword("123");
                miembro = usuarioService.registrar(miembro);

                UsuarioData invitado = new UsuarioData();
                invitado.setEmail("invitado-dest@ua");
                invitado.setPassword("123");
                invitado = usuarioService.registrar(invitado);

                EquipoData equipo = equipoService.crearEquipo("Equipo Destinatario");
                equipoService.añadirUsuarioAEquipo(equipo.getId(), miembro.getId());

                InvitacionEquipoData invitacion = equipoService.invitarUsuarioAEquipo(
                                equipo.getId(), miembro.getId(), "invitado-dest@ua");

                Long invitacionId = invitacion.getId();
                Long miembroId = miembro.getId();

                // WHEN / THEN: otro usuario distinto al destinatario no puede aceptar ni
                // rechazar
                assertThatThrownBy(() -> equipoService.aceptarInvitacion(invitacionId, miembroId))
                                .isInstanceOf(EquipoServiceException.class)
                                .hasMessageContaining("destinatario");
                assertThatThrownBy(() -> equipoService.rechazarInvitacion(invitacionId, miembroId))
                                .isInstanceOf(EquipoServiceException.class)
                                .hasMessageContaining("destinatario");
        }

        @Test
        public void aceptarInvitacionEnEquipoLlenoLanzaExcepcionYNoUneAlUsuario() {
                // GIVEN: un equipo de capacidad 2 con 1 miembro e invitación enviada, que luego
                // se llena
                UsuarioData u1 = new UsuarioData();
                u1.setEmail("u1-lleno@ua");
                u1.setPassword("123");
                u1 = usuarioService.registrar(u1);

                UsuarioData u2 = new UsuarioData();
                u2.setEmail("u2-lleno@ua");
                u2.setPassword("123");
                u2 = usuarioService.registrar(u2);

                UsuarioData invitado = new UsuarioData();
                invitado.setEmail("inv-lleno@ua");
                invitado.setPassword("123");
                invitado = usuarioService.registrar(invitado);

                EquipoData equipo = equipoService.crearEquipo("Equipo Lleno", null, u1.getId(), 2);
                equipoService.añadirUsuarioAEquipo(equipo.getId(), u1.getId());

                InvitacionEquipoData invitacion = equipoService.invitarUsuarioAEquipo(
                                equipo.getId(), u1.getId(), "inv-lleno@ua");

                equipoService.añadirUsuarioAEquipo(equipo.getId(), u2.getId());

                Long invitacionId = invitacion.getId();
                Long invitadoId = invitado.getId();

                // WHEN / THEN: al aceptar con el equipo lleno lanza excepción y sigue fuera
                assertThatThrownBy(() -> equipoService.aceptarInvitacion(invitacionId, invitadoId))
                                .isInstanceOf(EquipoServiceException.class)
                                .hasMessageContaining("lleno");
                assertThat(equipoService.usuariosEquipo(equipo.getId()))
                                .extracting(UsuarioData::getId)
                                .doesNotContain(invitadoId);
        }

        @Test
        public void modificarDescripcionEquipoActualizaDescripcionPersistida() {
                // GIVEN: un equipo con una descripción inicial
                EquipoData equipo = equipoService.crearEquipo("Equipo", "Descripción antigua");

                // WHEN: se modifica la descripción
                EquipoData modificado = equipoService.modificarDescripcionEquipo(equipo.getId(), "Descripción nueva");

                // THEN: se devuelve y se persiste la nueva
                assertThat(modificado.getDescripcion()).isEqualTo("Descripción nueva");
                // recupera el equipo con el mismo método que usa el test de renombrar
                assertThat(equipoService.recuperarEquipo(equipo.getId()).getDescripcion()).isEqualTo("Descripción nueva");
        }

        @Test
        public void modificarDescripcionEnBlancoDejaElEquipoSinDescripcion() {
                // GIVEN: un equipo con descripción
                EquipoData equipo = equipoService.crearEquipo("Equipo", "Algo");

                // WHEN: se modifica con una descripción en blanco
                EquipoData modificado = equipoService.modificarDescripcionEquipo(equipo.getId(), "   ");

                // THEN: se guarda como vacía (null) y se persiste
                assertThat(modificado.getDescripcion()).isNull();
                assertThat(equipoService.recuperarEquipo(equipo.getId()).getDescripcion()).isNull();
        }

        @Test
        public void modificarDescripcionRechazaEquipoInexistente() {
                // GIVEN / WHEN / THEN: un equipo que no existe se rechaza
                assertThatThrownBy(() -> equipoService.modificarDescripcionEquipo(999999L, "Nueva"))
                        .isInstanceOf(EquipoServiceException.class)
                        .hasMessageContaining("no existe");
        }

        @Test
        public void modificarDescripcionRechazaMasDe255Caracteres() {
                // GIVEN: un equipo y una descripción de 256 caracteres
                EquipoData equipo = equipoService.crearEquipo("Equipo", "Corta");
                String larga = new String(new char[256]).replace('\0', 'x');

                // WHEN / THEN: se rechaza y se conserva la descripción anterior
                assertThatThrownBy(() -> equipoService.modificarDescripcionEquipo(equipo.getId(), larga))
                        .isInstanceOf(EquipoServiceException.class)
                        .hasMessageContaining("descripción");
                assertThat(equipoService.recuperarEquipo(equipo.getId()).getDescripcion()).isEqualTo("Corta");
        }

        @Test
        public void modificarDescripcionAceptaExactamente255Caracteres() {
                // GIVEN: un equipo y una descripción de justo 255 caracteres
                EquipoData equipo = equipoService.crearEquipo("Equipo", "Corta");
                String limite = new String(new char[255]).replace('\0', 'x');

                // WHEN
                EquipoData modificado = equipoService.modificarDescripcionEquipo(equipo.getId(), limite);

                // THEN: se acepta
                assertThat(modificado.getDescripcion()).hasSize(255);
        }
}

