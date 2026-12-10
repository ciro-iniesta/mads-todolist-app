package madstodolist.repository;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

import madstodolist.model.Nota;
import madstodolist.model.Tarea;
import madstodolist.model.Usuario;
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

    @Test
    public void tareaTieneMultiplesNotas() {
        Usuario autor = new Usuario("autor@test.com");
        Tarea tarea = new Tarea(autor, "Tarea principal");

        Nota nota1 = new Nota("Primera nota", tarea, autor);
        Nota nota2 = new Nota("Segunda nota", tarea, autor);

        tarea.addNota(nota1);
        tarea.addNota(nota2);

        assertThat(tarea.getNotas()).hasSize(2);
        assertThat(tarea.getNotas()).containsExactlyInAnyOrder(nota1, nota2);
    }
}