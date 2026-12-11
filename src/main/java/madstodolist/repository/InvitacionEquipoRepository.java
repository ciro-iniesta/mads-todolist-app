package madstodolist.repository;

import madstodolist.model.InvitacionEquipo;
import org.springframework.data.repository.CrudRepository;

import java.util.List;

public interface InvitacionEquipoRepository extends CrudRepository<InvitacionEquipo, Long> {
    List<InvitacionEquipo> findByDestinatarioIdOrderByFechaCreacionDesc(Long destinatarioId);

    long countByDestinatarioId(Long destinatarioId);

    boolean existsByEquipoIdAndDestinatarioId(Long equipoId, Long destinatarioId);
}