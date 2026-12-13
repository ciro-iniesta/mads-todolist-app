package madstodolist.repository;

import madstodolist.model.Equipo;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.annotation.Transactional;
import madstodolist.model.Usuario;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Sql(scripts = "/clean-db.sql")
public class EquipoTest {

    @Autowired
    private EquipoRepository equipoRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Test
    public void crearEquipo() {
        Equipo equipo = new Equipo("Proyecto P1");

        assertThat(equipo.getNombre()).isEqualTo("Proyecto P1");
    }

    @Test
    @Transactional
    public void grabarYBuscarEquipo() {
        // Equipo nuevo
        Equipo equipoVacio = new Equipo();
        assertThat(equipoVacio).isNotNull();

        Equipo equipo = new Equipo("Proyecto P1");
        equipo.setDescripcion("Equipo de desarrollo del proyecto");

        // guardar en bd
        equipoRepository.save(equipo);

        // generar id y podemos recuperarlo
        Long equipoId = equipo.getId();
        assertThat(equipoId).isNotNull();

        Equipo equipoDB = equipoRepository.findById(equipoId).orElse(null);
        assertThat(equipoDB).isNotNull();
        assertThat(equipoDB.getNombre()).isEqualTo("Proyecto P1");
        assertThat(equipoDB.getDescripcion()).isEqualTo("Equipo de desarrollo del proyecto");
    }

    @Test
    public void comprobarIgualdadEquipos() {
        // tres equipos sin identificador
        Equipo equipo1 = new Equipo("Proyecto P1");
        Equipo equipo2 = new Equipo("Proyecto P2");
        Equipo equipo3 = new Equipo("Proyecto P2");

        // THEN: sin identificador, comparamos sus nombres
        assertThat(equipo1).isNotEqualTo(equipo2);
        assertThat(equipo2).isEqualTo(equipo3);
        assertThat(equipo2.hashCode()).isEqualTo(equipo3.hashCode());

        // WHEN: asignamos identificadores
        equipo1.setId(1L);
        equipo2.setId(1L);
        equipo3.setId(2L);

        // THEN: con identificadores, comparamos sus ID
        assertThat(equipo1).isEqualTo(equipo2);
        assertThat(equipo2).isNotEqualTo(equipo3);
    }

    @Test
    @Transactional
    public void comprobarRelacionBaseDatos() {
        // GIVEN: un equipo y un usuario guardados
        Equipo equipo = new Equipo("Proyecto 1");
        equipoRepository.save(equipo);

        Usuario usuario = new Usuario("user@ua");
        usuarioRepository.save(usuario);

        // WHEN: añadimos el usuario al equipo
        equipo.addUsuario(usuario);

        // THEN: comprobamos ambos lados de la relación
        Equipo equipoBD = equipoRepository.findById(equipo.getId()).orElse(null);

        Usuario usuarioBD = usuarioRepository.findById(usuario.getId()).orElse(null);

        assertThat(equipoBD).isNotNull();
        assertThat(usuarioBD).isNotNull();

        assertThat(equipo.getUsuarios()).hasSize(1);
        assertThat(equipo.getUsuarios()).contains(usuario);

        assertThat(usuario.getEquipos()).hasSize(1);
        assertThat(usuario.getEquipos()).contains(equipo);
    }

    @Test
    @Transactional
    public void comprobarFindAll() {
        // GIVEN: dos equipos guardados en la base de datos
        equipoRepository.save(new Equipo("Proyecto 2"));
        equipoRepository.save(new Equipo("Proyecto 3"));

        // WHEN: recuperamos todos los equipos
        List<Equipo> equipos = equipoRepository.findAll();

        // THEN: deben recuperarse ambos
        assertThat(equipos).hasSize(2);
    }

    @Test
    public void renombrarEquipoMantieneRelacionConUsuario() {
        // GIVEN: un equipo con un usuario asociado
        Equipo equipo = new Equipo("Proyecto Inicial");
        Usuario usuario = new Usuario("miembro@ua");

        equipo.addUsuario(usuario);

        assertThat(equipo.getUsuarios().contains(usuario)).isTrue();
        assertThat(usuario.getEquipos().contains(equipo)).isTrue();

        // WHEN: cambiamos el nombre del equipo
        equipo.setNombre("Proyecto Renombrado");

        // THEN: la relación debe seguir siendo válida
        assertThat(equipo.getNombre())
                .isEqualTo("Proyecto Renombrado");

        assertThat(usuario.getEquipos().contains(equipo))
                .isTrue();

        assertThat(equipo.getUsuarios().contains(usuario))
                .isTrue();

        // Y debe seguir siendo posible eliminar la relación
        equipo.removeUsuario(usuario);

        assertThat(equipo.getUsuarios()).isEmpty();
        assertThat(usuario.getEquipos()).isEmpty();
    }

    @Test
    @Transactional
    public void grabarEquipoConPropietarioYCapacidadMaxima() {
        // GIVEN: un usuario creador y un equipo con propietario y capacidad máxima
        Usuario creador = new Usuario("creador@ua");
        usuarioRepository.save(creador);

        Equipo equipo = new Equipo("Proyecto Limitado");
        equipo.setPropietario(creador);
        equipo.setCapacidadMaxima(4);

        // WHEN
        equipoRepository.save(equipo);

        // THEN
        Equipo equipoDB = equipoRepository.findById(equipo.getId()).orElse(null);
        assertThat(equipoDB).isNotNull();
        assertThat(equipoDB.getPropietario()).isNotNull();
        assertThat(equipoDB.getPropietario().getId()).isEqualTo(creador.getId());
        assertThat(equipoDB.getCapacidadMaxima()).isEqualTo(4);
    }

    @Test
    public void crearEquipoPrivadoYCodigoInvitacion() {
        // GIVEN: un equipo recién creado es público por defecto
        Equipo equipo = new Equipo("Equipo Secreto");
        assertThat(equipo.isPrivado()).isFalse();
        assertThat(equipo.getCodigoInvitacion()).isNull();

        // WHEN: lo marcamos como privado y asignamos un código de 5 caracteres
        equipo.setPrivado(true);
        equipo.setCodigoInvitacion("A9X2K");

        // THEN: se mantienen los valores asignados
        assertThat(equipo.isPrivado()).isTrue();
        assertThat(equipo.getCodigoInvitacion()).isEqualTo("A9X2K");
    }
}