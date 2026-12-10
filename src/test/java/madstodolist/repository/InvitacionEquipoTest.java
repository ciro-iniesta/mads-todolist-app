package madstodolist.repository;

import madstodolist.model.Equipo;
import madstodolist.model.InvitacionEquipo;
import madstodolist.model.Usuario;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Sql(scripts = "/clean-db.sql")
public class InvitacionEquipoTest {

    @Autowired
    private InvitacionEquipoRepository invitacionEquipoRepository;

    @Autowired
    private EquipoRepository equipoRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Test
    @Transactional
    public void crearYRecuperarInvitacionEquipo() {
        // GIVEN: un equipo, un emisor y un destinatario
        Usuario emisor = new Usuario("emisor@ua");
        emisor.setNombre("Emisor");
        usuarioRepository.save(emisor);

        Usuario destinatario = new Usuario("destinatario@ua");
        destinatario.setNombre("Destinatario");
        usuarioRepository.save(destinatario);

        Equipo equipo = new Equipo("Equipo MADS");
        equipoRepository.save(equipo);

        // WHEN
        InvitacionEquipo invitacion = new InvitacionEquipo(equipo, emisor, destinatario);
        invitacionEquipoRepository.save(invitacion);

        // THEN
        assertThat(invitacion.getId()).isNotNull();
        assertThat(invitacion.getFechaCreacion()).isNotNull();
        assertThat(invitacion.getFechaCreacion()).isBeforeOrEqualTo(LocalDateTime.now());

        List<InvitacionEquipo> pendientes = invitacionEquipoRepository
                .findByDestinatarioIdOrderByFechaCreacionDesc(destinatario.getId());
        assertThat(pendientes).hasSize(1);
        assertThat(pendientes.get(0).getEquipo().getId()).isEqualTo(equipo.getId());
        assertThat(pendientes.get(0).getEmisor().getId()).isEqualTo(emisor.getId());
        assertThat(pendientes.get(0).getDestinatario().getId()).isEqualTo(destinatario.getId());
        assertThat(invitacionEquipoRepository.countByDestinatarioId(destinatario.getId())).isEqualTo(1L);
    }
}