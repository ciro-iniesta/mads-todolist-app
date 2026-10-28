package madstodolist.service;

import madstodolist.dto.EquipoData;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;

import static org.assertj.core.api.Assertions.assertThat;
import java.util.List;

@SpringBootTest
@Sql(scripts = "/clean-db.sql")
public class EquipoServiceTest {

    @Autowired
    EquipoService equipoService;

    @Test
    public void crearRecuperarEquipo() {
        // GIVEN / WHEN: creamos un equipo
        EquipoData equipo = equipoService.crearEquipo("Proyecto 1");

        // THEN: se ha generado su identificador
        assertThat(equipo.getId()).isNotNull();

        // WHEN: recuperamos el equipo
        EquipoData equipoBD = equipoService.recuperarEquipo(equipo.getId());

        // THEN: tiene el nombre correcto
        assertThat(equipoBD).isNotNull();
        assertThat(equipoBD.getNombre()).isEqualTo("Proyecto 1");
    }

    @Test
    public void listadoEquiposOrdenAlfabetico() {
        // GIVEN: dos equipos creados en orden inverso
        equipoService.crearEquipo("Proyecto BBB");
        equipoService.crearEquipo("Proyecto AAA");

        // WHEN: recuperamos el listado
        List<EquipoData> equipos =
                equipoService.findAllOrdenadoPorNombre();

        // THEN: aparecen ordenados alfabéticamente
        assertThat(equipos).hasSize(2);
        assertThat(equipos.get(0).getNombre()).isEqualTo("Proyecto AAA");
        assertThat(equipos.get(1).getNombre()).isEqualTo("Proyecto BBB");
    }
}
