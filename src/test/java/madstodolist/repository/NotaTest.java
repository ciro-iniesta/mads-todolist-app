package madstodolist.model;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

public class NotaTest {

    @Test
    public void crearNota() {
        Usuario autor = new Usuario("autor@test.com");
        Tarea tarea = new Tarea(autor, "Tarea de prueba");

        Nota nota = new Nota("Este es el texto de la nota", tarea, autor);

        assertThat(nota.getTexto()).isEqualTo("Este es el texto de la nota");
        assertThat(nota.getTarea()).isEqualTo(tarea);
        assertThat(nota.getAutor()).isEqualTo(autor);
    }
}