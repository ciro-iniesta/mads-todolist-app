package madstodolist.repository;

import madstodolist.model.Tarea;
import madstodolist.model.EstadoTarea;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface TareaRepository extends CrudRepository<Tarea, Long> {

       List<Tarea> findByEquipoIdOrderByIdAsc(Long equipoId);

       @Query("select t from Tarea t where t.fechaMiDia = :fecha " +
                     "and t.fechaBorrado is null " +
                     "and ((t.equipo is null and t.usuario.id = :usuarioId) or t.asignado.id = :usuarioId) " +
                     "order by t.posicion asc nulls last, t.id asc")
       List<Tarea> tareasDeMiDia(@Param("usuarioId") Long usuarioId, @Param("fecha") LocalDate fecha);

       // 025 · Calendario. Spring Data genera la consulta a partir del nombre:
       // tareas del usuario con fecha límite entre "desde" y "hasta" (ambos
       // incluidos),
       // ordenadas por fecha y, a igual fecha, por id.
       // Calendario: mis tareas personales y las de equipo que me han asignado
       @Query("select t from Tarea t where t.fechaLimite between :desde and :hasta " +
                     "and t.fechaBorrado is null " +
                     "and ((t.equipo is null and t.usuario.id = :usuarioId) or t.asignado.id = :usuarioId) " +
                     "order by t.fechaLimite asc, t.id asc")
       List<Tarea> tareasDelMes(@Param("usuarioId") Long usuarioId,
                     @Param("desde") LocalDate desde,
                     @Param("hasta") LocalDate hasta);

       // 033 · Estadísticas personales. Solo tareas personales (equipo IS NULL)
       // y activas (fecha_borrado IS NULL).

       long countByUsuarioIdAndEquipoIsNullAndFechaBorradoIsNullAndEstado(Long usuarioId, EstadoTarea estado);

       long countByUsuarioIdAndEquipoIsNullAndFechaBorradoIsNullAndEstadoNot(Long usuarioId, EstadoTarea estado);

       long countByUsuarioIdAndEquipoIsNullAndFechaBorradoIsNullAndEstadoNotAndFechaLimiteBefore(
                     Long usuarioId, EstadoTarea estado, LocalDate fecha);

       @Query("select coalesce(sum(t.tiempoEstimado), 0L) from Tarea t " +
                     "where t.usuario.id = :usuarioId and t.equipo is null and t.fechaBorrado is null and t.estado <> :hecha")
       Long minutosPendientes(@Param("usuarioId") Long usuarioId,
                     @Param("hecha") EstadoTarea hecha);

       @Query("select t.fechaCompletada, count(t) from Tarea t " +
                     "where t.usuario.id = :usuarioId and t.equipo is null and t.fechaBorrado is null and t.estado = :hecha "
                     +
                     "and t.fechaCompletada between :desde and :hasta " +
                     "group by t.fechaCompletada")
       List<Object[]> completadasPorDia(@Param("usuarioId") Long usuarioId,
                     @Param("hecha") EstadoTarea hecha,
                     @Param("desde") LocalDate desde,
                     @Param("hasta") LocalDate hasta);

       @Query("select t.prioridad, count(t) from Tarea t " +
                     "where t.usuario.id = :usuarioId and t.equipo is null and t.fechaBorrado is null and t.estado <> :hecha "
                     +
                     "group by t.prioridad")
       List<Object[]> pendientesPorPrioridad(@Param("usuarioId") Long usuarioId,
                     @Param("hecha") EstadoTarea hecha);

       // 033 · Estadísticas de equipo (excluyendo tareas en papelera)

       long countByEquipoIdAndFechaBorradoIsNull(Long equipoId);

       long countByEquipoIdAndFechaBorradoIsNullAndEstado(Long equipoId, EstadoTarea estado);

       // Cada fila es [id del miembro que la completó, número de tareas]
       @Query("select t.completadaPor.id, count(t) from Tarea t " +
                     "where t.equipo.id = :equipoId and t.fechaBorrado is null and t.estado = :hecha and t.completadaPor is not null "
                     +
                     "group by t.completadaPor.id")
       List<Object[]> completadasPorMiembro(@Param("equipoId") Long equipoId,
                     @Param("hecha") EstadoTarea hecha);

       List<Tarea> findByEquipoIdAndAsignadoId(Long equipoId, Long asignadoId);

       List<Tarea> findByAsignadoId(Long asignadoId);

       List<Tarea> findByUsuarioIdAndEquipoIsNullAndFechaBorradoIsNotNullOrderByFechaBorradoDescIdDesc(Long usuarioId);

       List<Tarea> findByEquipoIdAndFechaBorradoIsNotNullOrderByFechaBorradoDescIdDesc(Long equipoId);
}
