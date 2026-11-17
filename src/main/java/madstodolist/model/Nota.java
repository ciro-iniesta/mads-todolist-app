package madstodolist.model;

import javax.persistence.*;
import javax.validation.constraints.NotNull;
import java.io.Serializable;
import java.util.Objects;

@Entity
@Table(name = "notas")
public class Nota implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @Column(length = 500)
    private String texto;

    @NotNull
    @ManyToOne
    @JoinColumn(name = "tarea_id")
    private Tarea tarea;

    @NotNull
    @ManyToOne
    @JoinColumn(name = "usuario_id")
    private Usuario autor;

    public Nota() {
    }

    public Nota(String texto, Tarea tarea, Usuario autor) {
        this.texto = texto;
        this.tarea = tarea;
        this.autor = autor;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTexto() {
        return texto;
    }

    public void setTexto(String texto) {
        this.texto = texto;
    }

    public Tarea getTarea() {
        return tarea;
    }

    public void setTarea(Tarea tarea) {
        this.tarea = tarea;
    }

    public Usuario getAutor() {
        return autor;
    }

    public void setAutor(Usuario autor) {
        this.autor = autor;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o)
            return true;
        if (o == null || getClass() != o.getClass())
            return false;
        Nota nota = (Nota) o;
        if (id != null && nota.id != null)
            return Objects.equals(id, nota.id);
        return texto.equals(nota.texto) &&
                tarea.equals(nota.tarea) &&
                autor.equals(nota.autor);
    }

    @Override
    public int hashCode() {
        return Objects.hash(texto, tarea, autor);
    }
}