package madstodolist.service;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.NOT_FOUND)
public class NotaServiceException extends RuntimeException {
    public NotaServiceException(String message) {
        super(message);
    }
}