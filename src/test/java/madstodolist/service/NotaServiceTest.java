package madstodolist.service;

import madstodolist.dto.NotaData;
import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;

import static org.assertj.core.api.Assertions.assertThat;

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
}