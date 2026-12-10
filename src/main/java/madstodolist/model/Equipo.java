package madstodolist.model;

import javax.persistence.*;
import java.io.Serializable;
import java.util.Objects;
import java.util.Set;
import java.util.HashSet;

@Entity
@Table(name = "equipos")
public class Equipo implements Serializable {

    private static final long serialVersionUID = 1L;
    private String descripcion;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String nombre;

    @Column(name = "capacidad_maxima")
    private Integer capacidadMaxima;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "fk_propietario")
    private Usuario propietario;

    @Column(nullable = false)
    private boolean privado = false;

    @Column(name = "codigo_invitacion", length = 5)
    private String codigoInvitacion;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "equipo_usuario", joinColumns = @JoinColumn(name = "fk_equipo"), inverseJoinColumns = @JoinColumn(name = "fk_usuario"))
    private Set<Usuario> usuarios = new HashSet<>();

    @OneToMany(mappedBy = "equipo", cascade = CascadeType.REMOVE)
    private Set<Tarea> tareas = new HashSet<>();

    public Set<Tarea> getTareas() { return tareas; }

    public Equipo() {
    }

    public Equipo(String nombre) {
        this.nombre = nombre;
    }

    public Long getId() {
        return id;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public void setDescripcion(String descripcion) {
        this.descripcion = descripcion;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Integer getCapacidadMaxima() {
        return capacidadMaxima;
    }

    public void setCapacidadMaxima(Integer capacidadMaxima) {
        this.capacidadMaxima = capacidadMaxima;
    }

    public Usuario getPropietario() {
        return propietario;
    }

    public void setPropietario(Usuario propietario) {
        this.propietario = propietario;
    }

    public boolean isPrivado() {
        return privado;
    }

    public void setPrivado(boolean privado) {
        this.privado = privado;
    }

    public String getCodigoInvitacion() {
        return codigoInvitacion;
    }

    public void setCodigoInvitacion(String codigoInvitacion) {
        this.codigoInvitacion = codigoInvitacion;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o)
            return true;
        if (o == null || getClass() != o.getClass())
            return false;

        Equipo equipo = (Equipo) o;

        if (id != null && equipo.id != null) {
            return Objects.equals(id, equipo.id);
        }

        return Objects.equals(nombre, equipo.nombre);
    }

    @Override
    public int hashCode() {
        return Equipo.class.hashCode();
    }

    public Set<Usuario> getUsuarios() {
        return usuarios;
    }

    public void addUsuario(Usuario usuario) {
        this.usuarios.add(usuario);
        usuario.getEquipos().add(this);
    }

    public void removeUsuario(Usuario usuario) {
        this.usuarios.remove(usuario);
        usuario.getEquipos().remove(this);
    }
}