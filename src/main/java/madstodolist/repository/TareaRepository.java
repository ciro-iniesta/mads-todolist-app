package madstodolist.repository;

import madstodolist.model.Tarea;
import org.springframework.data.repository.CrudRepository;

import java.time.LocalDate;
import java.util.List;

public interface TareaRepository extends CrudRepository<Tarea, Long> {

    List<Tarea> findByEquipoIdOrderByIdAsc(Long equipoId);

    // 025 · Calendario. Spring Data genera la consulta a partir del nombre:
    // tareas del usuario con fecha límite entre "desde" y "hasta" (ambos incluidos),
    // ordenadas por fecha y, a igual fecha, por id.
    List<Tarea> findByUsuarioIdAndFechaLimiteBetweenOrderByFechaLimiteAscIdAsc(
            Long usuarioId, LocalDate desde, LocalDate hasta);
}
