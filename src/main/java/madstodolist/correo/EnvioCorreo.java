package madstodolist.correo;

// Envío del código de verificación de la cuenta (029).
// El servicio depende de esta interfaz y no de cómo se envía el correo:
// en desarrollo se escribe en el log, en producción irá por SMTP
// y en los tests se sustituye por un mock.
public interface EnvioCorreo {

    void enviarCodigoVerificacion(String email, String codigo);
}