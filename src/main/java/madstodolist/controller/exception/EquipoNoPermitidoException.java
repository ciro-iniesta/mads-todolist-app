package madstodolist.controller.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

// 033 · Se pide ver un equipo del que el usuario no es miembro (o que no existe).
@ResponseStatus(value = HttpStatus.FORBIDDEN, reason = "No perteneces a este equipo")
public class EquipoNoPermitidoException extends RuntimeException {
}