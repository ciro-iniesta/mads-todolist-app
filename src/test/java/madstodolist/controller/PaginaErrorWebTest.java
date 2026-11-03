
package madstodolist.controller;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;

import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT
)
public class PaginaErrorWebTest {

    @Autowired
    private TestRestTemplate restTemplate;

    private ResponseEntity<String> visitarPagina(String ruta) {

        HttpHeaders headers = new HttpHeaders();
        headers.setAccept(
                Collections.singletonList(MediaType.TEXT_HTML)
        );

        HttpEntity<Void> peticion = new HttpEntity<>(headers);

        return restTemplate.exchange(
                ruta,
                HttpMethod.GET,
                peticion,
                String.class
        );
    }

    @Test
    public void rutaInexistenteMuestraError404YVolver() {

        ResponseEntity<String> respuesta =
                visitarPagina("/ruta-inexistente-mads");

        assertThat(respuesta.getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);

        assertThat(respuesta.getBody())
                .contains("Página no encontrada")
                .contains("Volver")
                .contains("href=\"/\"");
    }

    @Test
    public void tareaInexistenteMuestraPagina404() {

        ResponseEntity<String> respuesta =
                visitarPagina("/tareas/999999/editar");

        assertThat(respuesta.getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);

        assertThat(respuesta.getBody())
                .contains("Página no encontrada")
                .contains("Volver");
    }

    @Test
    public void accesoNoAutorizadoMuestraPagina401() {

        ResponseEntity<String> respuesta =
                visitarPagina("/registrados");

        assertThat(respuesta.getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);

        assertThat(respuesta.getBody())
                .contains("Acceso no autorizado")
                .contains("Volver");
    }

    @Test
    public void equiposSinSesionMuestraPagina401() {

        ResponseEntity<String> respuesta =
                visitarPagina("/equipos");

        assertThat(respuesta.getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);

        assertThat(respuesta.getBody())
                .contains("Acceso no autorizado")
                .contains("Volver");
    }
}
