package madstodolist.repository;

import madstodolist.model.Nota;
import org.springframework.data.repository.CrudRepository;

public interface NotaRepository extends CrudRepository<Nota, Long> {
}