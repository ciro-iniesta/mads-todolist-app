package madstodolist.service;

import madstodolist.dto.NotaData;
import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;

import static org.assertj.core.api.Assertions.assertThat;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Sql(scripts = "/clean-db.sql")
public class NotaServiceTest {

    @Autowired
    UsuarioService usuarioService;
    @Autowired
    TareaService tareaService;

    @Autowired
    NotaService notaService;

    @Test
    public void testNuevaNotaEnTarea() {
        // GIVEN
        // Un usuario y una tarea en la BD
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("testnotas@ua");
        usuario.setPassword("123");
        UsuarioData usuarioNuevo = usuarioService.registrar(usuario);

        TareaData tarea = tareaService.nuevaTareaUsuario(usuarioNuevo.getId(), "Tarea para notas");

        // WHEN
        // Creamos una nueva nota asociada a la tarea y escrita por el usuario
        NotaData nuevaNota = notaService.nuevaNota(tarea.getId(), usuarioNuevo.getId(), "Revisar esto mañana");

        // THEN
        // La nota devuelta tiene los datos correctos y un ID asignado por la BD
        assertThat(nuevaNota.getId()).isNotNull();
        assertThat(nuevaNota.getTexto()).isEqualTo("Revisar esto mañana");
        assertThat(nuevaNota.getTareaId()).isEqualTo(tarea.getId());
        assertThat(nuevaNota.getAutorId()).isEqualTo(usuarioNuevo.getId());
    }

    @Test
    public void testModificarNotaAutorizacion() {
        // GIVEN: Creamos autor, intruso y administrador sin reasignar variables
        UsuarioData autorBase = new UsuarioData();
        autorBase.setEmail("autor_mod@ua");
        autorBase.setPassword("123");
        UsuarioData autor = usuarioService.registrar(autorBase);

        UsuarioData intrusoBase = new UsuarioData();
        intrusoBase.setEmail("intruso@ua");
        intrusoBase.setPassword("123");
        UsuarioData intruso = usuarioService.registrar(intrusoBase);

        UsuarioData adminBase = new UsuarioData();
        adminBase.setEmail("admin_mod@ua");
        adminBase.setPassword("123");
        adminBase.setAdministrador(true);
        UsuarioData admin = usuarioService.registrar(adminBase);

        // Creamos la tarea y la nota original
        TareaData tarea = tareaService.nuevaTareaUsuario(autor.getId(), "Tarea para modificar");
        NotaData nota = notaService.nuevaNota(tarea.getId(), autor.getId(), "Texto original");

        // WHEN: El autor modifica su propia nota (ÉXITO)
        NotaData notaModificada = notaService.modificarNota(nota.getId(), autor.getId(), "Texto editado");

        // THEN
        assertThat(notaModificada.getTexto()).isEqualTo("Texto editado");

        // WHEN / THEN: El intruso intenta modificar la nota y lanza excepción
        assertThatThrownBy(() -> {
            notaService.modificarNota(nota.getId(), intruso.getId(), "Hack");
        }).isInstanceOf(NotaServiceException.class).hasMessageContaining("no autorizado");

        // WHEN: El admin modifica la nota del autor (ÉXITO)
        NotaData notaAdmin = notaService.modificarNota(nota.getId(), admin.getId(), "Editado por admin");

        // THEN
        assertThat(notaAdmin.getTexto()).isEqualTo("Editado por admin");
    }

    @Test
    public void testBorrarNotaAutorizacion() {
        // GIVEN: Creamos autor, intruso y administrador
        UsuarioData autorBase = new UsuarioData();
        autorBase.setEmail("autor_borrado@ua");
        autorBase.setPassword("123");
        UsuarioData autor = usuarioService.registrar(autorBase);

        UsuarioData intrusoBase = new UsuarioData();
        intrusoBase.setEmail("intruso_borrado@ua");
        intrusoBase.setPassword("123");
        UsuarioData intruso = usuarioService.registrar(intrusoBase);

        UsuarioData adminBase = new UsuarioData();
        adminBase.setEmail("admin_borrado@ua");
        adminBase.setPassword("123");
        adminBase.setAdministrador(true);
        UsuarioData admin = usuarioService.registrar(adminBase);

        TareaData tarea = tareaService.nuevaTareaUsuario(autor.getId(), "Tarea para borrar notas");
        NotaData nota1 = notaService.nuevaNota(tarea.getId(), autor.getId(), "Nota a borrar por autor");
        NotaData nota2 = notaService.nuevaNota(tarea.getId(), autor.getId(), "Nota a borrar por admin");

        // WHEN / THEN: El intruso intenta borrar y lanza excepción
        assertThatThrownBy(() -> {
            notaService.borrarNota(nota1.getId(), intruso.getId());
        }).isInstanceOf(NotaServiceException.class).hasMessageContaining("no autorizado");

        // WHEN: El autor borra su propia nota (ÉXITO)
        notaService.borrarNota(nota1.getId(), autor.getId());

        // THEN: La nota ya no existe en la base de datos
        NotaData notaBorrada = notaService.findById(nota1.getId());
        assertThat(notaBorrada).isNull();

        // WHEN: El admin borra la otra nota del autor (ÉXITO)
        notaService.borrarNota(nota2.getId(), admin.getId());

        // THEN: La nota 2 ya no existe
        NotaData notaBorrada2 = notaService.findById(nota2.getId());
        assertThat(notaBorrada2).isNull();
    }
}