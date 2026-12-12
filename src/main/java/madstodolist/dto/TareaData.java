package madstodolist.dto;

import java.io.Serializable;
import java.util.Objects;
import java.util.List;
import java.util.ArrayList;
import madstodolist.model.Prioridad;
import madstodolist.model.EstadoTarea;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;

// Data Transfer Object para la clase Tarea
public class TareaData implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String titulo;
    private Long usuarioId; // Esta es la ID del usuario asociado
    private boolean completada;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) // el <input type="date"> envía yyyy-MM-dd
    private LocalDate fechaLimite;
    @javax.validation.constraints.Min(1)
    @javax.validation.constraints.Max(1440)
    private Integer tiempoEstimado;
    private Prioridad prioridad = Prioridad.MEDIA;
    private EstadoTarea estado = EstadoTarea.PENDIENTE;
    private List<NotaData> notas = new ArrayList<>();
    private Long equipoId;
    private String usuarioNombre;
    private LocalDate fechaMiDia; // Nueva propiedad para indicar si la tarea está marcada como "MiDia"
    private Long asignadoId;
    private String asignadoNombre;
    private String equipoNombre;
    private Integer posicion;
    private LocalDateTime fechaBorrado;

    // Getters y setters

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

    public Long getUsuarioId() {
        return usuarioId;
    }

    public void setUsuarioId(Long usuarioId) {
        this.usuarioId = usuarioId;
    }

    public Long getEquipoId() {
        return equipoId;
    }

    public void setEquipoId(Long equipoId) {
        this.equipoId = equipoId;
    }

    public boolean isCompletada() {
        return completada;
    }

    public void setCompletada(boolean completada) {
        this.completada = completada;
    }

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

    public Prioridad getPrioridad() {
        return prioridad;
    }

    public void setPrioridad(Prioridad prioridad) {
        this.prioridad = prioridad;
    }

    public List<NotaData> getNotas() {
        return notas;
    }

    public void setNotas(List<NotaData> notas) {
        this.notas = notas;
    }

    public String getUsuarioNombre() {
        return usuarioNombre;
    }

    public void setUsuarioNombre(String usuarioNombre) {
        this.usuarioNombre = usuarioNombre;
    }

    public EstadoTarea getEstado() {
        return estado;
    }

    public void setEstado(EstadoTarea estado) {
        this.estado = estado;
    }

    // Una tarea está vencida si está pendiente y su fecha límite ya ha pasado
    public boolean isVencidaEn(LocalDate hoy) {
        return !completada && fechaLimite != null && fechaLimite.isBefore(hoy);
    }

    public boolean isVencida() {
        return isVencidaEn(LocalDate.now());
    }

    public LocalDate getFechaMiDia() {
        return fechaMiDia;
    }

    public void setFechaMiDia(LocalDate fechaMiDia) {
        this.fechaMiDia = fechaMiDia;
    }

    public Long getAsignadoId() {
        return asignadoId;
    }

    public void setAsignadoId(Long asignadoId) {
        this.asignadoId = asignadoId;
    }

    public String getAsignadoNombre() {
        return asignadoNombre;
    }

    public void setAsignadoNombre(String asignadoNombre) {
        this.asignadoNombre = asignadoNombre;
    }

    public String getEquipoNombre() {
        return equipoNombre;
    }

    public void setEquipoNombre(String equipoNombre) {
        this.equipoNombre = equipoNombre;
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

    // Sobreescribimos equals y hashCode para que dos tareas sean iguales
    // si tienen el mismo ID (ignoramos el resto de atributos)

    @Override
    public boolean equals(Object o) {
        if (this == o)
            return true;
        if (!(o instanceof TareaData))
            return false;
        TareaData tareaData = (TareaData) o;
        return Objects.equals(id, tareaData.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
