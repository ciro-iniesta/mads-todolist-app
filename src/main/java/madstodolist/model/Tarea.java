package madstodolist.model;

import javax.persistence.*;
import javax.validation.constraints.NotNull;
import java.io.Serializable;
import java.util.Objects;
import java.util.Set;
import java.util.HashSet;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "tareas")
public class Tarea implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @NotNull
    private String titulo;

    @NotNull
    // Relación muchos-a-uno entre tareas y usuario
    @ManyToOne
    // Nombre de la columna en la BD que guarda físicamente
    // el ID del usuario con el que está asociado una tarea
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    // Equipo al que pertenece la tarea. Si es null, la tarea es personal.
    @ManyToOne
    @JoinColumn(name = "equipo_id")
    private Equipo equipo;

    // Miembro responsable de la tarea de equipo. null = sin asignar.
    @ManyToOne
    @JoinColumn(name = "asignado_id")
    private Usuario asignado;

    // 025 · Estado del tablero Kanban. Sustituye al antiguo boolean "completada":
    // isCompletada() y setCompletada() se mantienen y se calculan a partir del
    // estado,
    // así el código existente (completar, reabrir, Mi día...) sigue funcionando
    // igual.
    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private EstadoTarea estado = EstadoTarea.PENDIENTE;

    @Column(name = "fecha_limite")
    private LocalDate fechaLimite; // Opcional: null si la tarea no tiene fecha límite

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Prioridad prioridad = Prioridad.MEDIA;

    @OneToMany(mappedBy = "tarea", cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<Nota> notas = new HashSet<>();

    private LocalDate fechaMiDia; // Nueva propiedad para indicar si la tarea está marcada como "MiDia"

    private Integer posicion;

    @Column(name = "fecha_borrado")
    private LocalDateTime fechaBorrado;

    // 033 · Estadísticas: cuándo y quién completó la tarea.
    // Solo tienen valor mientras la tarea está HECHA (ver setEstado).
    @Column(name = "fecha_completada")
    private LocalDate fechaCompletada;

    // En una tarea de equipo puede completarla cualquier miembro,
    // no tiene por qué ser quien la creó (el "usuario" de la tarea).
    @ManyToOne
    @JoinColumn(name = "completada_por")
    private Usuario completadaPor;

    // Constructor vacío necesario para JPA/Hibernate.
    // No debe usarse desde la aplicación.
    public Tarea() {
    }

    // Al crear una tarea la asociamos automáticamente a un usuario
    public Tarea(Usuario usuario, String titulo) {
        this.titulo = titulo;
        setUsuario(usuario); // Esto añadirá la tarea a la lista de tareas del usuario
    }

    // Getters y setters básicos

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTitulo() {
        return titulo;
    }

    public void setTitulo(String titulo) {
        this.titulo = titulo;
    }

    // Getters y setters de la relación muchos-a-uno con Usuario

    public Usuario getUsuario() {
        return usuario;
    }

    // Método para establecer la relación con el usuario

    public void setUsuario(Usuario usuario) {
        // Comprueba si el usuario ya está establecido
        if (this.usuario != usuario) {
            this.usuario = usuario;
            // Añade la tarea a la lista de tareas del usuario
            usuario.addTarea(this);
        }
    }

    public Equipo getEquipo() {
        return equipo;
    }

    public void setEquipo(Equipo equipo) {
        this.equipo = equipo;
    }

    public Usuario getAsignado() {
        return asignado;
    }

    public void setAsignado(Usuario asignado) {
        this.asignado = asignado;
    }

    public EstadoTarea getEstado() {
        return estado;
    }

    public void setEstado(EstadoTarea estado) {
        this.estado = estado == null ? EstadoTarea.PENDIENTE : estado;
        // 033 · Si deja de estar hecha, ya no cuenta como completada ningún día ni por
        // nadie.
        if (this.estado != EstadoTarea.HECHA) {
            fechaCompletada = null;
            completadaPor = null;
        }
    }

    // Completar la lleva a "Hecha". Reabrir solo afecta a una tarea hecha
    // (vuelve a "Pendiente"); una tarea en curso no cambia.
    public void setCompletada(boolean completada) {
        if (completada) {
            setEstado(EstadoTarea.HECHA);
        } else if (estado == EstadoTarea.HECHA) {
            setEstado(EstadoTarea.PENDIENTE);
        }
    }

    // 033 · Lo llama el servicio al completar: él conoce la fecha de hoy (Clock)
    // y quién está completando. La entidad no debe leer el reloj por su cuenta.
    public void registrarCompletado(Usuario usuario, LocalDate fecha) {
        this.estado = EstadoTarea.HECHA;
        this.completadaPor = usuario;
        this.fechaCompletada = fecha;
    }

    public LocalDate getFechaCompletada() {
        return fechaCompletada;
    }

    public Usuario getCompletadaPor() {
        return completadaPor;
    }

    public boolean isCompletada() {
        return estado == EstadoTarea.HECHA;
    }

    @Column(name = "tiempo_estimado")
    private Integer tiempoEstimado;

    public Integer getTiempoEstimado() {
        return tiempoEstimado;
    }

    public void setTiempoEstimado(Integer tiempoEstimado) {
        this.tiempoEstimado = tiempoEstimado;
    }

    public LocalDate getFechaLimite() {
        return fechaLimite;
    }

    public void setFechaLimite(LocalDate fechaLimite) {
        this.fechaLimite = fechaLimite;
    }

    public LocalDate getFechaMiDia() {
        return fechaMiDia;
    }

    public void setFechaMiDia(LocalDate fechaMiDia) {
        if (!Objects.equals(this.fechaMiDia, fechaMiDia)) {
            posicion = null;
        }
        this.fechaMiDia = fechaMiDia;
    }

    public Prioridad getPrioridad() {
        return prioridad;
    }

    public void setPrioridad(Prioridad prioridad) {
        // Si no se indica prioridad, se queda en Media
        this.prioridad = prioridad == null ? Prioridad.MEDIA : prioridad;
    }

    public Set<Nota> getNotas() {
        return notas;
    }

    public void addNota(Nota nota) {
        if (notas.contains(nota))
            return;
        notas.add(nota);
        if (nota.getTarea() != this) {
            nota.setTarea(this);
        }
    }

    public Integer getPosicion() {
        return posicion;
    }

    public void setPosicion(Integer posicion) {
        this.posicion = posicion;
    }

    public LocalDateTime getFechaBorrado() {
        return fechaBorrado;
    }

    public void setFechaBorrado(LocalDateTime fechaBorrado) {
        this.fechaBorrado = fechaBorrado;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o)
            return true;
        if (o == null || getClass() != o.getClass())
            return false;
        Tarea tarea = (Tarea) o;
        if (id != null && tarea.id != null)
            // Si tenemos los ID, comparamos por ID
            return Objects.equals(id, tarea.id);
        // si no comparamos por campos obligatorios
        return titulo.equals(tarea.titulo) &&
                usuario.equals(tarea.usuario);
    }

    @Override
    public int hashCode() {
        return Objects.hash(titulo, usuario);
    }
}
